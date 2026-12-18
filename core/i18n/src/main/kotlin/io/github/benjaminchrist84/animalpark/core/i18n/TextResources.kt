package io.github.benjaminchrist84.animalpark.core.i18n

import androidx.annotation.StringRes
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.Avatar
import io.github.benjaminchrist84.animalpark.core.model.Language

/** Name of the animal, e.g. for stand signs. */
@get:StringRes
val Animal.nameRes: Int
    get() = when (this) {
        Animal.FOX -> R.string.animal_fox
        Animal.OWL -> R.string.animal_owl
        Animal.OCTOPUS -> R.string.animal_octopus
        Animal.BEAR -> R.string.animal_bear
        Animal.CHAMELEON -> R.string.animal_chameleon
        Animal.BEE -> R.string.animal_bee
        Animal.ROOSTER -> R.string.animal_rooster
        Animal.RABBIT -> R.string.animal_rabbit
        Animal.ELEPHANT -> R.string.animal_elephant
        Animal.FROG -> R.string.animal_frog
        Animal.PARROT -> R.string.animal_parrot
        Animal.SQUIRREL -> R.string.animal_squirrel
        Animal.BEAVER -> R.string.animal_beaver
        Animal.PENGUIN -> R.string.animal_penguin
        Animal.DOG -> R.string.animal_dog
    }

/** The animal with its definite article, e.g. "der Fuchs" (challenge mode: "Ein neuer Stand ist offen: der Fuchs!"). */
@get:StringRes
val Animal.definiteRes: Int
    get() = when (this) {
        Animal.FOX -> R.string.animal_definite_fox
        Animal.OWL -> R.string.animal_definite_owl
        Animal.OCTOPUS -> R.string.animal_definite_octopus
        Animal.BEAR -> R.string.animal_definite_bear
        Animal.CHAMELEON -> R.string.animal_definite_chameleon
        Animal.BEE -> R.string.animal_definite_bee
        Animal.ROOSTER -> R.string.animal_definite_rooster
        Animal.RABBIT -> R.string.animal_definite_rabbit
        Animal.ELEPHANT -> R.string.animal_definite_elephant
        Animal.FROG -> R.string.animal_definite_frog
        Animal.PARROT -> R.string.animal_definite_parrot
        Animal.SQUIRREL -> R.string.animal_definite_squirrel
        Animal.BEAVER -> R.string.animal_definite_beaver
        Animal.PENGUIN -> R.string.animal_definite_penguin
        Animal.DOG -> R.string.animal_definite_dog
    }

/** Name of the animal's medal, e.g. "Fuchs-Medaille". */
@get:StringRes
val Animal.medalNameRes: Int
    get() = when (this) {
        Animal.FOX -> R.string.medal_fox
        Animal.OWL -> R.string.medal_owl
        Animal.OCTOPUS -> R.string.medal_octopus
        Animal.BEAR -> R.string.medal_bear
        Animal.CHAMELEON -> R.string.medal_chameleon
        Animal.BEE -> R.string.medal_bee
        Animal.ROOSTER -> R.string.medal_rooster
        Animal.RABBIT -> R.string.medal_rabbit
        Animal.ELEPHANT -> R.string.medal_elephant
        Animal.FROG -> R.string.medal_frog
        Animal.PARROT -> R.string.medal_parrot
        Animal.SQUIRREL -> R.string.medal_squirrel
        Animal.BEAVER -> R.string.medal_beaver
        Animal.PENGUIN -> R.string.medal_penguin
        Animal.DOG -> R.string.medal_dog
    }

/** The stand greeting of an animal with a mini-game (takes the child's name), or `null` ("coming soon"). */
@get:StringRes
val Animal.greetingRes: Int?
    get() = when (this) {
        Animal.FOX -> R.string.stand_fox_greeting
        Animal.ELEPHANT -> R.string.stand_elephant_greeting
        Animal.FROG -> R.string.stand_frog_greeting
        Animal.PARROT -> R.string.stand_parrot_greeting
        Animal.SQUIRREL -> R.string.stand_squirrel_greeting
        Animal.BEAVER -> R.string.stand_beaver_greeting
        Animal.PENGUIN -> R.string.stand_penguin_greeting
        Animal.DOG -> R.string.stand_dog_greeting
        Animal.OCTOPUS -> R.string.stand_octopus_greeting
        Animal.OWL -> R.string.stand_owl_greeting
        Animal.BEAR -> R.string.stand_bear_greeting
        Animal.CHAMELEON -> R.string.stand_chameleon_greeting
        Animal.BEE -> R.string.stand_bee_greeting
        Animal.ROOSTER -> R.string.stand_rooster_greeting
        Animal.RABBIT -> R.string.stand_rabbit_greeting
    }

@get:StringRes
val Avatar.labelRes: Int
    get() = when (this) {
        Avatar.GIRL -> R.string.avatar_girl
        Avatar.BOY -> R.string.avatar_boy
        Avatar.CAT -> R.string.avatar_cat
        Avatar.FOX -> R.string.avatar_fox
    }

/** "Mit der Katze fängst du bei 0 Sternen an." (avatar chooser, web `avatars.startFresh.*`). */
@get:StringRes
val Avatar.startFreshRes: Int
    get() = when (this) {
        Avatar.GIRL -> R.string.avatars_startFresh_girl
        Avatar.BOY -> R.string.avatars_startFresh_boy
        Avatar.CAT -> R.string.avatars_startFresh_cat
        Avatar.FOX -> R.string.avatars_startFresh_fox
    }

/** "Deine Katze behält ihre Sterne" (avatar chooser, web `avatars.keeps.*`). */
@get:StringRes
val Avatar.keepsStarsRes: Int
    get() = when (this) {
        Avatar.GIRL -> R.string.avatars_keeps_girl
        Avatar.BOY -> R.string.avatars_keeps_boy
        Avatar.CAT -> R.string.avatars_keeps_cat
        Avatar.FOX -> R.string.avatars_keeps_fox
    }

/** The language's own name, e.g. "Svenska". */
@get:StringRes
val Language.nameRes: Int
    get() = when (this) {
        Language.DE -> R.string.language_de
        Language.SV -> R.string.language_sv
    }
