package io.github.benjaminchrist84.animalpark.core.world3d.mesh

import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout
import io.github.benjaminchrist84.animalpark.core.world3d.math.StandGeometry
import io.github.benjaminchrist84.animalpark.core.world3d.math.Vec3
import io.github.benjaminchrist84.animalpark.core.world3d.park.EdgeKind
import io.github.benjaminchrist84.animalpark.core.world3d.park.ISLAND_SEED
import io.github.benjaminchrist84.animalpark.core.world3d.park.Signpost
import io.github.benjaminchrist84.animalpark.core.world3d.park.createPathGraph
import io.github.benjaminchrist84.animalpark.core.world3d.park.placeFurniture
import io.github.benjaminchrist84.animalpark.core.world3d.park.seededRandom
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * The static part of the island as one in-memory `.glb`: island, beach, sea, grass patches, plaza, fountain, both
 * round paths with their spokes, avenues and branches, the boulevard, the stands, simple placeholder figures for the
 * animals without a Kenney model, and the park's furniture (benches, flower beds, signposts, the welcome arch, lamp
 * posts and the jetty), all placed like on the web.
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
        Animal.SQUIRREL to 0xc8642a,
        Animal.BEAVER to 0x7a4a24,
        Animal.PENGUIN to 0x3b8beb,
        Animal.DOG to 0xd9a25c,
    )

    /**
     * Animals that stand at their stand as a simple code-built figure: those without a Kenney model, and (as a
     * placeholder that the renderer hides once the model has loaded, like the web's model slots) those whose
     * Cube Pets model comes later ([cubePetAnimals]). The squirrel is built in code in full ([Squirrel]).
     */
    val placeholderAnimals: Set<Animal> = setOf(
        Animal.OWL,
        Animal.OCTOPUS,
        Animal.CHAMELEON,
        Animal.ROOSTER,
        Animal.ELEPHANT,
        Animal.FROG,
        Animal.PARROT,
        Animal.BEAVER,
        Animal.PENGUIN,
        Animal.DOG,
    )

    /** Animals whose placeholder ([placeholderNode]) is hidden once their model is there. */
    val cubePetAnimals: Set<Animal> = setOf(Animal.ELEPHANT, Animal.PARROT, Animal.BEAVER, Animal.PENGUIN, Animal.DOG)

    fun placeholderNode(animal: Animal) = "placeholder-${animal.id}"

    /** The island `.glb` and the movements of its moving parts (the squirrel and the stand decoration). */
    class Built(val bytes: ByteArray, val motions: List<Motion>)

    private const val GRASS = 0x7ccb62
    private val GRASS_PATCHES = listOf(0x8fd472, 0x86cf6a)
    private const val BEACH = 0xf5dca6
    private const val SEA = 0x3fa7e0
    private const val PATH = 0xecd9ae
    private const val PATH_EDGE = 0xcdb488
    private const val PLAZA = 0xf0e6d2
    private val TILES = listOf(0xf28c28, 0x3b82c4, 0x5cb85c, 0xe85d9a)
    private const val STONE = 0xd9d2c5
    private const val WATER = 0x5fc8e6
    private const val WOOD = 0xc08850
    private const val WOOD_LIGHT = 0xd9a066
    private const val DARK_WOOD = 0x8a5a33
    private const val METAL = 0x3d4a5c
    private const val SOIL = 0x6b4a2e
    private const val LEAF = 0x4fae45
    private const val LAMP_GLASS = 0xffe6a8
    private const val SIGN = 0xf7ecd2
    private const val RED = 0xe2362b
    private const val BLUE = 0x3b82c4
    private const val YELLOW = 0xffc93c
    private val BED_FLOWERS = listOf(0xf0525a, 0xffc93c, 0xb07cff, 0xffffff, 0xff8fb8, 0xf28c28)
    private const val WHITE = 0xffffff
    private const val BLACK = 0x1d1d1d

    /** Stripe colours on the counters (web `stripeColor`). */
    private val stripeColors = mapOf(
        Animal.RABBIT to 0x5cb85c,
        Animal.PARROT to 0x2f7fd8,
        Animal.BEAVER to 0x6fb7d9,
        Animal.DOG to 0xe85d5d,
    )

    const val SEA_RADIUS = 300.0
    const val SEA_LEVEL = -0.25

    // Heights of the flat ground layers: small steps keep them from fighting in the depth buffer.
    private const val PATH_EDGE_Y = 0.02
    private const val PATH_Y = 0.03
    private const val PLAZA_Y = 0.04

    /**
     * Builds the island. [atlas] is the decoration atlas as a JPEG ([DecorAtlas]); without it, the pictures are
     * plain light boards (unit tests).
     */
    fun build(atlas: ByteArray? = null): Built {
        val glb = GlbBuilder()
        val m = Materials(glb)
        val pictures = atlas?.let { glb.pictureMaterial("decorAtlas", it, "image/jpeg") } ?: m[SIGN]
        val litPictures = atlas?.let { glb.litPictureMaterial(Glow.LIT_PICTURES) } ?: m[SIGN]
        val motions = mutableListOf<Motion>()
        val stands = IslandLayout.stands
        val furniture = placeFurniture(stands)
        // The grass patches and the flower beds draw from the island's random numbers in the web's order.
        val random = seededRandom(ISLAND_SEED)

        glb.node("sea", glb.mesh("sea", listOf(MeshBuilder().apply { ring(0.0, SEA_RADIUS, SEA_LEVEL, 48) }.build() to m[SEA])))
        val beach = MeshBuilder().apply {
            cylinder(IslandLayout.BEACH_RADIUS + 1, -0.65, -0.05, 64, topRadius = IslandLayout.BEACH_RADIUS)
        }
        glb.node("beach", glb.mesh("beach", listOf(beach.build() to m[BEACH])))
        val island = MeshBuilder().apply {
            cylinder(IslandLayout.ISLAND_RADIUS + 0.5, -0.6, 0.0, 64, topRadius = IslandLayout.ISLAND_RADIUS)
        }
        glb.node("island", glb.mesh("island", listOf(island.build() to m[GRASS]) + grassPatches(random, m)))
        glb.node("paths", glb.mesh("paths", paths(m)))
        glb.node("fountain", glb.mesh("fountain", fountain(m)))

        for (stand in stands) {
            val roof = m[Glow.awning(roofColors.getValue(stand.animal))]
            val stripe = m[stripeColors[stand.animal] ?: roofColors.getValue(stand.animal)]
            val parts = stall(m, roof, stripe).toMutableList()
            val animal = stand.animal
            val decor = StandDecor.build(animal)
            if (decor != null) parts += decor.parts.build(m::get, pictures, litPictures)
            if (animal == Animal.SQUIRREL || animal in cubePetAnimals) parts += step(m)
            val standNode = glb.node(
                "stand-${animal.id}",
                glb.mesh("stand-${animal.id}", parts),
                translation = Vec3.onGround(stand.position),
                yaw = stand.rotationY,
            )
            // Every simple figure is a node of its own: it nods while its stand is closed (ClosedStand).
            if (animal in placeholderAnimals) {
                glb.node(placeholderNode(animal), glb.mesh(placeholderNode(animal), placeholder(animal, m)), Affine.IDENTITY, standNode)
            }
            val moving = buildList {
                if (animal == Animal.SQUIRREL) {
                    addAll(Squirrel.nodes(Affine.translation(0.0, SQUIRREL_FEET, StandGeometry.ANIMAL_Z)))
                    motions += Squirrel.SquirrelMotion()
                }
                if (decor != null) {
                    addAll(decor.movers)
                    motions += decor.motion
                }
                // The cover, cord, lock and Z letters of a closed stand (challenge mode), hidden while it is open.
                addAll(ClosedStand.nodes(stand))
            }
            val indices = HashMap<String, Int>()
            for (node in moving) {
                val parent = node.parent?.let(indices::getValue) ?: standNode
                indices[node.name] =
                    glb.node(node.name, glb.mesh(node.name, node.parts.build(m::get, pictures, litPictures)), node.rest, parent)
            }
        }

        // The sparks of the fireworks for a stand that opens: one shared ball mesh per colour, hidden at first.
        Fireworks.PALETTE.indices.forEach { c ->
            val nodes = Fireworks.nodes().filter { it.name.startsWith("spark-$c-") }
            val ball = glb.mesh("spark-$c", nodes.first().parts.build(m::get, pictures))
            for (node in nodes) glb.node(node.name, ball, node.rest)
        }

        val bench = glb.mesh("bench", bench(m))
        furniture.benches.forEachIndexed { i, frame -> glb.node("bench$i", bench, Vec3.onGround(frame.position), frame.rotationY) }
        furniture.flowerBeds.forEachIndexed { i, frame ->
            glb.node("flowerBed$i", glb.mesh("flowerBed$i", flowerBed(random, m)), Vec3.onGround(frame.position), frame.rotationY)
        }
        furniture.signposts.forEachIndexed { i, post ->
            glb.node("signpost$i", glb.mesh("signpost$i", signpost(post, m)), Vec3.onGround(post.frame.position), post.frame.rotationY)
        }
        glb.node("arch", glb.mesh("arch", arch(m)), Vec3.onGround(furniture.arch.position), furniture.arch.rotationY)
        val lamp = glb.mesh("lampPost", lampPost(m))
        furniture.lampPosts.forEachIndexed { i, post -> glb.node("lampPost$i", lamp, Vec3.onGround(post.position, post.y)) }
        val jettyStart = IslandLayout.compass(IslandLayout.JETTY_ANGLE, IslandLayout.JETTY_START)
        glb.node(
            "jetty",
            glb.mesh("jetty", jetty(m)),
            Vec3.onGround(jettyStart, IslandLayout.JETTY_HEIGHT),
            atan2(-jettyStart.x, -jettyStart.z),
        )
        return Built(glb.build(), motions)
    }

    /** Like on the web, the squirrel sits at the animal height 0.5 (its stump reaches down onto the step). */
    private const val SQUIRREL_FEET = 0.5

    /** Height of the step behind the counter that the squirrel and the newer Cube Pets stand on (web: 0.35). */
    const val STEP_HEIGHT = 0.35

    private fun step(m: Materials): List<Pair<MeshData, Int>> {
        val step = MeshBuilder().apply {
            val z = StandGeometry.ANIMAL_Z
            box(Vec3(-0.8, 0.0, z - 0.55), Vec3(0.8, STEP_HEIGHT, z + 0.55))
        }
        return listOf(step.build() to m[DARK_WOOD])
    }

    /** Lighter patches on the grass (web `createGrassPatches`): flat heptagons, squashed and turned. */
    private fun grassPatches(random: () -> Double, m: Materials): List<Pair<MeshData, Int>> {
        val builders = GRASS_PATCHES.map { MeshBuilder() }
        for (i in 0 until 40) {
            val angle = random() * PI * 2
            val distance = random() * (IslandLayout.ISLAND_RADIUS - 1.5)
            val y = 0.005 + i * 0.0003
            val radius = 0.8 + random() * 1.6
            val builder = builders[if (random() < 0.6) 0 else 1]
            val turn = random() * PI
            val squash = 0.6 + random() * 0.4
            val cx = cos(angle) * distance
            val cz = sin(angle) * distance
            // A circle in the xy plane, squashed along y, turned in its plane, then laid flat (y becomes -z).
            builder.polygon(
                List(7) { k ->
                    val a = 2 * PI * k / 7
                    val u = cos(a) * radius
                    val v = sin(a) * radius * squash
                    val ru = u * cos(turn) - v * sin(turn)
                    val rv = u * sin(turn) + v * cos(turn)
                    Vec3(cx + ru, y, cz - rv)
                },
            )
        }
        return builders.mapIndexed { i, b -> b.build() to m[GRASS_PATCHES[i]] }
    }

    /** Both round paths, the straight paths (spokes, avenues, branches, boulevard) and the paved plaza. */
    private fun paths(m: Materials): List<Pair<MeshData, Int>> {
        val top = MeshBuilder()
        val edge = MeshBuilder()
        val w = IslandLayout.PATH_WIDTH / 2
        for (radius in listOf(IslandLayout.LOOP_RADIUS, IslandLayout.OUTER_LOOP_RADIUS)) {
            top.ring(radius - w, radius + w, PATH_Y, 160)
            edge.ring(radius - w - 0.15, radius + w + 0.15, PATH_EDGE_Y, 160)
        }
        val graph = createPathGraph()
        for (e in graph.edges) {
            if (e.kind == EdgeKind.RING || e.kind == EdgeKind.LOOP || e.kind == EdgeKind.OUTER_LOOP) continue
            val a = graph.nodes[e.a]
            val b = graph.nodes[e.b]
            top.strip(a.x, a.z, b.x, b.z, IslandLayout.PATH_WIDTH, PATH_Y)
            edge.strip(a.x, a.z, b.x, b.z, IslandLayout.PATH_WIDTH + 0.3, PATH_EDGE_Y)
            for (end in listOf(a, b)) {
                top.disc(end.x, end.z, w, PATH_Y, 14)
                edge.disc(end.x, end.z, w + 0.15, PATH_EDGE_Y, 14)
            }
        }
        val plaza = MeshBuilder().apply { ring(0.0, IslandLayout.PLAZA_RADIUS, PLAZA_Y, 48) }
        edge.ring(IslandLayout.PLAZA_RADIUS, IslandLayout.PLAZA_RADIUS + 0.22, PLAZA_Y, 48)
        val tiles = TILES.map { MeshBuilder() }
        for (i in 0 until 24) {
            val angle = i * 15 + 7.5
            val c = IslandLayout.compass(angle, 2.95)
            val turn = angle * PI / 180
            val corners = listOf(-1.0 to -1.0, 1.0 to -1.0, 1.0 to 1.0, -1.0 to 1.0).map { (dx, dz) ->
                val x = dx * 0.16
                val z = dz * 0.16
                Vec3(c.x + x * cos(turn) + z * sin(turn), PLAZA_Y + 0.004, c.z - x * sin(turn) + z * cos(turn))
            }
            tiles[i % TILES.size].polygon(corners)
        }
        return listOf(top.build() to m[PATH], edge.build() to m[PATH_EDGE], plaza.build() to m[PLAZA]) +
            tiles.mapIndexed { i, t -> t.build() to m[TILES[i]] }
    }

    private fun fountain(m: Materials): List<Pair<MeshData, Int>> {
        val r = IslandLayout.FOUNTAIN_RADIUS
        val stone = MeshBuilder().apply {
            cylinder(r + 0.1, 0.0, 0.5, 24, topRadius = r)
            cylinder(0.28, 0.4, 1.4, 10, topRadius = 0.18)
            cylinder(0.26, 1.3, 1.54, 16, topRadius = 0.62)
            cylinder(0.12, 1.5, 1.8, 8, topRadius = 0.07)
        }.build()
        val water = MeshBuilder().apply {
            disc(0.0, 0.0, r - 0.12, 0.51, 24)
            disc(0.0, 0.0, 0.55, 1.55, 16)
        }.build()
        val ball = MeshBuilder().apply { sphere(Vec3(0.0, 1.86, 0.0), 0.13, 8, 5) }.build()
        return listOf(stone to m[STONE], water to m[WATER], ball to m[YELLOW])
    }

    /** Counter, posts and roof of a stand in its own frame (+z towards the plaza). */
    private fun stall(m: Materials, roof: Int, stripe: Int): List<Pair<MeshData, Int>> = with(StandGeometry) {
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
        }.build()
        // A coloured band on the counter's front, in the stripe colour where the stand has one.
        val band = MeshBuilder().apply { box(Vec3(-cw - 0.01, 0.55, cd), Vec3(cw + 0.01, 0.85, cd + 0.02)) }.build()
        return listOf(counter to m[WOOD], posts to m[DARK_WOOD], roofMesh to roof, band to stripe)
    }

    /** A simple figure for an animal without a model yet, behind the counter and facing the plaza. */
    private fun placeholder(animal: Animal, m: Materials): List<Pair<MeshData, Int>> = when (animal) {
        Animal.ELEPHANT, Animal.FROG, Animal.PARROT, Animal.BEAVER, Animal.PENGUIN, Animal.DOG ->
            spherePlaceholder(animal, m)
        else -> blockPlaceholder(animal, m)
    }

    /**
     * Two stacked spheres with eyes, like the web's first placeholders: the frog, and the stand-in for the elephant,
     * the parrot, the beaver, the penguin and the dog until their Cube Pets model has loaded.
     */
    private fun spherePlaceholder(animal: Animal, m: Materials): List<Pair<MeshData, Int>> {
        val z = StandGeometry.ANIMAL_Z
        val color = when (animal) {
            Animal.ELEPHANT -> 0x9aa5b4
            Animal.FROG -> 0x4fae45
            Animal.BEAVER -> 0x8b5a2b
            Animal.PENGUIN -> 0x27344d
            Animal.DOG -> 0xd9a25c
            else -> 0xe2362b
        }
        // Raised so the head looks over the counter.
        val bodyY = 1.05
        val headY = 1.85
        val headRadius = 0.42
        val body = MeshBuilder().apply {
            cylinder(0.12, 0.0, bodyY - 0.4, 8, cz = z)
            sphere(Vec3(0.0, bodyY, z), 0.55, 12, 8)
            sphere(Vec3(0.0, headY, z + 0.05), headRadius, 12, 8)
        }
        val accent = MeshBuilder()
        val accentColor = when (animal) {
            Animal.ELEPHANT -> {
                // Ears and a trunk.
                for (side in listOf(-1.0, 1.0)) body.sphere(Vec3(side * 0.42, headY, z - 0.05), 0.3, 10, 6)
                body.cylinder(0.1, headY - 0.75, headY - 0.1, 8, cz = z + 0.45, topRadius = 0.13)
                0xe8a0b4
            }
            Animal.PARROT -> {
                accent.cylinder(0.12, headY - 0.18, headY + 0.02, 6, cz = z + 0.5, topRadius = 0.02)
                0xffc93c
            }
            Animal.PENGUIN -> {
                // An orange beak.
                accent.cylinder(0.1, headY - 0.12, headY + 0.02, 6, cz = z + 0.5, topRadius = 0.02)
                0xf59a23
            }
            Animal.BEAVER, Animal.DOG -> {
                // Two ears on top of the head.
                for (side in listOf(-1.0, 1.0)) accent.sphere(Vec3(side * 0.26, headY + 0.36, z + 0.05), 0.13, 8, 6)
                if (animal == Animal.BEAVER) 0x6b4423 else 0x8a5a33
            }
            else -> 0xf47fb0
        }
        val eyes = MeshBuilder()
        val pupils = MeshBuilder()
        val eyeY = if (animal == Animal.FROG) headY + 0.32 else headY + 0.1
        val eyeZ = if (animal == Animal.FROG) z + 0.18 else z + 0.05 + headRadius * 0.85
        for (side in listOf(-1.0, 1.0)) {
            val x = side * 0.17
            eyes.sphere(Vec3(x, eyeY, eyeZ), 0.12, 10, 6)
            pupils.sphere(Vec3(x, eyeY, eyeZ + 0.08), 0.065, 8, 5)
        }
        return listOf(body.build() to m[color], accent.build() to m[accentColor], eyes.build() to m[WHITE], pupils.build() to m[BLACK])
    }

    /** Owl, octopus, chameleon and rooster: figures made of boxes and prisms. */
    private fun blockPlaceholder(animal: Animal, m: Materials): List<Pair<MeshData, Int>> {
        val z = StandGeometry.ANIMAL_Z
        val (body, head, accent) = when (animal) {
            Animal.OWL -> Triple(0x8d6e4f, 0xe6cfa8, 0xf29b30)
            Animal.OCTOPUS -> Triple(0xb06cd8, 0xc98be6, 0xb06cd8)
            Animal.CHAMELEON -> Triple(0x5fc24a, 0x7ad65f, 0xe85d9a)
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
                    bodyMesh.cylinder(0.12, 0.0, 0.5, 6, cx = cos(a) * 0.45, cz = z + sin(a) * 0.45)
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

    private fun bench(m: Materials): List<Pair<MeshData, Int>> {
        val wood = MeshBuilder().apply {
            box(Vec3(-0.65, 0.4, -0.21), Vec3(0.65, 0.48, 0.21))
            box(Vec3(-0.65, 0.59, -0.23), Vec3(0.65, 0.89, -0.17))
        }.build()
        val legs = MeshBuilder().apply {
            for (x in listOf(-0.55, 0.55)) {
                box(Vec3(x - 0.035, 0.0, -0.19), Vec3(x + 0.035, 0.44, 0.19))
                box(Vec3(x - 0.035, 0.46, -0.23), Vec3(x + 0.035, 0.86, -0.17))
            }
        }.build()
        return listOf(wood to m[WOOD], legs to m[METAL])
    }

    /** A round stone bed with 14 flowers, drawing [random] like the web's `flowerBed`. */
    private fun flowerBed(random: () -> Double, m: Materials): List<Pair<MeshData, Int>> {
        val stone = MeshBuilder().apply { cylinder(1.2, 0.0, 0.26, 16, topRadius = 1.15) }.build()
        val soil = MeshBuilder().apply { cylinder(1.02, 0.0, 0.28, 16) }.build()
        val leaves = MeshBuilder()
        val blossoms = BED_FLOWERS.map { MeshBuilder() }
        for (i in 0 until 14) {
            val angle = random() * PI * 2
            val distance = 0.2 + random() * 0.7
            val x = cos(angle) * distance
            val z = sin(angle) * distance
            leaves.sphere(Vec3(x, 0.34, z), 0.16, 5, 3)
            blossoms[i % BED_FLOWERS.size].sphere(Vec3(x, 0.5 + random() * 0.08, z), 0.09, 5, 3)
        }
        return listOf(stone to m[STONE], soil to m[SOIL], leaves.build() to m[LEAF]) +
            blossoms.mapIndexed { i, b -> b.build() to m[BED_FLOWERS[i]] }
    }

    /** A signpost: a post with arrow boards that carry a square in each shown stand's roof colour. */
    private fun signpost(post: Signpost, m: Materials): List<Pair<MeshData, Int>> {
        val pole = MeshBuilder().apply { cylinder(0.07, 0.0, 2.2, 6) }.build()
        val cap = MeshBuilder().apply { cylinder(0.12, 2.2, 2.36, 6, topRadius = 0.0) }.build()
        val boards = MeshBuilder()
        val pictures = mutableListOf<Pair<MeshData, Int>>()
        for (board in post.boards) {
            val side = board.side.toDouble()
            val length = 1.25
            val tip = 0.24
            val h = 0.2
            val outline = listOf(0.0 to -h, length - tip to -h, length to 0.0, length - tip to h, 0.0 to h)
                .map { (x, y) -> side * x + side * 0.06 to board.y + y }
            boards.extrude(if (side < 0) outline.reversed() else outline, -0.03, 0.03)
            board.stands.forEachIndexed { i, animal ->
                val x = side * (0.36 + i * 0.4)
                val picture = MeshBuilder().apply { box(Vec3(x - 0.15, board.y - 0.15, -0.045), Vec3(x + 0.15, board.y + 0.15, 0.045)) }
                pictures += picture.build() to m[roofColors.getValue(animal)]
            }
        }
        return listOf(pole to m[DARK_WOOD], cap to m[RED], boards.build() to m[WOOD]) + pictures
    }

    /** The welcome arch by the jetty: striped pillars, a beam and a sign. */
    private fun arch(m: Materials): List<Pair<MeshData, Int>> {
        val red = MeshBuilder()
        val white = MeshBuilder()
        val blue = MeshBuilder()
        val flags = MeshBuilder()
        val rods = MeshBuilder()
        for (side in listOf(-1.0, 1.0)) {
            val x = side * 1.45
            for (i in 0 until 6) (if (i % 2 == 1) white else red).cylinder(0.14, i * 0.55, (i + 1) * 0.55, 10, cx = x)
            blue.cylinder(0.22, 3.3, 3.7, 10, cx = x, topRadius = 0.0)
            rods.cylinder(0.02, 3.65, 4.15, 4, cx = x)
            flags.box(Vec3(x - 0.02, 3.91, 0.0), Vec3(x + 0.02, 4.13, 0.36))
        }
        val beam = MeshBuilder().apply {
            box(Vec3(-1.6, 3.11, -0.1), Vec3(1.6, 3.29, 0.1))
            box(Vec3(-1.45, 3.33, -0.05), Vec3(1.45, 3.91, 0.05))
        }.build()
        val sign = MeshBuilder().apply { box(Vec3(-1.4, 3.39, -0.065), Vec3(1.4, 3.85, 0.065)) }.build()
        return listOf(
            red.build() to m[RED],
            white.build() to m[WHITE],
            blue.build() to m[BLUE],
            flags.build() to m[YELLOW],
            rods.build() to m[METAL],
            beam to m[DARK_WOOD],
            sign to m[SIGN],
        )
    }

    /** A small lamp post with a lantern (web `lamps.js`, scale 0.85). */
    private fun lampPost(m: Materials): List<Pair<MeshData, Int>> {
        val s = 0.85
        val wood = MeshBuilder().apply {
            cylinder(0.2 * s, 0.0, 0.14 * s, 6, topRadius = 0.16 * s)
            cylinder(0.08 * s, 0.045 * s, 1.395 * s, 6, topRadius = 0.07 * s)
        }.build()
        val metal = MeshBuilder().apply {
            cylinder(0.13 * s, 1.395 * s, 1.445 * s, 6, topRadius = 0.15 * s)
            cylinder(0.22 * s, 1.76 * s, 1.96 * s, 6, topRadius = 0.0)
            sphere(Vec3(0.0, 1.98 * s, 0.0), 0.05 * s, 6, 4)
        }.build()
        val glass = MeshBuilder().apply { cylinder(0.12 * s, 1.47 * s, 1.77 * s, 6, topRadius = 0.14 * s) }.build()
        return listOf(wood to m[DARK_WOOD], metal to m[METAL], glass to m[Glow.lamp(LAMP_GLASS)])
    }

    /** The wooden jetty in its own frame: planks along −z, posts into the water. */
    private fun jetty(m: Materials): List<Pair<MeshData, Int>> {
        val planks = MeshBuilder()
        val lightPlanks = MeshBuilder()
        val w = IslandLayout.JETTY_WIDTH / 2
        for (i in 0 until IslandLayout.JETTY_PLANKS) {
            val z = -i * IslandLayout.JETTY_PLANK_GAP
            (if (i % 3 == 0) lightPlanks else planks).box(Vec3(-w, 0.01, z - 0.19), Vec3(w, 0.09, z + 0.19))
        }
        val posts = MeshBuilder()
        for (i in 0 until 4) {
            for (side in listOf(-1.0, 1.0)) posts.cylinder(0.09, -0.85, 0.35, 6, cx = side * 0.72, cz = -i * 2.0)
        }
        return listOf(planks.build() to m[WOOD], lightPlanks.build() to m[WOOD_LIGHT], posts.build() to m[DARK_WOOD])
    }

    /** One material per colour. */
    private class Materials(private val glb: GlbBuilder) {
        private val byColor = HashMap<Int, Int>()

        /** [srgb] may be marked by [Glow]: then it gets a material of its own that can glow. */
        operator fun get(srgb: Int): Int = byColor.getOrPut(srgb) {
            val color = Glow.colorOf(srgb)
            val roughness = when {
                srgb and Glow.LAMP != 0 -> 0.4
                color == WATER || color == SEA -> 0.35
                else -> 0.9
            }
            glb.material(Glow.materialName(srgb), color, roughness = roughness, emissive = color != srgb)
        }
    }
}
