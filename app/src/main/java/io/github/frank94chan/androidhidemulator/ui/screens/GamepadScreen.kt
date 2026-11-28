package io.github.frank94chan.androidhidemulator.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import io.github.frank94chan.androidhidemulator.engine.InputEngine
import io.github.frank94chan.androidhidemulator.hid.HidConstants
import io.github.frank94chan.androidhidemulator.ui.components.DpadWidget
import io.github.frank94chan.androidhidemulator.ui.components.PadButton
import io.github.frank94chan.androidhidemulator.ui.components.VirtualStick
import io.github.frank94chan.androidhidemulator.ui.theme.AccentCyan
import io.github.frank94chan.androidhidemulator.ui.theme.AccentGreen
import io.github.frank94chan.androidhidemulator.ui.theme.AccentRed
import io.github.frank94chan.androidhidemulator.ui.theme.AccentYellow
import io.github.frank94chan.androidhidemulator.ui.theme.DarkBackground
import io.github.frank94chan.androidhidemulator.ui.theme.DarkBorder
import io.github.frank94chan.androidhidemulator.ui.theme.DarkSurface
import io.github.frank94chan.androidhidemulator.ui.theme.DarkSurfaceVariant
import io.github.frank94chan.androidhidemulator.ui.theme.PrimaryBlue
import io.github.frank94chan.androidhidemulator.ui.theme.TextMuted
import io.github.frank94chan.androidhidemulator.ui.theme.TextPrimary

@Composable
fun GamepadScreen(
    engine: InputEngine,
    modifier: Modifier = Modifier
) {
    var isTurboEnabled by remember { mutableStateOf(false) }
    val settings by engine.settingsFlow.collectAsState()
    val haptics = settings.hapticFeedbackEnabled
    val view = LocalView.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Top Ergonomic Shoulder & Trigger Bumper Bar:
        // [LT 扳机] [LB 肩键]  |  [SELECT] [TURBO] [HOME] [体感] [震动] [START]  |  [RB 肩键] [RT 扳机]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Trigger (LT) - Outer curved corner
            PadButton(
                label = "LT 扳机",
                fontSize = 13.sp,
                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 8.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
                activeColor = PrimaryBlue,
                modifier = Modifier.weight(0.95f).fillMaxHeight(),
                hapticEnabled = haptics,
                isHeavyHaptic = true,
                haptics = engine.haptics,
                onStateChanged = { isDown ->
                    engine.sendGamepadLeftTrigger(if (isDown) 1.0f else 0.0f)
                }
            )

            // Left Bumper (LB) - Inner shoulder
            PadButton(
                label = "LB 肩键",
                fontSize = 13.sp,
                shape = RoundedCornerShape(8.dp),
                activeColor = AccentCyan,
                modifier = Modifier.weight(0.92f).fillMaxHeight(),
                hapticEnabled = haptics,
                haptics = engine.haptics,
                onStateChanged = { isDown ->
                    engine.sendGamepadButton(HidConstants.GAMEPAD_BTN_LB, isDown)
                }
            )

            // Center Console System Deck (Select, Turbo, Home, Gyro, Haptics, Start)
            Row(
                modifier = Modifier
                    .weight(3.15f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(DarkSurface)
                    .border(1.dp, DarkBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 5.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Back / Select
                PadButton(
                    label = "SELECT",
                    fontSize = 11.sp,
                    shape = RoundedCornerShape(6.dp),
                    activeColor = PrimaryBlue,
                    modifier = Modifier.weight(1.05f).fillMaxHeight(),
                    hapticEnabled = haptics,
                    haptics = engine.haptics,
                    onStateChanged = { isDown ->
                        engine.sendGamepadButton(HidConstants.GAMEPAD_BTN_SELECT, isDown)
                    }
                )

                // Turbo Toggle
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isTurboEnabled) AccentYellow else DarkSurfaceVariant)
                        .border(1.dp, if (isTurboEnabled) AccentYellow else DarkBorder, RoundedCornerShape(6.dp))
                        .clickable {
                            isTurboEnabled = !isTurboEnabled
                            engine.haptics.performGamepadButtonHaptic(isHeavy = true, isDown = true, view = view)
                        }
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isTurboEnabled) "TURBO ●" else "TURBO",
                        color = if (isTurboEnabled) DarkBackground else TextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Home / Guide Center Button
                PadButton(
                    label = "HOME",
                    fontSize = 11.sp,
                    shape = RoundedCornerShape(8.dp),
                    activeColor = AccentYellow,
                    modifier = Modifier.weight(0.95f).fillMaxHeight(),
                    hapticEnabled = haptics,
                    isHeavyHaptic = true,
                    haptics = engine.haptics,
                    onStateChanged = { isDown ->
                        engine.sendGamepadButton(HidConstants.GAMEPAD_BTN_HOME, isDown)
                    }
                )

                // Gyro Aiming Toggle
                if (engine.sensorController?.isAvailable() == true) {
                    Box(
                        modifier = Modifier
                            .weight(0.95f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (settings.gyroEnabled) AccentCyan else DarkSurfaceVariant)
                            .border(1.dp, if (settings.gyroEnabled) AccentCyan else DarkBorder, RoundedCornerShape(6.dp))
                            .clickable {
                                engine.haptics.performGamepadButtonHaptic(isHeavy = true, isDown = true, view = view)
                                engine.settings = settings.copy(gyroEnabled = !settings.gyroEnabled)
                            }
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (settings.gyroEnabled) "体感 ●" else "体感",
                            color = if (settings.gyroEnabled) DarkBackground else TextMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Haptic Vibration Toggle
                Box(
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (haptics) AccentGreen else DarkSurfaceVariant)
                        .border(1.dp, if (haptics) AccentGreen else DarkBorder, RoundedCornerShape(6.dp))
                        .clickable {
                            val newState = !haptics
                            engine.settings = settings.copy(hapticFeedbackEnabled = newState)
                            if (newState) {
                                engine.haptics.performGamepadButtonHaptic(isHeavy = true, isDown = true, view = view)
                            }
                        }
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (haptics) "震动 ●" else "震动",
                        color = if (haptics) DarkBackground else TextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Start / Menu
                PadButton(
                    label = "START",
                    fontSize = 11.sp,
                    shape = RoundedCornerShape(6.dp),
                    activeColor = PrimaryBlue,
                    modifier = Modifier.weight(1.05f).fillMaxHeight(),
                    hapticEnabled = haptics,
                    haptics = engine.haptics,
                    onStateChanged = { isDown ->
                        engine.sendGamepadButton(HidConstants.GAMEPAD_BTN_START, isDown)
                    }
                )
            }

            // Right Bumper (RB) - Inner shoulder
            PadButton(
                label = "RB 肩键",
                fontSize = 13.sp,
                shape = RoundedCornerShape(8.dp),
                activeColor = AccentCyan,
                modifier = Modifier.weight(0.92f).fillMaxHeight(),
                hapticEnabled = haptics,
                haptics = engine.haptics,
                onStateChanged = { isDown ->
                    engine.sendGamepadButton(HidConstants.GAMEPAD_BTN_RB, isDown)
                }
            )

            // Right Trigger (RT) - Outer curved corner
            PadButton(
                label = "RT 扳机",
                fontSize = 13.sp,
                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 16.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
                activeColor = PrimaryBlue,
                modifier = Modifier.weight(0.95f).fillMaxHeight(),
                hapticEnabled = haptics,
                isHeavyHaptic = true,
                haptics = engine.haptics,
                onStateChanged = { isDown ->
                    engine.sendGamepadRightTrigger(if (isDown) 1.0f else 0.0f)
                }
            )
        }

        // Main Landscape Handheld Body:
        // Uses side-by-side staggered columns inside each handgrip zone so Left Stick + D-Pad
        // and Right Stick + ABXY follow a natural diagonal thumb arc without ever overlapping.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // LEFT HANDGRIP ZONE: Outer-Top Left Analog Stick + Inner-Bottom 8-Way D-Pad
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(16.dp))
                    .background(DarkSurface.copy(alpha = 0.55f))
                    .border(1.dp, DarkBorder, RoundedCornerShape(16.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                val primaryStickSize = min(maxWidth * 0.50f, (maxHeight - 18.dp) * 0.80f).coerceIn(96.dp, 165.dp)
                val secondaryDpadSize = min(maxWidth * 0.44f, (maxHeight - 18.dp) * 0.72f).coerceIn(88.dp, 145.dp)

                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    // Outer Column (Top-aligned): Left Analog Stick
                    Column(
                        modifier = Modifier
                            .weight(1.08f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.Top,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(modifier = Modifier.size(primaryStickSize)) {
                            VirtualStick(
                                onStickMoved = { x, y ->
                                    engine.sendGamepadLeftStick(x, y)
                                },
                                isDynamicOrigin = settings.dynamicStickOrigin,
                                deadzone = settings.stickDeadzone,
                                hapticEnabled = haptics,
                                haptics = engine.haptics
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(text = "左摇杆 (LS)", fontSize = 10.sp, color = TextMuted, maxLines = 1)
                    }

                    // Inner Column (Bottom-aligned): 8-Way D-Pad
                    Column(
                        modifier = Modifier
                            .weight(0.92f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.Bottom,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        DpadWidget(
                            widgetSize = secondaryDpadSize,
                            hapticEnabled = haptics,
                            haptics = engine.haptics,
                            onDirectionChanged = { hat ->
                                engine.sendGamepadHat(hat)
                            }
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(text = "十字键 (D-Pad)", fontSize = 10.sp, color = TextMuted, maxLines = 1)
                    }
                }
            }

            // CENTER CONSOLE BRIDGE: L3 Stick Click, Live Axis/Trigger Telemetry HUD, R3 Stick Click
            Column(
                modifier = Modifier
                    .width(94.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(14.dp))
                    .background(DarkSurface)
                    .border(1.dp, DarkBorder, RoundedCornerShape(14.dp))
                    .padding(vertical = 8.dp, horizontal = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // L3 Stick Press (Full bridge width, single line)
                PadButton(
                    label = "L3 按压",
                    fontSize = 12.sp,
                    shape = RoundedCornerShape(8.dp),
                    activeColor = AccentCyan,
                    modifier = Modifier.fillMaxWidth().height(40.dp),
                    hapticEnabled = haptics,
                    isHeavyHaptic = true,
                    haptics = engine.haptics,
                    onStateChanged = { isDown ->
                        engine.sendGamepadButton(HidConstants.GAMEPAD_BTN_L3, isDown)
                    }
                )

                // Real-time Axis & Status Mini-HUD (isolated to prevent 120Hz stick recomposition storms)
                GamepadTelemetryMiniHud(
                    engine = engine,
                    isTurboEnabled = isTurboEnabled,
                    turboFrequencyHz = settings.turboFrequencyHz
                )

                // R3 Stick Press (Full bridge width, single line)
                PadButton(
                    label = "R3 按压",
                    fontSize = 12.sp,
                    shape = RoundedCornerShape(8.dp),
                    activeColor = AccentCyan,
                    modifier = Modifier.fillMaxWidth().height(40.dp),
                    hapticEnabled = haptics,
                    isHeavyHaptic = true,
                    haptics = engine.haptics,
                    onStateChanged = { isDown ->
                        engine.sendGamepadButton(HidConstants.GAMEPAD_BTN_R3, isDown)
                    }
                )
            }

            // RIGHT HANDGRIP ZONE: Inner-Bottom Right Analog Stick + Outer-Top ABXY Action Cluster
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(16.dp))
                    .background(DarkSurface.copy(alpha = 0.55f))
                    .border(1.dp, DarkBorder, RoundedCornerShape(16.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                val primaryClusterSize = min(maxWidth * 0.50f, (maxHeight - 18.dp) * 0.80f).coerceIn(104.dp, 168.dp)
                val secondaryStickSize = min(maxWidth * 0.44f, (maxHeight - 18.dp) * 0.72f).coerceIn(88.dp, 145.dp)
                val abxyBtnSize = (primaryClusterSize * 0.34f).coerceIn(36.dp, 54.dp)

                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    // Inner Column (Bottom-aligned): Right Analog Stick (Camera / Aim)
                    Column(
                        modifier = Modifier
                            .weight(0.92f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.Bottom,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(modifier = Modifier.size(secondaryStickSize)) {
                            VirtualStick(
                                onStickMoved = { x, y ->
                                    engine.sendGamepadRightStick(x, y)
                                },
                                isDynamicOrigin = settings.dynamicStickOrigin,
                                deadzone = settings.stickDeadzone,
                                hapticEnabled = haptics,
                                haptics = engine.haptics
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(text = "右摇杆 (RS)", fontSize = 10.sp, color = TextMuted, maxLines = 1)
                    }

                    // Outer Column (Top-aligned): ABXY Action Diamond Cluster
                    Column(
                        modifier = Modifier
                            .weight(1.08f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.Top,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier.size(primaryClusterSize),
                            contentAlignment = Alignment.Center
                        ) {
                            // Y (Top)
                            Box(modifier = Modifier.align(Alignment.TopCenter)) {
                                PadButton(
                                    label = "Y",
                                    size = abxyBtnSize,
                                    activeColor = AccentYellow,
                                    hapticEnabled = haptics,
                                    haptics = engine.haptics,
                                    onStateChanged = { isDown ->
                                        engine.sendGamepadButton(HidConstants.GAMEPAD_BTN_Y, isDown, isTurboEnabled)
                                    }
                                )
                            }
                            // X (Left)
                            Box(modifier = Modifier.align(Alignment.CenterStart)) {
                                PadButton(
                                    label = "X",
                                    size = abxyBtnSize,
                                    activeColor = PrimaryBlue,
                                    hapticEnabled = haptics,
                                    haptics = engine.haptics,
                                    onStateChanged = { isDown ->
                                        engine.sendGamepadButton(HidConstants.GAMEPAD_BTN_X, isDown, isTurboEnabled)
                                    }
                                )
                            }
                            // B (Right)
                            Box(modifier = Modifier.align(Alignment.CenterEnd)) {
                                PadButton(
                                    label = "B",
                                    size = abxyBtnSize,
                                    activeColor = AccentRed,
                                    hapticEnabled = haptics,
                                    haptics = engine.haptics,
                                    onStateChanged = { isDown ->
                                        engine.sendGamepadButton(HidConstants.GAMEPAD_BTN_B, isDown, isTurboEnabled)
                                    }
                                )
                            }
                            // A (Bottom)
                            Box(modifier = Modifier.align(Alignment.BottomCenter)) {
                                PadButton(
                                    label = "A",
                                    size = abxyBtnSize,
                                    activeColor = AccentGreen,
                                    hapticEnabled = haptics,
                                    haptics = engine.haptics,
                                    onStateChanged = { isDown ->
                                        engine.sendGamepadButton(HidConstants.GAMEPAD_BTN_A, isDown, isTurboEnabled)
                                    }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(text = "动作键 (ABXY)", fontSize = 10.sp, color = TextMuted, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun GamepadTelemetryMiniHud(
    engine: InputEngine,
    isTurboEnabled: Boolean,
    turboFrequencyHz: Int
) {
    val snapshot by engine.stateMachine.snapshotFlow.collectAsState()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = "LS %.1f,%.1f".format(snapshot.gamepadLeftStickX, snapshot.gamepadLeftStickY),
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            color = AccentCyan,
            maxLines = 1
        )
        Text(
            text = "RS %.1f,%.1f".format(snapshot.gamepadRightStickX, snapshot.gamepadRightStickY),
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            color = AccentGreen,
            maxLines = 1
        )
        if (isTurboEnabled) {
            Text(
                text = "${turboFrequencyHz}Hz连发",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = AccentYellow,
                maxLines = 1
            )
        }
    }
}
