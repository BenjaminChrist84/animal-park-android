package io.github.benjaminchrist84.animalpark.feature.squirrel.logic

import io.github.benjaminchrist84.animalpark.core.domain.QuizTask
import io.github.benjaminchrist84.animalpark.core.domain.pick
import io.github.benjaminchrist84.animalpark.core.domain.shuffled
import io.github.benjaminchrist84.animalpark.core.domain.tasksPerRound
import kotlin.random.Random

/**
 * A task of the squirrel's game. [promptKey] is the web's text key (`squirrel.task.sort`); [answer] names the task,
 * so a round can tell tasks apart, and a finished board answers with it.
 */
sealed interface SquirrelTask : QuizTask {
    val variant: SquirrelVariant
    override val params: List<Any> get() = emptyList()
    override val answer: String
}

/** A thing to put onto its [target]: a basket ([SquirrelGroup]) or a place in the row (`Int`, 0 on the left). */
sealed interface Placeable {
    val id: Int
    val picture: String
    val target: Any
}

data class SortThing(override val id: Int, override val picture: String, override val target: SquirrelGroup) : Placeable

/** [size] is how big the picture is drawn, the biggest is 1. */
data class OrderThing(override val id: Int, override val picture: String, val size: Double, override val target: Int) : Placeable

/** A task played on a board: tap a thing, then the basket or place where it goes. */
sealed interface PlacingTask : SquirrelTask {
    val things: List<Placeable>
}

data class SortTask(val groups: List<SquirrelGroup>, override val things: List<SortThing>, override val answer: String) : PlacingTask {
    override val variant: SquirrelVariant get() = SquirrelVariant.SORT
    override val promptKey: String get() = SquirrelTasks.PROMPT_SORT
}

/** The places run from small to big, or from big to small ([bigFirst]); [byRealSize] shows different things alike. */
data class OrderTask(
    override val promptKey: String,
    val byRealSize: Boolean,
    val bigFirst: Boolean,
    val places: Int,
    override val things: List<OrderThing>,
    override val answer: String,
) : PlacingTask {
    override val variant: SquirrelVariant get() = SquirrelVariant.ORDER
}

/** [answer] is the odd picture; [group] names what the others are. */
data class OddTask(val group: SquirrelGroup, val otherGroup: SquirrelGroup, val pictures: List<String>, override val answer: String) :
    SquirrelTask {
    override val variant: SquirrelVariant get() = SquirrelVariant.ODD
    override val promptKey: String get() = SquirrelTasks.PROMPT_ODD
}

/** The tasks of the squirrel's sorting mini-game, one maker per variant (web `tasks.js`). */
object SquirrelTasks {
    /** Sorting and ordering need two taps per thing, so their rounds have fewer tasks. */
    const val MAX_SORT_TASKS = 6
    const val MAX_ORDER_TASKS = 8

    /** How big things ordered by real size are drawn: all alike. */
    const val REAL_SIZE_LOOK = 0.8

    const val PROMPT_SORT = "squirrel.task.sort"
    const val PROMPT_ORDER = "squirrel.task.order"
    const val PROMPT_ORDER_BIG_FIRST = "squirrel.task.orderBigFirst"
    const val PROMPT_ORDER_REAL = "squirrel.task.orderReal"
    const val PROMPT_ODD = "squirrel.task.odd"

    fun taskCountFor(variant: SquirrelVariant, age: Int): Int = when (variant) {
        SquirrelVariant.SORT -> tasksPerRound(age, MAX_SORT_TASKS)
        SquirrelVariant.ORDER -> tasksPerRound(age, MAX_ORDER_TASKS)
        SquirrelVariant.ODD -> tasksPerRound(age)
    }

    /** Sort: `baskets` groups of one set and the same number of things from each, mixed. */
    fun createSortTask(step: Int, random: Random): SortTask {
        val settings = SquirrelSteps.settingsFor(step).sort
        val set = random.pick(SquirrelGroups.setsFor(settings.levels, settings.baskets))
        val groups = random.shuffled(set.groups).take(settings.baskets)
        val perGroup = settings.things / settings.baskets
        val things = groups.flatMap { group ->
            random.shuffled(group.things).take(perGroup).map { picture -> picture to group }
        }
        val mixed = random.shuffled(things).mapIndexed { id, (picture, group) -> SortThing(id, picture, group) }
        return SortTask(groups, mixed, answer = "sort:" + things.joinToString("") { it.first })
    }

    /**
     * Order: `count` things of growing size; each thing's target is its place in the row (0 on the left). A task
     * by real size shows different things all alike, always small to big.
     */
    fun createOrderTask(step: Int, random: Random): OrderTask {
        val settings = SquirrelSteps.settingsFor(step).order
        val count = settings.count
        val byRealSize = random.nextDouble() < settings.real
        val bigFirst = !byRealSize && settings.reverse && random.nextDouble() < 0.5
        val picture = random.pick(SquirrelGroups.SIZE_THINGS)
        val things = if (byRealSize) {
            realSizeRow(count, random).mapIndexed { rank, real -> Triple(real, REAL_SIZE_LOOK, rank) }
        } else {
            List(count) { rank ->
                Triple(
                    picture,
                    settings.smallest + ((1 - settings.smallest) * rank) / (count - 1),
                    if (bigFirst) count - 1 - rank else rank,
                )
            }
        }
        // Shuffled, but never already in order.
        var mixedUp = random.shuffled(things)
        while (mixedUp.withIndex().all { (i, thing) -> thing.third == i }) mixedUp = random.shuffled(things)
        val promptKey = when {
            byRealSize -> PROMPT_ORDER_REAL
            bigFirst -> PROMPT_ORDER_BIG_FIRST
            else -> PROMPT_ORDER
        }
        return OrderTask(
            promptKey = promptKey,
            byRealSize = byRealSize,
            bigFirst = bigFirst,
            places = count,
            things = mixedUp.mapIndexed { id, (pic, size, target) -> OrderThing(id, pic, size, target) },
            answer = "order:$bigFirst:" + things.joinToString("") { it.first },
        )
    }

    /** [count] things of one chain, keeping their order from small to big. */
    private fun realSizeRow(count: Int, random: Random): List<String> {
        val chain = random.pick(SquirrelGroups.REAL_SIZE_CHAINS.filter { it.size >= count })
        val dropped = random.shuffled(chain.indices.toList()).take(chain.size - count).toSet()
        return chain.filterIndexed { i, _ -> i !in dropped }
    }

    /** What does not belong: `count - 1` things of one group and one of another group of the same set. */
    fun createOddTask(step: Int, random: Random): OddTask {
        val settings = SquirrelSteps.settingsFor(step).odd
        val set = random.pick(SquirrelGroups.setsFor(settings.levels, 2))
        val (group, otherGroup) = random.shuffled(set.groups)
        val members = random.shuffled(group.things).take(settings.count - 1)
        val odd = random.pick(otherGroup.things)
        return OddTask(group, otherGroup, random.shuffled(members + odd), answer = odd)
    }

    fun createTask(variant: SquirrelVariant, step: Int, random: Random): SquirrelTask = when (variant) {
        SquirrelVariant.SORT -> createSortTask(step, random)
        SquirrelVariant.ORDER -> createOrderTask(step, random)
        SquirrelVariant.ODD -> createOddTask(step, random)
    }
}

/** What placing a thing did: [correct] if it went onto its own target, [finished] once all things are in place. */
data class PlaceOutcome(val correct: Boolean, val finished: Boolean)

/**
 * The board of a sorting or ordering task (web `createBoard`): things are placed one by one onto their target.
 * A wrong target leaves the thing where it was; the game counts it as the task's mistake.
 */
class Board(private val things: List<Placeable>) {
    private val placed = linkedSetOf<Int>()

    /** `null` for a thing that is already in place or unknown. */
    fun place(thingId: Int, target: Any): PlaceOutcome? {
        val thing = things.firstOrNull { it.id == thingId } ?: return null
        if (thingId in placed) return null
        val correct = thing.target == target
        if (correct) placed += thingId
        return PlaceOutcome(correct, finished = placed.size == things.size)
    }

    fun isPlaced(thingId: Int): Boolean = thingId in placed

    /** The things in place, in the order they were placed. */
    val placedIds: List<Int> get() = placed.toList()

    val finished: Boolean get() = placed.size == things.size
}
