package io.github.benjaminchrist84.animalpark.feature.octopus.logic

import io.github.benjaminchrist84.animalpark.core.domain.MiniGameDefinition
import io.github.benjaminchrist84.animalpark.core.domain.MiniGameKind
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.ProfileAge
import kotlin.math.roundToInt

/** Difficulty steps of the octopus maze: the maze grows, and from step 4 on pearls must be collected first. */
object OctopusSteps : MiniGameDefinition {
    const val MIN_STEP = 1
    const val MAX_STEP = 8

    override val animal: Animal = Animal.OCTOPUS
    override val kind: MiniGameKind = MiniGameKind.OTHER
    override val minStep: Int = MIN_STEP
    override val maxStep: Int = MAX_STEP

    private val settingsByStep = mapOf(
        1 to MazeSettings(width = 3, height = 3, pearls = 0),
        2 to MazeSettings(width = 4, height = 4, pearls = 0),
        3 to MazeSettings(width = 5, height = 5, pearls = 0),
        4 to MazeSettings(width = 5, height = 5, pearls = 2),
        5 to MazeSettings(width = 6, height = 6, pearls = 3),
        6 to MazeSettings(width = 7, height = 7, pearls = 3),
        7 to MazeSettings(width = 8, height = 8, pearls = 4),
        8 to MazeSettings(width = 9, height = 9, pearls = 5),
    )

    private val startStepByAge = mapOf(4 to 1, 5 to 2, 6 to 3, 7 to 4, 8 to 5, 9 to 6, 10 to 7)

    /** The maze of [step]; steps outside 1–8 are clamped. */
    fun settings(step: Int): MazeSettings = settingsByStep.getValue(step.coerceIn(MIN_STEP, MAX_STEP))

    override fun startStepForAge(age: Int): Int = startStepForAge(age.toDouble())

    /** The age is clamped to 4–10 and rounded. */
    fun startStepForAge(age: Double): Int {
        val clamped = age.roundToInt().coerceIn(ProfileAge.MIN_AGE, ProfileAge.MAX_AGE)
        return startStepByAge.getValue(clamped)
    }
}
