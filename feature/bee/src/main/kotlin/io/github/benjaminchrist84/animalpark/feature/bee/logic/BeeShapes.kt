package io.github.benjaminchrist84.animalpark.feature.bee.logic

import io.github.benjaminchrist84.animalpark.core.domain.shuffled
import kotlin.random.Random

// The shapes of the bee's mini-game and small helpers shared by its task generators (web `shapes.js`).
// How a shape looks is up to the view (`ui/BeeArt.kt`); here are only the facts.

enum class Shape(val id: String) {
    CIRCLE("circle"),
    TRIANGLE("triangle"),
    SQUARE("square"),
    RECTANGLE("rectangle"),
    STAR("star"),
    HEART("heart"),
    PENTAGON("pentagon"),
    HEXAGON("hexagon"),
    OVAL("oval"),
    RHOMBUS("rhombus"),
}

/** Bright, clearly different colours; honey yellow is the background, so it is left out. */
enum class ShapeColor(val id: String) {
    RED("red"),
    BLUE("blue"),
    GREEN("green"),
    PURPLE("purple"),
    ORANGE("orange"),
    PINK("pink"),
}

enum class ShapeSize(val id: String) {
    BIG("big"),
    SMALL("small"),
}

object BeeShapes {
    val SHAPES: List<Shape> = Shape.entries

    /** Corners as children count them. Star and heart are left out of corner tasks. */
    val CORNERS: Map<Shape, Int> = mapOf(
        Shape.CIRCLE to 0,
        Shape.OVAL to 0,
        Shape.TRIANGLE to 3,
        Shape.SQUARE to 4,
        Shape.RECTANGLE to 4,
        Shape.RHOMBUS to 4,
        Shape.PENTAGON to 5,
        Shape.HEXAGON to 6,
    )

    /** Shapes that look the same after any turn; turning them shows nothing. */
    val ROUND_SHAPES: Set<Shape> = setOf(Shape.CIRCLE)

    val COLORS: List<ShapeColor> = ShapeColor.entries
}

/** [count] different entries of [list] in random order (web `sample`). */
internal fun <T> Random.sample(list: List<T>, count: Int): List<T> = shuffled(list).take(count)
