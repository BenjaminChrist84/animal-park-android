package io.github.benjaminchrist84.animalpark.feature.penguin.logic

import io.github.benjaminchrist84.animalpark.core.domain.ProgressStore
import io.github.benjaminchrist84.animalpark.core.domain.applyRoundResult
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.Avatar
import kotlinx.coroutines.test.runTest
import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Port of the web's `penguin.test.js` (steps, "Where is …?", "Lay a path"). */
class PenguinLogicTest {
    private val steps = PenguinSteps.MIN_STEP..PenguinSteps.MAX_STEP
    private val seeds = 1..60

    // --- steps ---------------------------------------------------------------------------

    @Test
    fun `is a complete game entry for the registry`() {
        assertEquals(Animal.PENGUIN, PenguinSteps.animal)
        assertEquals(8, PenguinSteps.maxStep)
        assertEquals(3, PenguinSteps.startStepForAge(6))
    }

    @Test
    fun `starts each age at its step`() {
        listOf(3 to 1, 4 to 1, 5 to 2, 6 to 3, 7 to 4, 8 to 5, 10 to 7, 12 to 7).forEach { (age, step) ->
            assertEquals(step, PenguinSteps.startStepForAge(age), "age $age")
        }
    }

    @Test
    fun `opens laying a path where 6-year-olds start, not before`() {
        assertEquals(PenguinSteps.startStepForAge(6), PenguinSteps.PATH_FROM_STEP)
        assertEquals(listOf(PenguinVariant.WHERE), PenguinSteps.variantsForStep(PenguinSteps.startStepForAge(4)))
        assertEquals(listOf(PenguinVariant.WHERE), PenguinSteps.variantsForStep(PenguinSteps.startStepForAge(5)))
        for (step in steps.filter { it >= PenguinSteps.PATH_FROM_STEP }) {
            assertEquals(listOf(PenguinVariant.WHERE, PenguinVariant.PATH), PenguinSteps.variantsForStep(step))
        }
        val random = Random(4)
        assertEquals(PenguinVariant.entries.toSet(), List(40) { PenguinSteps.pickVariant(PenguinSteps.PATH_FROM_STEP, random) }.toSet())
        assertEquals(setOf(PenguinVariant.WHERE), List(40) { PenguinSteps.pickVariant(1, random) }.toSet())
    }

    @Test
    fun `grows harder with the step`() {
        for (step in steps.drop(1)) {
            val now = PenguinSteps.STEP_SETTINGS.getValue(step)
            val before = PenguinSteps.STEP_SETTINGS.getValue(step - 1)
            assertTrue(now.where.relations.size >= before.where.relations.size)
            assertTrue(now.where.items >= before.where.items)
            assertTrue(now.path.width * now.path.height >= before.path.width * before.path.height)
            assertTrue(now.path.maxLength >= before.path.maxLength)
            assertTrue(now.path.holes >= before.path.holes)
        }
    }

    @Test
    fun `starts with above and below, adds left and right where 6-year-olds start`() {
        assertEquals(listOf(Relation.ABOVE, Relation.BELOW), PenguinSteps.STEP_SETTINGS.getValue(1).where.relations)
        for (step in steps.filter { it < PenguinSteps.startStepForAge(6) }) {
            assertFalse(Relation.LEFT in PenguinSteps.STEP_SETTINGS.getValue(step).where.relations)
        }
        assertTrue(Relation.LEFT in PenguinSteps.STEP_SETTINGS.getValue(PenguinSteps.startStepForAge(6)).where.relations)
    }

    @Test
    fun `has fewer paths than quiz tasks per round`() {
        assertEquals(listOf(3, 4, 5, 5), listOf(4, 6, 8, 10).map(PenguinSteps::pathsPerRound))
    }

    @Test
    fun `moves the step of a path round like the frog - up with at most one miss`() {
        assertEquals(1, PenguinSteps.pathStepChange(completed = true, mistakes = 0))
        assertEquals(1, PenguinSteps.pathStepChange(completed = true, mistakes = 1))
        assertEquals(0, PenguinSteps.pathStepChange(completed = true, mistakes = 4))
        assertEquals(-1, PenguinSteps.pathStepChange(completed = false, mistakes = 0))
        assertTrue(PenguinSteps.pathPerfect(0))
        assertFalse(PenguinSteps.pathPerfect(3))
    }

    @Test
    fun `gives a star for a solved path round even with misses, and keeps the step`() = runTest {
        val store = MemoryStore(step = 5)
        val round = PathRound(4) { LEVEL }
        repeat(3) { round.run(listOf(Arrow.RIGHT)) }
        repeat(4) {
            round.run(LEVEL.shortest)
            round.next()
        }
        val outcome = applyRoundResult(store, 1, Avatar.entries.first(), 8, PenguinSteps, round.finishedResult())
        assertTrue(outcome.starEarned)
        assertEquals(5, outcome.step)
    }

    @Test
    fun `stopping a path round early gives no star and lowers the step`() = runTest {
        val store = MemoryStore(step = 5)
        val round = PathRound(4) { LEVEL }
        round.run(listOf(Arrow.RIGHT))
        val outcome = applyRoundResult(store, 1, Avatar.entries.first(), 8, PenguinSteps, round.stoppedEarlyResult())
        assertFalse(outcome.starEarned)
        assertEquals(4, outcome.step)
    }

    // --- Where is …? -----------------------------------------------------------------------

    @Test
    fun `one right thing, the asked kind in the asked place`() {
        for (step in steps) {
            val settings = PenguinSteps.STEP_SETTINGS.getValue(step).where
            for (seed in seeds) {
                val task = createWhereTask(step, Random(seed))
                val scene = task.scene
                assertEquals(settings.items, scene.items.size)
                assertEquals(settings.refs, scene.refs.size)
                assertTrue(task.relation in settings.relations)
                assertEquals("penguin.where.${task.relation.id}", task.promptKey)
                // The answer is the only thing that fits the words.
                assertEquals(listOf(task.answer), matchingItems(task).map { it.id })
                // Every thing has its own slot inside the grid; plain cells never hold a reference.
                assertEquals(scene.items.size, scene.items.map { it.slot }.toSet().size)
                for (item in scene.items) {
                    assertTrue(item.col in 0 until scene.cols)
                    assertTrue(item.row in 0 until scene.rows)
                    val onRef = scene.refs.any { it.col == item.col && it.row == item.row }
                    assertEquals(item.layer != null, onRef)
                    if (item.layer != null) assertTrue(Relation.FRONT in settings.relations)
                }
                if (!settings.mixed) assertEquals(setOf(Thing.FISH), scene.items.map { it.thing }.toSet())
                assertEquals(scene.items.indices.toList(), scene.items.map { it.id })
            }
        }
    }

    @Test
    fun `puts things only on clear places next to a reference`() {
        for (step in steps) {
            val relations = PenguinSteps.STEP_SETTINGS.getValue(step).where.relations
            val clear = (listOf(Relation.ABOVE, Relation.BELOW, Relation.LEFT, Relation.RIGHT) + relations).toSet()
            for (seed in seeds) {
                val scene = createWhereTask(step, Random(seed)).scene
                val places = scene.refs.flatMap { ref -> clear.map { slotOf(ref, it) } }.toSet()
                for (item in scene.items) assertTrue(item.slot in places, "step $step seed $seed")
            }
        }
    }

    @Test
    fun `puts things in front of or behind a reference only when asked or when clear places run out`() {
        for (step in steps) {
            for (seed in seeds) {
                val task = createWhereTask(step, Random(seed))
                val layered = task.scene.items.filter { it.layer != null }
                val asked = task.relation.layer != null
                val plain = task.scene.items.size - layered.size
                if (asked) {
                    assertTrue(layered.isNotEmpty())
                } else if (layered.isNotEmpty()) {
                    assertEquals(4 * task.scene.refs.size - (task.scene.refs.size - 1), plain)
                }
            }
        }
    }

    @Test
    fun `puts the asked penguin first in a one-reference scene, and a second reference later`() {
        assertEquals(listOf(SceneRef(RefKind.PENGUIN, 1, 1)), createWhereTask(1, Random(1)).scene.refs)
        val kinds = createWhereTask(5, Random(2)).scene.refs.map { it.kind }
        assertTrue(RefKind.PENGUIN in kinds)
        assertEquals(2, kinds.size)
    }

    @Test
    fun `places something next to the asked one to tell it apart from`() {
        for (seed in seeds) {
            val task = createWhereTask(4, Random(seed))
            val ref = task.scene.refs[0]
            val nearby = Relation.entries.filter { it != task.relation }.map { slotOf(ref, it) }
            assertTrue(task.scene.items.any { it.id != task.answer && it.slot in nearby })
        }
    }

    @Test
    fun `mixes kinds on higher steps, with the asked kind among the others`() {
        for (seed in seeds) {
            val task = createWhereTask(8, Random(seed))
            val others = task.scene.items.filter { it.id != task.answer }
            assertTrue(others.any { it.thing == task.thing })
            assertTrue(others.any { it.thing != task.thing })
        }
    }

    // --- Lay a path ------------------------------------------------------------------------

    @Test
    fun `the fish can be reached in the step's number of steps`() {
        for (step in steps) {
            val settings = PenguinSteps.STEP_SETTINGS.getValue(step).path
            for (seed in seeds) {
                val level = createPathLevel(step, Random(seed))
                assertEquals(settings.width, level.width)
                assertEquals(settings.holes, level.holes.size)
                assertEquals(shortestPath(level), level.shortest)
                assertTrue(level.shortest.size in settings.minLength..settings.maxLength, "step $step seed $seed")
                assertTrue(level.shortest.size <= level.maxCards)
                val straight = abs(level.start.x - level.goal.x) + abs(level.start.y - level.goal.y)
                if (settings.detour) assertTrue(level.shortest.size > straight)
                assertEquals(RunOutcome.GOAL, walk(level, level.shortest).outcome)
            }
        }
    }

    @Test
    fun `walks around the hole to the fish`() {
        assertEquals(
            Run(listOf(Cell(0, 1), Cell(1, 1), Cell(2, 1), Cell(2, 0)), RunOutcome.GOAL, null),
            walk(LEVEL, listOf(Arrow.DOWN, Arrow.RIGHT, Arrow.RIGHT, Arrow.UP)),
        )
    }

    @Test
    fun `falls into a hole or off the ice and names the card`() {
        val hole = walk(LEVEL, listOf(Arrow.RIGHT, Arrow.RIGHT))
        assertEquals(RunOutcome.WATER, hole.outcome)
        assertEquals(0, hole.failedAt)
        assertEquals(listOf(Cell(1, 0)), hole.cells)
        val off = walk(LEVEL, listOf(Arrow.DOWN, Arrow.LEFT))
        assertEquals(RunOutcome.WATER, off.outcome)
        assertEquals(1, off.failedAt)
    }

    @Test
    fun `stops at the fish even with cards left, and misses it when the cards run out`() {
        val long = walk(LEVEL, listOf(Arrow.DOWN, Arrow.RIGHT, Arrow.RIGHT, Arrow.UP, Arrow.LEFT, Arrow.LEFT))
        assertEquals(RunOutcome.GOAL, long.outcome)
        assertEquals(4, long.cells.size)
        val short = walk(LEVEL, listOf(Arrow.DOWN, Arrow.RIGHT))
        assertEquals(RunOutcome.SHORT, short.outcome)
        assertNull(short.failedAt)
    }

    @Test
    fun `turns keyboard directions into arrows`() {
        assertEquals(Arrow.LEFT, directionFrom(-1, 0))
        assertEquals(Arrow.UP, directionFrom(0, -1))
        assertEquals(Arrow.DOWN, directionFrom(0, 1))
        assertEquals(Arrow.RIGHT, directionFrom(1, 0))
        assertNull(directionFrom(0, 0))
    }

    @Test
    fun `finds the shortest way in the web's direction order`() {
        // Left, right, up, down: among equal ways the first found wins, as on the web.
        assertEquals(listOf(Arrow.RIGHT, Arrow.DOWN), shortestPath(2, 2, emptyList(), Cell(0, 0), Cell(1, 1)))
        assertNull(shortestPath(3, 1, listOf(Cell(1, 0)), Cell(0, 0), Cell(2, 0)))
    }

    @Test
    fun `counts each run that misses the fish as a mistake and completes when all are solved`() {
        val round = PathRound(2) { LEVEL }
        assertFalse(round.started)
        assertEquals(RunOutcome.WATER, round.run(listOf(Arrow.RIGHT)).outcome)
        assertEquals(RunOutcome.SHORT, round.run(listOf(Arrow.DOWN)).outcome)
        assertEquals(2, round.failsHere)
        assertEquals(RunOutcome.GOAL, round.run(LEVEL.shortest).outcome)
        round.next()
        assertEquals(0, round.failsHere)
        assertFalse(round.finished)
        assertFalse(round.result().completed)
        round.run(LEVEL.shortest)
        round.next()
        assertTrue(round.finished)
        assertEquals(true, round.result().completed)
        assertEquals(2, round.result().mistakes)
        assertEquals(2, round.result().total)
    }

    private class MemoryStore(var step: Int?) : ProgressStore {
        private var stars = 0
        override suspend fun step(profileId: Long, animal: Animal): Int? = step
        override suspend fun setStep(profileId: Long, animal: Animal, step: Int) {
            this.step = step
        }
        override suspend fun stars(profileId: Long, avatar: Avatar, animal: Animal): Int = stars
        override suspend fun addStar(profileId: Long, avatar: Avatar, animal: Animal): Int = ++stars
        override suspend fun wearMedal(profileId: Long, avatar: Avatar, animal: Animal) = Unit
    }

    private companion object {
        val LEVEL = PathLevel(
            width = 3,
            height = 3,
            holes = listOf(Cell(1, 0)),
            start = Cell(0, 0),
            goal = Cell(2, 0),
            shortest = listOf(Arrow.DOWN, Arrow.RIGHT, Arrow.RIGHT, Arrow.UP),
            maxCards = 6,
        )
    }
}
