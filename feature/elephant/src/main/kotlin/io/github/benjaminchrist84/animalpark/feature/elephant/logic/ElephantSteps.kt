package io.github.benjaminchrist84.animalpark.feature.elephant.logic

import io.github.benjaminchrist84.animalpark.core.domain.MiniGameDefinition
import io.github.benjaminchrist84.animalpark.core.domain.MiniGameKind
import io.github.benjaminchrist84.animalpark.core.domain.pick
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.ProfileAge
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * The two ways the memory game is played; every round picks one of them at random (web `steps.js`).
 * - [MEMORY]: find the pairs among cards lying face down: more pairs, later all of one kind
 * - [MISSING]: look at a few pictures, they are covered, one disappears: which one? More pictures, more
 *   choices, less time to look, later the pictures swap places
 */
enum class ElephantVariant { MEMORY, MISSING }

/**
 * What a difficulty step uses. [pairs]: pairs on the memory board; [sameKind]: all pictures of a round (memory)
 * or of a task (missing) are of one kind; [show]: pictures to look at; [options]: pictures to choose from;
 * [lookMsPerPicture]: time to look at each picture before they are covered (the child may cover them earlier);
 * [shuffle]: the pictures come back in other places, so the gap does not give the answer away.
 */
data class StepSettings(
    val pairs: Int,
    val sameKind: Boolean,
    val show: Int,
    val options: Int,
    val lookMsPerPicture: Long,
    val shuffle: Boolean,
)

/** Difficulty steps of the elephant's memory mini-game (web `steps.js`). */
object ElephantSteps : MiniGameDefinition {
    const val MIN_STEP = 1
    const val MAX_STEP = 8

    override val animal: Animal = Animal.ELEPHANT
    override val kind: MiniGameKind = MiniGameKind.OTHER
    override val minStep: Int = MIN_STEP
    override val maxStep: Int = MAX_STEP

    val VARIANTS: List<ElephantVariant> = ElephantVariant.entries

    // Columns: pairs, sameKind, show, options, lookMsPerPicture, shuffle.
    val SETTINGS: Map<Int, StepSettings> = mapOf(
        1 to StepSettings(3, false, 3, 3, 2000, false),
        2 to StepSettings(4, false, 4, 3, 2000, false),
        3 to StepSettings(5, false, 4, 4, 1600, false),
        4 to StepSettings(6, false, 5, 4, 1600, false),
        5 to StepSettings(6, true, 5, 4, 1300, true),
        6 to StepSettings(8, true, 6, 5, 1300, true),
        7 to StepSettings(9, true, 7, 5, 1100, true),
        8 to StepSettings(10, true, 8, 6, 1100, true),
    )

    private val startStepByAge = mapOf(4 to 1, 5 to 2, 6 to 3, 7 to 4, 8 to 5, 9 to 6, 10 to 7)

    override fun startStepForAge(age: Int): Int = startStepForAge(age.toDouble())

    /** The age is clamped to 4–10 and rounded. */
    fun startStepForAge(age: Double): Int {
        val clamped = age.roundToInt().coerceIn(ProfileAge.MIN_AGE, ProfileAge.MAX_AGE)
        return startStepByAge.getValue(clamped)
    }

    /** The settings of [step], clamped to the known steps. */
    fun settingsFor(step: Int): StepSettings = SETTINGS.getValue(step.coerceIn(MIN_STEP, MAX_STEP))

    /** Both variants suit every step. */
    fun pickVariant(random: Random): ElephantVariant = random.pick(VARIANTS)
}
