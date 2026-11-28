package io.github.frank94chan.androidhidemulator.model

/**
 * Orientation constraint for layouts.
 */
enum class LayoutOrientation {
    PORTRAIT,
    LANDSCAPE,
    ANY
}

/**
 * Standard device modes supported by the multi-modal simulator.
 * - MOUSE ("键鼠一体": Unified Touchpad + Multi-Group Portrait Keyboard), KEYBOARD, & PRESENTER
 *   all operate in PORTRAIT so the user never has to rotate the phone when switching between pointer and typing.
 * - Only GAMEPAD uses LANDSCAPE for two-hand horizontal grip ergonomics.
 */
enum class DeviceModeType(
    val id: String,
    val displayName: String,
    val preferredOrientation: LayoutOrientation
) {
    MOUSE("mode_mouse", "键鼠一体", LayoutOrientation.PORTRAIT),
    KEYBOARD("mode_keyboard", "全屏键盘", LayoutOrientation.PORTRAIT),
    GAMEPAD("mode_gamepad", "手柄", LayoutOrientation.LANDSCAPE),
    PRESENTER("mode_presenter", "演示/媒体", LayoutOrientation.PORTRAIT);

    companion object {
        fun fromId(id: String): DeviceModeType {
            if (id == "mode_touchpad" || id.equals("TOUCHPAD", ignoreCase = true) ||
                id == "mode_keyboard" || id.equals("KEYBOARD", ignoreCase = true)
            ) {
                return MOUSE
            }
            return entries.firstOrNull { it.id == id || it.name.equals(id, ignoreCase = true) } ?: MOUSE
        }
    }
}
