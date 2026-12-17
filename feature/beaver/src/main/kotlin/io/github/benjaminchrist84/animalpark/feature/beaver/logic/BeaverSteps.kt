package io.github.benjaminchrist84.animalpark.feature.beaver.logic

import io.github.benjaminchrist84.animalpark.core.domain.MiniGameDefinition
import io.github.benjaminchrist84.animalpark.core.domain.MiniGameKind
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.ProfileAge
import kotlin.math.roundToInt

/**
 * One difficulty step of the puzzle game: [cols] × [rows] pieces (the pictures are 4 : 3), how strongly the finished
 * picture shows in the frame ([preview], 0 = not at all) and how many pictures make one round ([puzzles]).
 */
data class StepSettings(val cols: Int, val rows: Int, val preview: Float, val puzzles: Int) {
    val pieces: Int get() = cols * rows
}

/**
 * Difficulty steps of the beaver's puzzle game (web `steps.js`, see "Difficulty step" in GLOSSARY.md). The step sets
 * how many pieces a picture is cut into, how clearly the finished picture shows faintly in the frame, and how many
 * pictures make one round. A round is about 3 to 5 minutes: three small puzzles, two middle ones or one big one. From
 * step 6 on the frame stays empty; only a small "box lid" picture beside it shows the finished picture.
 */
object BeaverSteps : MiniGameDefinition {
    const val MIN_STEP = 1
    const val MAX_STEP = 8

    override val animal: Animal = Animal.BEAVER
    override val kind: MiniGameKind = MiniGameKind.OTHER
    override val minStep: Int = MIN_STEP
    override val maxStep: Int = MAX_STEP

    val STEP_SETTINGS: Map<Int, StepSettings> = mapOf(
        1 to StepSettings(cols = 2, rows = 2, preview = 0.45f, puzzles = 3),
        2 to StepSettings(cols = 3, rows = 2, preview = 0.45f, puzzles = 3),
        3 to StepSettings(cols = 3, rows = 3, preview = 0.3f, puzzles = 2),
        4 to StepSettings(cols = 4, rows = 3, preview = 0.3f, puzzles = 2),
        5 to StepSettings(cols = 4, rows = 4, preview = 0.18f, puzzles = 1),
        6 to StepSettings(cols = 4, rows = 4, preview = 0f, puzzles = 1),
        7 to StepSettings(cols = 5, rows = 4, preview = 0f, puzzles = 1),
        8 to StepSettings(cols = 6, rows = 4, preview = 0f, puzzles = 1),
    )

    private val START_STEP_BY_AGE = mapOf(4 to 1, 5 to 2, 6 to 3, 7 to 4, 8 to 5, 9 to 6, 10 to 7)

    override fun startStepForAge(age: Int): Int = startStepForAge(age.toDouble())

    fun startStepForAge(age: Double): Int = START_STEP_BY_AGE.getValue(age.roundToInt().coerceIn(ProfileAge.MIN_AGE, ProfileAge.MAX_AGE))

    fun settingsFor(step: Int): StepSettings = STEP_SETTINGS.getValue(step.coerceIn(MIN_STEP, MAX_STEP))

    fun pieceCount(step: Int): Int = settingsFor(step).pieces

    /**
     * The beaver's step rule, like the rabbit's and the frog's: up after a finished round with at most one mistake,
     * the same with more mistakes, down when the child stopped in the middle of a round.
     */
    fun stepChange(completed: Boolean, mistakes: Int): Int = when {
        !completed -> -1
        mistakes <= 1 -> 1
        else -> 0
    }
}
