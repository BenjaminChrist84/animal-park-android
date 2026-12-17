package io.github.benjaminchrist84.animalpark.feature.chameleon.logic

import io.github.benjaminchrist84.animalpark.core.domain.QuizTask

/**
 * One task of the colours game. It carries ids only; the view draws them and the strings name them.
 * [promptKey], [params] (ids, in the order of the prompt's placeholders) and [answer] let a round avoid
 * asking the same task twice, like the web app.
 */
sealed interface ChameleonTask : QuizTask {
    val variant: ChameleonVariant
    override val answer: String
}

/** Hide the chameleon on [place]: pick [color] from [options], or with [mix] the two paints that make it. */
data class CamouflageTask(
    val mix: Boolean,
    val words: Boolean,
    val place: Place,
    val color: ChameleonColor,
    val options: List<ChameleonColor>,
    override val answer: String,
) : ChameleonTask {
    override val variant = ChameleonVariant.CAMOUFLAGE
    override val promptKey: String = if (mix) "chameleon.task.mix" else "chameleon.task.hide"
    override val params: List<Any> = listOf(place.id)
}

/** A thing in a finding scene, drawn in [shade] of [color]. */
data class FindItem(val thing: Thing, val color: ChameleonColor, val shade: Int)

/** Tap every item of one of [colors] (one or two colours). */
data class FindTask(val colors: List<ChameleonColor>, val items: List<FindItem>, override val answer: String) : ChameleonTask {
    override val variant = ChameleonVariant.FIND
    val two: Boolean get() = colors.size == 2
    override val promptKey: String = if (colors.size == 2) "chameleon.task.findTwo" else "chameleon.task.find"
    override val params: List<Any> = colors.map { it.id }

    /** Indices of the items to find. */
    val targetIndices: Set<Int> get() = items.indices.filter { items[it].color in colors }.toSet()
}

/** Paint [thing] in [color]. */
data class PaintGoal(val thing: Thing, val color: ChameleonColor)

/** Paint the [goals] (one or two) among [areas], with paints from [palette]. */
data class PaintTask(
    val words: Boolean,
    val areas: List<Thing>,
    val palette: List<ChameleonColor>,
    val goals: List<PaintGoal>,
    override val answer: String,
) : ChameleonTask {
    override val variant = ChameleonVariant.PAINT
    val two: Boolean get() = goals.size == 2
    override val promptKey: String = if (goals.size == 2) "chameleon.task.paintTwo" else "chameleon.task.paint"
    override val params: List<Any> = goals.flatMap { listOf(it.thing.id, it.color.id) }
}
