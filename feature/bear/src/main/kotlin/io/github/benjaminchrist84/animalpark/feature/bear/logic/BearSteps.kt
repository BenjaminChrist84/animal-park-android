package io.github.benjaminchrist84.animalpark.feature.bear.logic

import io.github.benjaminchrist84.animalpark.core.domain.MiniGameDefinition
import io.github.benjaminchrist84.animalpark.core.domain.MiniGameKind
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.ProfileAge
import kotlin.math.roundToInt

/** How the bear chooses its column (see [BearAi]). */
enum class BearStyle {
    /** Mostly random, takes a win only now and then. */
    PLAYFUL,

    /** Takes a win when it sees one, otherwise random near the middle. */
    WINS,

    /** Also blocks the child's win and avoids giving the child a win. */
    BLOCKS,

    /** Looks [BearSettings.depth] discs ahead (minimax with alpha-beta). */
    THINKS,
}

/** The board and the bear of one difficulty step; [hints]: the bear warns when it could win next. */
data class BearSettings(val columns: Int, val rows: Int, val connect: Int, val bear: BearStyle, val depth: Int = 2, val hints: Boolean) {
    fun newBoard(): Board = Board(columns, rows, connect)
}

/**
 * Difficulty steps of the bear's Connect Four (web: `steps.js`). The board grows from "three in a row"
 * on a small board to the classic 7×6 game, and the bear plays ever more cleverly. On the first steps
 * it warns the child when it could win with its next disc.
 */
object BearSteps : MiniGameDefinition {
    const val MIN_STEP = 1
    const val MAX_STEP = 8

    override val animal: Animal = Animal.BEAR
    override val kind: MiniGameKind = MiniGameKind.OTHER
    override val minStep: Int = MIN_STEP
    override val maxStep: Int = MAX_STEP

    private val settingsByStep = mapOf(
        1 to BearSettings(columns = 5, rows = 4, connect = 3, bear = BearStyle.PLAYFUL, hints = true),
        2 to BearSettings(columns = 5, rows = 4, connect = 3, bear = BearStyle.WINS, hints = true),
        3 to BearSettings(columns = 6, rows = 5, connect = 4, bear = BearStyle.WINS, hints = true),
        4 to BearSettings(columns = 6, rows = 5, connect = 4, bear = BearStyle.BLOCKS, hints = true),
        5 to BearSettings(columns = 7, rows = 6, connect = 4, bear = BearStyle.BLOCKS, hints = false),
        6 to BearSettings(columns = 7, rows = 6, connect = 4, bear = BearStyle.THINKS, depth = 2, hints = false),
        7 to BearSettings(columns = 7, rows = 6, connect = 4, bear = BearStyle.THINKS, depth = 4, hints = false),
        8 to BearSettings(columns = 7, rows = 6, connect = 4, bear = BearStyle.THINKS, depth = 6, hints = false),
    )

    private val startStepByAge = mapOf(4 to 1, 5 to 2, 6 to 3, 7 to 4, 8 to 5, 9 to 6, 10 to 7)

    fun settings(step: Int): BearSettings = settingsByStep.getValue(step.coerceIn(MIN_STEP, MAX_STEP))

    override fun startStepForAge(age: Int): Int = startStepForAge(age.toDouble())

    /** The age is clamped to 4–10 and rounded. */
    fun startStepForAge(age: Double): Int {
        val clamped = age.roundToInt().coerceIn(ProfileAge.MIN_AGE, ProfileAge.MAX_AGE)
        return startStepByAge.getValue(clamped)
    }
}
