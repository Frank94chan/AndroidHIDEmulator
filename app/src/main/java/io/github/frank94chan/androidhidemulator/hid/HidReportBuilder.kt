package io.github.frank94chan.androidhidemulator.hid

import kotlin.math.max
import kotlin.math.min

/**
 * Builds binary HID Report payloads conforming to [HidDescriptor].
 */
object HidReportBuilder {

    /**
     * Mouse report: 5 bytes
     * Byte 0: Buttons (Bit 0: Left, Bit 1: Right, Bit 2: Middle, Bit 3: Back, Bit 4: Forward)
     * Byte 1: X displacement (-127 to 127)
     * Byte 2: Y displacement (-127 to 127)
     * Byte 3: Vertical Wheel (-127 to 127)
     * Byte 4: Horizontal Pan (-127 to 127)
     */
    fun buildMouseReport(
        buttons: Int,
        dx: Int,
        dy: Int,
        wheel: Int = 0,
        pan: Int = 0
    ): ByteArray {
        val clampedDx = max(-127, min(127, dx)).toByte()
        val clampedDy = max(-127, min(127, dy)).toByte()
        val clampedWheel = max(-127, min(127, wheel)).toByte()
        val clampedPan = max(-127, min(127, pan)).toByte()

        return byteArrayOf(
            (buttons and 0x1F).toByte(),
            clampedDx,
            clampedDy,
            clampedWheel,
            clampedPan
        )
    }

    fun buildEmptyMouseReport(): ByteArray {
        return byteArrayOf(0, 0, 0, 0, 0)
    }

    /**
     * Keyboard report: 8 bytes
     * Byte 0: Modifiers bitmask
     * Byte 1: Reserved (0x00)
     * Bytes 2..7: 6 pressed keycodes (Array)
     */
    fun buildKeyboardReport(
        modifiers: Int,
        keys: Set<Int>
    ): ByteArray {
        val report = ByteArray(8)
        report[0] = (modifiers and 0xFF).toByte()
        report[1] = 0x00 // Reserved

        // Boot-keyboard 6KRO: on overflow the HID spec requires ErrorRollOver (0x01) in all 6 slots
        if (keys.size > 6) {
            for (index in 2 until 8) report[index] = 0x01
            return report
        }
        var index = 2
        for (key in keys.sorted()) {
            report[index] = (key and 0xFF).toByte()
            index++
        }
        return report
    }

    fun buildEmptyKeyboardReport(): ByteArray {
        return ByteArray(8)
    }

    /**
     * Gamepad report: 9 bytes
     * Byte 0: Left Stick X (-127 to 127)
     * Byte 1: Left Stick Y (-127 to 127)
     * Byte 2: Right Stick X (-127 to 127)
     * Byte 3: Right Stick Y (-127 to 127)
     * Byte 4: Left Trigger (0 to 255)
     * Byte 5: Right Trigger (0 to 255)
     * Byte 6: Hat switch (4 bits hat 0..8, 4 bits padding)
     * Byte 7: Buttons Low (bits 0..7)
     * Byte 8: Buttons High (bits 8..15)
     */
    fun buildGamepadReport(
        buttons: Int,
        hat: Byte,
        leftStickX: Float,
        leftStickY: Float,
        rightStickX: Float,
        rightStickY: Float,
        triggerL: Float,
        triggerR: Float
    ): ByteArray {
        return buildGamepadReport(
            leftX = leftStickX,
            leftY = leftStickY,
            rightX = rightStickX,
            rightY = rightStickY,
            triggerL = triggerL,
            triggerR = triggerR,
            hat = hat,
            buttonsMask = buttons
        )
    }

    fun buildGamepadReport(
        leftX: Float,      // -1.0 .. 1.0
        leftY: Float,      // -1.0 .. 1.0
        rightX: Float,     // -1.0 .. 1.0
        rightY: Float,     // -1.0 .. 1.0
        triggerL: Float,   // 0.0 .. 1.0
        triggerR: Float,   // 0.0 .. 1.0
        hat: Byte,         // 0..8 (0 is center)
        buttonsMask: Int   // 16 bits
    ): ByteArray {
        val lx = max(-127, min(127, (leftX * 127f).toInt())).toByte()
        val ly = max(-127, min(127, (leftY * 127f).toInt())).toByte()
        val rx = max(-127, min(127, (rightX * 127f).toInt())).toByte()
        val ry = max(-127, min(127, (rightY * 127f).toInt())).toByte()
        val tl = max(0, min(255, (triggerL * 255f).toInt())).toByte()
        val tr = max(0, min(255, (triggerR * 255f).toInt())).toByte()

        return byteArrayOf(
            lx,
            ly,
            rx,
            ry,
            tl,
            tr,
            (hat.toInt() and 0x0F).toByte(),
            (buttonsMask and 0xFF).toByte(),
            ((buttonsMask shr 8) and 0xFF).toByte()
        )
    }

    fun buildEmptyGamepadReport(): ByteArray {
        return byteArrayOf(0, 0, 0, 0, 0, 0, HidConstants.HAT_CENTER, 0, 0)
    }

    /**
     * Consumer Control report: 2 bytes (16-bit little-endian bitmask)
     * Byte 0 (bits 0..7): Play/Pause, Next, Prev, Stop, Vol+, Vol-, Mute, AC Back
     * Byte 1 (bits 8..15): AC Home, AC Search, Brightness+, Brightness-, AL Keyboard, iOS Eject, Power, Menu
     */
    fun buildConsumerReport(mask: Int): ByteArray {
        return byteArrayOf(
            (mask and 0xFF).toByte(),
            ((mask shr 8) and 0xFF).toByte()
        )
    }

    fun buildEmptyConsumerReport(): ByteArray {
        return byteArrayOf(0, 0)
    }
}
