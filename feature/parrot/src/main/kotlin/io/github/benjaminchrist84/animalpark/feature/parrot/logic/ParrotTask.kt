package io.github.benjaminchrist84.animalpark.feature.parrot.logic

import io.github.benjaminchrist84.animalpark.core.domain.QuizTask
import io.github.benjaminchrist84.animalpark.core.model.Language

/** The two kinds of parrot tasks. */
enum class ParrotTaskKind {
    /** The parrot says a word in the practice language; the child taps its picture. */
    LISTEN,

    /** A picture and its word in the child's language; the child picks the written word in the practice language. */
    REVERSE,
}

/** The prompt of a parrot task; [key] is the web's string key. */
enum class ParrotPrompt(val key: String) {
    LISTEN("parrot.task.listen"),
    READ("parrot.task.read"),
    PICTURE_TO_WORD("parrot.task.pictureToWord"),
}

/** How the answer buttons look: a big picture or a written word. */
enum class ParrotOptionStyle { PICTURE, WORD }

/** A text to read aloud with a voice of its own [language] (the web's `{ text, language }` parts). */
data class SpokenPart(val text: String, val language: Language)

/**
 * What the parrot says after an answer (the web task's `feedback`): praise when right; when wrong, "That
 * was [meaning]. In Swedish you say:" followed by [word], read in the practice language.
 */
data class ParrotFeedback(val meaning: String, val word: SpokenPart)

/**
 * One task of the parrot's game (web `src/minigames/parrot/tasks.js`).
 *
 * @property word The word in the child's own language in the prompt (reverse tasks), else `null`.
 * @property spoken Parts read after the prompt, each in its own language (the practice word, twice), or
 *   `null` for tasks that read only the prompt.
 * @property listen Whether the stage shows the big speaker that repeats the word.
 * @property text The written word in the practice language on the stage, or `null`.
 * @property picture A single big emoji on the stage (reverse tasks), or `null`.
 * @property showNoVoiceNote Whether the hint for parents (no voice for the practice language) is shown.
 * @property options The answer values: words in the practice language.
 * @property optionLabels What each button shows: the emoji for pictures, otherwise the word.
 */
data class ParrotTask(
    val kind: ParrotTaskKind,
    val prompt: ParrotPrompt,
    val word: String? = null,
    val spoken: List<SpokenPart>? = null,
    val listen: Boolean = false,
    val text: String? = null,
    val picture: String? = null,
    val showNoVoiceNote: Boolean = false,
    val options: List<String>,
    val optionLabels: List<String> = options,
    val optionStyle: ParrotOptionStyle,
    override val answer: String,
    val feedback: ParrotFeedback,
) : QuizTask {
    override val promptKey: String get() = prompt.key
    override val params: List<Any> get() = listOfNotNull(word)
}
