package io.github.benjaminchrist84.animalpark.core.world3d

import io.github.benjaminchrist84.animalpark.core.model.Animal
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class IslandLayoutTest {
    private fun close(a: Double, b: Double) = abs(a - b) < 1e-9

    @Test
    fun `compass points north to minus z and east to plus x`() {
        val north = IslandLayout.compass(0.0, 10.0)
        assertTrue(close(north.x, 0.0) && close(north.z, -10.0))
        val east = IslandLayout.compass(90.0, 10.0)
        assertTrue(close(east.x, 10.0) && close(east.z, 0.0))
        val south = IslandLayout.compass(180.0, 10.0)
        assertTrue(close(south.z, 10.0))
    }

    @Test
    fun `every animal has one stand at its distance`() {
        assertEquals(Animal.entries.toSet(), IslandLayout.stands.map { it.animal }.toSet())
        for (stand in IslandLayout.stands) {
            val expected = when (stand.animal) {
                Animal.OCTOPUS -> 15.5
                Animal.ELEPHANT, Animal.FROG, Animal.PARROT, Animal.SQUIRREL, Animal.BEAVER, Animal.PENGUIN, Animal.DOG -> 24.0
                else -> 14.0
            }
            assertTrue(close(hypot(stand.position.x, stand.position.z), expected))
        }
    }

    @Test
    fun `outer stands take all seven outer places at the web's angles`() {
        val outer = IslandLayout.stands.filter { it.outer }.associate { it.animal to it.angle }
        assertEquals(
            mapOf(
                Animal.ELEPHANT to 0.0,
                Animal.FROG to 45.0,
                Animal.PARROT to 315.0,
                Animal.SQUIRREL to 135.0,
                Animal.BEAVER to 180.0,
                Animal.PENGUIN to 225.0,
                Animal.DOG to 270.0,
            ),
            outer,
        )
        assertTrue(IslandLayout.stands.filter { it.outer }.all { it.animalHeight == 0.5 })
    }

    @Test
    fun `visit point is 2,2 units closer to the plaza`() {
        val fox = IslandLayout.stands.first { it.animal == Animal.FOX }
        val visit = IslandLayout.visitPoint(fox)
        assertTrue(close(hypot(visit.x, visit.z), 14.0 - 2.2))
    }
}
