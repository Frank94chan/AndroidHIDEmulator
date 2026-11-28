package io.github.frank94chan.androidhidemulator.hid

object HidConstants {
    // HID Report IDs (Per Bluetooth HID Spec v1.1 Section 3.3.2: Report ID 1 = Keyboard, Report ID 2 = Mouse)
    const val REPORT_ID_KEYBOARD: Byte = 1
    const val REPORT_ID_MOUSE: Byte = 2
    const val REPORT_ID_GAMEPAD: Byte = 3
    const val REPORT_ID_CONSUMER: Byte = 4

    // Mouse Buttons
    const val MOUSE_BTN_LEFT = 1 shl 0
    const val MOUSE_BTN_RIGHT = 1 shl 1
    const val MOUSE_BTN_MIDDLE = 1 shl 2
    const val MOUSE_BTN_BACK = 1 shl 3
    const val MOUSE_BTN_FORWARD = 1 shl 4

    // Keyboard Modifiers
    const val MOD_LCTRL = 1 shl 0
    const val MOD_LSHIFT = 1 shl 1
    const val MOD_LALT = 1 shl 2
    const val MOD_LGUI = 1 shl 3
    const val MOD_RCTRL = 1 shl 4
    const val MOD_RSHIFT = 1 shl 5
    const val MOD_RALT = 1 shl 6
    const val MOD_RGUI = 1 shl 7

    // Common Keyboard HID Usages (Usage Page 0x07)
    const val KEY_NONE = 0x00
    const val KEY_A = 0x04
    const val KEY_B = 0x05
    const val KEY_C = 0x06
    const val KEY_D = 0x07
    const val KEY_E = 0x08
    const val KEY_F = 0x09
    const val KEY_G = 0x0A
    const val KEY_H = 0x0B
    const val KEY_I = 0x0C
    const val KEY_J = 0x0D
    const val KEY_K = 0x0E
    const val KEY_L = 0x0F
    const val KEY_M = 0x10
    const val KEY_N = 0x11
    const val KEY_O = 0x12
    const val KEY_P = 0x13
    const val KEY_Q = 0x14
    const val KEY_R = 0x15
    const val KEY_S = 0x16
    const val KEY_T = 0x17
    const val KEY_U = 0x18
    const val KEY_V = 0x19
    const val KEY_W = 0x1A
    const val KEY_X = 0x1B
    const val KEY_Y = 0x1C
    const val KEY_Z = 0x1D
    const val KEY_1 = 0x1E
    const val KEY_2 = 0x1F
    const val KEY_3 = 0x20
    const val KEY_4 = 0x21
    const val KEY_5 = 0x22
    const val KEY_6 = 0x23
    const val KEY_7 = 0x24
    const val KEY_8 = 0x25
    const val KEY_9 = 0x26
    const val KEY_0 = 0x27
    const val KEY_ENTER = 0x28
    const val KEY_ESCAPE = 0x29
    const val KEY_BACKSPACE = 0x2A
    const val KEY_TAB = 0x2B
    const val KEY_SPACE = 0x2C
    const val KEY_MINUS = 0x2D
    const val KEY_EQUALS = 0x2E
    const val KEY_LEFT_BRACKET = 0x2F
    const val KEY_RIGHT_BRACKET = 0x30
    const val KEY_BACKSLASH = 0x31
    const val KEY_SEMICOLON = 0x33
    const val KEY_APOSTROPHE = 0x34
    const val KEY_GRAVE = 0x35
    const val KEY_COMMA = 0x36
    const val KEY_PERIOD = 0x37
    const val KEY_SLASH = 0x38
    const val KEY_CAPS_LOCK = 0x39
    const val KEY_F1 = 0x3A
    const val KEY_F2 = 0x3B
    const val KEY_F3 = 0x3C
    const val KEY_F4 = 0x3D
    const val KEY_F5 = 0x3E
    const val KEY_F6 = 0x3F
    const val KEY_F7 = 0x40
    const val KEY_F8 = 0x41
    const val KEY_F9 = 0x42
    const val KEY_F10 = 0x43
    const val KEY_F11 = 0x44
    const val KEY_F12 = 0x45
    const val KEY_PRINT_SCREEN = 0x46
    const val KEY_SCROLL_LOCK = 0x47
    const val KEY_PAUSE = 0x48
    const val KEY_INSERT = 0x49
    const val KEY_HOME = 0x4A
    const val KEY_PAGE_UP = 0x4B
    const val KEY_DELETE = 0x4C
    const val KEY_END = 0x4D
    const val KEY_PAGE_DOWN = 0x4E
    const val KEY_RIGHT_ARROW = 0x4F
    const val KEY_LEFT_ARROW = 0x50
    const val KEY_DOWN_ARROW = 0x51
    const val KEY_UP_ARROW = 0x52

    // Gamepad Buttons
    const val GAMEPAD_BTN_A = 1 shl 0
    const val GAMEPAD_BTN_B = 1 shl 1
    const val GAMEPAD_BTN_X = 1 shl 2
    const val GAMEPAD_BTN_Y = 1 shl 3
    const val GAMEPAD_BTN_LB = 1 shl 4
    const val GAMEPAD_BTN_RB = 1 shl 5
    const val GAMEPAD_BTN_LT = 1 shl 6
    const val GAMEPAD_BTN_RT = 1 shl 7
    const val GAMEPAD_BTN_SELECT = 1 shl 8
    const val GAMEPAD_BTN_START = 1 shl 9
    const val GAMEPAD_BTN_L3 = 1 shl 10
    const val GAMEPAD_BTN_R3 = 1 shl 11
    const val GAMEPAD_BTN_HOME = 1 shl 12

    // D-Pad Hat Switch (0 = null/center, 1 = North, 2 = NE, 3 = East, 4 = SE, 5 = South, 6 = SW, 7 = West, 8 = NW)
    const val HAT_CENTER = 0.toByte()
    const val HAT_UP = 1.toByte()
    const val HAT_UP_RIGHT = 2.toByte()
    const val HAT_RIGHT = 3.toByte()
    const val HAT_DOWN_RIGHT = 4.toByte()
    const val HAT_DOWN = 5.toByte()
    const val HAT_DOWN_LEFT = 6.toByte()
    const val HAT_LEFT = 7.toByte()
    const val HAT_UP_LEFT = 8.toByte()

    // Consumer Control (Media & Cross-Platform Mobile System Keys, Report ID 4, 16-bit bitmask)
    // Byte 0 (bits 0..7): Media, Volume & Android Back
    const val CONSUMER_PLAY_PAUSE = 1 shl 0           // 0x00CD Play/Pause
    const val CONSUMER_NEXT = 1 shl 1                 // 0x00B5 Scan Next Track
    const val CONSUMER_PREV = 1 shl 2                 // 0x00B6 Scan Previous Track
    const val CONSUMER_STOP = 1 shl 3                 // 0x00B7 Stop
    const val CONSUMER_VOL_UP = 1 shl 4               // 0x00E9 Volume Increment (also Camera Shutter on Android/iOS)
    const val CONSUMER_VOL_DOWN = 1 shl 5             // 0x00EA Volume Decrement
    const val CONSUMER_MUTE = 1 shl 6                 // 0x00E2 Mute
    const val CONSUMER_AC_BACK = 1 shl 7              // 0x0224 AC Back (Android System Back)

    // Byte 1 (bits 8..15): Mobile Navigation, Brightness, Soft Keyboard Toggle & Lock Screen
    const val CONSUMER_AC_HOME = 1 shl 8              // 0x0223 AC Home (Android & iOS/iPadOS Home Screen)
    const val CONSUMER_AC_SEARCH = 1 shl 9            // 0x0221 AC Search (Android Search / iOS Spotlight)
    const val CONSUMER_BRIGHTNESS_UP = 1 shl 10       // 0x006F Display Brightness Increment (Android/iOS/macOS/Win)
    const val CONSUMER_BRIGHTNESS_DOWN = 1 shl 11     // 0x0070 Display Brightness Decrement (Android/iOS/macOS/Win)
    const val CONSUMER_AL_KEYBOARD_LAYOUT = 1 shl 12  // 0x01AE AL Keyboard Layout (Toggle Soft Keyboard / IME)
    const val CONSUMER_IOS_KEYBOARD_EJECT = 1 shl 13  // 0x029D AC Next Keyboard Layout Select (iOS On-Screen Keyboard Eject)
    const val CONSUMER_POWER = 1 shl 14               // 0x019E AL Terminal Lock / Screensaver (Lock Screen on Android / iOS / PC)
    const val CONSUMER_MENU = 1 shl 15                // 0x0040 Menu (Android Menu / Apple TV & iOS Assistive Menu)
}
