package io.github.benjaminchrist84.animalpark.feature.bear.logic

import io.github.benjaminchrist84.animalpark.core.domain.nextStep
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BearOutcomeTest {
    private fun stepAfter(outcome: BearOutcome, step: Int) = nextStep(step, outcome.roundResult(), BearSteps.MIN_STEP, BearSteps.MAX_STEP)

    @Test
    fun `a win completes the game with a star and moves up a step`() {
        val result = BearOutcome.WIN.roundResult()
        assertTrue(result.completed)
        assertEquals(0, result.mistakes)
        assertEquals(1, result.total)
        assertEquals(4, stepAfter(BearOutcome.WIN, 3))
        assertEquals(BearSteps.MAX_STEP, stepAfter(BearOutcome.WIN, BearSteps.MAX_STEP))
    }

    @Test
    fun `a loss moves down a step`() {
        assertFalse(BearOutcome.LOSE.roundResult().completed)
        assertEquals(2, stepAfter(BearOutcome.LOSE, 3))
        assertEquals(BearSteps.MIN_STEP, stepAfter(BearOutcome.LOSE, BearSteps.MIN_STEP))
    }

    @Test
    fun `a draw keeps the step and gives no star`() {
        val result = BearOutcome.DRAW.roundResult()
        assertFalse(result.completed)
        assertTrue(result.keepStep)
        assertEquals(1, result.mistakes)
        assertEquals(3, stepAfter(BearOutcome.DRAW, 3))
    }
}
