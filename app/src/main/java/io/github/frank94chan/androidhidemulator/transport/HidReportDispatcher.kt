package io.github.frank94chan.androidhidemulator.transport

import android.os.SystemClock
import android.util.Log
import io.github.frank94chan.androidhidemulator.hid.HidConstants
import io.github.frank94chan.androidhidemulator.hid.HidReportBuilder
import io.github.frank94chan.androidhidemulator.model.HidDescriptorProfile
import io.github.frank94chan.androidhidemulator.model.LatencyDiagnostics
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Arrays
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Non-blocking HID packet scheduler with 8ms mouse report coalescing, 64-slot latency telemetry,
 * descriptor-profile gating, and paced multi-report fail-safe release.
 *
 * Uses a [ScheduledExecutorService] so pacing delays never sleep/block the sole sender thread
 * behind pending P0/P1 keyboard or mouse-button reports.
 */
internal class HidReportDispatcher(
    private val activeProfileProvider: () -> HidDescriptorProfile,
    private val canSend: () -> Boolean,
    private val sendRaw: (reportId: Byte, data: ByteArray) -> Boolean,
    private val tag: String = "HidReportDispatcher"
) {
    companion object {
        private const val MOUSE_REPORT_INTERVAL_MS = 8L
        private const val RELEASE_REPORT_SPACING_MS = 5L
        private const val DIAGNOSTICS_UPDATE_INTERVAL_MS = 500L
    }

    private val scheduledExecutor: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor()
    val executor: Executor get() = scheduledExecutor

    private val isShutDown = AtomicBoolean(false)

    // Primitive ring buffer avoids boxing Long and allocating lists on the hot packet path
    private val latencyRing = LongArray(64)
    private val latencySortScratch = LongArray(64)
    private var latencyRingIndex = 0
    private var latencyRingCount = 0
    @Volatile private var lastDiagnosticsTime = 0L
    private val totalPacketsSent = AtomicLong(0)
    private val totalPacketsDropped = AtomicLong(0)

    // Mouse report coalescing state
    private val mouseFlushLock = Any()
    private var pendingMouseButtons = 0
    private var pendingMouseDx = 0
    private var pendingMouseDy = 0
    private var pendingMouseWheel = 0
    private var pendingMousePan = 0
    private var hasPendingMouseReport = false
    private val mouseFlushScheduled = AtomicBoolean(false)
    @Volatile private var lastMouseReportUptimeMs = 0L

    private val _diagnostics = MutableStateFlow(LatencyDiagnostics())
    val diagnostics: StateFlow<LatencyDiagnostics> = _diagnostics.asStateFlow()

    fun setError(message: String?) {
        _diagnostics.update { it.copy(lastError = message) }
    }

    fun clearError() {
        _diagnostics.update { it.copy(lastError = null) }
    }

    fun isProfileSupportingReport(profile: HidDescriptorProfile, reportId: Byte): Boolean {
        return when (reportId) {
            HidConstants.REPORT_ID_KEYBOARD -> profile.supportsKeyboard
            HidConstants.REPORT_ID_MOUSE -> profile.supportsMouse
            HidConstants.REPORT_ID_GAMEPAD -> profile.supportsGamepad
            HidConstants.REPORT_ID_CONSUMER -> profile.supportsConsumer
            else -> true
        }
    }

    fun enqueueReport(reportId: Byte, data: ByteArray): Boolean {
        if (isShutDown.get() || !canSend()) return false
        val profile = activeProfileProvider()
        if (!isProfileSupportingReport(profile, reportId)) return false

        if (reportId == HidConstants.REPORT_ID_MOUSE && data.size == 5) {
            val buttons = data[0].toInt() and 0x1F
            val dx = data[1].toInt()
            val dy = data[2].toInt()
            val wheel = data[3].toInt()
            val pan = data[4].toInt()

            if (dx == 0 && dy == 0 && wheel == 0 && pan == 0) {
                return executeSafe {
                    drainPendingMouseMotionBeforeButton(buttons)
                    sendReportNow(HidConstants.REPORT_ID_MOUSE, data)
                }
            }

            synchronized(mouseFlushLock) {
                pendingMouseButtons = buttons
                pendingMouseDx = (pendingMouseDx + dx).coerceIn(-512, 512)
                pendingMouseDy = (pendingMouseDy + dy).coerceIn(-512, 512)
                pendingMouseWheel = (pendingMouseWheel + wheel).coerceIn(-127, 127)
                pendingMousePan = (pendingMousePan + pan).coerceIn(-127, 127)
                hasPendingMouseReport = true
            }
            if (mouseFlushScheduled.compareAndSet(false, true)) {
                val now = SystemClock.uptimeMillis()
                val elapsed = now - lastMouseReportUptimeMs
                val delayMs = if (lastMouseReportUptimeMs > 0L && elapsed in 0L until MOUSE_REPORT_INTERVAL_MS) {
                    MOUSE_REPORT_INTERVAL_MS - elapsed
                } else {
                    0L
                }
                val scheduled = if (delayMs > 0L) {
                    scheduleSafe(delayMs) { flushCoalescedMouseReports() }
                } else {
                    executeSafe { flushCoalescedMouseReports() }
                }
                if (!scheduled) {
                    mouseFlushScheduled.set(false)
                    return false
                }
            }
            return true
        }

        return executeSafe {
            sendReportNow(reportId, data)
        }
    }

    fun releaseAllAsync(): Boolean {
        clearPendingMouse()
        if (isShutDown.get() || !canSend()) return false

        val profile = activeProfileProvider()
        val reports = buildList {
            if (profile.supportsMouse) add(HidConstants.REPORT_ID_MOUSE to HidReportBuilder.buildEmptyMouseReport())
            if (profile.supportsKeyboard) add(HidConstants.REPORT_ID_KEYBOARD to HidReportBuilder.buildEmptyKeyboardReport())
            if (profile.supportsGamepad) add(HidConstants.REPORT_ID_GAMEPAD to HidReportBuilder.buildEmptyGamepadReport())
            if (profile.supportsConsumer) add(HidConstants.REPORT_ID_CONSUMER to HidReportBuilder.buildEmptyConsumerReport())
        }
        if (reports.isEmpty()) return true

        reports.forEachIndexed { index, (reportId, payload) ->
            val offsetMs = index * RELEASE_REPORT_SPACING_MS
            scheduleSafe(offsetMs) {
                if (canSend()) {
                    sendReportNow(reportId, payload)
                }
            }
        }
        return true
    }

    fun executeOnDispatcher(block: () -> Unit): Boolean = executeSafe(block)

    fun clearPendingMouse() {
        synchronized(mouseFlushLock) {
            pendingMouseButtons = 0
            pendingMouseDx = 0
            pendingMouseDy = 0
            pendingMouseWheel = 0
            pendingMousePan = 0
            hasPendingMouseReport = false
        }
    }

    fun shutdown() {
        if (isShutDown.compareAndSet(false, true)) {
            clearPendingMouse()
            mouseFlushScheduled.set(false)
            try {
                scheduledExecutor.shutdownNow()
            } catch (_: Exception) {
            }
        }
    }

    private fun executeSafe(task: () -> Unit): Boolean {
        if (isShutDown.get()) return false
        return try {
            scheduledExecutor.execute(task)
            true
        } catch (_: RejectedExecutionException) {
            false
        }
    }

    private fun scheduleSafe(delayMs: Long, task: () -> Unit): Boolean {
        if (isShutDown.get()) return false
        return try {
            if (delayMs <= 0L) {
                scheduledExecutor.execute(task)
            } else {
                scheduledExecutor.schedule(task, delayMs, TimeUnit.MILLISECONDS)
            }
            true
        } catch (_: RejectedExecutionException) {
            false
        }
    }

    private fun drainPendingMouseMotionBeforeButton(newButtons: Int) {
        if (isShutDown.get() || !canSend()) {
            clearPendingMouse()
            return
        }
        while (true) {
            val preClickReport: ByteArray
            synchronized(mouseFlushLock) {
                if (!hasPendingMouseReport) {
                    pendingMouseButtons = newButtons
                    return
                }
                val stepDx = pendingMouseDx.coerceIn(-127, 127)
                val stepDy = pendingMouseDy.coerceIn(-127, 127)
                val stepWheel = pendingMouseWheel.coerceIn(-127, 127)
                val stepPan = pendingMousePan.coerceIn(-127, 127)
                pendingMouseDx -= stepDx
                pendingMouseDy -= stepDy
                pendingMouseWheel -= stepWheel
                pendingMousePan -= stepPan
                hasPendingMouseReport =
                    (pendingMouseDx != 0 || pendingMouseDy != 0 || pendingMouseWheel != 0 || pendingMousePan != 0)
                preClickReport = HidReportBuilder.buildMouseReport(
                    pendingMouseButtons, stepDx, stepDy, stepWheel, stepPan
                )
                if (!hasPendingMouseReport) {
                    pendingMouseButtons = newButtons
                }
            }
            sendReportNow(HidConstants.REPORT_ID_MOUSE, preClickReport)
            lastMouseReportUptimeMs = SystemClock.uptimeMillis()
        }
    }

    private fun flushCoalescedMouseReports() {
        var reschedule = false
        try {
            if (isShutDown.get() || !canSend()) {
                clearPendingMouse()
                mouseFlushScheduled.set(false)
                return
            }

            val now = SystemClock.uptimeMillis()
            val elapsed = now - lastMouseReportUptimeMs
            if (lastMouseReportUptimeMs > 0L && elapsed in 0L until MOUSE_REPORT_INTERVAL_MS) {
                val waitMs = (MOUSE_REPORT_INTERVAL_MS - elapsed).coerceAtLeast(1L)
                if (!scheduleSafe(waitMs) { flushCoalescedMouseReports() }) {
                    mouseFlushScheduled.set(false)
                }
                return
            }

            val report: ByteArray
            synchronized(mouseFlushLock) {
                if (!hasPendingMouseReport || !canSend()) {
                    mouseFlushScheduled.set(false)
                    return
                }
                val stepDx = pendingMouseDx.coerceIn(-127, 127)
                val stepDy = pendingMouseDy.coerceIn(-127, 127)
                val stepWheel = pendingMouseWheel.coerceIn(-127, 127)
                val stepPan = pendingMousePan.coerceIn(-127, 127)
                pendingMouseDx -= stepDx
                pendingMouseDy -= stepDy
                pendingMouseWheel -= stepWheel
                pendingMousePan -= stepPan
                hasPendingMouseReport =
                    (pendingMouseDx != 0 || pendingMouseDy != 0 || pendingMouseWheel != 0 || pendingMousePan != 0)
                reschedule = hasPendingMouseReport
                report = HidReportBuilder.buildMouseReport(
                    pendingMouseButtons, stepDx, stepDy, stepWheel, stepPan
                )
                if (!reschedule) {
                    mouseFlushScheduled.set(false)
                }
            }
            sendReportNow(HidConstants.REPORT_ID_MOUSE, report)
            lastMouseReportUptimeMs = SystemClock.uptimeMillis()
        } finally {
            if (reschedule && !isShutDown.get() && canSend()) {
                if (!scheduleSafe(MOUSE_REPORT_INTERVAL_MS) { flushCoalescedMouseReports() }) {
                    mouseFlushScheduled.set(false)
                }
            } else if (!reschedule) {
                mouseFlushScheduled.set(false)
            }
        }
    }

    private fun sendReportNow(reportId: Byte, data: ByteArray): Boolean {
        if (!canSend()) return false
        val startUptime = SystemClock.uptimeMillis()
        return try {
            val success = sendRaw(reportId, data)
            val duration = SystemClock.uptimeMillis() - startUptime
            val sentCount = if (success) totalPacketsSent.incrementAndGet() else totalPacketsSent.get()
            val droppedCount = if (!success) totalPacketsDropped.incrementAndGet() else totalPacketsDropped.get()

            synchronized(latencyRing) {
                latencyRing[latencyRingIndex] = duration
                latencyRingIndex = (latencyRingIndex + 1) and 63
                if (latencyRingCount < 64) latencyRingCount++
            }

            val now = SystemClock.uptimeMillis()
            if (now - lastDiagnosticsTime >= DIAGNOSTICS_UPDATE_INTERVAL_MS) {
                lastDiagnosticsTime = now
                val (p50, p95) = synchronized(latencyRing) {
                    val count = latencyRingCount
                    if (count == 0) 0L to 0L else {
                        System.arraycopy(latencyRing, 0, latencySortScratch, 0, count)
                        Arrays.sort(latencySortScratch, 0, count)
                        val idx50 = ((count - 1) * 0.50).toInt()
                        val idx95 = ((count - 1) * 0.95).toInt()
                        latencySortScratch[idx50] to latencySortScratch[idx95]
                    }
                }
                _diagnostics.update { prev ->
                    prev.copy(
                        lastLatencyMs = duration,
                        p50LatencyMs = p50,
                        p95LatencyMs = p95,
                        packetsSent = sentCount,
                        packetsDropped = droppedCount
                    )
                }
            }
            success
        } catch (e: Exception) {
            Log.e(tag, "sendReport exception", e)
            val droppedCount = totalPacketsDropped.incrementAndGet()
            _diagnostics.update { it.copy(packetsDropped = droppedCount, lastError = e.message) }
            false
        }
    }
}

