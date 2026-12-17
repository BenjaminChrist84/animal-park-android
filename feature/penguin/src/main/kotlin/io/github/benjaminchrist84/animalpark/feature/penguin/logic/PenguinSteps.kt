package io.github.benjaminchrist84.animalpark.feature.penguin.logic

import io.github.benjaminchrist84.animalpark.core.domain.MiniGameDefinition
import io.github.benjaminchrist84.animalpark.core.domain.MiniGameKind
import io.github.benjaminchrist84.animalpark.core.domain.pick
import io.github.benjaminchrist84.animalpark.core.model.Animal
import kotlin.math.roundToInt
import kotlin.random.Random

/** The variants of the penguin's directions game (see "Variant" in GLOSSARY.md). */
enum class PenguinVariant {
    /** "Where is …?": tap the thing in a place named in words (above, left of, behind, …). */
    WHERE,

    /** Lay a row of arrow cards, then the penguin walks them over the ice floes to the fish. */
    PATH,
}

/** "Where is …?" at one step: the place words, references, whether kinds are mixed, and things to choose from. */
data class WhereSettings(val relations: List<Relation>, val refs: Int, val mixed: Boolean, val items: Int)

/**
 * "Lay a path" at one step: [width] × [height] floes, water [holes], [minLength]..[maxLength] steps of the shortest
 * way, [detour] (the straight way is blocked), and how many arrow cards fit in the row.
 */
data class PathSettings(
    val width: Int,
    val height: Int,
    val holes: Int,
    val minLength: Int,
    val maxLength: Int,
    val detour: Boolean,
    val maxCards: Int,
)

data class PenguinStepSettings(val where: WhereSettings, val path: PathSettings)

/** Difficulty steps of the penguin's directions game (web `penguin/steps.js`). */
object PenguinSteps : MiniGameDefinition {
    const val MIN_STEP = 1
    const val MAX_STEP = 8

    /** The first step where "lay a path" is open (where 6-year-olds start). */
    const val PATH_FROM_STEP = 3

    val BASIC_RELATIONS = listOf(Relation.ABOVE, Relation.BELOW)
    val DEPTH_RELATIONS = listOf(Relation.FRONT, Relation.BEHIND)
    val SIDE_RELATIONS = listOf(Relation.LEFT, Relation.RIGHT)
    val DIAGONAL_RELATIONS = listOf(Relation.ABOVE_LEFT, Relation.ABOVE_RIGHT, Relation.BELOW_LEFT, Relation.BELOW_RIGHT)
    private val SIX = BASIC_RELATIONS + SIDE_RELATIONS + DEPTH_RELATIONS

    val STEP_SETTINGS: Map<Int, PenguinStepSettings> = mapOf(
        1 to PenguinStepSettings(WhereSettings(BASIC_RELATIONS, 1, false, 3), PathSettings(3, 3, 0, 2, 3, false, 6)),
        2 to PenguinStepSettings(WhereSettings(BASIC_RELATIONS + DEPTH_RELATIONS, 1, false, 4), PathSettings(3, 3, 0, 2, 3, false, 6)),
        3 to PenguinStepSettings(WhereSettings(BASIC_RELATIONS + SIDE_RELATIONS, 1, false, 4), PathSettings(3, 3, 0, 2, 3, false, 6)),
        4 to PenguinStepSettings(WhereSettings(SIX, 1, false, 5), PathSettings(4, 3, 0, 3, 4, false, 8)),
        5 to PenguinStepSettings(WhereSettings(SIX, 2, false, 5), PathSettings(4, 4, 2, 4, 5, false, 9)),
        6 to PenguinStepSettings(WhereSettings(SIX, 2, true, 6), PathSettings(5, 4, 3, 5, 7, true, 11)),
        7 to PenguinStepSettings(WhereSettings(SIX + DIAGONAL_RELATIONS, 1, true, 6), PathSettings(5, 5, 4, 6, 8, true, 12)),
        8 to PenguinStepSettings(WhereSettings(SIX + DIAGONAL_RELATIONS, 2, true, 7), PathSettings(6, 5, 5, 7, 9, true, 13)),
    )

    private val START_STEP_BY_AGE = mapOf(4 to 1, 5 to 2, 6 to 3, 7 to 4, 8 to 5, 9 to 6, 10 to 7)

    override val animal: Animal = Animal.PENGUIN
    override val kind: MiniGameKind = MiniGameKind.OTHER
    override val minStep: Int = MIN_STEP
    override val maxStep: Int = MAX_STEP

    override fun startStepForAge(age: Int): Int = START_STEP_BY_AGE.getValue(age.toDouble().roundToInt().coerceIn(4, 10))

    fun settingsFor(step: Int): PenguinStepSettings = STEP_SETTINGS.getValue(step.coerceIn(MIN_STEP, MAX_STEP))

    fun variantsForStep(step: Int): List<PenguinVariant> =
        if (step >= PATH_FROM_STEP) PenguinVariant.entries.toList() else listOf(PenguinVariant.WHERE)

    fun pickVariant(step: Int, random: Random): PenguinVariant = random.pick(variantsForStep(step))

    /** Paths per round: each path takes many taps, so fewer than the quiz's tasks per round. */
    fun pathsPerRound(age: Int): Int = when {
        age <= 5 -> 3
        age <= 7 -> 4
        else -> 5
    }

    /**
     * The path variant's step rule, like the frog's: up after a round with at most one run that missed the fish,
     * the same with more, down when the child stopped mid-round.
     */
    fun pathStepChange(completed: Boolean, mistakes: Int): Int = when {
        !completed -> -1
        mistakes <= 1 -> 1
        else -> 0
    }

    /** The closing words of a path round. */
    fun pathPerfect(mistakes: Int): Boolean = mistakes == 0
}
