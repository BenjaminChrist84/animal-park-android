package io.github.benjaminchrist84.animalpark.feature.octopus.logic

import io.github.benjaminchrist84.animalpark.core.domain.shuffled
import kotlin.random.Random

/** A cell of the maze grid. [x] grows to the right (east), [z] grows downwards (south). */
data class Cell(val x: Int, val z: Int)

/** The four ways the octopus can swim; the order matches the web app's `DIRECTIONS`. */
enum class MazeDirection(val dx: Int, val dz: Int) {
    NORTH(0, -1),
    SOUTH(0, 1),
    EAST(1, 0),
    WEST(-1, 0),
    ;

    val opposite: MazeDirection
        get() = when (this) {
            NORTH -> SOUTH
            SOUTH -> NORTH
            EAST -> WEST
            WEST -> EAST
        }

    fun from(cell: Cell): Cell = Cell(cell.x + dx, cell.z + dz)

    companion object {
        /** The direction of a unit step, or `null` (the web app's `directionName`). */
        fun of(dx: Int, dz: Int): MazeDirection? = entries.firstOrNull { it.dx == dx && it.dz == dz }
    }
}

/**
 * A maze on a grid of cells (the web app's `maze.js`). [open] holds, per row `z` and column `x`,
 * the directions in which the cell has no wall.
 */
class Maze(val width: Int, val height: Int, private val open: List<List<Set<MazeDirection>>>) {
    init {
        require(open.size == height && open.all { it.size == width }) { "open must be height × width" }
    }

    fun inside(cell: Cell): Boolean = cell.x in 0 until width && cell.z in 0 until height

    /** True if the octopus can swim from [cell] one step in [direction]. */
    fun canMove(cell: Cell, direction: MazeDirection): Boolean = inside(cell) && direction in open[cell.z][cell.x]

    /** Steps from [from] to every reachable cell, in breadth-first order. */
    fun distancesFrom(from: Cell): Map<Cell, Int> {
        val distances = LinkedHashMap<Cell, Int>()
        distances[from] = 0
        val queue = ArrayDeque(listOf(from))
        while (queue.isNotEmpty()) {
            val cell = queue.removeFirst()
            for (direction in MazeDirection.entries) {
                if (!canMove(cell, direction)) continue
                val next = direction.from(cell)
                if (next in distances) continue
                distances[next] = distances.getValue(cell) + 1
                queue.addLast(next)
            }
        }
        return distances
    }

    companion object {
        /**
         * Depth-first carving ("recursive backtracker") from the top-left corner: long, winding corridors
         * that suit children. Every cell reaches every other cell on exactly one path ("perfect maze").
         */
        fun generate(width: Int, height: Int, random: Random): Maze {
            require(width > 0 && height > 0) { "A maze needs at least one cell" }
            val open = List(height) { List(width) { mutableSetOf<MazeDirection>() } }
            val inside = { c: Cell -> c.x in 0 until width && c.z in 0 until height }
            val start = Cell(0, 0)
            val visited = mutableSetOf(start)
            val stack = ArrayDeque(listOf(start))
            while (stack.isNotEmpty()) {
                val cell = stack.last()
                val direction = random.shuffled(MazeDirection.entries)
                    .firstOrNull {
                        val c = it.from(cell)
                        inside(c) && c !in visited
                    }
                if (direction == null) {
                    stack.removeLast()
                    continue
                }
                val next = direction.from(cell)
                open[cell.z][cell.x] += direction
                open[next.z][next.x] += direction.opposite
                visited += next
                stack.addLast(next)
            }
            return Maze(width, height, open.map { row -> row.map { it.toSet() } })
        }
    }
}
