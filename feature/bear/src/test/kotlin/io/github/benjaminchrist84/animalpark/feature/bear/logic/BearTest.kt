package io.github.benjaminchrist84.animalpark.feature.bear.logic

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The web test's seeded random (mulberry32), so the same seeds give the same moves as in `bear.test.js`. */
private class Mulberry32(seed: Int) : Random() {
    private var state = seed

    override fun nextDouble(): Double {
        state += 0x6d2b79f5
        var t = state
        t = (t xor (t ushr 15)) * (t or 1)
        t = t xor (t + (t xor (t ushr 7)) * (t or 61))
        return (t xor (t ushr 14)).toUInt().toDouble() / 4_294_967_296.0
    }

    override fun nextBits(bitCount: Int): Int = (nextDouble() * 4_294_967_296.0).toLong().toInt() ushr (32 - bitCount)
}

private fun seeded(seed: Int): Random = Mulberry32(seed)

private fun classic() = Board(columns = 7, rows = 6, connect = 4)

private val C = Player.CHILD
private val B = Player.BEAR

private fun Board.play(vararg moves: Pair<Int, Player>) = moves.forEach { (column, player) -> drop(column, player) }

class BoardTest {
    @Test
    fun `stacks discs from the bottom and refuses a full column`() {
        val board = Board(columns = 3, rows = 2, connect = 3)
        assertEquals(0, board.drop(1, C))
        assertEquals(1, board.drop(1, B))
        assertFalse(board.canDrop(1))
        assertFailsWith<IllegalArgumentException> { board.drop(1, C) }
        assertEquals(listOf(0, 2), board.validColumns())
    }

    private fun assertFour(last: Int, vararg moves: Pair<Int, Player>) {
        val board = classic()
        board.play(*moves)
        val top = (board.rows - 1 downTo 0).first { board.at(last, it) != null }
        assertEquals(4, board.lineThrough(last, top)?.size)
    }

    @Test
    fun `finds four across`() = assertFour(3, 0 to C, 1 to C, 2 to C, 3 to C)

    @Test
    fun `finds four up`() = assertFour(2, 2 to C, 2 to C, 2 to C, 2 to C)

    @Test
    fun `finds four diagonal`() = assertFour(3, 0 to C, 1 to B, 1 to C, 2 to B, 2 to B, 2 to C, 3 to B, 3 to B, 3 to B, 3 to C)

    @Test
    fun `does not see a line of three as a win in Connect Four`() {
        val board = classic()
        board.play(0 to C, 1 to C, 2 to C)
        assertNull(board.lineThrough(2, 0))
        assertTrue(board.wouldWin(3, C))
        assertNull(board.at(3, 0))
    }

    @Test
    fun `counts three in a row on the small board`() {
        val board = Board(columns = 5, rows = 4, connect = 3)
        board.play(1 to B, 2 to B, 3 to B)
        assertEquals(3, board.lineThrough(3, 0)?.size)
    }

    @Test
    fun `knows when it is full`() {
        val board = Board(columns = 2, rows = 1, connect = 2)
        board.play(0 to C)
        assertFalse(board.isFull())
        board.play(1 to B)
        assertTrue(board.isFull())
        assertEquals(emptyList(), board.validColumns())
    }
}

class BearAiTest {
    private val clever = listOf(BearStyle.WINS, BearStyle.BLOCKS, BearStyle.THINKS)

    @Test
    fun `takes a win it sees`() {
        for (bear in clever) {
            val board = classic()
            board.play(0 to B, 6 to C, 1 to B, 6 to C, 2 to B, 5 to C)
            assertEquals(3, BearAi.chooseColumn(board, bear, depth = 4, random = seeded(1)), "$bear")
        }
    }

    @Test
    fun `blocks the child`() {
        for (bear in listOf(BearStyle.BLOCKS, BearStyle.THINKS)) {
            val board = classic()
            board.play(0 to C, 6 to B, 1 to C, 6 to B, 2 to C, 5 to B)
            assertEquals(3, BearAi.chooseColumn(board, bear, depth = 4, random = seeded(1)), "$bear")
        }
    }

    @Test
    fun `wins - does not block yet`() {
        val board = classic()
        board.play(0 to C, 1 to C, 2 to C)
        val choices = (0 until 50).map { BearAi.chooseColumn(board, BearStyle.WINS, random = seeded(it)) }.toSet()
        assertTrue(choices.size > 1)
    }

    @Test
    fun `blocks - takes its own win before blocking`() {
        val board = classic()
        board.play(0 to B, 0 to C, 1 to B, 1 to C, 2 to B, 2 to C, 4 to C, 5 to B, 6 to C, 6 to B)
        for (s in 0 until 30) {
            // Column 3 would win for the bear itself here (row 0: bear bear bear _), so it takes that.
            assertEquals(3, BearAi.chooseColumn(board, BearStyle.BLOCKS, random = seeded(s)))
        }
    }

    @Test
    fun `blocks - does not drop a disc the child can win on top of`() {
        val board = classic()
        // Row 1: child child child _ ; the child wins at (3, 1) once column 3 has a disc.
        board.play(0 to B, 0 to C, 1 to B, 1 to C, 2 to C, 2 to C, 5 to B)
        // The bear cannot win and the child has no immediate win, so column 3 is the one unsafe column.
        assertTrue(BearAi.bearThreats(board).isEmpty())
        for (s in 0 until 30) {
            val column = BearAi.chooseColumn(board, BearStyle.BLOCKS, random = seeded(s))
            assertTrue(column != 3, "seed $s chose the unsafe column")
        }
    }

    @Test
    fun `playful - sometimes misses a win`() {
        val board = classic()
        board.play(0 to B, 1 to B, 2 to B)
        val choices = (0 until 50).map { BearAi.chooseColumn(board, BearStyle.PLAYFUL, random = seeded(it)) }
        assertTrue(3 in choices)
        assertTrue(choices.any { it != 3 })
    }

    @Test
    fun `always picks a column that is free`() {
        for (step in BearSteps.MIN_STEP..BearSteps.MAX_STEP) {
            val settings = BearSteps.settings(step)
            val random = seeded(step)
            val games = if (settings.bear == BearStyle.THINKS && settings.depth >= 6) 1 else 4
            repeat(games) {
                val board = settings.newBoard()
                var player = C
                while (!board.isFull()) {
                    val column = if (player == B) {
                        BearAi.chooseColumn(board, settings, random)
                    } else {
                        board.validColumns()[(random.nextDouble() * board.validColumns().size).toInt()]
                    }
                    assertTrue(board.canDrop(column))
                    val row = board.drop(column, player)
                    if (board.lineThrough(column, row) != null) break
                    player = player.other
                }
            }
        }
    }

    @Test
    fun `the thinking bear beats a random child nearly always`() {
        var bearWins = 0
        for (s in 0 until 20) {
            val random = seeded(s + 100)
            val board = classic()
            var player = C
            while (true) {
                val columns = board.validColumns()
                val column = if (player == B) {
                    BearAi.chooseColumn(board, BearSteps.settings(7), random)
                } else {
                    columns[(random.nextDouble() * columns.size).toInt()]
                }
                val row = board.drop(column, player)
                if (board.lineThrough(column, row) != null) {
                    if (player == B) bearWins++
                    break
                }
                if (board.isFull()) break
                player = player.other
            }
        }
        assertTrue(bearWins >= 19, "bear won $bearWins of 20")
    }

    @Test
    fun `bearThreats names the columns where the bear could win next`() {
        val board = classic()
        board.play(1 to B, 2 to B, 3 to B)
        assertEquals(listOf(0, 4), BearAi.bearThreats(board).sorted())
    }
}

class BearStepsTest {
    @Test
    fun `start step by age`() {
        for ((age, step) in listOf(4 to 1, 7 to 4, 10 to 7, 12 to 7)) assertEquals(step, BearSteps.startStepForAge(age))
    }

    @Test
    fun `boards and rules per step`() {
        assertEquals(BearSettings(5, 4, 3, BearStyle.PLAYFUL, hints = true), BearSteps.settings(1))
        assertEquals(3, BearSteps.settings(2).connect)
        assertEquals(6 to 5, BearSteps.settings(3).let { it.columns to it.rows })
        assertEquals(4, BearSteps.settings(3).connect)
        assertTrue(BearSteps.settings(4).hints)
        assertFalse(BearSteps.settings(5).hints)
        assertEquals(listOf(2, 4, 6), (6..8).map { BearSteps.settings(it).depth })
        for (step in 5..8) assertEquals(7 to 6, BearSteps.settings(step).let { it.columns to it.rows })
        assertNotNull(BearSteps.settings(BearSteps.MAX_STEP))
    }

    @Test
    fun `seeded random matches the web's mulberry32`() {
        // First value of mulberry32(1) in JavaScript.
        assertEquals(0.6270739405881613, seeded(1).nextDouble(), 1e-15)
    }
}
