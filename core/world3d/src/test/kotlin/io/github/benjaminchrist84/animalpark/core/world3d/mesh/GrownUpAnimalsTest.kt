package io.github.benjaminchrist84.animalpark.core.world3d.mesh

import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout
import io.github.benjaminchrist84.animalpark.core.world3d.StandPlacement
import io.github.benjaminchrist84.animalpark.core.world3d.math.StandGeometry
import io.github.benjaminchrist84.animalpark.core.world3d.math.Vec3
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GrownUpAnimalsTest {
    private fun MeshData.corner(i: Int) =
        Vec3(positions[i * 3].toDouble(), positions[i * 3 + 1].toDouble(), positions[i * 3 + 2].toDouble())

    private fun stand(animal: Animal): StandPlacement = IslandLayout.stands.first { it.animal == animal }

    /** Every corner of [stand]'s code-built animal in stand space, posed by its motion at [time] (rest when null). */
    private fun points(stand: StandPlacement, time: Double? = null, random: Random = Random(3)): List<Vec3> {
        val nodes = GrownUpAnimals.nodes(stand)
        val local = nodes.associate { it.name to it.rest }.toMutableMap()
        if (time != null) GrownUpAnimals.motion(stand.animal, random)!!.update(time) { name, m -> local[name] = m }
        val byName = nodes.associateBy { it.name }
        fun world(name: String): Affine {
            val node = byName.getValue(name)
            val own = local.getValue(name)
            return node.parent?.let { world(it) * own } ?: own
        }
        return nodes.flatMap { node ->
            val m = world(node.name)
            node.parts.build({ it }, -1).flatMap { (mesh, _) ->
                List(mesh.vertexCount) { i -> m.point(mesh.corner(i)) }
            }
        }
    }

    @Test
    fun `code-built animals look over the counter and fit under the roof between the posts`() {
        for (animal in GrownUpAnimals.codeBuilt) {
            for (time in listOf(null, 1.0, 3.3, 7.7)) {
                val points = points(stand(animal), time)
                val top = points.maxOf { it.y }
                assertTrue(top > StandGeometry.COUNTER_HEIGHT + 0.6, "$animal reaches only $top")
                assertTrue(top < StandGeometry.ROOF_BOTTOM - 0.3, "$animal reaches $top")
                assertTrue(points.minOf { it.y } > 0.0, "$animal sinks into the ground")
                // Between the stand's posts (x ±1.25) and behind the counter's front.
                assertTrue(points.all { abs(it.x) < 1.15 && it.z < StandGeometry.COUNTER_DEPTH / 2 }, "$animal sticks out")
            }
        }
    }

    @Test
    fun `animals sit on their props at the web's animal height`() {
        fun lowest(animal: Animal) = points(stand(animal)).minOf { it.y }
        // The chameleon holds on to its branch (top at 1.07), the rooster stands on its straw bale (top at 0.5).
        assertTrue(abs(lowest(Animal.CHAMELEON) - 1.07) < 0.03, "${lowest(Animal.CHAMELEON)}")
        assertTrue(abs(lowest(Animal.ROOSTER) - 0.5) < 0.02, "${lowest(Animal.ROOSTER)}")
        // The frog's stump stands at 0.5 (the web's animal height), the owl's feet just above (like on the web), the
        // squirrel's stump reaches down onto the step (0.35).
        assertTrue(abs(lowest(Animal.FROG) - 0.5) < 0.01, "${lowest(Animal.FROG)}")
        assertTrue(abs(lowest(Animal.OWL) - 0.5) < 0.1, "${lowest(Animal.OWL)}")
        assertTrue(lowest(Animal.SQUIRREL) in 0.3..0.5, "${lowest(Animal.SQUIRREL)}")
        assertEquals(1.06, stand(Animal.CHAMELEON).animalHeight)
        assertEquals(0.65, stand(Animal.RABBIT).animalHeight)

        // The props are in the decoration (already in Android stand space), right under the animals: the highest
        // surface below 1.5 straight under the animal's feet.
        fun topUnderAnimal(animal: Animal): Double {
            var top = Double.NEGATIVE_INFINITY
            for ((mesh, _) in StandDecor.build(animal)!!.parts.build({ it }, -1)) {
                for (t in 0 until mesh.vertexCount / 3) {
                    val (a, b, c) = (0..2).map { k -> mesh.corner(t * 3 + k) }
                    // Barycentric coordinates of (0, ANIMAL_Z) in the triangle seen from above.
                    val x = 0.0
                    val z = StandGeometry.ANIMAL_Z
                    val d = (b.z - c.z) * (a.x - c.x) + (c.x - b.x) * (a.z - c.z)
                    if (abs(d) < 1e-12) continue
                    val u = ((b.z - c.z) * (x - c.x) + (c.x - b.x) * (z - c.z)) / d
                    val w = ((c.z - a.z) * (x - c.x) + (a.x - c.x) * (z - c.z)) / d
                    if (u < 0 || w < 0 || u + w > 1) continue
                    val y = u * a.y + w * b.y + (1 - u - w) * c.y
                    if (y < 1.5) top = maxOf(top, y)
                }
            }
            return top
        }
        assertTrue(abs(topUnderAnimal(Animal.CHAMELEON) - 1.07) < 0.01)
        assertTrue(abs(topUnderAnimal(Animal.ROOSTER) - 0.5) < 0.01)
        assertTrue(abs(topUnderAnimal(Animal.RABBIT) - stand(Animal.RABBIT).animalHeight) < 0.01)
    }

    @Test
    fun `the octopus stands on the step behind its counter and waves its eight tentacles`() {
        val octopus = stand(Animal.OCTOPUS)
        assertEquals(8 * 3, GrownUpAnimals.nodes(octopus).count { it.name.startsWith("octopus-arm-") })
        assertEquals(0.5, octopus.animalHeight)
        val reaches = mutableSetOf<Double>()
        for (time in listOf(0.0, 0.4, 1.1, 2.5)) {
            val points = points(octopus, time)
            // Like the web since e512d4b: no tub any more, the octopus stands on the step (0.35) like the other animals,
            // its tentacles neither sinking into it nor floating high above it.
            val lowest = points.minOf { it.y }
            assertTrue(lowest in IslandModel.STEP_HEIGHT..IslandModel.STEP_HEIGHT + 0.3, "lowest $lowest at $time")
            reaches += points.maxOf { hypot(it.x, it.z - StandGeometry.ANIMAL_Z) }
        }
        assertTrue(reaches.size > 1, "the tentacles do not wave")
    }

    @Test
    fun `the chameleon runs through the rainbow and flicks its tongue now and then`() {
        val colors = mutableListOf<Float>()
        val motion = Chameleon.ChameleonMotion(Random(1))
        for (t in listOf(0.0, 5.0, 10.0)) motion.colors(t) { name, r, _, _ -> if (name == "chameleon-skin") colors += r }
        assertEquals(3, colors.distinct().size)
        // three.js setHSL: hue 0 is red, a third is green.
        val red = Chameleon.hsl(0.0, 0.7, 0.5)
        val green = Chameleon.hsl(1.0 / 3, 0.7, 0.5)
        assertTrue(red[0] > 0.8 && red[1] < 0.2 && green[1] > 0.8 && green[0] < 0.2)
        assertEquals(setOf("chameleon-skin", "chameleon-light", "chameleon-dark"), Chameleon.materials.values.map { it.first }.toSet())

        var shown = false
        var t = 0.0
        while (t < 20) {
            motion.update(t) { name, local ->
                if (name == Chameleon.TONGUE && local.direction(Vec3(0.0, 0.0, 1.0)).length > 0.1) shown = true
            }
            t += 0.05
        }
        assertTrue(shown)
        var restTongue: Affine? = null
        Chameleon.ChameleonMotion.pose(0.0, 0.0) { name, local -> if (name == Chameleon.TONGUE) restTongue = local }
        assertEquals(HIDDEN, restTongue)
    }

    @Test
    fun `owl and frog blink, the rooster crows and the frog croaks`() {
        fun opens(motion: Motion, name: String, axis: Vec3, threshold: Double): Boolean {
            var seen = false
            var t = 0.0
            while (t < 20) {
                motion.update(t) { n, local -> if (n == name && local.direction(axis).length > threshold) seen = true }
                t += 0.02
            }
            return seen
        }
        fun blinks(motion: Motion, name: String): Boolean {
            var seen = false
            var t = 0.0
            while (t < 20) {
                motion.update(t) { n, local -> if (n == name && local.direction(Vec3(0.0, 1.0, 0.0)).length < 0.2) seen = true }
                t += 0.02
            }
            return seen
        }
        val up = Vec3(0.0, 1.0, 0.0)
        // Blinking squashes the eyes to a tenth of their height, like on the web.
        assertTrue(blinks(Owl.OwlMotion(Random(2)), Owl.EYES))
        assertTrue(blinks(Frog.FrogMotion(Random(2)), Frog.EYES))
        // While crowing the jaw opens: its +z axis turns down.
        var crowed = false
        val rooster = Rooster.RoosterMotion(Random(2))
        var t = 0.0
        while (t < 20) {
            rooster.update(t) { n, local -> if (n == Rooster.JAW && local.direction(Vec3(0.0, 0.0, 1.0)).y < -0.3) crowed = true }
            t += 0.02
        }
        assertTrue(crowed)
        assertTrue(opens(Frog.FrogMotion(Random(2)), Frog.THROAT, up, 1.0))
    }

    @Test
    fun `kenney idle moves only the rabbit and the bee`() {
        assertEquals(0.0, GrownUpAnimals.kenneyIdle(Animal.RABBIT, 2.0)!!.point(Vec3(0.0, 0.0, 0.0)).y, 1e-9)
        assertTrue(GrownUpAnimals.kenneyIdle(Animal.RABBIT, 0.25)!!.point(Vec3(0.0, 0.0, 0.0)).y > 0.2)
        assertTrue(GrownUpAnimals.kenneyIdle(Animal.BEE, 1.0) != null)
        assertEquals(null, GrownUpAnimals.kenneyIdle(Animal.FOX, 1.0))
    }

    @Test
    fun `rounded box has the box's size and outward faces`() {
        val mesh = MeshBuilder().apply { roundedBox(0.8, 0.4, 0.6, 0.1) }.build()
        val xs = (0 until mesh.vertexCount).map { mesh.positions[it * 3] }
        val ys = (0 until mesh.vertexCount).map { mesh.positions[it * 3 + 1] }
        val zs = (0 until mesh.vertexCount).map { mesh.positions[it * 3 + 2] }
        assertEquals(0.4f, xs.max(), 1e-5f)
        assertEquals(-0.2f, ys.min(), 1e-5f)
        assertEquals(0.3f, zs.max(), 1e-5f)
        for (i in 0 until mesh.vertexCount) {
            val p = Vec3(xs[i].toDouble(), ys[i].toDouble(), zs[i].toDouble())
            val n = Vec3(mesh.normals[i * 3].toDouble(), mesh.normals[i * 3 + 1].toDouble(), mesh.normals[i * 3 + 2].toDouble())
            assertTrue(!n.x.isNaN() && (p dot n) > 0, "$p $n")
        }
    }
}
