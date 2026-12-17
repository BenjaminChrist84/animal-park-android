package io.github.benjaminchrist84.animalpark.feature.bee.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import io.github.benjaminchrist84.animalpark.feature.bee.logic.Shape
import io.github.benjaminchrist84.animalpark.feature.bee.logic.ShapeColor
import kotlin.math.min

// The drawings of the bee's mini-game, translated from the web app's SVG (`beeShapes.js`, `bee.css`):
// the shapes, the honeycomb cells, the bee herself and the meadow's flowers.

internal val Honey = Color(0xFFF5A524)
internal val HoneyLight = Color(0xFFFFE08A)
internal val HoneyDark = Color(0xFFB5751A)
internal val TileShadow = Color(0xFFE6B450)
internal val BeeInk = Color(0xFF3A2B1F)
internal val FeedbackInk = Color(0xFF8A4F00)
internal val FocusBlue = Color(0xFF3A86FF)
internal val RightGreen = Color(0xFF3CCF8E)

/** Fill and edge colour of each shape colour. */
internal fun ShapeColor.fill(): Color = when (this) {
    ShapeColor.RED -> Color(0xFFFF5D73)
    ShapeColor.BLUE -> Color(0xFF4D9BFF)
    ShapeColor.GREEN -> Color(0xFF3CCF8E)
    ShapeColor.PURPLE -> Color(0xFFA974FF)
    ShapeColor.ORANGE -> Color(0xFFFF9B4A)
    ShapeColor.PINK -> Color(0xFFFF7EC1)
}

internal fun ShapeColor.edge(): Color = when (this) {
    ShapeColor.RED -> Color(0xFFD93A52)
    ShapeColor.BLUE -> Color(0xFF2A6FD6)
    ShapeColor.GREEN -> Color(0xFF1F9C64)
    ShapeColor.PURPLE -> Color(0xFF7A45D6)
    ShapeColor.ORANGE -> Color(0xFFE0701D)
    ShapeColor.PINK -> Color(0xFFE0529C)
}

private val pathCache = HashMap<String, Path>()

/** An SVG path, parsed once. */
internal fun svgPath(d: String): Path = pathCache.getOrPut(d) { PathParser().parsePathString(d).toPath() }

/** The path of [shape] centred at [x], [y], [w] × [h] large and turned by [r] degrees (web `placeShape`). */
internal fun placedShape(shape: Shape, x: Float, y: Float, w: Float, h: Float, r: Float): Path {
    val path = Path()
    path.addPath(svgPath(SHAPE_PATHS.getValue(shape)))
    val matrix = Matrix()
    matrix.translate(x, y)
    matrix.rotateZ(r)
    matrix.scale(w / 100f, h / 100f)
    path.transform(matrix)
    return path
}

/** Draws [block] in a view box at [left], [top] of [width] × [height], fitted into the canvas. */
internal fun DrawScope.inViewBox(left: Float, top: Float, width: Float, height: Float, block: DrawScope.(scale: Float) -> Unit) {
    val scale = min(size.width / width, size.height / height)
    val dx = (size.width - width * scale) / 2
    val dy = (size.height - height * scale) / 2
    withTransform({
        translate(dx - left * scale, dy - top * scale)
        scale(scale, scale, pivot = Offset.Zero)
    }) { block(scale) }
}

/**
 * A coloured, slightly shiny shape (web `shapePiece`), in the current coordinates. [edgeWidth] is in those
 * coordinates too, so callers pass a screen width divided by their scale (the web's non-scaling stroke).
 */
internal fun DrawScope.shapePiece(
    shape: Shape,
    color: ShapeColor,
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    r: Float,
    edgeWidth: Float,
    alpha: Float = 1f,
) {
    val path = placedShape(shape, x, y, w, h, r)
    drawPath(path, color.fill(), alpha = alpha)
    drawPath(path, color.edge(), alpha = alpha, style = Stroke(edgeWidth, join = StrokeJoin.Round))
    val bounds = path.getBounds()
    drawPath(
        path,
        Brush.linearGradient(
            0f to Color.White.copy(alpha = 0.5f),
            0.45f to Color.White.copy(alpha = 0f),
            start = bounds.topLeft,
            end = Offset(bounds.left + bounds.width * 0.4f, bounds.bottom),
        ),
        alpha = alpha,
    )
}

/**
 * A standalone picture of one shape for buttons and the big display (web `shapeIcon`): a view box of
 * −60…60 fitted into the canvas. With [w] and [h] the shape keeps those proportions.
 */
internal fun DrawScope.shapeIcon(
    shape: Shape,
    color: ShapeColor,
    small: Boolean = false,
    r: Float = 0f,
    w: Float? = null,
    h: Float? = null,
    alpha: Float = 1f,
) {
    val (aw, ah) = if (w != null && h != null) {
        val m = maxOf(w, h)
        (w / m).toDouble() to (h / m).toDouble()
    } else {
        SHAPE_ASPECT.getValue(shape)
    }
    val scale = if (small) SMALL_SCALE else 1.0
    inViewBox(-60f, -60f, 120f, 120f) { s ->
        shapePiece(shape, color, 0f, 0f, (100 * aw * scale).toFloat(), (100 * ah * scale).toFloat(), r, strokeIn(3f, s), alpha)
    }
}

/** The width in px of a stroke of [dp] in a scope that is scaled by [scale]. */
internal fun DrawScope.strokeIn(dp: Float, scale: Float): Float = dp * density / scale

private fun points(list: List<Pair<Double, Double>>): Path = Path().apply {
    list.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x.toFloat(), y.toFloat()) else lineTo(x.toFloat(), y.toFloat()) }
    close()
}

private val hexPaths = HashMap<Double, Path>()

/** A pointy-top hexagon of [radius] around 0, 0. */
internal fun hexPath(radius: Double): Path = hexPaths.getOrPut(radius) { points(hexPoints(radius)) }

/**
 * A honeycomb cell with its hole at [cx], [cy] (web `sortBoard`): honey hexagon, shine and the hole of [shape].
 * [glow] 0…1 brightens the edge (a piece is in hand), [focus] marks the keyboard focus.
 */
internal fun DrawScope.honeycombCell(cx: Float, cy: Float, radius: Float, scale: Float, hole: Path, glow: Float, focus: Boolean) {
    withTransform({ translate(cx, cy) }) {
        val hex = hexPath(radius.toDouble())
        drawPath(hex, Brush.verticalGradient(listOf(Color(0xFFFFE08A), Color(0xFFF7B52C)), startY = -radius, endY = radius))
        val edge = if (focus) FocusBlue else lerp(Color(0xFFE39B1A), Color.White, glow)
        drawPath(hex, edge, style = Stroke(if (focus) 8f else 5f, join = StrokeJoin.Round))
        drawPath(hexPath(radius * 0.8), Color.White.copy(alpha = 0.5f), style = Stroke(3f, join = StrokeJoin.Round))
        val bounds = hole.getBounds()
        drawPath(
            hole,
            Brush.radialGradient(
                listOf(Color(0xFF8A5410), Color(0xFFB9761C)),
                center = Offset(bounds.center.x, bounds.top + bounds.height * 0.35f),
                radius = maxOf(bounds.width, bounds.height, 1f) * 0.7f,
            ),
        )
        drawPath(hole, Color(0xFF6B3F08), style = Stroke(strokeIn(2.5f, scale), join = StrokeJoin.Round))
    }
}

internal fun lerp(a: Color, b: Color, t: Float): Color = Color(
    red = a.red + (b.red - a.red) * t,
    green = a.green + (b.green - a.green) * t,
    blue = a.blue + (b.blue - a.blue) * t,
    alpha = a.alpha + (b.alpha - a.alpha) * t,
)

// --- The bee ----------------------------------------------------------------------

private fun DrawScope.ellipse(cx: Float, cy: Float, rx: Float, ry: Float, color: Color, alpha: Float = 1f) =
    drawOval(color, Offset(cx - rx, cy - ry), Size(rx * 2, ry * 2), alpha = alpha)

private fun DrawScope.ellipseLine(cx: Float, cy: Float, rx: Float, ry: Float, color: Color, width: Float) =
    drawOval(color, Offset(cx - rx, cy - ry), Size(rx * 2, ry * 2), style = Stroke(width))

private fun DrawScope.wing(cx: Float, cy: Float, rx: Float, ry: Float, angle: Float, flap: Float) {
    rotate(angle, Offset(cx, cy)) {
        // The wing flaps around its lower end (web `bee-flap`).
        withTransform({ scale(1 - 0.08f * flap, 1 - 0.3f * flap, Offset(cx, cy + ry)) }) {
            ellipse(cx, cy, rx, ry, Color(0xD9E1F3FF))
            ellipseLine(cx, cy, rx, ry, Color(0xFF8CC4F0), 2f)
        }
    }
}

/** The bee: round body with stripes, big eyes and flapping wings (web `beeCharacter`, view box 120 × 110). */
internal fun DrawScope.beeCharacter(flap: Float) {
    inViewBox(0f, 0f, 120f, 110f) {
        wing(70f, 30f, 18f, 26f, 25f, flap)
        drawPath(svgPath("M 98 64 L 116 70 L 98 76 Z"), BeeInk)
        ellipse(70f, 70f, 32f, 26f, Color(0xFFFFD23F))
        ellipseLine(70f, 70f, 32f, 26f, BeeInk, 3f)
        drawPath(svgPath("M 68 45 Q 60 70 68 95 L 78 95 Q 70 70 78 45 Z"), BeeInk)
        drawPath(svgPath("M 86 49 Q 80 70 86 91 L 94 87 Q 89 70 94 53 Z"), BeeInk)
        wing(56f, 30f, 17f, 25f, -15f, 1 - flap)
        drawCircle(Color(0xFFFFD23F), 26f, Offset(38f, 60f))
        drawCircle(BeeInk, 26f, Offset(38f, 60f), style = Stroke(3f))
        val round = Stroke(3f, cap = StrokeCap.Round)
        drawPath(svgPath("M 30 37 Q 24 20 14 16"), BeeInk, style = round)
        drawPath(svgPath("M 44 35 Q 48 18 58 12"), BeeInk, style = round)
        drawCircle(BeeInk, 5f, Offset(14f, 16f))
        drawCircle(BeeInk, 5f, Offset(58f, 12f))
        for (x in listOf(29f, 47f)) {
            ellipse(x, 56f, 7f, 9f, Color.White)
            ellipseLine(x, 56f, 7f, 9f, BeeInk, 2f)
            drawCircle(BeeInk, 4.2f, Offset(x + 1, 58f))
            drawCircle(Color.White, 1.5f, Offset(x + 2.5f, 56f))
        }
        ellipse(21f, 70f, 5f, 3.2f, Color(0xFFFF8FA3), 0.8f)
        ellipse(55f, 70f, 5f, 3.2f, Color(0xFFFF8FA3), 0.8f)
        drawPath(svgPath("M 31 71 Q 38 79 45 71"), BeeInk, style = round)
    }
}

/** A small flower of the meadow (web `flower`, view box −30 −30 60 90). */
internal fun DrawScope.meadowFlower(petal: Color) {
    inViewBox(-30f, -30f, 60f, 90f) {
        drawPath(svgPath("M 0 10 Q 4 35 0 58"), Color(0xFF3C9D4E), style = Stroke(4f))
        drawPath(svgPath("M 1 38 Q 16 26 22 32 Q 14 42 1 38 Z"), Color(0xFF4CB860))
        for (i in 0 until 6) rotate(i * 60f, Offset.Zero) { ellipse(0f, -14f, 9f, 13f, petal) }
        drawCircle(Color(0xFFFFCF3A), 9f, Offset.Zero)
        drawCircle(Color(0xFFE8A317), 9f, Offset.Zero, style = Stroke(2f))
    }
}
