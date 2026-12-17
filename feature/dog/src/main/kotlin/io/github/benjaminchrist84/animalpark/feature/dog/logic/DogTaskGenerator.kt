package io.github.benjaminchrist84.animalpark.feature.dog.logic

import io.github.benjaminchrist84.animalpark.core.domain.pick
import io.github.benjaminchrist84.animalpark.core.domain.shuffled
import kotlin.random.Random

/**
 * The situations [step] may ask (web `situationsFor`): none before the situation steps, then only feelings of
 * the step, and hard ones only when allowed.
 */
fun situationsFor(step: Int): List<Situation> {
    val settings = DogSteps.settingsFor(step)
    if (settings.situationShare == 0.0) return emptyList()
    return SITUATIONS.filter { it.feeling in settings.feelings && (settings.hardSituations || !it.hard) }
}

/** Generates one task of the dog at a difficulty step (web `createDogTask`): the dog's face or a situation. */
class DogTaskGenerator(private val random: Random) {
    fun generate(step: Int): DogTask {
        val settings = DogSteps.settingsFor(step)
        if (random.nextDouble() < settings.situationShare) {
            val situation = random.pick(situationsFor(step))
            return DogTask(
                kind = DogTaskKind.SITUATION,
                feeling = null,
                subtle = false,
                situation = situation,
                options = choicesFor(situation.feeling, settings),
                answer = situation.feeling,
            )
        }
        val feeling = random.pick(settings.feelings)
        return DogTask(
            kind = DogTaskKind.FACE,
            feeling = feeling,
            subtle = settings.subtle,
            situation = null,
            options = choicesFor(feeling, settings),
            answer = feeling,
        )
    }

    /** The right feeling and others of the step, always in the order of [Feeling.entries]. */
    private fun choicesFor(answer: Feeling, settings: DogStepSettings): List<Feeling> {
        val others = random.shuffled(settings.feelings.filter { it != answer }).take(settings.choices - 1)
        return Feeling.entries.filter { it == answer || it in others }
    }
}
