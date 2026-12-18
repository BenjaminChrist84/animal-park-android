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

/**
 * The play area: [layout]; whether the tray may hold more pieces than it shows at once (then it scrolls); and the gap
 * between the pieces in the tray.
 */
data class PlayLayout(val layout: BeaverLayout, val scrollTray: Boolean, val trayGap: Float)

private fun trayFits(trayWidth: Float, room: Float, count: Int, piece: PieceSize, gap: Float): Boolean =
    piece.width <= trayWidth && trayHeight(trayWidth, count, piece, gap) <= room

/**
 * [fitLayout], but the places in the frame stay at least [minCell] (dp) big (Android's touch target size) and the
 * pieces in the tray at least [minPiece] wide. Where the web would shrink the frame below that (big puzzles on a phone),
 * the frame stays big enough for fingers:
 * - under it (upright screens) the frame takes the whole width if the pieces, smaller than the web's and closer
 *   together ([trayGap]), still all fit into the room left; else the frame keeps the smallest finger size and the tray
 *   scrolls, showing its last row in view only in part as a hint;
 * - beside it (screens held sideways) the tray scrolls.
 *
 * [trayPadding] is the room the tray keeps above and below its pieces.
 */
fun fitPlay(
    width: Float,
    height: Float,
    cols: Int,
    rows: Int,
    count: Int,
    minCell: Float,
    minPiece: Float = 40f,
    trayPadding: Float = 0f,
    trayGap: Float = 10f,
    gap: Float = 14f,
    scale: Float = 0.82f,
): PlayLayout {
    val inner = height - 2 * trayPadding
    val fit = fitLayout(width, inner, cols, rows, count, gap, scale)
    fun cell(boardWidth: Float) = min(boardWidth / cols, boardWidth * PICTURE_ASPECT / rows)
    if (cell(fit.boardWidth) >= minCell) return PlayLayout(fit, scrollTray = false, trayGap = gap)

    val needed = min(width, max(minCell * cols, minCell * rows / PICTURE_ASPECT))
    // Tray pieces keep the shape the web gives them; only their size changes.
    val shape = pieceSize(needed, cols, rows, 1f)
    fun piece(pieceWidth: Float) = PieceSize(pieceWidth, pieceWidth * shape.height / shape.width)

    // The tray under the frame, everything in view: the widest frame for which the pieces still all fit.
    fun stackedInView(): PlayLayout? {
        var boardWidth = min(width, MAX_BOARD)
        while (boardWidth >= needed) {
            val room = inner - boardWidth * PICTURE_ASPECT - gap
            var pieceWidth = pieceSize(boardWidth, cols, rows, scale).width
            while (pieceWidth >= minPiece) {
                val p = piece(pieceWidth)
                if (trayFits(width, room, count, p, trayGap)) {
                    return PlayLayout(BeaverLayout(false, boardWidth, p.width, p.height), scrollTray = false, trayGap = trayGap)
                }
                pieceWidth -= 1f
            }
            boardWidth -= 2f
        }
        return null
    }
    if (width <= height) stackedInView()?.let { return it }

    val webPiece = pieceSize(needed, cols, rows, scale)
    val scrolled = piece(max(minPiece, webPiece.width))
    val sideFits = needed * PICTURE_ASPECT <= inner && width - needed - gap >= webPiece.width * 2 + gap
    // Under the frame the tray must show at least one row of pieces.
    val stackedFits = needed * PICTURE_ASPECT + gap + scrolled.height <= inner
    val side = when {
        sideFits && stackedFits -> width > height
        sideFits -> true
        stackedFits -> false
        else -> return PlayLayout(fit, scrollTray = true, trayGap = gap)
    }
    if (side) return PlayLayout(BeaverLayout(true, needed, webPiece.width, webPiece.height), scrollTray = true, trayGap = gap)
    // In view: everything under the frame but the tray's top padding.
    val room = height - needed * PICTURE_ASPECT - gap - trayPadding
    val trayPiece = peekingPiece(room, width, count, scrolled, minPiece, trayGap)
    return PlayLayout(BeaverLayout(false, needed, trayPiece.width, trayPiece.height), scrollTray = true, trayGap = trayGap)
}

/**
 * A tray piece a little smaller than [piece] (not below [minPiece] wide), so the scrolling tray shows the last row in
 * its [room] only in part: a hint that there are more pieces further down.
 */
private fun peekingPiece(room: Float, trayWidth: Float, count: Int, piece: PieceSize, minPiece: Float, gap: Float): PieceSize {
    val inView = floor((room + gap) / (piece.height + gap)).toInt()
    // Whole rows, each with the gap under it, and then 40 % of the next row's pieces.
    for (rows in inView + 1 downTo 1) {
        val height = (room - rows * gap) / (rows + 0.4f)
        val peeking = PieceSize(height * piece.width / piece.height, height)
        if (peeking.width in minPiece..piece.width && !trayFits(trayWidth, room, count, peeking, gap)) return peeking
    }
    return piece
}
