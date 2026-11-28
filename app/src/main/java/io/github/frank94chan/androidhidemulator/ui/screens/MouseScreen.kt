package io.github.frank94chan.androidhidemulator.ui.screens

import android.view.ViewConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.frank94chan.androidhidemulator.engine.GestureRecognizer
import io.github.frank94chan.androidhidemulator.engine.InputEngine
import io.github.frank94chan.androidhidemulator.hid.HidConstants
import io.github.frank94chan.androidhidemulator.ui.components.PadButton
import io.github.frank94chan.androidhidemulator.ui.icons.AppIcons
import io.github.frank94chan.androidhidemulator.ui.keyboard.PortraitMultiGroupKeyboard
import io.github.frank94chan.androidhidemulator.ui.theme.AccentCyan
import io.github.frank94chan.androidhidemulator.ui.theme.AccentGreen
import io.github.frank94chan.androidhidemulator.ui.theme.AccentYellow
import io.github.frank94chan.androidhidemulator.ui.theme.DarkBackground
import io.github.frank94chan.androidhidemulator.ui.theme.DarkBorder
import io.github.frank94chan.androidhidemulator.ui.theme.DarkSurface
import io.github.frank94chan.androidhidemulator.ui.theme.DarkSurfaceVariant
import io.github.frank94chan.androidhidemulator.ui.theme.PrimaryBlue
import io.github.frank94chan.androidhidemulator.ui.theme.TextMuted
import io.github.frank94chan.androidhidemulator.ui.theme.TextPrimary
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class KeyMouseWorkspaceLayout(val label: String) {
    SPLIT_COMBO("键鼠同屏"),
    FULL_TOUCHPAD("大触控板")
}

/**
 * Unified Portrait Mouse & Multi-Group Keyboard Workspace ("键鼠一体工作台").
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun MouseScreen(
    engine: InputEngine,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val settings by engine.settingsFlow.collectAsState()
    var workspaceLayout by rememberSaveable { mutableStateOf(KeyMouseWorkspaceLayout.SPLIT_COMBO) }
    var padWidth by remember { mutableFloatStateOf(0f) }
    var padHeight by remember { mutableFloatStateOf(0f) }
    var isGestureDragging by remember { mutableStateOf(false) }
    var scrollStripAccumulator by remember { mutableFloatStateOf(0f) }

    val gestureRecognizer = remember {
        GestureRecognizer(
            onMove = { dx, dy -> engine.sendMouseMotion(dx, dy) },
            onScroll = { vScroll, hScroll ->
                if (engine.sendMouseWheel(vScroll * 0.35f, -hScroll * 0.35f)) {
                    engine.haptics.performScrollTickHaptic(view)
                }
            },
            onClick = { btnMask ->
                engine.haptics.performGamepadButtonHaptic(
                    isHeavy = (btnMask == HidConstants.MOUSE_BTN_RIGHT),
                    isDown = true,
                    view = view
                )
                engine.pulseMouseButton(btnMask, holdMs = 30L)
            },
            onDragStateChanged = { isDragging ->
                isGestureDragging = isDragging
                engine.haptics.performGamepadButtonHaptic(
                    isHeavy = isDragging,
                    isDown = isDragging,
                    view = view
                )
                engine.sendMouseButton(HidConstants.MOUSE_BTN_LEFT, isDragging)
            },
            onSwipe3Fingers = { _, dirY ->
                engine.haptics.performKeyboardHaptic(isSpecial = true, isDown = true, view = view)
                if (dirY < 0) {
                    engine.performAppSwitch()
                } else {
                    engine.performNavigateHome()
                }
            },
            onFling = { vx, vy ->
                engine.inertiaScroller.startFling(-vx, vy)
            },
            moveThresholdPx = (ViewConfiguration.get(view.context).scaledTouchSlop * 0.40f).coerceIn(5f, 12f),
            onTouchDown = { engine.inertiaScroller.cancel() },
            onTouchUp = { startedFling -> engine.onTouchGestureEnd(keepWheelResidual = startedFling) }
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            gestureRecognizer.reset()
        }
    }

    val showKeyboard = workspaceLayout == KeyMouseWorkspaceLayout.SPLIT_COMBO
    val customKbRatio = settings.keyboardHeightRatio.coerceIn(0.35f, 0.65f)
    val touchpadWeight = if (showKeyboard) (1f - customKbRatio) else 1.0f
    val keyboardWeight = if (showKeyboard) customKbRatio else 0f
    val mouseBtnHeight = if (showKeyboard) 46.dp else 76.dp

    val dpiPresets = remember { listOf(0.8f to "0.8x", 1.0f to "1.0x", 1.5f to "1.5x", 2.0f to "2.0x") }
    val activeDpiIndex = dpiPresets.indexOfFirst { (speed, _) ->
        abs(settings.mouseSensitivity - (speed * 1.2f)) < 0.08f
    }
    val dpiChipLabel = if (activeDpiIndex >= 0) {
        dpiPresets[activeDpiIndex].second
    } else {
        String.format(Locale.US, "%.1fx", settings.mouseSensitivity / 1.2f)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
            .padding(horizontal = 6.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // 1. Compact Top Control Bar (overflow-free on 360dp narrow screens)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(DarkSurface)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                KeyMouseWorkspaceLayout.entries.forEach { mode ->
                    val isSelected = workspaceLayout == mode
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isSelected) PrimaryBlue else DarkSurfaceVariant)
                            .border(
                                width = 1.dp,
                                color = if (isSelected) AccentCyan else DarkBorder,
                                shape = RoundedCornerShape(6.dp)
                            )
                            .clickable {
                                engine.haptics.performKeyboardHaptic(isSpecial = false, isDown = true, view = view)
                                workspaceLayout = mode
                            }
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = mode.label,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) TextPrimary else TextMuted,
                            maxLines = 1
                        )
                    }
                }

                if (showKeyboard) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(DarkSurfaceVariant)
                            .border(1.dp, DarkBorder, RoundedCornerShape(6.dp)),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clickable {
                                    engine.haptics.performKeyboardHaptic(isSpecial = false, isDown = true, view = view)
                                    val next = ((customKbRatio - 0.02f) * 100f).roundToInt() / 100f
                                    engine.settings = settings.copy(keyboardHeightRatio = next.coerceIn(0.35f, 0.65f))
                                }
                                .padding(horizontal = 6.dp, vertical = 3.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("−", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AccentCyan)
                        }
                        Box(
                            modifier = Modifier
                                .clickable {
                                    engine.haptics.performKeyboardHaptic(isSpecial = true, isDown = true, view = view)
                                    engine.settings = settings.copy(keyboardHeightRatio = 0.48f)
                                }
                                .padding(horizontal = 3.dp, vertical = 3.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${(customKbRatio * 100f).roundToInt()}%",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TextPrimary,
                                maxLines = 1
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clickable {
                                    engine.haptics.performKeyboardHaptic(isSpecial = false, isDown = true, view = view)
                                    val next = ((customKbRatio + 0.02f) * 100f).roundToInt() / 100f
                                    engine.settings = settings.copy(keyboardHeightRatio = next.coerceIn(0.35f, 0.65f))
                                }
                                .padding(horizontal = 6.dp, vertical = 3.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("+", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AccentCyan)
                        }
                    }
                }
            }

            // Right: Single Cycling DPI Capsule + Gyro Air-Mouse Toggle
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(AccentCyan.copy(alpha = 0.16f))
                        .border(1.dp, AccentCyan.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                        .clickable {
                            engine.haptics.performKeyboardHaptic(isSpecial = false, isDown = true, view = view)
                            val nextIdx = if (activeDpiIndex >= 0) (activeDpiIndex + 1) % dpiPresets.size else 1
                            engine.settings = settings.copy(mouseSensitivity = dpiPresets[nextIdx].first * 1.2f)
                        }
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.Speed,
                        contentDescription = "循环切换灵敏度",
                        tint = AccentCyan,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = dpiChipLabel,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = AccentCyan,
                        maxLines = 1
                    )
                }

                if (engine.sensorController?.isAvailable() == true) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (settings.gyroEnabled) AccentYellow else DarkSurfaceVariant)
                            .border(1.dp, if (settings.gyroEnabled) AccentYellow else DarkBorder, RoundedCornerShape(6.dp))
                            .clickable {
                                engine.haptics.performKeyboardHaptic(isSpecial = true, isDown = true, view = view)
                                engine.settings = settings.copy(gyroEnabled = !settings.gyroEnabled)
                            }
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (settings.gyroEnabled) "飞鼠●" else "飞鼠",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (settings.gyroEnabled) DarkBackground else TextMuted,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // 2. Upper Ergonomic Zone: Precision Touchpad + Scroll Strip + 1:1:1 Mouse Buttons
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(touchpadWeight),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(12.dp))
                        .background(DarkSurface)
                        .border(
                            width = if (isGestureDragging) 1.5.dp else 1.dp,
                            color = if (isGestureDragging) AccentGreen else DarkBorder,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .onSizeChanged { size ->
                            padWidth = size.width.toFloat()
                            padHeight = size.height.toFloat()
                        }
                        .pointerInteropFilter { event ->
                            if (engine.shouldRejectTouch(event, padWidth, padHeight)) {
                                gestureRecognizer.reset()
                                return@pointerInteropFilter true
                            }
                            gestureRecognizer.onTouchEvent(event)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = AppIcons.Mouse,
                                contentDescription = null,
                                tint = if (isGestureDragging) AccentGreen else TextMuted.copy(alpha = 0.45f),
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (isGestureDragging) "拖拽锁定中 (松手释放)" else "精密触控板",
                                color = if (isGestureDragging) AccentGreen else TextMuted.copy(alpha = 0.55f),
                                fontSize = 13.sp,
                                fontWeight = if (isGestureDragging) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                        Text(
                            text = "单指移动/轻点左键 · 双指右键/滚轮 · 双击长按拖拽 · 三指切窗口",
                            color = TextMuted.copy(alpha = 0.35f),
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .width(46.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(12.dp))
                        .background(DarkSurfaceVariant)
                        .border(1.dp, DarkBorder, RoundedCornerShape(12.dp))
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                engine.inertiaScroller.cancel()
                                scrollStripAccumulator = 0f
                                var moved = false
                                var activeId = down.id
                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == activeId }
                                            ?: event.changes.firstOrNull()
                                            ?: break
                                        activeId = change.id
                                        if (!change.pressed) break
                                        val dy = change.positionChange().y
                                        if (dy != 0f) {
                                            scrollStripAccumulator += abs(dy)
                                            if (moved || scrollStripAccumulator >= 3f) {
                                                moved = true
                                                change.consume()
                                                if (engine.sendMouseWheel(dy * 0.35f)) {
                                                    engine.haptics.performScrollTickHaptic(view)
                                                }
                                            }
                                        }
                                    }
                                } finally {
                                    engine.clearWheelResiduals()
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.UnfoldMore,
                            contentDescription = "Scroll",
                            tint = AccentYellow,
                            modifier = Modifier.size(18.dp)
                        )
                        Text("滚轮", color = TextMuted, fontSize = 10.sp, maxLines = 1)
                    }
                }
            }

            if (!showKeyboard && settings.targetOsPlatform.isMobileOrTablet) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PadButton(
                        label = "◀ 返回",
                        fontSize = 11.sp,
                        shape = RoundedCornerShape(8.dp),
                        activeColor = AccentCyan,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        hapticEnabled = settings.hapticFeedbackEnabled,
                        haptics = engine.haptics,
                        onStateChanged = { isDown -> if (isDown) engine.performNavigateBack() }
                    )
                    PadButton(
                        label = "● 主屏幕",
                        fontSize = 11.sp,
                        shape = RoundedCornerShape(8.dp),
                        activeColor = PrimaryBlue,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        hapticEnabled = settings.hapticFeedbackEnabled,
                        haptics = engine.haptics,
                        onStateChanged = { isDown -> if (isDown) engine.performNavigateHome() }
                    )
                    PadButton(
                        label = "■ 多任务",
                        fontSize = 11.sp,
                        shape = RoundedCornerShape(8.dp),
                        activeColor = AccentCyan,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        hapticEnabled = settings.hapticFeedbackEnabled,
                        haptics = engine.haptics,
                        onStateChanged = { isDown -> if (isDown) engine.performAppSwitch() }
                    )
                    PadButton(
                        label = "⌨️ 软键盘",
                        fontSize = 11.sp,
                        shape = RoundedCornerShape(8.dp),
                        activeColor = AccentYellow,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        hapticEnabled = settings.hapticFeedbackEnabled,
                        haptics = engine.haptics,
                        onStateChanged = { isDown -> if (isDown) engine.performToggleSoftKeyboard() }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(mouseBtnHeight),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    PadButton(
                        label = "左键 (Left)",
                        fontSize = 13.sp,
                        shape = RoundedCornerShape(10.dp),
                        activeColor = PrimaryBlue,
                        modifier = Modifier.fillMaxSize(),
                        hapticEnabled = settings.hapticFeedbackEnabled,
                        haptics = engine.haptics,
                        onStateChanged = { isDown ->
                            engine.sendMouseButton(HidConstants.MOUSE_BTN_LEFT, isDown)
                        }
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    PadButton(
                        label = "中键 (Mid)",
                        fontSize = 13.sp,
                        shape = RoundedCornerShape(10.dp),
                        activeColor = AccentYellow,
                        modifier = Modifier.fillMaxSize(),
                        hapticEnabled = settings.hapticFeedbackEnabled,
                        isHeavyHaptic = true,
                        haptics = engine.haptics,
                        onStateChanged = { isDown ->
                            engine.sendMouseButton(HidConstants.MOUSE_BTN_MIDDLE, isDown)
                        }
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    PadButton(
                        label = "右键 (Right)",
                        fontSize = 13.sp,
                        shape = RoundedCornerShape(10.dp),
                        activeColor = AccentCyan,
                        modifier = Modifier.fillMaxSize(),
                        hapticEnabled = settings.hapticFeedbackEnabled,
                        isHeavyHaptic = true,
                        haptics = engine.haptics,
                        onStateChanged = { isDown ->
                            engine.sendMouseButton(HidConstants.MOUSE_BTN_RIGHT, isDown)
                        }
                    )
                }
            }
        }

        if (showKeyboard && keyboardWeight > 0f) {
            PortraitMultiGroupKeyboard(
                engine = engine,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(keyboardWeight)
            )
        }
    }
}
