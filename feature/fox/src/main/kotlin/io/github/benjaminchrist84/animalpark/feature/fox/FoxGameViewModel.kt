package io.github.benjaminchrist84.animalpark.feature.fox

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.benjaminchrist84.animalpark.core.data.ProfileRepository
import io.github.benjaminchrist84.animalpark.core.data.ProgressRepository
import io.github.benjaminchrist84.animalpark.core.domain.Reward
import io.github.benjaminchrist84.animalpark.core.domain.Round
import io.github.benjaminchrist84.animalpark.core.domain.applyRoundResult
import io.github.benjaminchrist84.animalpark.core.domain.tasksPerRound
import io.github.benjaminchrist84.animalpark.core.i18n.LocalizedStrings
import io.github.benjaminchrist84.animalpark.core.i18n.R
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
import io.github.benjaminchrist84.animalpark.feature.fox.logic.FoxPrompt
import io.github.benjaminchrist84.animalpark.feature.fox.logic.FoxSteps
import io.github.benjaminchrist84.animalpark.feature.fox.logic.FoxTask
import io.github.benjaminchrist84.animalpark.feature.fox.logic.FoxTaskGenerator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.random.Random

/** Feedback after an answer; taps are ignored while it is shown. */
data class Feedback(val correct: Boolean, val text: String, val chosen: Int? = null)

sealed interface FoxUiState {
    data object Loading : FoxUiState

    data class Playing(
        val current: Int,
        val total: Int,
        val task: FoxTask,
        /** The formula, e.g. `3 + 4 = ?`; `null` for counting tasks. */
        val formula: String?,
        val promptText: String,
        val feedback: Feedback?,
    ) : FoxUiState

    data class Finished(val message: String, val stars: Int, val medalEarned: Boolean, val newStand: Animal? = null) : FoxUiState
}

/** The fox's maths quiz (docs/spec/fox.md) on top of the shared [Round] and [applyRoundResult]. */
class FoxGameViewModel(
    private val profiles: ProfileRepository,
    private val progress: ProgressRepository,
    private val speech: Speech,
    private val sound: SoundEffects,
    private val strings: LocalizedStrings,
    private val random: Random,
) : ViewModel() {
    private val _state = MutableStateFlow<FoxUiState>(FoxUiState.Loading)
    val state: StateFlow<FoxUiState> = _state.asStateFlow()

    private lateinit var profile: Profile
    private var round: Round<FoxTask>? = null

    init {
        startRound()
    }

    fun startRound() {
        viewModelScope.launch {
            profile = profiles.activeProfile.filterNotNull().first()
            val age = profiles.ageOf(profile)
            val step = progress.step(profile.id, FoxSteps.animal) ?: FoxSteps.startStepForAge(age)
            val generator = FoxTaskGenerator(random)
            round = Round(tasksPerRound(age)) { generator.generate(step) }
            showCurrent()
        }
    }

    /** Handles generic commands: an answer option ([AnswerTargets]); quitting is handled by the screen. */
    fun onCommand(command: Command) {
        val index = AnswerTargets.indexOf(command) ?: return
        val playing = _state.value as? FoxUiState.Playing ?: return
        if (playing.feedback != null) return
        val value = playing.task.options.getOrNull(index) ?: return
        answer(playing, index, value)
    }

    fun hearAgain() {
        val playing = _state.value as? FoxUiState.Playing ?: return
        speech.speak(playing.promptText, profile.language)
    }

    fun quit() = speech.stop()

    private fun answer(playing: FoxUiState.Playing, index: Int, value: Int) {
        val round = round ?: return
        val correct = round.answer(value)
        sound.play(if (correct) SoundEffect.CORRECT else SoundEffect.WRONG)
        val text = if (correct) {
            strings.get(profile.language, R.string.game_correct)
        } else {
            strings.get(profile.language, R.string.game_wrong, playing.task.answer.toString())
        }
        _state.value = playing.copy(feedback = Feedback(correct, text, chosen = index))
        speech.speak(text, profile.language)
        viewModelScope.launch {
            speech.awaitAfterSpeech(if (correct) CORRECT_DELAY_MS else WRONG_DELAY_MS)
            if (round.next()) showCurrent() else finish(round)
        }
    }

    private fun showCurrent() {
        val round = round ?: return
        val task = round.current
        val promptText = promptText(task)
        _state.value = FoxUiState.Playing(round.number, round.total, task, formula(task), promptText, feedback = null)
        speech.speak(promptText, profile.language)
    }

    private suspend fun finish(round: Round<FoxTask>) {
        val age = profiles.ageOf(profile)
        val outcome = applyRoundResult(progress, profile.id, profile.avatar, age, FoxSteps, round.result())
        val language = profile.language
        val base = strings.get(language, outcome.encouragement.messageRes, profile.name)
        val message = if (outcome.medalEarned) {
            base + " " + strings.get(language, R.string.result_medal, strings.get(language, FoxSteps.animal.medalNameRes))
        } else {
            base
        }
        when (outcome.reward) {
            Reward.MEDAL -> sound.play(SoundEffect.MEDAL)
            Reward.STAR -> sound.play(SoundEffect.STAR)
            Reward.NONE -> Unit
        }
        _state.value = FoxUiState.Finished(message, outcome.stars, outcome.medalEarned, outcome.standOpened)
        speech.speak(strings.resultSpeech(language, message, outcome.standOpened), language)
    }

    private fun promptText(task: FoxTask): String {
        val language = profile.language
        return when (task.prompt) {
            FoxPrompt.COUNT -> strings.get(language, R.string.fox_task_count)
            FoxPrompt.PLUS -> strings.get(language, R.string.fox_task_plus, task.a!!, task.b!!)
            FoxPrompt.MINUS -> strings.get(language, R.string.fox_task_minus, task.a!!, task.b!!)
            FoxPrompt.TIMES -> strings.get(language, R.string.fox_task_times, task.a!!, task.b!!)
            FoxPrompt.DIVIDE -> strings.get(language, R.string.fox_task_divide, task.a!!, task.b!!)
        }
    }

    private fun formula(task: FoxTask): String? {
        val symbol = when (task.prompt) {
            FoxPrompt.COUNT -> return null
            FoxPrompt.PLUS -> "+"
            FoxPrompt.MINUS -> "−"
            FoxPrompt.TIMES -> "×"
            FoxPrompt.DIVIDE -> strings.get(profile.language, R.string.fox_symbol_divide)
        }
        return "${task.a} $symbol ${task.b} = ?"
    }

    override fun onCleared() {
        speech.stop()
    }

    private companion object {
        const val CORRECT_DELAY_MS = 900L
        const val WRONG_DELAY_MS = 2_000L
    }
}
