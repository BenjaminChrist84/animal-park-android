package io.github.benjaminchrist84.animalpark.feature.rabbit.logic

import kotlin.math.max
import kotlin.math.min

// One run through a course (web: run.js; one round of the rabbit's game, see "Round" and "Course" in
// GLOSSARY.md). Plain data, stepped at a fixed rate by stepRun, so tests can play whole courses.

enum class RunPhase {
    /** The rabbit waits; the first tap starts the run (and the timer). */
    READY,

    /** It runs by itself; taps jump. */
    RUNNING,

    /** It touched a trap and tumbles away (one mistake). */
    HURT,

    /** It fell into a hole (one mistake). */
    FALLING,

    /** It blinks at the last checkpoint, then runs on by itself. */
    RESPAWN,

    /** It reached the goal and cheers. */
    GOAL,

    /** The timer ran out. */
    TIME_UP,
}

/** What happened in a step, for sounds and pictures. */
enum class RunEvent { START, JUMP, LAND, CARROT, CHECKPOINT, DROP, OUCH, FALL, RESPAWN, GOAL, TIME_UP }

/** What a run reports at its end (see "Mini-game" in GLOSSARY.md). */
data class RunResult(val completed: Boolean, val mistakes: Int, val carrots: Int)

/** The state of one run; mutable, stepped by [stepRun]. */
class Run(
    var phase: RunPhase,
    var phaseTime: Double,
    var t: Double,
    val speed: Double,
    var body: Body,
    var checkpoint: Int,
    val carrots: BooleanArray,
    var carrotCount: Int,
    var mistakes: Int,
    /** Seconds left on the timer, or `null` without a timer. */
    var timeLeft: Double?,
    var traps: List<FallerState?>,
) {
    /** A deep copy, to try things on (the autoplay and previews). */
    fun copy(): Run = Run(
        phase = phase,
        phaseTime = phaseTime,
        t = t,
        speed = speed,
        body = body.copy(),
        checkpoint = checkpoint,
        carrots = carrots.copyOf(),
        carrotCount = carrotCount,
        mistakes = mistakes,
        timeLeft = timeLeft,
        traps = traps.map { it?.copy() },
    )

    val ending: Boolean get() = phase == RunPhase.GOAL || phase == RunPhase.TIME_UP

    fun result(): RunResult = RunResult(completed = phase == RunPhase.GOAL, mistakes = mistakes, carrots = carrotCount)
}

private const val HURT_S = 0.75

/** After the mistake is counted, before the rabbit comes back. */
private const val FALL_S = 0.35
private const val RESPAWN_S = 0.9
private const val HURT_POP = 190.0
private const val HURT_GRAVITY = 900.0

fun createRun(course: Course, speed: Double, timer: Double? = null): Run = Run(
    phase = RunPhase.READY,
    phaseTime = 0.0,
    t = 0.0,
    speed = speed,
    body = createBody(course.start.x, course.start.y),
    checkpoint = -1,
    carrots = BooleanArray(course.carrots.size),
    carrotCount = 0,
    mistakes = 0,
    timeLeft = timer,
    traps = course.traps.map(::createTrapState),
)

private fun rabbitBox(body: Body, inset: Double = 1.0) = Box(
    x0 = body.x - BodySize.HALF_WIDTH + inset,
    y0 = body.y - BodySize.HEIGHT + inset + 1,
    x1 = body.x + BodySize.HALF_WIDTH - inset,
    y1 = body.y,
)

private fun Run.setPhase(next: RunPhase) {
    phase = next
    phaseTime = 0.0
}

private fun respawn(course: Course, run: Run) {
    val spot = if (run.checkpoint >= 0) course.checkpoints[run.checkpoint] else course.start
    run.body = createBody(spot.x, spot.y)
    run.traps = course.traps.map(::createTrapState)
    run.setPhase(RunPhase.RESPAWN)
}

/** The index of the trap the rabbit touches, or −1. */
fun touchedTrap(course: Course, run: Run): Int {
    val box = rabbitBox(run.body)
    return course.traps.indices.firstOrNull { i ->
        val hit = trapBox(course.traps[i], run.traps[i], run.t)
        hit != null && box.overlaps(hit)
    } ?: -1
}

/** Advances the run by one fixed step. Returns the events of the step. */
fun stepRun(course: Course, run: Run, input: JumpInput, dt: Double = DT): List<RunEvent> {
    val events = ArrayList<RunEvent>(2)
    if (run.phase == RunPhase.READY) {
        if (input.pressed) {
            run.setPhase(RunPhase.RUNNING)
            events += RunEvent.START
        }
        return events
    }

    run.t += dt
    run.phaseTime += dt
    val counting = run.phase != RunPhase.GOAL && run.phase != RunPhase.TIME_UP
    val timeLeft = run.timeLeft
    if (counting && timeLeft != null) {
        val left = max(0.0, timeLeft - dt)
        run.timeLeft = left
        if (left == 0.0) {
            run.setPhase(RunPhase.TIME_UP)
            events += RunEvent.TIME_UP
            return events
        }
    }

    course.traps.forEachIndexed { i, trap ->
        if (updateTrap(trap, run.traps[i], run.body.x, run.speed, dt)) events += RunEvent.DROP
    }

    val body = run.body
    when (run.phase) {
        RunPhase.RUNNING -> {
            val moved = stepBody(body, course, input, run.speed, run.t, dt)
            if (moved.jumped) events += RunEvent.JUMP
            if (moved.landed) events += RunEvent.LAND

            val box = rabbitBox(body, 0.0)
            course.carrots.forEachIndexed { i, carrot ->
                if (run.carrots[i]) return@forEachIndexed
                if (box.overlaps(Box(carrot.x - 6, carrot.y - 7, carrot.x + 6, carrot.y + 7))) {
                    run.carrots[i] = true
                    run.carrotCount++
                    events += RunEvent.CARROT
                }
            }

            val next = course.checkpoints.getOrNull(run.checkpoint + 1)
            if (next != null && body.x >= next.x && body.onGround) {
                run.checkpoint++
                events += RunEvent.CHECKPOINT
            }

            if (body.x >= course.goalX) {
                run.setPhase(RunPhase.GOAL)
                events += RunEvent.GOAL
            } else if (body.y > FALL_DEPTH) {
                run.mistakes++
                run.setPhase(RunPhase.FALLING)
                events += RunEvent.FALL
            } else if (touchedTrap(course, run) >= 0) {
                run.mistakes++
                body.vy = -HURT_POP
                body.onGround = false
                run.setPhase(RunPhase.HURT)
                events += RunEvent.OUCH
            }
        }
        RunPhase.HURT -> {
            // A little tumble backwards, through the ground, out of the picture.
            body.vy += HURT_GRAVITY * dt
            body.y += body.vy * dt
            body.x -= 30 * dt
            if (run.phaseTime >= HURT_S) {
                respawn(course, run)
                events += RunEvent.RESPAWN
            }
        }
        RunPhase.FALLING -> {
            body.vy = min(body.vy + 900 * dt, 460.0)
            body.y += body.vy * dt
            if (run.phaseTime >= FALL_S) {
                respawn(course, run)
                events += RunEvent.RESPAWN
            }
        }
        RunPhase.RESPAWN -> if (run.phaseTime >= RESPAWN_S) run.setPhase(RunPhase.RUNNING)
        RunPhase.GOAL -> {
            // Slows down and stops behind the goal.
            val speed = run.speed * max(0.0, 1 - run.phaseTime * 1.6)
            stepBody(body, course, JumpInput.Idle, speed, run.t, dt)
        }
        RunPhase.READY, RunPhase.TIME_UP -> Unit
    }
    return events
}
