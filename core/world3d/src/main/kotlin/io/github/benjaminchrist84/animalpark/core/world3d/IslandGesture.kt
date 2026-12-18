package io.github.benjaminchrist84.animalpark.core.world3d

import kotlin.math.abs
import kotlin.math.hypot

/** Where one finger is in a pointer event; [pressed] is `false` in the event in which it is lifted. */
internal data class PointerSample(val id: Long, val x: Float, val y: Float, val pressed: Boolean)

/**
 * What one pointer event of an [IslandGesture] does to the camera: turn it by a horizontal drag of [dragPx] pixels
 * (to the right) and zoom it by [zoom] (> 1 when the fingers spread).
 */
internal data class GestureStep(val dragPx: Float = 0f, val zoom: Float = 1f) {
    companion object {
        val None = GestureStep()
    }
}

/**
 * One touch gesture on the island, from the first finger down to the last finger up (Android only, not on the web):
 *
 * - a short press without movement is a tap ([TapClassifier]);
 * - one finger moved farther than the slop turns the camera with its horizontal movement (vertical movement does
 *   nothing);
 * - two fingers zoom with the change of their distance. Once a second finger has touched, the gesture never turns
 *   the camera, so lifting one finger of a pinch does not make the island spin.
 *
 * Drags and pinches are never taps. Plain Kotlin, so the rules are unit tested; the composable feeds it the events.
 */
internal class IslandGesture(private val slopPx: Float, maxTapDurationMs: Long = TapClassifier.MAX_TAP_DURATION_MS) {
    private val tap = TapClassifier(slopPx, maxTapDurationMs)
    private var firstId = 0L
    private var downX = 0f
    private var downY = 0f
    private var started = false
    private var multiTouch = false
    private var dragging = false
    private var ended = false
    private var tapped = false
    private val fingers = mutableMapOf<Long, Pair<Float, Float>>()

    /** The first finger [id] touched down at ([x], [y]). */
    fun down(id: Long, x: Float, y: Float, timeMs: Long) {
        firstId = id
        downX = x
        downY = y
        started = true
        fingers[id] = x to y
        tap.down(x, y, timeMs)
    }

    /** Something else used the event (e.g. a button on top): this gesture is no tap. */
    fun cancel() {
        tap.cancel()
    }

    /** The next pointer event; returns what it does to the camera. */
    fun event(samples: List<PointerSample>, timeMs: Long): GestureStep {
        if (!started || ended) return GestureStep.None
        val before = fingers.toMap()
        for (sample in samples) {
            if (sample.pressed) fingers[sample.id] = sample.x to sample.y else fingers.remove(sample.id)
        }
        if (samples.any { it.id != firstId && it.pressed }) {
            multiTouch = true
            tap.cancel()
        }

        val step = when {
            multiTouch -> GestureStep(zoom = pinch(before))
            else -> drag(samples, before)
        }

        if (fingers.isEmpty()) {
            ended = true
            val up = samples.firstOrNull { it.id == firstId && !it.pressed }
            tapped = up != null && tap.up(up.x, up.y, timeMs)
        }
        return step
    }

    /** Whether the gesture has ended (all fingers lifted). */
    val isEnded: Boolean get() = ended

    /** Whether the ended gesture was a tap; the tap is where the first finger touched down ([tapX], [tapY]). */
    val isTap: Boolean get() = ended && tapped
    val tapX: Float get() = downX
    val tapY: Float get() = downY

    private fun drag(samples: List<PointerSample>, before: Map<Long, Pair<Float, Float>>): GestureStep {
        val finger = samples.firstOrNull { it.id == firstId && it.pressed } ?: return GestureStep.None
        tap.move(finger.x, finger.y)
        val previous = before[firstId] ?: return GestureStep.None
        if (!dragging) {
            if (hypot(finger.x - downX, finger.y - downY) <= slopPx) return GestureStep.None
            dragging = true
        }
        val dx = finger.x - previous.first
        return if (abs(dx) > 0f) GestureStep(dragPx = dx) else GestureStep.None
    }

    /** How much the distance between the first two fingers changed since [before]; 1 without two fingers in both. */
    private fun pinch(before: Map<Long, Pair<Float, Float>>): Float {
        val ids = fingers.keys.filter { it in before }.take(2)
        if (ids.size < 2) return 1f
        val spanBefore = span(before.getValue(ids[0]), before.getValue(ids[1]))
        val spanNow = span(fingers.getValue(ids[0]), fingers.getValue(ids[1]))
        if (spanBefore < MIN_SPAN_PX || spanNow < MIN_SPAN_PX) return 1f
        return spanNow / spanBefore
    }

    private fun span(a: Pair<Float, Float>, b: Pair<Float, Float>) = hypot(a.first - b.first, a.second - b.second)

    private companion object {
        /** Fingers closer than this give no reliable zoom. */
        const val MIN_SPAN_PX = 1f
    }
}
