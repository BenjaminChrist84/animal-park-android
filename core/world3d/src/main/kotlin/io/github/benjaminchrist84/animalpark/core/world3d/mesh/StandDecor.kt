package io.github.benjaminchrist84.animalpark.core.world3d.mesh

import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.world3d.math.StandGeometry
import io.github.benjaminchrist84.animalpark.core.world3d.math.Vec3
import java.time.LocalTime
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The decoration of every stand: the squirrel's, the beaver's, the penguin's and the dog's ported from the web's
 * `src/world/standDecor/{squirrel,beaver,penguin,dog}.js`, the older stands' from `standDecor.js` ([OlderStandDecor]),
 * all with the shared helpers of `standDecor.js` (sign on the roof, pictures on the counter front, bunting, fairy
 * lights, a lantern).
 *
 * Coordinates are the web's stand space (front = +z), moved by [WEB_TO_STAND] onto the Android stand, whose counter
 * stands 0.6 further back. Differences from the web:
 * - The Android stand has a pyramid roof instead of the striped awning, so the sign (and the rooster's clock) sits on
 *   the roof's front edge without posts, the fairy lights hang under it and the bunting starts at the sign's top
 *   corners.
 * - Bunting and fairy lights hang still (no swaying); the lanterns and fairy lights glow at night without halos.
 * - Puzzle pieces are boxes with round tabs (no holes), extruded outlines are simpler, rounded boxes are boxes.
 * - The moving parts (falling leaves, hovering puzzle piece, jumping fish, bouncing ball, flying bees, floating
 *   notes, waving flags, the clock hands and the weather vane) move like on the web.
 */
object StandDecor {
    /** Animals whose stand is decorated: all of them. */
    val decorated: Set<Animal> = Animal.entries.toSet()

    /** The web's stand space on the Android stand: the counter stands at z 0 instead of 0.6. */
    val WEB_TO_STAND: Affine = Affine.translation(0.0, 0.0, -0.6)

    internal const val COUNTER_TOP = StandGeometry.COUNTER_HEIGHT
    internal const val COUNTER_FRONT = 1.035
    internal const val WOOD = 0xc08850
    internal const val WOOD_DARK = 0x8a5a33
    private const val METAL = 0x3d4a5c

    /** The decoration: still parts in the stand's mesh, and moving parts as nodes of their own. */
    class Decor(val parts: Parts, val movers: List<MovingNode>, val motion: Motion)

    /** Builds [animal]'s decoration; [now] is the time of day the rooster's clocks show. */
    fun build(animal: Animal, now: () -> LocalTime = LocalTime::now): Decor? {
        if (animal !in decorated) return null
        val parts = Parts()
        val movers = mutableListOf<Mover>()
        parts.group(v(0.0, 0.0, -0.6)) {
            when (animal) {
                Animal.SQUIRREL -> squirrel(movers)
                Animal.BEAVER -> beaver(movers)
                Animal.PENGUIN -> penguin(movers)
                Animal.DOG -> dog(movers)
                else -> with(OlderStandDecor) { decorate(animal, movers, now) }
            }
        }
        val prefix = "decor-${animal.id}"
        val nodes = movers.mapIndexed { i, mover -> MovingNode("$prefix-$i", null, WEB_TO_STAND * mover.move(0.0), mover.parts) }
        val motion = object : Motion {
            override fun update(time: Double, set: (name: String, local: Affine) -> Unit) {
                movers.forEachIndexed { i, mover -> set("$prefix-$i", WEB_TO_STAND * mover.move(time)) }
            }
        }
        return Decor(parts, nodes, motion)
    }

    /** A moving part: its shapes around its own origin and where it is (web stand space) at a time. */
    internal class Mover(val parts: Parts, val move: (Double) -> Affine)

    // --- Shared pieces (standDecor.js) ---------------------------------------------------------------------------

    /** The sign, on the front edge of the Android roof (the web hangs it on the awning's back). */
    internal fun Parts.signOnRoof(region: DecorAtlas.Region) {
        box(WOOD_DARK, 1.72, 0.86, 0.08, v(0.0, SIGN_Y, SIGN_Z))
        picture(region, 1.62, 0.81, v(0.0, SIGN_Y, SIGN_Z + 0.045))
    }

    /** The middle of the sign on the roof, in web stand space; its top edge is 0.43 higher. */
    internal const val SIGN_Y = 3.76
    internal const val SIGN_Z = StandGeometry.ROOF_FRONT + 0.06 + 0.6

    internal fun Parts.counterPictures(regions: List<DecorAtlas.Region>, size: Double, gap: Double, start: Double) =
        regions.forEachIndexed { i, region -> picture(region, size, size, v(start + i * gap, 0.54, COUNTER_FRONT)) }

    /** A small hanging lantern under the roof's front edge, on the left (or with [side] 1 on the right). */
    internal fun Parts.hangingLantern(side: Double = -1.0) {
        val x = side * 1.38
        val y = StandGeometry.ROOF_BOTTOM - 0.16
        val z = 0.75
        rod(0x3d3d46, 0.012, 0.16, v(x, y + 0.08, z))
        box(METAL, 0.2, 0.04, 0.2, v(x, y - 0.02, z))
        box(Glow.lamp(0xfff1c8), 0.15, 0.2, 0.15, v(x, y - 0.14, z))
        box(METAL, 0.18, 0.03, 0.18, v(x, y - 0.255, z))
    }

    /** Fairy lights along the roof's front edge, sagging in two scallops; the bulbs in [colors]. */
    internal fun Parts.fairyLights(colors: List<Int>) {
        val from = -1.32
        val to = 1.32
        val y = StandGeometry.ROOF_BOTTOM - 0.06
        val z = 0.84
        val sag = 0.13
        fun at(t: Double) = v(from + (to - from) * t, y - sag * abs(sin(PI * 2 * t)), z)
        for (i in 0 until 40) wire(0x2e4a2e, at(i / 40.0), at((i + 1) / 40.0), 0.016)
        for (i in 0 until 17) {
            val t = (i + 0.5) / 17
            sphere(Glow.bulb(colors[i % colors.size]), 0.04, at(t) + v(0.0, -0.05, 0.0), scale = v(1.0, 1.35, 1.0), segments = 6, rings = 4)
        }
    }

    /** A thin flat strip from [a] to [b], facing the front, seen from both sides. */
    internal fun Parts.wire(color: Int, a: Vec3, b: Vec3, width: Double) {
        val up = v(0.0, width / 2, 0.0)
        flatTriangle(color, a - up, b - up, b + up)
        flatTriangle(color, a - up, b + up, a + up)
    }

    /** A string of pennants from [start] to [end] (web `bunting`, without the swaying). */
    private fun Parts.bunting(start: Vec3, end: Vec3, colors: List<Int>) {
        val direction = end - start
        val length = direction.length
        val xAxis = direction.normalized()
        val zAxis = (xAxis cross v(0.0, 1.0, 0.0)).normalized()
        val yAxis = zAxis cross xAxis
        fun sag(t: Double) = -0.22 * 4 * t * (1 - t)
        fun point(along: Double, down: Double) = start + xAxis * along + yAxis * down
        val count = max(4, (length / 0.24).roundToInt())
        for (i in 0 until count) {
            val t0 = (i + 0.12) / count
            val t1 = (i + 0.88) / count
            val tm = (i + 0.5) / count
            flatTriangle(
                colors[i % colors.size],
                point(t0 * length, sag(t0)),
                point(tm * length, sag(tm) - 0.24),
                point(t1 * length, sag(t1)),
            )
        }
        for (i in 0 until 20) {
            wire(
                0xf4ecd8,
                point(i / 20.0 * length, sag(i / 20.0)),
                point((i + 1) / 20.0 * length, sag((i + 1) / 20.0)),
                0.02,
            )
        }
    }

    /**
     * Two strings of bunting from the sign's top corners (or from [top], mirrored for the left string) down to poles
     * left and right of the stand.
     */
    internal fun Parts.buntingPair(colors: List<Int>, poleColor: Int, top: Vec3 = v(0.82, SIGN_Y + 0.4, SIGN_Z + 0.05)) {
        for (side in listOf(-1.0, 1.0)) {
            val pole = v(side * 2.05, 2.35, 1.15)
            rod(poleColor, 0.045, 2.35, v(pole.x, 1.175, pole.z))
            ball(0xffd23f, 0.08, v(pole.x, 2.4, pole.z))
            bunting(v(side * top.x, top.y, top.z), pole, if (side < 0) colors else colors.reversed())
        }
    }

    internal fun Parts.flowerPot(x: Double, z: Double, flowerColors: List<Int>) {
        cylinder(0xc8643c, 0.2, 0.15, 0.3, 8, v(x, 0.15, z))
        cylinder(0xd97a4e, 0.22, 0.22, 0.06, 8, v(x, 0.3, z))
        ball(0x4fae45, 0.22, v(x, 0.42, z), detail = 0)
        flowerColors.forEachIndexed { i, color ->
            val angle = i.toDouble() / flowerColors.size * PI * 2
            ball(color, 0.06, v(x + cos(angle) * 0.14, 0.55 + (i % 2) * 0.05, z + sin(angle) * 0.14))
        }
    }

    // --- Squirrel: sorting --------------------------------------------------------------------------------------

    private val LEAF_COLORS = listOf(0xe2622b, 0xf2a623, 0xc8442a, 0xd98a2b, 0xb8662e)

    private fun Parts.basket(x: Double, y: Double, z: Double, radius: Double, height: Double) {
        cylinder(0xc98a4b, radius, radius * 0.78, height, 12, v(x, y + height / 2, z))
        torus(0x8a4f22, radius, radius * 0.12, 5, 14, v(x, y + height, z), rotation = v(PI / 2, 0.0, 0.0))
        for (t in listOf(0.3, 0.65)) {
            torus(0xa86b35, radius * (0.78 + 0.22 * t) + 0.004, 0.008, 3, 14, v(x, y + height * t, z), rotation = v(PI / 2, 0.0, 0.0))
        }
    }

    private fun Parts.acorn(x: Double, y: Double, z: Double, size: Double, tilt: Double = 0.0) = group(v(x, y, z), v(0.0, 0.0, tilt)) {
        sphere(0xc98a4b, size, v(0.0, size, 0.0), scale = v(1.0, 1.2, 1.0), segments = 8, rings = 6)
        dome(0x7a4a24, size * 1.08, v(0.0, size * 1.45, 0.0), segments = 8, rings = 3)
        cylinder(0x5c3a1c, size * 0.15, size * 0.15, size * 0.6, 4, v(0.0, size * 2.4, 0.0))
    }

    private fun Parts.apple(x: Double, y: Double, z: Double, color: Int = 0xe2362b) {
        ball(color, 0.055, v(x, y + 0.05, z))
        cylinder(0x5c3a1c, 0.006, 0.006, 0.04, 4, v(x, y + 0.11, z))
    }

    private fun Parts.leaf(x: Double, y: Double, z: Double, color: Int, turn: Double) =
        ball(color, 0.09, v(x, y + 0.012, z), scale = v(1.4, 0.12, 0.8), rotation = v(0.0, turn, 0.0), detail = 0)

    private fun Parts.mushroom(x: Double, z: Double, size: Double) {
        cylinder(0xfff4e0, size * 0.35, size * 0.45, size, 6, v(x, size / 2, z))
        dome(0xd63a3a, size * 0.8, v(x, size * 0.95, z))
        for ((dx, dz) in listOf(0.3 to 0.2, -0.35 to 0.1, 0.0 to -0.4, 0.05 to 0.42)) {
            ball(Parts.WHITE, size * 0.12, v(x + dx * size, size * 1.5 - abs(dx + dz) * size * 0.2, z + dz * size))
        }
    }

    /** A leaf that drifts down in front of the stand again and again, twirling. */
    private fun fallingLeaf(x: Double, z: Double, color: Int, phase: Double): Mover {
        val parts = Parts().apply { ball(color, 0.08, Affine.ZERO, scale = v(1.4, 0.15, 0.8), detail = 0) }
        val period = 9.0
        return Mover(parts) { time ->
            val t = ((time + phase) % period) / period
            if (t >= 0.97) {
                HIDDEN
            } else {
                Affine.compose(
                    v(x + sin(time * 1.7 + phase) * 0.18, 2.3 - t * 2.25, z),
                    v(sin(time * 2.1 + phase) * 0.6, time * 0.8, cos(time * 1.9 + phase) * 0.5),
                )
            }
        }
    }

    private fun Parts.squirrel(movers: MutableList<Mover>) {
        signOnRoof(DecorAtlas.squirrelSign)
        counterPictures(DecorAtlas.squirrelTiles, 0.4, 0.5, -0.75)

        // On the counter: a basket of apples, a basket of acorns, and three acorns from small to big.
        basket(-0.95, COUNTER_TOP, 0.62, 0.17, 0.14)
        for ((dx, dz, color) in listOf(
            Triple(-0.06, -0.04, 0xe2362b),
            Triple(0.06, 0.02, 0xe2362b),
            Triple(-0.01, 0.07, 0x8dcf3a),
            Triple(0.02, -0.08, 0xf7c531),
        )) {
            apple(-0.95 + dx, COUNTER_TOP + 0.1, 0.62 + dz, color)
        }
        basket(0.95, COUNTER_TOP, 0.62, 0.17, 0.14)
        for ((dx, dz, tilt) in listOf(
            Triple(-0.07, -0.03, 0.3),
            Triple(0.06, 0.03, -0.4),
            Triple(0.0, 0.08, 0.1),
            Triple(0.02, -0.08, -0.2),
            Triple(-0.06, 0.07, 0.5),
        )) {
            acorn(0.95 + dx, COUNTER_TOP + 0.1, 0.62 + dz, 0.035, tilt)
        }
        listOf(0.028, 0.042, 0.058).forEachIndexed { i, size -> acorn(-0.22 + i * 0.2, COUNTER_TOP, 0.74, size) }
        leaf(0.45, COUNTER_TOP, 0.82, 0xe2622b, 0.6)
        leaf(-0.55, COUNTER_TOP, 0.85, 0xf2a623, 2.1)

        // On the left: a big basket full of acorns, and a heap of autumn leaves.
        basket(-2.05, 0.0, 0.35, 0.34, 0.36)
        cylinder(0x7a4a24, 0.31, 0.31, 0.02, 12, v(-2.05, 0.34, 0.35))
        for (i in 0 until 9) {
            val angle = i * 2.4
            val r = 0.08 + (i % 3) * 0.08
            acorn(-2.05 + cos(angle) * r, 0.33, 0.35 + sin(angle) * r, 0.05, (if (i % 2 == 1) 1 else -1) * 0.3)
        }
        for (i in 0 until 14) {
            val angle = i * 2.1
            val r = 0.1 + (i % 4) * 0.12
            leaf(-1.75 + cos(angle) * r, (i % 3) * 0.02, 1.0 + sin(angle) * r * 0.7, LEAF_COLORS[i % LEAF_COLORS.size], angle)
        }

        // On the right: three baskets in a row, sorted: apples, acorns and pine cones.
        for ((x, z, kind) in listOf(Triple(1.75, 0.15, 0), Triple(2.2, 0.45, 1), Triple(1.85, 0.75, 2))) {
            basket(x, 0.0, z, 0.2, 0.2)
            for ((dx, dz) in listOf(-0.07 to -0.04, 0.07 to 0.02, 0.0 to 0.08, 0.01 to -0.08)) {
                when (kind) {
                    0 -> apple(x + dx, 0.15, z + dz)
                    1 -> acorn(x + dx, 0.17, z + dz, 0.04)
                    else -> cone(0x7a4a24, 0.045, 0.12, 6, v(x + dx, 0.24, z + dz), rotation = v(PI, 0.0, 0.0))
                }
            }
        }
        mushroom(1.5, 1.2, 0.16)
        mushroom(1.68, 1.28, 0.11)

        movers += fallingLeaf(-1.6, 1.35, 0xe2622b, 0.0)
        movers += fallingLeaf(1.5, 1.4, 0xf2a623, 4.5)
        movers += fallingLeaf(0.2, 1.5, 0xc8442a, 7.0)
        buntingPair(listOf(0xc8642a, 0xf2a623, 0x8a4f22, 0xe2362b, 0x8dcf3a), 0x8a5a33)
        fairyLights(listOf(0xff9f1c, 0xffd23f, 0xe2362b, 0xf2a623, 0x8dcf6a))
        hangingLantern()
    }

    // --- Beaver: puzzles ------------------------------------------------------------------------------------------

    private val PIECE_COLORS = listOf(0xe74c3c, 0xffd23f, 0x3b82f6, 0x2bb673)

    /**
     * A chunky puzzle piece of [size] standing upright and facing +z; [sides] are top, right, bottom, left with a
     * tab (1), a hole (-1, simplified to a straight edge) or straight (0).
     */
    private fun Parts.puzzlePiece(size: Double, sides: List<Int>, color: Int, thickness: Double = 0.06) {
        box(color, size, size, thickness, Affine.ZERO)
        val tab = size * 0.17
        val directions = listOf(0.0 to 1.0, 1.0 to 0.0, 0.0 to -1.0, -1.0 to 0.0)
        sides.forEachIndexed { i, side ->
            if (side != 1) return@forEachIndexed
            val (dx, dy) = directions[i]
            cylinder(
                color,
                tab,
                tab,
                thickness,
                10,
                v(dx * (size / 2 + tab * 0.7), dy * (size / 2 + tab * 0.7), 0.0),
                rotation = v(PI / 2, 0.0, 0.0),
                bottomCap = true,
            )
        }
    }

    private fun Parts.log(x: Double, y: Double, z: Double, length: Double, radius: Double, rotationY: Double = 0.0) =
        group(v(x, y, z), v(0.0, rotationY, 0.0)) {
            cylinder(0x8a5a33, radius, radius, length, 8, Affine.ZERO, rotation = v(0.0, 0.0, PI / 2))
            for (side in listOf(-1.0, 1.0)) {
                cylinder(
                    0xf1d6a8,
                    radius * 0.98,
                    radius * 0.98,
                    0.012,
                    8,
                    v(side * (length / 2 + 0.004), 0.0, 0.0),
                    rotation = v(
                        0.0,
                        0.0,
                        PI / 2,
                    ),
                    bottomCap = true,
                )
            }
        }

    private fun Parts.gnawedStump(x: Double, z: Double, height: Double, radius: Double) {
        cylinder(0x7a4a24, radius, radius * 1.15, height * 0.55, 9, v(x, height * 0.275, z))
        cylinder(0xd8b27a, radius * 0.35, radius, height * 0.3, 9, v(x, height * 0.7, z))
        cone(0xd8b27a, radius * 0.35, height * 0.18, 9, v(x, height * 0.94, z))
        for (i in 0 until 5) {
            val angle = i * 1.3 + x
            box(
                0xe8c995,
                0.07,
                0.015,
                0.04,
                v(x + cos(angle) * (radius + 0.12), 0.008, z + sin(angle) * (radius + 0.12)),
                rotation = v(
                    0.0,
                    angle * 2,
                    0.0,
                ),
            )
        }
    }

    private fun Parts.beaver(movers: MutableList<Mover>) {
        signOnRoof(DecorAtlas.beaverSign)

        // Four big puzzle pieces on the counter front, fitted into each other.
        val frontSides = listOf(listOf(0, 1, 0, 0), listOf(0, -1, 0, -1), listOf(0, 1, 0, 1), listOf(0, 0, 0, -1))
        val size = 0.42
        frontSides.forEachIndexed { i, sides ->
            group(v((i - 1.5) * size, 0.54, COUNTER_FRONT + 0.03)) { puzzlePiece(size, sides, PIECE_COLORS[i]) }
        }

        // A picture puzzle in a wooden tray on the counter; its last piece hovers over the gap.
        val tray = v(-0.72, COUNTER_TOP, 0.62)
        group(tray, v(0.0, 0.12, 0.0)) {
            box(WOOD_DARK, 0.66, 0.035, 0.5, v(0.0, 0.0175, 0.0))
            picture(DecorAtlas.beaverPuzzle, 0.6, 0.45, v(0.0, 0.037, 0.0), rotation = v(-PI / 2, 0.0, 0.0))
        }
        val gap = Affine.rotationY(0.12).point(v(0.2, 0.06, -0.11)) + tray
        val hovering = Parts().apply { puzzlePiece(0.2, listOf(0, 0, -1, 1), 0x2bb673, 0.03) }
        movers += Mover(hovering) { time ->
            Affine.compose(
                v(gap.x, gap.y + 0.14 + sin(time * 1.7) * 0.04, gap.z),
                v(-0.9 + sin(time * 1.3) * 0.12, 0.12, sin(time * 0.9) * 0.25),
            )
        }

        // Loose pieces on the right of the counter.
        for ((x, z, turn, color) in listOf(listOf(0.6, 0.55, 0.3, 0.0), listOf(0.86, 0.7, -0.5, 1.0), listOf(0.72, 0.86, 1.1, 2.0))) {
            group(v(x, COUNTER_TOP + 0.02, z), v(-PI / 2, 0.0, turn)) {
                puzzlePiece(0.16, listOf(1, -1, 1, 0), PIECE_COLORS[color.toInt()], 0.03)
            }
        }

        // A little dam on the left: a pond held back by a wall of logs and sticks.
        val px = -2.25
        val pz = 0.5
        cylinder(0x9aa3ad, 0.74, 0.78, 0.06, 18, v(px, 0.03, pz))
        cylinder(0x4fb3e8, 0.67, 0.67, 0.04, 18, v(px, 0.05, pz))
        group(v(px + 0.1, 0.0, pz + 0.62), v(0.0, 0.15, 0.0)) {
            for ((x, y, z, length, radius) in listOf(
                listOf(0.0, 0.08, 0.0, 1.1, 0.07),
                listOf(0.05, 0.2, 0.02, 0.95, 0.065),
                listOf(-0.04, 0.31, 0.01, 0.78, 0.06),
            )) {
                log(x, y, z, length, radius)
            }
            for ((x, tilt) in listOf(
                -0.35 to 0.5,
                0.1 to -0.4,
                0.38 to 0.3,
            )) {
                rod(0xb98a55, 0.018, 0.5, v(x, 0.28, 0.08), rotation = v(0.0, 0.0, tilt))
            }
            ball(0x6b4f35, 0.1, v(0.5, 0.1, 0.06), detail = 0)
        }
        // A beaver lodge: a dome of sticks at the back of the pond.
        dome(0x7a5232, 0.42, v(px - 0.12, 0.05, pz - 0.25), scale = v(1.0, 0.8, 1.0), segments = 9, rings = 3)
        for (i in 0 until 7) {
            val angle = i / 7.0 * PI * 2
            rod(
                0x9c6a3a,
                0.015,
                0.45,
                v(px - 0.12 + cos(angle) * 0.25, 0.22, pz - 0.25 + sin(angle) * 0.25),
                rotation = v(
                    sin(angle) * 0.9,
                    0.0,
                    -cos(angle) * 0.9,
                ),
            )
        }
        for ((dx, dz) in listOf(0.25 to 0.15, -0.3 to 0.3)) cylinder(0x5cbf4a, 0.11, 0.11, 0.02, 10, v(px + dx, 0.08, pz + dz))

        // On the right: two gnawed stumps and a stack of logs.
        gnawedStump(1.95, 0.05, 0.55, 0.17)
        gnawedStump(2.45, 0.55, 0.4, 0.13)
        group(v(1.95, 0.0, 1.0), v(0.0, 0.35, 0.0)) {
            for ((x, y, z) in listOf(Triple(0.0, 0.08, -0.09), Triple(0.0, 0.08, 0.09), Triple(0.0, 0.22, 0.0))) log(x, y, z, 0.62, 0.08)
        }

        buntingPair(PIECE_COLORS, 0x8a5a33)
        fairyLights(listOf(0xe74c3c, 0xffd23f, 0x3b82f6, 0x2bb673, 0xff9f1c))
        hangingLantern()
    }

    // --- Penguin: directions ----------------------------------------------------------------------------------------

    private const val ICE = 0xd6f0ff
    private const val ICE_DARK = 0xa9d6f2
    private const val SNOW = 0xfbfdff
    private const val WATER = 0x3f9ad8

    private fun Parts.lyingCard(region: DecorAtlas.Region, x: Double, z: Double, rotationY: Double) =
        group(v(x, COUNTER_TOP, z), v(0.0, rotationY, 0.0)) {
            box(Parts.WHITE, 0.22, 0.012, 0.22, v(0.0, 0.006, 0.0))
            picture(region, 0.22, 0.22, v(0.0, 0.0125, 0.0), rotation = v(-PI / 2, 0.0, 0.0))
        }

    /** A small fish lying along x, head at +x. */
    private fun Parts.fish(color: Int) {
        sphere(color, 0.09, Affine.ZERO, scale = v(1.5, 1.0, 0.6), segments = 10, rings = 8)
        cone(color, 0.07, 0.1, 4, v(-0.16, 0.0, 0.0), rotation = v(0.0, 0.0, PI / 2), scale = v(1.0, 1.0, 0.4))
        for (side in listOf(-1.0, 1.0)) ball(Parts.INK, 0.018, v(0.08, 0.025, side * 0.05))
    }

    private fun Parts.snowman(x: Double, z: Double) {
        sphere(SNOW, 0.36, v(x, 0.3, z), segments = 14, rings = 10)
        sphere(SNOW, 0.27, v(x, 0.78, z), segments = 14, rings = 10)
        sphere(SNOW, 0.2, v(x, 1.15, z), segments = 14, rings = 10)
        for (side in listOf(-1.0, 1.0)) ball(Parts.INK, 0.03, v(x + side * 0.07, 1.2, z + 0.18))
        for (y in listOf(0.88, 0.76, 0.64)) ball(Parts.INK, 0.035, v(x, y, z + 0.26))
        cone(0xf28c28, 0.04, 0.2, 6, v(x, 1.13, z + 0.27), rotation = v(PI / 2, 0.0, 0.0))
        // A blue bobble hat and a red scarf, in the stand's colours.
        cylinder(0x3b8beb, 0.15, 0.19, 0.16, 12, v(x, 1.33, z))
        cylinder(SNOW, 0.2, 0.2, 0.05, 12, v(x, 1.26, z))
        ball(SNOW, 0.06, v(x, 1.44, z))
        torus(0xe2362b, 0.19, 0.045, 6, 14, v(x, 0.98, z), rotation = v(PI / 2, 0.0, 0.0))
        box(0xe2362b, 0.1, 0.24, 0.04, v(x + 0.12, 0.86, z + 0.18))
        // Stick arms, one waving.
        for ((side, tilt) in listOf(-1.0 to 0.9, 1.0 to -0.4)) {
            rod(0x6b4a2e, 0.018, 0.5, v(x + side * 0.42, 0.88 + (if (side > 0) 0.12 else 0.0), z), rotation = v(0.0, 0.0, tilt))
        }
    }

    private fun Parts.iceBlocks(x: Double, z: Double) {
        for (b in listOf(
            listOf(0.0, 0.17, 0.0, 0.36, 0.34, 0.36, 0.0, 0.1),
            listOf(0.4, 0.15, 0.05, 0.32, 0.3, 0.32, 1.0, -0.15),
            listOf(0.18, 0.5, 0.02, 0.3, 0.3, 0.3, 0.0, 0.35),
            listOf(-0.1, 0.12, 0.4, 0.26, 0.24, 0.26, 1.0, 0.5),
        )) {
            box(if (b[6] == 0.0) ICE else ICE_DARK, b[3], b[4], b[5], v(x + b[0], b[1], z + b[2]), rotation = v(0.0, b[7], 0.0))
        }
    }

    /** A signpost with four arrow boards in the direction colours. */
    private fun Parts.directionPost(x: Double, z: Double) {
        rod(WOOD_DARK, 0.05, 1.7, v(x, 0.85, z))
        sphere(0xffd23f, 0.07, v(x, 1.73, z), segments = 8, rings = 6)
        for ((y, turn, color) in listOf(
            Triple(1.52, 0.6, 0x2bb673),
            Triple(1.28, -0.5, 0xff8c42),
            Triple(1.04, 2.3, 0x3b82f6),
            Triple(0.8, -2.6, 0x8e5bd0),
        )) {
            group(v(x, y, z), v(0.0, turn, 0.0)) {
                box(color, 0.5, 0.15, 0.04, v(0.27, 0.0, 0.0))
                cylinder(color, 0.11, 0.11, 0.04, 3, v(0.56, 0.0, 0.0), rotation = v(PI / 2, PI / 2, 0.0), bottomCap = true)
                box(Parts.WHITE, 0.34, 0.035, 0.045, v(0.25, 0.0, 0.0))
            }
        }
    }

    private fun Parts.penguin(movers: MutableList<Mover>) {
        signOnRoof(DecorAtlas.penguinSign)
        counterPictures(
            listOf("left", "up").map(DecorAtlas::penguinArrow) + DecorAtlas.penguinFish +
                listOf("down", "right").map(DecorAtlas::penguinArrow),
            0.36,
            0.48,
            -0.96,
        )

        // A row of arrow cards on the counter, as in the game.
        listOf(Triple("right", -1.15, 0.6), Triple("right", -0.9, 0.6), Triple("up", -0.65, 0.62)).forEachIndexed {
                i,
                (direction, cx, cz),
            ->
            lyingCard(DecorAtlas.penguinArrow(direction), cx, cz, (i - 1) * 0.06)
        }

        // A blue bucket of fish on the right of the counter.
        val bx = 0.82
        val bz = 0.6
        cylinder(0x3b8beb, 0.17, 0.13, 0.24, 12, v(bx, COUNTER_TOP + 0.12, bz))
        torus(Parts.WHITE, 0.17, 0.018, 4, 14, v(bx, COUNTER_TOP + 0.24, bz), rotation = v(PI / 2, 0.0, 0.0))
        for ((dx, dz, tilt, color) in listOf(
            listOf(-0.05, 0.0, 1.2, 0x9fb3d1.toDouble()),
            listOf(0.06, 0.04, 1.6, 0xff8c42.toDouble()),
            listOf(0.0, -0.06, 1.9, 0x9fb3d1.toDouble()),
        )) {
            group(v(bx + dx, COUNTER_TOP + 0.3, bz + dz), v(0.0, dx * 10, tilt)) { fish(color.toInt()) }
        }

        // Left: a snow patch with a snowman and a pile of ice blocks.
        cylinder(SNOW, 1.0, 1.05, 0.06, 18, v(-2.25, 0.03, 0.2), scale = v(1.0, 1.0, 0.8))
        snowman(-2.35, 0.05)
        iceBlocks(-1.85, 0.55)

        // Right: a snow patch with a hole in the ice, the jumping fish and the signpost.
        cylinder(SNOW, 1.0, 1.05, 0.06, 18, v(2.25, 0.03, 0.2), scale = v(1.0, 1.0, 0.8))
        val hx = 2.05
        val hz = 0.55
        cylinder(WATER, 0.34, 0.34, 0.02, 16, v(hx, 0.065, hz))
        torus(ICE_DARK, 0.34, 0.05, 5, 18, v(hx, 0.07, hz), rotation = v(PI / 2, 0.0, 0.0))
        directionPost(2.55, -0.2)
        for ((dx, dz) in listOf(-0.55 to -0.4, 0.45 to 0.55)) ball(ICE, 0.07, v(hx + dx, 0.09, hz + dz))

        // A fish that jumps out of the hole now and then, in an arc.
        val jumper = Parts().apply { fish(0xff8c42) }
        val holder = Affine.compose(v(hx, 0.0, hz), v(0.0, 0.6, 0.0))
        movers += Mover(jumper) { time ->
            val cycle = time % 4.5
            if (cycle >= 1.1) {
                HIDDEN
            } else {
                val t = cycle / 1.1
                holder * Affine.compose(v((t - 0.5) * 0.5, 0.02 + sin(t * PI) * 0.6, 0.0), v(0.0, 0.0, (0.5 - t) * -2.4))
            }
        }

        buntingPair(listOf(0x3b8beb, 0xffffff, 0xe2362b, 0xffd23f), 0xf2f8ff)
        fairyLights(listOf(0x7fd3ff, 0xffffff, 0x3b8beb, 0xffd23f, 0xff7ad0))
        hangingLantern()
    }

    // --- Dog: feelings ---------------------------------------------------------------------------------------------

    private const val RED = 0xe63b3b
    private const val YELLOW = 0xffd23f
    private const val BLUE = 0x4ab0ff
    private const val FUR = 0xd9a25c

    private fun Parts.bone(x: Double, y: Double, z: Double, rotationY: Double, length: Double = 0.26) =
        group(v(x, y, z), v(0.0, rotationY, 0.0)) {
            rod(0xfaf5ec, 0.03, length, Affine.ZERO, axis = 'x')
            for (end in listOf(-1.0, 1.0)) {
                for (dz in listOf(-0.035, 0.035)) ball(0xfaf5ec, 0.045, v(end * length / 2, 0.0, dz))
            }
        }

    private fun Parts.faceCard(feeling: String, x: Double, z: Double, rotationY: Double) =
        group(v(x, COUNTER_TOP, z), v(0.0, rotationY, 0.0)) {
            box(Parts.WHITE, 0.26, 0.015, 0.26, v(0.0, 0.0075, 0.0))
            picture(DecorAtlas.dogFace(feeling), 0.25, 0.25, v(0.0, 0.016, 0.0), rotation = v(-PI / 2, 0.0, 0.0))
        }

    private fun Parts.dogHouse(x: Double, z: Double, rotationY: Double) = group(v(x, 0.0, z), v(0.0, rotationY, 0.0)) {
        box(RED, 0.9, 0.62, 0.8, v(0.0, 0.31, 0.0))
        // The gable: a triangle as deep as the house, and the roof boards on it.
        shape(RED, v(0.0, 0.62, 0.0)) { extrude(listOf(-0.45 to 0.0, 0.45 to 0.0, 0.0 to 0.35), -0.4, 0.4) }
        for (side in listOf(-1.0, 1.0)) box(0x8a5a33, 0.68, 0.05, 0.94, v(side * 0.225, 0.82, 0.0), rotation = v(0.0, 0.0, -side * 0.66))
        // The round door, dark inside.
        cylinder(0x3a2416, 0.2, 0.2, 0.02, 16, v(0.0, 0.3, 0.401), rotation = v(PI / 2, 0.0, 0.0), bottomCap = true)
        box(0x3a2416, 0.4, 0.3, 0.02, v(0.0, 0.15, 0.401))
        bone(0.0, 0.62, 0.43, 0.0, 0.22)
    }

    private fun Parts.bowl(x: Double, y: Double, z: Double, color: Int) {
        cylinder(color, 0.17, 0.12, 0.09, 14, v(x, y + 0.045, z))
        cylinder(0x8a5a33, 0.14, 0.14, 0.01, 14, v(x, y + 0.085, z))
        for ((dx, dz) in listOf(-0.05 to 0.0, 0.04 to 0.04, 0.02 to -0.06, -0.02 to 0.07)) ball(0xa8703f, 0.028, v(x + dx, y + 0.1, z + dz))
    }

    private fun Parts.dog(movers: MutableList<Mover>) {
        signOnRoof(DecorAtlas.dogSign)
        counterPictures(listOf("happy", "sad", "surprised", "angry").map(DecorAtlas::dogFace), 0.4, 0.5, -0.75)

        // Face cards on the counter, a bone and a bowl.
        faceCard("happy", -1.05, 0.55, 0.12)
        faceCard("scared", -0.78, 0.6, -0.08)
        faceCard("sad", -0.95, 0.82, 0.2)
        faceCard("surprised", 0.78, 0.78, -0.15)
        bone(0.62, COUNTER_TOP + 0.045, 0.55, 0.5)
        // 2 cm further in than on the web (1.02), clear of the Android stand's front post.
        bowl(1.0, COUNTER_TOP, 0.55, BLUE)

        // The dog house on the right, a bowl of water and a ball in front of it.
        dogHouse(2.4, 0.05, -0.55)
        bowl(1.75, 0.0, 0.95, RED)
        bone(2.55, 0.045, 0.85, 1.1)

        // A flower pot on the left, and a bone lying on the grass.
        flowerPot(-2.2, 0.1, listOf(0xffd23f, 0xffffff, 0xe63b3b, 0xffffff, 0xffd23f))
        bone(-1.7, 0.045, 0.9, -0.6)

        // A tennis ball that bounces now and then beside the dog house.
        val ball = Parts().apply {
            ball(0xc8e63c, 0.11, Affine.ZERO)
            torus(Parts.WHITE, 0.11, 0.008, 4, 16, Affine.ZERO, rotation = v(0.0, PI / 2, 0.0))
        }
        movers += Mover(ball) { time ->
            val cycle = time % 4
            val hop = if (cycle < 1.2) abs(sin(cycle / 1.2 * PI * 2)) * (1.2 - cycle) * 0.35 else 0.0
            Affine.compose(v(1.6, 0.11 + hop, 1.45), v(0.0, 0.0, -time * 0.6))
        }

        buntingPair(listOf(RED, YELLOW, BLUE, FUR), 0xf2e8d5)
        fairyLights(listOf(0xff5a5a, 0xffd23f, 0x4ab0ff, 0xffffff, 0xff9f1c))
        hangingLantern()
    }
}
