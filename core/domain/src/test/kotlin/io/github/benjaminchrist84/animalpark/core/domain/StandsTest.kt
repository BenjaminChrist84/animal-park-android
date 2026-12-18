package io.github.benjaminchrist84.animalpark.core.domain

import io.github.benjaminchrist84.animalpark.core.model.Animal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Ported from the web's `src/progress/stands.test.js`. */
class StandsTest {
    private fun on(totalStars: Int) = StandProgress(challengeMode = true, totalStars = totalStars)

    @Test
    fun `has all fifteen stands in the fixed order, easy ones first`() {
        assertEquals(
            listOf(
                "chameleon", "bee", "fox", "owl", "elephant", "frog", "octopus", "dog",
                "squirrel", "bear", "rabbit", "penguin", "beaver", "rooster", "parrot",
            ),
            Stands.order.map { it.id },
        )
        assertEquals(Animal.entries.toSet(), Stands.order.toSet())
    }

    @Test
    fun `opens two stands plus one per two stars, up to all fifteen`() {
        assertEquals(2, Stands.openCount(0))
        assertEquals(2, Stands.openCount(1))
        assertEquals(3, Stands.openCount(2))
        assertEquals(14, Stands.openCount(25))
        assertEquals(15, Stands.openCount(26))
        assertEquals(15, Stands.openCount(40))
    }

    @Test
    fun `treats broken star counts as none`() {
        assertEquals(2, Stands.openCount(-3))
        assertEquals(0, Stands.starsMissing(Animal.BEE, on(-3)))
        assertEquals(2, Stands.starsMissing(Animal.FOX, on(-3)))
    }

    @Test
    fun `knows how many stars each stand needs`() {
        assertEquals(0, Stands.starsToOpen(Animal.CHAMELEON))
        assertEquals(0, Stands.starsToOpen(Animal.BEE))
        assertEquals(2, Stands.starsToOpen(Animal.FOX))
        assertEquals(4, Stands.starsToOpen(Animal.OWL))
        assertEquals(26, Stands.starsToOpen(Animal.PARROT))
    }

    @Test
    fun `opens only the chameleon and the bee at first`() {
        assertEquals(listOf(Animal.CHAMELEON, Animal.BEE), Stands.open(on(0)).toList())
        assertFalse(Stands.isOpen(Animal.FOX, on(1)))
        assertTrue(Stands.isOpen(Animal.FOX, on(2)))
        assertFalse(Stands.isOpen(Animal.PARROT, on(25)))
        assertEquals(15, Stands.open(on(26)).size)
        assertEquals(15, Stands.open(on(40)).size)
    }

    @Test
    fun `opens everything when challenge mode is off`() {
        val off = StandProgress(challengeMode = false, totalStars = 0)
        assertEquals(15, Stands.open(off).size)
        assertEquals(0, Stands.starsMissing(Animal.PARROT, off))
        assertNull(Stands.next(off))
    }

    @Test
    fun `tells the stars missing for a stand and for the next one`() {
        assertEquals(2, Stands.starsMissing(Animal.FOX, on(0)))
        assertEquals(1, Stands.starsMissing(Animal.FOX, on(1)))
        assertEquals(3, Stands.starsMissing(Animal.OWL, on(1)))
        assertEquals(0, Stands.starsMissing(Animal.BEE, on(0)))
        assertEquals(NextStand(Animal.FOX, 2), Stands.next(on(0)))
        assertEquals(NextStand(Animal.FOX, 1), Stands.next(on(1)))
        assertEquals(NextStand(Animal.OWL, 2), Stands.next(on(2)))
        assertEquals(NextStand(Animal.PARROT, 1), Stands.next(on(25)))
        assertNull(Stands.next(on(26)))
    }

    @Test
    fun `names the stand a new star opens`() {
        assertNull(Stands.openedBy(0, 1))
        assertEquals(Animal.FOX, Stands.openedBy(1, 2))
        assertNull(Stands.openedBy(2, 3))
        assertEquals(Animal.OWL, Stands.openedBy(3, 4))
        assertEquals(Animal.PARROT, Stands.openedBy(25, 26))
        assertNull(Stands.openedBy(26, 27))
        assertNull(Stands.openedBy(40, 41))
    }
}
