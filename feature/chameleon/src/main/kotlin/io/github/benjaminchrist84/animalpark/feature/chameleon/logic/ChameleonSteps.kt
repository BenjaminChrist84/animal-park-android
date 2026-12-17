package io.github.benjaminchrist84.animalpark.feature.chameleon.logic

import io.github.benjaminchrist84.animalpark.core.domain.MiniGameDefinition
import io.github.benjaminchrist84.animalpark.core.domain.MiniGameKind
import io.github.benjaminchrist84.animalpark.core.domain.tasksPerRound
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.ProfileAge
import kotlin.math.roundToInt

/**
 * The three ways the colours game is played; every round picks one of them (web `steps.js`).
 * - [CAMOUFLAGE]: pick the colour that hides the chameleon on a place (later: mix two paints)
 * - [FIND]: tap every thing of the chameleon's colour (later: two colours at once)
 * - [PAINT]: paint an area of a picture as told (later: two instructions at once)
 */
enum class ChameleonVariant(val id: String) {
    CAMOUFLAGE("camouflage"),
    FIND("find"),
    PAINT("paint"),
}

/**
 * What a difficulty step uses. [colors]: the colours of the step; [choices]: swatches to choose from when
 * hiding; [near]: distractors are colours easy to mix up; [mix]: share of hiding tasks with mixing;
 * [words]: colour names instead of swatches (hiding and painting); [findItems] / [findTargets] per colour /
 * [findTwo]: share of two-colour searches; [shades]: things in lighter and darker shades;
 * [paintAreas] / [palette] / [paintTwo]: share of painting tasks with two instructions.
 */
data class StepSettings(
    val colors: List<ChameleonColor>,
    val choices: Int,
    val near: Boolean,
    val mix: Double,
    val words: Boolean,
    val findItems: Int,
    val findTargets: IntRange,
    val findTwo: Double,
    val shades: Boolean,
    val paintAreas: Int,
    val palette: Int,
    val paintTwo: Double,
)

/** Difficulty steps of the chameleon's colours mini-game (web `steps.js`). */
object ChameleonSteps : MiniGameDefinition {
    const val MIN_STEP = 1
    const val MAX_STEP = 8

    /** Finding tasks need many taps, so a finding round asks at most this many tasks. */
    const val MAX_FIND_TASKS = 8

    override val animal: Animal = Animal.CHAMELEON
    override val kind: MiniGameKind = MiniGameKind.OTHER
    override val minStep: Int = MIN_STEP
    override val maxStep: Int = MAX_STEP

    val VARIANTS: List<ChameleonVariant> = ChameleonVariant.entries

    private val C = ChameleonColors

    // Columns: colors, choices, near, mix, words, findItems, findTargets, findTwo, shades, paintAreas, palette, paintTwo.
    val SETTINGS: Map<Int, StepSettings> = mapOf(
        1 to StepSettings(C.BASIC, 3, false, 0.0, false, 5, 2..2, 0.0, false, 2, 3, 0.0),
        2 to StepSettings(C.BASIC, 4, false, 0.0, false, 6, 2..3, 0.0, false, 3, 4, 0.0),
        3 to StepSettings(C.MORE, 4, false, 0.0, false, 8, 2..3, 0.0, false, 3, 5, 0.0),
        4 to StepSettings(C.MANY, 5, true, 0.5, false, 9, 2..4, 0.0, false, 4, 6, 0.0),
        5 to StepSettings(C.MANY, 6, true, 0.5, false, 10, 2..3, 0.5, true, 4, 6, 0.5),
        6 to StepSettings(C.ALL, 6, true, 0.5, true, 12, 2..3, 0.5, true, 5, 7, 0.5),
        7 to StepSettings(C.ALL, 7, true, 0.6, true, 12, 2..3, 1.0, true, 5, 8, 1.0),
        8 to StepSettings(C.ALL, 8, true, 0.6, true, 14, 2..4, 1.0, true, 6, 9, 1.0),
    )

    private val startStepByAge = mapOf(4 to 1, 5 to 2, 6 to 3, 7 to 4, 8 to 5, 9 to 6, 10 to 7)

    override fun startStepForAge(age: Int): Int = startStepForAge(age.toDouble())

    /** The age is clamped to 4–10 and rounded. */
    fun startStepForAge(age: Double): Int {
        val clamped = age.roundToInt().coerceIn(ProfileAge.MIN_AGE, ProfileAge.MAX_AGE)
        return startStepByAge.getValue(clamped)
    }

    /** The settings of [step], clamped to the known steps. */
    fun settingsForStep(step: Int): StepSettings = SETTINGS.getValue(step.coerceIn(MIN_STEP, MAX_STEP))

    /** All three variants suit every step; each grows harder with it. */
    @Suppress("UNUSED_PARAMETER")
    fun variantsForStep(step: Int): List<ChameleonVariant> = VARIANTS

    /** Tasks in a round: by age, but finding asks at most [MAX_FIND_TASKS]. */
    fun taskCountFor(variant: ChameleonVariant, age: Int): Int =
        tasksPerRound(age, if (variant == ChameleonVariant.FIND) MAX_FIND_TASKS else Int.MAX_VALUE)
}
