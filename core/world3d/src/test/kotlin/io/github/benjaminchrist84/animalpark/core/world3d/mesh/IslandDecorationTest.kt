package io.github.benjaminchrist84.animalpark.core.world3d.mesh

import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.world3d.math.Vec3
import kotlin.math.PI
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class IslandDecorationTest {
    private fun json(glb: ByteArray): String {
        val length = java.nio.ByteBuffer.wrap(glb).order(java.nio.ByteOrder.LITTLE_ENDIAN).getInt(12)
        return String(glb, 20, length, Charsets.UTF_8)
    }

    private fun near(a: Vec3, b: Vec3) = assertTrue((a - b).length < 1e-9, "$a != $b")

    @Test
    fun `affine composes like three js, translation after rotation after scale`() {
        val m = Affine.compose(Vec3(1.0, 2.0, 3.0), Vec3(0.0, PI / 2, 0.0), Vec3(2.0, 2.0, 2.0))
        // +x scaled to 2, turned a quarter around y to -z, then moved.
        near(m.point(Vec3(1.0, 0.0, 0.0)), Vec3(1.0, 2.0, 1.0))
        // Euler XYZ: the z rotation is applied first to the object.
        val e = Affine.euler(PI / 2, 0.0, PI / 2)
        near(e.point(Vec3(1.0, 0.0, 0.0)), Vec3(0.0, 0.0, 1.0))
    }

    @Test
    fun `island has the moving nodes, the cube pet placeholders and a picture texture`() {
        val built = IslandModel.build(atlas = byteArrayOf(1, 2, 3, 4))
        val json = json(built.bytes)
        val names = mutableSetOf<String>()
        for (motion in built.motions) motion.update(1.0) { name, _ -> names += name }
        assertTrue(Squirrel.HEAD in names && Squirrel.CURL in names)
        assertTrue(names.any { it.startsWith("decor-dog") } && names.any { it.startsWith("decor-penguin") })
        for (name in names) assertTrue(json.contains("\"name\":\"$name\""), name)
        for (animal in IslandModel.cubePetAnimals) assertTrue(json.contains(IslandModel.placeholderNode(animal)))
        assertTrue(json.contains("\"mimeType\":\"image/jpeg\"") && json.contains("TEXCOORD_0"))
    }

    @Test
    fun `only the four new stands are decorated`() {
        assertEquals(
            setOf(Animal.SQUIRREL, Animal.BEAVER, Animal.PENGUIN, Animal.DOG),
            Animal.entries.filter {
                StandDecor.build(it) != null
            }.toSet(),
        )
    }

    @Test
    fun `squirrel nibbles now and then and its tail always leans to its left`() {
        val motion = Squirrel.SquirrelMotion(Random(1))
        var lifted = false
        var t = 0.0
        while (t < 20) {
            motion.update(t) { name, local ->
                // The arms turn up (towards -y/+z) only while nibbling: their local +z axis then rises.
                if (name == Squirrel.ARMS && local.direction(Vec3(0.0, 0.0, 1.0)).y > 0.1) lifted = true
                if (name == Squirrel.TAIL) assertTrue(local.direction(Vec3(0.0, 1.0, 0.0)).x > 0.2)
            }
            t += 0.05
        }
        assertTrue(lifted)
    }

    @Test
    fun `decoration atlas regions lie inside the image and do not overlap`() {
        val regions = DecorAtlas.all
        for (r in regions) {
            assertTrue(
                r.x >= 0 && r.y >= 0 && r.x + r.width <= DecorAtlas.WIDTH && r.y + r.height <= DecorAtlas.HEIGHT,
                "$r",
            )
        }
        for ((i, a) in regions.withIndex()) {
            for (b in regions.drop(i + 1)) {
                val apart = a.x + a.width <= b.x || b.x + b.width <= a.x || a.y + a.height <= b.y || b.y + b.height <= a.y
                assertTrue(apart, "$a overlaps $b")
            }
        }
    }

    @Test
    fun `bear atlas shows the brown columns where the polar bear's white and grey are`() {
        val width = 32
        val height = 2
        val pixels = IntArray(width * height) { (it % width) / 2 } // each pixel holds its column number
        BearColors.paintBrown(pixels, width, height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val column = x / 2
                val expected = BearColors.COLUMN_MOVES[column] ?: column
                assertEquals(expected, pixels[y * width + x])
            }
        }
    }
}
