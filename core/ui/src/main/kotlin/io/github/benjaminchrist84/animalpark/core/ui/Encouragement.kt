package io.github.benjaminchrist84.animalpark.core.ui

import androidx.annotation.StringRes
import io.github.benjaminchrist84.animalpark.core.domain.Encouragement
import io.github.benjaminchrist84.animalpark.core.i18n.R

/** The result message; [Encouragement.PERFECT] takes the child's name as format argument. */
@get:StringRes
val Encouragement.messageRes: Int
    get() = when (this) {
        Encouragement.PERFECT -> R.string.result_perfect
        Encouragement.ALMOST -> R.string.result_almost
        Encouragement.GOOD -> R.string.result_good
        Encouragement.KEEP_GOING -> R.string.result_keepGoing
    }
