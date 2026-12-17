package io.github.benjaminchrist84.animalpark.feature.owl.logic

import io.github.benjaminchrist84.animalpark.core.domain.MiniGameDefinition
import io.github.benjaminchrist84.animalpark.core.domain.MiniGameKind
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.ProfileAge
import kotlin.math.roundToInt

/**
 * Difficulty steps of the owl's letters-and-words game (web `src/minigames/owl/steps.js`):
 * 1 hear a first letter, pick the picture; 2 see a picture, pick its first letter;
 * 3 read a short word, pick the picture; 4 see a picture, pick the word;
 * 5 missing letter in a short word; 6 missing letter in a longer word;
 * 7 spell a short word from its letters; 8 spell a longer word, with extra letters.
 */
object OwlSteps : MiniGameDefinition {
    const val MIN_STEP = 1
    const val MAX_STEP = 8

    override val animal: Animal = Animal.OWL
    override val kind: MiniGameKind = MiniGameKind.QUIZ
    override val minStep: Int = MIN_STEP
    override val maxStep: Int = MAX_STEP

    private val startStepByAge = mapOf(4 to 1, 5 to 2, 6 to 3, 7 to 4, 8 to 5, 9 to 6, 10 to 7)

    override fun startStepForAge(age: Int): Int = startStepForAge(age.toDouble())

    /** The age is clamped to 4–10 and rounded. */
    fun startStepForAge(age: Double): Int {
        val clamped = age.roundToInt().coerceIn(ProfileAge.MIN_AGE, ProfileAge.MAX_AGE)
        return startStepByAge.getValue(clamped)
    }
}
