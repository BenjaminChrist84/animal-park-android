package io.github.benjaminchrist84.animalpark.core.world3d.mesh

import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.world3d.math.Vec3
import io.github.benjaminchrist84.animalpark.core.world3d.mesh.StandDecor.COUNTER_FRONT
import io.github.benjaminchrist84.animalpark.core.world3d.mesh.StandDecor.COUNTER_TOP
import io.github.benjaminchrist84.animalpark.core.world3d.mesh.StandDecor.Mover
import io.github.benjaminchrist84.animalpark.core.world3d.mesh.StandDecor.SIGN_Y
import io.github.benjaminchrist84.animalpark.core.world3d.mesh.StandDecor.SIGN_Z
import io.github.benjaminchrist84.animalpark.core.world3d.mesh.StandDecor.WOOD
import io.github.benjaminchrist84.animalpark.core.world3d.mesh.StandDecor.WOOD_DARK
import io.github.benjaminchrist84.animalpark.core.world3d.mesh.StandDecor.buntingPair
import io.github.benjaminchrist84.animalpark.core.world3d.mesh.StandDecor.counterPictures
import io.github.benjaminchrist84.animalpark.core.world3d.mesh.StandDecor.fairyLights
import io.github.benjaminchrist84.animalpark.core.world3d.mesh.StandDecor.flowerPot
import io.github.benjaminchrist84.animalpark.core.world3d.mesh.StandDecor.hangingLantern
import io.github.benjaminchrist84.animalpark.core.world3d.mesh.StandDecor.signOnRoof
import java.time.LocalTime
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * The decoration of the older stands (fox, owl, octopus, bear, chameleon, bee, rooster, rabbit, elephant, frog and
 * parrot), ported from the web's `standDecor.js`: numbers at the fox, letters at the owl, a maze at the octopus,
 * Connect Four at the bear, colours at the chameleon, shapes at the bee, a clock at the rooster, carrots and hurdles
 * at the rabbit, memory cards at the elephant, music at the frog and two flags at the parrot. Coordinates are the
 * web's stand space, like in [StandDecor].
 *
 * Differences from the web besides those of [StandDecor]:
 * - The hourglass has no glass, only its sand.
 * - The weather-vane rooster is a few flat pieces, a lily pad's notch is cut as a wedge, round counter pictures are
 *   discs, Connect Four discs go through the board.
 * - The elephant's two left memory cards lie 5 cm further in than on the web, clear of the Android stand's front post.
 */
internal object OlderStandDecor {
    fun Parts.decorate(animal: Animal, movers: MutableList<Mover>, now: () -> LocalTime) {
        when (animal) {
            Animal.FOX -> fox()
            Animal.OWL -> owl()
            Animal.OCTOPUS -> octopus()
            Animal.BEAR -> bear()
            Animal.CHAMELEON -> chameleon()
            Animal.BEE -> bee(movers)
            Animal.ROOSTER -> rooster(movers, now)
            Animal.RABBIT -> rabbit()
            Animal.ELEPHANT -> elephant()
            Animal.FROG -> frog(movers)
            Animal.PARROT -> parrot(movers)
            else -> error("$animal has its own decoration")
        }
    }

    // --- Fox and owl: numbers and letters ------------------------------------------------------------------------

    /** A wooden block with a glyph tile on its front and its top, standing on [y]. */
    private fun Parts.letterBlock(text: String, x: Double, y: Double, z: Double, rotationY: Double, size: Double = 0.28) =
        group(v(x, y + size / 2, z), v(0.0, rotationY, 0.0)) {
            box(DecorAtlas.glyphColor(text), size, size, size, Affine.ZERO)
            picture(DecorAtlas.glyph(text), size * 0.96, size * 0.96, v(0.0, 0.0, size / 2 + 0.003))
            picture(DecorAtlas.glyph(text), size * 0.96, size * 0.96, v(0.0, size / 2 + 0.003, 0.0), rotation = v(-PI / 2, 0.0, 0.0))
        }

    private fun Parts.fox() {
        signOnRoof(DecorAtlas.foxSign)
        counterPictures(listOf("1", "+", "2", "=", "3").map(DecorAtlas::glyph), 0.4, 0.5, -1.0)

        // Number blocks, the 3 on top.
        letterBlock("1", -1.05, COUNTER_TOP, 0.55, 0.25)
        letterBlock("2", -0.74, COUNTER_TOP, 0.66, -0.2)
        letterBlock("3", -0.92, COUNTER_TOP + 0.28, 0.6, 0.1)

        // An abacus with three rows of beads.
        group(v(0.82, COUNTER_TOP, 0.6), v(0.0, -0.2, 0.0)) {
            box(WOOD_DARK, 0.62, 0.05, 0.16, v(0.0, 0.025, 0.0))
            for (x in listOf(-0.29, 0.29)) box(WOOD_DARK, 0.04, 0.5, 0.06, v(x, 0.27, 0.0))
            box(WOOD_DARK, 0.62, 0.04, 0.06, v(0.0, 0.52, 0.0))
            for ((y, color, left) in listOf(Triple(0.14, 0xe74c3c, 3), Triple(0.27, 0xffc93c, 2), Triple(0.4, 0x3b82f6, 4))) {
                rod(0x6b6b6b, 0.008, 0.56, v(0.0, y, 0.0), axis = 'x')
                for (i in 0 until 5) {
                    val x = if (i < left) -0.22 + i * 0.075 else 0.25 - (4 - i) * 0.075
                    sphere(color, 0.036, v(x, y, 0.0), scale = v(0.8, 1.0, 1.0), segments = 8, rings = 6)
                }
            }
        }

        flowerPot(1.75, 1.05, listOf(0xf0525a, 0xffc93c, 0xf0525a, 0xb07cff, 0xffffff))
        fairyLights(listOf(0xff5a5a, 0xffd23f, 0x5ad66b, 0x4ab0ff, 0xff7ad0))
        hangingLantern()
    }

    private fun Parts.owl() {
        signOnRoof(DecorAtlas.owlSign)
        counterPictures(listOf("A", "B", "C").map(DecorAtlas::glyph), 0.46, 0.66, -0.66)

        letterBlock("A", -1.02, COUNTER_TOP, 0.58, 0.3)
        letterBlock("B", -0.98, COUNTER_TOP + 0.28, 0.6, -0.15)
        letterBlock("C", -0.7, COUNTER_TOP, 0.68, -0.35)

        // An open book.
        group(v(0.82, COUNTER_TOP, 0.6), v(0.0, -0.25, 0.0)) {
            box(0xc0392b, 0.62, 0.03, 0.4, v(0.0, 0.015, 0.0))
            for (side in listOf(-1.0, 1.0)) {
                val page = if (side < 0) DecorAtlas.pageLeft else DecorAtlas.pageRight
                picture(page, 0.28, 0.36, v(side * 0.145, 0.05, 0.0), rotation = v(-PI / 2, side * 0.12, 0.0))
            }
        }

        // A chalkboard on an easel next to the stand.
        group(v(-1.95, 0.0, 0.85), v(0.0, 0.35, 0.0)) {
            for (x in listOf(-0.38, 0.38)) rod(WOOD_DARK, 0.03, 1.5, v(x, 0.72, 0.0), rotation = v(-0.12, 0.0, 0.0))
            rod(WOOD_DARK, 0.03, 1.4, v(0.0, 0.68, -0.25), rotation = v(0.25, 0.0, 0.0))
            box(WOOD, 0.94, 0.56, 0.05, v(0.0, 0.98, 0.05))
            picture(DecorAtlas.chalkboard, 0.84, 0.46, v(0.0, 0.98, 0.08))
            box(WOOD, 0.9, 0.04, 0.1, v(0.0, 0.67, 0.08))
            box(Parts.WHITE, 0.12, 0.03, 0.03, v(0.2, 0.705, 0.09))
        }

        buntingPair(listOf(0x5cbf4a, 0xffc93c, 0x4ab0ff, 0xff7a59, 0xffffff), 0xf2e8d5)
        hangingLantern(side = 1.0)
    }

    // --- Octopus: a maze -----------------------------------------------------------------------------------------

    /** The walls of the little maze on the counter: x, z, length in cells of a 4 × 4 board, and whether along x. */
    private val MODEL_MAZE_WALLS = listOf(
        listOf(0, 0, 4, 1),
        listOf(0, 4, 4, 1),
        listOf(0, 1, 3, 0),
        listOf(4, 0, 3, 0),
        listOf(1, 0, 3, 0),
        listOf(2, 1, 3, 0),
        listOf(3, 0, 2, 0),
        listOf(3, 3, 1, 1),
    )

    private fun Parts.octopus() {
        signOnRoof(DecorAtlas.octopusSign)

        // A tiny maze, tilted towards the children on a little stand.
        group(v(-0.85, COUNTER_TOP + 0.06, 0.6), v(0.25, 0.3, 0.0)) {
            val cell = 0.12
            box(0xf5dca6, 0.56, 0.04, 0.56, v(0.0, 0.02, 0.0))
            for ((x, z, length, alongX) in MODEL_MAZE_WALLS) {
                val w = if (alongX == 1) length * cell + 0.03 else 0.03
                val d = if (alongX == 1) 0.03 else length * cell + 0.03
                val cx = (if (alongX == 1) x + length / 2.0 else x.toDouble()) * cell - 0.24
                val cz = (if (alongX == 1) z.toDouble() else z + length / 2.0) * cell - 0.24
                box(0x2e9fd8, w, 0.07, d, v(cx, 0.075, cz))
            }
            ball(0xffffff, 0.035, v(-0.18, 0.07, 0.18))
            ball(0xffffff, 0.035, v(0.06, 0.07, -0.06))
            ball(0xb06ad9, 0.045, v(-0.18, 0.08, -0.18))
        }
        box(WOOD_DARK, 0.4, 0.1, 0.1, v(-0.85, COUNTER_TOP + 0.05, 0.42))

        // Shells and pearls.
        for ((x, z, color, r) in listOf(
            listOf(0.65, 0.55, 0xffb3c7.toDouble(), 0.1),
            listOf(0.95, 0.7, 0xffe0b0.toDouble(), 0.09),
            listOf(1.05, 0.45, 0xff9fb5.toDouble(), 0.07),
        )) {
            cone(color.toInt(), r, r * 1.2, 7, v(x, COUNTER_TOP + r * 0.4, z), rotation = v(-1.2, x * 2, 0.0))
        }
        for ((x, z) in listOf(0.8 to 0.82, 0.86 to 0.78, 0.78 to 0.74, 0.5 to 0.8)) ball(0xfffdf5, 0.035, v(x, COUNTER_TOP + 0.035, z))

        // A starfish and a life ring on the front of the counter.
        group(v(-0.75, 0.55, COUNTER_FRONT + 0.02), v(0.0, 0.0, 0.3)) {
            for (i in 0 until 5) {
                val angle = i / 5.0 * PI * 2
                cone(0xff8c42, 0.06, 0.2, 4, v(sin(angle) * 0.09, cos(angle) * 0.09, 0.0), rotation = v(0.0, 0.0, -angle))
            }
        }
        for (i in 0 until 4) {
            torus(
                if (i % 2 == 1) Parts.WHITE else 0xe74c3c,
                0.17,
                0.055,
                6,
                6,
                v(0.7, 0.55, COUNTER_FRONT + 0.05),
                rotation = v(0.0, 0.0, i * PI / 2),
                arc = PI / 2,
            )
        }
        ball(0xfffdf5, 0.05, v(0.0, 0.55, COUNTER_FRONT + 0.01))

        fairyLights(listOf(0x5ee0ff, 0x4a7dff, 0xff8ad0, 0xfff6c8, 0x9a6bff))
        hangingLantern()
    }

    // --- Bear: Connect Four --------------------------------------------------------------------------------------

    /** The Connect Four board on the counter: red is about to win. */
    private val MODEL_DISCS = listOf(".....", "..Y..", ".YRY.", "YRRRR")

    private const val DISC_RED = 0xe63b3b
    private const val DISC_YELLOW = 0xffd23f

    private fun Parts.bear() {
        signOnRoof(DecorAtlas.bearSign)

        group(v(0.82, COUNTER_TOP, 0.6), v(0.0, -0.25, 0.0)) {
            box(0x2f6fd6, 0.66, 0.54, 0.06, v(0.0, 0.31, 0.0))
            for (x in listOf(-0.3, 0.3)) box(0x2457b0, 0.06, 0.04, 0.24, v(x, 0.02, 0.0))
            MODEL_DISCS.forEachIndexed { r, row ->
                row.forEachIndexed { c, d ->
                    val color = when (d) {
                        'R' -> DISC_RED
                        'Y' -> DISC_YELLOW
                        else -> 0x1d3d7a
                    }
                    // One disc through the board shows on both sides.
                    cylinder(
                        color,
                        0.048,
                        0.048,
                        0.066,
                        12,
                        v(-0.24 + c * 0.12, 0.49 - r * 0.115, 0.0),
                        rotation = v(PI / 2, 0.0, 0.0),
                        bottomCap = true,
                    )
                }
            }
        }

        // Stacks of loose discs.
        for ((x, color) in listOf(-1.0 to DISC_RED, -0.75 to DISC_YELLOW)) {
            for (i in 0 until 4) {
                cylinder(
                    color,
                    0.075,
                    0.075,
                    0.03,
                    12,
                    v(x + sin(i.toDouble()) * 0.01, COUNTER_TOP + 0.015 + i * 0.033, 0.62),
                )
            }
        }

        // Four in a row on the counter front.
        listOf(DISC_RED, DISC_YELLOW, DISC_RED, DISC_YELLOW).forEachIndexed { i, color ->
            cylinder(color, 0.17, 0.17, 0.01, 16, v(-0.84 + i * 0.56, 0.54, COUNTER_FRONT), rotation = v(PI / 2, 0.0, 0.0))
        }

        // A honey pot for the bear.
        sphere(0xe0a030, 0.26, v(-1.8, 0.24, 1.0), segments = 10, rings = 8)
        cylinder(0xe0a030, 0.16, 0.18, 0.1, 10, v(-1.8, 0.5, 1.0))
        cylinder(0xf2e8d5, 0.19, 0.19, 0.05, 10, v(-1.8, 0.56, 1.0))
        sphere(0xffc93c, 0.1, v(-1.8, 0.5, 1.2), segments = 8, rings = 6)

        // A little flag on top of the sign.
        rod(WOOD_DARK, 0.02, 0.55, v(0.7, SIGN_Y + 0.7, SIGN_Z))
        val flag = v(0.7, SIGN_Y + 0.9, SIGN_Z)
        flatTriangle(DISC_RED, flag + v(0.0, 0.07, 0.0), flag + v(0.0, -0.13, 0.0), flag + v(0.32, -0.03, 0.0))

        buntingPair(listOf(DISC_RED, DISC_YELLOW, 0x2f6fd6, 0xffffff), 0xc0392b)
        hangingLantern()
    }

    // --- Chameleon: colours --------------------------------------------------------------------------------------

    private fun Parts.paintPot(x: Double, z: Double, color: Int, height: Double = 0.2) {
        val y = COUNTER_TOP
        cylinder(0xd5dbe2, 0.11, 0.1, height, 10, v(x, y + height / 2, z))
        cylinder(color, 0.113, 0.11, height * 0.4, 10, v(x, y + height * 0.42, z))
        cylinder(color, 0.096, 0.096, 0.012, 10, v(x, y + height + 0.004, z))
        // A drip running down the side.
        box(color, 0.04, 0.07, 0.014, v(x + 0.03, y + height - 0.025, z + 0.105))
        ball(color, 0.024, v(x + 0.03, y + height - 0.065, z + 0.108))
    }

    private fun Parts.brushJar(x: Double, z: Double) {
        val y = COUNTER_TOP
        cylinder(0x6fc3e8, 0.075, 0.065, 0.16, 10, v(x, y + 0.08, z))
        listOf(0xe74c3c to -0.25, 0xffd23f to 0.05, 0x2bb673 to 0.3).forEachIndexed { i, (color, tilt) ->
            group(v(x + (i - 1) * 0.025, y + 0.03, z), v(tilt * 0.4, 0.0, tilt)) {
                rod(0xe2b27a, 0.012, 0.32, v(0.0, 0.16, 0.0))
                rod(0xb8c0c8, 0.02, 0.05, v(0.0, 0.33, 0.0))
                cone(color, 0.026, 0.09, 6, v(0.0, 0.4, 0.0))
            }
        }
    }

    private fun Parts.chameleon() {
        signOnRoof(DecorAtlas.chameleonSign)
        counterPictures(DecorAtlas.splats, 0.4, 0.5, -1.0)

        // Paint pots and a jar of brushes on the left, a palette on the right.
        paintPot(-1.06, 0.48, 0xe74c3c)
        paintPot(-0.82, 0.74, 0xffd23f, 0.16)
        paintPot(-1.1, 0.8, 0x3b82f6, 0.14)
        brushJar(-0.62, 0.46)

        // The branch the chameleon sits on, on two forked sticks.
        rod(0x8a5a33, 0.07, 2.3, v(0.0, 1.0, -0.3), axis = 'x')
        for (side in listOf(-1.0, 1.0)) {
            rod(0x7a4f2c, 0.05, 0.68, v(side * 0.95, 0.68, -0.3))
            for ((dx, dy, r) in listOf(Triple(0.05, 0.08, 0.13), Triple(0.16, 0.02, 0.1), Triple(0.12, 0.16, 0.09))) {
                ball(0x4fae45, r, v(side * (1.08 + dx), 1.0 + dy, -0.3 + dx * 0.5), detail = 0)
            }
        }

        group(v(0.8, COUNTER_TOP + 0.1, 0.62), v(0.75, -0.2, 0.0)) {
            cylinder(0xe9c08a, 0.27, 0.27, 0.025, 16, Affine.ZERO, scale = v(1.0, 1.0, 0.72))
            cylinder(0x8a5a33, 0.035, 0.035, 0.03, 8, v(-0.15, 0.002, 0.05))
            DecorAtlas.PAINT_COLORS.forEachIndexed { i, color ->
                val angle = -2.4 + i * 0.75
                ball(color, 0.045, v(cos(angle) * 0.18, 0.018, sin(angle) * 0.12), scale = v(1.0, 0.45, 1.0))
            }
        }
        box(WOOD_DARK, 0.3, 0.08, 0.06, v(0.8, COUNTER_TOP + 0.04, 0.5))

        // A tipped-over paint bucket and colourful puddles beside the stand.
        val bucketTurn = v(0.0, 0.5, PI / 2 - 0.1)
        cylinder(0xd5dbe2, 0.2, 0.17, 0.34, 12, v(1.75, 0.2, -0.2), rotation = bucketTurn)
        cylinder(0x2bb673, 0.205, 0.19, 0.12, 12, v(1.75, 0.2, -0.2), rotation = bucketTurn)
        for ((x, z, r, color) in listOf(
            listOf(1.45, 0.25, 0.32, 0x2bb673.toDouble()),
            listOf(1.85, 0.55, 0.18, 0xffd23f.toDouble()),
            listOf(2.15, 0.25, 0.14, 0xe74c3c.toDouble()),
            listOf(1.3, 0.75, 0.1, 0x3b82f6.toDouble()),
        )) {
            cylinder(color.toInt(), r, r, 0.02, 12, v(x, 0.012, z), scale = v(1.0, 1.0, 0.7))
        }

        buntingPair(listOf(0xe74c3c, 0xff9f1c, 0xffd23f, 0x2bb673, 0x3b82f6, 0x8e5bd0), 0xe85d9a)
        hangingLantern()
    }

    // --- Bee: shapes ---------------------------------------------------------------------------------------------

    private fun Parts.bigFlower(x: Double, z: Double, height: Double, petal: Int) {
        rod(0x3f9a3c, 0.025, height, v(x, height / 2, z))
        ball(0x4fae45, 0.08, v(x + 0.07, height * 0.4, z), scale = v(1.4, 0.4, 0.8), detail = 0)
        ball(0xffb703, 0.065, v(x, height, z + 0.03))
        for (i in 0 until 6) {
            val angle = i / 6.0 * PI * 2
            ball(petal, 0.06, v(x + cos(angle) * 0.1, height + sin(angle) * 0.1, z), scale = v(1.0, 1.0, 0.4))
        }
    }

    /** A little bee that flies circles around [centre]. */
    private fun littleBee(centre: Vec3, radius: Double, speed: Double, phase: Double): Mover {
        val bee = Parts().apply {
            box(0xf6b81c, 0.1, 0.09, 0.13, Affine.ZERO)
            box(0x3a2a1a, 0.104, 0.094, 0.03, v(0.0, 0.0, -0.015))
            for (side in listOf(-1.0, 1.0)) {
                box(
                    Parts.WHITE,
                    0.08,
                    0.01,
                    0.06,
                    v(side * 0.05, 0.06, -0.01),
                    rotation = v(
                        0.0,
                        0.0,
                        side * 0.4,
                    ),
                )
            }
        }
        return Mover(bee) { time ->
            val angle = time * speed + phase
            Affine.compose(
                v(centre.x + cos(angle) * radius, centre.y + sin(time * 3 + phase) * 0.08, centre.z + sin(angle) * radius),
                v(0.0, -angle + (if (speed > 0) 0.0 else PI), 0.0),
            )
        }
    }

    private fun Parts.bee(movers: MutableList<Mover>) {
        signOnRoof(DecorAtlas.beeSign)
        DecorAtlas.SHAPES.forEachIndexed { i, shape ->
            picture(DecorAtlas.shape(shape), 0.46, 0.46, v(-0.66 + i * 0.66, 0.54, COUNTER_FRONT))
        }

        // A honeycomb board on a little stand, tilted towards the children, two shapes already sorted in.
        val cells = listOf(0.0 to 0.0) + List(6) { i -> cos(i * PI / 3 + PI / 6) * 0.15 to sin(i * PI / 3 + PI / 6) * 0.15 }
        group(v(0.82, COUNTER_TOP + 0.12, 0.6), v(0.7, 0.0, 0.0)) {
            cylinder(WOOD_DARK, 0.3, 0.3, 0.04, 6, Affine.ZERO)
            cells.forEachIndexed { i, (x, z) ->
                cylinder(0xffcf4a, 0.078, 0.078, 0.06, 6, v(x, 0.03, z))
                cylinder(if (i % 3 == 0) 0xe39a12 else 0xf6b81c, 0.06, 0.06, 0.02, 6, v(x, 0.058, z))
            }
            cylinder(0xe74c3c, 0.045, 0.045, 0.05, 10, v(cells[1].first, 0.09, cells[1].second))
            box(0x2bb673, 0.07, 0.05, 0.07, v(cells[4].first, 0.09, cells[4].second))
        }
        box(WOOD_DARK, 0.36, 0.1, 0.06, v(0.82, COUNTER_TOP + 0.05, 0.45))

        // Shape blocks: a round block, a square and a triangle.
        cylinder(0xe74c3c, 0.11, 0.11, 0.12, 14, v(-1.02, COUNTER_TOP + 0.06, 0.55))
        box(0x2bb673, 0.17, 0.17, 0.17, v(-1.0, COUNTER_TOP + 0.205, 0.56))
        cylinder(0x3b82f6, 0.13, 0.13, 0.14, 3, v(-0.72, COUNTER_TOP + 0.065, 0.7), rotation = v(PI / 2, 0.0, PI / 2), bottomCap = true)

        // A honey jar with a checked lid and a dipper.
        val jx = -1.85
        val jz = 0.45
        cylinder(0xf2a516, 0.2, 0.2, 0.38, 12, v(jx, 0.19, jz))
        cylinder(0xfff1d0, 0.205, 0.205, 0.12, 12, v(jx, 0.2, jz))
        cylinder(0xe74c3c, 0.25, 0.23, 0.06, 12, v(jx, 0.4, jz))
        rod(WOOD, 0.022, 0.5, v(jx + 0.08, 0.56, jz), rotation = v(0.0, 0.0, -0.35))
        ball(0xf2a516, 0.05, v(jx + 0.17, 0.82, jz))

        // A straw beehive on a stump.
        val hx = 1.9
        val hz = -0.25
        cylinder(WOOD_DARK, 0.34, 0.38, 0.3, 10, v(hx, 0.15, hz))
        dome(0xe8b850, 0.42, v(hx, 0.3, hz), scale = v(1.0, 1.35, 1.0), segments = 12, rings = 4)
        for ((y, r) in listOf(0.38 to 0.41, 0.52 to 0.375, 0.66 to 0.3, 0.78 to 0.19)) {
            torus(0xcf9a35, r, 0.035, 4, 14, v(hx, y, hz), rotation = v(PI / 2, 0.0, 0.0))
        }
        // The door: a dark half disc, a little further out than on the web so it shows on the low-poly dome.
        shape(0x3a2a1a, v(hx - 0.1, 0.31, hz + 0.42), v(0.0, -0.25, 0.0)) {
            extrude(List(11) { i -> cos(i * PI / 10) * 0.09 to sin(i * PI / 10) * 0.09 }, -0.01, 0.01)
        }

        bigFlower(-2.45, 0.9, 0.75, 0xff8fb8)
        bigFlower(-2.2, 1.45, 0.5, 0xffffff)
        bigFlower(2.35, 0.75, 0.65, 0xb07cff)
        bigFlower(2.05, 1.35, 0.45, 0xff8fb8)
        bigFlower(-1.55, 1.6, 0.38, 0xffd23f)
        flowerPot(1.55, 1.3, listOf(0xffffff, 0xff8fb8, 0xffd23f, 0xffffff, 0xff8fb8))

        movers += littleBee(v(hx, 1.05, hz), 0.45, 1.6, 0.0)
        movers += littleBee(v(-2.3, 0.95, 1.1), 0.35, -1.9, 2.0)
        fairyLights(listOf(0xffd23f, 0xffa630, 0xfff1b0, 0xff8fb8))
        hangingLantern()
    }

    // --- Rooster: telling the time -------------------------------------------------------------------------------

    /** The middle of the big clock on the roof (web stand space), where the sign sits on the other stands. */
    val CLOCK = v(0.0, SIGN_Y + 0.12, SIGN_Z + 0.03)
    private const val CLOCK_RADIUS = 0.68
    private const val GOLD = 0xf2b632
    private const val VANE_METAL = 0x3d4a5c
    private const val HAND = 0x3d2a1a

    /** A clock hand around its pivot, pointing up, [z] in front of the face. */
    private fun clockHand(width: Double, length: Double, color: Int, z: Double) =
        Parts().apply { box(color, width, length, 0.02, v(0.0, length / 2 - width, z)) }

    /** The golden rooster of the weather vane, as a few flat pieces (the web extrudes one outline). */
    private fun Parts.vaneRooster(at: Vec3) {
        val pieces = listOf(
            // Body, tail, neck and head, beak, comb.
            listOf(
                -0.27 to 0.06, -0.2 to 0.0, 0.1 to 0.0, 0.17 to 0.07, 0.18 to 0.17, 0.14 to 0.23, 0.03 to 0.19, -0.07 to 0.16,
                -0.2 to 0.14,
            ),
            listOf(-0.07 to 0.16, -0.14 to 0.36, -0.22 to 0.32, -0.2 to 0.14),
            listOf(0.03 to 0.19, 0.14 to 0.23, 0.16 to 0.3, 0.17 to 0.36, 0.12 to 0.38, 0.06 to 0.33),
            listOf(0.16 to 0.3, 0.23 to 0.28, 0.17 to 0.34),
            listOf(0.06 to 0.34, 0.04 to 0.4, 0.09 to 0.37),
            listOf(0.09 to 0.36, 0.11 to 0.42, 0.14 to 0.37),
        )
        for (piece in pieces) shape(GOLD, at) { extrude(piece, -0.015, 0.015) }
    }

    private fun Parts.rooster(movers: MutableList<Mover>, now: () -> LocalTime) {
        // A big round clock on the roof instead of a sign. Its hands show the real time.
        cylinder(WOOD_DARK, CLOCK_RADIUS, CLOCK_RADIUS, 0.1, 28, CLOCK, rotation = v(PI / 2, 0.0, 0.0), bottomCap = true)
        // Lit from inside in the evening, like a station clock.
        pictureDisc(DecorAtlas.clockFace, 0.62, CLOCK + v(0.0, 0.0, 0.055), lit = true)
        val pivot = CLOCK + v(0.0, 0.0, 0.06)
        cylinder(0xe2362b, 0.045, 0.045, 0.06, 10, pivot + v(0.0, 0.0, 0.04), rotation = v(PI / 2, 0.0, 0.0))
        fun hand(parts: Parts, angle: (LocalTime) -> Double) = Mover(parts) { Affine.compose(pivot, v(0.0, 0.0, -angle(now()))) }
        movers += hand(clockHand(0.07, 0.36, HAND, 0.012)) { t ->
            val hours = (t.hour % 12) + t.minute / 60.0 + t.second / 3600.0
            hours / 12 * PI * 2
        }
        movers += hand(clockHand(0.05, 0.52, HAND, 0.026)) { t -> (t.minute + t.second / 60.0) / 60 * PI * 2 }
        // The second hand ticks.
        movers += hand(clockHand(0.016, 0.56, 0xe2362b, 0.04)) { t -> floor(t.second.toDouble()) / 60 * PI * 2 }

        // A weather vane with a golden rooster on top of the clock.
        val vaneY = CLOCK.y + 1.0
        rod(VANE_METAL, 0.025, 0.75, v(0.0, vaneY, CLOCK.z))
        rod(VANE_METAL, 0.012, 0.46, v(0.0, vaneY, CLOCK.z), axis = 'x')
        rod(VANE_METAL, 0.012, 0.46, v(0.0, vaneY, CLOCK.z), axis = 'z')
        for ((x, z) in listOf(0.24 to 0.0, -0.24 to 0.0, 0.0 to 0.24, 0.0 to -0.24)) ball(GOLD, 0.035, v(x, vaneY, CLOCK.z + z))
        ball(GOLD, 0.05, v(0.0, vaneY + 0.36, CLOCK.z))
        val vane = Parts().apply {
            rod(VANE_METAL, 0.015, 0.7, Affine.ZERO, axis = 'x')
            cone(GOLD, 0.05, 0.12, 4, v(0.38, 0.0, 0.0), rotation = v(0.0, 0.0, -PI / 2))
            box(GOLD, 0.14, 0.12, 0.015, v(-0.3, 0.02, 0.0))
            vaneRooster(v(0.02, 0.02, 0.0))
        }
        val vaneAt = v(0.0, vaneY + 0.41, CLOCK.z)
        movers += Mover(vane) { time -> Affine.compose(vaneAt, v(0.0, 0.6 + sin(time * 0.23) * 0.9 + sin(time * 0.9) * 0.08, 0.0)) }

        // Sun, clock and moon on the counter front: day, time and night.
        picture(DecorAtlas.sun, 0.44, 0.44, v(-0.8, 0.54, COUNTER_FRONT))
        pictureDisc(DecorAtlas.clockFace, 0.22, v(0.0, 0.54, COUNTER_FRONT))
        picture(DecorAtlas.moon, 0.44, 0.44, v(0.8, 0.54, COUNTER_FRONT))

        // A red alarm clock with two bells; it rings at seven.
        group(v(-0.88, COUNTER_TOP, 0.62), v(0.0, 0.3, 0.0)) {
            cylinder(0xe2362b, 0.15, 0.15, 0.1, 16, v(0.0, 0.19, 0.0), rotation = v(PI / 2, 0.0, 0.0), bottomCap = true)
            pictureDisc(DecorAtlas.clockFace, 0.125, v(0.0, 0.19, 0.052))
            for ((angle, length) in listOf(7.0 / 12 * PI * 2 to 0.07, 0.0 to 0.1)) {
                box(
                    HAND,
                    0.016,
                    length,
                    0.008,
                    v(sin(angle) * length / 2, 0.19 + cos(angle) * length / 2, 0.058),
                    rotation = v(0.0, 0.0, -angle),
                )
            }
            for (side in listOf(-1.0, 1.0)) {
                shape(0xffc93c, v(side * 0.1, 0.33, 0.0), v(0.0, 0.0, -side * 0.5)) { sphere(Affine.ZERO, 0.065, 10, 3, upperHalf = true) }
                ball(HAND, 0.025, v(side * 0.09, 0.03, 0.02))
            }
            rod(HAND, 0.012, 0.08, v(0.0, 0.36, 0.0))
        }

        // An hourglass (its sand; the glass is left out).
        group(v(0.85, COUNTER_TOP, 0.6)) {
            for (y in listOf(0.015, 0.435)) cylinder(WOOD_DARK, 0.13, 0.13, 0.03, 8, v(0.0, y, 0.0))
            for (i in 0 until 3) {
                val angle = i / 3.0 * PI * 2
                rod(WOOD, 0.012, 0.4, v(cos(angle) * 0.105, 0.225, sin(angle) * 0.105))
            }
            cylinder(0xf2c46d, 0.075, 0.012, 0.1, 10, v(0.0, 0.3, 0.0))
            rod(0xf2c46d, 0.006, 0.12, v(0.0, 0.18, 0.0))
            cone(0xf2c46d, 0.08, 0.08, 10, v(0.0, 0.07, 0.0))
        }

        // The rooster stands on a straw bale behind the counter, so it is seen well.
        box(0xe9c35a, 1.1, 0.15, 0.8, v(0.0, 0.425, -0.3))

        // A bit of farm: a straw bale, loose straw and a little picket fence.
        box(0xe9c35a, 0.75, 0.42, 0.48, v(1.95, 0.21, -0.35))
        for (x in listOf(1.72, 2.18)) box(0xc99a3a, 0.03, 0.43, 0.5, v(x, 0.21, -0.35))
        for (i in 0 until 9) {
            box(
                0xf0cf6a,
                0.22,
                0.015,
                0.025,
                v(1.4 + (i % 3) * 0.3 + sin(i * 3.0) * 0.1, 0.01, 0.2 + (i / 3) * 0.22),
                rotation = v(0.0, i * 1.3, 0.0),
            )
        }
        group(v(-2.25, 0.0, -1.0), v(0.0, 0.15, 0.0)) {
            for (i in 0 until 5) {
                box(0xfaf3e6, 0.09, 0.55, 0.04, v(0.0, 0.275, i * 0.3))
                cone(0xfaf3e6, 0.065, 0.1, 4, v(0.0, 0.59, i * 0.3), rotation = v(0.0, PI / 4, 0.0))
            }
            for (y in listOf(0.16, 0.4)) box(0xe8dcc4, 0.03, 0.07, 1.3, v(-0.04, y, 0.6))
        }

        buntingPair(listOf(0xe2362b, 0xffffff, 0x3b82c4, 0xffd23f), 0x3b82c4, top = v(0.66, CLOCK.y - 0.07, CLOCK.z))
        hangingLantern()
    }

    // --- Rabbit: jump and run ------------------------------------------------------------------------------------

    private const val CARROT = 0xf28c28
    private const val CARROT_LEAF = 0x3fa34d

    /** A carrot in the ground: only the top and the leaves show. */
    private fun Parts.carrotInGround(x: Double, y: Double, z: Double) {
        cylinder(CARROT, 0.06, 0.045, 0.06, 6, v(x, y + 0.02, z))
        for (angle in listOf(0.0, 2.1, 4.2)) {
            ball(
                CARROT_LEAF,
                0.06,
                v(x + cos(angle) * 0.04, y + 0.13, z + sin(angle) * 0.04),
                scale = v(0.5, 1.6, 0.5),
                rotation = v(sin(angle) * 0.4, 0.0, -cos(angle) * 0.4),
                detail = 0,
            )
        }
    }

    /** A whole carrot pointing down along -y, placed and turned like a three.js group. */
    private fun Parts.carrot(length: Double, at: Vec3, rotation: Vec3) = group(at, rotation) {
        cone(CARROT, 0.05, length, 7, Affine.ZERO, rotation = v(PI, 0.0, 0.0))
        for (angle in listOf(0.0, 2.1, 4.2)) {
            ball(CARROT_LEAF, 0.045, v(cos(angle) * 0.025, length / 2 + 0.07, sin(angle) * 0.025), scale = v(0.5, 1.8, 0.5), detail = 0)
        }
    }

    private fun Parts.hurdle(x: Double, z: Double, width: Double, height: Double) {
        for (side in listOf(-1.0, 1.0)) {
            rod(WOOD_DARK, 0.03, height, v(x + side * width / 2, height / 2, z))
            box(WOOD_DARK, 0.1, 0.04, 0.16, v(x + side * width / 2, 0.02, z))
        }
        for (i in 0 until 4) {
            box(
                if (i % 2 ==
                    1
                ) {
                    Parts.WHITE
                } else {
                    0xe2362b
                },
                width / 4,
                0.07,
                0.07,
                v(x - width / 2 + (i + 0.5) * width / 4, height * 0.85, z),
            )
        }
    }

    private fun Parts.rabbit() {
        signOnRoof(DecorAtlas.rabbitSign)
        counterPictures(listOf(DecorAtlas.carrot, DecorAtlas.hurdle, DecorAtlas.finish), 0.46, 0.66, -0.66)

        // A basket of carrots on the left of the counter.
        cylinder(0xc99a5a, 0.2, 0.16, 0.18, 10, v(-0.92, COUNTER_TOP + 0.09, 0.6))
        torus(0xa87a3e, 0.2, 0.025, 4, 12, v(-0.92, COUNTER_TOP + 0.18, 0.6), rotation = v(PI / 2, 0.0, 0.0))
        for ((dx, dz, tilt) in listOf(
            Triple(-0.06, -0.04, 0.3),
            Triple(0.06, 0.03, -0.25),
            Triple(0.0, 0.07, 0.05),
            Triple(-0.1, 0.06, -0.5),
        )) {
            carrot(0.3, v(-0.92 + dx, COUNTER_TOP + 0.24, 0.6 + dz), v(0.0, 0.0, tilt))
        }
        // A stopwatch for the timed runs.
        group(v(0.85, COUNTER_TOP + 0.16, 0.62), v(-0.35, -0.25, 0.0)) {
            cylinder(0xdfe5ea, 0.15, 0.15, 0.07, 18, Affine.ZERO, rotation = v(PI / 2, 0.0, 0.0), bottomCap = true)
            pictureDisc(DecorAtlas.clockFace, 0.125, v(0.0, 0.0, 0.037))
            rod(0xb8c0c8, 0.03, 0.06, v(0.0, 0.18, 0.0))
            box(0xe2362b, 0.08, 0.035, 0.05, v(0.0, 0.225, 0.0))
        }
        box(WOOD_DARK, 0.2, 0.06, 0.06, v(0.85, COUNTER_TOP + 0.03, 0.55))

        // The rabbit sits on a carrot crate, so it looks over the counter.
        box(WOOD, 0.95, 0.3, 0.75, v(0.0, 0.5, -0.3))
        for (y in listOf(0.42, 0.58)) box(WOOD_DARK, 0.97, 0.05, 0.77, v(0.0, y, -0.3))

        // A carrot patch on the left.
        box(0x7a4f2c, 1.05, 0.12, 1.6, v(-2.35, 0.06, 0.1))
        for (x in listOf(-2.64, -2.06)) box(WOOD, 0.07, 0.16, 1.62, v(x, 0.08, 0.1))
        for (row in 0 until 4) {
            for (x in listOf(-2.5, -2.2)) carrotInGround(x + (row % 2) * 0.05, 0.12, -0.5 + row * 0.38)
        }
        // One pulled carrot lies next to the patch.
        carrot(0.32, v(-1.7, 0.06, 1.15), v(0.0, 0.6, PI / 2))

        // A little course on the right: a grass hill, two hurdles and the finish flag.
        dome(0x5cbf4a, 0.55, v(2.35, 0.0, -0.75), scale = v(1.0, 0.55, 1.0), segments = 12, rings = 3)
        hurdle(2.35, 0.1, 0.62, 0.42)
        hurdle(2.35, 0.75, 0.62, 0.34)
        rod(0xe8e2d4, 0.03, 1.3, v(2.75, 0.65, 1.35))
        ball(0xffd23f, 0.05, v(2.75, 1.33, 1.35))
        for (row in 0 until 3) {
            for (column in 0 until 4) {
                box(
                    if ((row + column) % 2 ==
                        1
                    ) {
                        0x2a2a2a
                    } else {
                        Parts.WHITE
                    },
                    0.12,
                    0.12,
                    0.015,
                    v(2.83 + column * 0.12, 1.2 - row * 0.12, 1.35),
                )
            }
        }

        buntingPair(listOf(CARROT, 0x5cb85c, 0xffd23f, 0xffffff), 0x5cb85c)
        fairyLights(listOf(CARROT, 0x7ed957, 0xffd23f, 0xffffff))
        hangingLantern()
    }

    // --- Elephant: memory ----------------------------------------------------------------------------------------

    /** A memory card lying on the counter, face down ("back") or face up with its motif. */
    private fun Parts.memoryCard(motif: String, x: Double, z: Double, rotationY: Double) =
        group(v(x, COUNTER_TOP, z), v(0.0, rotationY, 0.0)) {
            box(Parts.WHITE, 0.22, 0.012, 0.22, v(0.0, 0.006, 0.0))
            picture(DecorAtlas.memory(motif), 0.22, 0.22, v(0.0, 0.0125, 0.0), rotation = v(-PI / 2, 0.0, 0.0))
        }

    private fun Parts.peanut(x: Double, y: Double, z: Double, rotationY: Double) = group(v(x, y, z), v(0.0, rotationY, 0.0)) {
        ball(0xd9a55b, 0.035, v(-0.028, 0.0, 0.0))
        ball(0xd9a55b, 0.032, v(0.028, 0.003, 0.0))
    }

    private fun Parts.elephant() {
        signOnRoof(DecorAtlas.elephantSign)
        counterPictures(listOf("back", "star", "back", "star").map(DecorAtlas::memory), 0.4, 0.5, -0.75)

        // A little memory game on the counter: one pair found, the other cards face down.
        memoryCard("heart", -1.05, 0.5, 0.08)
        memoryCard("back", -0.84, 0.52, -0.05)
        memoryCard("back", -1.05, 0.78, -0.1)
        memoryCard("heart", -0.84, 0.8, 0.12)
        memoryCard("back", 0.7, 0.5, -0.1)
        memoryCard("sun", 0.96, 0.52, 0.06)
        memoryCard("back", 0.84, 0.8, 0.15)

        // A bowl of peanuts on the counter.
        cylinder(0x5aa9e6, 0.16, 0.1, 0.1, 12, v(-0.5, COUNTER_TOP + 0.05, 0.62))
        for ((dx, dz, rotation) in listOf(
            Triple(-0.06, -0.03, 0.3),
            Triple(0.05, 0.02, -0.6),
            Triple(0.0, 0.07, 1.2),
            Triple(-0.02, -0.08, 2.0),
            Triple(0.07, -0.06, 0.9),
        )) {
            peanut(-0.5 + dx, COUNTER_TOP + 0.11, 0.62 + dz, rotation)
        }

        // A sack of peanuts beside the stand, some spilled on the ground.
        val sx = -1.9
        val sz = 0.4
        ball(0xc9a26b, 0.34, v(sx, 0.3, sz), scale = v(1.0, 1.15, 0.9))
        cylinder(0xb38d58, 0.16, 0.2, 0.12, 8, v(sx, 0.66, sz))
        cylinder(0xd9a55b, 0.15, 0.15, 0.03, 8, v(sx, 0.725, sz))
        for ((dx, dz, rotation) in listOf(
            Triple(0.4, 0.25, 0.4),
            Triple(0.5, 0.05, -1.0),
            Triple(0.3, 0.45, 2.2),
            Triple(0.62, 0.35, 0.8),
        )) {
            peanut(sx + dx, 0.035, sz + dz, rotation)
        }

        // A water tub on the right: elephants love a shower.
        val tx = 1.9
        val tz = 0.1
        cylinder(0x8a5a33, 0.42, 0.36, 0.34, 14, v(tx, 0.17, tz))
        for (y in listOf(0.08, 0.26)) cylinder(0x5c6670, 0.43, 0.43, 0.04, 14, v(tx, y, tz))
        cylinder(0x5ec8f2, 0.37, 0.37, 0.02, 14, v(tx, 0.33, tz))
        for ((dx, dz, r) in listOf(Triple(0.12, 0.05, 0.05), Triple(-0.1, -0.08, 0.04), Triple(0.02, 0.15, 0.035))) {
            ball(0xbfeaff, r, v(tx + dx, 0.37, tz + dz))
        }

        fairyLights(listOf(0x9fb3d1, 0xffd23f, 0xff8fb8, 0x8dcf6a))
        hangingLantern()
    }

    // --- Frog: repeating tunes -----------------------------------------------------------------------------------

    private val XYLOPHONE_COLORS = listOf(0x4fbf4a, 0xf5c518, 0x3b8beb, 0xe8553e, 0x9b5de5, 0xff9f1c)
    private const val LILY_PAD = 0x4fae45

    /** A lily pad lying flat with its notch towards +z before turning; [y] is the height of its top. */
    private fun Parts.lilyPad(x: Double, y: Double, z: Double, radius: Double, rotationY: Double = 0.0) =
        shape(LILY_PAD, v(x, y - 0.015, z), v(0.0, rotationY, 0.0)) {
            val segments = 14
            val start = 0.3
            val length = PI * 2 - 0.6

            // three.js cylinders go round from +z towards +x.
            fun at(i: Int, h: Double): Vec3 {
                val theta = start + length * i / segments
                return Vec3(sin(theta) * radius, h, cos(theta) * radius)
            }
            val top = Vec3(0.0, 0.015, 0.0)
            val bottom = Vec3(0.0, -0.015, 0.0)
            for (i in 0 until segments) {
                triangle(top, at(i, 0.015), at(i + 1, 0.015), Vec3(0.0, 1.0, 0.0))
                triangle(bottom, at(i, -0.015), at(i + 1, -0.015), Vec3(0.0, -1.0, 0.0))
                val mid = at(i, 0.0) + at(i + 1, 0.0)
                quad(at(i, -0.015), at(i + 1, -0.015), at(i + 1, 0.015), at(i, 0.015), mid)
            }
            // The two cut faces of the notch.
            for (i in listOf(0, segments)) {
                val edge = at(i, 0.0)
                val outward = Vec3(edge.z, 0.0, -edge.x) * (if (i == 0) 1.0 else -1.0)
                quad(bottom, at(i, -0.015), at(i, 0.015), top, outward)
            }
        }

    /** A floating music note that bobs and sways around [at]. */
    private fun floatingNote(at: Vec3, color: Int, phase: Double): Mover {
        val note = Parts().apply {
            sphere(color, 0.07, Affine.ZERO, scale = v(1.25, 0.9, 0.7), segments = 8, rings = 6)
            rod(color, 0.014, 0.26, v(0.07, 0.13, 0.0))
            box(color, 0.09, 0.035, 0.025, v(0.11, 0.24, 0.0), rotation = v(0.0, 0.0, -0.6))
        }
        return Mover(note) { time ->
            Affine.compose(
                v(at.x + sin(time * 0.8 + phase) * 0.06, at.y + sin(time * 1.6 + phase) * 0.08, at.z),
                v(0.0, 0.0, sin(time * 1.3 + phase) * 0.25),
            )
        }
    }

    private fun Parts.frog(movers: MutableList<Mover>) {
        signOnRoof(DecorAtlas.frogSign)

        // A little xylophone on the counter: one bar per frog colour, longest on the left.
        group(v(-0.75, COUNTER_TOP, 0.62), v(0.0, 0.15, 0.0)) {
            for (side in listOf(-1.0, 1.0)) box(WOOD_DARK, 0.05, 0.05, 0.62, v(0.0, 0.025, side * 0.1), rotation = v(0.0, PI / 2, 0.0))
            XYLOPHONE_COLORS.forEachIndexed { i, color -> box(color, 0.075, 0.03, 0.3 - i * 0.025, v(-0.24 + i * 0.096, 0.065, 0.0)) }
        }
        for ((dx, tilt) in listOf(-0.12 to 0.5, 0.08 to -0.4)) {
            rod(WOOD, 0.012, 0.3, v(-0.55 + dx, COUNTER_TOP + 0.02, 0.85), rotation = v(0.0, tilt, PI / 2))
            ball(0xe8553e, 0.035, v(-0.55 + dx + cos(tilt) * 0.15, COUNTER_TOP + 0.03, 0.85 - sin(tilt) * 0.15))
        }

        // A small hand drum on the right of the counter.
        cylinder(0xd63a3a, 0.15, 0.13, 0.2, 12, v(0.85, COUNTER_TOP + 0.1, 0.6))
        cylinder(0xfff6e0, 0.155, 0.155, 0.02, 12, v(0.85, COUNTER_TOP + 0.205, 0.6))
        for (y in listOf(0.03, 0.17)) torus(0xffd23f, 0.15, 0.012, 4, 14, v(0.85, COUNTER_TOP + y, 0.6), rotation = v(PI / 2, 0.0, 0.0))

        // A little pond on the left, with lily pads, a water lily and reeds.
        val px = -2.3
        val pz = 0.45
        cylinder(0x9aa3ad, 0.78, 0.82, 0.06, 18, v(px, 0.03, pz))
        cylinder(0x52c7e0, 0.7, 0.7, 0.04, 18, v(px, 0.05, pz))
        lilyPad(px - 0.25, 0.08, pz + 0.2, 0.2, 0.4)
        lilyPad(px + 0.28, 0.08, pz - 0.15, 0.24, 2.2)
        lilyPad(px + 0.05, 0.08, pz + 0.45, 0.14, 4.0)
        for (i in 0 until 6) {
            val angle = i / 6.0 * PI * 2
            ball(0xffb3c7, 0.05, v(px + 0.28 + cos(angle) * 0.06, 0.11, pz - 0.15 + sin(angle) * 0.06), scale = v(1.0, 0.6, 1.0))
        }
        ball(0xffd23f, 0.035, v(px + 0.28, 0.13, pz - 0.15))
        for ((dx, dz, height) in listOf(Triple(-0.55, -0.45, 0.8), Triple(-0.4, -0.6, 0.62), Triple(-0.68, -0.25, 0.55))) {
            rod(0x3f9a3c, 0.018, height, v(px + dx, height / 2, pz + dz))
            capsule(0x8a5a33, 0.04, 0.14, v(px + dx, height - 0.05, pz + dz))
        }

        // A big drum on the right, with two sticks on top.
        val dx = 2.2
        val dz = 0.2
        cylinder(0x2b55a8, 0.38, 0.38, 0.5, 14, v(dx, 0.25, dz))
        cylinder(0xfff6e0, 0.39, 0.39, 0.025, 14, v(dx, 0.51, dz))
        for (y in listOf(0.03, 0.47)) torus(0xffd23f, 0.385, 0.022, 4, 16, v(dx, y, dz), rotation = v(PI / 2, 0.0, 0.0))
        for ((ddz, turn) in listOf(
            -0.08 to 0.3,
            0.08 to -0.25,
        )) {
            rod(WOOD, 0.016, 0.5, v(dx, 0.55, dz + ddz), rotation = v(0.0, turn, PI / 2))
        }
        lilyPad(1.7, 0.02, 1.15, 0.22, 1.0)
        flowerPot(2.45, 1.2, listOf(0xffb3c7, 0xffffff, 0xffd23f, 0xffb3c7, 0xffffff))

        movers += floatingNote(v(-0.75, COUNTER_TOP + 0.55, 0.6), 0xe8553e, 0.0)
        movers += floatingNote(v(-2.0, 1.05, 0.3), 0x3b82f6, 2.1)
        movers += floatingNote(v(2.2, 1.15, 0.2), 0x8e5bd0, 4.2)
        buntingPair(listOf(0x4fbf4a, 0xf5c518, 0x3b8beb, 0xe8553e), 0x2e9e6a)
        fairyLights(listOf(0x4fbf4a, 0xf5c518, 0x3b8beb, 0xe8553e, 0x9b5de5))
        hangingLantern()
    }

    // --- Parrot: words in the practice language ------------------------------------------------------------------

    /** A flag's cloth: [stripes] are (colour, top, height) across, [cross] an optional upright (colour, left, width). */
    private class FlagCloth(
        val background: Int,
        val stripes: List<Triple<Int, Double, Double>>,
        val cross: Triple<Int, Double, Double>? = null,
    )

    private val GERMAN_FLAG = FlagCloth(0x1f1f1f, listOf(Triple(0xdd2b1f, 0.113, 0.114), Triple(0xffce00, 0.227, 0.113)))
    private val SWEDISH_FLAG = FlagCloth(0x006aa7, listOf(Triple(0xfecc00, 0.136, 0.068)), Triple(0xfecc00, 0.17, 0.068))

    /** A flag that waves on a pole at [at]: the cloth turns a little around the pole; [side] is where it flies. */
    private fun wavingFlag(at: Vec3, side: Double, flag: FlagCloth, phase: Double): Mover {
        val width = 0.54
        val height = 0.34
        val cloth = Parts().apply {
            box(flag.background, width, height, 0.02, v(side * width / 2, 0.0, 0.0))
            for ((color, top, size) in flag.stripes) box(color, width, size, 0.026, v(side * width / 2, height / 2 - top - size / 2, 0.0))
            flag.cross?.let { (color, left, size) -> box(color, size, height, 0.03, v(side * (left + size / 2), 0.0, 0.0)) }
        }
        return Mover(cloth) { time -> Affine.compose(at, v(sin(time * 2.6 + phase) * 0.05, sin(time * 1.8 + phase) * 0.25, 0.0)) }
    }

    /** A word card lying on the counter, its picture on top. */
    private fun Parts.wordCard(region: DecorAtlas.Region, x: Double, y: Double, z: Double, rotationY: Double) =
        group(v(x, y, z), v(0.0, rotationY, 0.0)) {
            box(0xfaf5ec, 0.3, 0.02, 0.3, v(0.0, 0.01, 0.0))
            picture(region, 0.28, 0.28, v(0.0, 0.021, 0.0), rotation = v(-PI / 2, 0.0, 0.0))
        }

    /** A banana for the parrot: a bent row of little yellow pieces. */
    private fun Parts.banana(x: Double, y: Double, z: Double, rotationY: Double) = group(v(x, y, z), v(0.0, rotationY, 0.0)) {
        for (i in 0 until 4) {
            val angle = -0.6 + i * 0.4
            capsule(0xf7d038, 0.035, 0.07, v(sin(angle) * 0.14, cos(angle) * 0.06, 0.0), rotation = v(0.0, 0.0, -angle - PI / 2))
        }
        sphere(0x6b4a2e, 0.025, v(sin(-0.8) * 0.16, 0.02, 0.0), segments = 5, rings = 4)
    }

    /** A palm in a pot, with big drooping leaves. */
    private fun Parts.pottedPalm(x: Double, z: Double) {
        cylinder(0xc8643c, 0.24, 0.18, 0.34, 8, v(x, 0.17, z))
        cylinder(0xd97a4e, 0.26, 0.26, 0.06, 8, v(x, 0.34, z))
        for (i in 0 until 5) {
            cylinder(
                if (i % 2 ==
                    1
                ) {
                    0x8a5a33
                } else {
                    0x9e6b3f
                },
                0.06 - i * 0.006,
                0.07 - i * 0.006,
                0.26,
                6,
                v(x + i * 0.02, 0.48 + i * 0.25, z),
            )
        }
        val top = v(x + 0.1, 1.72, z)
        for (i in 0 until 6) {
            val angle = i / 6.0 * PI * 2
            ball(
                if (i % 2 == 1) 0x3fae5a else 0x2f9e57,
                0.2,
                v(top.x + cos(angle) * 0.32, top.y - 0.08, top.z + sin(angle) * 0.32),
                scale = v(2.2, 0.25, 0.7),
                rotation = v(0.0, -angle, -0.45),
                detail = 0,
            )
        }
        ball(0x6b4a2e, 0.07, v(top.x - 0.05, top.y - 0.12, top.z + 0.08))
        ball(0x6b4a2e, 0.07, v(top.x + 0.07, top.y - 0.14, top.z + 0.05))
    }

    private fun Parts.parrot(movers: MutableList<Mover>) {
        signOnRoof(DecorAtlas.parrotSign)
        counterPictures(listOf(DecorAtlas.flagDe, DecorAtlas.cardDog, DecorAtlas.flagSv), 0.46, 0.66, -0.66)

        // Word cards on the counter, a little pile on the left and one on the right.
        wordCard(DecorAtlas.cardApple, -0.98, COUNTER_TOP, 0.58, 0.25)
        wordCard(DecorAtlas.cardDog, -0.94, COUNTER_TOP + 0.02, 0.62, -0.2)
        wordCard(DecorAtlas.cardApple, 0.62, COUNTER_TOP, 0.7, -0.15)
        banana(0.98, COUNTER_TOP + 0.05, 0.55, 0.4)

        // A parrot's play stand on the right: a T-perch with a hanging ring.
        val px = 2.15
        val pz = -0.35
        cylinder(WOOD_DARK, 0.3, 0.34, 0.08, 10, v(px, 0.04, pz))
        rod(WOOD, 0.04, 1.7, v(px, 0.85, pz))
        rod(WOOD, 0.035, 0.9, v(px, 1.7, pz), axis = 'x')
        rod(WOOD, 0.03, 0.55, v(px, 1.15, pz), axis = 'x')
        for (side in listOf(-1.0, 1.0)) ball(if (side < 0) 0xe2362b else 0x2f7fd8, 0.05, v(px + side * 0.45, 1.7, pz))
        rod(0x9a9a9a, 0.008, 0.36, v(px + 0.3, 1.52, pz))
        torus(0xf7c531, 0.13, 0.018, 5, 16, v(px + 0.3, 1.21, pz))
        cylinder(0x2f7fd8, 0.14, 0.12, 0.08, 10, v(px - 0.25, 1.2, pz))

        pottedPalm(-2.2, -0.3)
        flowerPot(1.65, 1.15, listOf(0xe2362b, 0xf7c531, 0x2f7fd8, 0xffffff, 0xe2362b))

        buntingPair(listOf(0xe2362b, 0xf7c531, 0x2f7fd8, 0x3fae5a), 0xf2e8d5)
        movers += wavingFlag(v(-2.05, 1.98, 1.15), -1.0, GERMAN_FLAG, 0.0)
        movers += wavingFlag(v(2.05, 1.98, 1.15), 1.0, SWEDISH_FLAG, 1.3)
        fairyLights(listOf(0xe2362b, 0xf7c531, 0x2f7fd8, 0x3fae5a))
        hangingLantern()
    }
}
