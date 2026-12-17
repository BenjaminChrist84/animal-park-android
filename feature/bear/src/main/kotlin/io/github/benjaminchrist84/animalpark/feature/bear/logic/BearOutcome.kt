package io.github.benjaminchrist84.animalpark.feature.bear.logic

import io.github.benjaminchrist84.animalpark.core.model.RoundResult

/** How a game ended, seen from the child. */
enum class BearOutcome {
    WIN,
    LOSE,
    DRAW,
    ;

    /** What the game reports (web: `bearGame.js` `end`): a win completes it and gives a star, a draw keeps the step. */
    fun roundResult(): RoundResult = RoundResult(
        completed = this == WIN,
        mistakes = if (this == WIN) 0 else 1,
        total = 1,
        keepStep = this == DRAW,
    )
}
