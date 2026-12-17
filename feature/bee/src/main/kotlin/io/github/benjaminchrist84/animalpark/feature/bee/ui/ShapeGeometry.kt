package io.github.benjaminchrist84.animalpark.feature.bee.ui

import io.github.benjaminchrist84.animalpark.feature.bee.logic.Shape
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// The geometry of the shapes, translated from the web app's `beeShapes.js`. Every shape lives in a 100 × 100 box
// around 0, 0 and is stretched to its size. The SVG path data draws them; the outlines (polygons) find taps.

private fun polygon(corners: Int, radius: Double, start: Double): List<Pair<Double, Double>> = List(corners) { i ->
    val angle = (start + 360.0 / corners * i) * PI / 180
    radius * cos(angle) to radius * sin(angle)
}

private val starPoints = List(10) { i ->
    val radius = if (i % 2 == 0) 50.0 else 21.0
    val angle = (-90.0 + 36 * i) * PI / 180
    radius * cos(angle) to radius * sin(angle)
}

private fun pathOf(points: List<Pair<Double, Double>>): String =
    "M " + points.joinToString(" L ") { (x, y) -> "%.2f %.2f".format(java.util.Locale.ROOT, x, y) } + " Z"

private const val CIRCLE_PATH = "M -50 0 A 50 50 0 1 0 50 0 A 50 50 0 1 0 -50 0 Z"
private const val HEART_PATH =
    "M 0 46 C -12 36 -50 14 -50 -14 C -50 -34 -36 -46 -22 -46 C -10 -46 -2 -38 0 -30 " +
        "C 2 -38 10 -46 22 -46 C 36 -46 50 -34 50 -14 C 50 14 12 36 0 46 Z"

/** SVG path data of each shape. */
internal val SHAPE_PATHS: Map<Shape, String> = mapOf(
    Shape.CIRCLE to CIRCLE_PATH,
    Shape.OVAL to CIRCLE_PATH,
    Shape.TRIANGLE to "M 0 -50 L 50 50 L -50 50 Z",
    Shape.SQUARE to "M -50 -50 H 50 V 50 H -50 Z",
    Shape.RECTANGLE to "M -50 -50 H 50 V 50 H -50 Z",
    Shape.RHOMBUS to "M 0 -50 L 50 0 L 0 50 L -50 0 Z",
    Shape.PENTAGON to pathOf(polygon(5, 52.0, -90.0)),
    Shape.HEXAGON to pathOf(polygon(6, 50.0, 0.0)),
    Shape.STAR to pathOf(starPoints),
    Shape.HEART to HEART_PATH,
)

/** Width and height of a shape on its own, as a share of its box. */
internal val SHAPE_ASPECT: Map<Shape, Pair<Double, Double>> = mapOf(
    Shape.CIRCLE to (1.0 to 1.0),
    Shape.OVAL to (1.0 to 0.66),
    Shape.TRIANGLE to (1.0 to 0.88),
    Shape.SQUARE to (0.9 to 0.9),
    Shape.RECTANGLE to (1.0 to 0.56),
    Shape.RHOMBUS to (0.68 to 1.0),
    Shape.PENTAGON to (1.0 to 0.95),
    Shape.HEXAGON to (1.0 to 0.87),
    Shape.STAR to (1.0 to 0.96),
    Shape.HEART to (1.0 to 0.92),
)

internal const val SMALL_SCALE = 0.58

/** The corners of a pointy-top hexagon around 0, 0. */
internal fun hexPoints(radius: Double): List<Pair<Double, Double>> = polygon(6, radius, -90.0)

private fun cubic(
    from: Pair<Double, Double>,
    c1: Pair<Double, Double>,
    c2: Pair<Double, Double>,
    to: Pair<Double, Double>,
): List<Pair<Double, Double>> = (1..8).map { step ->
    val t = step / 8.0
    val u = 1 - t
    val x = u * u * u * from.first + 3 * u * u * t * c1.first + 3 * u * t * t * c2.first + t * t * t * to.first
    val y = u * u * u * from.second + 3 * u * u * t * c1.second + 3 * u * t * t * c2.second + t * t * t * to.second
    x to y
}

private val heartOutline: List<Pair<Double, Double>> = buildList {
    val curves = listOf(
        listOf(0.0 to 46.0, -12.0 to 36.0, -50.0 to 14.0, -50.0 to -14.0),
        listOf(-50.0 to -14.0, -50.0 to -34.0, -36.0 to -46.0, -22.0 to -46.0),
        listOf(-22.0 to -46.0, -10.0 to -46.0, -2.0 to -38.0, 0.0 to -30.0),
        listOf(0.0 to -30.0, 2.0 to -38.0, 10.0 to -46.0, 22.0 to -46.0),
        listOf(22.0 to -46.0, 36.0 to -46.0, 50.0 to -34.0, 50.0 to -14.0),
        listOf(50.0 to -14.0, 50.0 to 14.0, 12.0 to 36.0, 0.0 to 46.0),
    )
    add(0.0 to 46.0)
    for ((a, b, c, d) in curves) addAll(cubic(a, b, c, d))
}

/** A polygon around each shape, for finding taps. */
private val OUTLINES: Map<Shape, List<Pair<Double, Double>>> = mapOf(
    Shape.CIRCLE to polygon(40, 50.0, 0.0),
    Shape.OVAL to polygon(40, 50.0, 0.0),
    Shape.TRIANGLE to listOf(0.0 to -50.0, 50.0 to 50.0, -50.0 to 50.0),
    Shape.SQUARE to listOf(-50.0 to -50.0, 50.0 to -50.0, 50.0 to 50.0, -50.0 to 50.0),
    Shape.RECTANGLE to listOf(-50.0 to -50.0, 50.0 to -50.0, 50.0 to 50.0, -50.0 to 50.0),
    Shape.RHOMBUS to listOf(0.0 to -50.0, 50.0 to 0.0, 0.0 to 50.0, -50.0 to 0.0),
    Shape.PENTAGON to polygon(5, 52.0, -90.0),
    Shape.HEXAGON to polygon(6, 50.0, 0.0),
    Shape.STAR to starPoints,
    Shape.HEART to heartOutline,
)

/** Ray casting: whether [x], [y] lies inside [points]. */
internal fun polygonContains(points: List<Pair<Double, Double>>, x: Double, y: Double): Boolean {
    var inside = false
    var j = points.lastIndex
    for (i in points.indices) {
        val (xi, yi) = points[i]
        val (xj, yj) = points[j]
        if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) inside = !inside
        j = i
    }
    return inside
}

/** Whether [px], [py] lies inside [shape] placed at [x], [y] with size [w] × [h], turned by [r] degrees. */
internal fun shapeContains(shape: Shape, x: Double, y: Double, w: Double, h: Double, r: Double, px: Double, py: Double): Boolean {
    val rad = -r * PI / 180
    val dx = px - x
    val dy = py - y
    val lx = (dx * cos(rad) - dy * sin(rad)) / (w / 100)
    val ly = (dx * sin(rad) + dy * cos(rad)) / (h / 100)
    return polygonContains(OUTLINES.getValue(shape), lx, ly)
}
