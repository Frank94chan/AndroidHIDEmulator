package io.github.frank94chan.androidhidemulator.engine

import android.content.Context
import android.content.res.Resources
import android.os.SystemClock
import android.util.Log
import android.view.MotionEvent
import io.github.frank94chan.androidhidemulator.hid.HidConstants
import io.github.frank94chan.androidhidemulator.hid.HidReportBuilder
import io.github.frank94chan.androidhidemulator.hid.KeycodeMapper
import io.github.frank94chan.androidhidemulator.model.AppSettings
import io.github.frank94chan.androidhidemulator.model.DeviceModeType
import io.github.frank94chan.androidhidemulator.model.EventPriority
import io.github.frank94chan.androidhidemulator.model.HidConnectionStatus
import io.github.frank94chan.androidhidemulator.model.InputEventType
import io.github.frank94chan.androidhidemulator.model.InputPayload
import io.github.frank94chan.androidhidemulator.model.ModifierKeyMode
import io.github.frank94chan.androidhidemulator.model.UnifiedEvent
import io.github.frank94chan.androidhidemulator.transport.TransportAdapter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Central Input Engine managing gestures, mode switching transactions,
 * thread-safe state updates, and HID report emission.
 */
class InputEngine(
    val transport: TransportAdapter,
    initialSettings: AppSettings = AppSettings(),
    context: Context? = null
) {
    private val tag = "InputEngine"
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val switchMutex = Mutex()
    private val keyStrokeMutex = Mutex()
    private val gamepadEmitLock = Any()

    private val sessionId = UUID.randomUUID().toString()
    private val sequenceCounter = AtomicLong(0)
    private val inputEpoch = AtomicLong(0)

    private val settingsRepository = SettingsRepository(context, scope)
    private val loadedInitialSettings: AppSettings = settingsRepository.load(initialSettings)

    private val _settingsFlow = MutableStateFlow(loadedInitialSettings)
    val settingsFlow: StateFlow<AppSettings> = _settingsFlow.asStateFlow()

    @Volatile
    var settings: AppSettings = loadedInitialSettings
        set(value) {
            val prevModifierMode = field.modifierKeyMode
            val prevProfile = field.hidDescriptorProfile
            field = value
            _settingsFlow.value = value
            touchFilter.palmRejectionEnabled = value.palmRejectionEnabled
            touchFilter.edgeGuardBandPx = value.edgeGuardBandDp * currentDensity()
            sensorController?.sensitivity = value.gyroSensitivity
            haptics.enabled = value.hapticFeedbackEnabled
            haptics.intensityScale = value.hapticIntensity
            if (prevModifierMode != value.modifierKeyMode && value.modifierKeyMode == ModifierKeyMode.HOLD) {
                val prevMod = stateMachine.getModifiers()
                val newMod = stateMachine.clearOneShotModifiers(forceClearLatched = true)
                if (newMod != prevMod) {
                    val report = HidReportBuilder.buildKeyboardReport(newMod, stateMachine.getActiveKeys())
                    transport.sendReport(HidConstants.REPORT_ID_KEYBOARD, report)
                }
            }
            if (prevProfile != value.hidDescriptorProfile) {
                transport.setDescriptorProfile(value.hidDescriptorProfile)
            }
            syncSensorState()
            settingsRepository.persistDebounced(value)
        }

    val haptics = HapticFeedbackController(context).apply {
        enabled = loadedInitialSettings.hapticFeedbackEnabled
        intensityScale = loadedInitialSettings.hapticIntensity
    }

    val stateMachine = InputStateMachine()
    val touchFilter = TouchFilter(
        palmRejectionEnabled = loadedInitialSettings.palmRejectionEnabled,
        edgeGuardBandPx = loadedInitialSettings.edgeGuardBandDp * currentDensity()
    )

    val inertiaScroller = InertiaScroller(
        scope = scope,
        onStep = { dx, dy -> sendMouseWheel(dy, dx, isFling = true) },
        onFinished = { clearWheelResiduals() }
    )

    val sensorController: SensorController? = context?.let { ctx ->
        SensorController(ctx) { dx, dy ->
            if (isFrozen || !settings.gyroEnabled) return@SensorController
            when (_activeMode.value) {
                DeviceModeType.MOUSE -> {
                    if (dx != 0f || dy != 0f) {
                        sendMouseMotion(dx, dy)
                    }
                }
                DeviceModeType.GAMEPAD -> {
                    gyroRightStickX = (dx * 0.05f).coerceIn(-1f, 1f)
                    gyroRightStickY = (dy * 0.05f).coerceIn(-1f, 1f)
                    updateCombinedRightStick()
                }
                else -> {}
            }
        }.apply {
            sensitivity = loadedInitialSettings.gyroSensitivity
        }
    }

    private val shortcutRouter = OsShortcutRouter(
        settingsProvider = { settings },
        isFrozen = { isFrozen },
        sendKeyStroke = { usage, mods -> sendKeyStroke(usage, mods) },
        pulseConsumerKey = { mask -> pulseConsumerKey(mask) }
    )

    private val macroRunner = MobileMacroRunner(
        scope = scope,
        stateMachine = stateMachine,
        transport = transport,
        isCurrent = ::isCurrent,
        emitMouseButton = ::emitMouseButtonReport
    )

    private val _activeMode = MutableStateFlow(loadedInitialSettings.lastSelectedMode)
    val activeMode: StateFlow<DeviceModeType> = _activeMode.asStateFlow()

    private val _isSwitching = MutableStateFlow(false)
    val isSwitching: StateFlow<Boolean> = _isSwitching.asStateFlow()

    private val _recentEvents = MutableStateFlow<List<UnifiedEvent>>(emptyList())
    val recentEvents: StateFlow<List<UnifiedEvent>> = _recentEvents.asStateFlow()

    private val turboJobs = ConcurrentHashMap<Int, Job>()
    private val mousePulseJobs = ConcurrentHashMap<Int, Job>()
    @Volatile private var lastGamepadPackedState: Long = Long.MIN_VALUE
    @Volatile private var lastGamepadButtonsState: Int = -1

    @Volatile private var isFrozen = false
    @Volatile private var isForegroundActive = true
    @Volatile private var lastSwitchTime = 0L
    @Volatile private var lastCoalescedLogTime = 0L
    private val residualLock = Any()
    @Volatile private var lastMotionUptimeMs = 0L
    @Volatile private var residualDx = 0f
    @Volatile private var residualDy = 0f
    @Volatile private var residualWheelV = 0f
    @Volatile private var residualWheelH = 0f
    @Volatile private var touchRightStickX = 0f
    @Volatile private var touchRightStickY = 0f
    @Volatile private var gyroRightStickX = 0f
    @Volatile private var gyroRightStickY = 0f
    private val capsLockSync = Any()

    companion object {
        private const val SWITCH_COOLDOWN_MS = 150L
        private const val MAX_RECENT_EVENTS = 40
    }

    enum class SwipeDirection {
        UP, DOWN, LEFT, RIGHT
    }

    init {
        transport.setDescriptorProfile(loadedInitialSettings.hidDescriptorProfile)
        scope.launch {
            var wasConnected = transport.connectionStatus.value == HidConnectionStatus.CONNECTED
            transport.connectionStatus.collect { status ->
                val isConnected = status == HidConnectionStatus.CONNECTED
                if (wasConnected && !isConnected) {
                    resetLocalStateOnDisconnect()
                } else if (isConnected) {
                    syncSensorState()
                }
                wasConnected = isConnected
            }
        }
        stateMachine.setCapsLockState((transport.keyboardLedState.value and 0x02) != 0)
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            transport.keyboardLedState.drop(1).collect { ledByte ->
                synchronized(capsLockSync) {
                    if (transport.keyboardLedState.value == ledByte) {
                        stateMachine.setCapsLockState((ledByte and 0x02) != 0)
                    }
                }
            }
        }
    }

    private fun currentDensity(): Float {
        return try {
            Resources.getSystem().displayMetrics.density.takeIf { it > 0f } ?: 3f
        } catch (_: Exception) {
            3f
        }
    }

    private fun currentUptime(): Long {
        return try {
            val uptime = SystemClock.uptimeMillis()
            if (uptime > 0L) uptime else System.currentTimeMillis()
        } catch (_: Throwable) {
            System.currentTimeMillis()
        }
    }

    private fun isCurrent(epoch: Long): Boolean = epoch == inputEpoch.get() && !isFrozen

    fun flushPendingSettings() {
        settingsRepository.flushPending(settings)
    }

    fun resetSettingsToDefaults() {
        settings = settingsRepository.resetToDefaults(settings)
        flushPendingSettings()
    }

    fun clearRecentEvents() {
        _recentEvents.value = emptyList()
    }

    fun syncSensorState() {
        val controller = sensorController ?: return
        val isConnected = transport.connectionStatus.value == HidConnectionStatus.CONNECTED
        val modeSupportsGyro = _activeMode.value == DeviceModeType.MOUSE ||
            _activeMode.value == DeviceModeType.GAMEPAD
        if (isForegroundActive && isConnected && !isFrozen && settings.gyroEnabled && modeSupportsGyro) {
            controller.start()
        } else {
            controller.stop()
        }
    }

    private fun resetLocalStateOnDisconnect() {
        inputEpoch.incrementAndGet()
        clearTransientState(clearLatches = true)
    }

    private fun clearTransientState(clearLatches: Boolean) {
        cancelAllTimers()
        inertiaScroller.cancel()
        sensorController?.stop()
        synchronized(residualLock) {
            residualDx = 0f
            residualDy = 0f
            residualWheelV = 0f
            residualWheelH = 0f
        }
        lastMotionUptimeMs = 0L
        touchRightStickX = 0f
        touchRightStickY = 0f
        gyroRightStickX = 0f
        gyroRightStickY = 0f
        synchronized(gamepadEmitLock) {
            lastGamepadPackedState = Long.MIN_VALUE
            lastGamepadButtonsState = -1
        }
        if (clearLatches) {
            stateMachine.setCapsLockState(false)
        }
        stateMachine.resetAll(clearLatches = clearLatches)
    }

    fun pauseSensors() {
        isForegroundActive = false
        gyroRightStickX = 0f
        gyroRightStickY = 0f
        sensorController?.stop()
    }

    fun resumeSensors() {
        isForegroundActive = true
        syncSensorState()
    }

    fun shouldRejectTouch(event: MotionEvent, viewWidth: Float, viewHeight: Float): Boolean {
        touchFilter.palmRejectionEnabled = settings.palmRejectionEnabled
        touchFilter.edgeGuardBandPx = settings.edgeGuardBandDp * currentDensity()
        return touchFilter.shouldRejectEvent(event, viewWidth, viewHeight)
    }

    private fun logEvent(type: InputEventType, payload: InputPayload, priority: EventPriority, flags: Int = 0) {
        val now = currentUptime()
        if (priority == EventPriority.P2_COALESCING || priority == EventPriority.P3_DISCARDABLE) {
            if (now - lastCoalescedLogTime < 180L) {
                return
            }
            lastCoalescedLogTime = now
        }
        val event = UnifiedEvent(
            sessionId = sessionId,
            sequence = sequenceCounter.incrementAndGet(),
            timestamp = now,
            modeId = _activeMode.value.id,
            type = type,
            payload = payload,
            priority = priority,
            flags = flags
        )
        _recentEvents.update { current ->
            (listOf(event) + current).take(MAX_RECENT_EVENTS)
        }
    }

    // =========================================================================
    // MODE SWITCHING TRANSACTION
    // =========================================================================
    fun switchMode(targetMode: DeviceModeType, onComplete: (() -> Unit)? = null) {
        val now = currentUptime()
        if (now - lastSwitchTime < SWITCH_COOLDOWN_MS) {
            Log.d(tag, "Switch rejected: in cooldown window")
            return
        }
        lastSwitchTime = now

        scope.launch {
            switchMutex.withLock {
                inputEpoch.incrementAndGet()
                _isSwitching.value = true
                try {
                    isFrozen = true
                    clearTransientState(clearLatches = false)
                    transport.releaseAll()
                    logEvent(InputEventType.RELEASE_ALL, InputPayload.Empty, EventPriority.P0_CRITICAL, UnifiedEvent.FLAG_IS_RELEASE)

                    _activeMode.value = targetMode
                    settings = settings.copy(lastSelectedMode = targetMode)

                    delay(50)

                    isFrozen = false
                    syncSensorState()
                    lastSwitchTime = currentUptime()
                } finally {
                    _isSwitching.value = false
                    onComplete?.invoke()
                }
            }
        }
    }

    private fun cancelAllTimers() {
        turboJobs.values.forEach { it.cancel() }
        turboJobs.clear()
        mousePulseJobs.values.forEach { it.cancel() }
        mousePulseJobs.clear()
    }

    // =========================================================================
    // EMERGENCY CLEAR ALL (P0 Fail-Safe)
    // =========================================================================
    fun emergencyClearAll(clearLatches: Boolean = true) {
        inputEpoch.incrementAndGet()
        clearTransientState(clearLatches = clearLatches)
        transport.releaseAll()
        logEvent(InputEventType.RELEASE_ALL, InputPayload.Empty, EventPriority.P0_CRITICAL, UnifiedEvent.FLAG_IS_RELEASE)
    }

    // =========================================================================
    // MOUSE OPERATIONS
    // =========================================================================
    fun sendMouseMotion(dx: Float, dy: Float) {
        if (isFrozen) return

        val nowMs = currentUptime()
        val dtMs = (nowMs - lastMotionUptimeMs).coerceIn(1L, 64L)
        lastMotionUptimeMs = nowMs
        val speedPxPerMs = sqrt(dx * dx + dy * dy) / dtMs

        var scaledDx = dx * settings.mouseSensitivity
        var scaledDy = dy * settings.mouseSensitivity
        if (settings.mouseAcceleration) {
            val factor = if (speedPxPerMs <= 0.25f) {
                1.0f
            } else {
                (1.0f + (speedPxPerMs - 0.25f) * 0.22f).coerceAtMost(2.2f)
            }
            scaledDx *= factor
            scaledDy *= factor
        }

        var remDx: Int
        var remDy: Int
        synchronized(residualLock) {
            val totalDx = (scaledDx + residualDx).coerceIn(-508f, 508f)
            val totalDy = (scaledDy + residualDy).coerceIn(-508f, 508f)
            remDx = totalDx.toInt()
            remDy = totalDy.toInt()
            residualDx = totalDx - remDx
            residualDy = totalDy - remDy
        }
        if (remDx == 0 && remDy == 0) return

        val buttons = stateMachine.getMouseButtons()
        val loggedDx = remDx.toFloat()
        val loggedDy = remDy.toFloat()
        while (remDx != 0 || remDy != 0) {
            val stepDx = remDx.coerceIn(-127, 127)
            val stepDy = remDy.coerceIn(-127, 127)
            remDx -= stepDx
            remDy -= stepDy
            val report = HidReportBuilder.buildMouseReport(buttons, stepDx, stepDy, 0, 0)
            transport.sendReport(HidConstants.REPORT_ID_MOUSE, report)
        }

        logEvent(
            InputEventType.RELATIVE_POINTER,
            InputPayload.PointerMotion(loggedDx, loggedDy, buttons),
            EventPriority.P2_COALESCING,
            UnifiedEvent.FLAG_IS_COALESCEABLE
        )
    }

    fun pulseMouseButton(btnMask: Int, holdMs: Long = 30L) {
        if (isFrozen) return
        val epoch = inputEpoch.get()
        val hadPendingPulse = mousePulseJobs.remove(btnMask)?.let {
            it.cancel()
            true
        } ?: false
        if (hadPendingPulse && (stateMachine.getMouseButtons() and btnMask) != 0) {
            emitMouseButtonReport(btnMask, false)
        }
        emitMouseButtonReport(btnMask, true)
        val job = scope.launch {
            delay(holdMs)
            if (!isCurrent(epoch)) return@launch
            emitMouseButtonReport(btnMask, false)
        }
        mousePulseJobs[btnMask] = job
        job.invokeOnCompletion {
            mousePulseJobs.remove(btnMask, job)
        }
    }

    fun sendMouseButton(btnMask: Int, isDown: Boolean) {
        if (isFrozen) return
        val hadPendingPulse = mousePulseJobs.remove(btnMask)?.let {
            it.cancel()
            true
        } ?: false
        if (isDown && hadPendingPulse && (stateMachine.getMouseButtons() and btnMask) != 0) {
            emitMouseButtonReport(btnMask, false)
        }
        emitMouseButtonReport(btnMask, isDown)
    }

    private fun emitMouseButtonReport(btnMask: Int, isDown: Boolean) {
        val currentButtons = stateMachine.setMouseButton(btnMask, isDown)
        val report = HidReportBuilder.buildMouseReport(currentButtons, 0, 0, 0, 0)
        transport.sendReport(HidConstants.REPORT_ID_MOUSE, report)

        logEvent(
            if (isDown) InputEventType.BUTTON_DOWN else InputEventType.BUTTON_UP,
            InputPayload.ButtonAction(btnMask, isDown),
            if (isDown) EventPriority.P1_RELIABLE else EventPriority.P0_CRITICAL,
            if (!isDown) UnifiedEvent.FLAG_IS_RELEASE else 0
        )
    }

    fun clearWheelResiduals() {
        synchronized(residualLock) {
            residualWheelV = 0f
            residualWheelH = 0f
        }
    }

    fun onTouchGestureEnd(keepWheelResidual: Boolean = false) {
        synchronized(residualLock) {
            residualDx = 0f
            residualDy = 0f
            if (!keepWheelResidual) {
                residualWheelV = 0f
                residualWheelH = 0f
            }
        }
    }

    fun sendMouseWheel(vScroll: Float, hScroll: Float = 0f, isFling: Boolean = false): Boolean {
        if (isFrozen) return false
        val speed = settings.scrollSpeed
        val scaledV = vScroll * speed
        val scaledH = hScroll * speed
        val dir = if (settings.naturalScrolling) 1 else -1
        var v = 0
        var h = 0
        synchronized(residualLock) {
            val totalV = (scaledV * dir + residualWheelV).coerceIn(-127f, 127f)
            val totalH = (scaledH * dir + residualWheelH).coerceIn(-127f, 127f)
            v = totalV.toInt().coerceIn(-127, 127)
            h = totalH.toInt().coerceIn(-127, 127)
            residualWheelV = totalV - v
            residualWheelH = totalH - h
        }
        if (v == 0 && h == 0) return false

        val buttons = stateMachine.getMouseButtons()
        val report = HidReportBuilder.buildMouseReport(buttons, 0, 0, v, h)
        transport.sendReport(HidConstants.REPORT_ID_MOUSE, report)

        val flags = UnifiedEvent.FLAG_IS_COALESCEABLE or
            (if (isFling) UnifiedEvent.FLAG_IS_FLING else 0) or
            (if (settings.naturalScrolling) UnifiedEvent.FLAG_IS_NATURAL_SCROLL else 0)

        logEvent(
            InputEventType.SCROLL,
            InputPayload.ScrollMotion(h.toFloat(), v.toFloat()),
            EventPriority.P2_COALESCING,
            flags
        )
        return true
    }

    // =========================================================================
    // KEYBOARD OPERATIONS
    // =========================================================================
    fun sendKey(hidUsage: Int, isDown: Boolean) {
        if (isFrozen) return

        val wasAlreadyDown = stateMachine.getActiveKeys().contains(hidUsage)
        if (isDown && wasAlreadyDown) {
            stateMachine.setKey(hidUsage, false)
            val releaseReport = HidReportBuilder.buildKeyboardReport(stateMachine.getModifiers(), stateMachine.getActiveKeys())
            transport.sendReport(HidConstants.REPORT_ID_KEYBOARD, releaseReport)
        }
        if (hidUsage == HidConstants.KEY_CAPS_LOCK && isDown && !wasAlreadyDown) {
            synchronized(capsLockSync) {
                stateMachine.toggleCapsLockState()
                val activeKeys = stateMachine.setKey(hidUsage, isDown)
                val modifiers = stateMachine.getModifiers()
                val report = HidReportBuilder.buildKeyboardReport(modifiers, activeKeys)
                transport.sendReport(HidConstants.REPORT_ID_KEYBOARD, report)
            }
        } else {
            val activeKeys = stateMachine.setKey(hidUsage, isDown)
            val modifiers = stateMachine.getModifiers()
            val report = HidReportBuilder.buildKeyboardReport(modifiers, activeKeys)
            transport.sendReport(HidConstants.REPORT_ID_KEYBOARD, report)
        }
        val activeKeys = stateMachine.getActiveKeys()
        val modifiers = stateMachine.getModifiers()

        val flags = if (!isDown) UnifiedEvent.FLAG_IS_RELEASE else 0
        logEvent(
            if (isDown) InputEventType.KEY_DOWN else InputEventType.KEY_UP,
            InputPayload.KeyAction(hidUsage, modifiers, isDown),
            if (isDown) EventPriority.P1_RELIABLE else EventPriority.P0_CRITICAL,
            flags
        )

        if (isDown && settings.modifierKeyMode == ModifierKeyMode.ONE_SHOT) {
            stateMachine.clearOneShotModifiers(forceClearLatched = true)
        } else if (!isDown) {
            val prevMod = stateMachine.getModifiers()
            val newMod = stateMachine.clearOneShotModifiers(
                forceClearLatched = (settings.modifierKeyMode == ModifierKeyMode.ONE_SHOT)
            )
            if (newMod != prevMod) {
                val modReport = HidReportBuilder.buildKeyboardReport(newMod, stateMachine.getActiveKeys())
                transport.sendReport(HidConstants.REPORT_ID_KEYBOARD, modReport)
            }
        }
    }

    fun sendKeyboardKey(hidUsage: Int, isDown: Boolean) = sendKey(hidUsage, isDown)

    fun toggleModifier(modMask: Int): Boolean {
        if (isFrozen) return false
        val latched = stateMachine.toggleModifierLatch(modMask)
        val report = HidReportBuilder.buildKeyboardReport(stateMachine.getModifiers(), stateMachine.getActiveKeys())
        transport.sendReport(HidConstants.REPORT_ID_KEYBOARD, report)
        return latched
    }

    fun setModifierHold(modMask: Int, isDown: Boolean) {
        if (isFrozen) return
        val modifiers = stateMachine.setModifier(modMask, isDown)
        val report = HidReportBuilder.buildKeyboardReport(modifiers, stateMachine.getActiveKeys())
        transport.sendReport(HidConstants.REPORT_ID_KEYBOARD, report)
    }

    private suspend fun emitKeyStroke(
        hidUsage: Int,
        extraModifiers: Int,
        epoch: Long,
        includeBaseModifiers: Boolean = true
    ) {
        if (!isCurrent(epoch)) return
        val baseModifiers = if (includeBaseModifiers) stateMachine.getModifiers() else 0
        val combinedModifiers = baseModifiers or extraModifiers
        val heldKeys = stateMachine.getActiveKeys()

        if (heldKeys.contains(hidUsage)) {
            val preRelease = HidReportBuilder.buildKeyboardReport(baseModifiers, heldKeys - hidUsage)
            transport.sendReport(HidConstants.REPORT_ID_KEYBOARD, preRelease)
        }

        if (hidUsage == HidConstants.KEY_CAPS_LOCK) {
            synchronized(capsLockSync) {
                stateMachine.toggleCapsLockState()
                val downReport = HidReportBuilder.buildKeyboardReport(combinedModifiers, heldKeys + hidUsage)
                transport.sendReport(HidConstants.REPORT_ID_KEYBOARD, downReport)
            }
        } else {
            val downReport = HidReportBuilder.buildKeyboardReport(combinedModifiers, heldKeys + hidUsage)
            transport.sendReport(HidConstants.REPORT_ID_KEYBOARD, downReport)
        }
        logEvent(InputEventType.KEY_DOWN, InputPayload.KeyAction(hidUsage, combinedModifiers, true), EventPriority.P1_RELIABLE)

        delay(20)

        if (!isCurrent(epoch)) return
        if (includeBaseModifiers && settings.modifierKeyMode == ModifierKeyMode.ONE_SHOT) {
            stateMachine.clearOneShotModifiers(forceClearLatched = true)
        }
        val currentModifiers = if (includeBaseModifiers) stateMachine.getModifiers() else 0
        val remainingKeys = stateMachine.getActiveKeys() - hidUsage
        val upReport = HidReportBuilder.buildKeyboardReport(currentModifiers, remainingKeys)
        transport.sendReport(HidConstants.REPORT_ID_KEYBOARD, upReport)
        logEvent(InputEventType.KEY_UP, InputPayload.KeyAction(hidUsage, currentModifiers, false), EventPriority.P0_CRITICAL, UnifiedEvent.FLAG_IS_RELEASE)
    }

    fun sendKeyStroke(hidUsage: Int, extraModifiers: Int = 0) {
        val epoch = inputEpoch.get()
        scope.launch {
            keyStrokeMutex.withLock {
                emitKeyStroke(hidUsage, extraModifiers, epoch, includeBaseModifiers = true)
            }
        }
    }

    fun sendString(text: String) {
        val normalized = KeycodeMapper.normalizeFullWidthPunctuation(text)
        val epoch = inputEpoch.get()
        scope.launch {
            keyStrokeMutex.withLock {
                if (!isCurrent(epoch)) return@withLock
                stateMachine.clearOneShotModifiers(forceClearLatched = true)
                for (char in normalized) {
                    if (!isCurrent(epoch)) return@withLock
                    val stroke = KeycodeMapper.charToKeyStroke(char) ?: continue
                    emitKeyStroke(stroke.hidUsage, stroke.modifiers, epoch, includeBaseModifiers = false)
                    delay(20)
                }
            }
        }
    }

    // =========================================================================
    // GAMEPAD OPERATIONS
    // =========================================================================
    private fun applyStickDeadzone(v: Float): Float {
        val deadzone = settings.stickDeadzone.coerceIn(0f, 0.95f)
        val mag = abs(v)
        if (mag < deadzone) return 0f
        val scaled = ((mag - deadzone) / (1f - deadzone)).coerceIn(0f, 1f)
        return if (v > 0f) scaled else -scaled
    }

    fun sendGamepadLeftStick(x: Float, y: Float) {
        if (isFrozen) return
        val filteredLx = applyStickDeadzone(x)
        val filteredLy = applyStickDeadzone(y)
        if (!stateMachine.setGamepadLeftStick(filteredLx, filteredLy)) return
        val (rx, ry) = stateMachine.getGamepadRightStick()
        if (emitGamepadReport()) {
            logEvent(
                InputEventType.AXIS_MOTION,
                InputPayload.GamepadAxes(filteredLx, filteredLy, rx, ry),
                EventPriority.P2_COALESCING,
                UnifiedEvent.FLAG_IS_COALESCEABLE
            )
        }
    }

    fun sendGamepadRightStick(x: Float, y: Float) {
        if (isFrozen) return
        touchRightStickX = applyStickDeadzone(x)
        touchRightStickY = applyStickDeadzone(y)
        updateCombinedRightStick()
    }

    private fun updateCombinedRightStick() {
        if (isFrozen) return
        val combinedRx = (touchRightStickX + gyroRightStickX).coerceIn(-1f, 1f)
        val combinedRy = (touchRightStickY + gyroRightStickY).coerceIn(-1f, 1f)
        if (!stateMachine.setGamepadRightStick(combinedRx, combinedRy)) return
        val (lx, ly) = stateMachine.getGamepadLeftStick()
        if (emitGamepadReport()) {
            logEvent(
                InputEventType.AXIS_MOTION,
                InputPayload.GamepadAxes(lx, ly, combinedRx, combinedRy),
                EventPriority.P2_COALESCING,
                UnifiedEvent.FLAG_IS_COALESCEABLE
            )
        }
    }

    fun sendGamepadSticks(lx: Float, ly: Float, rx: Float = 0f, ry: Float = 0f) {
        if (isFrozen) return
        val filteredLx = applyStickDeadzone(lx)
        val filteredLy = applyStickDeadzone(ly)
        val filteredRx = applyStickDeadzone(rx)
        val filteredRy = applyStickDeadzone(ry)
        touchRightStickX = filteredRx
        touchRightStickY = filteredRy

        stateMachine.setGamepadLeftStick(filteredLx, filteredLy)
        stateMachine.setGamepadRightStick(
            (filteredRx + gyroRightStickX).coerceIn(-1f, 1f),
            (filteredRy + gyroRightStickY).coerceIn(-1f, 1f)
        )
        emitGamepadReport()

        logEvent(
            InputEventType.AXIS_MOTION,
            InputPayload.GamepadAxes(filteredLx, filteredLy, filteredRx, filteredRy),
            EventPriority.P2_COALESCING,
            UnifiedEvent.FLAG_IS_COALESCEABLE
        )
    }

    fun sendGamepadHat(hat: Byte) {
        if (isFrozen) return
        stateMachine.setGamepadHat(hat)
        emitGamepadReport()
    }

    fun sendGamepadTriggers(lt: Float, rt: Float) {
        if (isFrozen) return
        val clampedLt = lt.coerceIn(0f, 1f)
        val clampedRt = rt.coerceIn(0f, 1f)
        stateMachine.setGamepadTriggers(clampedLt, clampedRt)
        stateMachine.setGamepadButton(HidConstants.GAMEPAD_BTN_LT, clampedLt >= 0.5f)
        stateMachine.setGamepadButton(HidConstants.GAMEPAD_BTN_RT, clampedRt >= 0.5f)
        emitGamepadReport()
    }

    fun sendGamepadLeftTrigger(lt: Float) {
        val (_, rt) = stateMachine.getGamepadTriggers()
        sendGamepadTriggers(lt, rt)
    }

    fun sendGamepadRightTrigger(rt: Float) {
        val (lt, _) = stateMachine.getGamepadTriggers()
        sendGamepadTriggers(lt, rt)
    }

    fun sendGamepadButton(btnMask: Int, isDown: Boolean, isTurbo: Boolean = false) {
        if (isFrozen) return

        if (!isDown && (isTurbo || turboJobs.containsKey(btnMask))) {
            stopTurbo(btnMask)
            logEvent(
                InputEventType.BUTTON_UP,
                InputPayload.ButtonAction(btnMask, false),
                EventPriority.P0_CRITICAL,
                UnifiedEvent.FLAG_IS_RELEASE
            )
            return
        }

        if (!isTurbo && turboJobs.containsKey(btnMask)) {
            stopTurbo(btnMask)
        }

        if (isTurbo && isDown) {
            startTurbo(btnMask)
            return
        }

        stateMachine.setGamepadButton(btnMask, isDown)
        emitGamepadReport()

        logEvent(
            if (isDown) InputEventType.BUTTON_DOWN else InputEventType.BUTTON_UP,
            InputPayload.ButtonAction(btnMask, isDown),
            if (isDown) EventPriority.P1_RELIABLE else EventPriority.P0_CRITICAL,
            if (!isDown) UnifiedEvent.FLAG_IS_RELEASE else 0
        )
    }

    private fun startTurbo(btnMask: Int) {
        stopTurbo(btnMask)
        val intervalMs = (1000L / settings.turboFrequencyHz.coerceAtLeast(1)).coerceAtLeast(20L)
        val epoch = inputEpoch.get()
        turboJobs[btnMask] = scope.launch {
            while (isCurrent(epoch) && isActive) {
                if (!isActive) break
                stateMachine.setGamepadButton(btnMask, true)
                emitGamepadReport()
                haptics.performTurboPulseHaptic()
                delay(intervalMs / 2)
                if (!isCurrent(epoch) || !isActive) break
                stateMachine.setGamepadButton(btnMask, false)
                emitGamepadReport()
                delay(intervalMs / 2)
            }
            stateMachine.setGamepadButton(btnMask, false)
            emitGamepadReport()
        }
    }

    private fun stopTurbo(btnMask: Int) {
        turboJobs.remove(btnMask)?.cancel()
        stateMachine.setGamepadButton(btnMask, false)
        emitGamepadReport()
    }

    private fun emitGamepadReport(): Boolean {
        synchronized(gamepadEmitLock) {
            val (lx, ly) = stateMachine.getGamepadLeftStick()
            val (rx, ry) = stateMachine.getGamepadRightStick()
            val (lt, rt) = stateMachine.getGamepadTriggers()
            val buttons = stateMachine.getGamepadButtons()
            val hat = stateMachine.getGamepadHat()

            val report = HidReportBuilder.buildGamepadReport(
                buttons = buttons,
                hat = hat,
                leftStickX = lx,
                leftStickY = ly,
                rightStickX = rx,
                rightStickY = ry,
                triggerL = lt,
                triggerR = rt
            )
            var packed = 0L
            for (i in 0..6) {
                packed = (packed shl 8) or (report[i].toLong() and 0xFFL)
            }
            if (packed == lastGamepadPackedState && buttons == lastGamepadButtonsState) {
                return false
            }
            lastGamepadPackedState = packed
            lastGamepadButtonsState = buttons
            transport.sendReport(HidConstants.REPORT_ID_GAMEPAD, report)
            return true
        }
    }

    // =========================================================================
    // CONSUMER CONTROL OPERATIONS
    // =========================================================================
    fun sendConsumerKey(mask: Int, isDown: Boolean) {
        if (isFrozen) return
        val current = stateMachine.setConsumerButton(mask, isDown)
        val report = HidReportBuilder.buildConsumerReport(current)
        transport.sendReport(HidConstants.REPORT_ID_CONSUMER, report)

        logEvent(
            if (isDown) InputEventType.BUTTON_DOWN else InputEventType.BUTTON_UP,
            InputPayload.ButtonAction(mask, isDown),
            if (isDown) EventPriority.P1_RELIABLE else EventPriority.P0_CRITICAL,
            if (!isDown) UnifiedEvent.FLAG_IS_RELEASE else 0
        )
    }

    fun pulseConsumerKey(mask: Int) {
        val epoch = inputEpoch.get()
        scope.launch {
            if (!isCurrent(epoch)) return@launch
            sendConsumerKey(mask, true)
            delay(50)
            if (!isCurrent(epoch)) return@launch
            sendConsumerKey(mask, false)
        }
    }

    fun cleanup() {
        flushPendingSettings()
        cancelAllTimers()
        scope.cancel()
        sensorController?.stop()
    }

    // =========================================================================
    // CROSS-PLATFORM SYSTEM NAVIGATION & MOBILE GESTURE MACROS
    // =========================================================================
    fun performNavigateBack() = shortcutRouter.performNavigateBack()
    fun performNavigateHome() = shortcutRouter.performNavigateHome()
    fun performAppSwitch() = shortcutRouter.performAppSwitch()
    fun performToggleSoftKeyboard() = shortcutRouter.performToggleSoftKeyboard()
    fun performSystemSearch() = shortcutRouter.performSystemSearch()
    fun performScreenshot() = shortcutRouter.performScreenshot()
    fun performLockScreen() = shortcutRouter.performLockScreen()
    fun performCameraShutter() = shortcutRouter.performCameraShutter()

    fun performMobileSwipeGesture(direction: SwipeDirection) {
        if (isFrozen) return
        macroRunner.performSwipe(direction, inputEpoch.get())
    }

    fun performDoubleTapLike() {
        if (isFrozen) return
        macroRunner.performDoubleTapLike(inputEpoch.get())
    }
}
