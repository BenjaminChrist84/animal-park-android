package io.github.benjaminchrist84.animalpark.feature.rabbit.logic

import org.junit.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Ports the "a rabbit run" block of the web's rabbit.test.js. */
class RunTest {
    private fun setup(number: Int = 1, step: Int = 8, timer: Double? = null): Pair<Course, Run> {
        val course = Courses.build(number, step)
        return course to createRun(course, RabbitSteps.settings(step).speed, timer)
    }

    private fun steps(course: Course, run: Run, count: Int, input: (Int) -> JumpInput = { JumpInput.Idle }): List<RunEvent> =
        (0 until count).flatMap { stepRun(course, run, input(it)) }

    /** A small course: ground, a hole, more ground; a flag and a carrot before the hole. */
    private fun tiny(traps: List<Trap> = emptyList(), checkpoints: List<Checkpoint> = listOf(Checkpoint(80.0, 0.0))) = Course(
        number = 1,
        theme = Theme.MEADOW,
        segments = listOf(Segment(0.0, 200.0, 0.0), Segment(240.0, 2000.0, 0.0)),
        platforms = emptyList(),
        traps = traps,
        carrots = listOf(Carrot(100.0, -11.0)),
        checkpoints = checkpoints,
        start = Checkpoint(20.0, 0.0),
        goalX = 1500.0,
        endX = 2000.0,
    )

    @Test
    fun `waits for the first tap, and that tap does not jump`() {
        val (course, run) = setup()
        steps(course, run, 100)
        assertEquals(RunPhase.READY, run.phase)
        assertEquals(0.0, run.t)
        assertEquals(listOf(RunEvent.START), steps(course, run, 1) { JumpInput(pressed = true, held = true) })
        steps(course, run, 10) { JumpInput(pressed = false, held = true) }
        assertTrue(run.body.onGround)
    }

    @Test
    fun `counts a fall as one mistake and starts again at the last checkpoint, keeping the carrots`() {
        val course = tiny()
        val run = createRun(course, 80.0)
        val events = steps(course, run, 4 * 120) { JumpInput(pressed = it == 0, held = false) }
        assertEquals(1, events.count { it == RunEvent.FALL })
        for (event in listOf(
            RunEvent.START,
            RunEvent.CARROT,
            RunEvent.CHECKPOINT,
            RunEvent.FALL,
            RunEvent.RESPAWN,
        )) {
            assertContains(events, event)
        }
        assertEquals(1, run.mistakes)
        assertEquals(80.0, run.body.x)
        assertEquals(1, run.carrotCount)
        assertEquals(listOf(true), run.carrots.toList())
    }

    @Test
    fun `counts touching a trap as a mistake and goes on from the start without a checkpoint`() {
        val course = tiny(traps = listOf(Trap(TrapKind.PUDDLE, 120.0, 0.0, 0.0)), checkpoints = emptyList())
        val run = createRun(course, 80.0)
        val events = steps(course, run, 2 * 120) { JumpInput(pressed = it == 0, held = false) }
        assertContains(events, RunEvent.OUCH)
        assertEquals(1, run.mistakes)
        var guard = 0
        while (run.phase != RunPhase.RUNNING && guard++ < 1000) stepRun(course, run, JumpInput.Idle)
        assertEquals(course.start.x, run.body.x)
    }

    @Test
    fun `ends when the timer runs out`() {
        val (course, run) = setup(1, 5, 2.0)
        val events = steps(course, run, 3 * 120) { JumpInput(pressed = it == 0, held = false) }
        assertContains(events, RunEvent.TIME_UP)
        assertFalse(run.result().completed)
    }

    @Test
    fun `reports the goal with mistakes and carrots`() {
        val (course, run) = setup(2, 3)
        autoplayCourse(course, run)
        assertEquals(RunResult(completed = true, mistakes = 0, carrots = run.carrotCount), run.result())
    }
}
