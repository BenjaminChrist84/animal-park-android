package io.github.benjaminchrist84.animalpark.feature.penguin

import io.github.benjaminchrist84.animalpark.feature.penguin.logic.Arrow

/** What a [Command.Select][io.github.benjaminchrist84.animalpark.core.input.Command.Select] of the penguin's game chooses. */
sealed interface PenguinTarget {
    val id: String

    /** A thing of a "Where is …?" scene. */
    data class Item(val item: Int) : PenguinTarget {
        override val id: String get() = "$ITEM$item"
    }

    /** An arrow card to add to the row. */
    data class Card(val arrow: Arrow) : PenguinTarget {
        override val id: String get() = "$ARROW${arrow.id}"
    }

    /** Take back the last arrow card (the ⌫ button). */
    data object Undo : PenguinTarget {
        override val id: String = "undo"
    }

    /** Let the penguin walk the cards. */
    data object Go : PenguinTarget {
        override val id: String = "go"
    }

    companion object {
        private const val ITEM = "item:"
        private const val ARROW = "arrow:"

        fun parse(id: String): PenguinTarget? = when {
            id.startsWith(ITEM) -> id.removePrefix(ITEM).toIntOrNull()?.let(::Item)
            id.startsWith(ARROW) -> Arrow.of(id.removePrefix(ARROW))?.let(::Card)
            id == Undo.id -> Undo
            id == Go.id -> Go
            else -> null
        }
    }
}
