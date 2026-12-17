package io.github.benjaminchrist84.animalpark.feature.island

import io.github.benjaminchrist84.animalpark.core.input.Command
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.world3d.GroundPoint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class IslandTargetsTest {
    @Test
    fun `stand targets round-trip through select commands`() {
        assertEquals(Animal.FOX, StandTargets.animalOf(Command.Select(StandTargets.of(Animal.FOX))))
        assertNull(StandTargets.animalOf(Command.Select("ground:1.00,2.00")))
    }

    @Test
    fun `ground targets round-trip with two decimals`() {
        val command = Command.Select(GroundTargets.of(GroundPoint(3.204, -4.756)))
        assertEquals("ground:3.20,-4.76", command.target)
        assertEquals(GroundPoint(3.2, -4.76), GroundTargets.pointOf(command))
        assertNull(GroundTargets.pointOf(Command.Select("stand:fox")))
        assertNull(GroundTargets.pointOf(Command.Select("ground:x,1")))
        assertNull(GroundTargets.pointOf(Command.Confirm))
    }
}
