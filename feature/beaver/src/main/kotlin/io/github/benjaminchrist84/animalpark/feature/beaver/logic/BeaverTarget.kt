package io.github.benjaminchrist84.animalpark.feature.beaver.logic

/**
 * What a `Select` command chooses in the beaver's game (web `target.kind`); [id] is the command's target. A target
 * chosen with the keyboard carries [viaKeyboard] (web `target.viaKeyboard`), so the focus can move on.
 */
sealed interface BeaverTarget {
    val id: String
    val viaKeyboard: Boolean

    /** A piece in the tray, by its number (= the number of its place). */
    data class Piece(val piece: Int, override val viaKeyboard: Boolean = false) : BeaverTarget {
        override val id: String get() = (if (viaKeyboard) KEY else "") + "$PIECE$piece"
    }

    /** A place in the frame, counted row by row from the top left. */
    data class Place(val place: Int, override val viaKeyboard: Boolean = false) : BeaverTarget {
        override val id: String get() = (if (viaKeyboard) KEY else "") + "$PLACE$place"
    }

    companion object {
        private const val PIECE = "piece:"
        private const val PLACE = "place:"
        private const val KEY = "key:"

        fun parse(id: String): BeaverTarget? {
            val keyboard = id.startsWith(KEY)
            val rest = id.removePrefix(KEY)
            return when {
                rest.startsWith(PIECE) -> rest.removePrefix(PIECE).toIntOrNull()?.let { Piece(it, keyboard) }
                rest.startsWith(PLACE) -> rest.removePrefix(PLACE).toIntOrNull()?.let { Place(it, keyboard) }
                else -> null
            }
        }
    }
}
