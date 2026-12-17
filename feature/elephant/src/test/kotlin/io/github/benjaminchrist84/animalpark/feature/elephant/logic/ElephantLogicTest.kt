package io.github.benjaminchrist84.animalpark.feature.elephant.logic

import io.github.benjaminchrist84.animalpark.core.domain.ProgressStore
import io.github.benjaminchrist84.animalpark.core.domain.Round
import io.github.benjaminchrist84.animalpark.core.domain.applyRoundResult
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.Avatar
import io.github.benjaminchrist84.animalpark.core.model.RoundResult
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Port of the web's `elephant.test.js` (steps, pictures, memory deck and board, "What is missing?"). */
class ElephantLogicTest {
    private val steps = ElephantSteps.MIN_STEP..ElephantSteps.MAX_STEP
    private val seeds = 1..40

    /** A board with known places: a a b b c c (ids 0..5). */
    private fun knownBoard() = MemoryBoard(listOf("a", "a", "b", "b", "c", "c").mapIndexed { id, picture -> MemoryCard(id, picture) })

    // --- steps --------------------------------------------------------------------

    @Test
    fun `has a setting for every step, growing harder`() {
        for (step in steps.drop(1)) {
            val now = ElephantSteps.SETTINGS.getValue(step)
            val before = ElephantSteps.SETTINGS.getValue(step - 1)
            assertTrue(now.pairs >= before.pairs)
            assertTrue(now.show >= before.show)
            assertTrue(now.options >= before.options)
            assertTrue(now.lookMsPerPicture <= before.lookMsPerPicture)
        }
    }

    @Test
    fun `starts each age at its step`() {
        for ((age, step) in listOf(3 to 1, 4 to 1, 5 to 2, 6 to 3, 7 to 4, 10 to 7, 12 to 7)) {
            assertEquals(step, ElephantSteps.startStepForAge(age), "age $age")
        }
    }

    @Test
    fun `picks both variants`() {
        val random = Random(3)
        val picked = List(40) { ElephantSteps.pickVariant(random) }.toSet()
        assertEquals(ElephantSteps.VARIANTS.toSet(), picked)
    }

    @Test
    fun `goes up after a completed round and down after a failed one, within the steps`() = runTest {
        val store = MemoryStore(3)
        suspend fun apply(completed: Boolean) = applyRoundResult(store, 1, Avatar.GIRL, 6, ElephantSteps, RoundResult(completed, 0, 3))
        assertEquals(4, apply(true).step)
        assertEquals(3, apply(false).step)
        val top = MemoryStore(ElephantSteps.MAX_STEP)
        assertEquals(ElephantSteps.MAX_STEP, applyRoundResult(top, 1, Avatar.GIRL, 4, ElephantSteps, RoundResult(true, 0, 3)).step)
    }

    // --- pictures -----------------------------------------------------------------

    @Test
    fun `has an emoji for every picture, and each picture in one kind only`() {
        for (id in ElephantPictures.ALL) assertTrue(!ElephantPictures.emojiOf(id).isNullOrEmpty(), id)
        assertEquals(ElephantPictures.ALL.size, ElephantPictures.ALL.toSet().size)
    }

    @Test
    fun `has enough pictures of each kind for the hardest step`() {
        val hardest = ElephantSteps.SETTINGS.getValue(ElephantSteps.MAX_STEP)
        for (list in ElephantPictures.KINDS.values) {
            assertTrue(list.size >= hardest.pairs)
            assertTrue(list.size >= hardest.show + hardest.options - 1)
        }
    }

    // --- memory deck --------------------------------------------------------------

    @Test
    fun `every picture exactly twice, as many pairs as the step says`() {
        for (step in steps) {
            val settings = ElephantSteps.SETTINGS.getValue(step)
            for (seed in seeds) {
                val cards = ElephantTasks.createMemoryDeck(step, Random(seed))
                assertEquals(settings.pairs * 2, cards.size)
                assertEquals(cards.indices.toList(), cards.map { it.id })
                assertTrue(cards.groupingBy { it.picture }.eachCount().values.all { it == 2 })
                if (settings.sameKind) assertEquals(1, cards.map { ElephantPictures.kindOf(it.picture) }.toSet().size)
            }
        }
    }

    @Test
    fun `lays out every board size in a grid`() {
        for (step in steps) {
            val count = ElephantSteps.SETTINGS.getValue(step).pairs * 2
            assertEquals(0, count % ElephantTasks.boardColumns(count), "count $count")
        }
    }

    // --- memory board -------------------------------------------------------------

    @Test
    fun `finds a pair without mistakes`() {
        val board = knownBoard()
        assertIs<TurnOutcome.First>(board.turn(0))
        val pair = assertIs<TurnOutcome.Pair>(board.turn(1))
        assertEquals(listOf(0, 1), pair.cards)
        assertEquals(false, pair.mistake)
        assertEquals(1, board.pairsFound)
        assertTrue(board.isMatched(0))
    }

    @Test
    fun `counts no mistake when both cards were new`() {
        val board = knownBoard()
        board.turn(0)
        val outcome = assertIs<TurnOutcome.NoPair>(board.turn(2))
        assertEquals(false, outcome.mistake)
        assertNull(outcome.reason)
        assertEquals(0, board.mistakes)
    }

    @Test
    fun `counts a mistake when the second card was seen before`() {
        val board = knownBoard()
        board.turn(0)
        board.turn(2)
        board.hide()
        board.turn(4) // new card c; its partner 5 is unknown
        val outcome = assertIs<TurnOutcome.NoPair>(board.turn(2))
        assertEquals(true, outcome.mistake)
        assertEquals(MistakeReason.SEEN_CARD, outcome.reason)
        assertEquals(1, board.mistakes)
    }

    @Test
    fun `counts a mistake when the partner of the first card was seen before`() {
        val board = knownBoard()
        board.turn(0) // a
        board.turn(2) // b
        board.hide()
        board.turn(3) // b again: its partner 2 is known
        val outcome = assertIs<TurnOutcome.NoPair>(board.turn(4))
        assertEquals(true, outcome.mistake)
        assertEquals(MistakeReason.SEEN_PARTNER, outcome.reason)
    }

    @Test
    fun `counts at most one mistake per try`() {
        val board = knownBoard()
        board.turn(0)
        board.turn(2)
        board.hide()
        board.turn(3)
        board.turn(0) // both reasons at once
        assertEquals(1, board.mistakes)
    }

    @Test
    fun `ignores cards that are up, found, or while two are up`() {
        val board = knownBoard()
        board.turn(0)
        assertNull(board.turn(0))
        board.turn(2)
        assertNull(board.turn(4))
        board.hide()
        board.turn(0)
        board.turn(1)
        assertNull(board.turn(1))
    }

    /** Plays a whole board: [wrongTries] tries with a known card first, then all pairs. */
    private fun play(wrongTries: Int): MemoryBoard {
        val board = knownBoard()
        board.turn(0)
        board.turn(2)
        board.hide()
        repeat(wrongTries) {
            board.turn(0)
            board.turn(2)
            board.hide()
        }
        for ((a, b) in listOf(0 to 1, 2 to 3, 4 to 5)) {
            board.turn(a)
            board.turn(b)
        }
        return board
    }

    @Test
    fun `is completed with up to 3 mistakes`() {
        assertEquals(3, MemoryBoard.MAX_MISTAKES)
        assertEquals(RoundResult(completed = true, mistakes = 0, total = 3), play(0).result())
        assertEquals(RoundResult(completed = true, mistakes = 3, total = 3), play(3).result())
        assertEquals(RoundResult(completed = false, mistakes = 4, total = 3), play(4).result())
    }

    @Test
    fun `has no result before all pairs are found`() {
        assertFailsWith<IllegalStateException> { knownBoard().result() }
    }

    @Test
    fun `closes with its own words, not the quiz ones`() {
        assertEquals(MemoryClosing.STAR, memoryClosing(RoundResult(completed = true, mistakes = 0, total = 3)))
        assertEquals(MemoryClosing.TRY, memoryClosing(RoundResult(completed = false, mistakes = 4, total = 3)))
    }

    // --- what is missing ----------------------------------------------------------

    @Test
    fun `one picture goes missing and is among the options`() {
        for (step in steps) {
            val settings = ElephantSteps.SETTINGS.getValue(step)
            for (seed in seeds) {
                val task = ElephantTasks.createMissingTask(step, Random(seed))
                assertEquals(settings.show, task.shown.size)
                assertEquals(settings.show, task.shown.toSet().size)
                assertTrue(task.answer in task.shown)
                assertEquals(task.shown.filter { it != task.answer }.sorted(), task.after.filterNotNull().sorted())
                assertEquals(!settings.shuffle, task.after.contains(null))
                if (!settings.shuffle) assertEquals(task.answer, task.shown[task.after.indexOf(null)])
                assertEquals(settings.options, task.options.size)
                assertEquals(settings.options, task.options.toSet().size)
                assertTrue(task.answer in task.options)
                // The other choices were never shown, so only the missing picture is right.
                for (id in task.options) if (id != task.answer) assertTrue(id !in task.shown)
                assertEquals(settings.lookMsPerPicture * settings.show, task.lookMs)
                if (settings.sameKind) assertEquals(1, (task.shown + task.options).map(ElephantPictures::kindOf).toSet().size)
            }
        }
    }

    @Test
    fun `follows the quiz rule - every wrong picture is a mistake, a star only without one`() {
        val random = Random(5)
        val round = Round(3) { ElephantTasks.createMissingTask(1, random) }
        round.answer(round.current.answer)
        round.next()
        round.answer(round.current.options.first { it != round.current.answer })
        round.next()
        round.answer(round.current.answer)
        assertEquals(RoundResult(completed = false, mistakes = 1, total = 3), round.result())
    }

    @Test
    fun `parses the targets it writes`() {
        for (target in listOf(ElephantTarget.Card(7), ElephantTarget.Ready, ElephantTarget.Option("iceCream"))) {
            assertEquals(target, assertNotNull(ElephantTarget.parse(target.id)))
        }
        assertNull(ElephantTarget.parse("choice:1"))
    }

    private class MemoryStore(private val start: Int?) : ProgressStore {
        private var step: Int? = null
        private var stars = 0
        override suspend fun step(profileId: Long, animal: Animal): Int? = step ?: start
        override suspend fun setStep(profileId: Long, animal: Animal, step: Int) {
            this.step = step
        }
        override suspend fun stars(profileId: Long, avatar: Avatar, animal: Animal): Int = stars
        override suspend fun addStar(profileId: Long, avatar: Avatar, animal: Animal): Int = ++stars
        override suspend fun wearMedal(profileId: Long, avatar: Avatar, animal: Animal) = Unit
    }
}
