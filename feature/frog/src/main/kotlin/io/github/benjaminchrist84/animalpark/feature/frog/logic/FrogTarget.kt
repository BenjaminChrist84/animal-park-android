package io.github.benjaminchrist84.animalpark.feature.frog.logic

/** What a `Select` command chooses in the frog's game (web `target.kind`); [id] is the command's target. */
sealed interface FrogTarget {
    val id: String

    /** A little frog, by its number from the left (0 = lowest tone). */
    data class Frog(val frog: Int) : FrogTarget {
        override val id: String get() = "$FROG$frog"
    }

    /** "Listen again": the big frog plays the same tones again, without a mistake. */
    data object Listen : FrogTarget {
        override val id: String = "listen"
    }

    companion object {
        private const val FROG = "frog:"

        fun parse(id: String): FrogTarget? = when {
            id == Listen.id -> Listen
            id.startsWith(FROG) -> id.removePrefix(FROG).toIntOrNull()?.let(::Frog)
            else -> null
        }
    }
}
