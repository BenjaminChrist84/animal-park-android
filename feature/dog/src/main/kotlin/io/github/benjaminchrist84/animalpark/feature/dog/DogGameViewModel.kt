package io.github.benjaminchrist84.animalpark.feature.dog

import androidx.compose.runtime.Immutable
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
import io.github.benjaminchrist84.animalpark.core.model.Profile
import io.github.benjaminchrist84.animalpark.core.sound.SoundEffect
import io.github.benjaminchrist84.animalpark.core.sound.SoundEffects
import io.github.benjaminchrist84.animalpark.core.speech.Speech
import io.github.benjaminchrist84.animalpark.core.speech.awaitAfterSpeech
import io.github.benjaminchrist84.animalpark.core.ui.AnswerTargets
import io.github.benjaminchrist84.animalpark.core.ui.messageRes
import io.github.benjaminchrist84.animalpark.core.ui.resultSpeech
import io.github.benjaminchrist84.animalpark.feature.dog.logic.DogSteps
import io.github.benjaminchrist84.animalpark.feature.dog.logic.DogTask
import io.github.benjaminchrist84.animalpark.feature.dog.logic.DogTaskGenerator
import io.github.benjaminchrist84.animalpark.feature.dog.logic.Feeling
import io.github.benjaminchrist84.animalpark.feature.dog.logic.SITUATIONS
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.random.Random
import io.github.benjaminchrist84.animalpark.core.i18n.R as I18nR

/** Feedback after an answer; taps are ignored while it is shown. [chosen] is the tapped option. */
data class DogAnswerFeedback(val correct: Boolean, val text: String, val chosen: Int)

/**
 * All texts the screen may show in the profile's language: every prompt and every feeling's name. The screen
 * reserves room for the longest, so nothing moves from task to task.
 */
@Immutable
data class DogLayoutTexts(val prompts: List<String>, val feelingNames: Map<Feeling, String>)

sealed interface DogUiState {
    data object Loading : DogUiState

    data class Playing(
        val current: Int,
        val total: Int,
        val task: DogTask,
        val promptText: String,
        val texts: DogLayoutTexts,
        val feedback: DogAnswerFeedback? = null,
    ) : DogUiState

    data class Finished(val message: String, val stars: Int, val medalEarned: Boolean, val newStand: Animal? = null) : DogUiState
}

/**
 * The dog's feelings quiz (web `quizGame.js` with `dog/dogGame.js`) on top of the shared [Round] and
 * [applyRoundResult]. After an answer the next task (or the result) waits until the voice has finished the
 * feedback ([awaitAfterSpeech], web `afterSpeech.js`).
 */
class DogGameViewModel(
    private val profiles: ProfileRepository,
    private val progress: ProgressRepository,
    private val speech: Speech,
    private val sound: SoundEffects,
    private val strings: LocalizedStrings,
    private val random: Random,
) : ViewModel() {
    private val _state = MutableStateFlow<DogUiState>(DogUiState.Loading)
    val state: StateFlow<DogUiState> = _state.asStateFlow()

    private lateinit var profile: Profile
    private lateinit var texts: DogLayoutTexts
    private var round: Round<DogTask>? = null
    private var timer: Job? = null

    init {
        startRound()
    }

    fun startRound() {
        timer?.cancel()
        viewModelScope.launch {
            profile = profiles.activeProfile.filterNotNull().first()
            val age = profiles.ageOf(profile)
            val step = progress.step(profile.id, DogSteps.animal) ?: DogSteps.startStepForAge(age)
            texts = layoutTexts()
            val generator = DogTaskGenerator(random)
            round = Round(tasksPerRound(age)) { generator.generate(step) }
            showCurrent()
        }
    }

    /** Handles generic commands: an answer option ([AnswerTargets]); quitting is handled by the screen. */
    fun onCommand(command: Command) {
        val index = AnswerTargets.indexOf(command) ?: return
        val playing = _state.value as? DogUiState.Playing ?: return
        if (playing.feedback != null) return
        val value = playing.task.options.getOrNull(index) ?: return
        answer(playing, index, value)
    }

    /** The "hear again" button: the prompt once more. */
    fun hearAgain() {
        val playing = _state.value as? DogUiState.Playing ?: return
        speech.speak(playing.promptText, profile.language)
    }

    fun quit() {
        timer?.cancel()
        speech.stop()
    }

    private fun answer(playing: DogUiState.Playing, index: Int, value: Feeling) {
        val round = round ?: return
        val task = playing.task
        val correct = round.answer(value)
        sound.play(if (correct) SoundEffect.CORRECT else SoundEffect.WRONG)
        val language = profile.language
        // The words after an answer always name the right feeling.
        val feeling = strings.get(language, task.answer.nameRes)
        val about = task.feedbackAbout
        val text = strings.get(language, if (correct) about.correctRes else about.wrongRes, feeling)
        _state.value = playing.copy(feedback = DogAnswerFeedback(correct, text, index))
        speech.speak(text, language)
        timer = viewModelScope.launch {
            speech.awaitAfterSpeech(if (correct) CORRECT_DELAY_MS else WRONG_DELAY_MS)
            if (round.next()) showCurrent() else finish(round)
        }
    }

    private fun showCurrent() {
        val round = round ?: return
        val task = round.current
        val promptText = strings.get(profile.language, task.promptRes)
        _state.value = DogUiState.Playing(round.number, round.total, task, promptText, texts)
        speech.speak(promptText, profile.language)
    }

    private suspend fun finish(round: Round<DogTask>) {
        val age = profiles.ageOf(profile)
        val outcome = applyRoundResult(progress, profile.id, profile.avatar, age, DogSteps, round.result())
        val language = profile.language
        val base = strings.get(language, outcome.encouragement.messageRes, profile.name)
        val message = if (outcome.medalEarned) {
            base + " " + strings.get(language, I18nR.string.result_medal, strings.get(language, DogSteps.animal.medalNameRes))
        } else {
            base
        }
        when (outcome.reward) {
            Reward.MEDAL -> sound.play(SoundEffect.MEDAL)
            Reward.STAR -> sound.play(SoundEffect.STAR)
            Reward.NONE -> Unit
        }
        _state.value = DogUiState.Finished(message, outcome.stars, outcome.medalEarned, outcome.standOpened)
        speech.speak(strings.resultSpeech(language, message, outcome.standOpened), language)
    }

    private fun layoutTexts(): DogLayoutTexts {
        val language = profile.language
        val prompts = listOf(strings.get(language, R.string.dog_task_face)) + SITUATIONS.map { strings.get(language, it.textRes) }
        return DogLayoutTexts(prompts, Feeling.entries.associateWith { strings.get(language, it.nameRes) })
    }

    override fun onCleared() {
        speech.stop()
    }

    private companion object {
        // web PAUSE_AFTER_CORRECT_MS / PAUSE_AFTER_WRONG_MS
        const val CORRECT_DELAY_MS = 900L
        const val WRONG_DELAY_MS = 2_000L
    }
}
