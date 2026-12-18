package io.github.benjaminchrist84.animalpark.core.world3d.mesh

import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.world3d.math.Vec3
import java.time.LocalTime
import kotlin.math.PI
import kotlin.math.abs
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

    private companion object {
        const val PICTURES = -1
        const val LIT_PICTURES = -2
    }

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
        for (motion in built.motions + built.animals.values) motion.update(1.0) { name, _ -> names += name }
        assertTrue(Squirrel.HEAD in names && Squirrel.CURL in names)
        assertTrue(names.any { it.startsWith("decor-dog") } && names.any { it.startsWith("decor-penguin") })
        for (name in names) assertTrue(json.contains("\"name\":\"$name\""), name)
        for (animal in IslandModel.cubePetAnimals) assertTrue(json.contains(IslandModel.placeholderNode(animal)))
        assertTrue(json.contains("\"mimeType\":\"image/jpeg\"") && json.contains("TEXCOORD_0"))
    }

    @Test
    fun `every stand is decorated`() {
        assertEquals(Animal.entries.toSet(), Animal.entries.filter { StandDecor.build(it) != null }.toSet())
    }

    /** The world positions of all still parts of [animal]'s decoration in stand space, and its picture texture coordinates. */
    private fun decorGeometry(animal: Animal): Pair<List<Vec3>, FloatArray> {
        val built = StandDecor.build(animal)!!.parts.build({ it }, PICTURES, LIT_PICTURES)
        val points = built.flatMap { (mesh, _) ->
            List(mesh.vertexCount) { i ->
                Vec3(mesh.positions[i * 3].toDouble(), mesh.positions[i * 3 + 1].toDouble(), mesh.positions[i * 3 + 2].toDouble())
            }
        }
        // The pictures, plain and lit (the rooster's big clock).
        val uvs = built.filter { it.second == PICTURES || it.second == LIT_PICTURES }.mapNotNull { it.first.uvs }
        return points to uvs.fold(FloatArray(0)) { all, more -> all + more }
    }

    @Test
    fun `every older stand shows its own sign on the roof, the rooster its clock`() {
        val signs = mapOf(
            Animal.FOX to DecorAtlas.foxSign,
            Animal.OWL to DecorAtlas.owlSign,
            Animal.OCTOPUS to DecorAtlas.octopusSign,
            Animal.BEAR to DecorAtlas.bearSign,
            Animal.CHAMELEON to DecorAtlas.chameleonSign,
            Animal.BEE to DecorAtlas.beeSign,
            Animal.ROOSTER to DecorAtlas.clockFace,
            Animal.RABBIT to DecorAtlas.rabbitSign,
            Animal.ELEPHANT to DecorAtlas.elephantSign,
            Animal.FROG to DecorAtlas.frogSign,
            Animal.PARROT to DecorAtlas.parrotSign,
        )
        for ((animal, region) in signs) {
            val (_, uvs) = decorGeometry(animal)
            val (u0, v0, u1, v1) = region.uv()
            val corners = (uvs.indices step 2).count { i ->
                uvs[i] in u0.toFloat()..u1.toFloat() && uvs[i + 1] in v0.toFloat()..v1.toFloat()
            }
            assertTrue(corners >= 6, "$animal shows no picture from $region")
        }
    }

    @Test
    fun `nothing on the counter reaches into the stand's front posts`() {
        // The front posts stand on the counter at x ±1.25 (0.14 wide), z 0 (0.14 deep); the lantern hangs at one.
        for (animal in Animal.entries) {
            val (points, _) = decorGeometry(animal)
            for (p in points) {
                val inside = abs(abs(p.x) - 1.25) < 0.07 && abs(p.z) < 0.07 && p.y > 1.0 && p.y < 2.5
                assertTrue(!inside, "$animal: $p lies in a front post")
            }
        }
    }

    @Test
    fun `nothing of the decoration sinks below the ground`() {
        for (animal in Animal.entries) {
            val lowest = decorGeometry(animal).first.minOf { it.y }
            assertTrue(lowest > -0.1, "$animal reaches down to $lowest")
        }
    }

    @Test
    fun `the rooster's clock shows the time and its lock sits on the clock`() {
        fun hands(time: LocalTime): Map<String, Affine> {
            val result = mutableMapOf<String, Affine>()
            StandDecor.build(Animal.ROOSTER, now = { time })!!.motion.update(0.0) { name, local -> result[name] = local }
            return result
        }
        val up = Vec3(0.0, 1.0, 0.0)
        val right = Vec3(1.0, 0.0, 0.0)
        // At three o'clock the hour hand points right and the minute hand up.
        val three = hands(LocalTime.of(3, 0, 0))
        near(three.getValue("decor-rooster-0").direction(up), right)
        near(three.getValue("decor-rooster-1").direction(up), up)
        // The second hand ticks: at 15.4 seconds it points right.
        near(hands(LocalTime.of(3, 0, 15, 400_000_000)).getValue("decor-rooster-2").direction(up), right)

        val lock = ClosedStand.lockPosition(Animal.ROOSTER)
        val clock = StandDecor.WEB_TO_STAND.point(OlderStandDecor.CLOCK)
        assertTrue(lock.y > clock.y && lock.y < clock.y + 0.8 && lock.z > clock.z, "$lock")
    }

    @Test
    fun `bees fly, notes float and the parrot's flags wave`() {
        fun moving(animal: Animal) = StandDecor.build(animal)!!.movers.size
        assertEquals(2, moving(Animal.BEE))
        assertEquals(3, moving(Animal.FROG))
        assertEquals(2, moving(Animal.PARROT))
        assertEquals(4, moving(Animal.ROOSTER))
        val decor = StandDecor.build(Animal.BEE)!!
        val at = mutableMapOf<Double, Vec3>()
        for (t in listOf(0.0, 1.0)) {
            decor.motion.update(t) { name, local ->
                if (name ==
                    "decor-bee-0"
                ) {
                    at[t] = local.point(Vec3(0.0, 0.0, 0.0))
                }
            }
        }
        assertTrue((at.getValue(0.0) - at.getValue(1.0)).length > 0.2)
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
