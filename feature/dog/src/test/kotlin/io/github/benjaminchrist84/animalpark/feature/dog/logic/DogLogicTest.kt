package io.github.benjaminchrist84.animalpark.feature.dog.logic

import io.github.benjaminchrist84.animalpark.core.domain.Round
import io.github.benjaminchrist84.animalpark.core.domain.tasksPerRound
import io.github.benjaminchrist84.animalpark.core.model.RoundResult
import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** The web's `dog.test.js` (steps, feelings and situations, tasks), ported. */
class DogLogicTest {
    private val steps = DogSteps.MIN_STEP..DogSteps.MAX_STEP

    private fun tasksFor(step: Int, count: Int = 400) = (1..count).map { seed -> DogTaskGenerator(Random(seed)).generate(step) }

    // --- steps ---

    @Test
    fun `has a setting for every step, never getting easier`() {
        for (step in steps.drop(1)) {
            val now = DogSteps.settings.getValue(step)
            val before = DogSteps.settings.getValue(step - 1)
            assertTrue(now.feelings.size >= before.feelings.size)
            assertTrue(now.choices >= before.choices)
            assertTrue(now.situationShare >= before.situationShare)
            assertTrue(now.choices <= now.feelings.size)
        }
    }

    @Test
    fun `starts with the five agreed feelings and adds tired only at the high steps`() {
        assertEquals(
            listOf(Feeling.HAPPY, Feeling.SAD, Feeling.ANGRY, Feeling.SCARED, Feeling.SURPRISED),
            DogSteps.settings.getValue(3).feelings,
        )
        for (step in steps) assertEquals(step >= 6, Feeling.TIRED in DogSteps.settings.getValue(step).feelings, "step $step")
    }

    @Test
    fun `starts each age at its step`() {
        val expected = mapOf(3 to 1, 4 to 1, 5 to 2, 6 to 4, 7 to 4, 8 to 5, 9 to 6, 10 to 6, 12 to 6)
        for ((age, step) in expected) assertEquals(step, DogSteps.startStepForAge(age), "age $age")
    }

    @Test
    fun `brings situations from the step where the 6-year-olds start`() {
        for (step in steps) assertEquals(step >= DogSteps.startStepForAge(6), DogSteps.settingsFor(step).situationShare > 0, "step $step")
    }

    @Test
    fun `keeps steps outside the table in range`() {
        assertSame(DogSteps.settings.getValue(DogSteps.MIN_STEP), DogSteps.settingsFor(0))
        assertSame(DogSteps.settings.getValue(DogSteps.MAX_STEP), DogSteps.settingsFor(99))
    }

    // --- feelings and situations ---

    @Test
    fun `has an answer face for every feeling`() {
        for (feeling in Feeling.entries) assertTrue(feeling.emoji.isNotBlank())
    }

    @Test
    fun `has situations for every feeling, with unique ids`() {
        for (feeling in Feeling.entries) assertTrue(SITUATIONS.any { it.feeling == feeling && !it.hard }, feeling.id)
        assertEquals(SITUATIONS.size, SITUATIONS.map { it.id }.toSet().size)
    }

    @Test
    fun `never gives the answer away in the pictures of a situation`() {
        val faces = Feeling.entries.map { it.emoji }
        for (situation in SITUATIONS) {
            assertTrue(situation.scene.isNotEmpty())
            for (picture in situation.scene) assertFalse(picture in faces, situation.id)
        }
    }

    // --- tasks ---

    @Test
    fun `the right feeling is among the choices, all from the step, in their places`() {
        for (step in steps) {
            val settings = DogSteps.settingsFor(step)
            for (task in tasksFor(step)) {
                assertTrue(task.answer in task.options)
                assertEquals(settings.choices, task.options.size)
                assertEquals(settings.choices, task.options.toSet().size)
                for (option in task.options) assertTrue(option in settings.feelings)
                // The faces keep their places on the screen.
                assertEquals(Feeling.entries.filter { it in task.options }, task.options)
            }
        }
    }

    @Test
    fun `situations only from step 4, hard ones only at the top`() {
        for (step in steps) {
            val tasks = tasksFor(step)
            val situations = tasks.filter { it.kind == DogTaskKind.SITUATION }
            val settings = DogSteps.settingsFor(step)
            if (settings.situationShare == 0.0) {
                assertTrue(situations.isEmpty())
            } else {
                // The web's toBeCloseTo(share, 1): less than 0.05 apart.
                val share = situations.size.toDouble() / tasks.size
                assertTrue(abs(share - settings.situationShare) < 0.05, "step $step: $share")
            }
            for (task in situations) {
                val situation = assertNotNull(task.situation)
                assertEquals(situation.feeling, task.answer)
                assertEquals("dog.situation.${situation.id}", task.promptKey)
                if (!settings.hardSituations) assertFalse(situation.hard)
            }
            for (task in tasks.filter { it.kind == DogTaskKind.FACE }) {
                assertEquals(settings.subtle, task.subtle)
                assertEquals(task.feeling, task.answer)
                assertEquals(DogTask.FACE_PROMPT_KEY, task.promptKey)
            }
        }
    }

    @Test
    fun `asks every feeling of a step and every situation it may`() {
        for (step in steps) {
            val tasks = tasksFor(step, 1500)
            val asked = tasks.filter { it.kind == DogTaskKind.FACE }.mapNotNull { it.feeling }.toSet()
            assertEquals(DogSteps.settingsFor(step).feelings.toSet(), asked)
            val told = tasks.filter { it.kind == DogTaskKind.SITUATION }.mapNotNull { it.situation?.id }.toSet()
            assertEquals(situationsFor(step).size, told.size)
        }
        assertTrue(situationsFor(7).any { it.hard })
    }

    @Test
    fun `makes a round of the length for the age`() {
        for (age in listOf(4, 6, 9)) {
            val generator = DogTaskGenerator(Random(age))
            val round = Round(tasksPerRound(age)) { generator.generate(DogSteps.startStepForAge(age)) }
            var count = 0
            do {
                assertTrue(round.answer(round.current.answer))
                count++
            } while (round.next())
            assertEquals(tasksPerRound(age), count)
            assertEquals(RoundResult(completed = true, mistakes = 0, total = count), round.result())
        }
    }

    // --- texts of a task (web `withTexts`) ---

    @Test
    fun `speaks of the dog after a face and of the situation after a situation`() {
        val face = DogTask(DogTaskKind.FACE, Feeling.SAD, false, null, listOf(Feeling.HAPPY, Feeling.SAD, Feeling.ANGRY), Feeling.SAD)
        assertEquals("dog.correct.dog", face.feedbackAbout.correctKey)
        assertEquals("dog.wrong.dog", face.feedbackAbout.wrongKey)
        val thunder = SITUATIONS.first { it.id == "thunder" }
        val situation = DogTask(DogTaskKind.SITUATION, null, false, thunder, listOf(Feeling.HAPPY, Feeling.SCARED), Feeling.SCARED)
        assertEquals("dog.correct.situation", situation.feedbackAbout.correctKey)
        assertEquals("dog.wrong.situation", situation.feedbackAbout.wrongKey)
    }
}
