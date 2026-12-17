package io.github.benjaminchrist84.animalpark.feature.bee.logic

/** Something the child can choose in a task. [id] travels in a `Command.Select`. */
sealed interface BeeTarget {
    val id: String

    data class PieceTarget(val pieceId: String) : BeeTarget {
        override val id: String get() = "piece:$pieceId"
    }

    data class SlotTarget(val index: Int) : BeeTarget {
        override val id: String get() = "slot:$index"
    }

    /** The option at [index] of a question. */
    data class ChoiceTarget(val index: Int) : BeeTarget {
        override val id: String get() = "choice:$index"
    }

    companion object {
        fun parse(id: String): BeeTarget? {
            val kind = id.substringBefore(':')
            val value = id.substringAfter(':', "")
            return when (kind) {
                "piece" -> PieceTarget(value)
                "slot" -> value.toIntOrNull()?.let(::SlotTarget)
                "choice" -> value.toIntOrNull()?.let(::ChoiceTarget)
                else -> null
            }
        }
    }
}

/** Where the keyboard focus moves: the tray, the slots (while a piece is in hand) or the answer options. */
enum class FocusZone { PIECES, SLOTS, OPTIONS }

/** What the game does after an input. */
sealed interface Reaction {
    data object None : Reaction

    /** A piece was taken in hand: its shape is named. */
    data class Picked(val piece: Piece) : Reaction

    /** A slot was chosen without a piece in hand. */
    data object PickFirst : Reaction

    /** The slot or piece is taken already: a soft knock, no mistake. */
    data object Busy : Reaction

    /** The piece does not fit the slot: the task's mistake. */
    data class Rejected(val pieceId: String, val slot: Int) : Reaction

    /** The piece went in; [done] when every slot is filled now. */
    data class Placed(val pieceId: String, val slot: Int, val done: Boolean) : Reaction

    /** The option at [index] of a question was chosen. */
    data class Answered(val index: Int) : Reaction
}

data class PlayStep(val play: BeePlay, val reaction: Reaction)

/**
 * The play inside one task (web `beeGame.js`): laying pieces by picking a piece and then its place, and the
 * keyboard focus. The focus shows only once the keyboard was used. Immutable; every input returns a [PlayStep].
 */
data class BeePlay(
    val task: BeeTask,
    val placement: Placement?,
    val selected: String? = null,
    val zone: FocusZone = if (placement != null) FocusZone.PIECES else FocusZone.OPTIONS,
    val focusIndex: Int = 0,
    val keyboard: Boolean = false,
) {
    val selectedPiece: Piece? get() = selected?.let { id -> (task as? PlacementTask)?.pieces?.firstOrNull { it.id == id } }

    /** The focused target, or `null` while the keyboard was not used. */
    val focused: BeeTarget? get() = if (keyboard) focusTargets().getOrNull(focusIndex) else null

    fun focusTargets(): List<BeeTarget> = when (zone) {
        FocusZone.OPTIONS -> (task as? ChoiceTask)?.options?.indices?.map { BeeTarget.ChoiceTarget(it) }.orEmpty()
        FocusZone.SLOTS -> placement?.emptySlots()?.map { BeeTarget.SlotTarget(it) }.orEmpty()
        FocusZone.PIECES -> placement?.freePieces()?.map { BeeTarget.PieceTarget(it.id) }.orEmpty()
    }

    fun select(target: BeeTarget): PlayStep = when (target) {
        is BeeTarget.PieceTarget -> pickPiece(target.pieceId)
        is BeeTarget.SlotTarget -> pickSlot(target.index)
        is BeeTarget.ChoiceTarget -> {
            val options = (task as? ChoiceTask)?.options
            if (placement == null && options != null && target.index in options.indices) {
                PlayStep(this, Reaction.Answered(target.index))
            } else {
                PlayStep(this, Reaction.None)
            }
        }
    }

    /** Arrow keys: up and down switch between the pieces and their places while a piece is in hand. */
    fun move(dx: Int, dy: Int): PlayStep {
        val next = if (dy != 0 && zone != FocusZone.OPTIONS && selected != null) {
            copy(keyboard = true, zone = if (zone == FocusZone.PIECES) FocusZone.SLOTS else FocusZone.PIECES, focusIndex = 0)
        } else {
            copy(keyboard = true, focusIndex = focusIndex + if (dx != 0) dx else dy)
        }
        return PlayStep(next.withFocus(), Reaction.None)
    }

    /** Enter: chooses the focused target. */
    fun confirm(): PlayStep {
        val next = copy(keyboard = true)
        val target = next.focusTargets().getOrNull(focusIndex) ?: return PlayStep(next.withFocus(), Reaction.None)
        return next.select(target)
    }

    private fun pickPiece(id: String): PlayStep {
        val placement = placement ?: return PlayStep(this, Reaction.None)
        val piece = placement.task.pieces.firstOrNull { it.id == id }
        if (piece == null || placement.isPlaced(id)) return PlayStep(this, Reaction.None)
        return PlayStep(copy(selected = id, zone = FocusZone.SLOTS, focusIndex = 0).withFocus(), Reaction.Picked(piece))
    }

    private fun pickSlot(index: Int): PlayStep {
        val placement = placement ?: return PlayStep(this, Reaction.None)
        if (placement.isFilled(index)) return PlayStep(this, Reaction.None)
        val id = selected ?: return PlayStep(this, Reaction.PickFirst)
        val (outcome, after) = placement.place(id, index)
        return when (outcome) {
            PlaceOutcome.BUSY -> PlayStep(this, Reaction.Busy)
            PlaceOutcome.WRONG -> PlayStep(this, Reaction.Rejected(id, index))
            PlaceOutcome.PLACED -> PlayStep(
                copy(placement = after, selected = null, zone = FocusZone.PIECES, focusIndex = 0).withFocus(),
                Reaction.Placed(id, index, after.done),
            )
        }
    }

    /** Keeps the focus inside the targets, wrapping around (only once the keyboard is used, like the web). */
    private fun withFocus(): BeePlay {
        if (!keyboard) return this
        val count = focusTargets().size
        val index = if (count == 0) 0 else ((focusIndex % count) + count) % count
        return copy(focusIndex = index)
    }

    companion object {
        fun start(task: BeeTask): BeePlay = BeePlay(task, (task as? PlacementTask)?.let { Placement(it) })
    }
}
