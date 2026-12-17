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
 * - [MEMORY]: find the pairs among cards lying face down, on several boards one after the other: small boards
 *   that grow a little for the small ones, one big board at the top; later all pictures of a board are of one kind
 * - [MISSING]: look at a few pictures, they are covered, one disappears: which one? More pictures, more
 *   choices, less time to look, later the pictures swap places
 */
enum class ElephantVariant { MEMORY, MISSING }

/**
 * What a difficulty step uses. [boards]: the memory boards of a round, played one after the other, as pairs per
 * board; small children get more small boards instead of one big board. [sameKind]: all pictures of a board
 * (memory) or of a task (missing) are of one kind; [show]: pictures to look at; [options]: pictures to choose from;
 * [lookMsPerPicture]: time to look at each picture before they are covered (the child may cover them earlier);
 * [shuffle]: the pictures come back in other places, so the gap does not give the answer away.
 */
data class StepSettings(
    val boards: List<Int>,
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

    // Columns: boards, sameKind, show, options, lookMsPerPicture, shuffle.
    val SETTINGS: Map<Int, StepSettings> = mapOf(
        1 to StepSettings(listOf(3, 4, 4), false, 3, 3, 2000, false),
        2 to StepSettings(listOf(4, 4, 5), false, 4, 3, 2000, false),
        3 to StepSettings(listOf(5, 6), false, 4, 4, 1600, false),
        4 to StepSettings(listOf(6, 6), false, 5, 4, 1600, false),
        5 to StepSettings(listOf(6, 8), true, 5, 4, 1300, true),
        6 to StepSettings(listOf(8, 8), true, 6, 5, 1300, true),
        7 to StepSettings(listOf(12), true, 7, 5, 1100, true),
        8 to StepSettings(listOf(15), true, 8, 6, 1100, true),
    )

    // How long a memory round takes, estimated from the number of tries (two flips each). A child who forgets
    // now and then needs about 2.5 tries per pair (perfect memory needs about 1.6); a try takes about 6.5 s: two
    // taps with looking and searching, and the 1.3 s the cards of a miss stay face up. Each board adds about 5 s
    // for the praise and the next board coming in. A round should take 3 to 5 minutes (GLOSSARY.md, "Round").
    const val TRIES_PER_PAIR = 2.5
    const val SECONDS_PER_TRY = 6.5
    const val SECONDS_PER_BOARD = 5.0

    fun estimatedMemorySeconds(step: Int): Double {
        val boards = settingsFor(step).boards
        return boards.sum() * TRIES_PER_PAIR * SECONDS_PER_TRY + boards.size * SECONDS_PER_BOARD
    }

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
