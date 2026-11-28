package io.github.frank94chan.androidhidemulator.ui.components

import android.view.MotionEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import io.github.frank94chan.androidhidemulator.engine.HapticFeedbackController
import io.github.frank94chan.androidhidemulator.ui.theme.AccentCyan
import io.github.frank94chan.androidhidemulator.ui.theme.DarkBorder
import io.github.frank94chan.androidhidemulator.ui.theme.DarkSurfaceVariant
import io.github.frank94chan.androidhidemulator.ui.theme.PrimaryBlue
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun VirtualStick(
    onStickMoved: (x: Float, y: Float) -> Unit,
    modifier: Modifier = Modifier,
    isDynamicOrigin: Boolean = true,
    deadzone: Float = 0.12f,
    hapticEnabled: Boolean = true,
    haptics: HapticFeedbackController? = null
) {
    var viewWidth by remember { mutableFloatStateOf(0f) }
    var viewHeight by remember { mutableFloatStateOf(0f) }
    var originX by remember { mutableFloatStateOf(0f) }
    var originY by remember { mutableFloatStateOf(0f) }
    var thumbX by remember { mutableFloatStateOf(0f) }
    var thumbY by remember { mutableFloatStateOf(0f) }
    var isTouching by remember { mutableStateOf(false) }
    var activePointerId by remember { mutableStateOf<Int?>(null) }
    var wasAtRim by remember { mutableStateOf(false) }
    var wasOutsideDeadzone by remember { mutableStateOf(false) }

    val view = LocalView.current
    val fallbackHaptics = remember(view.context) {
        HapticFeedbackController(view.context)
    }
    val activeHaptics = haptics ?: fallbackHaptics

    DisposableEffect(Unit) {
        onDispose {
            activePointerId = null
            if (isTouching) {
                isTouching = false
                wasAtRim = false
                wasOutsideDeadzone = false
                onStickMoved(0f, 0f)
            }
        }
    }

    fun computeMaxRadius(): Float {
        val minDim = min(viewWidth, viewHeight)
        return if (minDim > 0f) minDim * 0.36f else 130f
    }

    fun updateStickFromTouch(touchX: Float, touchY: Float) {
        val maxRadius = computeMaxRadius().coerceAtLeast(1f)
        val dx = touchX - originX
        val dy = touchY - originY
        val distance = sqrt(dx * dx + dy * dy)
        val clampedDist = min(distance, maxRadius)
        val angle = atan2(dy, dx)
        thumbX = originX + clampedDist * cos(angle)
        thumbY = originY + clampedDist * sin(angle)

        val normMag = clampedDist / maxRadius
        if (hapticEnabled) {
            val nowOutsideDeadzone = normMag > (deadzone + 0.04f)
            if (nowOutsideDeadzone && !wasOutsideDeadzone) {
                activeHaptics.performStickHaptic(isRimHit = false, view = view)
            }
            wasOutsideDeadzone = normMag > deadzone

            if (normMag >= 0.98f && !wasAtRim) {
                wasAtRim = true
                activeHaptics.performStickHaptic(isRimHit = true, view = view)
            } else if (normMag < 0.88f) {
                wasAtRim = false
            }
        }

        val normX = normMag * cos(angle)
        val normY = normMag * sin(angle)
        onStickMoved(normX, normY)
    }

    fun startStickAt(pointerId: Int, x: Float, y: Float) {
        activePointerId = pointerId
        isTouching = true
        wasAtRim = false
        wasOutsideDeadzone = false
        if (hapticEnabled) {
            activeHaptics.performStickHaptic(isRimHit = false, view = view)
        }
        if (isDynamicOrigin) {
            originX = x
            originY = y
            thumbX = x
            thumbY = y
            onStickMoved(0f, 0f)
        } else {
            originX = viewWidth / 2f
            originY = viewHeight / 2f
            updateStickFromTouch(x, y)
        }
    }

    fun releaseStick(triggerHaptic: Boolean) {
        if (isTouching && hapticEnabled && triggerHaptic) {
            activeHaptics.performStickHaptic(isRimHit = false, view = view)
        }
        activePointerId = null
        isTouching = false
        wasAtRim = false
        wasOutsideDeadzone = false
        originX = viewWidth / 2f
        originY = viewHeight / 2f
        thumbX = originX
        thumbY = originY
        onStickMoved(0f, 0f)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { size ->
                viewWidth = size.width.toFloat()
                viewHeight = size.height.toFloat()
                if (!isTouching) {
                    originX = viewWidth / 2f
                    originY = viewHeight / 2f
                    thumbX = originX
                    thumbY = originY
                }
            }
            .pointerInteropFilter { event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        startStickAt(event.getPointerId(0), event.getX(0), event.getY(0))
                    }
                    MotionEvent.ACTION_POINTER_DOWN -> {
                        if (activePointerId == null) {
                            val idx = event.actionIndex
                            startStickAt(event.getPointerId(idx), event.getX(idx), event.getY(idx))
                        }
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val pid = activePointerId
                        if (pid != null) {
                            val idx = event.findPointerIndex(pid)
                            if (idx >= 0) {
                                updateStickFromTouch(event.getX(idx), event.getY(idx))
                            }
                        }
                    }
                    MotionEvent.ACTION_POINTER_UP -> {
                        val liftedId = event.getPointerId(event.actionIndex)
                        if (liftedId == activePointerId) {
                            releaseStick(triggerHaptic = true)
                        }
                    }
                    MotionEvent.ACTION_UP -> {
                        releaseStick(triggerHaptic = true)
                    }
                    MotionEvent.ACTION_CANCEL -> {
                        releaseStick(triggerHaptic = false)
                    }
                }
                true
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = if (isDynamicOrigin && isTouching) Offset(originX, originY) else Offset(size.width / 2f, size.height / 2f)
            val maxRadius = (min(size.width, size.height) * 0.36f).coerceAtLeast(60f)
            val thumbRadius = maxRadius * 0.35f

            drawCircle(
                color = DarkSurfaceVariant.copy(alpha = if (isTouching) 0.6f else 0.3f),
                radius = maxRadius,
                center = center
            )
            drawCircle(
                color = if (wasAtRim) AccentCyan else DarkBorder,
                radius = maxRadius,
                center = center,
                style = Stroke(width = if (wasAtRim) 4.5f else 3f)
            )

            drawCircle(
                color = DarkBorder.copy(alpha = 0.5f),
                radius = maxRadius * deadzone,
                center = center,
                style = Stroke(width = 1.5f)
            )

            val currentThumb = if (isTouching) Offset(thumbX, thumbY) else center
            drawCircle(
                color = if (isTouching) PrimaryBlue else PrimaryBlue.copy(alpha = 0.5f),
                radius = thumbRadius,
                center = currentThumb
            )
            drawCircle(
                color = AccentCyan,
                radius = thumbRadius,
                center = currentThumb,
                style = Stroke(width = 2.5f)
            )
        }
    }
}
