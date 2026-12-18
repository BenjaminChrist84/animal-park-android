package io.github.benjaminchrist84.animalpark.core.world3d

import kotlin.math.hypot

/**
 * Tells a tap on the island from a drag, like the web's `input/pointerInput.js`: a press is a tap only if the finger
 * is lifted within [maxDurationMs] and never moved farther than [slopPx] from where it touched down. The web only
 * compares the start and the end; here the farthest point counts, so a drag that comes back to its start is no tap
 * either. A second finger turns the press into a gesture that is no tap.
 *
 * Plain Kotlin, so the rules are unit tested; the composable feeds it the pointer events.
 */
internal class TapClassifier(private val slopPx: Float, private val maxDurationMs: Long = MAX_TAP_DURATION_MS) {
    private var downX = 0f
    private var downY = 0f
    private var downTime = 0L
    private var pressed = false
    private var cancelled = false

    /** The first finger touched down at ([x], [y]). */
    fun down(x: Float, y: Float, timeMs: Long) {
        downX = x
        downY = y
        downTime = timeMs
        pressed = true
        cancelled = false
    }

    /** The finger moved to ([x], [y]). */
    fun move(x: Float, y: Float) {
        if (pressed && hypot(x - downX, y - downY) > slopPx) cancelled = true
    }

    /** Another finger touched down: whatever this is, it is no tap. */
    fun cancel() {
        cancelled = true
    }

    /** The last finger was lifted at ([x], [y]); `true` if the press was a tap. */
    fun up(x: Float, y: Float, timeMs: Long): Boolean {
        if (!pressed) return false
        move(x, y)
        pressed = false
        return !cancelled && timeMs - downTime <= maxDurationMs
    }

    internal companion object {
        /** Like the web: a longer press is no tap. */
        const val MAX_TAP_DURATION_MS = 600L
    }
}
