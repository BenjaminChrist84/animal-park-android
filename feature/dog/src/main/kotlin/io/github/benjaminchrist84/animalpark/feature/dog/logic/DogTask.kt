package io.github.benjaminchrist84.animalpark.feature.dog.logic

import io.github.benjaminchrist84.animalpark.core.domain.QuizTask

/** The two kinds of tasks of the dog, mixed within a round (web `kind`). */
enum class DogTaskKind {
    /** The dog shows a feeling; the child taps the matching face. */
    FACE,

    /** A short sentence is read aloud; the child taps how one feels then. */
    SITUATION,
}

/**
 * One task of the dog (web `dog/tasks.js`).
 *
 * @property feeling The feeling the dog shows (face tasks only).
 * @property subtle Whether the dog shows its feeling only a little (face tasks only).
 * @property situation The situation told (situation tasks only).
 * @property options The answer faces, always in the order of [Feeling.entries], so each face keeps its place.
 */
data class DogTask(
    val kind: DogTaskKind,
    val feeling: Feeling?,
    val subtle: Boolean,
    val situation: Situation?,
    val options: List<Feeling>,
    override val answer: Feeling,
) : QuizTask {
    override val promptKey: String
        get() = if (kind == DogTaskKind.FACE) FACE_PROMPT_KEY else "dog.situation.${situation!!.id}"
    override val params: List<Any> get() = emptyList()

    /**
     * What the words after an answer speak of (web `withTexts`): the dog after a face, "one" after a situation.
     * They always name the right feeling.
     */
    val feedbackAbout: DogFeedbackAbout
        get() = if (kind == DogTaskKind.FACE) DogFeedbackAbout.DOG else DogFeedbackAbout.SITUATION

    companion object {
        const val FACE_PROMPT_KEY = "dog.task.face"
    }
}

/** The texts after an answer: `dog.correct.<about>` / `dog.wrong.<about>` with the right feeling's name. */
enum class DogFeedbackAbout(val correctKey: String, val wrongKey: String) {
    DOG("dog.correct.dog", "dog.wrong.dog"),
    SITUATION("dog.correct.situation", "dog.wrong.situation"),
}
