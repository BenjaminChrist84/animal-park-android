package io.github.benjaminchrist84.animalpark.feature.rabbit.logic

import io.github.benjaminchrist84.animalpark.core.domain.MiniGameDefinition
import io.github.benjaminchrist84.animalpark.core.domain.MiniGameKind
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.ProfileAge
import kotlin.math.ceil
import kotlin.math.roundToInt

/** How fast the rabbit runs (pixels per second) and the timer factor (`null`: no timer) of a step. */
data class StepSettings(val speed: Double, val timerFactor: Double?)

/**
 * Difficulty steps of the rabbit's jump-and-run (web: steps.js; see "Difficulty step" and "Course" in
 * GLOSSARY.md). The layout of a course never changes; the step sets how fast the rabbit runs, which holes
 * and traps are there (each has its own first step in [Courses]) and, from step 5 on (about 8 years), a
 * generous timer.
 */
object RabbitSteps : MiniGameDefinition {
    const val MIN_STEP = 1
    const val MAX_STEP = 8

    override val animal: Animal = Animal.RABBIT
    override val kind: MiniGameKind = MiniGameKind.OTHER
    override val minStep: Int = MIN_STEP
    override val maxStep: Int = MAX_STEP

    private val settingsByStep = mapOf(
        1 to StepSettings(76.0, null),
        2 to StepSettings(84.0, null),
        3 to StepSettings(92.0, null),
        4 to StepSettings(100.0, null),
        5 to StepSettings(108.0, 1.7),
        6 to StepSettings(116.0, 1.6),
        7 to StepSettings(124.0, 1.5),
        8 to StepSettings(132.0, 1.45),
    )

    private const val TIMER_EXTRA_S = 15

    private val startStepByAge = mapOf(4 to 1, 5 to 2, 6 to 3, 7 to 4, 8 to 5, 9 to 6, 10 to 7)

    /** The settings of [step]; steps outside 1–8 are clamped. */
    fun settings(step: Int): StepSettings = settingsByStep.getValue(step.coerceIn(MIN_STEP, MAX_STEP))

    override fun startStepForAge(age: Int): Int = startStepForAge(age.toDouble())

    /** The age is clamped to 4–10 and rounded. */
    fun startStepForAge(age: Double): Int {
        val clamped = age.roundToInt().coerceIn(ProfileAge.MIN_AGE, ProfileAge.MAX_AGE)
        return startStepByAge.getValue(clamped)
    }

    /**
     * Seconds on the timer for a course of [length] pixels, or `null` when the step has none.
     * Rounded up to whole 5 seconds, so the clock starts on a friendly number.
     */
    fun timerSeconds(length: Double, step: Int): Double? {
        val (speed, factor) = settings(step)
        if (factor == null) return null
        return ceil(((length / speed) * factor + TIMER_EXTRA_S) / 5) * 5
    }

    /**
     * The rabbit's own step rule: up after a course with at most one mistake, the same after more
     * mistakes, down when the time ran out or the child stopped mid-course.
     */
    fun stepChange(completed: Boolean, mistakes: Int): Int = when {
        !completed -> -1
        mistakes <= 1 -> 1
        else -> 0
    }
}
