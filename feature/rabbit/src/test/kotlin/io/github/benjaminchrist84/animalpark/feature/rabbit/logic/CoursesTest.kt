package io.github.benjaminchrist84.animalpark.feature.rabbit.logic

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Ports the "rabbit courses" block of the web's rabbit.test.js. */
class CoursesTest {
    private val steps = RabbitSteps.MIN_STEP..RabbitSteps.MAX_STEP
    private val numbers = 1..Courses.count

    private data class Hole(val x0: Double, val x1: Double, val from: Double, val to: Double)

    private fun holes(course: Course): List<Hole> = (1 until course.segments.size).mapNotNull { i ->
        val before = course.segments[i - 1]
        val after = course.segments[i]
        if (after.x0 > before.x1) Hole(before.x1, after.x0, before.top, after.top) else null
    }

    @Test
    fun `are five fixed courses with their own look`() {
        assertEquals(listOf(Theme.MEADOW, Theme.FOREST, Theme.CAVE, Theme.BEACH, Theme.PEAKS), Courses.all.map { it.theme })
        assertFailsWith<IllegalArgumentException> { Courses.build(6, 1) }
    }

    @Test
    fun `sorted ground, checkpoints on the ground, the same carrots at every step`() {
        for (number in numbers) {
            val carrots = Courses.build(number, 1).carrots
            for (step in steps) {
                val course = Courses.build(number, step)
                course.segments.forEachIndexed { i, s ->
                    assertTrue(s.x1 > s.x0)
                    if (i > 0) assertTrue(s.x0 >= course.segments[i - 1].x1)
                }
                for (flag in course.checkpoints) assertEquals(flag.y, groundTopAt(course.segments, flag.x))
                assertEquals(course.checkpoints.map { it.x }.sorted(), course.checkpoints.map { it.x })
                assertNotNull(groundTopAt(course.segments, course.goalX))
                assertEquals(carrots, course.carrots)
            }
        }
    }

    @Test
    fun `more holes and traps on higher steps, the layout stays`() {
        for (number in numbers) {
            var before: Triple<Int, Int, Double>? = null
            for (step in steps) {
                val course = Courses.build(number, step)
                val now = Triple(holes(course).size, course.traps.size, course.goalX)
                before?.let {
                    assertTrue(now.first >= it.first)
                    assertTrue(now.second >= it.second)
                    assertEquals(it.third, now.third)
                }
                before = now
            }
            val easiest = Courses.build(number, 1)
            val hardest = Courses.build(number, RabbitSteps.MAX_STEP)
            assertTrue(holes(hardest).size > holes(easiest).size * 3)
            assertTrue(hardest.traps.size > easiest.traps.size * 3)
        }
    }

    @Test
    fun `every hole can be jumped at every step, with a short tap on the first steps`() {
        for (number in numbers) {
            for (step in steps) {
                val course = Courses.build(number, step)
                val speed = RabbitSteps.settings(step).speed
                val full = jumpProfile(speed, 1.0).distance
                val tap = jumpProfile(speed, 0.0).distance
                for (hole in holes(course)) {
                    // A cloud in the middle of the hole splits it in two jumps.
                    val cloud = course.platforms.find { it.kind == PlatformKind.CLOUD && it.x0 > hole.x0 && it.x1 < hole.x1 }
                    val parts = if (cloud != null) listOf(cloud.x0 - hole.x0, hole.x1 - cloud.x1) else listOf(hole.x1 - hole.x0)
                    for (width in parts) {
                        val needed = width - 2 * (BodySize.HALF_WIDTH - 1)
                        assertTrue(needed <= full * 0.8, "course $number, hole at ${hole.x0}, step $step")
                        if (step <= 2) assertTrue(needed <= tap * 0.8, "course $number, hole at ${hole.x0}, step $step")
                    }
                    assertTrue(hole.to - hole.from >= -8) // never much higher on the far side
                }
            }
        }
    }

    @Test
    fun `ledges can be climbed with a short tap, carrots can be reached`() {
        for (number in numbers) {
            val course = Courses.build(number, RabbitSteps.MAX_STEP)
            val tapPeak = jumpProfile(80.0, 0.0).peak
            val fullPeak = jumpProfile(80.0, 1.0).peak
            for (i in 1 until course.segments.size) {
                val rise = course.segments[i - 1].top - course.segments[i].top
                assertTrue(rise < tapPeak - 2)
            }
            for (carrot in course.carrots) {
                // Ground or platforms under the carrot, or next to it for a carrot over a hole.
                val grounds = course.segments.filter { it.x1 > carrot.x - 48 && it.x0 < carrot.x + 48 }.map { it.top }
                val ledges = course.platforms.filter { it.x0 <= carrot.x && carrot.x < it.x1 }.map { it.top }
                val nearest = (grounds + ledges).filter { it > carrot.y }.min()
                // The rabbit's head (HEIGHT above its feet) must reach the carrot.
                assertTrue(nearest - carrot.y <= fullPeak + BodySize.HEIGHT - 4, "course $number, carrot at ${carrot.x}")
            }
        }
    }

    @Test
    fun `after each checkpoint there is room to start running`() {
        for (number in numbers) {
            val course = Courses.build(number, RabbitSteps.MAX_STEP)
            for (flag in course.checkpoints) {
                val room = 4 * 16
                for (hole in holes(course)) assertTrue(hole.x0 <= flag.x || hole.x0 >= flag.x + room, "hole after flag ${flag.x}")
                for (trap in course.traps) {
                    if (trap.type == TrapType.FLYER) continue
                    val near = trap.x - (trap.kind.w / 2 + trap.kind.range)
                    assertTrue(near <= flag.x - 16 || near >= flag.x + room, "${trap.kind} after flag ${flag.x}")
                }
            }
        }
    }

    @Test
    fun `can be run without a mistake at every step, in time`() {
        for (number in numbers) {
            for (step in steps) {
                val course = Courses.build(number, step)
                val timer = RabbitSteps.timerSeconds(course.goalX, step)
                for (offset in listOf(0.0, 1.3)) {
                    val run = createRun(course, RabbitSteps.settings(step).speed, timer)
                    run.t = offset // walkers and flyers somewhere else on their way
                    autoplayCourse(course, run)
                    assertEquals(RunPhase.GOAL, run.phase, "course $number, step $step, offset $offset")
                    assertEquals(0, run.mistakes, "course $number, step $step, offset $offset")
                    assertEquals(course.checkpoints.size - 1, run.checkpoint)
                }
            }
        }
    }
}
