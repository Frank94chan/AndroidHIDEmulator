package io.github.frank94chan.androidhidemulator.engine

import io.github.frank94chan.androidhidemulator.hid.HidConstants
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * State snapshot representing the volatile and latch state of all input devices.
 */
data class InputStateSnapshot(
    val mouseButtons: Int = 0,
    val keyboardModifiers: Int = 0,
    val keyboardActiveKeys: Set<Int> = emptySet(),
    val latchedModifiers: Set<Int> = emptySet(),
    val capsLockOn: Boolean = false,
    val gamepadButtons: Int = 0,
    val gamepadHat: Byte = HidConstants.HAT_CENTER,
    val gamepadLeftStickX: Float = 0f,
    val gamepadLeftStickY: Float = 0f,
    val gamepadRightStickX: Float = 0f,
    val gamepadRightStickY: Float = 0f,
    val gamepadTriggerL: Float = 0f,
    val gamepadTriggerR: Float = 0f,
    val consumerButtons: Int = 0
)

/**
 * Thread-safe centralized input state tracker with Fail-Safe release.
 */
class InputStateMachine {

    // Mouse state
    private val mouseButtons = AtomicInteger(0)

    // Keyboard state
    private val keyboardModifiers = AtomicInteger(0)
    private val heldModifiers = AtomicInteger(0)
    private val keyboardKeys = CopyOnWriteArraySet<Int>()
    private val modifierLatch = ConcurrentHashMap<Int, Boolean>()
    private val capsLockState = AtomicBoolean(false)

    // Cached immutable sets to avoid re-allocating HashSets on 120Hz gamepad/mouse updates
    @Volatile private var cachedActiveKeys: Set<Int> = emptySet()
    @Volatile private var cachedLatchedModifiers: Set<Int> = emptySet()

    private fun syncEffectiveModifiers(): Int {
        var latchedMask = 0
        val latchedSet = HashSet<Int>(4)
        for ((mask, isLatched) in modifierLatch) {
            if (isLatched) {
                latchedMask = latchedMask or mask
                latchedSet.add(mask)
            }
        }
        cachedLatchedModifiers = if (latchedSet.isEmpty()) emptySet() else latchedSet
        val combined = heldModifiers.get() or latchedMask
        keyboardModifiers.set(combined)
        return combined
    }

    // Gamepad state
    private val gamepadButtons = AtomicInteger(0)
    @Volatile private var gamepadHat: Byte = HidConstants.HAT_CENTER
    @Volatile private var gamepadLeftStickX = 0f
    @Volatile private var gamepadLeftStickY = 0f
    @Volatile private var gamepadRightStickX = 0f
    @Volatile private var gamepadRightStickY = 0f
    @Volatile private var gamepadTriggerL = 0f
    @Volatile private var gamepadTriggerR = 0f

    // Consumer state
    private val consumerButtons = AtomicInteger(0)

    // Reactive state snapshot flow for UI & diagnostics
    private val _snapshotFlow = MutableStateFlow(InputStateSnapshot())
    val snapshotFlow: StateFlow<InputStateSnapshot> = _snapshotFlow.asStateFlow()

    private fun publishSnapshot() {
        _snapshotFlow.value = createSnapshot()
    }

    // --- Mouse Operations ---
    fun setMouseButton(buttonMask: Int, isDown: Boolean): Int {
        val prev = mouseButtons.get()
        val updated = if (isDown) {
            mouseButtons.updateAndGet { it or buttonMask }
        } else {
            mouseButtons.updateAndGet { it and buttonMask.inv() }
        }
        if (updated != prev) {
            publishSnapshot()
        }
        return updated
    }

    fun getMouseButtons(): Int = mouseButtons.get()

    // --- Keyboard Operations ---
    fun setKey(hidUsage: Int, isDown: Boolean): Set<Int> {
        val changed = if (isDown) {
            keyboardKeys.add(hidUsage)
        } else {
            keyboardKeys.remove(hidUsage)
        }
        if (changed) {
            cachedActiveKeys = if (keyboardKeys.isEmpty()) emptySet() else keyboardKeys.toSet()
            publishSnapshot()
        }
        return cachedActiveKeys
    }

    fun getActiveKeys(): Set<Int> = cachedActiveKeys

    fun setModifier(modMask: Int, isDown: Boolean): Int {
        val prev = keyboardModifiers.get()
        if (isDown) {
            heldModifiers.updateAndGet { it or modMask }
        } else {
            heldModifiers.updateAndGet { it and modMask.inv() }
        }
        val updated = syncEffectiveModifiers()
        if (updated != prev) {
            publishSnapshot()
        }
        return updated
    }

    fun toggleModifierLatch(modMask: Int): Boolean {
        val current = modifierLatch[modMask] ?: false
        val newStatus = !current
        if (newStatus) {
            modifierLatch[modMask] = true
        } else {
            modifierLatch.remove(modMask)
        }
        syncEffectiveModifiers()
        publishSnapshot()
        return newStatus
    }

    fun clearOneShotModifiers(forceClearLatched: Boolean = false): Int {
        val prev = keyboardModifiers.get()
        val prevLatched = cachedLatchedModifiers
        if (forceClearLatched) {
            modifierLatch.clear()
        } else {
            val iterator = modifierLatch.entries.iterator()
            while (iterator.hasNext()) {
                if (!iterator.next().value) {
                    iterator.remove()
                }
            }
        }
        val current = syncEffectiveModifiers()
        if (current != prev || cachedLatchedModifiers != prevLatched) {
            publishSnapshot()
        }
        return current
    }

    fun getModifiers(): Int = keyboardModifiers.get()

    fun isModifierLatched(modMask: Int): Boolean = modifierLatch[modMask] ?: false

    fun isCapsLockOn(): Boolean = capsLockState.get()

    fun setCapsLockState(enabled: Boolean): Boolean {
        val changed = capsLockState.getAndSet(enabled) != enabled
        if (changed) {
            publishSnapshot()
        }
        return enabled
    }

    fun toggleCapsLockState(): Boolean {
        while (true) {
            val prev = capsLockState.get()
            val next = !prev
            if (capsLockState.compareAndSet(prev, next)) {
                publishSnapshot()
                return next
            }
        }
    }

    // --- Gamepad Operations ---
    fun setGamepadButton(btnMask: Int, isDown: Boolean): Int {
        val prev = gamepadButtons.get()
        val updated = if (isDown) {
            gamepadButtons.updateAndGet { it or btnMask }
        } else {
            gamepadButtons.updateAndGet { it and btnMask.inv() }
        }
        if (updated != prev) {
            publishSnapshot()
        }
        return updated
    }

    fun getGamepadButtons(): Int = gamepadButtons.get()

    fun setGamepadHat(hat: Byte) {
        if (gamepadHat != hat) {
            gamepadHat = hat
            publishSnapshot()
        }
    }

    fun getGamepadHat(): Byte = gamepadHat

    fun setGamepadLeftStick(x: Float, y: Float): Boolean {
        if (gamepadLeftStickX == x && gamepadLeftStickY == y) return false
        gamepadLeftStickX = x
        gamepadLeftStickY = y
        publishSnapshot()
        return true
    }

    fun getGamepadLeftStick(): Pair<Float, Float> = Pair(gamepadLeftStickX, gamepadLeftStickY)

    fun setGamepadRightStick(x: Float, y: Float): Boolean {
        if (gamepadRightStickX == x && gamepadRightStickY == y) return false
        gamepadRightStickX = x
        gamepadRightStickY = y
        publishSnapshot()
        return true
    }

    fun getGamepadRightStick(): Pair<Float, Float> = Pair(gamepadRightStickX, gamepadRightStickY)

    fun setGamepadTriggers(left: Float, right: Float): Boolean {
        if (gamepadTriggerL == left && gamepadTriggerR == right) return false
        gamepadTriggerL = left
        gamepadTriggerR = right
        publishSnapshot()
        return true
    }

    fun getGamepadTriggers(): Pair<Float, Float> = Pair(gamepadTriggerL, gamepadTriggerR)

    // --- Consumer Operations ---
    fun setConsumerButton(btnMask: Int, isDown: Boolean): Int {
        val prev = consumerButtons.get()
        val updated = if (isDown) {
            consumerButtons.updateAndGet { it or btnMask }
        } else {
            consumerButtons.updateAndGet { it and btnMask.inv() }
        }
        if (updated != prev) {
            publishSnapshot()
        }
        return updated
    }

    fun getConsumerButtons(): Int = consumerButtons.get()

    // --- Snapshot & Fail-Safe Release ---
    fun createSnapshot(): InputStateSnapshot {
        return InputStateSnapshot(
            mouseButtons = mouseButtons.get(),
            keyboardModifiers = keyboardModifiers.get(),
            keyboardActiveKeys = cachedActiveKeys,
            latchedModifiers = cachedLatchedModifiers,
            capsLockOn = capsLockState.get(),
            gamepadButtons = gamepadButtons.get(),
            gamepadHat = gamepadHat,
            gamepadLeftStickX = gamepadLeftStickX,
            gamepadLeftStickY = gamepadLeftStickY,
            gamepadRightStickX = gamepadRightStickX,
            gamepadRightStickY = gamepadRightStickY,
            gamepadTriggerL = gamepadTriggerL,
            gamepadTriggerR = gamepadTriggerR,
            consumerButtons = consumerButtons.get()
        )
    }

    /**
     * Resets all down states to zero (P0 Fail-safe).
     * Modifiers latches are also cleared on emergency clear.
     */
    fun resetAll(clearLatches: Boolean = true) {
        mouseButtons.set(0)
        keyboardKeys.clear()
        cachedActiveKeys = emptySet()
        heldModifiers.set(0)
        if (clearLatches) {
            modifierLatch.clear()
            cachedLatchedModifiers = emptySet()
        }
        syncEffectiveModifiers()
        gamepadButtons.set(0)
        gamepadHat = HidConstants.HAT_CENTER
        gamepadLeftStickX = 0f
        gamepadLeftStickY = 0f
        gamepadRightStickX = 0f
        gamepadRightStickY = 0f
        gamepadTriggerL = 0f
        gamepadTriggerR = 0f
        consumerButtons.set(0)
        publishSnapshot()
    }
}
