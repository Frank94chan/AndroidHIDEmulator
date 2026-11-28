package io.github.frank94chan.androidhidemulator

import io.github.frank94chan.androidhidemulator.hid.HidConstants
import io.github.frank94chan.androidhidemulator.hid.HidDescriptor
import io.github.frank94chan.androidhidemulator.hid.HidReportBuilder
import io.github.frank94chan.androidhidemulator.hid.KeycodeMapper
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HidReportBuilderTest {

    @Test
    fun testHidDescriptorNotEmpty() {
        assertTrue(HidDescriptor.COMPOSITE_DESCRIPTOR.isNotEmpty())
        assertTrue(HidDescriptor.COMPOSITE_DESCRIPTOR.size > 100)
        // Per Bluetooth HID Profile v1.1 Section 3.3.2: Report ID 1 must be Keyboard, Report ID 2 must be Mouse
        assertEquals(1.toByte(), HidConstants.REPORT_ID_KEYBOARD)
        assertEquals(2.toByte(), HidConstants.REPORT_ID_MOUSE)
    }

    @Test
    fun testMouseReportBuilder() {
        val buttons = HidConstants.MOUSE_BTN_LEFT or HidConstants.MOUSE_BTN_RIGHT
        val report = HidReportBuilder.buildMouseReport(buttons, 10, -20, 1, -1)

        assertEquals(5, report.size)
        assertEquals(0x03.toByte(), report[0]) // Left + Right
        assertEquals(10.toByte(), report[1])   // dx
        assertEquals((-20).toByte(), report[2]) // dy
        assertEquals(1.toByte(), report[3])    // wheel
        assertEquals((-1).toByte(), report[4])  // pan
    }

    @Test
    fun testEmptyMouseReport() {
        val empty = HidReportBuilder.buildEmptyMouseReport()
        assertEquals(5, empty.size)
        assertArrayEquals(byteArrayOf(0, 0, 0, 0, 0), empty)
    }

    @Test
    fun testKeyboardReportBuilder() {
        val modifiers = HidConstants.MOD_LSHIFT or HidConstants.MOD_LCTRL
        val keys = setOf(HidConstants.KEY_A, HidConstants.KEY_C)
        val report = HidReportBuilder.buildKeyboardReport(modifiers, keys)

        assertEquals(8, report.size)
        assertEquals((HidConstants.MOD_LSHIFT or HidConstants.MOD_LCTRL).toByte(), report[0])
        assertEquals(0x00.toByte(), report[1]) // Reserved
        assertEquals(HidConstants.KEY_A.toByte(), report[2])
        assertEquals(HidConstants.KEY_C.toByte(), report[3])
        assertEquals(0x00.toByte(), report[4])
        assertEquals(0x00.toByte(), report[5])
        assertEquals(0x00.toByte(), report[6])
        assertEquals(0x00.toByte(), report[7])
    }

    @Test
    fun testEmptyKeyboardReport() {
        val empty = HidReportBuilder.buildEmptyKeyboardReport()
        assertEquals(8, empty.size)
        assertArrayEquals(ByteArray(8), empty)
    }

    @Test
    fun testGamepadReportBuilder() {
        val report = HidReportBuilder.buildGamepadReport(
            leftX = 1.0f,
            leftY = -1.0f,
            rightX = 0f,
            rightY = 0.5f,
            triggerL = 0.8f,
            triggerR = 0f,
            hat = HidConstants.HAT_UP,
            buttonsMask = HidConstants.GAMEPAD_BTN_A or HidConstants.GAMEPAD_BTN_X
        )

        assertEquals(9, report.size)
        assertEquals(127.toByte(), report[0])  // Left X (1.0 -> 127)
        assertEquals((-127).toByte(), report[1]) // Left Y (-1.0 -> -127)
        assertEquals(0.toByte(), report[2])    // Right X
        assertEquals(63.toByte(), report[3])   // Right Y (0.5 * 127 = 63)
        assertEquals((0.8f * 255f).toInt().toByte(), report[4]) // LT
        assertEquals(0.toByte(), report[5])    // RT
        assertEquals(HidConstants.HAT_UP, report[6]) // Hat
        assertEquals(0x05.toByte(), report[7]) // Buttons Low: A (bit 0) + X (bit 2) = 1 + 4 = 5
        assertEquals(0x00.toByte(), report[8]) // Buttons High
    }

    @Test
    fun testEmptyGamepadReport() {
        val empty = HidReportBuilder.buildEmptyGamepadReport()
        assertEquals(9, empty.size)
        assertArrayEquals(byteArrayOf(0, 0, 0, 0, 0, 0, HidConstants.HAT_CENTER, 0, 0), empty)
    }

    @Test
    fun testMouseReportClampsToHidRange() {
        val report = HidReportBuilder.buildMouseReport(0, 500, -500, 200, -200)
        assertEquals(127.toByte(), report[1])
        assertEquals((-127).toByte(), report[2])
        assertEquals(127.toByte(), report[3])
        assertEquals((-127).toByte(), report[4])
    }

    @Test
    fun testKeyboardReportSixKeyRollover() {
        val keys = (HidConstants.KEY_A..HidConstants.KEY_A + 7).toSet()
        val report = HidReportBuilder.buildKeyboardReport(0, keys)
        for (i in 2 until 8) {
            assertEquals(0x01.toByte(), report[i], "slot $i must signal roll-over")
        }
    }

    @Test
    fun testKeyboardReportIsDeterministic() {
        val keys = setOf(HidConstants.KEY_C, HidConstants.KEY_A)
        val a = HidReportBuilder.buildKeyboardReport(0, keys)
        val b = HidReportBuilder.buildKeyboardReport(0, keys.reversed().toSet())
        assertArrayEquals(a, b)
    }

    @Test
    fun testConsumerReport() {
        val report = HidReportBuilder.buildConsumerReport(
            HidConstants.CONSUMER_PLAY_PAUSE or HidConstants.CONSUMER_AC_HOME or HidConstants.CONSUMER_IOS_KEYBOARD_EJECT
        )
        assertEquals(2, report.size)
        assertEquals(0x01.toByte(), report[0]) // Play/Pause (bit 0)
        assertEquals(0x21.toByte(), report[1]) // AC Home (bit 8 -> bit 0 of byte 1) | iOS Eject (bit 13 -> bit 5 of byte 1)
        assertArrayEquals(byteArrayOf(0, 0), HidReportBuilder.buildEmptyConsumerReport())
    }

    @Test
    fun testMultiOsDescriptorProfiles() {
        val combo = HidDescriptor.descriptorForProfile(io.github.frank94chan.androidhidemulator.model.HidDescriptorProfile.COMBO_ALL)
        val iosCompat = HidDescriptor.descriptorForProfile(io.github.frank94chan.androidhidemulator.model.HidDescriptorProfile.IOS_COMPAT)
        val mouseMedia = HidDescriptor.descriptorForProfile(io.github.frank94chan.androidhidemulator.model.HidDescriptorProfile.MOUSE_MEDIA_ONLY)
        val gamepadOnly = HidDescriptor.descriptorForProfile(io.github.frank94chan.androidhidemulator.model.HidDescriptorProfile.GAMEPAD_ONLY)

        // IOS_COMPAT omits Gamepad collection, so it is strictly smaller than COMBO_ALL
        assertTrue(iosCompat.size < combo.size)
        // MOUSE_MEDIA_ONLY omits Keyboard and Gamepad collections
        assertTrue(mouseMedia.size < iosCompat.size)
        // GAMEPAD_ONLY omits Keyboard and Mouse collections
        assertTrue(gamepadOnly.size < combo.size)
        assertEquals(HidDescriptor.SUBCLASS_MOUSE, HidDescriptor.subclassForProfile(io.github.frank94chan.androidhidemulator.model.HidDescriptorProfile.MOUSE_MEDIA_ONLY))
        assertEquals(HidDescriptor.SUBCLASS_COMBO, HidDescriptor.subclassForProfile(io.github.frank94chan.androidhidemulator.model.HidDescriptorProfile.IOS_COMPAT))
        assertEquals(HidDescriptor.SUBCLASS_COMBO, HidDescriptor.subclassForProfile(io.github.frank94chan.androidhidemulator.model.HidDescriptorProfile.COMBO_ALL))
        assertEquals(HidDescriptor.SUBCLASS_NONE, HidDescriptor.subclassForProfile(io.github.frank94chan.androidhidemulator.model.HidDescriptorProfile.GAMEPAD_ONLY))

        // Verify Report ID tags (0x85, ID) are present in composite descriptor
        fun hasReportId(bytes: ByteArray, id: Byte): Boolean =
            (0 until bytes.size - 1).any { bytes[it] == 0x85.toByte() && bytes[it + 1] == id }

        assertTrue(hasReportId(combo, HidConstants.REPORT_ID_KEYBOARD))
        assertTrue(hasReportId(combo, HidConstants.REPORT_ID_MOUSE))
        assertTrue(hasReportId(combo, HidConstants.REPORT_ID_GAMEPAD))
        assertTrue(hasReportId(combo, HidConstants.REPORT_ID_CONSUMER))
        assertFalse(hasReportId(iosCompat, HidConstants.REPORT_ID_GAMEPAD))
        assertFalse(hasReportId(mouseMedia, HidConstants.REPORT_ID_KEYBOARD))
        assertFalse(hasReportId(gamepadOnly, HidConstants.REPORT_ID_MOUSE))
    }

    @Test
    fun testKeycodeMapper() {
        val strokeA = KeycodeMapper.charToKeyStroke('a')
        assertNotNull(strokeA)
        assertEquals(HidConstants.KEY_A, strokeA!!.hidUsage)
        assertEquals(0, strokeA.modifiers)

        val strokeUpperA = KeycodeMapper.charToKeyStroke('A')
        assertNotNull(strokeUpperA)
        assertEquals(HidConstants.KEY_A, strokeUpperA!!.hidUsage)
        assertEquals(HidConstants.MOD_LSHIFT, strokeUpperA.modifiers)

        val strokeExclamation = KeycodeMapper.charToKeyStroke('!')
        assertNotNull(strokeExclamation)
        assertEquals(HidConstants.KEY_1, strokeExclamation!!.hidUsage)
        assertEquals(HidConstants.MOD_LSHIFT, strokeExclamation.modifiers)

        val strokeSpace = KeycodeMapper.charToKeyStroke(' ')
        assertNotNull(strokeSpace)
        assertEquals(HidConstants.KEY_SPACE, strokeSpace!!.hidUsage)
    }
}
