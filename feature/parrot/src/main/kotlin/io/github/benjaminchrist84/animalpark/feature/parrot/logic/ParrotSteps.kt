package io.github.benjaminchrist84.animalpark.feature.parrot.logic

import io.github.benjaminchrist84.animalpark.core.domain.MiniGameDefinition
import io.github.benjaminchrist84.animalpark.core.domain.MiniGameKind
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.ProfileAge
import kotlin.math.roundToInt

/** Which picture words a step uses: alike in both languages (easy), not alike (hard) or any. */
enum class WordKind { EASY, ANY, HARD }

/** What one difficulty step asks for: the number of answer options and the kind of words. */
data class ParrotStepSettings(val choices: Int, val words: WordKind)

/**
 * Difficulty steps of the parrot's words-in-the-practice-language game (web `src/minigames/parrot/steps.js`).
 * Every step uses the picture words. A word is "easy" when it looks almost the same in German and Swedish
 * (Banane, banan) and "hard" when it does not (Schmetterling, fjäril).
 *
 *     step  choices  words
 *     1     3        easy
 *     2     3        any
 *     3     4        any
 *     4     4        hard
 *     5     6        hard
 *
 * The age adds to every step: from 6 the word is also shown written, from 8 half of the tasks go the
 * other way (see [ParrotTaskGenerator]).
 */
object ParrotSteps : MiniGameDefinition {
    const val MIN_STEP = 1
    const val MAX_STEP = 5

    override val animal: Animal = Animal.PARROT
    override val kind: MiniGameKind = MiniGameKind.QUIZ
    override val minStep: Int = MIN_STEP
    override val maxStep: Int = MAX_STEP

    val SETTINGS: Map<Int, ParrotStepSettings> = mapOf(
        1 to ParrotStepSettings(choices = 3, words = WordKind.EASY),
        2 to ParrotStepSettings(choices = 3, words = WordKind.ANY),
        3 to ParrotStepSettings(choices = 4, words = WordKind.ANY),
        4 to ParrotStepSettings(choices = 4, words = WordKind.HARD),
        5 to ParrotStepSettings(choices = 6, words = WordKind.HARD),
    )

    private val startStepByAge = mapOf(4 to 1, 5 to 1, 6 to 2, 7 to 2, 8 to 3, 9 to 3, 10 to 4)

    override fun startStepForAge(age: Int): Int = startStepForAge(age.toDouble())

    /** The age is clamped to 4–10 and rounded. */
    fun startStepForAge(age: Double): Int {
        val clamped = age.roundToInt().coerceIn(ProfileAge.MIN_AGE, ProfileAge.MAX_AGE)
        return startStepByAge.getValue(clamped)
    }
}
