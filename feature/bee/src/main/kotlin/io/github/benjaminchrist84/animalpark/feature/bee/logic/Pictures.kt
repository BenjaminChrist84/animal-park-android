package io.github.benjaminchrist84.animalpark.feature.bee.logic

import io.github.benjaminchrist84.animalpark.core.domain.pick
import io.github.benjaminchrist84.animalpark.core.domain.shuffled
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

// Tasks of the "build a picture" variant (web `pictures.js`): shapes go into the outlines of a simple picture.
// Pictures live in a 100 × 100 box. Each part is a shape centred at x, y, w wide and h high, turned by r degrees
// clockwise. Later parts lie on top of earlier ones.

private fun part(shape: Shape, x: Number, y: Number, w: Number, h: Number, color: ShapeColor, r: Number = 0) =
    PicturePart(shape, x.toDouble(), y.toDouble(), w.toDouble(), h.toDouble(), color, r.toDouble())

private val sunRays = List(6) { i ->
    val angle = i * 60.0
    val rad = angle * PI / 180
    part(Shape.TRIANGLE, 50 + 34 * sin(rad), 50 - 34 * cos(rad), 18, 16, ShapeColor.ORANGE, angle)
}

private val C = Shape.CIRCLE
private val T = Shape.TRIANGLE
private val S = Shape.SQUARE
private val R = Shape.RECTANGLE
private val O = Shape.OVAL
private val H = Shape.HEART

enum class Picture(val id: String, val parts: List<PicturePart>) {
    HOUSE("house", listOf(part(S, 50, 66, 46, 46, ShapeColor.ORANGE), part(T, 50, 30, 64, 28, ShapeColor.RED))),
    ICE_CREAM("iceCream", listOf(part(T, 50, 66, 34, 50, ShapeColor.ORANGE, 180), part(C, 50, 30, 38, 38, ShapeColor.PINK))),
    SNOWMAN(
        "snowman",
        listOf(
            part(C, 50, 74, 42, 42, ShapeColor.BLUE),
            part(C, 50, 42, 30, 30, ShapeColor.BLUE),
            part(C, 50, 18, 22, 22, ShapeColor.BLUE),
        ),
    ),
    TREE(
        "tree",
        listOf(
            part(R, 50, 84, 16, 24, ShapeColor.ORANGE),
            part(T, 50, 56, 60, 36, ShapeColor.GREEN),
            part(T, 50, 30, 46, 30, ShapeColor.GREEN),
        ),
    ),
    FISH(
        "fish",
        listOf(
            part(O, 42, 50, 58, 40, ShapeColor.ORANGE),
            part(T, 82, 50, 34, 26, ShapeColor.RED, -90),
            part(C, 28, 44, 14, 14, ShapeColor.BLUE),
        ),
    ),
    BOAT(
        "boat",
        listOf(
            part(R, 50, 76, 70, 16, ShapeColor.RED),
            part(T, 42, 46, 38, 44, ShapeColor.BLUE),
            part(T, 70, 52, 22, 32, ShapeColor.PURPLE),
            part(C, 84, 16, 18, 18, ShapeColor.ORANGE),
        ),
    ),
    CAR(
        "car",
        listOf(
            part(R, 50, 58, 76, 22, ShapeColor.RED),
            part(S, 46, 35, 24, 24, ShapeColor.BLUE),
            part(C, 28, 72, 20, 20, ShapeColor.PURPLE),
            part(C, 72, 72, 20, 20, ShapeColor.PURPLE),
        ),
    ),
    ROCKET(
        "rocket",
        listOf(
            part(R, 50, 54, 26, 46, ShapeColor.BLUE),
            part(T, 50, 22, 26, 20, ShapeColor.RED),
            part(T, 30, 72, 16, 22, ShapeColor.ORANGE),
            part(T, 70, 72, 16, 22, ShapeColor.ORANGE),
            part(C, 50, 46, 14, 14, ShapeColor.PINK),
        ),
    ),
    BEE(
        "bee",
        listOf(
            part(O, 52, 58, 50, 34, ShapeColor.ORANGE),
            part(C, 22, 52, 24, 24, ShapeColor.ORANGE),
            part(O, 42, 32, 28, 18, ShapeColor.BLUE, -25),
            part(O, 62, 30, 28, 18, ShapeColor.BLUE, 25),
            part(T, 84, 58, 18, 16, ShapeColor.RED, 90),
        ),
    ),
    FLOWER(
        "flower",
        listOf(
            part(R, 50, 81, 12, 34, ShapeColor.GREEN),
            part(H, 50, 16, 22, 22, ShapeColor.PINK),
            part(H, 29, 37, 22, 22, ShapeColor.PINK, -90),
            part(H, 71, 37, 22, 22, ShapeColor.PINK, 90),
            part(H, 50, 58, 22, 22, ShapeColor.PINK, 180),
            part(C, 50, 37, 20, 20, ShapeColor.ORANGE),
        ),
    ),
    CASTLE(
        "castle",
        listOf(
            part(S, 50, 66, 40, 40, ShapeColor.PURPLE),
            part(R, 21, 64, 18, 44, ShapeColor.BLUE),
            part(R, 79, 64, 18, 44, ShapeColor.BLUE),
            part(T, 21, 32, 22, 20, ShapeColor.RED),
            part(T, 79, 32, 22, 20, ShapeColor.RED),
            part(T, 50, 36, 32, 20, ShapeColor.RED),
            part(R, 50, 76, 14, 20, ShapeColor.ORANGE),
        ),
    ),
    SUN("sun", listOf(part(C, 50, 50, 40, 40, ShapeColor.ORANGE)) + sunRays),
    TRAIN(
        "train",
        listOf(
            part(R, 30, 60, 40, 24, ShapeColor.RED),
            part(S, 20, 38, 20, 20, ShapeColor.BLUE),
            part(R, 40, 40, 10, 16, ShapeColor.PURPLE),
            part(R, 74, 62, 36, 20, ShapeColor.GREEN),
            part(C, 18, 78, 16, 16, ShapeColor.PURPLE),
            part(C, 40, 78, 16, 16, ShapeColor.PURPLE),
            part(C, 64, 78, 16, 16, ShapeColor.PURPLE),
            part(C, 84, 78, 16, 16, ShapeColor.PURPLE),
        ),
    ),
}

object Pictures {
    fun createTask(settings: BeeStepSettings, random: Random): BuildTask {
        val build = settings.build
        // Pictures of the right size made only of the shapes the child knows on this step.
        val names = Picture.entries.filter { picture ->
            picture.parts.size in build.pieces && picture.parts.all { it.shape in settings.shapes }
        }
        val picture = random.pick(names)
        // Mirroring makes the same picture feel new; the sun and the snowman look the same anyway.
        val mirror = random.nextDouble() < 0.5
        val slots = picture.parts.map { if (mirror) it.copy(x = 100 - it.x, r = -it.r) else it }

        fun turned(slot: PicturePart) = build.rotate && slot.shape !in BeeShapes.ROUND_SHAPES
        val pieces = slots.mapIndexed { i, slot ->
            Piece(
                id = "p$i",
                shape = slot.shape,
                color = slot.color,
                w = slot.w,
                h = slot.h,
                r = if (turned(slot)) slot.r + random.pick(Honeycomb.TRAY_TURNS) else slot.r,
            )
        }.toMutableList()
        val used = slots.map { it.shape }.toSet()
        val spare = settings.shapes.filter { it !in used }
        random.sample(spare, build.extras).forEachIndexed { i, shape ->
            // Extra pieces have no slot, so they keep the shape's own proportions (no w and h).
            pieces += Piece(
                id = "x$i",
                shape = shape,
                color = random.pick(BeeShapes.COLORS),
                r = if (build.rotate) random.pick(Honeycomb.TRAY_TURNS) else 0.0,
            )
        }
        return BuildTask(picture, build.silhouette, slots, random.shuffled(pieces))
    }
}

/** One task of the bee's mini-game for a variant and a difficulty step (web `tasks.js`). */
fun createBeeTask(variant: BeeVariant, step: Int, random: Random): BeeTask {
    val settings = BeeSteps.settingsFor(step)
    return when (variant) {
        BeeVariant.HONEYCOMB -> Honeycomb.createTask(settings, random)
        BeeVariant.PATTERN -> Patterns.createTask(settings, random)
        BeeVariant.BUILD -> Pictures.createTask(settings, random)
    }
}
