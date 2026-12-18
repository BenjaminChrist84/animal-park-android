package io.github.benjaminchrist84.animalpark.feature.beaver.logic

import io.github.benjaminchrist84.animalpark.core.domain.ProgressStore
import io.github.benjaminchrist84.animalpark.core.domain.applyRoundResult
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.Avatar
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The web's seeded random (`seeded` in `beaver.test.js`): a Park–Miller generator. */
internal class Seeded(seed: Long = 1) : Random() {
    private var a = seed

    override fun nextDouble(): Double {
        a = (a * 16807) % 2147483647
        return a / 2147483647.0
    }

    override fun nextBits(bitCount: Int): Int = (nextDouble() * (1L shl bitCount)).toLong().toInt()
}

/** Port of `beaver.test.js`. */
class BeaverLogicTest {
    private val steps = BeaverSteps.MIN_STEP..BeaverSteps.MAX_STEP

    /** Puts every piece of the current picture on its place; returns the last outcome. */
    private fun solvePuzzle(round: PuzzleRound): PlaceOutcome? {
        var outcome: PlaceOutcome? = null
        for (piece in round.puzzle.tray.toList()) {
            round.select(piece)
            outcome = round.place(piece)
        }
        return outcome
    }

    private fun solveRound(round: PuzzleRound) {
        while (solvePuzzle(round) == PlaceOutcome.PUZZLE_DONE) round.nextPuzzle()
    }

    // --- beaver difficulty steps ---

    @Test
    fun `cuts the pictures into 4, 6, 9, 12 and 16 pieces, then 16, 20 and 24 without a preview`() {
        assertEquals(listOf(4, 6, 9, 12, 16, 16, 20, 24), steps.map(BeaverSteps::pieceCount))
        assertEquals(listOf(true, true, true, true, true, false, false, false), steps.map { BeaverSteps.settingsFor(it).preview > 0f })
    }

    @Test
    fun `shows the preview fainter as the steps go up`() {
        for (step in steps.drop(1)) assertTrue(BeaverSteps.settingsFor(step).preview <= BeaverSteps.settingsFor(step - 1).preview)
    }

    @Test
    fun `plays about the same number of pieces per round, more pictures when they are small`() {
        assertEquals(listOf(3, 3, 2, 2, 1, 1, 1, 1), steps.map { BeaverSteps.settingsFor(it).puzzles })
        for (step in steps) {
            val pieces = BeaverSteps.pieceCount(step) * BeaverSteps.settingsFor(step).puzzles
            assertTrue(pieces in 12..24, "step $step")
        }
    }

    @Test
    fun `keeps the pieces close to square`() {
        for ((cols, rows) in BeaverSteps.STEP_SETTINGS.values) {
            val ratio = (FIELD_WIDTH / cols) / (FIELD_HEIGHT / rows)
            assertTrue(ratio > 0.6f && ratio < 1.6f)
        }
    }

    @Test
    fun `starts 4-year-olds with 4 pieces and adds a step per year`() {
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 7), (4..10).map { BeaverSteps.startStepForAge(it) })
        assertEquals(1, BeaverSteps.startStepForAge(2))
        assertEquals(7, BeaverSteps.startStepForAge(14))
    }

    @Test
    fun `goes up with at most one mistake, stays with more, and goes down when stopped`() {
        assertEquals(1, BeaverSteps.stepChange(completed = true, mistakes = 0))
        assertEquals(1, BeaverSteps.stepChange(completed = true, mistakes = 1))
        assertEquals(0, BeaverSteps.stepChange(completed = true, mistakes = 2))
        assertEquals(-1, BeaverSteps.stepChange(completed = false, mistakes = 0))
    }

    @Test
    fun `is what the registry needs`() {
        assertEquals(BeaverSteps.MAX_STEP, BeaverSteps.maxStep)
        assertEquals(Animal.BEAVER, BeaverSteps.animal)
        assertEquals(3, BeaverSteps.startStepForAge(6))
    }

    // --- beaver pieces ---

    @Test
    fun `cuts neighbours so that a tab always meets a hole, with flat outer edges`() {
        for ((cols, rows) in listOf(2 to 2, 3 to 2, 4 to 3, 6 to 4)) {
            val pieces = cutPieces(cols, rows, Seeded((cols * rows).toLong()))
            assertEquals(cols * rows, pieces.size)
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val piece = pieces[r * cols + c]
                    assertEquals(r == 0, piece.top == 0)
                    assertEquals(r == rows - 1, piece.bottom == 0)
                    assertEquals(c == 0, piece.left == 0)
                    assertEquals(c == cols - 1, piece.right == 0)
                    if (c < cols - 1) assertEquals(-pieces[r * cols + c + 1].left, piece.right)
                    if (r < rows - 1) assertEquals(-pieces[(r + 1) * cols + c].top, piece.bottom)
                }
            }
        }
    }

    @Test
    fun `never puts the tray in the finished order`() {
        for (seed in 1L until 40L) {
            val order = trayOrder(4, Seeded(seed))
            assertEquals(listOf(0, 1, 2, 3), order.sorted())
            assertNotEquals(listOf(0, 1, 2, 3), order)
        }
    }

    // --- beaver pictures ---

    @Test
    fun `has enough different pictures for a round`() {
        assertEquals(BEAVER_PICTURES.size, BEAVER_PICTURES.map { it.id }.toSet().size)
        assertTrue(BEAVER_PICTURES.size >= steps.maxOf { BeaverSteps.settingsFor(it).puzzles } * 2)
        assertEquals(listOf("farm", "sea", "pond", "space", "garden", "town", "jungle", "winter"), BEAVER_PICTURES.map { it.id })
    }

    @Test
    fun `shows something of its own on every piece, even of the biggest puzzle`() {
        for (picture in BEAVER_PICTURES) {
            for ((cols, rows) in BeaverSteps.STEP_SETTINGS.values) {
                val cellWidth = FIELD_WIDTH / cols
                val cellHeight = FIELD_HEIGHT / rows
                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        val inside = picture.items.any { (_, x, y) ->
                            x >= c * cellWidth && x < (c + 1) * cellWidth && y >= r * cellHeight && y < (r + 1) * cellHeight
                        }
                        assertTrue(inside, "${picture.id} ${cols}x$rows piece $r,$c")
                    }
                }
            }
        }
    }

    @Test
    fun `keeps everything inside the picture`() {
        for (picture in BEAVER_PICTURES) {
            for ((_, x, y, size) in picture.items) {
                assertTrue(x - size / 2 >= 0 && x + size / 2 <= FIELD_WIDTH, picture.id)
                assertTrue(y - size / 2 >= 0 && y + size / 2 <= FIELD_HEIGHT, picture.id)
            }
        }
    }

    @Test
    fun `draws different pictures for one round`() {
        val ids = drawPictures(3, Seeded(5))
        assertEquals(3, ids.toSet().size)
        for (id in ids) pictureById(id)
    }

    // --- beaver puzzle round ---

    @Test
    fun `keeps a piece on its right place and finishes a picture with the last one`() {
        val round = PuzzleRound(step = 1, random = Seeded(2), pictures = listOf("farm", "sea", "pond"))
        assertEquals(3, round.puzzleCount)
        assertEquals(4, round.puzzle.tray.size)
        val first = round.puzzle.tray.first()
        assertEquals(SelectOutcome.SELECTED, round.select(first))
        assertEquals(PlaceOutcome.RIGHT, round.place(first))
        assertTrue(first in round.puzzle.placed)
        assertFalse(first in round.puzzle.tray)
        assertNull(round.select(first))
        assertEquals(PlaceOutcome.PUZZLE_DONE, solvePuzzle(round))
        assertTrue(round.puzzleDone)
        assertTrue(round.nextPuzzle())
        assertEquals(1, round.index)
        assertEquals("sea", round.puzzle.picture)
        assertEquals(4, round.puzzle.tray.size)
        assertEquals(PlaceOutcome.PUZZLE_DONE, solvePuzzle(round))
        round.nextPuzzle()
        assertEquals(PlaceOutcome.ROUND_DONE, solvePuzzle(round))
        assertTrue(round.completed)
        assertFalse(round.nextPuzzle())
        val result = round.result()
        assertTrue(result.completed)
        assertEquals(0, result.mistakes)
        assertEquals(12, result.total)
        assertEquals(1, result.stepChange)
        assertEquals(BeaverClosing.PERFECT, round.closing)
    }

    @Test
    fun `counts a wrong place as one mistake and sends the piece back`() {
        val round = PuzzleRound(step = 2, random = Seeded(4))
        val piece = round.puzzle.tray[0]
        round.select(piece)
        assertEquals(PlaceOutcome.WRONG, round.place((piece + 1) % 6))
        assertEquals(1, round.mistakes)
        assertNull(round.selected)
        assertTrue(piece in round.puzzle.tray)
        assertEquals(0, round.puzzle.placed.size)
    }

    @Test
    fun `asks for a piece first when a place is tapped with none chosen, without a mistake`() {
        val round = PuzzleRound(step = 1, random = Seeded(6))
        assertEquals(PlaceOutcome.NO_PIECE, round.place(0))
        assertEquals(0, round.mistakes)
    }

    @Test
    fun `ignores places that are taken and lets the child put a chosen piece down again`() {
        val round = PuzzleRound(step = 1, random = Seeded(8))
        val (a, b) = round.puzzle.tray
        round.select(a)
        round.place(a)
        round.select(b)
        assertNull(round.place(a))
        assertEquals(b, round.selected)
        assertEquals(SelectOutcome.DESELECTED, round.select(b))
        assertNull(round.selected)
    }

    @Test
    fun `ignores places outside the frame`() {
        val round = PuzzleRound(step = 1, random = Seeded(9))
        round.select(round.puzzle.tray[0])
        assertNull(round.place(-1))
        assertNull(round.place(4))
    }

    @Test
    fun `lights up the right place after a piece went wrong twice`() {
        val round = PuzzleRound(step = 3, random = Seeded(10))
        val piece = round.puzzle.tray[0]
        repeat(HELP_AFTER_TRIES) {
            round.select(piece)
            assertNull(round.helpPlace)
            round.place((piece + 1) % 9)
        }
        round.select(piece)
        assertEquals(piece, round.helpPlace)
    }

    @Test
    fun `completes with mistakes too, a star, and the step stays with more than one mistake`() {
        val round = PuzzleRound(step = 5, random = Seeded(12))
        val piece = round.puzzle.tray[0]
        repeat(2) {
            round.select(piece)
            round.place((piece + 1) % 16)
        }
        solveRound(round)
        val result = round.result()
        assertTrue(result.completed)
        assertEquals(2, result.mistakes)
        assertEquals(0, result.stepChange)
        assertEquals(BeaverClosing.DONE, round.closing)
    }

    @Test
    fun `has not started before the first tap, and stopping goes down a step`() {
        val round = PuzzleRound(step = 1, random = Random(3))
        assertFalse(round.started)
        round.select(round.puzzle.tray[0])
        assertTrue(round.started)
        assertFalse(round.result().completed)
        assertEquals(-1, round.result().stepChange)
        val stopped = round.stoppedEarlyResult()
        assertEquals(false, stopped.star)
        assertEquals(-1, stopped.stepChange)
    }

    @Test
    fun `gives a star for a finished round and moves the step by the beaver rule`() = runTest {
        val store = MemoryStore()
        val startStep = BeaverSteps.startStepForAge(7)
        val round = PuzzleRound(step = startStep, random = Seeded(14))
        solveRound(round)
        val outcome = applyRoundResult(store, 1, Avatar.entries.first(), 7, BeaverSteps, round.result())
        assertTrue(outcome.starEarned)
        assertEquals(1, outcome.stars)
        assertEquals(4, outcome.previousStep)
        assertEquals(5, outcome.step)
    }

    // --- beaver layout ---

    @Test
    fun `puts the tray beside the frame on wide screens and below it on phones`() {
        assertTrue(fitLayout(1000f, 560f, 4, 3, 12).side)
        val phone = fitLayout(360f, 620f, 4, 3, 12)
        assertFalse(phone.side)
        assertTrue(phone.boardWidth <= 360f)
    }

    @Test
    fun `fits the frame and the whole tray into the room there is`() {
        for (step in steps) {
            val (cols, rows) = BeaverSteps.settingsFor(step)
            for ((width, height) in listOf(360f to 620f, 1000f to 560f, 1280f to 640f)) {
                val layout = fitLayout(width, height, cols, rows, cols * rows)
                assertTrue(layout.boardWidth >= 220f, "step $step ${width}x$height")
                assertTrue(layout.boardWidth * 0.75f <= height)
            }
        }
    }

    @Test
    fun `keeps places big enough for fingers, letting the tray scroll where the room is too small`() {
        for (step in steps) {
            val (cols, rows) = BeaverSteps.settingsFor(step)
            for ((width, height) in listOf(340f to 420f, 660f to 250f, 1200f to 560f)) {
                val play = fitPlay(width, height, cols, rows, cols * rows, minCell = 48f)
                val board = play.layout.boardWidth
                assertTrue(minOf(board / cols, board * PICTURE_ASPECT / rows) >= 48f - 0.01f, "step $step ${width}x$height")
                assertTrue(board * PICTURE_ASPECT <= height)
            }
        }
        // Where the web's layout keeps places big enough, nothing changes.
        val wide = fitPlay(1000f, 560f, 4, 3, 12, minCell = 48f)
        assertEquals(PlayLayout(fitLayout(1000f, 560f, 4, 3, 12), scrollTray = false, trayGap = 14f), wide)
    }

    @Test
    fun `on an upright phone a big puzzle's frame takes the whole width and the tray shows every piece`() {
        // Step 8 (6 x 4) on a 411 x 914 phone: the room the frame and the tray get there.
        val play = fitPlay(355f, 567f, 6, 4, 24, minCell = 48f, minPiece = 40f, trayPadding = 10f)
        val layout = play.layout
        assertFalse(layout.side)
        assertFalse(play.scrollTray)
        assertEquals(355f, layout.boardWidth)
        assertTrue(layout.pieceWidth >= 40f)
        val perRow = ((355f + play.trayGap) / (layout.pieceWidth + play.trayGap)).toInt()
        val rows = (24 + perRow - 1) / perRow
        assertTrue(layout.boardWidth * PICTURE_ASPECT + 14f + rows * (layout.pieceHeight + play.trayGap) - play.trayGap <= 567f - 20f)
    }

    @Test
    fun `where the tray cannot show every piece it scrolls and lets the next row peek out`() {
        // Step 8 on a 360 x 720 phone.
        val play = fitPlay(304f, 373f, 6, 4, 24, minCell = 48f, minPiece = 40f, trayPadding = 10f)
        val layout = play.layout
        assertFalse(layout.side)
        assertTrue(play.scrollTray)
        assertEquals(288f, layout.boardWidth)
        assertTrue(layout.pieceWidth >= 40f)
        val room = 373f - layout.boardWidth * PICTURE_ASPECT - 14f - 10f
        val rowHeight = layout.pieceHeight + play.trayGap
        val lastRow = (room + play.trayGap) % rowHeight
        assertTrue(lastRow > play.trayGap + 0.2f * layout.pieceHeight, "the last row in view shows only in part")
    }

    private class MemoryStore : ProgressStore {
        private val steps = mutableMapOf<Animal, Int>()
        private var stars = 0
        override suspend fun step(profileId: Long, animal: Animal): Int? = steps[animal]
        override suspend fun setStep(profileId: Long, animal: Animal, step: Int) {
            steps[animal] = step
        }
        override suspend fun stars(profileId: Long, avatar: Avatar, animal: Animal): Int = stars
        override suspend fun addStar(profileId: Long, avatar: Avatar, animal: Animal): Int = ++stars
        override suspend fun wearMedal(profileId: Long, avatar: Avatar, animal: Animal) = Unit
    }
}
