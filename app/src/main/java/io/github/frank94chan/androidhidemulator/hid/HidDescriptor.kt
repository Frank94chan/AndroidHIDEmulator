package io.github.frank94chan.androidhidemulator.hid

import io.github.frank94chan.androidhidemulator.model.HidDescriptorProfile

/**
 * Multi-Profile USB/Bluetooth HID Report Descriptors supporting PC (Windows/macOS/Linux),
 * Android (Phones/Tablets/TV), and iOS/iPadOS (iPhone/iPad):
 * - Keyboard (Report ID 1): Modifiers, 6KRO keys, LED output (Boot/Combo Spec ID 1)
 * - Mouse (Report ID 2): 5 buttons, X, Y, Wheel, Pan (Boot/Combo Spec ID 2)
 * - Gamepad (Report ID 3): Dual analog sticks (4 axes), Dual analog triggers, 8-way Hat Switch, 16 buttons
 * - Consumer Control (Report ID 4): 16-bit Media, Volume, Brightness, Back, Home, Search, iOS Keyboard Eject, Lock
 */
object HidDescriptor {

    // BluetoothHidDevice SDP Subclass constants (mirrored as byte constants so unit tests run without Android framework)
    const val SUBCLASS_NONE: Byte = 0x00.toByte()
    const val SUBCLASS_KEYBOARD: Byte = 0x40.toByte()
    const val SUBCLASS_MOUSE: Byte = 0x80.toByte()
    const val SUBCLASS_COMBO: Byte = 0xC0.toByte()

    val KEYBOARD_COLLECTION_BYTES: ByteArray = byteArrayOf(
        // ==========================================
        // REPORT 1: KEYBOARD (Standard HID ID 1)
        // ==========================================
        0x05.toByte(), 0x01.toByte(),       // Usage Page (Generic Desktop)
        0x09.toByte(), 0x06.toByte(),       // Usage (Keyboard)
        0xA1.toByte(), 0x01.toByte(),       // Collection (Application)
        0x85.toByte(), 0x01.toByte(),       //   Report ID (1)
        0x05.toByte(), 0x07.toByte(),       //   Usage Page (Key Codes)
        0x19.toByte(), 0xE0.toByte(),       //   Usage Minimum (224)
        0x29.toByte(), 0xE7.toByte(),       //   Usage Maximum (231)
        0x15.toByte(), 0x00.toByte(),       //   Logical Minimum (0)
        0x25.toByte(), 0x01.toByte(),       //   Logical Maximum (1)
        0x75.toByte(), 0x01.toByte(),       //   Report Size (1)
        0x95.toByte(), 0x08.toByte(),       //   Report Count (8)
        0x81.toByte(), 0x02.toByte(),       //   Input (Data, Variable, Absolute) - Modifiers
        0x95.toByte(), 0x01.toByte(),       //   Report Count (1)
        0x75.toByte(), 0x08.toByte(),       //   Report Size (8)
        0x81.toByte(), 0x01.toByte(),       //   Input (Constant) - Reserved
        0x95.toByte(), 0x05.toByte(),       //   Report Count (5)
        0x75.toByte(), 0x01.toByte(),       //   Report Size (1)
        0x05.toByte(), 0x08.toByte(),       //   Usage Page (LEDs)
        0x19.toByte(), 0x01.toByte(),       //   Usage Minimum (1)
        0x29.toByte(), 0x05.toByte(),       //   Usage Maximum (5)
        0x91.toByte(), 0x02.toByte(),       //   Output (Data, Variable, Absolute) - LEDs
        0x95.toByte(), 0x01.toByte(),       //   Report Count (1)
        0x75.toByte(), 0x03.toByte(),       //   Report Size (3)
        0x91.toByte(), 0x01.toByte(),       //   Output (Constant, Padding)
        0x95.toByte(), 0x06.toByte(),       //   Report Count (6)
        0x75.toByte(), 0x08.toByte(),       //   Report Size (8)
        0x15.toByte(), 0x00.toByte(),       //   Logical Minimum (0)
        0x25.toByte(), 0x65.toByte(),       //   Logical Maximum (101)
        0x05.toByte(), 0x07.toByte(),       //   Usage Page (Key Codes)
        0x19.toByte(), 0x00.toByte(),       //   Usage Minimum (0)
        0x29.toByte(), 0x65.toByte(),       //   Usage Maximum (101)
        0x81.toByte(), 0x00.toByte(),       //   Input (Data, Array) - 6 Key Rollover
        0xC0.toByte()                       // End Collection
    )

    val MOUSE_COLLECTION_BYTES: ByteArray = byteArrayOf(
        // ==========================================
        // REPORT 2: MOUSE (Standard HID ID 2)
        // ==========================================
        0x05.toByte(), 0x01.toByte(),       // Usage Page (Generic Desktop)
        0x09.toByte(), 0x02.toByte(),       // Usage (Mouse)
        0xA1.toByte(), 0x01.toByte(),       // Collection (Application)
        0x85.toByte(), 0x02.toByte(),       //   Report ID (2)
        0x09.toByte(), 0x01.toByte(),       //   Usage (Pointer)
        0xA1.toByte(), 0x00.toByte(),       //   Collection (Physical)
        0x05.toByte(), 0x09.toByte(),       //     Usage Page (Button)
        0x19.toByte(), 0x01.toByte(),       //     Usage Minimum (1)
        0x29.toByte(), 0x05.toByte(),       //     Usage Maximum (5)
        0x15.toByte(), 0x00.toByte(),       //     Logical Minimum (0)
        0x25.toByte(), 0x01.toByte(),       //     Logical Maximum (1)
        0x95.toByte(), 0x05.toByte(),       //     Report Count (5)
        0x75.toByte(), 0x01.toByte(),       //     Report Size (1)
        0x81.toByte(), 0x02.toByte(),       //     Input (Data, Variable, Absolute)
        0x95.toByte(), 0x01.toByte(),       //     Report Count (1)
        0x75.toByte(), 0x03.toByte(),       //     Report Size (3)
        0x81.toByte(), 0x03.toByte(),       //     Input (Constant, Padding)
        0x05.toByte(), 0x01.toByte(),       //     Usage Page (Generic Desktop)
        0x09.toByte(), 0x30.toByte(),       //     Usage (X)
        0x09.toByte(), 0x31.toByte(),       //     Usage (Y)
        0x15.toByte(), 0x81.toByte(),       //     Logical Minimum (-127)
        0x25.toByte(), 0x7F.toByte(),       //     Logical Maximum (127)
        0x75.toByte(), 0x08.toByte(),       //     Report Size (8)
        0x95.toByte(), 0x02.toByte(),       //     Report Count (2)
        0x81.toByte(), 0x06.toByte(),       //     Input (Data, Variable, Relative)
        0x09.toByte(), 0x38.toByte(),       //     Usage (Wheel)
        0x15.toByte(), 0x81.toByte(),       //     Logical Minimum (-127)
        0x25.toByte(), 0x7F.toByte(),       //     Logical Maximum (127)
        0x75.toByte(), 0x08.toByte(),       //     Report Size (8)
        0x95.toByte(), 0x01.toByte(),       //     Report Count (1)
        0x81.toByte(), 0x06.toByte(),       //     Input (Data, Variable, Relative)
        0x05.toByte(), 0x0C.toByte(),       //     Usage Page (Consumer)
        0x0A.toByte(), 0x38.toByte(), 0x02.toByte(), // Usage (AC Pan)
        0x15.toByte(), 0x81.toByte(),       //     Logical Minimum (-127)
        0x25.toByte(), 0x7F.toByte(),       //     Logical Maximum (127)
        0x75.toByte(), 0x08.toByte(),       //     Report Size (8)
        0x95.toByte(), 0x01.toByte(),       //     Report Count (1)
        0x81.toByte(), 0x06.toByte(),       //     Input (Data, Variable, Relative)
        0xC0.toByte(),                      //   End Collection
        0xC0.toByte()                       // End Collection
    )

    val GAMEPAD_COLLECTION_BYTES: ByteArray = byteArrayOf(
        // ==========================================
        // REPORT 3: GAMEPAD
        // ==========================================
        0x05.toByte(), 0x01.toByte(),       // Usage Page (Generic Desktop)
        0x09.toByte(), 0x05.toByte(),       // Usage (Gamepad)
        0xA1.toByte(), 0x01.toByte(),       // Collection (Application)
        0x85.toByte(), 0x03.toByte(),       //   Report ID (3)
        0x05.toByte(), 0x01.toByte(),       //   Usage Page (Generic Desktop)
        0x09.toByte(), 0x01.toByte(),       //   Usage (Pointer)
        0xA1.toByte(), 0x00.toByte(),       //   Collection (Physical)
        0x09.toByte(), 0x30.toByte(),       //     Usage (X - Left Stick X)
        0x09.toByte(), 0x31.toByte(),       //     Usage (Y - Left Stick Y)
        0x09.toByte(), 0x32.toByte(),       //     Usage (Z - Right Stick X)
        0x09.toByte(), 0x35.toByte(),       //     Usage (Rz - Right Stick Y)
        0x15.toByte(), 0x81.toByte(),       //     Logical Minimum (-127)
        0x25.toByte(), 0x7F.toByte(),       //     Logical Maximum (127)
        0x75.toByte(), 0x08.toByte(),       //     Report Size (8)
        0x95.toByte(), 0x04.toByte(),       //     Report Count (4)
        0x81.toByte(), 0x02.toByte(),       //     Input (Data, Variable, Absolute)
        0x05.toByte(), 0x02.toByte(),       //     Usage Page (Simulation Controls)
        0x09.toByte(), 0xC5.toByte(),       //     Usage (Brake - Left Trigger)
        0x09.toByte(), 0xC4.toByte(),       //     Usage (Accelerator - Right Trigger)
        0x15.toByte(), 0x00.toByte(),       //     Logical Minimum (0)
        0x26.toByte(), 0xFF.toByte(), 0x00.toByte(), // Logical Maximum (255)
        0x75.toByte(), 0x08.toByte(),       //     Report Size (8)
        0x95.toByte(), 0x02.toByte(),       //     Report Count (2)
        0x81.toByte(), 0x02.toByte(),       //     Input (Data, Variable, Absolute)
        0xC0.toByte(),                      //   End Collection
        0x05.toByte(), 0x01.toByte(),       //   Usage Page (Generic Desktop)
        0x09.toByte(), 0x39.toByte(),       //   Usage (Hat switch / D-Pad)
        0x15.toByte(), 0x01.toByte(),       //   Logical Minimum (1)
        0x25.toByte(), 0x08.toByte(),       //   Logical Maximum (8)
        0x35.toByte(), 0x00.toByte(),       //   Physical Minimum (0)
        0x46.toByte(), 0x3B.toByte(), 0x01.toByte(), // Physical Maximum (315)
        0x65.toByte(), 0x14.toByte(),       //   Unit (Eng Rot: Angular Pos)
        0x75.toByte(), 0x04.toByte(),       //   Report Size (4)
        0x95.toByte(), 0x01.toByte(),       //   Report Count (1)
        0x81.toByte(), 0x42.toByte(),       //   Input (Data, Variable, Absolute, Null State)
        // Reset Global Physical Max & Unit so angular degrees do not leak onto subsequent button fields!
        0x45.toByte(), 0x00.toByte(),       //   Physical Maximum (0)
        0x65.toByte(), 0x00.toByte(),       //   Unit (None)
        0x75.toByte(), 0x04.toByte(),       //   Report Size (4)
        0x95.toByte(), 0x01.toByte(),       //   Report Count (1)
        0x81.toByte(), 0x03.toByte(),       //   Input (Constant, Padding)
        0x05.toByte(), 0x09.toByte(),       //   Usage Page (Button)
        0x19.toByte(), 0x01.toByte(),       //   Usage Minimum (1)
        0x29.toByte(), 0x10.toByte(),       //   Usage Maximum (16)
        0x15.toByte(), 0x00.toByte(),       //   Logical Minimum (0)
        0x25.toByte(), 0x01.toByte(),       //   Logical Maximum (1)
        0x75.toByte(), 0x01.toByte(),       //   Report Size (1)
        0x95.toByte(), 0x10.toByte(),       //   Report Count (16)
        0x81.toByte(), 0x02.toByte(),       //   Input (Data, Variable, Absolute) - 16 Buttons
        0xC0.toByte()                       // End Collection
    )

    val CONSUMER_COLLECTION_BYTES: ByteArray = byteArrayOf(
        // ==========================================
        // REPORT 4: 16-BIT CONSUMER CONTROL (MEDIA + ANDROID/iOS SYSTEM KEYS)
        // ==========================================
        0x05.toByte(), 0x0C.toByte(),       // Usage Page (Consumer)
        0x09.toByte(), 0x01.toByte(),       // Usage (Consumer Control)
        0xA1.toByte(), 0x01.toByte(),       // Collection (Application)
        0x85.toByte(), 0x04.toByte(),       //   Report ID (4)
        0x15.toByte(), 0x00.toByte(),       //   Logical Minimum (0)
        0x25.toByte(), 0x01.toByte(),       //   Logical Maximum (1)
        0x75.toByte(), 0x01.toByte(),       //   Report Size (1)
        0x95.toByte(), 0x10.toByte(),       //   Report Count (16)
        // Byte 0 (bits 0..7)
        0x09.toByte(), 0xCD.toByte(),       // Bit 0: Usage (Play/Pause - 0x00CD)
        0x09.toByte(), 0xB5.toByte(),       // Bit 1: Usage (Scan Next Track - 0x00B5)
        0x09.toByte(), 0xB6.toByte(),       // Bit 2: Usage (Scan Previous Track - 0x00B6)
        0x09.toByte(), 0xB7.toByte(),       // Bit 3: Usage (Stop - 0x00B7)
        0x09.toByte(), 0xE9.toByte(),       // Bit 4: Usage (Volume Increment / Camera Shutter - 0x00E9)
        0x09.toByte(), 0xEA.toByte(),       // Bit 5: Usage (Volume Decrement - 0x00EA)
        0x09.toByte(), 0xE2.toByte(),       // Bit 6: Usage (Mute - 0x00E2)
        0x0A.toByte(), 0x24.toByte(), 0x02.toByte(), // Bit 7: Usage (AC Back - 0x0224)
        // Byte 1 (bits 8..15)
        0x0A.toByte(), 0x23.toByte(), 0x02.toByte(), // Bit 8: Usage (AC Home - 0x0223)
        0x0A.toByte(), 0x21.toByte(), 0x02.toByte(), // Bit 9: Usage (AC Search - 0x0221)
        0x09.toByte(), 0x6F.toByte(),       // Bit 10: Usage (Brightness Increment - 0x006F)
        0x09.toByte(), 0x70.toByte(),       // Bit 11: Usage (Brightness Decrement - 0x0070)
        0x0A.toByte(), 0xAE.toByte(), 0x01.toByte(), // Bit 12: Usage (AL Keyboard Layout - 0x01AE)
        0x0A.toByte(), 0x9D.toByte(), 0x02.toByte(), // Bit 13: Usage (AC Next Keyboard Layout Select - 0x029D)
        0x0A.toByte(), 0x9E.toByte(), 0x01.toByte(), // Bit 14: Usage (AL Terminal Lock / Screensaver - 0x019E)
        0x09.toByte(), 0x40.toByte(),       // Bit 15: Usage (Menu - 0x0040)
        0x81.toByte(), 0x02.toByte(),       //   Input (Data, Variable, Absolute)
        0xC0.toByte()                       // End Collection
    )

    /**
     * Full 4-in-1 Composite Descriptor (PC / Android default).
     */
    val COMPOSITE_DESCRIPTOR: ByteArray =
        KEYBOARD_COLLECTION_BYTES + MOUSE_COLLECTION_BYTES + GAMEPAD_COLLECTION_BYTES + CONSUMER_COLLECTION_BYTES

    /**
     * iOS / iPadOS Compatible Descriptor (Keyboard + Mouse + 16-bit Consumer Control, no custom Gamepad collection).
     */
    val IOS_COMPAT_DESCRIPTOR: ByteArray =
        KEYBOARD_COLLECTION_BYTES + MOUSE_COLLECTION_BYTES + CONSUMER_COLLECTION_BYTES

    /**
     * Mouse & Media Remote Only Descriptor (No Keyboard collection -> never hides Android/iOS on-screen soft keyboard!).
     */
    val MOUSE_MEDIA_ONLY_DESCRIPTOR: ByteArray =
        MOUSE_COLLECTION_BYTES + CONSUMER_COLLECTION_BYTES

    /**
     * Dedicated Gamepad Descriptor (Gamepad + Consumer Control).
     */
    val GAMEPAD_ONLY_DESCRIPTOR: ByteArray =
        GAMEPAD_COLLECTION_BYTES + CONSUMER_COLLECTION_BYTES

    fun descriptorForProfile(profile: HidDescriptorProfile): ByteArray = when (profile) {
        HidDescriptorProfile.COMBO_ALL -> COMPOSITE_DESCRIPTOR
        HidDescriptorProfile.IOS_COMPAT -> IOS_COMPAT_DESCRIPTOR
        HidDescriptorProfile.MOUSE_MEDIA_ONLY -> MOUSE_MEDIA_ONLY_DESCRIPTOR
        HidDescriptorProfile.GAMEPAD_ONLY -> GAMEPAD_ONLY_DESCRIPTOR
    }

    fun subclassForProfile(profile: HidDescriptorProfile): Byte = when (profile) {
        HidDescriptorProfile.COMBO_ALL -> SUBCLASS_COMBO
        HidDescriptorProfile.IOS_COMPAT -> SUBCLASS_COMBO
        HidDescriptorProfile.MOUSE_MEDIA_ONLY -> SUBCLASS_MOUSE
        HidDescriptorProfile.GAMEPAD_ONLY -> SUBCLASS_NONE
    }
}
