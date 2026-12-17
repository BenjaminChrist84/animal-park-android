package io.github.benjaminchrist84.animalpark.feature.dog.logic

import io.github.benjaminchrist84.animalpark.core.domain.MiniGameDefinition
import io.github.benjaminchrist84.animalpark.core.domain.MiniGameKind
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.ProfileAge
import kotlin.math.roundToInt

/**
 * What a difficulty step of the dog's game asks: the [feelings] that may come up, how many answer faces
 * ([choices]), whether the dog shows its feeling only a little ([subtle]), the share of situation tasks
 * ([situationShare]) and whether the harder situations may come up ([hardSituations]).
 */
data class DogStepSettings(
    val feelings: List<Feeling>,
    val choices: Int,
    val subtle: Boolean,
    val situationShare: Double,
    val hardSituations: Boolean,
)

/**
 * Difficulty steps of the dog's feelings game (web `dog/steps.js`). Two kinds of tasks, mixed within a round:
 * the dog's face, and from step 4 (where the 6-year-olds start) short situations.
 *
 * ```
 * step  feelings                      choices  dog's face  situations
 * 1     happy, sad, angry             3        strong      -
 * 2     + scared                      3        strong      -
 * 3     + surprised                   4        strong      -
 * 4     the five                      4        strong      40 %, easy
 * 5     the five                      5        subtle      40 %, easy
 * 6     + tired                       5        subtle      50 %, easy
 * 7     the six                       6        subtle      50 %, also hard ones
 * ```
 */
object DogSteps : MiniGameDefinition {
    const val MIN_STEP = 1
    const val MAX_STEP = 7

    override val animal: Animal = Animal.DOG
    override val kind: MiniGameKind = MiniGameKind.QUIZ
    override val minStep: Int = MIN_STEP
    override val maxStep: Int = MAX_STEP

    private val basic = listOf(Feeling.HAPPY, Feeling.SAD, Feeling.ANGRY)
    private val five = listOf(Feeling.HAPPY, Feeling.SAD, Feeling.ANGRY, Feeling.SCARED, Feeling.SURPRISED)
    private val six = five + Feeling.TIRED

    val settings: Map<Int, DogStepSettings> = mapOf(
        1 to DogStepSettings(basic, choices = 3, subtle = false, situationShare = 0.0, hardSituations = false),
        2 to DogStepSettings(basic + Feeling.SCARED, choices = 3, subtle = false, situationShare = 0.0, hardSituations = false),
        3 to DogStepSettings(five, choices = 4, subtle = false, situationShare = 0.0, hardSituations = false),
        4 to DogStepSettings(five, choices = 4, subtle = false, situationShare = 0.4, hardSituations = false),
        5 to DogStepSettings(five, choices = 5, subtle = true, situationShare = 0.4, hardSituations = false),
        6 to DogStepSettings(six, choices = 5, subtle = true, situationShare = 0.5, hardSituations = false),
        7 to DogStepSettings(six, choices = 6, subtle = true, situationShare = 0.5, hardSituations = true),
    )

    private val startStepByAge = mapOf(4 to 1, 5 to 2, 6 to 4, 7 to 4, 8 to 5, 9 to 6, 10 to 6)

    override fun startStepForAge(age: Int): Int = startStepForAge(age.toDouble())

    /** The age is clamped to 4–10 and rounded. */
    fun startStepForAge(age: Double): Int {
        val clamped = age.roundToInt().coerceIn(ProfileAge.MIN_AGE, ProfileAge.MAX_AGE)
        return startStepByAge.getValue(clamped)
    }

    /** The settings of [step]; steps outside the table are clamped into range. */
    fun settingsFor(step: Int): DogStepSettings = settings.getValue(step.coerceIn(MIN_STEP, MAX_STEP))
}
