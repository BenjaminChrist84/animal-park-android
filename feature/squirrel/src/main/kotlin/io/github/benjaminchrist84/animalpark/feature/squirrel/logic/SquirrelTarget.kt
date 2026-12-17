package io.github.benjaminchrist84.animalpark.feature.squirrel.logic

/** What a `Select` command chooses in the squirrel's game (web `target.kind`); [id] is the command's target. */
sealed interface SquirrelTarget {
    val id: String

    /** A thing to pick up (sort and order), by its id in the task. */
    data class Thing(val thing: Int) : SquirrelTarget {
        override val id: String get() = "$THING$thing"
    }

    /** A basket to put the picked-up thing into (sort). */
    data class Basket(val group: SquirrelGroup) : SquirrelTarget {
        override val id: String get() = "$BASKET${group.id}"
    }

    /** A place in the row (order), 0 on the left. */
    data class Place(val place: Int) : SquirrelTarget {
        override val id: String get() = "$PLACE$place"
    }

    /** A picture to choose in "What does not belong?". */
    data class Picture(val picture: String) : SquirrelTarget {
        override val id: String get() = "$PICTURE$picture"
    }

    companion object {
        private const val THING = "thing:"
        private const val BASKET = "basket:"
        private const val PLACE = "place:"
        private const val PICTURE = "picture:"

        fun parse(id: String): SquirrelTarget? = when {
            id.startsWith(THING) -> id.removePrefix(THING).toIntOrNull()?.let(::Thing)
            id.startsWith(BASKET) -> SquirrelGroup.byId(id.removePrefix(BASKET))?.let(::Basket)
            id.startsWith(PLACE) -> id.removePrefix(PLACE).toIntOrNull()?.let(::Place)
            id.startsWith(PICTURE) -> Picture(id.removePrefix(PICTURE))
            else -> null
        }
    }
}
