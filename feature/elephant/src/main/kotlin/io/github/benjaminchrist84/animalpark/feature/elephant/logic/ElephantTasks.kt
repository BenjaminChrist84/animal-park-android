package io.github.benjaminchrist84.animalpark.feature.elephant.logic

import io.github.benjaminchrist84.animalpark.core.domain.QuizTask
import io.github.benjaminchrist84.animalpark.core.domain.shuffled
import kotlin.math.ceil
import kotlin.math.sqrt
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
    /** The cards of a memory board of [pairs] pairs: every picture twice, shuffled; see [ElephantPictures.drawPictures]. */
    fun createMemoryDeck(pairs: Int, sameKind: Boolean, random: Random, avoid: Collection<String> = emptyList()): List<MemoryCard> {
        val pictures = ElephantPictures.drawPictures(pairs, sameKind, random, avoid)
        return random.shuffled(pictures + pictures).mapIndexed { id, picture -> MemoryCard(id, picture) }
    }

    /**
     * The boards of a memory round, one deck per board (web `createMemoryDecks`). A board does not reuse the
     * pictures of the board before it, so old places do not get in the way.
     */
    fun createMemoryDecks(step: Int, random: Random): List<List<MemoryCard>> {
        val settings = ElephantSteps.settingsFor(step)
        val decks = mutableListOf<List<MemoryCard>>()
        for (pairs in settings.boards) {
            val avoid = decks.lastOrNull()?.map { it.picture }.orEmpty()
            decks += createMemoryDeck(pairs, settings.sameKind, random, avoid)
        }
        return decks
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

    /**
     * Columns of a memory board with [count] cards for the [shape] of the space it gets (web `boardColumns`): as
     * square as the cards allow ([BoardShape.WIDE]), fewer columns where it is taller than wide
     * ([BoardShape.TALL]), and more on a phone held sideways ([BoardShape.FLAT]), so big boards get bigger cards.
     */
    fun boardColumns(count: Int, shape: BoardShape = BoardShape.WIDE): Int =
        COLUMNS.getValue(shape)[count] ?: COLUMNS.getValue(BoardShape.WIDE)[count] ?: ceil(sqrt(count.toDouble())).toInt()

    private val COLUMNS: Map<BoardShape, Map<Int, Int>> = mapOf(
        BoardShape.WIDE to mapOf(6 to 3, 8 to 4, 10 to 5, 12 to 4, 16 to 4, 18 to 6, 20 to 5, 24 to 6, 30 to 6),
        BoardShape.TALL to mapOf(20 to 4, 24 to 4, 30 to 5),
        BoardShape.FLAT to mapOf(12 to 6, 16 to 8, 18 to 6, 20 to 10, 24 to 8, 30 to 10),
    )
}

/** The shape of the space a memory board gets (web `BOARD_SHAPES`). */
enum class BoardShape {
    /** About square, or wider than tall with room to spare (tablets). */
    WIDE,

    /** Taller than wide (phones held upright). */
    TALL,

    /** Much wider than tall with little height (phones held sideways). */
    FLAT,
}
