package io.github.benjaminchrist84.animalpark.core.model

/** The figure a profile controls on the island. Animal avatars are always animal children. */
enum class Avatar(val id: String) {
    GIRL("girl"),
    BOY("boy"),
    CAT("cat"),
    FOX("fox"),
    ;

    companion object {
        fun fromId(id: String): Avatar? = entries.firstOrNull { it.id == id }
    }
}
