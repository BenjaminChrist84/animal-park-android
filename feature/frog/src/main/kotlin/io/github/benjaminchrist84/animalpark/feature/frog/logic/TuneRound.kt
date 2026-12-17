package io.github.benjaminchrist84.animalpark.feature.frog.logic

import io.github.benjaminchrist84.animalpark.core.model.RoundResult
import kotlin.random.Random

/**
 * A tune of [length] frog numbers (0 until [frogs]); the same frog never sings twice in a row, so every tone can be
 * seen as well as heard (web `createTune`).
 */
fun createTune(length: Int, frogs: Int, random: Random): List<Int> {
    val tune = mutableListOf<Int>()
    repeat(length) {
        val previous = tune.lastOrNull()
        var frog = random.nextInt(if (previous == null) frogs else frogs - 1)
        if (previous != null && frog >= previous) frog += 1
        tune += frog
    }
    return tune
}

/** What a tap did (web `tap` return values). */
enum class TapOutcome {
    /** The right frog, more tones to come. */
    RIGHT,

    /** A mistake: listen again and start the same tones from the beginning. */
    WRONG,

    /** The whole part was right; the tune is now one tone longer. */
    GROWN,

    /** The target length was repeated: the round is completed. */
    DONE,
}

/** The closing words of a completed round (web `messageKey`). */
enum class FrogClosing { PERFECT, DONE }

/**
 * One round of the frog's tune game as plain state, without timers or UI (web `tune.js`): the big frog plays the first
 * [length] tones of the tune, the child taps them back. A right repeat makes the tune one tone longer, until
 * [targetLength] is reached. A wrong tap is one mistake; the child then hears the same tones again and starts over.
 */
class TuneRound(val targetLength: Int, frogs: Int, random: Random) {
    val tune: List<Int> = createTune(targetLength, frogs, random)

    /** How many tones the big frog plays now. */
    var length: Int = 1
        private set

    /** How many of them the child has tapped back. */
    var position: Int = 0
        private set

    var mistakes: Int = 0
        private set

    var completed: Boolean = false
        private set

    /** Whether the child has tapped a frog yet. */
    var started: Boolean = false
        private set

    /** The part of the tune the big frog plays now. */
    val played: List<Int> get() = tune.subList(0, length).toList()

    /** The child taps frog [frog]. */
    fun tap(frog: Int): TapOutcome {
        if (completed) return TapOutcome.DONE
        started = true
        if (frog != tune[position]) {
            mistakes += 1
            position = 0
            return TapOutcome.WRONG
        }
        position += 1
        if (position < length) return TapOutcome.RIGHT
        position = 0
        if (length >= targetLength) {
            completed = true
            return TapOutcome.DONE
        }
        length += 1
        return TapOutcome.GROWN
    }

    /** The child asked to hear the tones again: start them from the beginning, no mistake. */
    fun listenAgain() {
        position = 0
    }

    /** The result for the shared end of a round: a completed round always earns a star. */
    fun result(): RoundResult = RoundResult(
        completed = completed,
        mistakes = mistakes,
        total = targetLength,
        stepChange = FrogSteps.stepChange(completed, mistakes),
    )

    /** The closing words of the round, or `null` when it was not completed. */
    val closing: FrogClosing?
        get() = when {
            !completed -> null
            mistakes == 0 -> FrogClosing.PERFECT
            else -> FrogClosing.DONE
        }

    /** The result when the child stops in the middle of a round (web `recordStopEarly`): no star, one step down. */
    fun stoppedEarlyResult(): RoundResult = result().copy(completed = false, star = false, stepChange = -1)
}
