package io.github.benjaminchrist84.animalpark.feature.rooster.logic

import io.github.benjaminchrist84.animalpark.core.input.Command
import kotlin.math.sign

/** Which hand of the clock the child drags. */
enum class Hand(val id: String) { HOUR("hour"), MINUTE("minute") }

/** What a [Command.Select] of the rooster's game points at; [id] is the command's target. */
sealed interface RoosterTarget {
    val id: String

    /** The answer button (or picture card of the day) at [index] in the task's options. */
    data class Choice(val index: Int) : RoosterTarget {
        override val id get() = "choice:$index"
    }

    /** A [hand] dragged to [turn] (0 … 1 of a full turn, 0 at twelve). */
    data class HandAt(val hand: Hand, val turn: Double) : RoosterTarget {
        override val id get() = "hand:${hand.id}:$turn"
    }

    companion object {
        fun parse(id: String): RoosterTarget? {
            val parts = id.split(':')
            return when (parts.firstOrNull()) {
                "choice" -> parts.getOrNull(1)?.toIntOrNull()?.let(::Choice)
                "hand" -> {
                    val hand = Hand.entries.firstOrNull { it.id == parts.getOrNull(1) } ?: return null
                    parts.getOrNull(2)?.toDoubleOrNull()?.let { HandAt(hand, it) }
                }
                else -> null
            }
        }
    }
}

/** What a command did to a task. */
sealed interface Reaction {
    /** Nothing happened (the command does not fit the task). */
    data object None : Reaction

    /** The keyboard highlight or the hands moved. */
    data object Moved : Reaction

    /** A picture of the day went into its slot; more are to come. */
    data class Placed(val activity: Activity) : Reaction

    /** A picture of the day that is not next: the task's mistake; the child goes on. */
    data class NotYet(val index: Int) : Reaction

    /** The task got its one answer ([value]): a tapped option, the finished row or the set clock. */
    data class Answered(val value: Any) : Reaction
}

data class PlayStep(val play: TaskPlay, val reaction: Reaction)

/**
 * The child's moves inside one task (web `roosterGame.js`): answer buttons with a keyboard highlight
 * ([focus], an index into the options, −1 for none), the picture row of the day ([placed]) and the clock
 * to set ([clock]). Once [answered], every command is ignored.
 */
data class TaskPlay(
    val task: RoosterTask,
    val focus: Int = -1,
    val placed: List<Activity> = emptyList(),
    val clock: Int = (task as? SetClockTask)?.start ?: 0,
    val answered: Boolean = false,
) {
    /** Indices of the options that can still be chosen, in the order shown. */
    val available: List<Int>
        get() = when (task) {
            is OrderTask -> task.cards.indices.filter { task.cards[it] !in placed }
            is ChoiceTask -> task.options.indices.toList()
            is SetClockTask -> emptyList()
        }

    /** Handles a generic command; [Command.Back] is left to the screen. */
    fun on(command: Command): PlayStep {
        if (answered) return none()
        val setting = task is SetClockTask
        return when (command) {
            is Command.Select -> when (val target = RoosterTarget.parse(command.target)) {
                is RoosterTarget.Choice -> if (setting) none() else select(target.index)
                is RoosterTarget.HandAt -> if (setting) drag(target) else none()
                null -> none()
            }
            is Command.Direction -> when {
                !setting -> moveFocus(if (command.dx != 0) command.dx else command.dy)
                command.dx != 0 -> setClock(stepMinutes(clock, command.dx.sign, (task as SetClockTask).stepMinutes))
                // Up turns the hour on, down back.
                command.dy != 0 -> setClock(stepHours(clock, -command.dy.sign))
                else -> none()
            }
            Command.Confirm -> when {
                setting -> PlayStep(copy(answered = true), Reaction.Answered(clock))
                focus >= 0 -> select(focus)
                else -> none()
            }
            else -> none()
        }
    }

    private fun none() = PlayStep(this, Reaction.None)

    private fun setClock(total: Int) = PlayStep(copy(clock = total), Reaction.Moved)

    private fun drag(target: RoosterTarget.HandAt): PlayStep {
        val step = (task as SetClockTask).stepMinutes
        return setClock(if (target.hand == Hand.HOUR) dragHourHand(clock, target.turn) else dragMinuteHand(clock, target.turn, step))
    }

    private fun moveFocus(delta: Int): PlayStep {
        val values = available
        if (values.isEmpty() || delta == 0) return none()
        val position = values.indexOf(focus)
        val next = if (position < 0) {
            if (delta > 0) 0 else values.lastIndex
        } else {
            (position + delta + values.size) % values.size
        }
        return PlayStep(copy(focus = values[next]), Reaction.Moved)
    }

    private fun select(index: Int): PlayStep = when (task) {
        is OrderTask -> tapCard(index)
        is ChoiceTask -> task.options.getOrNull(index)?.let { PlayStep(copy(answered = true), Reaction.Answered(it)) } ?: none()
        is SetClockTask -> none()
    }

    /** The day in order: a right picture goes into the next slot; a wrong one is the task's mistake. */
    private fun tapCard(index: Int): PlayStep {
        val order = task as OrderTask
        val card = order.cards.getOrNull(index) ?: return none()
        if (card in placed) return none()
        if (card != order.order[placed.size]) return PlayStep(this, Reaction.NotYet(index))
        val now = placed + card
        if (now.size < order.order.size) return PlayStep(copy(placed = now, focus = -1), Reaction.Placed(card))
        return PlayStep(copy(placed = now, focus = -1, answered = true), Reaction.Answered(order.order))
    }
}
