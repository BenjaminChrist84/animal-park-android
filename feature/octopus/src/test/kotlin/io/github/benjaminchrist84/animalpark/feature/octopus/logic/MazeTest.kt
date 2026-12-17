package io.github.benjaminchrist84.animalpark.feature.octopus.logic

import io.github.benjaminchrist84.animalpark.core.model.RoundResult
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Ported from the web app's `maze.test.js`, plus tap and step checks. */
class MazeTest {
    /** Shortest list of directions from one cell to another. */
    private fun route(maze: Maze, from: Cell, to: Cell): List<MazeDirection> {
        val back = mutableMapOf<Cell, Pair<Cell, MazeDirection>?>(from to null)
        val queue = ArrayDeque(listOf(from))
        while (queue.isNotEmpty()) {
            val cell = queue.removeFirst()
            if (cell == to) break
            for (direction in MazeDirection.entries) {
                val next = direction.from(cell)
                if (!maze.canMove(cell, direction) || next in back) continue
                back[next] = cell to direction
                queue.addLast(next)
            }
        }
        val path = ArrayDeque<MazeDirection>()
        var step = back[to]
        while (step != null) {
            path.addFirst(step.second)
            step = back[step.first]
        }
        return path
    }

    @Test
    fun `a maze connects every cell on exactly one path`() {
        for ((w, h) in listOf(3 to 3, 5 to 5, 9 to 9, 4 to 7)) {
            for (seed in 1..30) {
                val maze = Maze.generate(w, h, Random(seed))
                assertEquals(w * h, maze.distancesFrom(Cell(0, 0)).size, "${w}x$h seed $seed")
                var passages = 0
                for (z in 0 until h) {
                    for (x in 0 until w) {
                        for (direction in MazeDirection.entries) {
                            if (!maze.canMove(Cell(x, z), direction)) continue
                            passages++
                            val next = direction.from(Cell(x, z))
                            assertTrue(maze.inside(next))
                            assertTrue(maze.canMove(next, direction.opposite))
                        }
                    }
                }
                // A tree: one passage fewer than cells (each passage counted from both sides).
                assertEquals(w * h - 1, passages / 2)
            }
        }
    }

    @Test
    fun `goal is the farthest cell, pearls on distinct free cells`() {
        for (step in OctopusSteps.MIN_STEP..OctopusSteps.MAX_STEP) {
            val settings = OctopusSteps.settings(step)
            for (seed in 1..20) {
                val level = MazeLevel.create(settings, Random(seed))
                val distances = level.maze.distancesFrom(level.start)
                assertEquals(distances.values.max(), level.shortest)
                assertEquals(level.shortest, distances[level.goal])
                assertEquals(settings.pearls, level.pearls.size)
                val cells = listOf(level.start, level.goal) + level.pearls
                assertEquals(cells.size, cells.toSet().size)
            }
        }
    }

    @Test
    fun `finishes without mistakes on the right path`() {
        val level = MazeLevel.create(OctopusSteps.settings(3), Random(7))
        val run = MazeRun(level)
        route(level.maze, level.start, level.goal).forEach { run.move(it) }
        assertTrue(run.finished)
        assertEquals(RoundResult(completed = true, mistakes = 0, total = level.shortest), run.result(level.shortest))
    }

    @Test
    fun `counts swimming against a wall as a mistake and stays in place`() {
        val level = MazeLevel.create(OctopusSteps.settings(1), Random(3))
        val run = MazeRun(level)
        // The start is the top-left corner: north and west are always walls.
        assertEquals(MoveOutcome.Wall, run.move(MazeDirection.NORTH))
        assertEquals(MoveOutcome.Wall, run.move(MazeDirection.WEST))
        assertEquals(level.start, run.position)
        assertEquals(2, run.mistakes)
        route(level.maze, level.start, level.goal).forEach { run.move(it) }
        assertFalse(run.result(level.shortest).completed)
        assertEquals(2, run.result().mistakes)
    }

    @Test
    fun `needs every pearl before the goal counts`() {
        val level = MazeLevel.create(OctopusSteps.settings(5), Random(11))
        val run = MazeRun(level)
        route(level.maze, level.start, level.goal).forEach { run.move(it) }
        assertEquals(run.pearlsLeft == 0, run.finished)
        for (pearl in level.pearls) route(level.maze, run.position, pearl).forEach { run.move(it) }
        assertEquals(0, run.pearlsLeft)
        route(level.maze, run.position, level.goal).forEach { run.move(it) }
        assertTrue(run.finished)
        assertEquals(MoveOutcome.Ignored, run.move(MazeDirection.NORTH))
    }

    @Test
    fun `reaching the goal with pearls left reports atGoal but not finished`() {
        val level = MazeLevel.create(OctopusSteps.settings(4), Random(5))
        val run = MazeRun(level)
        val path = route(level.maze, level.start, level.goal)
        val outcomes = path.map { run.move(it) }
        val last = outcomes.last() as MoveOutcome.Moved
        assertTrue(last.atGoal)
        assertEquals(run.pearlsLeft == 0, last.finished)
        // Pearls on the way are reported once.
        val collected = outcomes.mapNotNull { (it as MoveOutcome.Moved).pearl }
        assertEquals(level.pearls.size - run.pearlsLeft, collected.size)
    }

    @Test
    fun `the result needs a finished maze`() {
        val run = MazeRun(MazeLevel.create(OctopusSteps.settings(2), Random(1)))
        kotlin.test.assertFailsWith<IllegalStateException> { run.result() }
    }

    @Test
    fun `a tap swims straight only within the octopus's row or column`() {
        val at = Cell(2, 3)
        assertEquals(Swim(MazeDirection.EAST, 3), swimTowards(at, Cell(5, 3)))
        assertEquals(Swim(MazeDirection.WEST, 2), swimTowards(at, Cell(0, 3)))
        assertEquals(Swim(MazeDirection.NORTH, 3), swimTowards(at, Cell(2, 0)))
        assertEquals(Swim(MazeDirection.SOUTH, 1), swimTowards(at, Cell(2, 4)))
        assertNull(swimTowards(at, at))
        assertNull(swimTowards(at, Cell(3, 4)))
    }

    @Test
    fun `start step per age, clamped`() {
        listOf(4 to 1, 5 to 2, 6 to 3, 7 to 4, 8 to 5, 9 to 6, 10 to 7, 12 to 7, 2 to 1)
            .forEach { (age, step) -> assertEquals(step, OctopusSteps.startStepForAge(age), "age $age") }
    }

    @Test
    fun `step settings match the web app`() {
        assertEquals(MazeSettings(3, 3, 0), OctopusSteps.settings(1))
        assertEquals(MazeSettings(5, 5, 0), OctopusSteps.settings(3))
        assertEquals(MazeSettings(5, 5, 2), OctopusSteps.settings(4))
        assertEquals(MazeSettings(9, 9, 5), OctopusSteps.settings(8))
        assertEquals(8, OctopusSteps.maxStep)
    }

    @Test
    fun `direction of a unit step`() {
        assertEquals(MazeDirection.EAST, MazeDirection.of(1, 0))
        assertEquals(MazeDirection.NORTH, MazeDirection.of(0, -1))
        assertNull(MazeDirection.of(1, 1))
    }
}
