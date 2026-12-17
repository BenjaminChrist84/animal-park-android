package io.github.benjaminchrist84.animalpark.feature.beaver.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import io.github.benjaminchrist84.animalpark.feature.beaver.logic.BeaverPicture
import io.github.benjaminchrist84.animalpark.feature.beaver.logic.FIELD_HEIGHT
import io.github.benjaminchrist84.animalpark.feature.beaver.logic.FIELD_WIDTH
import io.github.benjaminchrist84.animalpark.feature.beaver.logic.PieceEdges
import io.github.benjaminchrist84.animalpark.feature.beaver.logic.Shape
import io.github.benjaminchrist84.animalpark.feature.beaver.logic.TAB_SIZE
import io.github.benjaminchrist84.animalpark.feature.beaver.logic.pictureById
import kotlin.math.hypot
import kotlin.math.min

// Drawing for the beaver's puzzles (web `beaverArt.js`): the scenes of `BeaverPictures.kt` in a bitmap, and the
// outline of a puzzle piece with its tabs and holes.

/** The pictures are drawn once at this size (px); pieces and the frame take their parts. */
internal const val PICTURE_WIDTH = 1200
internal const val PICTURE_HEIGHT = 900

/** A CSS colour `#rrggbb` as a [Color]. */
internal fun cssColor(hex: String): Color = Color(0xFF000000 or hex.removePrefix("#").toLong(16))

/** The picture [id] drawn into a bitmap of [PICTURE_WIDTH] × [PICTURE_HEIGHT], once per picture. */
@Composable
internal fun rememberPicture(id: String): ImageBitmap {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    return remember(id) { renderPicture(pictureById(id), measurer) }
}

/** Web `renderPicture`: the background shapes, then the emoji on top. */
internal fun renderPicture(picture: BeaverPicture, measurer: TextMeasurer): ImageBitmap {
    val bitmap = ImageBitmap(PICTURE_WIDTH, PICTURE_HEIGHT)
    val size = Size(PICTURE_WIDTH.toFloat(), PICTURE_HEIGHT.toFloat())
    val unit = PICTURE_WIDTH / FIELD_WIDTH
    // Text is measured in pixels: font sizes in sp are pixels at density 1.
    val pixels = Density(1f)
    CanvasDrawScope().draw(pixels, LayoutDirection.Ltr, Canvas(bitmap), size) {
        for (shape in picture.background) drawShape(shape, unit)
        for (item in picture.items) {
            val layout = measurer.measure(
                item.emoji,
                TextStyle(fontSize = (item.size * unit).sp, color = Color.Black),
                softWrap = false,
                density = pixels,
            )
            val x = item.x * unit - layout.size.width / 2f
            val y = (item.y + item.size * 0.06f) * unit - layout.size.height / 2f
            translate(x, y) { drawText(layout) }
        }
    }
    return bitmap
}

private fun DrawScope.drawShape(shape: Shape, unit: Float) {
    when (shape) {
        is Shape.Sky -> drawRect(
            Brush.verticalGradient(listOf(cssColor(shape.top), cssColor(shape.bottom)), startY = 0f, endY = shape.height * unit),
            size = Size(FIELD_WIDTH * unit, shape.height * unit),
        )
        is Shape.Rect -> drawRoundRect(
            cssColor(shape.color),
            topLeft = Offset(shape.x * unit, shape.y * unit),
            size = Size(shape.width * unit, shape.height * unit),
            cornerRadius = CornerRadius(shape.radius * unit),
        )
        is Shape.Ellipse -> drawOval(
            cssColor(shape.color),
            topLeft = Offset((shape.x - shape.radiusX) * unit, (shape.y - shape.radiusY) * unit),
            size = Size(2 * shape.radiusX * unit, 2 * shape.radiusY * unit),
        )
        is Shape.Poly -> drawPath(
            Path().apply {
                shape.points.forEachIndexed { i, p -> if (i == 0) moveTo(p.x * unit, p.y * unit) else lineTo(p.x * unit, p.y * unit) }
                close()
            },
            cssColor(shape.color),
        )
        is Shape.Rainbow -> RAINBOW.forEachIndexed { i, color ->
            val radius = (shape.radius - i * (shape.width / 6)) * unit
            drawArc(
                color,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(shape.x * unit - radius, shape.y * unit - radius),
                size = Size(2 * radius, 2 * radius),
                style = Stroke((shape.width / 6 + 0.5f) * unit),
            )
        }
    }
}

private val RAINBOW = listOf("#e74c3c", "#ff9f1c", "#ffd23f", "#2bb673", "#3b82f6", "#8e5bd0").map(::cssColor)

/** The size of one cell of a [cols] × [rows] puzzle in the picture's pixels, and how far tabs reach out of it. */
internal data class Cell(val width: Float, val height: Float, val margin: Float)

internal fun cellSize(cols: Int, rows: Int): Cell {
    val width = PICTURE_WIDTH.toFloat() / cols
    val height = PICTURE_HEIGHT.toFloat() / rows
    return Cell(width, height, TAB_SIZE * min(width, height))
}

/**
 * One side of a piece from ([x0], [y0]) to ([x1], [y1]), going clockwise around the piece (web `edge`). [side] is 0
 * (flat), 1 (a tab outwards) or −1 (a hole); [depth] is how far a tab sticks out.
 */
private fun Path.edge(x0: Float, y0: Float, x1: Float, y1: Float, side: Int, depth: Float) {
    if (side == 0) {
        lineTo(x1, y1)
        return
    }
    val length = hypot(x1 - x0, y1 - y0)
    val ux = (x1 - x0) / length
    val uy = (y1 - y0) / length
    // Outwards, for a clockwise path on a screen (y down).
    val nx = uy
    val ny = -ux
    fun x(along: Float, out: Float) = x0 + ux * along * length + nx * out * depth * side
    fun y(along: Float, out: Float) = y0 + uy * along * length + ny * out * depth * side
    lineTo(x(0.36f, 0f), y(0.36f, 0f))
    cubicTo(x(0.42f, 0.3f), y(0.42f, 0.3f), x(0.3f, 0.95f), y(0.3f, 0.95f), x(0.5f, 0.95f), y(0.5f, 0.95f))
    cubicTo(x(0.7f, 0.95f), y(0.7f, 0.95f), x(0.58f, 0.3f), y(0.58f, 0.3f), x(0.64f, 0f), y(0.64f, 0f))
    lineTo(x1, y1)
}

/** The outline of a piece whose cell is ([x], [y], [width], [height]) (web `piecePath`). */
internal fun piecePath(x: Float, y: Float, width: Float, height: Float, edges: PieceEdges): Path {
    val depth = TAB_SIZE * min(width, height)
    return Path().apply {
        moveTo(x, y)
        edge(x, y, x + width, y, edges.top, depth)
        edge(x + width, y, x + width, y + height, edges.right, depth)
        edge(x + width, y + height, x, y + height, edges.bottom, depth)
        edge(x, y + height, x, y, edges.left, depth)
        close()
    }
}

/** The outline of piece [id] in its place on the picture. */
internal fun placePath(id: Int, cols: Int, rows: Int, edges: PieceEdges): Path {
    val cell = cellSize(cols, rows)
    return piecePath((id % cols) * cell.width, (id / cols) * cell.height, cell.width, cell.height, edges)
}
