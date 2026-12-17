package io.github.benjaminchrist84.animalpark.feature.elephant.logic

import io.github.benjaminchrist84.animalpark.core.model.RoundResult

/** A card of a memory board; [id] tells the two cards of a picture apart (it is the card's index). */
data class MemoryCard(val id: Int, val picture: String)

/** Why a try without a pair counts as a mistake. */
enum class MistakeReason {
    /** The second card had been seen before, so the child knew it was not the partner. */
    SEEN_CARD,

    /** The partner of the first card had been seen before, so the child knew where it was. */
    SEEN_PARTNER,
}

/** What turning a card did (web `turn()`). [cards]: the ids of the cards face up in this try. */
sealed interface TurnOutcome {
    val cards: List<Int>
    val mistake: Boolean get() = false

    /** The first card of a try. */
    data class First(override val cards: List<Int>) : TurnOutcome

    /** The second card, the partner of the first. */
    data class Pair(override val cards: List<Int>) : TurnOutcome

    /** The second card, not the partner; a mistake when [reason] is set. */
    data class NoPair(override val cards: List<Int>, val reason: MistakeReason?) : TurnOutcome {
        override val mistake: Boolean get() = reason != null
    }
}

/**
 * One memory board of the elephant (web `memory.js`): cards lie face down, two are turned over per try.
 * A try that finds no pair is a mistake only if the child could have known better (see [MistakeReason]);
 * a try counts at most one mistake. A board is one part of a [MemoryRound], which judges the mistakes.
 */
class MemoryBoard(val cards: List<MemoryCard>) {
    private val seen = mutableSetOf<Int>()
    private val matched = mutableSetOf<Int>()
    private val openCards = mutableListOf<Int>()

    var mistakes: Int = 0
        private set

    /** The ids of the cards face up in the current try (0, 1 or 2). */
    val open: List<Int> get() = openCards.toList()
    val pairsFound: Int get() = matched.size / 2
    val pairs: Int get() = cards.size / 2
    val finished: Boolean get() = matched.size == cards.size

    fun isMatched(id: Int): Boolean = id in matched

    fun canTurn(id: Int): Boolean = openCards.size < 2 && id !in openCards && id !in matched && id in cards.indices

    /** Turns card [id] face up; `null` when it cannot be turned (already up, found, or two are up). */
    fun turn(id: Int): TurnOutcome? {
        if (!canTurn(id)) return null
        openCards += id
        if (openCards.size == 1) {
            seen += id
            return TurnOutcome.First(listOf(id))
        }
        val (first, second) = openCards
        if (cards[first].picture == cards[second].picture) {
            matched += first
            matched += second
            seen += second
            openCards.clear()
            return TurnOutcome.Pair(listOf(first, second))
        }
        // `first` was added to `seen` when it was turned, so look at what was known before.
        val reason = when {
            second in seen -> MistakeReason.SEEN_CARD
            partnerOf(first) in seen -> MistakeReason.SEEN_PARTNER
            else -> null
        }
        seen += second
        if (reason != null) mistakes++
        return TurnOutcome.NoPair(listOf(first, second), reason)
    }

    /** Turns the two cards of a try without a pair face down again. */
    fun hide() {
        if (openCards.size == 2) openCards.clear()
    }

    private fun partnerOf(id: Int): Int = cards.first { it.id != id && it.picture == cards[id].picture }.id
}

/**
 * A memory round (web `createMemoryRound`): the boards of [decks] (one list of cards each), played one after the
 * other. Its mistakes are counted over the whole round, and it is completed when all boards are cleared with at
 * most [MAX_MISTAKES_PER_BOARD] mistakes for each board it has: the user's "up to 3 mistakes still earn a star"
 * was set for a round of one board, and a round of three small boards should not be stricter than one of a single
 * board. A slip on one board can be made up for on the next.
 */
class MemoryRound(private val decks: List<List<MemoryCard>>) {
    init {
        require(decks.isNotEmpty()) { "A memory round needs at least one board" }
    }

    /** The index of the current board. */
    var index: Int = 0
        private set

    var board: MemoryBoard = MemoryBoard(decks[0])
        private set

    /** Mistakes on the boards already cleared. */
    private var earlierMistakes = 0

    val boardCount: Int get() = decks.size
    val cards: List<MemoryCard> get() = decks[index]
    val mistakes: Int get() = earlierMistakes + board.mistakes
    val allowed: Int = allowedMistakes(decks.size)
    private val total: Int = decks.sumOf { it.size / 2 }

    /** The current board is cleared and another one follows. */
    val hasNextBoard: Boolean get() = board.finished && index < decks.size - 1
    val finished: Boolean get() = board.finished && index == decks.size - 1

    /** Moves on to the next board once the current one is cleared. */
    fun nextBoard(): MemoryBoard {
        check(hasNextBoard) { "No next board yet" }
        earlierMistakes += board.mistakes
        index++
        board = MemoryBoard(decks[index])
        return board
    }

    fun result(): RoundResult {
        check(finished) { "Round is not finished yet" }
        val mistakes = mistakes
        return RoundResult(completed = mistakes <= allowed, mistakes = mistakes, total = total)
    }

    companion object {
        const val MAX_MISTAKES_PER_BOARD = 3

        fun allowedMistakes(boardCount: Int): Int = MAX_MISTAKES_PER_BOARD * boardCount
    }
}

/** The closing words of a memory round, which counts mistakes differently from a quiz (web `memoryMessageKey`). */
enum class MemoryClosing { STAR, TRY }

fun memoryClosing(result: RoundResult): MemoryClosing = if (result.completed) MemoryClosing.STAR else MemoryClosing.TRY
