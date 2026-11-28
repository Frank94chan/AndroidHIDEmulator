package io.github.frank94chan.androidhidemulator.engine

import io.github.frank94chan.androidhidemulator.hid.HidConstants
import io.github.frank94chan.androidhidemulator.hid.HidReportBuilder
import io.github.frank94chan.androidhidemulator.transport.TransportAdapter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Serialized mobile touch-drag swipe and double-tap-like macro runner with fail-safe
 * button release guarantees even under rapid re-taps, mode switches, or cancellation.
 */
internal class MobileMacroRunner(
    private val scope: CoroutineScope,
    private val stateMachine: InputStateMachine,
    private val transport: TransportAdapter,
    private val isCurrent: (Long) -> Boolean,
    private val emitMouseButton: (btnMask: Int, isDown: Boolean) -> Unit
) {
    private val macroMutex = Mutex()

    fun performSwipe(direction: InputEngine.SwipeDirection, epoch: Long) {
        scope.launch {
            macroMutex.withLock {
                if (!isCurrent(epoch)) return@withLock
                val (stepDx, stepDy) = when (direction) {
                    InputEngine.SwipeDirection.UP -> 0 to -46
                    InputEngine.SwipeDirection.DOWN -> 0 to 46
                    InputEngine.SwipeDirection.LEFT -> -48 to 0
                    InputEngine.SwipeDirection.RIGHT -> 48 to 0
                }
                val steps = 6
                var leftDown = false
                try {
                    emitMouseButton(HidConstants.MOUSE_BTN_LEFT, true)
                    leftDown = true
                    delay(14)

                    repeat(steps) {
                        if (!isCurrent(epoch)) return@withLock
                        val buttons = stateMachine.getMouseButtons()
                        transport.sendReport(
                            HidConstants.REPORT_ID_MOUSE,
                            HidReportBuilder.buildMouseReport(buttons, stepDx, stepDy, 0, 0)
                        )
                        delay(14)
                    }

                    if (!isCurrent(epoch)) return@withLock
                    emitMouseButton(HidConstants.MOUSE_BTN_LEFT, false)
                    leftDown = false
                    delay(35)

                    repeat(steps) {
                        if (!isCurrent(epoch)) return@withLock
                        val buttons = stateMachine.getMouseButtons()
                        transport.sendReport(
                            HidConstants.REPORT_ID_MOUSE,
                            HidReportBuilder.buildMouseReport(buttons, -stepDx, -stepDy, 0, 0)
                        )
                        delay(10)
                    }
                } finally {
                    if (leftDown && (stateMachine.getMouseButtons() and HidConstants.MOUSE_BTN_LEFT) != 0) {
                        emitMouseButton(HidConstants.MOUSE_BTN_LEFT, false)
                    }
                }
            }
        }
    }

    fun performDoubleTapLike(epoch: Long) {
        scope.launch {
            macroMutex.withLock {
                if (!isCurrent(epoch)) return@withLock
                var leftDown = false
                try {
                    emitMouseButton(HidConstants.MOUSE_BTN_LEFT, true)
                    leftDown = true
                    delay(25)
                    if (!isCurrent(epoch)) return@withLock
                    emitMouseButton(HidConstants.MOUSE_BTN_LEFT, false)
                    leftDown = false
                    delay(55)
                    if (!isCurrent(epoch)) return@withLock
                    emitMouseButton(HidConstants.MOUSE_BTN_LEFT, true)
                    leftDown = true
                    delay(25)
                    if (!isCurrent(epoch)) return@withLock
                    emitMouseButton(HidConstants.MOUSE_BTN_LEFT, false)
                    leftDown = false
                } finally {
                    if (leftDown && (stateMachine.getMouseButtons() and HidConstants.MOUSE_BTN_LEFT) != 0) {
                        emitMouseButton(HidConstants.MOUSE_BTN_LEFT, false)
                    }
                }
            }
        }
    }
}

