package io.github.benjaminchrist84.animalpark.feature.fox.logic

import kotlin.test.Test
import kotlin.test.assertEquals

class FoxStepsTest {
    @Test
    fun `start step per age`() {
        val expected = mapOf(4 to 1, 5 to 2, 6 to 3, 7 to 5, 8 to 6, 9 to 8, 10 to 8)
        expected.forEach { (age, step) -> assertEquals(step, FoxSteps.startStepForAge(age), "age $age") }
    }

    @Test
    fun `age is clamped to 4 to 10 and rounded`() {
        assertEquals(1, FoxSteps.startStepForAge(2))
        assertEquals(8, FoxSteps.startStepForAge(14))
        assertEquals(5, FoxSteps.startStepForAge(6.6))
        assertEquals(3, FoxSteps.startStepForAge(6.4))
    }

    @Test
    fun `option count per step`() {
        (1..4).forEach { assertEquals(3, FoxSteps.optionCount(it)) }
        (5..10).forEach { assertEquals(4, FoxSteps.optionCount(it)) }
    }
}
