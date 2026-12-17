package io.github.benjaminchrist84.animalpark.feature.penguin.logic

import io.github.benjaminchrist84.animalpark.core.domain.pick
import io.github.benjaminchrist84.animalpark.core.model.RoundResult
import kotlin.math.abs
import kotlin.random.Random

// "Lay a path" (web `penguin/path.js`): a field of ice floes with a few water holes, the penguin on one floe and a fish
// on another. The child lays arrow cards in a row and presses go; the penguin then walks one floe per card. Stepping
// into a hole or off the ice is a splash; the run ends there. Reaching the fish ends the run at once, even with cards
// left over.

/** An arrow card. The order is the web's `DIRECTIONS` order, which decides the shortest way among equals. */
enum class Arrow(val id: String, val dx: Int, val dy: Int) {
    LEFT("left", -1, 0),
    RIGHT("right", 1, 0),
    UP("up", 0, -1),
    DOWN("down", 0, 1),
    ;

    companion object {
        fun of(id: String): Arrow? = entries.firstOrNull { it.id == id }
    }
}

data class Cell(val x: Int, val y: Int) {
    operator fun plus(arrow: Arrow) = Cell(x + arrow.dx, y + arrow.dy)
}

data class PathLevel(
    val width: Int,
    val height: Int,
    val holes: List<Cell>,
    val start: Cell,
    val goal: Cell,
    val shortest: List<Arrow>,
    val maxCards: Int,
)

enum class RunOutcome { GOAL, WATER, SHORT }

/**
 * What a run did: [cells] where the penguin is after each card it walked (the last may be water), the [outcome], and
 * [failedAt], the index of the card that led into the water.
 */
data class Run(val cells: List<Cell>, val outcome: RunOutcome, val failedAt: Int?)

private const val MAX_TRIES = 400

/** The arrow of a keyboard direction (web `directionFrom`), or `null` for none. */
fun directionFrom(dx: Int, dy: Int): Arrow? = when {
    dx < 0 -> Arrow.LEFT
    dx > 0 -> Arrow.RIGHT
    dy < 0 -> Arrow.UP
    dy > 0 -> Arrow.DOWN
    else -> null
}

/** The shortest way over the ice from [start] to [goal] (breadth first), or `null`. */
fun shortestPath(width: Int, height: Int, holes: List<Cell>, start: Cell, goal: Cell): List<Arrow>? {
    val blocked = holes.toSet()
    val cameFrom = mutableMapOf<Cell, Pair<Cell, Arrow>?>(start to null)
    val queue = ArrayDeque(listOf(start))
    while (queue.isNotEmpty()) {
        val cell = queue.removeFirst()
        if (cell == goal) {
            val way = ArrayDeque<Arrow>()
            var at = cell
            while (true) {
                val (from, arrow) = cameFrom[at] ?: break
                way.addFirst(arrow)
                at = from
            }
            return way.toList()
        }
        for (arrow in Arrow.entries) {
            val next = cell + arrow
            if (next.x < 0 || next.y < 0 || next.x >= width || next.y >= height) continue
            if (next in blocked || next in cameFrom) continue
            cameFrom[next] = cell to arrow
            queue.addLast(next)
        }
    }
    return null
}

fun shortestPath(level: PathLevel): List<Arrow>? = shortestPath(level.width, level.height, level.holes, level.start, level.goal)

private fun tryLevel(settings: PathSettings, random: Random): PathLevel? {
    val (width, height, holeCount, min, max, detour) = settings
    val cells = (0 until height).flatMap { y -> (0 until width).map { x -> Cell(x, y) } }
    val start = random.pick(cells)
    val goal = random.pick(cells)
    val straight = abs(start.x - goal.x) + abs(start.y - goal.y)
    if (straight < minOf(min, 2) || straight > max) return null
    val free = cells.filter { it != start && it != goal }
    val holes = mutableListOf<Cell>()
    while (holes.size < holeCount) {
        val cell = random.pick(free)
        if (cell !in holes) holes += cell
    }
    val way = shortestPath(width, height, holes, start, goal) ?: return null
    if (way.size < min || way.size > max) return null
    if (detour && way.size == straight) return null
    // Holes should matter: at least one lies between the penguin and the fish.
    if (holeCount > 0) {
        val between = { hole: Cell ->
            hole.x in minOf(start.x, goal.x)..maxOf(start.x, goal.x) && hole.y in minOf(start.y, goal.y)..maxOf(start.y, goal.y)
        }
        if (holes.none(between)) return null
    }
    return PathLevel(width, height, holes, start, goal, way, settings.maxCards)
}

fun createPathLevel(step: Int, random: Random): PathLevel {
    val settings = PenguinSteps.settingsFor(step).path
    repeat(MAX_TRIES) {
        tryLevel(settings, random)?.let { return it }
    }
    // Fallback, never needed in practice: the fish in the opposite corner, no holes.
    val start = Cell(0, 0)
    val goal = Cell(settings.width - 1, settings.height - 1)
    return PathLevel(
        width = settings.width,
        height = settings.height,
        holes = emptyList(),
        start = start,
        goal = goal,
        shortest = shortestPath(settings.width, settings.height, emptyList(), start, goal).orEmpty(),
        maxCards = maxOf(settings.maxCards, settings.width + settings.height),
    )
}

/** Walks the [cards]. */
fun walk(level: PathLevel, cards: List<Arrow>): Run {
    val holes = level.holes.toSet()
    val cells = mutableListOf<Cell>()
    var at = level.start
    cards.forEachIndexed { i, card ->
        at += card
        cells += at
        val offIce = at.x < 0 || at.y < 0 || at.x >= level.width || at.y >= level.height
        if (offIce || at in holes) return Run(cells, RunOutcome.WATER, i)
        if (at == level.goal) return Run(cells, RunOutcome.GOAL, null)
    }
    return Run(cells, RunOutcome.SHORT, null)
}

/**
 * One round of paths: counts the runs that missed the fish as mistakes. Every path must be solved to go on, so a round
 * that is played to the end is completed.
 */
class PathRound(val pathCount: Int, private val nextLevel: () -> PathLevel) {
    var index: Int = 0
        private set
    var mistakes: Int = 0
        private set
    private var runs = 0
    var failsHere: Int = 0
        private set

    var level: PathLevel? = nextLevel()
        private set

    val started: Boolean get() = runs > 0
    val finished: Boolean get() = level == null

    fun run(cards: List<Arrow>): Run {
        val level = checkNotNull(level) { "Round is already finished" }
        runs++
        val run = walk(level, cards)
        if (run.outcome != RunOutcome.GOAL) {
            mistakes++
            failsHere++
        }
        return run
    }

    fun next() {
        index++
        failsHere = 0
        level = if (index < pathCount) nextLevel() else null
    }

    fun result(): RoundResult = RoundResult(completed = level == null, mistakes = mistakes, total = pathCount)

    /** A round played to the end, with the path variant's step rule (web: `stepChange: pathStepChange(result)`). */
    fun finishedResult(): RoundResult {
        val plain = result()
        return plain.copy(stepChange = PenguinSteps.pathStepChange(plain.completed, plain.mistakes))
    }

    /** Stopping in the middle of a round after the first run lowers the step and gives no star. */
    fun stoppedEarlyResult(): RoundResult = result().copy(completed = false, star = false, stepChange = -1)
}
