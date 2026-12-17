package io.github.benjaminchrist84.animalpark.feature.rabbit.logic

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// A player that looks ahead and jumps when needed (web: autoplay.js). The tests use it to show that every
// course can be done at every step without a mistake. Not part of the game itself.

private const val LOOK_S = 1.4
private val HOLDS_S = listOf(0.0, 0.1, 0.18, 0.26)

/** Ticks between the jump times tried. */
private const val DELAY_STEP = 3
private const val MAX_DELAY_TICKS = 72
private val LOOK_TICKS = (LOOK_S / DT).roundToInt()

/** Enough jump times to pick one away from the edges. */
private const val MAX_GOOD_DELAYS = 6

private data class Rollout(val trouble: Int, val landed: Int, val goal: Boolean = false)

private data class Plan(val delay: Int, val hold: Int, val score: Double)

private class Chosen(val pressAt: Double, val releaseAt: Double, var pressed: Boolean)

/**
 * Plays [ticks] steps from a copy of [start]: first waits [delay] ticks, then jumps holding for [hold] ticks,
 * then only runs. Tells when the first mistake or stop at a ledge happens, and when the jump landed (−1 if never).
 */
private fun rollout(course: Course, start: Run, delay: Int = -1, hold: Int = 0, ticks: Int): Rollout {
    val run = start.copy()
    var landed = -1
    for (i in 0 until ticks) {
        val jumpTick = i - delay
        val events = stepRun(course, run, JumpInput(pressed = jumpTick == 0, held = jumpTick in 0 until hold))
        if (RunEvent.GOAL in events) return Rollout(-1, landed, goal = true)
        if (run.phase == RunPhase.HURT || run.phase == RunPhase.FALLING) return Rollout(i, landed)
        if (run.phase == RunPhase.TIME_UP) return Rollout(i, landed)
        if (run.body.blocked && (delay < 0 || jumpTick < 0)) return Rollout(i, landed)
        if (RunEvent.LAND in events && jumpTick > 0 && landed < 0) landed = i
    }
    return Rollout(-1, landed)
}

class Autoplay(private val course: Course) {
    // The chosen jump as course times, so it works however often next() is called.
    private var plan: Chosen? = null
    private var safeUntil = -1.0

    // Tries jumps at different times and heights and picks a safe one in the middle of the window of good
    // times, so a slightly early or late press still works.
    private fun choosePlan(run: Run, troubleTick: Int): Plan? {
        val good = mutableListOf<Plan>()
        val latest = max(0, troubleTick)
        var delay = latest
        while (delay >= max(0, latest - MAX_DELAY_TICKS)) {
            var found: Plan? = null
            for (holdS in HOLDS_S) {
                val hold = (holdS / DT).roundToInt()
                val result = rollout(course, run, delay, hold, delay + LOOK_TICKS)
                // Only plans that come down safely; then the one that stays safe longest.
                if (result.trouble >= 0 && (result.landed < 0 || result.trouble <= result.landed)) continue
                if (result.landed < 0 && !result.goal) continue
                val survived = when {
                    result.goal -> Double.POSITIVE_INFINITY
                    result.trouble < 0 -> (delay + LOOK_TICKS).toDouble()
                    else -> result.trouble.toDouble()
                }
                val score = min(LOOK_TICKS.toDouble(), survived - delay)
                if (found == null || score > found.score) found = Plan(delay, hold, score)
            }
            if (found != null) good += found
            // Stop when the window of good times is over, or wide enough to choose from.
            if ((found == null && good.isNotEmpty()) || good.size >= MAX_GOOD_DELAYS) break
            delay -= DELAY_STEP
        }
        if (good.isEmpty()) return null
        val top = good.maxOf { it.score }
        val best = good.filter { it.score >= top - 6 }
        return best[best.size / 2]
    }

    /** The input for the next step of [run]. */
    fun next(run: Run): JumpInput {
        if (run.phase == RunPhase.READY) return JumpInput(pressed = true, held = false)
        if (run.phase != RunPhase.RUNNING) {
            plan = null
            safeUntil = -1.0
            return JumpInput.Idle
        }
        plan?.let { current ->
            // run.t is the time of the step before the coming one.
            val now = run.t + DT / 2
            if (now < current.pressAt) return JumpInput.Idle
            val pressed = !current.pressed
            current.pressed = true
            val held = now < current.releaseAt
            if (!pressed && !held && run.body.onGround) plan = null
            return JumpInput(pressed, held)
        }
        if (!run.body.onGround) return JumpInput.Idle
        if (run.t < safeUntil && !run.body.blocked) return JumpInput.Idle

        val ahead = rollout(course, run, ticks = LOOK_TICKS)
        if (ahead.trouble < 0) {
            safeUntil = run.t + LOOK_S / 3
            return JumpInput.Idle
        }
        val chosen = choosePlan(run, ahead.trouble) ?: return JumpInput.Idle
        plan = Chosen(pressAt = run.t + chosen.delay * DT, releaseAt = run.t + (chosen.delay + chosen.hold) * DT, pressed = false)
        safeUntil = -1.0
        return next(run)
    }
}

/** Plays a whole course; returns the run at its end. */
fun autoplayCourse(course: Course, run: Run, maxSeconds: Double = 600.0): Run {
    val autoplay = Autoplay(course)
    var i = 0
    while (i < maxSeconds / DT && run.phase != RunPhase.GOAL && run.phase != RunPhase.TIME_UP) {
        stepRun(course, run, autoplay.next(run))
        i++
    }
    return run
}
