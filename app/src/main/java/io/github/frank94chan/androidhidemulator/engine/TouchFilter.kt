package io.github.frank94chan.androidhidemulator.engine

import android.view.MotionEvent

/**
 * Pure-Kotlin pointer contact representation enabling deterministic JVM tests alongside [MotionEvent].
 */
data class TouchPointer(
    val x: Float,
    val y: Float,
    val size: Float = 0.2f,
    val toolType: Int = MotionEvent.TOOL_TYPE_FINGER
)

data class TouchFrame(
    val actionMasked: Int,
    val actionIndex: Int,
    val pointers: List<TouchPointer>
)

/**
 * Palm rejection and edge guard touch filter.
 */
class TouchFilter(
    @Volatile var palmRejectionEnabled: Boolean = true,
    @Volatile var edgeGuardBandPx: Float = 24f,
    var palmSizeThreshold: Float = 0.65f
) {
    private var rejectingSequence = false

    fun shouldRejectEvent(
        event: MotionEvent,
        viewWidth: Float,
        viewHeight: Float
    ): Boolean {
        val count = event.pointerCount.coerceAtLeast(0)
        val pointers = ArrayList<TouchPointer>(count)
        for (i in 0 until count) {
            pointers.add(
                TouchPointer(
                    x = event.getX(i),
                    y = event.getY(i),
                    size = event.getSize(i),
                    toolType = event.getToolType(i)
                )
            )
        }
        return shouldRejectFrame(
            TouchFrame(
                actionMasked = event.actionMasked,
                actionIndex = event.actionIndex,
                pointers = pointers
            ),
            viewWidth = viewWidth,
            viewHeight = viewHeight
        )
    }

    fun shouldRejectFrame(
        frame: TouchFrame,
        viewWidth: Float,
        viewHeight: Float
    ): Boolean {
        val action = frame.actionMasked
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            val rejected = rejectingSequence
            rejectingSequence = false
            return rejected
        }
        if (!palmRejectionEnabled) return false
        if (rejectingSequence) return true

        // TOOL_TYPE_PALM == 5 (symbolic constant requires API 33; kept as literal for minSdk 28).
        for (pointer in frame.pointers) {
            if (pointer.toolType == 5) {
                rejectingSequence = true
                return true
            }
        }

        // Bypass 1.0f sentinel reported by some touch panels for every normal finger.
        if ((action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) &&
            frame.pointers.isNotEmpty()
        ) {
            val idx = frame.actionIndex.coerceIn(0, frame.pointers.lastIndex)
            val size = frame.pointers[idx].size
            if (size in 0.01f..0.99f && size > palmSizeThreshold) {
                rejectingSequence = true
                return true
            }
        }

        // Edge guard applies only to the initial primary contact so secondary fingers can scroll/tap freely.
        if (action == MotionEvent.ACTION_DOWN && viewWidth > 0f && viewHeight > 0f && frame.pointers.isNotEmpty()) {
            val guard = edgeGuardBandPx.coerceAtMost(minOf(viewWidth, viewHeight) / 4f)
            val primary = frame.pointers[0]
            if (guard > 0f &&
                (primary.x < guard || primary.x > (viewWidth - guard) ||
                    primary.y < guard || primary.y > (viewHeight - guard))
            ) {
                rejectingSequence = true
                return true
            }
        }
        return false
    }
}
