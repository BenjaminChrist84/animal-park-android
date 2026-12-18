package io.github.benjaminchrist84.animalpark.feature.owl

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
import io.github.benjaminchrist84.animalpark.core.pictures.PictureWords
import io.github.benjaminchrist84.animalpark.core.sound.SoundEffect
import io.github.benjaminchrist84.animalpark.core.sound.SoundEffects
import io.github.benjaminchrist84.animalpark.core.speech.Speech
import io.github.benjaminchrist84.animalpark.core.speech.awaitAfterSpeech
import io.github.benjaminchrist84.animalpark.core.ui.AnswerTargets
import io.github.benjaminchrist84.animalpark.core.ui.messageRes
import io.github.benjaminchrist84.animalpark.core.ui.resultSpeech
import io.github.benjaminchrist84.animalpark.feature.owl.logic.OwlPrompt
import io.github.benjaminchrist84.animalpark.feature.owl.logic.OwlSteps
import io.github.benjaminchrist84.animalpark.feature.owl.logic.OwlTask
import io.github.benjaminchrist84.animalpark.feature.owl.logic.OwlTaskGenerator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.random.Random
import io.github.benjaminchrist84.animalpark.core.i18n.R as I18nR

/** Feedback after an answer; taps are ignored while it is shown. */
data class OwlFeedback(val correct: Boolean, val text: String, val chosen: Int? = null)

/** A wrong letter tile tapped while spelling; [serial] restarts the shake on repeated taps. */
data class WrongTile(val tile: Int, val serial: Int)

sealed interface OwlUiState {
    data object Loading : OwlUiState

    data class Playing(
        val current: Int,
        val total: Int,
        val task: OwlTask,
        val promptText: String,
        /** Letters spelled so far (spelling tasks). */
        val spelled: List<String> = emptyList(),
        /** Tiles already used for a right letter (spelling tasks). */
        val usedTiles: Set<Int> = emptySet(),
        val wrongTile: WrongTile? = null,
        val feedback: OwlFeedback? = null,
    ) : OwlUiState

    data class Finished(val message: String, val stars: Int, val medalEarned: Boolean, val newStand: Animal? = null) : OwlUiState
}

/**
 * The owl's letters-and-words quiz (web `quizGame.js` with `owl/tasks.js`) on top of the shared [Round]
 * and [applyRoundResult]. Spelling: a right letter fills the next slot and the whole word answers the task;
 * a wrong letter counts as the task's one mistake ([Round.miss]), but the child goes on spelling.
 */
class OwlGameViewModel(
    private val profiles: ProfileRepository,
    private val progress: ProgressRepository,
    private val speech: Speech,
    private val sound: SoundEffects,
    private val strings: LocalizedStrings,
    private val random: Random,
) : ViewModel() {
    private val _state = MutableStateFlow<OwlUiState>(OwlUiState.Loading)
    val state: StateFlow<OwlUiState> = _state.asStateFlow()

    private lateinit var profile: Profile
    private var round: Round<OwlTask>? = null
    private var wrongTaps = 0

    init {
        startRound()
    }

    fun startRound() {
        viewModelScope.launch {
            profile = profiles.activeProfile.filterNotNull().first()
            val age = profiles.ageOf(profile)
            val step = progress.step(profile.id, OwlSteps.animal) ?: OwlSteps.startStepForAge(age)
            val generator = OwlTaskGenerator(random)
            val language = profile.language
            round = Round(tasksPerRound(age)) { generator.generate(step, language) }
            showCurrent()
        }
    }

    /** Handles generic commands: an answer option or letter tile ([AnswerTargets]); quitting is handled by the screen. */
    fun onCommand(command: Command) {
        val index = AnswerTargets.indexOf(command) ?: return
        val playing = _state.value as? OwlUiState.Playing ?: return
        if (playing.feedback != null) return
        val value = playing.task.options.getOrNull(index) ?: return
        if (playing.task.isSpelling) spellLetter(playing, index, value) else answer(playing, value, chosen = index)
    }

    fun hearAgain() {
        val playing = _state.value as? OwlUiState.Playing ?: return
        speech.speak(playing.promptText, profile.language)
    }

    fun quit() = speech.stop()

    private fun spellLetter(playing: OwlUiState.Playing, tile: Int, letter: String) {
        if (tile in playing.usedTiles) return
        val round = round ?: return
        val word = PictureWords.lettersOf(playing.task.answer)
        if (letter != word[playing.spelled.size]) {
            round.miss()
            sound.play(SoundEffect.WRONG)
            _state.value = playing.copy(wrongTile = WrongTile(tile, ++wrongTaps))
            return
        }
        val spelled = playing.spelled + letter
        val next = playing.copy(spelled = spelled, usedTiles = playing.usedTiles + tile, wrongTile = null)
        _state.value = next
        if (spelled.size == word.size) answer(next, playing.task.answer)
    }

    private fun answer(playing: OwlUiState.Playing, value: String, chosen: Int? = null) {
        val round = round ?: return
        val correct = round.answer(value)
        sound.play(if (correct) SoundEffect.CORRECT else SoundEffect.WRONG)
        val text = if (correct) {
            strings.get(profile.language, I18nR.string.game_correct)
        } else {
            strings.get(profile.language, I18nR.string.game_wrong, playing.task.answer)
        }
        _state.value = playing.copy(feedback = OwlFeedback(correct, text, chosen))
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
        _state.value = OwlUiState.Playing(round.number, round.total, task, promptText)
        speech.speak(promptText, profile.language)
    }

    private suspend fun finish(round: Round<OwlTask>) {
        val age = profiles.ageOf(profile)
        val outcome = applyRoundResult(progress, profile.id, profile.avatar, age, OwlSteps, round.result())
        val language = profile.language
        val base = strings.get(language, outcome.encouragement.messageRes, profile.name)
        val message = if (outcome.medalEarned) {
            base + " " + strings.get(language, I18nR.string.result_medal, strings.get(language, OwlSteps.animal.medalNameRes))
        } else {
            base
        }
        when (outcome.reward) {
            Reward.MEDAL -> sound.play(SoundEffect.MEDAL)
            Reward.STAR -> sound.play(SoundEffect.STAR)
            Reward.NONE -> Unit
        }
        _state.value = OwlUiState.Finished(message, outcome.stars, outcome.medalEarned, outcome.standOpened)
        speech.speak(strings.resultSpeech(language, message, outcome.standOpened), language)
    }

    private fun promptText(task: OwlTask): String {
        val language = profile.language
        return when (task.prompt) {
            OwlPrompt.FIRST_LETTER_PICTURE -> strings.get(language, R.string.owl_task_first_letter_picture, task.letter!!)
            OwlPrompt.FIRST_LETTER -> strings.get(language, R.string.owl_task_first_letter, task.word!!)
            OwlPrompt.WORD_TO_PICTURE -> strings.get(language, R.string.owl_task_word_to_picture)
            OwlPrompt.PICTURE_TO_WORD -> strings.get(language, R.string.owl_task_picture_to_word)
            OwlPrompt.MISSING_LETTER -> strings.get(language, R.string.owl_task_missing_letter, task.word!!)
            OwlPrompt.SPELL -> strings.get(language, R.string.owl_task_spell, task.word!!)
        }
    }

    override fun onCleared() {
        speech.stop()
    }

    private companion object {
        const val CORRECT_DELAY_MS = 900L
        const val WRONG_DELAY_MS = 2_000L
    }
}
