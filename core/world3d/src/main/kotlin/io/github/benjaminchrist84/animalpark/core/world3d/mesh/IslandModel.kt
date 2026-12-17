package io.github.benjaminchrist84.animalpark.core.world3d.mesh

import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout
import io.github.benjaminchrist84.animalpark.core.world3d.math.StandGeometry
import io.github.benjaminchrist84.animalpark.core.world3d.math.Vec3
import java.util.Locale
import kotlin.math.PI

/**
 * The static part of the island as one in-memory `.glb`: island, beach, sea, plaza, fountain, round path, spokes,
 * the eight stands and simple placeholder figures for the animals without a Kenney model.
 *
 * Building it as glTF lets gltfio's ubershader materials render it like the Kenney models, so no material has
 * to be compiled with `matc` at build time.
 */
object IslandModel {
    /** Roof colours of the stands (docs/spec/island.md). */
    val roofColors: Map<Animal, Int> = mapOf(
        Animal.BEAR to 0xc0392b,
        Animal.OCTOPUS to 0x8e5bd0,
        Animal.OWL to 0x6b8e4e,
        Animal.RABBIT to 0xf28c28,
        Animal.ROOSTER to 0x3b82c4,
        Animal.BEE to 0xf4b400,
        Animal.CHAMELEON to 0xe85d9a,
        Animal.FOX to 0xe8742a,
        Animal.ELEPHANT to 0x7d8fa8,
        Animal.FROG to 0x2e9e6a,
        Animal.PARROT to 0xd63a3a,
    )

    /** Animals that stand at their stand as a code-built placeholder (no Kenney model yet). */
    val placeholderAnimals: Set<Animal> = setOf(
        Animal.OWL,
        Animal.OCTOPUS,
        Animal.CHAMELEON,
        Animal.ROOSTER,
        Animal.ELEPHANT,
        Animal.FROG,
        Animal.PARROT,
    )

    private const val GRASS = 0x7cc66b
    private const val BEACH = 0xf3dfa2
    private const val SEA = 0x3fa7e0
    private const val PATH = 0xead8b0
    private const val PLAZA = 0xe3d7bf
    private const val STONE = 0xb9c2cc
    private const val WATER = 0x5cc3f0
    private const val WOOD = 0xb7824f
    private const val DARK_WOOD = 0x8a5a33
    private const val WHITE = 0xffffff
    private const val BLACK = 0x2b2b2b

    const val SEA_RADIUS = 300.0
    const val SEA_LEVEL = -0.4

    fun build(): ByteArray {
        val glb = GlbBuilder()
        val m = Materials(glb)

        // Ground layers: small height steps keep them from fighting in the depth buffer.
        glb.node("sea", glb.mesh("sea", listOf(MeshBuilder().apply { ring(0.0, SEA_RADIUS, SEA_LEVEL, 48) }.build() to m[SEA])))
        glb.node(
            "beach",
            glb.mesh(
                "beach",
                listOf(
                    MeshBuilder().apply {
                        cylinder(IslandLayout.BEACH_RADIUS, -1.0, -0.15, 64)
                    }.build() to m[BEACH],
                ),
            ),
        )
        glb.node(
            "island",
            glb.mesh(
                "island",
                listOf(
                    MeshBuilder().apply {
                        cylinder(IslandLayout.ISLAND_RADIUS, -1.0, 0.0, 64)
                    }.build() to m[GRASS],
                ),
            ),
        )
        val pathInner = IslandLayout.PATH_RADIUS - IslandLayout.PATH_WIDTH / 2
        val pathOuter = IslandLayout.PATH_RADIUS + IslandLayout.PATH_WIDTH / 2
        glb.node("path", glb.mesh("path", listOf(MeshBuilder().apply { ring(pathInner, pathOuter, 0.03, 64) }.build() to m[PATH])))
        val spokes = MeshBuilder().apply {
            val w = IslandLayout.PATH_WIDTH / 2
            box(Vec3(-w, 0.0, IslandLayout.PLAZA_RADIUS - 0.2), Vec3(w, 0.025, pathInner + 0.2))
        }.build()
        val spokeMesh = glb.mesh("spoke", listOf(spokes to m[PATH]))
        for (angle in listOf(0.0, 90.0, 180.0, 270.0)) {
            glb.node("spoke$angle", spokeMesh, yaw = -angle * PI / 180.0 + PI)
        }
        glb.node(
            "plaza",
            glb.mesh(
                "plaza",
                listOf(
                    MeshBuilder().apply {
                        ring(0.0, IslandLayout.PLAZA_RADIUS, 0.035, 40)
                    }.build() to m[PLAZA],
                ),
            ),
        )
        glb.node("fountain", glb.mesh("fountain", fountain(m)))

        for (stand in IslandLayout.stands) {
            val roof = m[roofColors.getValue(stand.animal)]
            val parts = stall(m, roof).toMutableList()
            if (stand.animal in placeholderAnimals) parts += placeholder(stand.animal, m)
            glb.node(
                "stand-${stand.animal.id}",
                glb.mesh("stand-${stand.animal.id}", parts),
                translation = Vec3.onGround(stand.position),
                yaw = StandGeometry.yaw(stand),
            )
        }
        return glb.build()
    }

    private fun fountain(m: Materials): List<Pair<MeshData, Int>> {
        val r = IslandLayout.FOUNTAIN_RADIUS
        val stone = MeshBuilder().apply {
            cylinder(r, 0.0, 0.5, 16)
            cylinder(0.25, 0.5, 1.3, 8)
            cylinder(0.6, 1.3, 1.45, 12)
        }.build()
        val water = MeshBuilder().apply {
            ring(0.0, r - 0.15, 0.51, 16)
            cylinder(0.5, 1.3, 1.46, 12)
        }.build()
        return listOf(stone to m[STONE], water to m[WATER])
    }

    /** Counter, posts and roof of a stand in its own frame (+z towards the plaza). */
    private fun stall(m: Materials, roof: Int): List<Pair<MeshData, Int>> = with(StandGeometry) {
        val cw = COUNTER_WIDTH / 2
        val cd = COUNTER_DEPTH / 2
        val counter = MeshBuilder().apply {
            box(Vec3(-cw, 0.0, -cd), Vec3(cw, COUNTER_HEIGHT, cd))
        }.build()
        val posts = MeshBuilder().apply {
            val px = ROOF_WIDTH / 2 - 0.25
            for (x in listOf(-px, px)) {
                box(Vec3(x - 0.07, 0.0, ROOF_BACK + 0.2), Vec3(x + 0.07, ROOF_BOTTOM, ROOF_BACK + 0.34))
                box(Vec3(x - 0.07, COUNTER_HEIGHT, -0.07), Vec3(x + 0.07, ROOF_BOTTOM, 0.07))
            }
        }.build()
        val roofMesh = MeshBuilder().apply {
            val rw = ROOF_WIDTH / 2
            box(Vec3(-rw, ROOF_BOTTOM, ROOF_BACK), Vec3(rw, ROOF_BOTTOM + ROOF_SLAB, ROOF_FRONT))
            pyramid(-rw, rw, ROOF_BACK, ROOF_FRONT, ROOF_BOTTOM + ROOF_SLAB, ROOF_PEAK)
            // A coloured band on the counter's front.
            box(Vec3(-cw - 0.01, 0.55, cd), Vec3(cw + 0.01, 0.85, cd + 0.02))
        }.build()
        return listOf(counter to m[WOOD], posts to m[DARK_WOOD], roofMesh to roof)
    }

    /** A simple figure for an animal without a model yet, behind the counter and facing the plaza. */
    private fun placeholder(animal: Animal, m: Materials): List<Pair<MeshData, Int>> {
        val z = StandGeometry.ANIMAL_Z
        val (body, head, accent) = when (animal) {
            Animal.OWL -> Triple(0x8d6e4f, 0xe6cfa8, 0xf29b30)
            Animal.OCTOPUS -> Triple(0xb06cd8, 0xc98be6, 0xb06cd8)
            Animal.CHAMELEON -> Triple(0x5fc24a, 0x7ad65f, 0xe85d9a)
            Animal.ELEPHANT -> Triple(0x9aa5b4, 0x9aa5b4, 0x9aa5b4)
            Animal.FROG -> Triple(0x4fae45, 0x4fae45, 0x4fae45)
            Animal.PARROT -> Triple(0xe2362b, 0xe2362b, 0xf4b400)
            else -> Triple(0xf5f5f0, 0xf5f5f0, 0xd93b2b) // rooster
        }
        val bodyMesh = MeshBuilder()
        val headMesh = MeshBuilder()
        val accentMesh = MeshBuilder()
        val eyes = MeshBuilder()
        val pupils = MeshBuilder()
        var headTop = 1.6
        when (animal) {
            Animal.OCTOPUS -> {
                // A round head on short legs.
                for (i in 0 until 6) {
                    val a = 2 * PI * i / 6
                    bodyMesh.cylinder(0.12, 0.0, 0.5, 6, cx = kotlin.math.cos(a) * 0.45, cz = z + kotlin.math.sin(a) * 0.45)
                }
                headMesh.cylinder(0.6, 0.45, 1.2, 10, cz = z)
                headMesh.cylinder(0.6, 1.2, 1.6, 10, cz = z, topRadius = 0.25)
                headTop = 1.2
            }
            Animal.CHAMELEON -> {
                bodyMesh.box(Vec3(-0.35, 0.3, z - 0.6), Vec3(0.35, 0.9, z + 0.3))
                bodyMesh.box(Vec3(-0.3, 0.0, z - 0.4), Vec3(-0.15, 0.3, z - 0.25))
                bodyMesh.box(Vec3(0.15, 0.0, z - 0.4), Vec3(0.3, 0.3, z - 0.25))
                bodyMesh.box(Vec3(-0.3, 0.0, z + 0.05), Vec3(-0.15, 0.3, z + 0.2))
                bodyMesh.box(Vec3(0.15, 0.0, z + 0.05), Vec3(0.3, 0.3, z + 0.2))
                headMesh.box(Vec3(-0.3, 0.55, z + 0.3), Vec3(0.3, 1.1, z + 0.8))
                accentMesh.cylinder(0.18, 0.3, 0.75, 8, cz = z - 0.8) // curled tail
                headTop = 1.1
            }
            else -> {
                // Owl and rooster: an upright body with a head on top.
                bodyMesh.cylinder(0.45, 0.0, 1.0, 10, cz = z)
                headMesh.box(Vec3(-0.38, 1.0, z - 0.35), Vec3(0.38, 1.6, z + 0.35))
                if (animal == Animal.ROOSTER) {
                    accentMesh.box(Vec3(-0.06, 1.6, z - 0.25), Vec3(0.06, 1.85, z + 0.2)) // comb
                    accentMesh.box(Vec3(-0.08, 1.15, z + 0.35), Vec3(0.08, 1.3, z + 0.55)) // beak
                } else {
                    accentMesh.box(Vec3(-0.07, 1.15, z + 0.35), Vec3(0.07, 1.32, z + 0.5)) // beak
                    accentMesh.box(Vec3(-0.38, 1.6, z - 0.1), Vec3(-0.22, 1.8, z + 0.1)) // ear tufts
                    accentMesh.box(Vec3(0.22, 1.6, z - 0.1), Vec3(0.38, 1.8, z + 0.1))
                }
            }
        }
        // Eyes on the front of the head.
        val front = when (animal) {
            Animal.OCTOPUS -> z + 0.6
            Animal.CHAMELEON -> z + 0.8
            else -> z + 0.35
        }
        val eyeY = headTop - 0.35
        for (x in listOf(-0.18, 0.18)) {
            eyes.box(Vec3(x - 0.11, eyeY - 0.1, front - 0.02), Vec3(x + 0.11, eyeY + 0.12, front + 0.03))
            pupils.box(Vec3(x - 0.05, eyeY - 0.05, front + 0.03), Vec3(x + 0.05, eyeY + 0.06, front + 0.05))
        }
        return listOf(
            bodyMesh.build() to m[body],
            headMesh.build() to m[head],
            accentMesh.build() to m[accent],
            eyes.build() to m[WHITE],
            pupils.build() to m[BLACK],
        )
    }

    /** One material per colour. */
    private class Materials(private val glb: GlbBuilder) {
        private val byColor = HashMap<Int, Int>()

        operator fun get(srgb: Int): Int = byColor.getOrPut(srgb) {
            glb.material(String.format(Locale.ROOT, "c%06x", srgb), srgb, roughness = if (srgb == WATER || srgb == SEA) 0.35 else 0.9)
        }
    }
}
