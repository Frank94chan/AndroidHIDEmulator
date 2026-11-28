package io.github.frank94chan.androidhidemulator.ui.components

import android.view.MotionEvent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.frank94chan.androidhidemulator.engine.HapticFeedbackController
import io.github.frank94chan.androidhidemulator.ui.theme.DarkBorder
import io.github.frank94chan.androidhidemulator.ui.theme.DarkSurfaceVariant
import io.github.frank94chan.androidhidemulator.ui.theme.TextMuted
import io.github.frank94chan.androidhidemulator.ui.theme.TextPrimary

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun PadButton(
    label: String,
    onStateChanged: (isDown: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subLabel: String? = null,
    activeColor: Color = Color(0xFF3D82F6),
    shape: Shape = CircleShape,
    size: Dp = Dp.Unspecified,
    fontSize: TextUnit = 15.sp,
    subFontSize: TextUnit = 10.sp,
    maxLines: Int = 1,
    hapticEnabled: Boolean = true,
    isHeavyHaptic: Boolean = false,
    haptics: HapticFeedbackController? = null
) {
    var isPressed by remember { mutableStateOf(false) }
    var pressedPointerId by remember { mutableStateOf<Int?>(null) }
    val view = LocalView.current
    val fallbackHaptics = remember(view.context) {
        HapticFeedbackController(view.context)
    }
    val activeHaptics = haptics ?: fallbackHaptics

    DisposableEffect(label) {
        onDispose {
            if (isPressed) {
                isPressed = false
                pressedPointerId = null
                onStateChanged(false)
            }
        }
    }

    val bgColor by animateColorAsState(
        targetValue = if (isPressed) activeColor else DarkSurfaceVariant,
        label = "BtnBgAnim"
    )

    val layoutModifier = when {
        size != Dp.Unspecified -> modifier.size(size)
        modifier === Modifier -> Modifier.size(56.dp)
        else -> modifier
    }

    Box(
        modifier = layoutModifier
            .clip(shape)
            .background(bgColor)
            .border(1.5.dp, if (isPressed) activeColor else DarkBorder, shape)
            .pointerInteropFilter { event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        pressedPointerId = event.getPointerId(0)
                        isPressed = true
                        if (hapticEnabled) {
                            activeHaptics.performGamepadButtonHaptic(
                                isHeavy = isHeavyHaptic,
                                isDown = true,
                                view = view
                            )
                        }
                        onStateChanged(true)
                    }
                    MotionEvent.ACTION_POINTER_DOWN -> {
                        if (pressedPointerId == null) {
                            pressedPointerId = event.getPointerId(event.actionIndex)
                            isPressed = true
                            if (hapticEnabled) {
                                activeHaptics.performGamepadButtonHaptic(
                                    isHeavy = isHeavyHaptic,
                                    isDown = true,
                                    view = view
                                )
                            }
                            onStateChanged(true)
                        }
                    }
                    MotionEvent.ACTION_POINTER_UP -> {
                        val removedIdx = event.actionIndex
                        val liftedPointerId = event.getPointerId(removedIdx)
                        if (liftedPointerId == pressedPointerId) {
                            pressedPointerId = null
                            if (isPressed) {
                                isPressed = false
                                if (hapticEnabled) {
                                    activeHaptics.performGamepadButtonHaptic(
                                        isHeavy = isHeavyHaptic,
                                        isDown = false,
                                        view = view
                                    )
                                }
                                onStateChanged(false)
                            }
                        }
                    }
                    MotionEvent.ACTION_UP -> {
                        pressedPointerId = null
                        if (isPressed) {
                            isPressed = false
                            if (hapticEnabled) {
                                activeHaptics.performGamepadButtonHaptic(
                                    isHeavy = isHeavyHaptic,
                                    isDown = false,
                                    view = view
                                )
                            }
                            onStateChanged(false)
                        }
                    }
                    MotionEvent.ACTION_CANCEL -> {
                        pressedPointerId = null
                        if (isPressed) {
                            isPressed = false
                            onStateChanged(false)
                        }
                    }
                }
                true
            }
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        if (subLabel != null) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = label,
                    color = TextPrimary,
                    fontSize = fontSize,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = subLabel,
                    color = if (isPressed) TextPrimary.copy(alpha = 0.9f) else TextMuted,
                    fontSize = subFontSize,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            Text(
                text = label,
                color = TextPrimary,
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
                maxLines = maxLines,
                softWrap = maxLines > 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}
