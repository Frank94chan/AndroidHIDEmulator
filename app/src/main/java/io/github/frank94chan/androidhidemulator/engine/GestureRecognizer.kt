package io.github.frank94chan.androidhidemulator.engine

import android.os.SystemClock
import android.view.MotionEvent
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Pure-Kotlin gesture frame inputs enabling deterministic JVM testing without framework mocks.
 */
data class GesturePointer(
    val id: Int,
    val x: Float,
    val y: Float
)

data class GestureFrame(
    val actionMasked: Int,
    val actionIndex: Int,
    val eventTimeMs: Long,
    val pointers: List<GesturePointer>
)

/**
 * Multi-finger touchpad gesture processor.
 */
class GestureRecognizer(
    private val onMove: (dx: Float, dy: Float) -> Unit,
    private val onScroll: (vScroll: Float, hScroll: Float) -> Unit,
    private val onClick: (buttonMask: Int) -> Unit,
    private val onDragStateChanged: (isDragging: Boolean) -> Unit,
    private val onSwipe3Fingers: (directionX: Int, directionY: Int) -> Unit,
    private val onFling: (vx: Float, vy: Float) -> Unit,
    private val moveThresholdPx: Float = 8f,
    private val onTouchDown: () -> Unit = {},
    private val onTouchUp: (startedFling: Boolean) -> Unit = {}
) {
    private var lastX = 0f
    private var lastY = 0f
    private var downX = 0f
    private var downY = 0f
    private var downTime = 0L

    private var pointerCount = 0
    private var maxPointerCountInGesture = 0
    private var isDragging = false
    private var hasMovedSignificantly = false
    private var wasTwoFingerScroll = false
    private var twoFingerMoved = false
    private var twoFingerTapTriggered = false
    private var threeFingerSwipeTriggered = false
    private var lastTapUpTime = 0L

    private var downTwoFingerX = 0f
    private var downTwoFingerY = 0f
    private var lastTwoFingerY = 0f
    private var lastTwoFingerX = 0f
    private var lastThreeFingerY = 0f

    private var lastMoveTime = 0L
    private var lastTwoFingerMoveTime = 0L
    private var velocityX = 0f
    private var velocityY = 0f

    companion object {
        private const val TAP_TIMEOUT_MS = 220L
        private const val DOUBLE_TAP_TIMEOUT_MS = 300L
        private const val FLING_STALE_WINDOW_MS = 55L
        private const val MIN_FLING_VELOCITY_PX_PER_SEC = 650f
    }

    fun onTouchEvent(event: MotionEvent): Boolean {
        val count = event.pointerCount.coerceAtLeast(0)
        val pointers = ArrayList<GesturePointer>(count)
        for (i in 0 until count) {
            pointers.add(
                GesturePointer(
                    id = event.getPointerId(i),
                    x = event.getX(i),
                    y = event.getY(i)
                )
            )
        }
        val eventTime = event.eventTime.takeIf { it > 0L } ?: SystemClock.uptimeMillis()
        return onGestureFrame(
            GestureFrame(
                actionMasked = event.actionMasked,
                actionIndex = event.actionIndex,
                eventTimeMs = eventTime,
                pointers = pointers
            )
        )
    }

    fun onGestureFrame(frame: GestureFrame): Boolean {
        val now = frame.eventTimeMs
        val action = frame.actionMasked
        val pointers = frame.pointers
        pointerCount = pointers.size

        when (action) {
            MotionEvent.ACTION_DOWN -> {
                if (pointers.isEmpty()) return true
                val primary = pointers[0]
                onTouchDown()
                downX = primary.x
                downY = primary.y
                lastX = primary.x
                lastY = primary.y
                downTime = now
                maxPointerCountInGesture = 1
                hasMovedSignificantly = false
                wasTwoFingerScroll = false
                twoFingerMoved = false
                twoFingerTapTriggered = false
                threeFingerSwipeTriggered = false
                velocityX = 0f
                velocityY = 0f
                lastMoveTime = now
                lastTwoFingerMoveTime = 0L

                if (lastTapUpTime > 0L && now - lastTapUpTime < DOUBLE_TAP_TIMEOUT_MS) {
                    isDragging = true
                    lastTapUpTime = 0L
                    onDragStateChanged(true)
                }
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                maxPointerCountInGesture = maxOf(maxPointerCountInGesture, pointerCount)
                if (pointerCount > 1 && isDragging) {
                    isDragging = false
                    onDragStateChanged(false)
                }
                if (pointerCount == 2) {
                    twoFingerMoved = false
                    downTwoFingerX = (pointers[0].x + pointers[1].x) / 2f
                    downTwoFingerY = (pointers[0].y + pointers[1].y) / 2f
                    lastTwoFingerX = downTwoFingerX
                    lastTwoFingerY = downTwoFingerY
                } else if (pointerCount == 3) {
                    lastThreeFingerY = (pointers[0].y + pointers[1].y + pointers[2].y) / 3f
                }
            }

            MotionEvent.ACTION_MOVE -> {
                val dt = maxOf(1L, now - lastMoveTime)

                if (pointerCount == 1) {
                    val curX = pointers[0].x
                    val curY = pointers[0].y
                    val dx = curX - lastX
                    val dy = curY - lastY

                    val dist = sqrt((curX - downX) * (curX - downX) + (curY - downY) * (curY - downY))
                    if (dist > moveThresholdPx) {
                        if (!hasMovedSignificantly) {
                            hasMovedSignificantly = true
                            val excessRatio = ((dist - moveThresholdPx) / dist).coerceIn(0f, 1f)
                            val initialDx = (curX - downX) * excessRatio
                            val initialDy = (curY - downY) * excessRatio
                            if (initialDx != 0f || initialDy != 0f) {
                                onMove(initialDx, initialDy)
                            }
                        } else if (dx != 0f || dy != 0f) {
                            onMove(dx, dy)
                        }
                        val alpha = (dt / (dt + 40f)).coerceIn(0.1f, 0.6f)
                        velocityX += ((dx / dt) * 1000f - velocityX) * alpha
                        velocityY += ((dy / dt) * 1000f - velocityY) * alpha
                    }
                    lastX = curX
                    lastY = curY
                } else if (pointerCount == 2) {
                    val cur2X = (pointers[0].x + pointers[1].x) / 2f
                    val cur2Y = (pointers[0].y + pointers[1].y) / 2f
                    if (!twoFingerMoved) {
                        val dist2 = sqrt(
                            (cur2X - downTwoFingerX) * (cur2X - downTwoFingerX) +
                                (cur2Y - downTwoFingerY) * (cur2Y - downTwoFingerY)
                        )
                        if (dist2 > moveThresholdPx) {
                            twoFingerMoved = true
                            hasMovedSignificantly = true
                            wasTwoFingerScroll = true
                            val excessRatio = ((dist2 - moveThresholdPx) / dist2).coerceIn(0f, 1f)
                            val initScrollDx = (cur2X - downTwoFingerX) * excessRatio
                            val initScrollDy = (cur2Y - downTwoFingerY) * excessRatio
                            if (abs(initScrollDx) > 0.2f || abs(initScrollDy) > 0.2f) {
                                onScroll(initScrollDy, initScrollDx)
                                lastTwoFingerMoveTime = now
                            }
                            lastTwoFingerX = cur2X
                            lastTwoFingerY = cur2Y
                        }
                    } else {
                        val scrollDx = cur2X - lastTwoFingerX
                        val scrollDy = cur2Y - lastTwoFingerY
                        if (abs(scrollDx) > 0.5f || abs(scrollDy) > 0.5f) {
                            hasMovedSignificantly = true
                            wasTwoFingerScroll = true
                            lastTwoFingerMoveTime = now
                            onScroll(scrollDy, scrollDx)
                            val alpha = (dt / (dt + 30f)).coerceIn(0.15f, 0.65f)
                            velocityX += ((scrollDx / dt) * 1000f - velocityX) * alpha
                            velocityY += ((scrollDy / dt) * 1000f - velocityY) * alpha
                        } else {
                            velocityX *= 0.4f
                            velocityY *= 0.4f
                        }
                        lastTwoFingerX = cur2X
                        lastTwoFingerY = cur2Y
                    }
                } else if (pointerCount == 3) {
                    val curY = (pointers[0].y + pointers[1].y + pointers[2].y) / 3f
                    val dy = curY - lastThreeFingerY
                    if (!threeFingerSwipeTriggered && abs(dy) > 40f) {
                        hasMovedSignificantly = true
                        threeFingerSwipeTriggered = true
                        onSwipe3Fingers(0, if (dy > 0) 1 else -1)
                        lastThreeFingerY = curY
                    }
                }
                lastMoveTime = now
            }

            MotionEvent.ACTION_POINTER_UP -> {
                val removedIdx = frame.actionIndex
                val remainingIdx = if (removedIdx == 0) 1 else 0
                if (remainingIdx < pointers.size) {
                    lastX = pointers[remainingIdx].x
                    lastY = pointers[remainingIdx].y
                    downX = lastX
                    downY = lastY
                }
                if (pointerCount == 3) {
                    var sumX = 0f
                    var sumY = 0f
                    var count = 0
                    for (i in pointers.indices) {
                        if (i == removedIdx) continue
                        sumX += pointers[i].x
                        sumY += pointers[i].y
                        count++
                    }
                    if (count > 0) {
                        val cx = sumX / count
                        val cy = sumY / count
                        downTwoFingerX = cx
                        downTwoFingerY = cy
                        lastTwoFingerX = cx
                        lastTwoFingerY = cy
                    }
                }
                if (pointerCount == 2 && maxPointerCountInGesture == 2 &&
                    !twoFingerMoved && !twoFingerTapTriggered && (now - downTime < TAP_TIMEOUT_MS)
                ) {
                    twoFingerTapTriggered = true
                    onClick(1 shl 1)
                }
            }

            MotionEvent.ACTION_UP -> {
                val duration = now - downTime
                if (maxPointerCountInGesture == 1 && !hasMovedSignificantly && duration < TAP_TIMEOUT_MS) {
                    if (isDragging) {
                        isDragging = false
                        onDragStateChanged(false)
                        lastTapUpTime = 0L
                    } else {
                        onClick(1 shl 0)
                        lastTapUpTime = now
                    }
                } else if (isDragging) {
                    isDragging = false
                    onDragStateChanged(false)
                    lastTapUpTime = 0L
                } else if (wasTwoFingerScroll && hasMovedSignificantly) {
                    val sinceLast2fMove = now - lastTwoFingerMoveTime
                    val speedPxPerSec = sqrt(velocityX * velocityX + velocityY * velocityY)
                    if (lastTwoFingerMoveTime > 0L &&
                        sinceLast2fMove <= FLING_STALE_WINDOW_MS &&
                        speedPxPerSec >= MIN_FLING_VELOCITY_PX_PER_SEC
                    ) {
                        onFling(velocityX * 0.08f, velocityY * 0.08f)
                        wasTwoFingerScroll = false
                        maxPointerCountInGesture = 0
                        threeFingerSwipeTriggered = false
                        onTouchUp(true)
                        return true
                    }
                }
                wasTwoFingerScroll = false
                maxPointerCountInGesture = 0
                threeFingerSwipeTriggered = false
                onTouchUp(false)
            }

            MotionEvent.ACTION_CANCEL -> {
                reset()
                onTouchUp(false)
            }
        }
        return true
    }

    fun reset() {
        if (isDragging) {
            isDragging = false
            onDragStateChanged(false)
        }
        hasMovedSignificantly = false
        wasTwoFingerScroll = false
        twoFingerMoved = false
        twoFingerTapTriggered = false
        threeFingerSwipeTriggered = false
        pointerCount = 0
        maxPointerCountInGesture = 0
        lastThreeFingerY = 0f
        velocityX = 0f
        velocityY = 0f
    }
}
