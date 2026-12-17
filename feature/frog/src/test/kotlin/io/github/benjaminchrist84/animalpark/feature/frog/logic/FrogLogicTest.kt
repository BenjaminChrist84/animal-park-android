package io.github.benjaminchrist84.animalpark.feature.frog.logic

import io.github.benjaminchrist84.animalpark.core.domain.ProgressStore
import io.github.benjaminchrist84.animalpark.core.domain.applyRoundResult
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.Avatar
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Port of the web's `frog.test.js`. */
class FrogLogicTest {
    private val steps = (FrogSteps.MIN_STEP..FrogSteps.MAX_STEP).toList()

    /** Taps the whole part the big frog plays now, without mistakes; returns the last outcome. */
    private fun repeatPlayed(round: TuneRound): TapOutcome {
        var outcome: TapOutcome? = null
        for (frog in round.played) outcome = round.tap(frog)
        return outcome!!
    }

    private class MemoryStore : ProgressStore {
        val steps = mutableMapOf<Animal, Int>()
        var stars = 0
        override suspend fun step(profileId: Long, animal: Animal): Int? = steps[animal]
        override suspend fun setStep(profileId: Long, animal: Animal, step: Int) {
            steps[animal] = step
        }
        override suspend fun stars(profileId: Long, avatar: Avatar, animal: Animal): Int = stars
        override suspend fun addStar(profileId: Long, avatar: Avatar, animal: Animal): Int = ++stars
        override suspend fun wearMedal(profileId: Long, avatar: Avatar, animal: Animal) = Unit
    }

    // --- frog difficulty steps -------------------------------------------------------

    @Test
    fun `grows the target length by two tones per step, from 3 to 17`() {
        assertEquals(listOf(3, 5, 7, 9, 11, 13, 15, 17), steps.map(FrogSteps::targetLength))
    }

    @Test
    fun `starts 4-year-olds on step 2 and adds one step per year up to step 8`() {
        assertEquals(listOf(2, 3, 4, 5, 6, 7, 8), (4..10).map { FrogSteps.startStepForAge(it) })
        assertEquals(2, FrogSteps.startStepForAge(3))
        assertEquals(8, FrogSteps.startStepForAge(12))
    }

    @Test
    fun `never starts on step 1 - that is reached only by stepping down`() {
        for (age in 0..15) assertTrue(FrogSteps.startStepForAge(age) > 1)
    }

    @Test
    fun `uses few frogs on small steps and more later, each with its own tone`() {
        assertEquals(listOf(3, 3, 4, 4, 5, 5, 6, 6), steps.map(FrogSteps::frogCount))
        for (step in steps) {
            val frequencies = FrogNotes.frogFrequencies(FrogSteps.frogCount(step))
            assertEquals(FrogSteps.frogCount(step), frequencies.size)
            // From low (left) to high (right), all different.
            for (i in 1 until frequencies.size) assertTrue(frequencies[i] > frequencies[i - 1])
        }
        assertEquals(listOf("C5", "E5", "G5"), FrogNotes.frogNotes(3))
        assertEquals(523.25, FrogNotes.frogFrequencies(6)[0], 0.05)
        assertFailsWith<IllegalArgumentException> { FrogNotes.frogNotes(7) }
    }

    @Test
    fun `plays calmly on small steps and a bit quicker later`() {
        for (i in 1 until steps.size) assertTrue(FrogSteps.toneGapMs(steps[i]) < FrogSteps.toneGapMs(steps[i - 1]))
        assertTrue(FrogSteps.toneGapMs(FrogSteps.MAX_STEP) >= 500)
    }

    @Test
    fun `goes up with at most one mistake, stays with more, and goes down when stopped`() {
        assertEquals(1, FrogSteps.stepChange(completed = true, mistakes = 0))
        assertEquals(1, FrogSteps.stepChange(completed = true, mistakes = 1))
        assertEquals(0, FrogSteps.stepChange(completed = true, mistakes = 2))
        assertEquals(0, FrogSteps.stepChange(completed = true, mistakes = 7))
        assertEquals(-1, FrogSteps.stepChange(completed = false, mistakes = 0))
    }

    // --- frog tune -------------------------------------------------------------------

    @Test
    fun `uses only the frogs there are and never the same frog twice in a row`() {
        val random = Random(7)
        for (frogs in 3..6) {
            val tune = createTune(200, frogs, random)
            assertEquals(200, tune.size)
            for (i in tune.indices) {
                assertTrue(tune[i] in 0 until frogs)
                if (i > 0) assertNotEquals(tune[i - 1], tune[i])
            }
            // Every frog gets to sing.
            assertEquals(frogs, tune.toSet().size)
        }
    }

    @Test
    fun `grows by one tone after each right repeat until the target length`() {
        val round = TuneRound(targetLength = 5, frogs = 4, random = Random(3))
        val tune = round.tune
        assertEquals(5, tune.size)
        assertEquals(tune.take(1), round.played)
        for (length in 1 until 5) {
            assertEquals(length, round.length)
            assertEquals(TapOutcome.GROWN, repeatPlayed(round))
            // The tune keeps its beginning and adds one tone at the end.
            assertEquals(tune.take(length + 1), round.played)
        }
        assertFalse(round.completed)
        assertEquals(TapOutcome.DONE, repeatPlayed(round))
        assertTrue(round.completed)
        val result = round.result()
        assertTrue(result.completed)
        assertEquals(0, result.mistakes)
        assertEquals(5, result.total)
        assertEquals(1, result.stepChange)
        assertEquals(FrogClosing.PERFECT, round.closing)
    }

    @Test
    fun `says right for each correct tone before the end of the part`() {
        val round = TuneRound(targetLength = 3, frogs = 3, random = Random(5))
        repeatPlayed(round)
        repeatPlayed(round)
        assertEquals(TapOutcome.RIGHT, round.tap(round.tune[0]))
        assertEquals(1, round.position)
        assertEquals(TapOutcome.RIGHT, round.tap(round.tune[1]))
        assertEquals(TapOutcome.DONE, round.tap(round.tune[2]))
    }

    @Test
    fun `counts a wrong tone as one mistake and lets the child try the same tones again`() {
        val round = TuneRound(targetLength = 3, frogs = 3, random = Random(11))
        repeatPlayed(round) // now two tones
        val (first, second) = round.played
        assertTrue(round.started)
        assertEquals(TapOutcome.RIGHT, round.tap(first))
        val wrong = (0..2).first { it != second }
        assertEquals(TapOutcome.WRONG, round.tap(wrong))
        assertEquals(1, round.mistakes)
        // No game over: the same part again, from its beginning.
        assertEquals(2, round.length)
        assertEquals(0, round.position)
        assertEquals(listOf(first, second), round.played)
        assertEquals(TapOutcome.GROWN, repeatPlayed(round))
        assertEquals(TapOutcome.DONE, repeatPlayed(round))
        // A completed round earns a star whatever the mistakes; one mistake still goes up.
        val result = round.result()
        assertTrue(result.completed)
        assertEquals(1, result.mistakes)
        assertEquals(1, result.stepChange)
        assertEquals(FrogClosing.DONE, round.closing)
    }

    @Test
    fun `keeps the step after a completed round with more than one mistake`() {
        val round = TuneRound(targetLength = 3, frogs = 3, random = Random(2))
        val wrong = (round.tune[0] + 1) % 3
        round.tap(wrong)
        round.tap(wrong)
        while (!round.completed) repeatPlayed(round)
        val result = round.result()
        assertTrue(result.completed)
        assertEquals(2, result.mistakes)
        assertEquals(0, result.stepChange)
    }

    @Test
    fun `starts the part again without a mistake when the child wants to listen again`() {
        val round = TuneRound(targetLength = 3, frogs = 3, random = Random(9))
        repeatPlayed(round)
        round.tap(round.tune[0])
        round.listenAgain()
        assertEquals(0, round.position)
        assertEquals(0, round.mistakes)
        assertEquals(TapOutcome.GROWN, repeatPlayed(round))
    }

    @Test
    fun `has not started before the first tap`() {
        val round = TuneRound(targetLength = 3, frogs = 3, random = Random(1))
        assertFalse(round.started)
        val result = round.result()
        assertFalse(result.completed)
        assertEquals(-1, result.stepChange)
        assertEquals(null, round.closing)
    }

    @Test
    fun `stopping early gives no star and one step down`() {
        val round = TuneRound(targetLength = 5, frogs = 3, random = Random(1))
        repeatPlayed(round)
        val result = round.stoppedEarlyResult()
        assertFalse(result.completed)
        assertEquals(false, result.star)
        assertEquals(-1, result.stepChange)
    }

    @Test
    fun `gives a star for a completed round and moves the step by the frog rule`() = runTest {
        val store = MemoryStore()
        val startStep = FrogSteps.startStepForAge(6)
        val round = TuneRound(FrogSteps.targetLength(startStep), FrogSteps.frogCount(startStep), Random(4))
        while (!round.completed) repeatPlayed(round)
        val outcome = applyRoundResult(store, 1, Avatar.entries.first(), 6, FrogSteps, round.result())
        assertTrue(outcome.starEarned)
        assertEquals(1, outcome.stars)
        assertEquals(4, outcome.previousStep)
        assertEquals(5, outcome.step)
    }

    @Test
    fun `parses its targets`() {
        assertEquals(FrogTarget.Frog(3), FrogTarget.parse(FrogTarget.Frog(3).id))
        assertEquals(FrogTarget.Listen, FrogTarget.parse("listen"))
        assertEquals(null, FrogTarget.parse("frog:x"))
    }
}
