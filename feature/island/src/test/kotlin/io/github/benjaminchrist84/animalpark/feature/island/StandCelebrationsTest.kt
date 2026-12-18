package io.github.benjaminchrist84.animalpark.feature.island

import io.github.benjaminchrist84.animalpark.core.domain.StandProgress
import io.github.benjaminchrist84.animalpark.core.domain.Stands
import io.github.benjaminchrist84.animalpark.core.model.Animal
import kotlin.test.Test
import kotlin.test.assertEquals

class StandCelebrationsTest {
    private fun open(stars: Int, on: Boolean = true) = Stands.open(StandProgress(on, stars))

    @Test
    fun `entering the island celebrates nothing, a star that opens a stand celebrates it once`() {
        val celebrations = StandCelebrations()
        assertEquals(emptySet(), celebrations.pending(1, true, open(1)))
        assertEquals(setOf(Animal.FOX), celebrations.pending(1, true, open(2)))
        // Still pending until the island has started it.
        assertEquals(setOf(Animal.FOX), celebrations.pending(1, true, open(2)))
        celebrations.celebrated(setOf(Animal.FOX))
        assertEquals(emptySet(), celebrations.pending(1, true, open(3)))
    }

    @Test
    fun `another profile starts without a celebration`() {
        val celebrations = StandCelebrations()
        celebrations.pending(1, true, open(0))
        assertEquals(emptySet(), celebrations.pending(2, true, open(10)))
    }

    @Test
    fun `switching the mode off opens all at once, switching it on again celebrates the next star's stand`() {
        val celebrations = StandCelebrations()
        celebrations.pending(1, true, open(2))
        assertEquals(emptySet(), celebrations.pending(1, false, open(2, on = false)))
        assertEquals(emptySet(), celebrations.pending(1, true, open(2)))
        assertEquals(emptySet(), celebrations.pending(1, true, open(3)))
        assertEquals(setOf(Animal.OWL), celebrations.pending(1, true, open(4)))
    }
}
