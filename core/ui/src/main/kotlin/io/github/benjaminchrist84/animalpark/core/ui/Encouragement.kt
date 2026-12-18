package io.github.benjaminchrist84.animalpark.core.ui

import androidx.annotation.StringRes
import io.github.benjaminchrist84.animalpark.core.domain.Encouragement
import io.github.benjaminchrist84.animalpark.core.i18n.LocalizedStrings
import io.github.benjaminchrist84.animalpark.core.i18n.R
import io.github.benjaminchrist84.animalpark.core.i18n.definiteRes
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.Language

/** The result message; [Encouragement.PERFECT] takes the child's name as format argument. */
@get:StringRes
val Encouragement.messageRes: Int
    get() = when (this) {
        Encouragement.PERFECT -> R.string.result_perfect
        Encouragement.ALMOST -> R.string.result_almost
        Encouragement.GOOD -> R.string.result_good
        Encouragement.KEEP_GOING -> R.string.result_keepGoing
    }

/** "Ein neuer Stand ist offen: der Fuchs!" for the stand a star just opened in challenge mode. */
fun LocalizedStrings.newStandText(language: Language, animal: Animal): String =
    get(language, R.string.result_newStand, get(language, animal.definiteRes))

/**
 * What the result reads aloud: the [message] and, when the star opened a stand ([standOpened]), that it is open,
 * like the web's `finishRound` (`[message, medalText, newStandText].join(' ')`).
 */
fun LocalizedStrings.resultSpeech(language: Language, message: String, standOpened: Animal?): String =
    if (standOpened == null) message else message + " " + newStandText(language, standOpened)
