package io.github.benjaminchrist84.animalpark.feature.octopus.logic

import io.github.benjaminchrist84.animalpark.core.domain.shuffled
import kotlin.random.Random

/** The size of a maze and its number of pearls for one difficulty step. */
data class MazeSettings(val width: Int, val height: Int, val pearls: Int)

/**
 * One maze to swim through: the little octopus starts at [start], its mother waits at [goal],
 * [pearls] must all be collected first. [shortest] is the number of steps from start to goal.
 */
data class MazeLevel(val maze: Maze, val start: Cell, val goal: Cell, val pearls: List<Cell>, val shortest: Int) {
    companion object {
        /**
         * Start in the top-left corner, goal on the cell farthest from it, and pearls spread over the maze:
         * each one as far as possible from start, goal and the others (the web app's `createLevel`).
         */
        fun create(settings: MazeSettings, random: Random): MazeLevel {
            val maze = Maze.generate(settings.width, settings.height, random)
            val start = Cell(0, 0)
            val fromStart = maze.distancesFrom(start)
            // The first cell (in breadth-first order) with the greatest distance.
            val goalEntry = fromStart.entries.reduce { best, entry -> if (entry.value > best.value) entry else best }
            val goal = goalEntry.key

            val placed = mutableListOf<Cell>()
            val taken = mutableListOf(start, goal)
            repeat(settings.pearls) {
                val distanceMaps = taken.map(maze::distancesFrom)
                var best: Cell? = null
                var bestNearest = Int.MIN_VALUE
                for (cell in random.shuffled(fromStart.keys)) {
                    if (cell in taken) continue
                    val nearest = distanceMaps.minOf { it.getValue(cell) }
                    if (best == null || nearest > bestNearest) {
                        best = cell
                        bestNearest = nearest
                    }
                }
                val pearl = checkNotNull(best) { "No free cell left for a pearl" }
                placed += pearl
                taken += pearl
            }
            return MazeLevel(maze, start, goal, placed, goalEntry.value)
        }
    }
}
