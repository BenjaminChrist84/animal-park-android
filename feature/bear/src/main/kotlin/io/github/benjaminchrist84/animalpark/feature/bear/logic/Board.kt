package io.github.benjaminchrist84.animalpark.feature.bear.logic

/** The two sides of the bear's Connect Four: the child plays red and starts. */
enum class Player {
    CHILD,
    BEAR,
    ;

    val other: Player get() = if (this == CHILD) BEAR else CHILD
}

/** A cell of the board; [row] 0 is the bottom row. */
data class Cell(val column: Int, val row: Int)

/**
 * A Connect Four board (web: `board.js`): discs drop into columns and stack from the bottom.
 * Row 0 is the bottom row; empty cells are `null`. [connect] discs in a line win.
 */
class Board(val columns: Int, val rows: Int, val connect: Int) {
    private val cells = Array(columns) { arrayOfNulls<Player>(rows) }
    private val heights = IntArray(columns)

    // Every window of `connect` cells in a line, worked out once: the bear judges positions by them.
    private val windowCells: List<List<Cell>> = buildList {
        for ((dc, dr) in LINES) {
            for (c in 0 until columns) {
                for (r in 0 until rows) {
                    val endC = c + dc * (connect - 1)
                    val endR = r + dr * (connect - 1)
                    if (endC < 0 || endC >= columns || endR < 0 || endR >= rows) continue
                    add(List(connect) { i -> Cell(c + dc * i, r + dr * i) })
                }
            }
        }
    }

    fun at(column: Int, row: Int): Player? = cells.getOrNull(column)?.getOrNull(row)

    fun canDrop(column: Int): Boolean = column in 0 until columns && heights[column] < rows

    fun validColumns(): List<Int> = (0 until columns).filter { heights[it] < rows }

    fun isFull(): Boolean = heights.all { it == rows }

    /** Puts a disc in and returns the row it lands in. */
    fun drop(column: Int, player: Player): Int {
        require(canDrop(column)) { "Column $column is full" }
        val row = heights[column]++
        cells[column][row] = player
        return row
    }

    /** Takes the top disc out again (used by the bear to think ahead). */
    fun undo(column: Int) {
        cells[column][--heights[column]] = null
    }

    /** The cells of a line of at least [connect] through ([column], [row]), or `null`. */
    fun lineThrough(column: Int, row: Int): List<Cell>? {
        val player = at(column, row) ?: return null
        for ((dc, dr) in LINES) {
            val line = mutableListOf(Cell(column, row))
            for (sign in intArrayOf(1, -1)) {
                var c = column + dc * sign
                var r = row + dr * sign
                while (at(c, r) == player) {
                    line.add(Cell(c, r))
                    c += dc * sign
                    r += dr * sign
                }
            }
            if (line.size >= connect) return line
        }
        return null
    }

    /** True if dropping in [column] would make [player] win. */
    fun wouldWin(column: Int, player: Player): Boolean {
        if (!canDrop(column)) return false
        val row = drop(column, player)
        val wins = lineThrough(column, row) != null
        undo(column)
        return wins
    }

    /** Counts the discs of each player in every window: `(child, bear)` pairs. */
    fun windowCounts(): List<Pair<Int, Int>> = windowCells.map { window ->
        var child = 0
        var bear = 0
        for ((c, r) in window) {
            when (cells[c][r]) {
                Player.CHILD -> child++
                Player.BEAR -> bear++
                null -> Unit
            }
        }
        child to bear
    }

    /** A copy of the cells, indexed `[column][row]`, for drawing. */
    fun snapshot(): List<List<Player?>> = cells.map { it.toList() }

    private companion object {
        val LINES = listOf(1 to 0, 0 to 1, 1 to 1, 1 to -1)
    }
}
