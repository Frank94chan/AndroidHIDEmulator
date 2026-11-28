package io.github.frank94chan.androidhidemulator.ui.components

import android.view.MotionEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.frank94chan.androidhidemulator.engine.HapticFeedbackController
import io.github.frank94chan.androidhidemulator.hid.HidConstants
import io.github.frank94chan.androidhidemulator.ui.theme.AccentCyan
import io.github.frank94chan.androidhidemulator.ui.theme.DarkBorder
import io.github.frank94chan.androidhidemulator.ui.theme.DarkSurfaceVariant
import kotlin.math.atan2
import kotlin.math.min
import kotlin.math.sqrt

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun DpadWidget(
    onDirectionChanged: (hat: Byte) -> Unit,
    modifier: Modifier = Modifier,
    widgetSize: Dp = 150.dp,
    hapticEnabled: Boolean = true,
    haptics: HapticFeedbackController? = null
) {
    var activeHat by remember { mutableStateOf(HidConstants.HAT_CENTER) }
    var activePointerId by remember { mutableStateOf<Int?>(null) }
    var widgetWidthPx by remember { mutableFloatStateOf(0f) }
    var widgetHeightPx by remember { mutableFloatStateOf(0f) }
    val view = LocalView.current
    val fallbackHaptics = remember(view.context) {
        HapticFeedbackController(view.context)
    }
    val activeHaptics = haptics ?: fallbackHaptics

    DisposableEffect(Unit) {
        onDispose {
            activePointerId = null
            if (activeHat != HidConstants.HAT_CENTER) {
                activeHat = HidConstants.HAT_CENTER
                onDirectionChanged(HidConstants.HAT_CENTER)
            }
        }
    }

    fun updateDirectionAt(x: Float, y: Float) {
        val cx = if (widgetWidthPx > 0f) widgetWidthPx / 2f else 200f
        val cy = if (widgetHeightPx > 0f) widgetHeightPx / 2f else 200f
        val relX = x - cx
        val relY = y - cy
        val dist = sqrt(relX * relX + relY * relY)
        val deadzoneRadius = min(cx, cy) * 0.20f

        val newHat = if (dist < deadzoneRadius) {
            HidConstants.HAT_CENTER
        } else {
            val deg = Math.toDegrees(atan2(relY.toDouble(), relX.toDouble()))
            when {
                deg in -112.5..-67.5 -> HidConstants.HAT_UP
                deg in -67.5..-22.5 -> HidConstants.HAT_UP_RIGHT
                deg in -22.5..22.5 -> HidConstants.HAT_RIGHT
                deg in 22.5..67.5 -> HidConstants.HAT_DOWN_RIGHT
                deg in 67.5..112.5 -> HidConstants.HAT_DOWN
                deg in 112.5..157.5 -> HidConstants.HAT_DOWN_LEFT
                deg in -157.5..-112.5 -> HidConstants.HAT_UP_LEFT
                else -> HidConstants.HAT_LEFT
            }
        }
        if (newHat != activeHat) {
            activeHat = newHat
            if (hapticEnabled) {
                activeHaptics.performDpadHaptic(
                    isCenterRelease = (newHat == HidConstants.HAT_CENTER),
                    view = view
                )
            }
            onDirectionChanged(activeHat)
        }
    }

    fun releaseDpad(triggerHaptic: Boolean) {
        activePointerId = null
        if (activeHat != HidConstants.HAT_CENTER) {
            activeHat = HidConstants.HAT_CENTER
            if (hapticEnabled && triggerHaptic) {
                activeHaptics.performDpadHaptic(isCenterRelease = true, view = view)
            }
            onDirectionChanged(HidConstants.HAT_CENTER)
        }
    }

    Box(
        modifier = modifier
            .size(widgetSize)
            .onSizeChanged { size ->
                widgetWidthPx = size.width.toFloat()
                widgetHeightPx = size.height.toFloat()
            }
            .pointerInteropFilter { event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        activePointerId = event.getPointerId(0)
                        updateDirectionAt(event.getX(0), event.getY(0))
                    }
                    MotionEvent.ACTION_POINTER_DOWN -> {
                        if (activePointerId == null) {
                            val idx = event.actionIndex
                            activePointerId = event.getPointerId(idx)
                            updateDirectionAt(event.getX(idx), event.getY(idx))
                        }
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val pid = activePointerId
                        if (pid != null) {
                            val idx = event.findPointerIndex(pid)
                            if (idx >= 0) {
                                updateDirectionAt(event.getX(idx), event.getY(idx))
                            }
                        }
                    }
                    MotionEvent.ACTION_POINTER_UP -> {
                        val liftedId = event.getPointerId(event.actionIndex)
                        if (liftedId == activePointerId) {
                            releaseDpad(triggerHaptic = true)
                        }
                    }
                    MotionEvent.ACTION_UP -> {
                        releaseDpad(triggerHaptic = true)
                    }
                    MotionEvent.ACTION_CANCEL -> {
                        releaseDpad(triggerHaptic = false)
                    }
                }
                true
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val minDim = min(size.width, size.height)
            val center = Offset(size.width / 2f, size.height / 2f)
            val armLength = minDim * 0.46f
            val armWidth = minDim * 0.32f
            val corner = CornerRadius(minDim * 0.08f, minDim * 0.08f)

            drawRoundRect(
                color = DarkSurfaceVariant,
                topLeft = Offset(center.x - armLength, center.y - armWidth / 2f),
                size = Size(armLength * 2f, armWidth),
                cornerRadius = corner
            )
            drawRoundRect(
                color = DarkBorder,
                topLeft = Offset(center.x - armLength, center.y - armWidth / 2f),
                size = Size(armLength * 2f, armWidth),
                cornerRadius = corner,
                style = Stroke(width = 2f)
            )

            drawRoundRect(
                color = DarkSurfaceVariant,
                topLeft = Offset(center.x - armWidth / 2f, center.y - armLength),
                size = Size(armWidth, armLength * 2f),
                cornerRadius = corner
            )
            drawRoundRect(
                color = DarkBorder,
                topLeft = Offset(center.x - armWidth / 2f, center.y - armLength),
                size = Size(armWidth, armLength * 2f),
                cornerRadius = corner,
                style = Stroke(width = 2f)
            )

            drawCircle(
                color = DarkBorder.copy(alpha = 0.6f),
                radius = armWidth * 0.25f,
                center = center
            )

            if (activeHat != HidConstants.HAT_CENTER) {
                val cardinalOffset = armLength * 0.65f
                val diagOffset = armLength * 0.46f
                val highlightOffset = when (activeHat) {
                    HidConstants.HAT_UP -> Offset(center.x, center.y - cardinalOffset)
                    HidConstants.HAT_UP_RIGHT -> Offset(center.x + diagOffset, center.y - diagOffset)
                    HidConstants.HAT_RIGHT -> Offset(center.x + cardinalOffset, center.y)
                    HidConstants.HAT_DOWN_RIGHT -> Offset(center.x + diagOffset, center.y + diagOffset)
                    HidConstants.HAT_DOWN -> Offset(center.x, center.y + cardinalOffset)
                    HidConstants.HAT_DOWN_LEFT -> Offset(center.x - diagOffset, center.y + diagOffset)
                    HidConstants.HAT_LEFT -> Offset(center.x - cardinalOffset, center.y)
                    HidConstants.HAT_UP_LEFT -> Offset(center.x - diagOffset, center.y - diagOffset)
                    else -> center
                }
                drawCircle(color = AccentCyan, radius = minDim * 0.11f, center = highlightOffset)
            }
        }
    }
}
