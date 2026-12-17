package io.github.benjaminchrist84.animalpark.core.input

/**
 * The generic input commands (ADR 0001). Mini-games and the island react only to these;
 * touch, keyboard and later gamepad, gestures and speech are translated into them.
 */
sealed interface Command {
    /** Move in a direction; [dx] and [dy] are −1, 0 or 1 (y grows downwards / towards the child). */
    data class Direction(val dx: Int, val dy: Int) : Command {
        init {
            require(dx in -1..1 && dy in -1..1) { "dx and dy must be -1, 0 or 1" }
        }

        companion object {
            val Up = Direction(0, -1)
            val Down = Direction(0, 1)
            val Left = Direction(-1, 0)
            val Right = Direction(1, 0)
        }
    }

    /** Choose a target, e.g. an answer option, a column or a stand. What the id means is up to the receiver. */
    data class Select(val target: String) : Command

    /** Confirm the current choice, or the one-button action (e.g. jump). */
    data object Confirm : Command

    /** Go back / leave. The system back gesture maps to this. */
    data object Back : Command

    /** The key or finger behind a [Confirm] or [Direction] was let go (holding, see ADR 0001 addendum). */
    data object Release : Command

    /**
     * Take back the last step, e.g. the penguin's last arrow card (ADR 0001 addendum). By touch it is the game's own
     * ⌫ button (a [Select]); games without a last step to take back ignore it.
     */
    data object Undo : Command
}
