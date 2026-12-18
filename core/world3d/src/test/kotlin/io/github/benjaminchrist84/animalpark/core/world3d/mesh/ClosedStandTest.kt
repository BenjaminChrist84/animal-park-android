package io.github.benjaminchrist84.animalpark.core.world3d.mesh

import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout
import io.github.benjaminchrist84.animalpark.core.world3d.math.Vec3
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ClosedStandTest {
    private class Recorder : StandLock.Effects {
        var sparkles = 0
        var fireworks = 0

        override fun sparkle() {
            sparkles++
        }

        override fun fireworks() {
            fireworks++
        }
    }

    @Test
    fun `a closed stand sleeps and opens with a celebration`() {
        val lock = StandLock()
        val effects = Recorder()
        assertFalse(lock.showsClosedParts)
        lock.setClosed(true)
        assertTrue(lock.showsClosedParts)
        assertEquals(1.0, lock.sleep)
        assertTrue(lock.pose(0.0).nod > 0)

        assertTrue(lock.celebrateOpening(effects))
        assertEquals(1, effects.fireworks)
        assertFalse(lock.celebrateOpening(effects), "an open stand does not open again")
        repeat(10) { lock.update(0.1, effects) }
        assertEquals(1, effects.sparkles)
        assertTrue(lock.showsClosedParts, "still opening after 1 s")
        assertTrue(lock.coverT > 0)
        repeat(20) { lock.update(0.1, effects) }
        assertFalse(lock.showsClosedParts)
        assertEquals(0.0, lock.sleep)
        assertTrue(lock.pose(1.0).isRest)
    }

    @Test
    fun `closed parts are hidden while the stand is open`() {
        val lock = StandLock()
        val seen = mutableMapOf<String, Affine>()
        ClosedStand.transforms(Animal.FOX, lock, 0.0, 0.0) { name, local -> seen[name] = local }
        assertEquals(3 + ClosedStand.Z_COUNT, seen.size)
        val origin = Vec3(1.0, 1.0, 1.0)
        assertTrue(seen.values.all { it.point(origin) == Vec3(0.0, 0.0, 0.0) })
        lock.setClosed(true)
        ClosedStand.transforms(Animal.FOX, lock, 0.0, 0.0) { name, local -> seen[name] = local }
        assertEquals(ClosedStand.lockPosition(Animal.FOX), seen.getValue(ClosedStand.lockNode(Animal.FOX)).point(Vec3(0.0, 0.0, 0.0)))
    }

    @Test
    fun `fireworks go up after the delay, burst and end`() {
        val fireworks = Fireworks()
        var launches = 0
        fireworks.launch(Vec3(0.0, 4.0, 0.0), listOf(0xc0392b), delay = 0.5) { launches++ }
        fireworks.sparkle(Vec3(0.0, 2.0, 0.0))
        assertTrue(fireworks.isActive)
        repeat(12) { fireworks.update(0.1) }
        assertEquals(2, launches)
        repeat(60) { fireworks.update(0.1) }
        assertEquals(3, launches)
        assertFalse(fireworks.isActive)
        assertEquals(2, Fireworks.nearest(0xc0392b))
    }

    @Test
    fun `the island has the closed-stand nodes of every stand and the sparks`() {
        val glb = IslandModel.build().bytes
        val buffer = ByteBuffer.wrap(glb).order(ByteOrder.LITTLE_ENDIAN)
        val json = String(glb, 20, buffer.getInt(12), Charsets.UTF_8)
        for (stand in IslandLayout.stands) {
            for (node in ClosedStand.nodes(stand)) assertTrue(json.contains("\"name\":\"${node.name}\""), node.name)
        }
        for (node in Fireworks.nodes()) assertTrue(json.contains("\"name\":\"${node.name}\""), node.name)
        for (animal in IslandModel.cubePetAnimals) {
            assertTrue(json.contains("\"name\":\"${IslandModel.placeholderNode(animal)}\""), animal.id)
        }
        for (animal in GrownUpAnimals.codeBuilt) {
            assertTrue(json.contains("\"name\":\"${GrownUpAnimals.sleeperNode(animal)}\""), animal.id)
        }
    }
}
