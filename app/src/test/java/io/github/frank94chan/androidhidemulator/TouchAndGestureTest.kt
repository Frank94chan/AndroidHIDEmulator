package io.github.frank94chan.androidhidemulator

import android.view.MotionEvent
import io.github.frank94chan.androidhidemulator.engine.GestureFrame
import io.github.frank94chan.androidhidemulator.engine.GesturePointer
import io.github.frank94chan.androidhidemulator.engine.GestureRecognizer
import io.github.frank94chan.androidhidemulator.engine.TouchFilter
import io.github.frank94chan.androidhidemulator.engine.TouchFrame
import io.github.frank94chan.androidhidemulator.engine.TouchPointer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.abs

class TouchAndGestureTest {

    @Test
    fun testTouchFilterRejectsPalmToolTypeAndLocksSequenceUntilUp() {
        val filter = TouchFilter(palmRejectionEnabled = true, edgeGuardBandPx = 20f)
        val palmDown = TouchFrame(
            actionMasked = MotionEvent.ACTION_DOWN,
            actionIndex = 0,
            pointers = listOf(TouchPointer(x = 200f, y = 200f, size = 0.2f, toolType = 5))
        )
        assertTrue(filter.shouldRejectFrame(palmDown, 1000f, 1000f))

        // Subsequent normal finger move in the same rejected sequence stays rejected
        val followMove = TouchFrame(
            actionMasked = MotionEvent.ACTION_MOVE,
            actionIndex = 0,
            pointers = listOf(TouchPointer(x = 250f, y = 250f, size = 0.2f, toolType = MotionEvent.TOOL_TYPE_FINGER))
        )
        assertTrue(filter.shouldRejectFrame(followMove, 1000f, 1000f))

        // Lifting releases sequence lock
        val up = TouchFrame(
            actionMasked = MotionEvent.ACTION_UP,
            actionIndex = 0,
            pointers = listOf(TouchPointer(x = 250f, y = 250f, size = 0.2f))
        )
        assertTrue(filter.shouldRejectFrame(up, 1000f, 1000f))

        val nextDown = TouchFrame(
            actionMasked = MotionEvent.ACTION_DOWN,
            actionIndex = 0,
            pointers = listOf(TouchPointer(x = 200f, y = 200f, size = 0.2f))
        )
        assertFalse(filter.shouldRejectFrame(nextDown, 1000f, 1000f))
    }

    @Test
    fun testTouchFilterBypassesOnePointZeroSentinelAndAllowsSecondaryEdgeFinger() {
        val filter = TouchFilter(palmRejectionEnabled = true, edgeGuardBandPx = 24f, palmSizeThreshold = 0.65f)

        // Size 1.0f sentinel must pass, while 0.8f true palm size is rejected
        val sentinelDown = TouchFrame(
            actionMasked = MotionEvent.ACTION_DOWN,
            actionIndex = 0,
            pointers = listOf(TouchPointer(x = 200f, y = 200f, size = 1.0f))
        )
        assertFalse(filter.shouldRejectFrame(sentinelDown, 1000f, 1000f))

        // Secondary finger landing near edge must NOT kill two-finger scroll/tap
        val secondaryEdge = TouchFrame(
            actionMasked = MotionEvent.ACTION_POINTER_DOWN,
            actionIndex = 1,
            pointers = listOf(
                TouchPointer(x = 200f, y = 200f, size = 0.2f),
                TouchPointer(x = 5f, y = 200f, size = 0.2f)
            )
        )
        assertFalse(filter.shouldRejectFrame(secondaryEdge, 1000f, 1000f))
        filter.shouldRejectFrame(TouchFrame(MotionEvent.ACTION_UP, 0, emptyList()), 1000f, 1000f)

        // Primary finger landing inside edge guard band is rejected
        val primaryEdge = TouchFrame(
            actionMasked = MotionEvent.ACTION_DOWN,
            actionIndex = 0,
            pointers = listOf(TouchPointer(x = 5f, y = 200f, size = 0.2f))
        )
        assertTrue(filter.shouldRejectFrame(primaryEdge, 1000f, 1000f))
        filter.shouldRejectFrame(TouchFrame(MotionEvent.ACTION_CANCEL, 0, emptyList()), 1000f, 1000f)

        // Oversized contact (0.8f) is rejected
        val largeContact = TouchFrame(
            actionMasked = MotionEvent.ACTION_DOWN,
            actionIndex = 0,
            pointers = listOf(TouchPointer(x = 300f, y = 300f, size = 0.8f))
        )
        assertTrue(filter.shouldRejectFrame(largeContact, 1000f, 1000f))
    }

    @Test
    fun testGestureRecognizerSingleTapDoubleTapDragAndRightTap() {
        var totalDx = 0f
        var totalDy = 0f
        val clicks = mutableListOf<Int>()
        val dragStates = mutableListOf<Boolean>()

        val recognizer = GestureRecognizer(
            onMove = { dx, dy -> totalDx += dx; totalDy += dy },
            onScroll = { _, _ -> },
            onClick = { clicks.add(it) },
            onDragStateChanged = { dragStates.add(it) },
            onSwipe3Fingers = { _, _ -> },
            onFling = { _, _ -> },
            moveThresholdPx = 8f
        )

        // 1. Single tap -> Left click (1)
        recognizer.onGestureFrame(GestureFrame(MotionEvent.ACTION_DOWN, 0, 100L, listOf(GesturePointer(0, 100f, 100f))))
        recognizer.onGestureFrame(GestureFrame(MotionEvent.ACTION_UP, 0, 160L, listOf(GesturePointer(0, 102f, 101f))))
        assertEquals(listOf(1), clicks)

        // 2. Quick second tap + drag -> drag true then false
        recognizer.onGestureFrame(GestureFrame(MotionEvent.ACTION_DOWN, 0, 220L, listOf(GesturePointer(0, 100f, 100f))))
        assertEquals(listOf(true), dragStates)
        recognizer.onGestureFrame(GestureFrame(MotionEvent.ACTION_MOVE, 0, 240L, listOf(GesturePointer(0, 138f, 100f))))
        assertEquals(30f, totalDx, 0.5f)
        assertEquals(0f, totalDy, 0.5f)
        recognizer.onGestureFrame(GestureFrame(MotionEvent.ACTION_UP, 0, 280L, listOf(GesturePointer(0, 138f, 100f))))
        assertEquals(listOf(true, false), dragStates)

        // 3. Two-finger tap -> Right click (2)
        clicks.clear()
        recognizer.onGestureFrame(GestureFrame(MotionEvent.ACTION_DOWN, 0, 1000L, listOf(GesturePointer(0, 100f, 100f))))
        recognizer.onGestureFrame(
            GestureFrame(
                MotionEvent.ACTION_POINTER_DOWN,
                1,
                1020L,
                listOf(GesturePointer(0, 100f, 100f), GesturePointer(1, 200f, 100f))
            )
        )
        recognizer.onGestureFrame(
            GestureFrame(
                MotionEvent.ACTION_POINTER_UP,
                1,
                1070L,
                listOf(GesturePointer(0, 100f, 100f), GesturePointer(1, 200f, 100f))
            )
        )
        recognizer.onGestureFrame(GestureFrame(MotionEvent.ACTION_UP, 0, 1090L, listOf(GesturePointer(0, 100f, 100f))))
        assertEquals(listOf(2), clicks)
    }

    @Test
    fun testGestureRecognizerTwoFingerScrollFlingAndThreeFingerCentroidRebase() {
        val scrolls = mutableListOf<Pair<Float, Float>>()
        val flings = mutableListOf<Pair<Float, Float>>()
        val swipes3f = mutableListOf<Pair<Int, Int>>()

        val recognizer = GestureRecognizer(
            onMove = { _, _ -> },
            onScroll = { v, h -> scrolls.add(v to h) },
            onClick = { },
            onDragStateChanged = { },
            onSwipe3Fingers = { dx, dy -> swipes3f.add(dx to dy) },
            onFling = { vx, vy -> flings.add(vx to vy) },
            moveThresholdPx = 6f
        )

        // Fast two-finger vertical flick triggers scroll and inertial fling
        recognizer.onGestureFrame(GestureFrame(MotionEvent.ACTION_DOWN, 0, 0L, listOf(GesturePointer(0, 100f, 400f))))
        recognizer.onGestureFrame(
            GestureFrame(
                MotionEvent.ACTION_POINTER_DOWN,
                1,
                10L,
                listOf(GesturePointer(0, 100f, 400f), GesturePointer(1, 200f, 400f))
            )
        )
        recognizer.onGestureFrame(
            GestureFrame(
                MotionEvent.ACTION_MOVE,
                0,
                25L,
                listOf(GesturePointer(0, 100f, 350f), GesturePointer(1, 200f, 350f))
            )
        )
        recognizer.onGestureFrame(
            GestureFrame(
                MotionEvent.ACTION_MOVE,
                0,
                40L,
                listOf(GesturePointer(0, 100f, 270f), GesturePointer(1, 200f, 270f))
            )
        )
        recognizer.onGestureFrame(
            GestureFrame(
                MotionEvent.ACTION_POINTER_UP,
                1,
                45L,
                listOf(GesturePointer(0, 100f, 270f), GesturePointer(1, 200f, 270f))
            )
        )
        recognizer.onGestureFrame(GestureFrame(MotionEvent.ACTION_UP, 0, 50L, listOf(GesturePointer(0, 100f, 270f))))

        assertTrue(scrolls.isNotEmpty())
        assertTrue(flings.size == 1 && abs(flings[0].second) > 0f, "Expected fling after fast two-finger swipe")

        // Three-finger swipe triggers once and 3->2 transition does not cause a scroll jump
        scrolls.clear()
        recognizer.onGestureFrame(GestureFrame(MotionEvent.ACTION_DOWN, 0, 500L, listOf(GesturePointer(0, 100f, 300f))))
        recognizer.onGestureFrame(
            GestureFrame(
                MotionEvent.ACTION_POINTER_DOWN,
                1,
                510L,
                listOf(GesturePointer(0, 100f, 300f), GesturePointer(1, 200f, 300f))
            )
        )
        recognizer.onGestureFrame(
            GestureFrame(
                MotionEvent.ACTION_POINTER_DOWN,
                2,
                520L,
                listOf(GesturePointer(0, 100f, 300f), GesturePointer(1, 200f, 300f), GesturePointer(2, 300f, 300f))
            )
        )
        recognizer.onGestureFrame(
            GestureFrame(
                MotionEvent.ACTION_MOVE,
                0,
                540L,
                listOf(GesturePointer(0, 100f, 200f), GesturePointer(1, 200f, 200f), GesturePointer(2, 300f, 200f))
            )
        )
        assertEquals(listOf(0 to -1), swipes3f)

        // Lift finger 2, then keep remaining two fingers stationary -> zero scroll jump
        recognizer.onGestureFrame(
            GestureFrame(
                MotionEvent.ACTION_POINTER_UP,
                2,
                560L,
                listOf(GesturePointer(0, 100f, 200f), GesturePointer(1, 200f, 200f), GesturePointer(2, 300f, 200f))
            )
        )
        recognizer.onGestureFrame(
            GestureFrame(
                MotionEvent.ACTION_MOVE,
                0,
                580L,
                listOf(GesturePointer(0, 100f, 200f), GesturePointer(1, 200f, 200f))
            )
        )
        assertTrue(scrolls.isEmpty(), "3->2 transition should not emit synthetic scroll jump")
    }
}

