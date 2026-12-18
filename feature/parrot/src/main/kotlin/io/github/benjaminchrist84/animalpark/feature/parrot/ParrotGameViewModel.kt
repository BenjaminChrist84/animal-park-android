package io.github.benjaminchrist84.animalpark.feature.parrot

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.benjaminchrist84.animalpark.core.data.ProfileRepository
import io.github.benjaminchrist84.animalpark.core.data.ProgressRepository
import io.github.benjaminchrist84.animalpark.core.domain.Reward
import io.github.benjaminchrist84.animalpark.core.domain.Round
import io.github.benjaminchrist84.animalpark.core.domain.applyRoundResult
import io.github.benjaminchrist84.animalpark.core.domain.tasksPerRound
import io.github.benjaminchrist84.animalpark.core.i18n.LocalizedStrings
import io.github.benjaminchrist84.animalpark.core.i18n.medalNameRes
import io.github.benjaminchrist84.animalpark.core.input.Command
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.Language
import io.github.benjaminchrist84.animalpark.core.model.Profile
import io.github.benjaminchrist84.animalpark.core.sound.SoundEffect
import io.github.benjaminchrist84.animalpark.core.sound.SoundEffects
import io.github.benjaminchrist84.animalpark.core.speech.Speech
import io.github.benjaminchrist84.animalpark.core.speech.SpeechPart
import io.github.benjaminchrist84.animalpark.core.speech.awaitAfterSpeech
import io.github.benjaminchrist84.animalpark.core.ui.AnswerTargets
import io.github.benjaminchrist84.animalpark.core.ui.messageRes
import io.github.benjaminchrist84.animalpark.core.ui.resultSpeech
import io.github.benjaminchrist84.animalpark.feature.parrot.logic.ParrotPrompt
import io.github.benjaminchrist84.animalpark.feature.parrot.logic.ParrotSteps
import io.github.benjaminchrist84.animalpark.feature.parrot.logic.ParrotTask
import io.github.benjaminchrist84.animalpark.feature.parrot.logic.ParrotTaskGenerator
import io.github.benjaminchrist84.animalpark.feature.parrot.logic.SpokenPart
import io.github.benjaminchrist84.animalpark.feature.parrot.logic.practiceLanguageOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.random.Random
import io.github.benjaminchrist84.animalpark.core.i18n.R as I18nR

/** Feedback after an answer; taps are ignored while it is shown. */
data class ParrotAnswerFeedback(val correct: Boolean, val text: String, val chosen: Int? = null)

sealed interface ParrotUiState {
    data object Loading : ParrotUiState

    data class Playing(
        val current: Int,
        val total: Int,
        val task: ParrotTask,
        val promptText: String,
        val feedback: ParrotAnswerFeedback? = null,
    ) : ParrotUiState

    data class Finished(val message: String, val stars: Int, val medalEarned: Boolean, val newStand: Animal? = null) : ParrotUiState
}

/**
 * The parrot's words-in-the-practice-language quiz (web `quizGame.js` with `parrot/parrotGame.js`) on top of
 * the shared [Round] and [applyRoundResult]. Whether the device has a voice for the practice language is
 * asked for every task, because the speech engine may get ready a moment after the game starts.
 */
class ParrotGameViewModel(
    private val profiles: ProfileRepository,
    private val progress: ProgressRepository,
    private val speech: Speech,
    private val sound: SoundEffects,
    private val strings: LocalizedStrings,
    private val random: Random,
) : ViewModel() {
    private val _state = MutableStateFlow<ParrotUiState>(ParrotUiState.Loading)
    val state: StateFlow<ParrotUiState> = _state.asStateFlow()

    private lateinit var profile: Profile
    private var round: Round<ParrotTask>? = null

    init {
        startRound()
    }

    fun startRound() {
        viewModelScope.launch {
            profile = profiles.activeProfile.filterNotNull().first()
            val age = profiles.ageOf(profile)
            val step = progress.step(profile.id, ParrotSteps.animal) ?: ParrotSteps.startStepForAge(age)
            val language = profile.language
            val practice = practiceLanguageOf(language)
            awaitVoice(practice)
            val generator = ParrotTaskGenerator(random)
            round = Round(tasksPerRound(age)) { generator.generate(step, language, age, speech.hasVoice(practice)) }
            showCurrent()
        }
    }

    /** Handles generic commands: an answer option ([AnswerTargets]); quitting is handled by the screen. */
    fun onCommand(command: Command) {
        val index = AnswerTargets.indexOf(command) ?: return
        val playing = _state.value as? ParrotUiState.Playing ?: return
        if (playing.feedback != null) return
        val value = playing.task.options.getOrNull(index) ?: return
        answer(playing, index, value)
    }

    /** The "hear again" button and the big speaker: the prompt and the word once more. */
    fun hearAgain() {
        val playing = _state.value as? ParrotUiState.Playing ?: return
        speakTask(playing)
    }

    fun quit() = speech.stop()

    /**
     * The speech engine starts lazily and knows its voices only once it is ready. Like the web, which waits
     * briefly for the browser's voices, wait up to [MAX_VOICE_WAIT_MS] for a voice before the first task, so a
     * slow engine does not show the hint for parents for no reason.
     */
    private suspend fun awaitVoice(language: Language) {
        var waited = 0L
        while (!speech.hasVoice(language) && waited < MAX_VOICE_WAIT_MS) {
            delay(VOICE_POLL_MS)
            waited += VOICE_POLL_MS
        }
    }

    // A task may bring `spoken`: parts read after the prompt, each in its own language.
    private fun speakTask(playing: ParrotUiState.Playing) {
        val spoken = playing.task.spoken.orEmpty()
        if (spoken.isEmpty()) {
            speech.speak(playing.promptText, profile.language)
        } else {
            speech.speakAll(listOf(SpeechPart(playing.promptText, profile.language)) + spoken.map { it.toSpeech() })
        }
    }

    private fun answer(playing: ParrotUiState.Playing, index: Int, value: String) {
        val round = round ?: return
        val correct = round.answer(value)
        sound.play(if (correct) SoundEffect.CORRECT else SoundEffect.WRONG)
        val language = profile.language
        val feedback = playing.task.feedback
        if (correct) {
            val text = strings.get(language, R.string.parrot_correct)
            _state.value = playing.copy(feedback = ParrotAnswerFeedback(true, text, index))
            speech.speak(text, language)
        } else {
            // The lead in the child's language, then the right word in the practice language.
            val lead = strings.get(language, R.string.parrot_wrong, feedback.meaning)
            _state.value = playing.copy(feedback = ParrotAnswerFeedback(false, "$lead ${feedback.word.text}", index))
            speech.speakAll(listOf(SpeechPart(lead, language), feedback.word.toSpeech()))
        }
        viewModelScope.launch {
            speech.awaitAfterSpeech(if (correct) CORRECT_DELAY_MS else WRONG_WORD_DELAY_MS)
            if (round.next()) showCurrent() else finish(round)
        }
    }

    private fun showCurrent() {
        val round = round ?: return
        val task = round.current
        val playing = ParrotUiState.Playing(round.number, round.total, task, promptText(task))
        _state.value = playing
        speakTask(playing)
    }

    private suspend fun finish(round: Round<ParrotTask>) {
        val age = profiles.ageOf(profile)
        val outcome = applyRoundResult(progress, profile.id, profile.avatar, age, ParrotSteps, round.result())
        val language = profile.language
        val base = strings.get(language, outcome.encouragement.messageRes, profile.name)
        val message = if (outcome.medalEarned) {
            base + " " + strings.get(language, I18nR.string.result_medal, strings.get(language, ParrotSteps.animal.medalNameRes))
        } else {
            base
        }
        when (outcome.reward) {
            Reward.MEDAL -> sound.play(SoundEffect.MEDAL)
            Reward.STAR -> sound.play(SoundEffect.STAR)
            Reward.NONE -> Unit
        }
        _state.value = ParrotUiState.Finished(message, outcome.stars, outcome.medalEarned, outcome.standOpened)
        speech.speak(strings.resultSpeech(language, message, outcome.standOpened), language)
    }

    private fun promptText(task: ParrotTask): String {
        val language = profile.language
        return when (task.prompt) {
            ParrotPrompt.LISTEN -> strings.get(language, R.string.parrot_task_listen)
            ParrotPrompt.READ -> strings.get(language, R.string.parrot_task_read)
            ParrotPrompt.PICTURE_TO_WORD -> strings.get(language, R.string.parrot_task_picture_to_word, task.word!!)
        }
    }

    private fun SpokenPart.toSpeech() = SpeechPart(text, language)

    override fun onCleared() {
        speech.stop()
    }

    private companion object {
        const val CORRECT_DELAY_MS = 900L

        // A wrong answer followed by a word in another language takes longer to read (web PAUSE_AFTER_WRONG_WORD_MS).
        const val WRONG_WORD_DELAY_MS = 3_200L
        const val VOICE_POLL_MS = 100L
        const val MAX_VOICE_WAIT_MS = 1_500L
    }
}
