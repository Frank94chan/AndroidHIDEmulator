package io.github.frank94chan.androidhidemulator

import io.github.frank94chan.androidhidemulator.engine.InputEngine
import io.github.frank94chan.androidhidemulator.hid.HidConstants
import io.github.frank94chan.androidhidemulator.hid.KeycodeMapper
import io.github.frank94chan.androidhidemulator.model.AppSettings
import io.github.frank94chan.androidhidemulator.model.DeviceModeType
import io.github.frank94chan.androidhidemulator.model.HidDescriptorProfile
import io.github.frank94chan.androidhidemulator.model.TargetOsPlatform
import io.github.frank94chan.androidhidemulator.transport.MockTransport
import io.github.frank94chan.androidhidemulator.transport.TransportAdapter
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class InputEngineFeatureTest {

    @Test
    fun testFullWidthPunctuationNormalizationAndUnmappableDetection() {
        val normalized = KeycodeMapper.normalizeFullWidthPunctuation("你好，世界！？（测试）：「１２３」\r\n")
        assertEquals("你好,世界!?(测试):「123」\n", normalized)

        val unmappable = KeycodeMapper.findUnmappableChars("Hello，世界！「」123😀")
        assertEquals(listOf("世", "界", "「", "」", "😀"), unmappable)
        assertTrue(KeycodeMapper.findUnmappableChars("Hello, World!（OK）").isEmpty())
    }

    @Test
    fun testOsAdaptiveNavigationRoutesAcrossPlatformsAndProfiles() {
        val recordedReports = mutableListOf<Pair<Byte, ByteArray>>()
        val delegate = MockTransport().apply { initialize() }
        val transport = object : TransportAdapter by delegate {
            override fun sendReport(reportId: Byte, data: ByteArray): Boolean {
                recordedReports.add(reportId to data.copyOf())
                return delegate.sendReport(reportId, data)
            }
        }

        val engine = InputEngine(
            transport = transport,
            initialSettings = AppSettings(
                targetOsPlatform = TargetOsPlatform.MACOS,
                hidDescriptorProfile = HidDescriptorProfile.COMBO_ALL
            )
        )

        // macOS Home uses Keyboard Cmd+F3 when keyboard descriptor is enabled
        engine.performNavigateHome()
        Thread.sleep(60)
        assertTrue(recordedReports.any { (id, data) ->
            id == HidConstants.REPORT_ID_KEYBOARD &&
                data[0] == HidConstants.MOD_LGUI.toByte() &&
                data[2] == HidConstants.KEY_F3.toByte()
        })

        // Switching to MOUSE_MEDIA_ONLY falls back to Consumer Control AC Home
        recordedReports.clear()
        engine.settings = engine.settings.copy(
            targetOsPlatform = TargetOsPlatform.ANDROID,
            hidDescriptorProfile = HidDescriptorProfile.MOUSE_MEDIA_ONLY
        )
        engine.performNavigateBack()
        Thread.sleep(90)
        assertTrue(recordedReports.any { (id, data) ->
            id == HidConstants.REPORT_ID_CONSUMER &&
                (data[0].toInt() and 0x80) != 0
        })
        assertFalse(recordedReports.any { (id, _) -> id == HidConstants.REPORT_ID_KEYBOARD })

        engine.cleanup()
    }

    @Test
    fun testSendStringConvertsPunctuationAndClearRecentEventsWorks() {
        val transport = MockTransport().apply { initialize() }
        val engine = InputEngine(transport)

        engine.sendString("a，b。")
        Thread.sleep(240)
        assertTrue(transport.diagnostics.value.packetsSent >= 8L)
        assertTrue(engine.recentEvents.value.isNotEmpty())

        engine.clearRecentEvents()
        assertTrue(engine.recentEvents.value.isEmpty())
        engine.cleanup()
    }

    @Test
    fun testResetSettingsToDefaultsPreservesPlatformAndDescriptor() {
        val transport = MockTransport().apply { initialize() }
        val custom = AppSettings(
            mouseSensitivity = 2.6f,
            keyboardHeightRatio = 0.62f,
            hapticIntensity = 2.2f,
            edgeGuardBandDp = 28f,
            lastSelectedMode = DeviceModeType.GAMEPAD,
            targetOsPlatform = TargetOsPlatform.IOS_IPADOS,
            hidDescriptorProfile = HidDescriptorProfile.IOS_COMPAT
        )
        val engine = InputEngine(transport, initialSettings = custom)

        engine.resetSettingsToDefaults()
        val defaults = AppSettings()
        assertEquals(defaults.mouseSensitivity, engine.settings.mouseSensitivity, 0.001f)
        assertEquals(defaults.keyboardHeightRatio, engine.settings.keyboardHeightRatio, 0.001f)
        assertEquals(defaults.hapticIntensity, engine.settings.hapticIntensity, 0.001f)
        assertEquals(defaults.edgeGuardBandDp, engine.settings.edgeGuardBandDp, 0.001f)

        // Platform, descriptor, and active mode must be preserved
        assertEquals(DeviceModeType.GAMEPAD, engine.settings.lastSelectedMode)
        assertEquals(TargetOsPlatform.IOS_IPADOS, engine.settings.targetOsPlatform)
        assertEquals(HidDescriptorProfile.IOS_COMPAT, engine.settings.hidDescriptorProfile)
        engine.cleanup()
    }

    @Test
    fun testMobileMacroReleasesLeftButtonOnEmergencyClear() {
        val transport = MockTransport().apply { initialize() }
        val engine = InputEngine(transport)

        engine.performMobileSwipeGesture(InputEngine.SwipeDirection.UP)
        Thread.sleep(30)
        engine.emergencyClearAll()
        Thread.sleep(150)

        assertEquals(0, engine.stateMachine.getMouseButtons() and HidConstants.MOUSE_BTN_LEFT)
        engine.cleanup()
    }
}

