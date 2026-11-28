package io.github.frank94chan.androidhidemulator

import io.github.frank94chan.androidhidemulator.engine.InputEngine
import io.github.frank94chan.androidhidemulator.engine.InputStateMachine
import io.github.frank94chan.androidhidemulator.hid.HidConstants
import io.github.frank94chan.androidhidemulator.model.AppSettings
import io.github.frank94chan.androidhidemulator.model.DeviceModeType
import io.github.frank94chan.androidhidemulator.model.LayoutOrientation
import io.github.frank94chan.androidhidemulator.model.ModifierKeyMode
import io.github.frank94chan.androidhidemulator.transport.MockTransport
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class InputStateMachineTest {

    private lateinit var stateMachine: InputStateMachine

    @BeforeEach
    fun setUp() {
        stateMachine = InputStateMachine()
    }

    @Test
    fun testMouseButtonTransitions() {
        assertEquals(0, stateMachine.getMouseButtons())

        // Press Left Button
        stateMachine.setMouseButton(HidConstants.MOUSE_BTN_LEFT, true)
        assertEquals(HidConstants.MOUSE_BTN_LEFT, stateMachine.getMouseButtons())

        // Press Right Button while Left is down
        stateMachine.setMouseButton(HidConstants.MOUSE_BTN_RIGHT, true)
        assertEquals(HidConstants.MOUSE_BTN_LEFT or HidConstants.MOUSE_BTN_RIGHT, stateMachine.getMouseButtons())

        // Release Left Button
        stateMachine.setMouseButton(HidConstants.MOUSE_BTN_LEFT, false)
        assertEquals(HidConstants.MOUSE_BTN_RIGHT, stateMachine.getMouseButtons())

        // Release Right Button
        stateMachine.setMouseButton(HidConstants.MOUSE_BTN_RIGHT, false)
        assertEquals(0, stateMachine.getMouseButtons())
    }

    @Test
    fun testKeyboardTransitionsAndLatch() {
        assertTrue(stateMachine.getActiveKeys().isEmpty())

        // Press Key A
        stateMachine.setKey(HidConstants.KEY_A, true)
        assertTrue(stateMachine.getActiveKeys().contains(HidConstants.KEY_A))

        // Press Key B
        stateMachine.setKey(HidConstants.KEY_B, true)
        assertEquals(2, stateMachine.getActiveKeys().size)

        // Toggle Shift Latch
        val latched = stateMachine.toggleModifierLatch(HidConstants.MOD_LSHIFT)
        assertTrue(latched)
        assertTrue(stateMachine.isModifierLatched(HidConstants.MOD_LSHIFT))
        assertEquals(HidConstants.MOD_LSHIFT, stateMachine.getModifiers())

        // Untoggle Shift Latch
        val unlatched = stateMachine.toggleModifierLatch(HidConstants.MOD_LSHIFT)
        assertFalse(unlatched)
        assertFalse(stateMachine.isModifierLatched(HidConstants.MOD_LSHIFT))
        assertEquals(0, stateMachine.getModifiers())
    }

    @Test
    fun testGamepadState() {
        stateMachine.setGamepadLeftStick(0.75f, -0.5f)
        val (lx, ly) = stateMachine.getGamepadLeftStick()
        assertEquals(0.75f, lx, 0.001f)
        assertEquals(-0.5f, ly, 0.001f)

        stateMachine.setGamepadHat(HidConstants.HAT_UP_RIGHT)
        assertEquals(HidConstants.HAT_UP_RIGHT, stateMachine.getGamepadHat())

        stateMachine.setGamepadButton(HidConstants.GAMEPAD_BTN_A, true)
        assertEquals(HidConstants.GAMEPAD_BTN_A, stateMachine.getGamepadButtons())
    }

    @Test
    fun testFailSafeResetAll() {
        // Set up active states across all device classes
        stateMachine.setMouseButton(HidConstants.MOUSE_BTN_LEFT or HidConstants.MOUSE_BTN_MIDDLE, true)
        stateMachine.setKey(HidConstants.KEY_SPACE, true)
        stateMachine.toggleModifierLatch(HidConstants.MOD_LCTRL)
        stateMachine.setGamepadLeftStick(1.0f, 1.0f)
        stateMachine.setGamepadButton(HidConstants.GAMEPAD_BTN_START, true)
        stateMachine.setGamepadHat(HidConstants.HAT_DOWN)

        // Perform Fail-safe Reset All
        stateMachine.resetAll(clearLatches = true)

        assertEquals(0, stateMachine.getMouseButtons())
        assertTrue(stateMachine.getActiveKeys().isEmpty())
        assertEquals(0, stateMachine.getModifiers())
        assertFalse(stateMachine.isModifierLatched(HidConstants.MOD_LCTRL))
        assertEquals(0f, stateMachine.getGamepadLeftStick().first, 0.001f)
        assertEquals(0f, stateMachine.getGamepadLeftStick().second, 0.001f)
        assertEquals(0, stateMachine.getGamepadButtons())
        assertEquals(HidConstants.HAT_CENTER, stateMachine.getGamepadHat())
    }

    @Test
    fun testSubpixelMouseAndWheelAccumulation() {
        val transport = MockTransport().apply { initialize() }
        val engine = InputEngine(transport)

        val beforeMouse = transport.diagnostics.value.packetsSent
        engine.sendMouseMotion(0.4f, 0.4f)
        assertEquals(beforeMouse, transport.diagnostics.value.packetsSent)
        engine.sendMouseMotion(0.5f, 0.5f)
        assertEquals(beforeMouse + 1, transport.diagnostics.value.packetsSent)

        val beforeWheel = transport.diagnostics.value.packetsSent
        engine.sendMouseWheel(0.4f, 0f)
        engine.sendMouseWheel(0.4f, 0f)
        assertEquals(beforeWheel, transport.diagnostics.value.packetsSent)
        engine.sendMouseWheel(0.4f, 0f)
        assertEquals(beforeWheel + 1, transport.diagnostics.value.packetsSent)
    }

    @Test
    fun testIndependentGamepadSticksAndTriggers() {
        val transport = MockTransport().apply { initialize() }
        val engine = InputEngine(transport)

        // Moving Left Stick must not overwrite Right Stick
        engine.sendGamepadRightStick(0.8f, -0.6f)
        engine.sendGamepadLeftStick(0.5f, 0.5f)
        val (rx, ry) = engine.stateMachine.getGamepadRightStick()
        assertTrue(rx > 0.7f)
        assertTrue(ry < -0.5f)

        // Pressing LT must not overwrite RT
        engine.sendGamepadRightTrigger(1.0f)
        engine.sendGamepadLeftTrigger(1.0f)
        assertEquals(1.0f to 1.0f, engine.stateMachine.getGamepadTriggers())
    }

    @Test
    fun testGamepadSplitStickDeadzoneAndEventLogging() {
        val transport = MockTransport().apply { initialize() }
        val engine = InputEngine(transport)

        // Sub-deadzone stick deflections (< 0.12f default) must clamp to 0f
        engine.sendGamepadLeftStick(0.05f, -0.08f)
        val (lxZero, lyZero) = engine.stateMachine.getGamepadLeftStick()
        assertEquals(0f, lxZero, 0.001f)
        assertEquals(0f, lyZero, 0.001f)

        // Deflections above deadzone must rescale smoothly and preserve the other stick
        engine.sendGamepadRightStick(1.0f, -1.0f)
        engine.sendGamepadLeftStick(0.56f, 0f)
        val (lx, _) = engine.stateMachine.getGamepadLeftStick()
        val (rx, ry) = engine.stateMachine.getGamepadRightStick()
        assertTrue(lx > 0.45f)
        assertEquals(1.0f, rx, 0.001f)
        assertEquals(-1.0f, ry, 0.001f)
        assertTrue(engine.recentEvents.value.isNotEmpty())
    }

    @Test
    fun testModifierHoldNotClobberedByPreviousUnlatch() {
        // Latch and then unlatch Shift
        assertTrue(stateMachine.toggleModifierLatch(HidConstants.MOD_LSHIFT))
        assertFalse(stateMachine.toggleModifierLatch(HidConstants.MOD_LSHIFT))
        assertEquals(0, stateMachine.getModifiers())

        // Now hold Shift in HOLD mode and clear one-shot modifiers after a key release
        stateMachine.setModifier(HidConstants.MOD_LSHIFT, true)
        assertEquals(HidConstants.MOD_LSHIFT, stateMachine.getModifiers())
        val afterOneShotClear = stateMachine.clearOneShotModifiers(forceClearLatched = false)
        assertEquals(HidConstants.MOD_LSHIFT, afterOneShotClear)

        // Releasing held Shift clears it
        stateMachine.setModifier(HidConstants.MOD_LSHIFT, false)
        assertEquals(0, stateMachine.getModifiers())
    }

    @Test
    fun testFailSafeClearsPointerAndWheelResidual() {
        val transport = MockTransport().apply { initialize() }
        val engine = InputEngine(transport)

        // Buffer sub-pixel motion / wheel residue, then trigger a P0 release.
        engine.sendMouseMotion(0.4f, 0.4f)
        engine.sendMouseWheel(0.4f, 0.4f)
        val before = transport.diagnostics.value.packetsSent
        engine.emergencyClearAll()

        // After the release, one small sample must not be promoted to a full step by
        // stale residue; it has to be buffered again from zero.
        engine.sendMouseMotion(0.4f, 0.4f)
        engine.sendMouseWheel(0.4f, 0.4f)
        assertEquals(before, transport.diagnostics.value.packetsSent)
    }

    @Test
    fun testSlowPointerSamplesAreNotAmplifiedByAcceleration() {
        val transport = MockTransport().apply { initialize() }
        val engine = InputEngine(transport)
        val before = transport.diagnostics.value.packetsSent
        repeat(3) { engine.sendMouseMotion(0.2f, 0.2f) }
        assertEquals(before, transport.diagnostics.value.packetsSent)
    }

    @Test
    fun testWheelResidualAccumulatesAcrossSamples() {
        val transport = MockTransport().apply { initialize() }
        val engine = InputEngine(transport)
        val before = transport.diagnostics.value.packetsSent
        engine.sendMouseWheel(0.6f)
        engine.sendMouseWheel(0.6f)
        assertTrue(transport.diagnostics.value.packetsSent > before)
    }

    @Test
    fun testGamepadTurboReleaseStopsButtonImmediately() {
        val transport = MockTransport().apply { initialize() }
        val engine = InputEngine(transport)

        // Press A with turbo=true, then release A with turbo=true
        engine.sendGamepadButton(HidConstants.GAMEPAD_BTN_A, isDown = true, isTurbo = true)
        engine.sendGamepadButton(HidConstants.GAMEPAD_BTN_A, isDown = false, isTurbo = true)
        assertEquals(0, engine.stateMachine.getGamepadButtons() and HidConstants.GAMEPAD_BTN_A)
    }

    @Test
    fun testOneShotModifierConsumedOnFirstKeyDownWithoutLeakingToRolloverKey() {
        val transport = MockTransport().apply { initialize() }
        val engine = InputEngine(
            transport = transport,
            initialSettings = AppSettings(modifierKeyMode = ModifierKeyMode.ONE_SHOT)
        )

        // Tap Shift in ONE_SHOT mode
        assertTrue(engine.toggleModifier(HidConstants.MOD_LSHIFT))
        assertEquals(HidConstants.MOD_LSHIFT, engine.stateMachine.getModifiers())

        // Press 'A' down -> consumes one-shot Shift after sending [Shift, A]
        engine.sendKey(HidConstants.KEY_A, true)
        assertEquals(0, engine.stateMachine.getModifiers())

        // Rollover press 'B' before 'A' is released -> Shift must already be cleared
        engine.sendKey(HidConstants.KEY_B, true)
        assertEquals(0, engine.stateMachine.getModifiers())

        engine.sendKey(HidConstants.KEY_A, false)
        engine.sendKey(HidConstants.KEY_B, false)
        assertTrue(engine.stateMachine.getActiveKeys().isEmpty())
    }

    @Test
    fun testMousePulseCancelledCleanlyWhenDragStartsImmediately() {
        val transport = MockTransport().apply { initialize() }
        val engine = InputEngine(transport)

        // Tap 1 triggers pulseMouseButton, then immediate double-tap drag starts
        engine.pulseMouseButton(HidConstants.MOUSE_BTN_LEFT, holdMs = 50L)
        assertEquals(HidConstants.MOUSE_BTN_LEFT, engine.stateMachine.getMouseButtons())

        engine.sendMouseButton(HidConstants.MOUSE_BTN_LEFT, true)
        assertEquals(HidConstants.MOUSE_BTN_LEFT, engine.stateMachine.getMouseButtons())

        engine.sendMouseButton(HidConstants.MOUSE_BTN_LEFT, false)
        assertEquals(0, engine.stateMachine.getMouseButtons())
    }

    @Test
    fun testModePreferredOrientationsAndLegacyTouchpadMapping() {
        assertEquals(4, DeviceModeType.entries.size)
        assertEquals(LayoutOrientation.PORTRAIT, DeviceModeType.MOUSE.preferredOrientation)
        assertEquals(LayoutOrientation.PORTRAIT, DeviceModeType.PRESENTER.preferredOrientation)
        assertEquals(LayoutOrientation.PORTRAIT, DeviceModeType.KEYBOARD.preferredOrientation)
        assertEquals(LayoutOrientation.LANDSCAPE, DeviceModeType.GAMEPAD.preferredOrientation)
        // Legacy "mode_touchpad" / "TOUCHPAD" preferences must seamlessly resolve to unified MOUSE mode
        assertEquals(DeviceModeType.MOUSE, DeviceModeType.fromId("mode_touchpad"))
        assertEquals(DeviceModeType.MOUSE, DeviceModeType.fromId("TOUCHPAD"))
    }

    @Test
    fun testCapsLockToggleAndHostLedSync() {
        val transport = MockTransport().apply { initialize() }
        val engine = InputEngine(transport)

        assertFalse(engine.stateMachine.isCapsLockOn())
        assertFalse(engine.stateMachine.snapshotFlow.value.capsLockOn)

        // Pressing CAPS_LOCK down toggles local CapsLock state immediately
        engine.sendKey(HidConstants.KEY_CAPS_LOCK, true)
        assertTrue(engine.stateMachine.isCapsLockOn())
        assertTrue(engine.stateMachine.snapshotFlow.value.capsLockOn)

        // Releasing CAPS_LOCK keeps CapsLock latched on
        engine.sendKey(HidConstants.KEY_CAPS_LOCK, false)
        assertTrue(engine.stateMachine.isCapsLockOn())

        // Pressing CAPS_LOCK a second time turns CapsLock off
        engine.sendKey(HidConstants.KEY_CAPS_LOCK, true)
        assertFalse(engine.stateMachine.isCapsLockOn())
        engine.sendKey(HidConstants.KEY_CAPS_LOCK, false)
    }

    @Test
    fun testBoostedDefaultHapticIntensity() {
        val defaults = AppSettings()
        assertTrue(defaults.hapticIntensity >= 1.5f, "Default hapticIntensity should be boosted (> 1.4f)")
        assertEquals(0.48f, defaults.keyboardHeightRatio, 0.001f)
        assertEquals(2, io.github.frank94chan.androidhidemulator.ui.screens.KeyMouseWorkspaceLayout.entries.size)
    }

    @Test
    fun testGamepadDuplicateReportSuppressionForPowerEfficiency() {
        val transport = MockTransport().apply { initialize() }
        val engine = InputEngine(transport)

        val initialSent = transport.diagnostics.value.packetsSent
        // First deflection above deadzone sends 1 report
        engine.sendGamepadLeftStick(0.5f, 0.5f)
        val afterFirst = transport.diagnostics.value.packetsSent
        assertEquals(initialSent + 1, afterFirst)

        // Identical deflection (e.g. stationary finger emitting 120Hz ACTION_MOVE) must be suppressed
        repeat(10) {
            engine.sendGamepadLeftStick(0.5f, 0.5f)
        }
        assertEquals(afterFirst, transport.diagnostics.value.packetsSent)

        // Returning to center (0, 0) sends the release report
        engine.sendGamepadLeftStick(0f, 0f)
        assertEquals(afterFirst + 1, transport.diagnostics.value.packetsSent)
    }
}
