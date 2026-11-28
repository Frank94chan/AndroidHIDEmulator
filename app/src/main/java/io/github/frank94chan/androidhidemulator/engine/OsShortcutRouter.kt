package io.github.frank94chan.androidhidemulator.engine

import io.github.frank94chan.androidhidemulator.hid.HidConstants
import io.github.frank94chan.androidhidemulator.model.AppSettings
import io.github.frank94chan.androidhidemulator.model.TargetOsPlatform

/**
 * Cross-platform OS shortcut & navigation router adapting commands to PC, macOS, Android, and iOS/iPadOS
 * as well as the active [io.github.frank94chan.androidhidemulator.model.HidDescriptorProfile].
 */
internal class OsShortcutRouter(
    private val settingsProvider: () -> AppSettings,
    private val isFrozen: () -> Boolean,
    private val sendKeyStroke: (hidUsage: Int, extraModifiers: Int) -> Unit,
    private val pulseConsumerKey: (mask: Int) -> Unit
) {
    private fun dispatchWithKeyboardFallback(
        keyUsage: Int,
        keyModifiers: Int = 0,
        consumerFallbackMask: Int
    ) {
        if (settingsProvider().hidDescriptorProfile.supportsKeyboard) {
            sendKeyStroke(keyUsage, keyModifiers)
        } else {
            pulseConsumerKey(consumerFallbackMask)
        }
    }

    fun performNavigateBack() {
        if (isFrozen()) return
        val s = settingsProvider()
        when (s.targetOsPlatform) {
            TargetOsPlatform.ANDROID -> pulseConsumerKey(HidConstants.CONSUMER_AC_BACK)
            TargetOsPlatform.IOS_IPADOS -> {
                pulseConsumerKey(HidConstants.CONSUMER_AC_BACK)
                if (s.hidDescriptorProfile.supportsKeyboard) {
                    sendKeyStroke(HidConstants.KEY_LEFT_BRACKET, HidConstants.MOD_LGUI)
                }
            }
            TargetOsPlatform.MACOS -> dispatchWithKeyboardFallback(
                keyUsage = HidConstants.KEY_LEFT_BRACKET,
                keyModifiers = HidConstants.MOD_LGUI,
                consumerFallbackMask = HidConstants.CONSUMER_AC_BACK
            )
            TargetOsPlatform.PC_WINDOWS_LINUX -> dispatchWithKeyboardFallback(
                keyUsage = HidConstants.KEY_LEFT_ARROW,
                keyModifiers = HidConstants.MOD_LALT,
                consumerFallbackMask = HidConstants.CONSUMER_AC_BACK
            )
        }
    }

    fun performNavigateHome() {
        if (isFrozen()) return
        when (settingsProvider().targetOsPlatform) {
            TargetOsPlatform.ANDROID,
            TargetOsPlatform.IOS_IPADOS -> pulseConsumerKey(HidConstants.CONSUMER_AC_HOME)
            TargetOsPlatform.MACOS -> dispatchWithKeyboardFallback(
                keyUsage = HidConstants.KEY_F3,
                keyModifiers = HidConstants.MOD_LGUI,
                consumerFallbackMask = HidConstants.CONSUMER_AC_HOME
            )
            TargetOsPlatform.PC_WINDOWS_LINUX -> dispatchWithKeyboardFallback(
                keyUsage = HidConstants.KEY_D,
                keyModifiers = HidConstants.MOD_LGUI,
                consumerFallbackMask = HidConstants.CONSUMER_AC_HOME
            )
        }
    }

    fun performAppSwitch() {
        if (isFrozen()) return
        val s = settingsProvider()
        if (!s.hidDescriptorProfile.supportsKeyboard) {
            pulseConsumerKey(HidConstants.CONSUMER_MENU)
            return
        }
        when (s.targetOsPlatform) {
            TargetOsPlatform.IOS_IPADOS,
            TargetOsPlatform.MACOS -> sendKeyStroke(HidConstants.KEY_TAB, HidConstants.MOD_LGUI)
            TargetOsPlatform.ANDROID,
            TargetOsPlatform.PC_WINDOWS_LINUX -> sendKeyStroke(HidConstants.KEY_TAB, HidConstants.MOD_LALT)
        }
    }

    fun performToggleSoftKeyboard() {
        if (isFrozen()) return
        when (settingsProvider().targetOsPlatform) {
            TargetOsPlatform.IOS_IPADOS -> {
                pulseConsumerKey(HidConstants.CONSUMER_IOS_KEYBOARD_EJECT or HidConstants.CONSUMER_AL_KEYBOARD_LAYOUT)
            }
            TargetOsPlatform.ANDROID -> {
                pulseConsumerKey(HidConstants.CONSUMER_AL_KEYBOARD_LAYOUT)
            }
            TargetOsPlatform.MACOS,
            TargetOsPlatform.PC_WINDOWS_LINUX -> dispatchWithKeyboardFallback(
                keyUsage = HidConstants.KEY_SPACE,
                keyModifiers = HidConstants.MOD_LCTRL,
                consumerFallbackMask = HidConstants.CONSUMER_AL_KEYBOARD_LAYOUT
            )
        }
    }

    fun performSystemSearch() {
        if (isFrozen()) return
        when (settingsProvider().targetOsPlatform) {
            TargetOsPlatform.ANDROID,
            TargetOsPlatform.IOS_IPADOS -> pulseConsumerKey(HidConstants.CONSUMER_AC_SEARCH)
            TargetOsPlatform.MACOS -> dispatchWithKeyboardFallback(
                keyUsage = HidConstants.KEY_SPACE,
                keyModifiers = HidConstants.MOD_LGUI,
                consumerFallbackMask = HidConstants.CONSUMER_AC_SEARCH
            )
            TargetOsPlatform.PC_WINDOWS_LINUX -> dispatchWithKeyboardFallback(
                keyUsage = HidConstants.KEY_S,
                keyModifiers = HidConstants.MOD_LGUI,
                consumerFallbackMask = HidConstants.CONSUMER_AC_SEARCH
            )
        }
    }

    fun performScreenshot() {
        if (isFrozen()) return
        when (settingsProvider().targetOsPlatform) {
            TargetOsPlatform.IOS_IPADOS,
            TargetOsPlatform.MACOS -> dispatchWithKeyboardFallback(
                keyUsage = HidConstants.KEY_3,
                keyModifiers = HidConstants.MOD_LGUI or HidConstants.MOD_LSHIFT,
                consumerFallbackMask = HidConstants.CONSUMER_POWER or HidConstants.CONSUMER_VOL_UP
            )
            TargetOsPlatform.ANDROID,
            TargetOsPlatform.PC_WINDOWS_LINUX -> dispatchWithKeyboardFallback(
                keyUsage = HidConstants.KEY_PRINT_SCREEN,
                keyModifiers = 0,
                consumerFallbackMask = HidConstants.CONSUMER_MENU
            )
        }
    }

    fun performLockScreen() {
        if (isFrozen()) return
        when (settingsProvider().targetOsPlatform) {
            TargetOsPlatform.ANDROID,
            TargetOsPlatform.IOS_IPADOS -> pulseConsumerKey(HidConstants.CONSUMER_POWER)
            TargetOsPlatform.MACOS -> dispatchWithKeyboardFallback(
                keyUsage = HidConstants.KEY_Q,
                keyModifiers = HidConstants.MOD_LGUI or HidConstants.MOD_LCTRL,
                consumerFallbackMask = HidConstants.CONSUMER_POWER
            )
            TargetOsPlatform.PC_WINDOWS_LINUX -> dispatchWithKeyboardFallback(
                keyUsage = HidConstants.KEY_L,
                keyModifiers = HidConstants.MOD_LGUI,
                consumerFallbackMask = HidConstants.CONSUMER_POWER
            )
        }
    }

    fun performCameraShutter() {
        if (isFrozen()) return
        pulseConsumerKey(HidConstants.CONSUMER_VOL_UP)
    }
}

