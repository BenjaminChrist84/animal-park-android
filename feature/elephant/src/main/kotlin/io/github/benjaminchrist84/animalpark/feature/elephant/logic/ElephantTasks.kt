package io.github.benjaminchrist84.animalpark.feature.elephant.logic

import io.github.benjaminchrist84.animalpark.core.domain.QuizTask
import io.github.benjaminchrist84.animalpark.core.domain.shuffled
import kotlin.random.Random

/**
 * "What is missing?" (web `createMissingTask`): the child looks at [shown]; then one picture ([answer])
 * disappears. [after] is what comes back: the others in their places with a gap (`null`) where the missing one
 * was, or, on steps with `shuffle`, in new places without a gap. [options] are the pictures to choose from: the
 * missing one and pictures not shown. [lookMs]: time to look before the pictures are covered.
 */
data class MissingTask(
    val shown: List<String>,
    val after: List<String?>,
    val options: List<String>,
    override val answer: String,
    val lookMs: Long,
) : QuizTask {
    override val promptKey: String get() = PROMPT_KEY
    override val params: List<Any> get() = emptyList()

    companion object {
        const val PROMPT_KEY = "elephant.task.missing"
    }
}

/** Task generators of the elephant's memory mini-game, one per variant (web `tasks.js`). */
object ElephantTasks {
    /** The cards of a memory board: every picture twice, shuffled. */
    fun createMemoryDeck(step: Int, random: Random): List<MemoryCard> {
        val settings = ElephantSteps.settingsFor(step)
        val pictures = ElephantPictures.drawPictures(settings.pairs, settings.sameKind, random)
        return random.shuffled(pictures + pictures).mapIndexed { id, picture -> MemoryCard(id, picture) }
    }

    fun createMissingTask(step: Int, random: Random): MissingTask {
        val settings = ElephantSteps.settingsFor(step)
        val pictures = ElephantPictures.drawPictures(settings.show + settings.options - 1, settings.sameKind, random)
        val shown = pictures.take(settings.show)
        val others = pictures.drop(settings.show)
        val gap = random.nextInt(shown.size)
        val answer = shown[gap]
        val rest = shown.filterIndexed { i, _ -> i != gap }
        val after: List<String?> = if (settings.shuffle) random.shuffled(rest) else shown.mapIndexed { i, id -> if (i == gap) null else id }
        return MissingTask(
            shown = shown,
            after = after,
            options = random.shuffled(listOf(answer) + others),
            answer = answer,
            lookMs = settings.lookMsPerPicture * settings.show,
        )
    }

    /** Columns of a memory board with [count] cards on the web: as square as the cards allow. */
    fun boardColumns(count: Int): Int = mapOf(6 to 3, 8 to 4, 10 to 5, 12 to 4, 16 to 4, 18 to 6, 20 to 5)[count]
        ?: kotlin.math.ceil(kotlin.math.sqrt(count.toDouble())).toInt()
}
