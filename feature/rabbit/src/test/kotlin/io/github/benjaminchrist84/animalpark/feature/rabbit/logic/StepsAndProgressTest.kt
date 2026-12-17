package io.github.benjaminchrist84.animalpark.feature.rabbit.logic

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Ports the "rabbit steps" and "rabbit course progress" blocks of the web's rabbit.test.js. */
class StepsAndProgressTest {
    private fun done(vararg numbers: Int) = numbers.associateWith { CourseRecordState(done = true, bestCarrots = 0) }

    @Test
    fun `starts by age like the other games`() {
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 7), (4..10).map { RabbitSteps.startStepForAge(it) })
        assertEquals(1, RabbitSteps.startStepForAge(3))
        assertEquals(7, RabbitSteps.startStepForAge(12))
    }

    @Test
    fun `runs faster on higher steps and has a timer from step 5 (about 8 years)`() {
        for (step in 2..RabbitSteps.MAX_STEP) assertTrue(RabbitSteps.settings(step).speed > RabbitSteps.settings(step - 1).speed)
        assertEquals(listOf<Double?>(null, null, null, null), (1..4).map { RabbitSteps.timerSeconds(8000.0, it) })
        for (step in 5..8) {
            val timer = RabbitSteps.timerSeconds(8000.0, step)!!
            assertTrue(timer > 8000 / RabbitSteps.settings(step).speed + 20)
            assertEquals(0.0, timer % 5)
        }
    }

    @Test
    fun `goes up after at most one mistake, stays after more, goes down without the goal`() {
        assertEquals(1, RabbitSteps.stepChange(completed = true, mistakes = 0))
        assertEquals(1, RabbitSteps.stepChange(completed = true, mistakes = 1))
        assertEquals(0, RabbitSteps.stepChange(completed = true, mistakes = 2))
        assertEquals(-1, RabbitSteps.stepChange(completed = false, mistakes = 0))
    }

    @Test
    fun `opens courses one after another`() {
        assertEquals(1, CourseProgress.openCourses(emptyMap(), 5))
        assertEquals(2, CourseProgress.openCourses(done(1), 5))
        assertEquals(2, CourseProgress.openCourses(done(1) + (2 to CourseRecordState(false, 4)), 5))
        assertEquals(5, CourseProgress.openCourses(done(1, 2, 3, 4, 5), 5))
    }

    @Test
    fun `suggests the first open course not finished yet`() {
        assertEquals(1, CourseProgress.suggestedCourse(emptyMap(), 5))
        assertEquals(2, CourseProgress.suggestedCourse(done(1), 5))
        assertEquals(5, CourseProgress.suggestedCourse(done(1, 2, 3, 4, 5), 5))
    }

    @Test
    fun `shows the best carrots and the golden carrot`() {
        val records = mapOf(1 to CourseRecordState(true, 12), 2 to CourseRecordState(true, 15))
        assertEquals(
            CourseCard(1, open = true, done = true, bestCarrots = 12, totalCarrots = 15, golden = false),
            CourseProgress.courseCard(records, 1, 5, 15),
        )
        assertTrue(CourseProgress.courseCard(records, 2, 5, 15).golden)
        val third = CourseProgress.courseCard(records, 3, 5, 15)
        assertTrue(third.open)
        assertFalse(third.done)
        assertEquals(0, third.bestCarrots)
        assertFalse(CourseProgress.courseCard(records, 4, 5, 15).open)
    }

    @Test
    fun `gives a star only the first time a course is finished`() {
        val first = CourseProgress.courseRoundResult(completed = true, mistakes = 3, firstDone = true)
        assertEquals(true, first.star)
        assertEquals(0, first.stepChange)
        val again = CourseProgress.courseRoundResult(completed = true, mistakes = 0, firstDone = false)
        assertEquals(false, again.star)
        assertEquals(1, again.stepChange)
        val timeUp = CourseProgress.courseRoundResult(completed = false, mistakes = 0, firstDone = false)
        assertFalse(timeUp.completed)
        assertEquals(false, timeUp.star)
        assertEquals(-1, timeUp.stepChange)
        val quit = CourseProgress.quitRoundResult(mistakes = 2)
        assertEquals(false, quit.star)
        assertEquals(-1, quit.stepChange)
    }
}
