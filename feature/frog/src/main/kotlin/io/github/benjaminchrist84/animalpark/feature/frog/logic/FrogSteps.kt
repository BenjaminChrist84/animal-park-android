package io.github.benjaminchrist84.animalpark.feature.frog.logic

import io.github.benjaminchrist84.animalpark.core.domain.MiniGameDefinition
import io.github.benjaminchrist84.animalpark.core.domain.MiniGameKind
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.ProfileAge
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Difficulty steps of the frog's tune game (web `steps.js`, see "Difficulty step" in GLOSSARY.md). The step sets the
 * target length of the tune, how many little frogs sing, and how quickly the big frog plays.
 */
object FrogSteps : MiniGameDefinition {
    const val MIN_STEP = 1
    const val MAX_STEP = 8

    override val animal: Animal = Animal.FROG
    override val kind: MiniGameKind = MiniGameKind.OTHER
    override val minStep: Int = MIN_STEP
    override val maxStep: Int = MAX_STEP

    /** The tune grows to 3 tones on step 1 and two more on every step after it. */
    fun targetLength(step: Int): Int = 2 * step + 1

    /** Few frogs for the small steps, more later: 3, 3, 4, 4, 5, 5, 6, 6. */
    fun frogCount(step: Int): Int = min(6, 3 + Math.floorDiv(step - 1, 2))

    /** Milliseconds from one tone of the big frog to the next: calm at first, a bit quicker later. */
    fun toneGapMs(step: Int): Long = (820 - (step - 1) * 40).toLong()

    override fun startStepForAge(age: Int): Int = startStepForAge(age.toDouble())

    /** Step 1 is reached only by stepping down: 4 years (and younger) start on step 2. */
    fun startStepForAge(age: Double): Int = age.roundToInt().coerceIn(ProfileAge.MIN_AGE, ProfileAge.MAX_AGE) - 2

    /**
     * The frog's step rule, like the rabbit's: up after a completed round with at most one mistake, the same with
     * more mistakes, down when the child stopped mid-round.
     */
    fun stepChange(completed: Boolean, mistakes: Int): Int = when {
        !completed -> -1
        mistakes <= 1 -> 1
        else -> 0
    }
}
