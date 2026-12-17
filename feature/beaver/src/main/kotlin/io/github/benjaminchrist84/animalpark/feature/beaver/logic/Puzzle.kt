package io.github.benjaminchrist84.animalpark.feature.beaver.logic

import io.github.benjaminchrist84.animalpark.core.model.RoundResult
import kotlin.random.Random

/** How far a tab sticks out of a piece, as a share of the piece's shorter side. */
const val TAB_SIZE = 0.22f

/** How often a piece may go to a wrong place before its right place lights up. */
const val HELP_AFTER_TRIES = 2

/** The outline of a piece: for each side 0 (flat, at the border of the picture), 1 (a tab sticking out) or −1 (a hole). */
data class PieceEdges(val top: Int, val right: Int, val bottom: Int, val left: Int)

/** Fisher–Yates with the web's `Math.floor(random() * (i + 1))`. */
fun <T> shuffle(list: List<T>, random: Random): List<T> {
    val copy = list.toMutableList()
    for (i in copy.size - 1 downTo 1) {
        val j = (random.nextDouble() * (i + 1)).toInt()
        val swap = copy[i]
        copy[i] = copy[j]
        copy[j] = swap
    }
    return copy
}

/**
 * Cuts a picture into [cols] × [rows] pieces (web `cutPieces`): neighbouring pieces interlock, where one has a tab
 * the other has a hole. Returns the edges of piece `r * cols + c`.
 */
fun cutPieces(cols: Int, rows: Int, random: Random): List<PieceEdges> {
    val side = { if (random.nextDouble() < 0.5) 1 else -1 }
    // vertical[r][c]: the edge right of piece (r, c); horizontal[r][c]: the edge below it.
    val vertical = List(rows) { List(cols - 1) { side() } }
    val horizontal = List(rows - 1) { List(cols) { side() } }
    val pieces = mutableListOf<PieceEdges>()
    for (r in 0 until rows) {
        for (c in 0 until cols) {
            pieces += PieceEdges(
                top = if (r == 0) 0 else -horizontal[r - 1][c],
                right = if (c == cols - 1) 0 else vertical[r][c],
                bottom = if (r == rows - 1) 0 else horizontal[r][c],
                left = if (c == 0) 0 else -vertical[r][c - 1],
            )
        }
    }
    return pieces
}

/** The order of the pieces in the tray: shuffled, but never all in their own order. */
fun trayOrder(count: Int, random: Random): List<Int> {
    val ids = List(count) { it }
    if (count < 2) return ids
    var order = shuffle(ids, random)
    while (order == ids) order = shuffle(ids, random)
    return order
}

/** [count] different pictures for a round. */
fun drawPictures(count: Int, random: Random): List<String> = shuffle(BEAVER_PICTURES.map { it.id }, random).take(count)

/** One picture being built. [tray] holds the pieces not placed yet, in tray order. */
class Puzzle internal constructor(val picture: String, val cols: Int, val rows: Int, random: Random) {
    val edges: List<PieceEdges> = cutPieces(cols, rows, random)
    var tray: List<Int> = trayOrder(cols * rows, random)
        internal set
    internal val placedSet = linkedSetOf<Int>()
    val placed: Set<Int> get() = placedSet
    internal val wrongTries = mutableMapOf<Int, Int>()
}

/** What tapping a piece in the tray did. */
enum class SelectOutcome { SELECTED, DESELECTED }

/** What tapping a place did (web `place()` results other than `null`). */
enum class PlaceOutcome {
    /** No piece is chosen yet. */
    NO_PIECE,

    /** One mistake; the piece goes back into the tray. */
    WRONG,

    /** The piece stays there. */
    RIGHT,

    /** The last piece of this picture; [PuzzleRound.nextPuzzle] starts the next one. */
    PUZZLE_DONE,

    /** The last piece of the last picture: the round is completed. */
    ROUND_DONE,
}

/**
 * A round of the beaver's puzzles as plain state (web `createPuzzleRound`). A picture is cut into cols × rows pieces;
 * piece number i belongs on place number i (places are counted row by row from the top left). The child taps a piece,
 * then a place. The right place keeps the piece; a wrong place is one mistake, and the piece goes back. A round is a
 * few pictures in a row; finishing them all completes the round and earns a star.
 */
class PuzzleRound(step: Int, private val random: Random, pictures: List<String>? = null) {
    val settings: StepSettings = BeaverSteps.settingsFor(step)
    private val cols = settings.cols
    private val rows = settings.rows
    val pictures: List<String> = pictures ?: drawPictures(settings.puzzles, random)

    var index: Int = 0
        private set
    var puzzle: Puzzle = Puzzle(this.pictures[0], cols, rows, random)
        private set
    var selected: Int? = null
        private set
    var mistakes: Int = 0
        private set
    var started: Boolean = false
        private set
    var completed: Boolean = false
        private set

    val puzzleCount: Int get() = pictures.size
    val puzzleDone: Boolean get() = puzzle.placed.size == cols * rows

    /** The place the selected piece lights up, once it went wrong often enough; else `null`. */
    val helpPlace: Int?
        get() {
            val piece = selected ?: return null
            return if ((puzzle.wrongTries[piece] ?: 0) >= HELP_AFTER_TRIES) piece else null
        }

    /** The child taps a piece in the tray; `null` when it is not in the tray. */
    fun select(piece: Int): SelectOutcome? {
        if (completed || piece !in puzzle.tray) return null
        started = true
        if (selected == piece) {
            selected = null
            return SelectOutcome.DESELECTED
        }
        selected = piece
        return SelectOutcome.SELECTED
    }

    /** The child taps a place; `null` when nothing happens (the place is taken, or the round is over). */
    fun place(place: Int): PlaceOutcome? {
        if (completed || place in puzzle.placed || place < 0 || place >= cols * rows) return null
        val piece = selected ?: return PlaceOutcome.NO_PIECE
        selected = null
        if (piece != place) {
            mistakes += 1
            puzzle.wrongTries[piece] = (puzzle.wrongTries[piece] ?: 0) + 1
            return PlaceOutcome.WRONG
        }
        puzzle.placedSet += piece
        puzzle.tray = puzzle.tray.filter { it != piece }
        if (puzzle.tray.isNotEmpty()) return PlaceOutcome.RIGHT
        if (index < pictures.size - 1) return PlaceOutcome.PUZZLE_DONE
        completed = true
        return PlaceOutcome.ROUND_DONE
    }

    fun nextPuzzle(): Boolean {
        if (!puzzleDone || index >= pictures.size - 1) return false
        index += 1
        selected = null
        puzzle = Puzzle(pictures[index], cols, rows, random)
        return true
    }

    /** The result for the end of the round: a finished round always earns a star. */
    fun result(): RoundResult = RoundResult(
        completed = completed,
        mistakes = mistakes,
        total = pictures.size * cols * rows,
        stepChange = BeaverSteps.stepChange(completed, mistakes),
    )

    /** The closing words of a finished round (web `messageKey`); `null` before it is completed. */
    val closing: BeaverClosing?
        get() = when {
            !completed -> null
            mistakes == 0 -> BeaverClosing.PERFECT
            else -> BeaverClosing.DONE
        }

    /** What stopping in the middle of the round stores (web `recordStopEarly`): no star, one step down. */
    fun stoppedEarlyResult(): RoundResult = result().copy(completed = false, star = false, stepChange = -1)
}

/** `beaver.result.perfect` or `beaver.result.done`. */
enum class BeaverClosing { PERFECT, DONE }
