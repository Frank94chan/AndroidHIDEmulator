package io.github.frank94chan.androidhidemulator.engine

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.pow

/**
 * Simulates smooth inertial scroll deceleration with instant cancelability and deduplicated finish callbacks.
 */
class InertiaScroller(
    private val scope: CoroutineScope,
    private val onStep: (dx: Float, dy: Float) -> Unit,
    private val onFinished: () -> Unit = {}
) {
    private var flingJob: Job? = null
    private var currentFinishedFlag: AtomicBoolean? = null

    fun startFling(initialVx: Float, initialVy: Float, friction: Float = 0.83f) {
        cancel()
        if (abs(initialVx) < 4f && abs(initialVy) < 4f) return

        val finished = AtomicBoolean(false)
        currentFinishedFlag = finished
        flingJob = scope.launch {
            var vx = initialVx
            var vy = initialVy
            val intervalMs = 16L
            var lastStepNs = System.nanoTime()

            try {
                while (isActive && (abs(vx) > 2.5f || abs(vy) > 2.5f)) {
                    onStep(vx * 0.05f, vy * 0.05f)
                    val nowNs = System.nanoTime()
                    val dtMs = ((nowNs - lastStepNs) / 1_000_000f).coerceIn(1f, 64f)
                    lastStepNs = nowNs
                    val decay = friction.toDouble().pow((dtMs / intervalMs).toDouble()).toFloat()
                    vx *= decay
                    vy *= decay
                    delay(intervalMs)
                }
            } finally {
                if (finished.compareAndSet(false, true)) {
                    onFinished()
                }
            }
        }
    }

    fun cancel() {
        val job = flingJob
        val finished = currentFinishedFlag
        flingJob = null
        currentFinishedFlag = null
        if (job != null) {
            job.cancel()
            if (finished != null && finished.compareAndSet(false, true)) {
                onFinished()
            }
        }
    }
}
