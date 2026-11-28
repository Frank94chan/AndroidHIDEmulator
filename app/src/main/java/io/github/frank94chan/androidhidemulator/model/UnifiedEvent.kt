package io.github.frank94chan.androidhidemulator.model

/**
 * Unified Event Types emitted by [io.github.frank94chan.androidhidemulator.engine.InputEngine].
 */
enum class InputEventType {
    RELATIVE_POINTER,   // Mouse/Touchpad dx, dy
    KEY_DOWN,           // Keyboard key pressed
    KEY_UP,             // Keyboard key released
    BUTTON_DOWN,        // Mouse, Gamepad, or Consumer button pressed
    BUTTON_UP,          // Mouse, Gamepad, or Consumer button released
    AXIS_MOTION,        // Gamepad sticks, triggers
    SCROLL,             // Relative wheel / pan scroll event
    RELEASE_ALL         // Fail-safe release all active keys and buttons
}

/**
 * Event priority classes for telemetry & queueing semantics.
 */
enum class EventPriority {
    P0_CRITICAL,    // Release events (key up, button up, releaseAll). NEVER dropped.
    P1_RELIABLE,    // Key down, button down. Reliable, sequential.
    P2_COALESCING,  // Relative motion, axis states, scroll.
    P3_DISCARDABLE  // High-rate inertial or sensor traffic.
}

/**
 * Payload interface for Unified Input Events.
 */
sealed interface InputPayload {
    data class PointerMotion(
        val dx: Float,
        val dy: Float,
        val buttons: Int = 0
    ) : InputPayload

    data class ScrollMotion(
        val h: Float,
        val v: Float
    ) : InputPayload

    data class KeyAction(
        val hidUsage: Int,
        val modifiers: Int = 0,
        val isDown: Boolean
    ) : InputPayload

    data class ButtonAction(
        val buttonCode: Int,
        val isDown: Boolean
    ) : InputPayload

    data class GamepadAxes(
        val leftX: Float,      // -1.0 .. +1.0
        val leftY: Float,      // -1.0 .. +1.0
        val rightX: Float = 0f,// -1.0 .. +1.0
        val rightY: Float = 0f,// -1.0 .. +1.0
        val triggerL: Float = 0f, // 0.0 .. 1.0
        val triggerR: Float = 0f, // 0.0 .. 1.0
        val dpadX: Int = 0,    // -1, 0, 1
        val dpadY: Int = 0,    // -1, 0, 1
        val buttonsMask: Int = 0
    ) : InputPayload

    data object Empty : InputPayload
}

/**
 * The Unified Event Model used for diagnostic inspection and priority tracking.
 */
data class UnifiedEvent(
    val sessionId: String,
    val sequence: Long,
    val timestamp: Long,
    val modeId: String,
    val layoutId: String = "default",
    val type: InputEventType,
    val payload: InputPayload,
    val priority: EventPriority = EventPriority.P1_RELIABLE,
    val flags: Int = 0
) {
    companion object {
        const val FLAG_IS_COALESCEABLE = 1 shl 0
        const val FLAG_IS_RELEASE = 1 shl 2
        const val FLAG_IS_FLING = 1 shl 5
        const val FLAG_IS_NATURAL_SCROLL = 1 shl 6
    }
}
