package io.github.benjaminchrist84.animalpark.feature.fox.logic

import io.github.benjaminchrist84.animalpark.core.domain.QuizTask

/** The kind of prompt of a fox task; [key] is the string key from docs/spec/strings.md. */
enum class FoxPrompt(val key: String) {
    COUNT("fox.task.count"),
    PLUS("fox.task.plus"),
    MINUS("fox.task.minus"),
    TIMES("fox.task.times"),
    DIVIDE("fox.task.divide"),
}

/**
 * One maths task of the fox.
 *
 * @property a First operand (`null` for counting).
 * @property b Second operand (`null` for counting).
 * @property picture Group sizes to draw as emojis: one group for counting, two for steps 3–4, else empty.
 * @property emoji The picture emoji of this task.
 * @property options Distinct answer options, shuffled, containing [answer].
 */
data class FoxTask(
    val prompt: FoxPrompt,
    val a: Int?,
    val b: Int?,
    override val answer: Int,
    val picture: List<Int>,
    val emoji: String,
    val options: List<Int>,
) : QuizTask {
    override val promptKey: String get() = prompt.key
    override val params: List<Any> get() = listOfNotNull(a, b)
}
