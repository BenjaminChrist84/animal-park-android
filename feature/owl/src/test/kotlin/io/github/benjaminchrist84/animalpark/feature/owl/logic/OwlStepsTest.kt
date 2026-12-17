package io.github.benjaminchrist84.animalpark.feature.owl.logic

import kotlin.test.Test
import kotlin.test.assertEquals

class OwlStepsTest {
    @Test
    fun `start step per age`() {
        val expected = mapOf(4 to 1, 5 to 2, 6 to 3, 7 to 4, 8 to 5, 9 to 6, 10 to 7, 3 to 1, 12 to 7)
        expected.forEach { (age, step) -> assertEquals(step, OwlSteps.startStepForAge(age), "age $age") }
    }

    @Test
    fun `age is rounded`() {
        assertEquals(4, OwlSteps.startStepForAge(6.6))
        assertEquals(3, OwlSteps.startStepForAge(6.4))
    }

    @Test
    fun `eight steps`() {
        assertEquals(1, OwlSteps.minStep)
        assertEquals(8, OwlSteps.maxStep)
    }
}
