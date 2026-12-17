package io.github.benjaminchrist84.animalpark.feature.squirrel.logic

import io.github.benjaminchrist84.animalpark.core.domain.MiniGameDefinition
import io.github.benjaminchrist84.animalpark.core.domain.MiniGameKind
import io.github.benjaminchrist84.animalpark.core.domain.pick
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.ProfileAge
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * The ways the squirrel's game is played; every round picks one variant open at the step (web `steps.js`).
 * - [SORT]: put each thing into the right basket: more baskets and things, closer groups
 * - [ORDER]: put things in order by size: more things, sizes closer together, later the order from big to small,
 *   and things drawn alike that differ in real size
 * - [ODD]: which thing does not belong? More things, closer groups
 */
enum class SquirrelVariant { SORT, ORDER, ODD }

/** Sorting: [baskets]; [things] in all (the same number per basket); [levels] of the group sets. */
data class SortSettings(val baskets: Int, val things: Int, val levels: List<GroupLevel>)

/**
 * Ordering: [count] things; [smallest]: size of the smallest thing (the biggest is 1), so a higher value means
 * sizes closer together; [reverse]: some tasks ask from big to small; [real]: the share of tasks that show
 * different things all alike, to be put in order of their size in real life.
 */
data class OrderSettings(val count: Int, val smallest: Double, val reverse: Boolean, val real: Double)

/** What does not belong: [count] things shown (one of them does not belong); [levels] of the group sets. */
data class OddSettings(val count: Int, val levels: List<GroupLevel>)

data class StepSettings(val variants: List<SquirrelVariant>, val sort: SortSettings, val order: OrderSettings, val odd: OddSettings)

/** Difficulty steps of the squirrel's sorting mini-game (web `steps.js`). */
object SquirrelSteps : MiniGameDefinition {
    const val MIN_STEP = 1
    const val MAX_STEP = 8

    override val animal: Animal = Animal.SQUIRREL
    override val kind: MiniGameKind = MiniGameKind.OTHER
    override val minStep: Int = MIN_STEP
    override val maxStep: Int = MAX_STEP

    val VARIANTS: List<SquirrelVariant> = SquirrelVariant.entries

    private val B = GroupLevel.BROAD
    private val C = GroupLevel.CLOSE
    private val S = GroupLevel.SUBTLE

    val SETTINGS: Map<Int, StepSettings> = mapOf(
        1 to StepSettings(
            listOf(SquirrelVariant.SORT, SquirrelVariant.ORDER),
            SortSettings(2, 4, listOf(B)),
            OrderSettings(3, 0.4, reverse = false, real = 0.0),
            OddSettings(3, listOf(B)),
        ),
        2 to StepSettings(VARIANTS, SortSettings(2, 6, listOf(B)), OrderSettings(3, 0.45, false, 0.0), OddSettings(4, listOf(B))),
        3 to StepSettings(VARIANTS, SortSettings(3, 6, listOf(B)), OrderSettings(4, 0.4, false, 0.0), OddSettings(4, listOf(B, C))),
        4 to StepSettings(VARIANTS, SortSettings(2, 6, listOf(C)), OrderSettings(4, 0.5, false, 0.0), OddSettings(4, listOf(C))),
        5 to StepSettings(VARIANTS, SortSettings(3, 9, listOf(B, C)), OrderSettings(5, 0.45, false, 0.0), OddSettings(5, listOf(C))),
        6 to StepSettings(VARIANTS, SortSettings(3, 9, listOf(C, S)), OrderSettings(5, 0.5, false, 0.4), OddSettings(5, listOf(C, S))),
        7 to StepSettings(VARIANTS, SortSettings(3, 12, listOf(C, S)), OrderSettings(6, 0.5, true, 0.4), OddSettings(6, listOf(C, S))),
        8 to StepSettings(VARIANTS, SortSettings(4, 12, listOf(B, C)), OrderSettings(6, 0.55, true, 0.4), OddSettings(6, listOf(S, C))),
    )

    private val startStepByAge = mapOf(4 to 1, 5 to 2, 6 to 3, 7 to 4, 8 to 5, 9 to 6, 10 to 7)

    override fun startStepForAge(age: Int): Int = startStepForAge(age.toDouble())

    /** The age is clamped to 4–10 and rounded. */
    fun startStepForAge(age: Double): Int = startStepByAge.getValue(age.roundToInt().coerceIn(ProfileAge.MIN_AGE, ProfileAge.MAX_AGE))

    /** The settings of [step], clamped to the known steps. */
    fun settingsFor(step: Int): StepSettings = SETTINGS.getValue(step.coerceIn(MIN_STEP, MAX_STEP))

    /** A random variant open at [step], if possible not the one of the round before ([previous]). */
    fun pickVariant(step: Int, previous: SquirrelVariant?, random: Random): SquirrelVariant {
        val open = settingsFor(step).variants
        val choices = if (open.size > 1) open.filter { it != previous } else open
        return random.pick(choices)
    }
}
