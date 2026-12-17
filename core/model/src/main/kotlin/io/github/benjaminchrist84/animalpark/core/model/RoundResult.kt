package io.github.benjaminchrist84.animalpark.core.model

/**
 * What a mini-game reports at the end of a round.
 *
 * @property completed What "completed" means is up to the mini-game (a quiz: no mistakes).
 * @property mistakes Number of mistakes in the round.
 * @property total Number of tasks in the round (used for the encouragement message).
 * @property star Overrides whether a star is earned; `null` means "earned when completed".
 * @property stepChange Overrides the difficulty step change; `null` means the default rule.
 * @property keepStep Keep the step unchanged (ignored when [stepChange] is set).
 */
data class RoundResult(
    val completed: Boolean,
    val mistakes: Int,
    val total: Int,
    val star: Boolean? = null,
    val stepChange: Int? = null,
    val keepStep: Boolean = false,
)
