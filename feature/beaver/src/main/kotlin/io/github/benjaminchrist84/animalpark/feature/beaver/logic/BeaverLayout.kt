package io.github.benjaminchrist84.animalpark.feature.beaver.logic

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** Height / width of the pictures. */
const val PICTURE_ASPECT = 3f / 4f
private const val MAX_BOARD = 760f
private const val MIN_BOARD = 160f

/** The size of one piece in the tray, tabs included. */
data class PieceSize(val width: Float, val height: Float)

/** Where the frame and the tray go: [side] puts the tray beside the frame, else under it. */
data class BeaverLayout(val side: Boolean, val boardWidth: Float, val pieceWidth: Float, val pieceHeight: Float)

/** The size of one piece in the tray (with its tabs) for a frame [boardWidth] wide (web `pieceSize`). */
fun pieceSize(boardWidth: Float, cols: Int, rows: Int, scale: Float): PieceSize {
    val cellWidth = boardWidth / cols
    val cellHeight = boardWidth * PICTURE_ASPECT / rows
    val margin = TAB_SIZE * min(cellWidth, cellHeight)
    return PieceSize((cellWidth + 2 * margin) * scale, (cellHeight + 2 * margin) * scale)
}

private fun trayHeight(trayWidth: Float, count: Int, piece: PieceSize, gap: Float): Float {
    val perRow = max(1, floor((trayWidth + gap) / (piece.width + gap)).toInt())
    return ceil(count.toFloat() / perRow) * (piece.height + gap) - gap
}

/**
 * Where the frame and the tray of pieces go (web `layout.js`): side by side on wide screens, the tray under the frame
 * on narrow ones, as big as both fit. [width] × [height] is the room there is (dp); [count] the pieces in the tray at
 * the start.
 */
fun fitLayout(width: Float, height: Float, cols: Int, rows: Int, count: Int, gap: Float = 14f, scale: Float = 0.82f): BeaverLayout {
    fun fits(boardWidth: Float, side: Boolean): Boolean {
        val piece = pieceSize(boardWidth, cols, rows, scale)
        val boardHeight = boardWidth * PICTURE_ASPECT
        if (!side) return boardWidth <= width && boardHeight + gap + trayHeight(width, count, piece, gap) <= height
        val trayWidth = width - boardWidth - gap
        return trayWidth >= piece.width * 2 + gap && boardHeight <= height && trayHeight(trayWidth, count, piece, gap) <= height
    }
    fun largest(side: Boolean): Float {
        var boardWidth = min(width, MAX_BOARD)
        while (boardWidth >= MIN_BOARD) {
            if (fits(boardWidth, side)) return boardWidth
            boardWidth -= 2f
        }
        return 0f
    }
    val stacked = largest(false)
    val beside = largest(true)
    val side = beside > stacked
    // If nothing fits, the frame stays small (the web lets the page scroll a little).
    val boardWidth = max(stacked, beside).takeIf { it > 0f } ?: min(width, MIN_BOARD)
    val piece = pieceSize(boardWidth, cols, rows, scale)
    return BeaverLayout(side, boardWidth, piece.width, piece.height)
}

/** The play area: [layout], and whether the tray scrolls because the frame was kept big enough for fingers. */
data class PlayLayout(val layout: BeaverLayout, val scrollTray: Boolean)

/**
 * [fitLayout], but the places in the frame stay at least [minCell] (dp) big (Android's touch target size). Where the
 * web would shrink the frame below that (big puzzles on a phone held sideways), the frame keeps that size and the
 * tray scrolls instead.
 */
fun fitPlay(
    width: Float,
    height: Float,
    cols: Int,
    rows: Int,
    count: Int,
    minCell: Float,
    gap: Float = 14f,
    scale: Float = 0.82f,
): PlayLayout {
    val fit = fitLayout(width, height, cols, rows, count, gap, scale)
    fun cell(boardWidth: Float) = min(boardWidth / cols, boardWidth * PICTURE_ASPECT / rows)
    if (cell(fit.boardWidth) >= minCell) return PlayLayout(fit, scrollTray = false)
    val needed = max(minCell * cols, minCell * rows / PICTURE_ASPECT)
    val piece = pieceSize(needed, cols, rows, scale)
    val sideFits = needed * PICTURE_ASPECT <= height && width - needed - gap >= piece.width * 2 + gap
    val stackedFits = needed <= width && needed * PICTURE_ASPECT + gap + piece.height <= height
    val side = when {
        sideFits && stackedFits -> width > height
        sideFits -> true
        stackedFits -> false
        else -> return PlayLayout(fit, scrollTray = false)
    }
    return PlayLayout(BeaverLayout(side, needed, piece.width, piece.height), scrollTray = true)
}
