package io.github.benjaminchrist84.animalpark.feature.squirrel.logic

import io.github.benjaminchrist84.animalpark.core.domain.ProgressStore
import io.github.benjaminchrist84.animalpark.core.domain.Round
import io.github.benjaminchrist84.animalpark.core.domain.applyRoundResult
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.Avatar
import io.github.benjaminchrist84.animalpark.core.model.RoundResult
import kotlinx.coroutines.test.runTest
import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Port of the web's `squirrel.test.js` (steps, groups, round length, the three task makers and the board). */
class SquirrelLogicTest {
    private val steps = SquirrelSteps.MIN_STEP..SquirrelSteps.MAX_STEP
    private val seeds = 1..40
    private fun settings(step: Int) = SquirrelSteps.SETTINGS.getValue(step)

    // --- steps --------------------------------------------------------------------

    @Test
    fun `has a setting for every step, growing harder`() {
        for (step in steps.drop(1)) {
            val now = settings(step)
            val before = settings(step - 1)
            assertTrue(now.sort.things >= before.sort.things)
            assertTrue(now.order.count >= before.order.count)
            assertTrue(now.odd.count >= before.odd.count)
            assertTrue(now.variants.size >= before.variants.size)
        }
    }

    @Test
    fun `opens sorting and ordering at once, and all variants from step 2`() {
        assertEquals(listOf(SquirrelVariant.SORT, SquirrelVariant.ORDER), settings(1).variants)
        for (step in steps.drop(1)) assertEquals(SquirrelSteps.VARIANTS, settings(step).variants)
    }

    @Test
    fun `has the same number of things in every basket, and groups enough for every step`() {
        for (step in steps) {
            val s = settings(step)
            assertEquals(0, s.sort.things % s.sort.baskets)
            assertTrue(SquirrelGroups.setsFor(s.sort.levels, s.sort.baskets).isNotEmpty(), "sort $step")
            assertTrue(SquirrelGroups.setsFor(s.odd.levels, 2).isNotEmpty(), "odd $step")
        }
    }

    @Test
    fun `starts each age at its step`() {
        for ((age, step) in listOf(3 to 1, 4 to 1, 5 to 2, 6 to 3, 7 to 4, 8 to 5, 9 to 6, 10 to 7, 12 to 7)) {
            assertEquals(step, SquirrelSteps.startStepForAge(age), "age $age")
        }
    }

    @Test
    fun `picks every open variant, and not the one of the round before`() {
        val random = Random(3)
        assertEquals(setOf(SquirrelVariant.SORT, SquirrelVariant.ORDER), List(40) { SquirrelSteps.pickVariant(1, null, random) }.toSet())
        assertEquals(SquirrelSteps.VARIANTS.toSet(), List(60) { SquirrelSteps.pickVariant(5, null, random) }.toSet())
        repeat(20) { assertNotEquals(SquirrelVariant.ODD, SquirrelSteps.pickVariant(5, SquirrelVariant.ODD, random)) }
    }

    @Test
    fun `goes up after a completed round and down after a failed one, within the steps`() = runTest {
        val store = MemoryStore(3)
        val step = applyRoundResult(store, 1, Avatar.entries.first(), 6, SquirrelSteps, RoundResult(true, 0, 5))
        assertEquals(4, step.step)
        assertTrue(step.starEarned)
        val down = applyRoundResult(store, 1, Avatar.entries.first(), 6, SquirrelSteps, RoundResult(false, 1, 5))
        assertEquals(3, down.step)
        assertFalse(down.starEarned)
    }

    @Test
    fun `is the game the registry picks up`() {
        assertEquals(SquirrelSteps.MAX_STEP, SquirrelSteps.maxStep)
        assertEquals(1, SquirrelSteps.startStepForAge(4))
        assertEquals(Animal.SQUIRREL, SquirrelSteps.animal)
    }

    // --- groups -------------------------------------------------------------------

    @Test
    fun `never puts a thing into two groups of one set, nor a basket picture among the things`() {
        for (set in SquirrelGroups.SETS) {
            val all = set.groups.flatMap { it.things }
            assertEquals(all.size, all.toSet().size, set.groups.toString())
            for (group in set.groups) assertFalse(group.icon in all, group.id)
        }
    }

    @Test
    fun `has enough things in every group for the biggest task`() {
        val most = steps.maxOf { settings(it).sort.things / settings(it).sort.baskets }
        val oddMost = steps.maxOf { settings(it).odd.count - 1 }
        for (group in SquirrelGroup.entries) {
            assertTrue(group.things.size >= maxOf(most, oddMost), group.id)
            assertEquals(group.things.size, group.things.toSet().size, group.id)
        }
        assertTrue(SquirrelGroups.SIZE_THINGS.size >= steps.maxOf { settings(it).order.count })
    }

    @Test
    fun `uses every group in a set`() {
        assertEquals(SquirrelGroup.entries.toSet(), SquirrelGroups.SETS.flatMap { it.groups }.toSet())
    }

    // --- round length ---------------------------------------------------------------

    @Test
    fun `asks fewer sorting and ordering tasks, as they take many taps`() {
        assertEquals(5, SquirrelTasks.taskCountFor(SquirrelVariant.ODD, 4))
        assertEquals(5, SquirrelTasks.taskCountFor(SquirrelVariant.SORT, 4))
        assertEquals(15, SquirrelTasks.taskCountFor(SquirrelVariant.ODD, 9))
        assertEquals(SquirrelTasks.MAX_SORT_TASKS, SquirrelTasks.taskCountFor(SquirrelVariant.SORT, 9))
        assertEquals(SquirrelTasks.MAX_ORDER_TASKS, SquirrelTasks.taskCountFor(SquirrelVariant.ORDER, 9))
        assertEquals(minOf(10, SquirrelTasks.MAX_ORDER_TASKS), SquirrelTasks.taskCountFor(SquirrelVariant.ORDER, 6))
    }

    // --- sort tasks -------------------------------------------------------------------

    @Test
    fun `sort - the same number of things for each basket, all from its group`() {
        for (step in steps) {
            val s = settings(step).sort
            for (seed in seeds) {
                val task = SquirrelTasks.createSortTask(step, Random(seed))
                assertEquals(s.baskets, task.groups.size)
                assertEquals(s.things, task.things.size)
                assertEquals(task.things.indices.toList(), task.things.map { it.id })
                assertEquals(s.things, task.things.map { it.picture }.toSet().size)
                assertTrue(SquirrelGroups.SETS.any { set -> set.level in s.levels && set.groups.containsAll(task.groups) })
                for (group in task.groups) {
                    val mine = task.things.filter { it.target == group }
                    assertEquals(s.things / s.baskets, mine.size)
                    for (thing in mine) assertTrue(thing.picture in group.things)
                }
            }
        }
    }

    // --- order tasks ------------------------------------------------------------------

    @Test
    fun `order - things of growing size with one place each, mixed up`() {
        for (step in steps) {
            val s = settings(step).order
            val kinds = mutableSetOf<String>()
            for (seed in seeds) {
                val task = SquirrelTasks.createOrderTask(step, Random(seed))
                kinds += when {
                    task.byRealSize -> "real"
                    task.bigFirst -> "bigFirst"
                    else -> "smallFirst"
                }
                assertEquals(s.count, task.places)
                assertEquals((0 until s.count).toList(), task.things.map { it.target }.sorted())
                assertTrue(task.things.withIndex().any { (i, thing) -> thing.target != i })
                val byPlace = task.things.sortedBy { it.target }
                val pictures = task.things.map { it.picture }.toSet()
                if (task.byRealSize) {
                    // Different things drawn alike, in the order of one chain.
                    assertEquals(s.count, pictures.size)
                    assertTrue(task.things.all { it.size == SquirrelTasks.REAL_SIZE_LOOK })
                    val chain = SquirrelGroups.REAL_SIZE_CHAINS.first { byPlace[0].picture in it }
                    val positions = byPlace.map { chain.indexOf(it.picture) }
                    for (i in 1 until s.count) assertTrue(positions[i] > positions[i - 1])
                    assertEquals(SquirrelTasks.PROMPT_ORDER_REAL, task.promptKey)
                    continue
                }
                assertEquals(1, pictures.size)
                val sizes = byPlace.map { it.size }
                val growing = if (task.bigFirst) sizes.reversed() else sizes
                assertTrue(abs(growing[0] - s.smallest) < 0.005)
                assertTrue(abs(growing[s.count - 1] - 1) < 0.005)
                for (i in 1 until s.count) assertTrue(growing[i] > growing[i - 1] + 0.08)
                assertEquals(if (task.bigFirst) SquirrelTasks.PROMPT_ORDER_BIG_FIRST else SquirrelTasks.PROMPT_ORDER, task.promptKey)
            }
            val expected = buildSet {
                add("smallFirst")
                if (s.reverse) add("bigFirst")
                if (s.real > 0) add("real")
            }
            assertEquals(expected, kinds, "step $step")
        }
    }

    @Test
    fun `has real-size chains long enough for every step`() {
        val most = steps.filter { settings(it).order.real > 0 }.maxOf { settings(it).order.count }
        assertTrue(SquirrelGroups.REAL_SIZE_CHAINS.any { it.size >= most })
    }

    // --- odd tasks ---------------------------------------------------------------------

    @Test
    fun `odd - one picture of another group among the others`() {
        for (step in steps) {
            val s = settings(step).odd
            for (seed in seeds) {
                val task = SquirrelTasks.createOddTask(step, Random(seed))
                assertEquals(s.count, task.pictures.size)
                assertEquals(s.count, task.pictures.toSet().size)
                assertTrue(task.answer in task.pictures)
                assertTrue(task.answer in task.otherGroup.things)
                for (picture in task.pictures) if (picture != task.answer) assertTrue(picture in task.group.things)
                assertTrue(
                    SquirrelGroups.SETS.any { it.level in s.levels && task.group in it.groups && task.otherGroup in it.groups },
                )
            }
        }
    }

    // --- board ---------------------------------------------------------------------------

    @Test
    fun `takes a thing only onto its own target, and is finished when all are in place`() {
        val board = Board(listOf(SortThing(0, "🍌", SquirrelGroup.FRUIT), SortThing(1, "🐶", SquirrelGroup.ANIMALS)))
        assertEquals(PlaceOutcome(correct = false, finished = false), board.place(0, SquirrelGroup.ANIMALS))
        assertFalse(board.isPlaced(0))
        assertEquals(PlaceOutcome(correct = true, finished = false), board.place(0, SquirrelGroup.FRUIT))
        assertNull(board.place(0, SquirrelGroup.FRUIT))
        assertNull(board.place(7, SquirrelGroup.FRUIT))
        assertEquals(PlaceOutcome(correct = true, finished = true), board.place(1, SquirrelGroup.ANIMALS))
        assertTrue(board.finished)
    }

    @Test
    fun `follows the quiz rule - wrong drops are one mistake per task, a star only without one`() {
        val random = Random(9)
        val round = Round(2) { SquirrelTasks.createSortTask(1, random) }
        // Task 1: two wrong drops, then everything right.
        var board = Board(round.current.things)
        val first = round.current.things.first()
        val wrong = round.current.groups.first { it != first.target }
        repeat(2) { if (assertNotNull(board.place(first.id, wrong)).correct.not()) round.miss() }
        for (thing in round.current.things) board.place(thing.id, thing.target)
        assertTrue(board.finished)
        assertTrue(round.answer(round.current.answer))
        round.next()
        // Task 2: all right.
        board = Board(round.current.things)
        for (thing in round.current.things) board.place(thing.id, thing.target)
        round.answer(round.current.answer)
        assertFalse(round.next())
        assertEquals(RoundResult(completed = false, mistakes = 1, total = 2), round.result())
    }

    @Test
    fun `parses every target id it writes`() {
        val targets = listOf(
            SquirrelTarget.Thing(3),
            SquirrelTarget.Basket(SquirrelGroup.SEA_ANIMALS),
            SquirrelTarget.Place(5),
            SquirrelTarget.Picture("🕊️"),
        )
        for (target in targets) assertEquals(target, SquirrelTarget.parse(target.id))
        assertNull(SquirrelTarget.parse("basket:nothing"))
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
