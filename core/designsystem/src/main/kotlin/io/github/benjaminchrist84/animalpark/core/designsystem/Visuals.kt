package io.github.benjaminchrist84.animalpark.core.designsystem

import androidx.compose.ui.graphics.Color
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.Avatar
import io.github.benjaminchrist84.animalpark.core.model.Language

/** The system emoji shown for an animal (signs, medals, placeholders). */
val Animal.emoji: String
    get() = when (this) {
        Animal.FOX -> "🦊"
        Animal.OWL -> "🦉"
        Animal.OCTOPUS -> "🐙"
        Animal.BEAR -> "🐻"
        Animal.CHAMELEON -> "🦎"
        Animal.BEE -> "🐝"
        Animal.ROOSTER -> "🐓"
        Animal.RABBIT -> "🐰"
        Animal.ELEPHANT -> "🐘"
        Animal.FROG -> "🐸"
        Animal.PARROT -> "🦜"
    }

/** The roof colour of the animal's stand (docs/spec/island.md). */
val Animal.color: Color
    get() = when (this) {
        Animal.BEAR -> Color(0xFFC0392B)
        Animal.OCTOPUS -> Color(0xFF8E5BD0)
        Animal.OWL -> Color(0xFF6B8E4E)
        Animal.RABBIT -> Color(0xFFF28C28)
        Animal.ROOSTER -> Color(0xFF3B82C4)
        Animal.BEE -> Color(0xFFF4B400)
        Animal.CHAMELEON -> Color(0xFFE85D9A)
        Animal.FOX -> Color(0xFFE8742A)
        Animal.ELEPHANT -> Color(0xFF7D8FA8)
        Animal.FROG -> Color(0xFF2E9E6A)
        Animal.PARROT -> Color(0xFFD63A3A)
    }

val Avatar.emoji: String
    get() = when (this) {
        Avatar.GIRL -> "👧"
        Avatar.BOY -> "👦"
        Avatar.CAT -> "🐱"
        Avatar.FOX -> "🦊"
    }

/** The flag that switches to this language. */
val Language.flag: String
    get() = when (this) {
        Language.DE -> "🇩🇪"
        Language.SV -> "🇸🇪"
    }
