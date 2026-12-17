package io.github.benjaminchrist84.animalpark.feature.octopus.logic

import io.github.benjaminchrist84.animalpark.core.model.RoundResult
import kotlin.math.abs
import kotlin.math.sign

/** What one [MazeRun.move] did. */
sealed interface MoveOutcome {
    /** Swam one cell; [pearl] is the pearl collected there, [atGoal] even if pearls are still missing. */
    data class Moved(val pearl: Cell?, val finished: Boolean, val atGoal: Boolean) : MoveOutcome

    /** Swam against a wall: one mistake, the octopus stays where it is. */
    data object Wall : MoveOutcome

    /** The run is over already. */
    data object Ignored : MoveOutcome
}

/**
 * One play-through of a maze level (the web app's `run.js`): where the octopus is, which pearls are left,
 * and how many times it swam against a wall (each one is a mistake). It is finished at the goal with all
 * pearls collected.
 */
class MazeRun(private val level: MazeLevel) {
    var position: Cell = level.start
        private set

    var mistakes: Int = 0
        private set

    var finished: Boolean = false
        private set

    private val left = level.pearls.toMutableSet()

    val pearlsLeft: Int get() = left.size

    /** The pearls not collected yet. */
    val remainingPearls: Set<Cell> get() = left.toSet()

    fun move(direction: MazeDirection): MoveOutcome {
        if (finished) return MoveOutcome.Ignored
        if (!level.maze.canMove(position, direction)) {
            mistakes++
            return MoveOutcome.Wall
        }
        position = direction.from(position)
        val pearl = if (left.remove(position)) position else null
        val atGoal = position == level.goal
        finished = atGoal && left.isEmpty()
        return MoveOutcome.Moved(pearl, finished, atGoal)
    }

    /** Completed means: no mistakes. [total] is the length of the shortest way, for the encouragement. */
    fun result(total: Int = level.shortest): RoundResult {
        check(finished) { "The maze is not finished yet" }
        return RoundResult(completed = mistakes == 0, mistakes = mistakes, total = total)
    }
}

/** Swim [steps] cells straight in [direction] (it stops earlier at a wall or the goal). */
data class Swim(val direction: MazeDirection, val steps: Int)

/**
 * The swim a tap on [target] asks for, or `null`: only a cell in the same row or column as [from] is a move.
 * The octopus does not find the way around corners by itself; that is the child's puzzle.
 */
fun swimTowards(from: Cell, target: Cell): Swim? {
    val dx = target.x - from.x
    val dz = target.z - from.z
    if ((dx == 0) == (dz == 0)) return null
    val direction = MazeDirection.of(dx.sign, dz.sign) ?: return null
    return Swim(direction, abs(dx + dz))
}
