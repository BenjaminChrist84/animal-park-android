package io.github.benjaminchrist84.animalpark.feature.elephant.logic

/** What a `Select` command chooses in the elephant's game (web `target.kind`); [id] is the command's target. */
sealed interface ElephantTarget {
    val id: String

    /** A memory card, by its card id. */
    data class Card(val card: Int) : ElephantTarget {
        override val id: String get() = "$CARD$card"
    }

    /** "Ready!": cover the pictures before the time is up. */
    data object Ready : ElephantTarget {
        override val id: String = "ready"
    }

    /** A picture to choose in "What is missing?". */
    data class Option(val picture: String) : ElephantTarget {
        override val id: String get() = "$OPTION$picture"
    }

    companion object {
        private const val CARD = "card:"
        private const val OPTION = "option:"

        fun parse(id: String): ElephantTarget? = when {
            id == Ready.id -> Ready
            id.startsWith(CARD) -> id.removePrefix(CARD).toIntOrNull()?.let(::Card)
            id.startsWith(OPTION) -> Option(id.removePrefix(OPTION))
            else -> null
        }
    }
}
