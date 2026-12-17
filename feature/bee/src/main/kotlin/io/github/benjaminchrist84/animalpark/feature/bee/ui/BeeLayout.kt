package io.github.benjaminchrist84.animalpark.feature.bee.ui

import io.github.benjaminchrist84.animalpark.feature.bee.logic.Hole
import io.github.benjaminchrist84.animalpark.feature.bee.logic.ShapeSize
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** A view box: the drawing's own coordinates. */
internal data class ViewBox(val left: Float, val top: Float, val width: Float, val height: Float) {
    /** Scale and offset that fit this box centred into [w] × [h] (SVG `meet`). */
    fun fit(w: Float, h: Float): Fit {
        val scale = min(w / width, h / height)
        return Fit(scale, (w - width * scale) / 2 - left * scale, (h - height * scale) / 2 - top * scale)
    }

    val aspect: Float get() = width / height
}

/** Maps view box coordinates to the canvas: `canvas = box * scale + offset`. */
internal data class Fit(val scale: Float, val dx: Float, val dy: Float) {
    fun toBox(x: Float, y: Float): Pair<Double, Double> = ((x - dx) / scale).toDouble() to ((y - dy) / scale).toDouble()
}

/** The honeycomb board of the web view (`bee.js`): cell radius, axial layouts and the hole sizes. */
internal object Board {
    const val CELL = 50.0

    /** Cells of the board in axial coordinates, for 3 to 7 holes. */
    private val LAYOUTS: Map<Int, List<Pair<Int, Int>>> = mapOf(
        3 to listOf(0 to 0, 1 to 0, 0 to 1),
        4 to listOf(0 to 0, 1 to 0, -1 to 1, 0 to 1),
        5 to listOf(-1 to 0, 0 to 0, 1 to 0, -1 to 1, 0 to 1),
        6 to listOf(0 to -1, 1 to -1, -1 to 0, 0 to 0, 1 to 0, -1 to 1),
        7 to listOf(0 to 0, 1 to 0, 1 to -1, 0 to -1, -1 to 0, -1 to 1, 0 to 1),
    )

    fun centers(count: Int): List<Pair<Double, Double>> = LAYOUTS.getValue(count).map { (q, r) ->
        sqrt(3.0) * CELL * 1.06 * (q + r / 2.0) to 1.5 * CELL * 1.06 * r
    }

    fun viewBox(count: Int): ViewBox {
        val centers = centers(count)
        val xs = centers.map { it.first }
        val ys = centers.map { it.second }
        val pad = CELL + 8
        return ViewBox(
            (xs.min() - pad).toFloat(),
            (ys.min() - pad).toFloat(),
            (xs.max() - xs.min() + 2 * pad).toFloat(),
            (ys.max() - ys.min() + 2 * pad).toFloat(),
        )
    }

    /** Width and height of a hole (and of the piece in it). */
    fun holeSize(hole: Hole): Pair<Double, Double> {
        val (aw, ah) = SHAPE_ASPECT.getValue(hole.shape)
        val size = (if (hole.size == ShapeSize.SMALL) SMALL_SCALE else 1.0) * 64
        return size * aw to size * ah
    }

    /** The cell under [x], [y] (view box coordinates), if any. */
    fun cellAt(count: Int, x: Double, y: Double): Int? {
        val hex = hexPoints(CELL)
        return centers(count).indexOfFirst { (cx, cy) -> polygonContains(hex, x - cx, y - cy) }.takeIf { it >= 0 }
    }
}

/** The view box of a picture (web `-4 -4 108 108`). */
internal val PictureBox = ViewBox(-4f, -4f, 108f, 108f)

/** How the tray lays out its pieces: [columns] per row and the side of a piece in dp. */
internal data class TrayLayout(val columns: Int, val piece: Float)

internal const val TRAY_GAP = 10f
internal const val TRAY_PAD = 10f

/**
 * Picks the largest piece size (between [minPiece] and [maxPiece] dp) so that [count] pieces fit: below the board
 * in at most [share] of the height ([wide] = false), or beside it in at most [share] of the width, in at least two
 * columns (three from nine pieces), like the web's grid.
 */
internal fun trayLayout(
    count: Int,
    width: Float,
    height: Float,
    wide: Boolean,
    maxPiece: Float = 88f,
    minPiece: Float = 52f,
    share: Float = if (wide) 0.45f else 0.42f,
): TrayLayout {
    var size = maxPiece
    while (true) {
        val step = size + TRAY_GAP
        val layout = if (wide) {
            val rowsFit = max(1, floor((height - 2 * TRAY_PAD + TRAY_GAP) / step).toInt())
            val columns = max(if (count >= 9) 3 else 2, ceil(count / rowsFit.toFloat()).toInt()).coerceAtMost(count)
            val rows = ceil(count / columns.toFloat()).toInt()
            val fits = columns * step - TRAY_GAP + 2 * TRAY_PAD <= width * share && rows * step - TRAY_GAP + 2 * TRAY_PAD <= height
            TrayLayout(columns, size) to fits
        } else {
            val columns = max(1, floor((width - 2 * TRAY_PAD + TRAY_GAP) / step).toInt()).coerceAtMost(count)
            val rows = ceil(count / columns.toFloat()).toInt()
            TrayLayout(columns, size) to (rows * step - TRAY_GAP + 2 * TRAY_PAD <= height * share)
        }
        if (layout.second || size <= minPiece) return layout.first
        size -= 2f
    }
}

/** The outer size of a tray with [count] pieces in [layout], in dp: width to height. */
internal fun traySize(count: Int, layout: TrayLayout): Pair<Float, Float> {
    val step = layout.piece + TRAY_GAP
    val rows = ceil(count / layout.columns.toFloat()).toInt()
    return layout.columns * step - TRAY_GAP + 2 * TRAY_PAD to rows * step - TRAY_GAP + 2 * TRAY_PAD
}

/**
 * Whether board and tray go beside each other: whichever way gives the bigger board (of [boardAspect] width to
 * height) in [width] × [height] dp, with [wideLayout] / [tallLayout] as the tray in each case.
 */
internal fun placeSideBySide(
    count: Int,
    width: Float,
    height: Float,
    boardAspect: Float,
    wideLayout: TrayLayout,
    tallLayout: TrayLayout,
): Boolean {
    val (trayW, _) = traySize(count, wideLayout)
    val (_, trayH) = traySize(count, tallLayout)
    val beside = min((width - trayW - WIDE_GAP) / boardAspect, height)
    val below = min(width / boardAspect, height - trayH - TALL_GAP)
    return beside > below
}

internal const val WIDE_GAP = 24f
internal const val TALL_GAP = 12f
