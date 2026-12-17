package io.github.benjaminchrist84.animalpark.feature.bear.logic

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * How the bear chooses its column (web: `ai.js`, see [BearStyle]). Every random choice uses
 * `random.nextDouble()` exactly like the web uses `Math.random()`, so a seeded source gives the same moves.
 */
object BearAi {
    private const val WIN = 1_000_000
    private const val PLAYFUL_WIN_CHANCE = 0.4

    fun chooseColumn(board: Board, settings: BearSettings, random: Random): Int = chooseColumn(board, settings.bear, settings.depth, random)

    fun chooseColumn(board: Board, bear: BearStyle, depth: Int = 2, random: Random): Int {
        val columns = board.validColumns()
        val wins = winningColumns(board, Player.BEAR)

        if (bear == BearStyle.PLAYFUL) {
            if (wins.isNotEmpty() && random.nextDouble() < PLAYFUL_WIN_CHANCE) return wins[0]
            return pick(random, columns)
        }
        if (wins.isNotEmpty()) return wins[0]
        if (bear == BearStyle.WINS) return nearMiddle(board, columns, random)

        val blocks = winningColumns(board, Player.CHILD)
        if (blocks.isNotEmpty()) return blocks[0]
        val safe = safeColumns(board)
        val candidates = safe.ifEmpty { columns }
        if (bear == BearStyle.BLOCKS) return nearMiddle(board, candidates, random)

        // Thinks: the best value; among equals, a random one near the middle.
        var bestValue = Int.MIN_VALUE
        val best = mutableListOf<Int>()
        for (column in candidates) {
            val row = board.drop(column, Player.BEAR)
            val value = minimax(board, depth - 1, Int.MIN_VALUE, Int.MAX_VALUE, Player.CHILD, Cell(column, row))
            board.undo(column)
            if (value > bestValue) {
                bestValue = value
                best.clear()
                best.add(column)
            } else if (value == bestValue) {
                best.add(column)
            }
        }
        return nearMiddle(board, best, random)
    }

    /** The columns where the bear would win with its next disc (for the warning hint). */
    fun bearThreats(board: Board): List<Int> = winningColumns(board, Player.BEAR)

    private fun <T> pick(random: Random, items: List<T>): T = items[floor(random.nextDouble() * items.size).toInt()]

    // Columns near the middle a little more often: that is how people play too.
    private fun nearMiddle(board: Board, columns: List<Int>, random: Random): Int {
        val middle = (board.columns - 1) / 2.0
        val weighted = columns.flatMap { c ->
            List(max(1, board.columns - jsRound(abs(c - middle) * 2))) { c }
        }
        return pick(random, weighted)
    }

    /** JavaScript's `Math.round`: halves round up. */
    private fun jsRound(value: Double): Int = floor(value + 0.5).roundToInt()

    private fun winningColumns(board: Board, player: Player): List<Int> = board.validColumns().filter { board.wouldWin(it, player) }

    // Columns after which the child cannot win straight away.
    private fun safeColumns(board: Board): List<Int> = board.validColumns().filter { c ->
        board.drop(c, Player.BEAR)
        val givesWin = winningColumns(board, Player.CHILD).isNotEmpty()
        board.undo(c)
        !givesWin
    }

    private fun score(board: Board): Int {
        var total = 0
        val connect = board.connect
        for ((child, bear) in board.windowCounts()) {
            if (bear > 0 && child > 0) continue
            if (bear > 0) {
                total += if (bear == connect - 1) {
                    5
                } else if (bear == connect - 2) {
                    2
                } else {
                    0
                }
            }
            if (child > 0) {
                total -= if (child == connect - 1) {
                    6
                } else if (child == connect - 2) {
                    2
                } else {
                    0
                }
            }
        }
        val middle = board.columns / 2
        for (r in 0 until board.rows) if (board.at(middle, r) == Player.BEAR) total += 2
        return total
    }

    private fun minimax(board: Board, depth: Int, alphaIn: Int, betaIn: Int, player: Player, lastMove: Cell): Int {
        if (board.lineThrough(lastMove.column, lastMove.row) != null) {
            // The previous player has just won; earlier wins weigh more.
            return if (player.other == Player.BEAR) WIN + depth else -WIN - depth
        }
        if (depth == 0 || board.isFull()) return score(board)

        var alpha = alphaIn
        var beta = betaIn
        var best = if (player == Player.BEAR) Int.MIN_VALUE else Int.MAX_VALUE
        for (column in board.validColumns()) {
            val row = board.drop(column, player)
            val value = minimax(board, depth - 1, alpha, beta, player.other, Cell(column, row))
            board.undo(column)
            if (player == Player.BEAR) {
                best = max(best, value)
                alpha = max(alpha, value)
            } else {
                best = min(best, value)
                beta = min(beta, value)
            }
            if (alpha >= beta) break
        }
        return best
    }
}
