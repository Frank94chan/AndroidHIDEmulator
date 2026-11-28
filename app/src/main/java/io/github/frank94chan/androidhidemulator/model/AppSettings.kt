package io.github.frank94chan.androidhidemulator.model

/**
 * Modifier key behavior mode for virtual keyboard modifiers.
 */
enum class ModifierKeyMode {
    ONE_SHOT, // Clears automatically after next key press
    LATCH,    // Toggles on/off with click, locks with double click
    HOLD      // Active only while finger is held down
}

/**
 * Target host operating system platform for adaptive shortcuts, navigation keys, and gestures.
 */
enum class TargetOsPlatform(
    val displayName: String,
    val shortLabel: String,
    val guiKeyLabel: String
) {
    PC_WINDOWS_LINUX("Windows / Linux 电脑", "Win/PC", "Win"),
    ANDROID("Android 手机 / 平板 / TV", "Android", "Meta"),
    IOS_IPADOS("iOS / iPadOS (iPhone / iPad)", "iOS/iPad", "Cmd ⌘"),
    MACOS("macOS (Mac / MacBook)", "macOS", "Cmd ⌘");

    val isMobileOrTablet: Boolean
        get() = this == ANDROID || this == IOS_IPADOS

    val isApplePlatform: Boolean
        get() = this == IOS_IPADOS || this == MACOS

    companion object {
        fun fromName(name: String?): TargetOsPlatform {
            return entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: PC_WINDOWS_LINUX
        }
    }
}

/**
 * Selectable Bluetooth HID Descriptor & SDP Subclass profile.
 * Solves two major cross-platform hardware pain points:
 * 1. iOS/iPadOS rejects or disables mouse cursor when a non-MFi Gamepad collection is bundled inside a Combo descriptor.
 * 2. Both Android and iOS hide their on-screen virtual soft keyboard (IME) whenever a Bluetooth peripheral declares
 *    a Keyboard collection (Usage 0x06). Selecting MOUSE_MEDIA_ONLY omits the Keyboard collection so the target phone
 *    keeps its native on-screen soft keyboard active.
 */
enum class HidDescriptorProfile(
    val displayName: String,
    val shortLabel: String,
    val summary: String,
    val supportsKeyboard: Boolean,
    val supportsMouse: Boolean,
    val supportsGamepad: Boolean,
    val supportsConsumer: Boolean
) {
    COMBO_ALL(
        displayName = "全功能复合外设 (PC / Android 推荐)",
        shortLabel = "全功能四合一",
        summary = "同时声明键盘+鼠标+手柄+16位多媒体系统控制 (Subclass 0xC0)",
        supportsKeyboard = true,
        supportsMouse = true,
        supportsGamepad = true,
        supportsConsumer = true
    ),
    IOS_COMPAT(
        displayName = "iOS / iPadOS 专优模式 (键鼠 + 触控遥控)",
        shortLabel = "iOS 键鼠兼容",
        summary = "剔除自定义Gamepad集合，解决iPhone/iPad拒连与辅助触控指针失效",
        supportsKeyboard = true,
        supportsMouse = true,
        supportsGamepad = false,
        supportsConsumer = true
    ),
    MOUSE_MEDIA_ONLY(
        displayName = "纯鼠媒遥控模式 (不隐藏受控手机软键盘)",
        shortLabel = "纯鼠媒(保输入法)",
        summary = "仅声明鼠标+多媒体导航(Subclass 0x80)，受控手机可正常弹出系统软键盘",
        supportsKeyboard = false,
        supportsMouse = true,
        supportsGamepad = false,
        supportsConsumer = true
    ),
    GAMEPAD_ONLY(
        displayName = "纯游戏手柄模式 (Android / PC 游戏专用)",
        shortLabel = "纯游戏手柄",
        summary = "仅声明双摇杆游戏手柄与媒体控制，防止被受控端识别为外接键盘",
        supportsKeyboard = false,
        supportsMouse = false,
        supportsGamepad = true,
        supportsConsumer = true
    );

    companion object {
        fun fromName(name: String?): HidDescriptorProfile {
            return entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: COMBO_ALL
        }
    }
}

/**
 * User customizable application preferences.
 */
data class AppSettings(
    val mouseSensitivity: Float = 1.2f,
    val mouseAcceleration: Boolean = true,
    val naturalScrolling: Boolean = true,
    val scrollSpeed: Float = 1.0f,
    val hapticFeedbackEnabled: Boolean = true,
    val hapticIntensity: Float = 1.6f,
    val keepScreenOn: Boolean = true,
    val palmRejectionEnabled: Boolean = true,
    val edgeGuardBandDp: Float = 16f,
    val turboFrequencyHz: Int = 10,
    val dynamicStickOrigin: Boolean = true,
    val stickDeadzone: Float = 0.12f,
    val gyroEnabled: Boolean = false,
    val gyroSensitivity: Float = 15.0f,
    val modifierKeyMode: ModifierKeyMode = ModifierKeyMode.LATCH,
    val lastSelectedMode: DeviceModeType = DeviceModeType.MOUSE,
    val targetOsPlatform: TargetOsPlatform = TargetOsPlatform.PC_WINDOWS_LINUX,
    val hidDescriptorProfile: HidDescriptorProfile = HidDescriptorProfile.COMBO_ALL,
    val keyboardHeightRatio: Float = 0.48f
)
