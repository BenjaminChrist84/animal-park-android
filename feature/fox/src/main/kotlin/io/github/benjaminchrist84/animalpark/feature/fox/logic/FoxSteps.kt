package io.github.benjaminchrist84.animalpark.feature.fox.logic

import io.github.benjaminchrist84.animalpark.core.domain.MiniGameDefinition
import io.github.benjaminchrist84.animalpark.core.domain.MiniGameKind
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.ProfileAge
import kotlin.math.roundToInt

/** Difficulty steps of the fox's maths game (docs/spec/fox.md). */
object FoxSteps : MiniGameDefinition {
    const val MIN_STEP = 1
    const val MAX_STEP = 10

    override val animal: Animal = Animal.FOX
    override val kind: MiniGameKind = MiniGameKind.QUIZ
    override val minStep: Int = MIN_STEP
    override val maxStep: Int = MAX_STEP

    private val startStepByAge = mapOf(4 to 1, 5 to 2, 6 to 3, 7 to 5, 8 to 6, 9 to 8, 10 to 8)

    override fun startStepForAge(age: Int): Int = startStepForAge(age.toDouble())

    /** The age is clamped to 4–10 and rounded. */
    fun startStepForAge(age: Double): Int {
        val clamped = age.roundToInt().coerceIn(ProfileAge.MIN_AGE, ProfileAge.MAX_AGE)
        return startStepByAge.getValue(clamped)
    }

    /** 3 answer options for steps 1–4, 4 for steps 5–10. */
    fun optionCount(step: Int): Int = if (step <= 4) 3 else 4
}
