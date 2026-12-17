package io.github.benjaminchrist84.animalpark.feature.owl.logic

import io.github.benjaminchrist84.animalpark.core.domain.QuizTask

/** The kind of prompt of an owl task; [key] is the web's string key. */
enum class OwlPrompt(val key: String) {
    FIRST_LETTER_PICTURE("owl.task.firstLetterPicture"),
    FIRST_LETTER("owl.task.firstLetter"),
    WORD_TO_PICTURE("owl.task.wordToPicture"),
    PICTURE_TO_WORD("owl.task.pictureToWord"),
    MISSING_LETTER("owl.task.missingLetter"),
    SPELL("owl.task.spell"),
}

/** How the answer buttons look: a big picture, a letter block or a written word. */
enum class OwlOptionStyle { PICTURE, LETTER, WORD }

/**
 * One task of the owl's letters-and-words game.
 *
 * @property letter The letter in the prompt (step 1), else `null`.
 * @property word The word in the prompt (steps 2, 5–8), else `null`. Steps 3 and 4 name no word.
 * @property picture A single big emoji on the stage, or `null`.
 * @property text A written word, letter or gap word such as `H_nd` (`_` is the gap), or `null`.
 * @property options The answer values. For spelling these are the letter tiles; a tile is answered by its index.
 * @property optionLabels What each button shows: the emoji for pictures, otherwise the option itself.
 * @property answer The right option; for spelling the whole word.
 */
data class OwlTask(
    val prompt: OwlPrompt,
    val letter: String? = null,
    val word: String? = null,
    val picture: String? = null,
    val text: String? = null,
    val options: List<String>,
    val optionLabels: List<String> = options,
    val optionStyle: OwlOptionStyle,
    override val answer: String,
) : QuizTask {
    override val promptKey: String get() = prompt.key
    override val params: List<Any> get() = listOfNotNull(letter, word)

    /** The child taps the letters in order; a wrong letter is the task's one mistake, but the child goes on. */
    val isSpelling: Boolean get() = prompt == OwlPrompt.SPELL
}
