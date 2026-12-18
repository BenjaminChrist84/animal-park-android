package io.github.benjaminchrist84.animalpark.feature.bee

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.benjaminchrist84.animalpark.core.data.ProfileRepository
import io.github.benjaminchrist84.animalpark.core.data.ProgressRepository
import io.github.benjaminchrist84.animalpark.core.domain.Reward
import io.github.benjaminchrist84.animalpark.core.domain.Round
import io.github.benjaminchrist84.animalpark.core.domain.applyRoundResult
import io.github.benjaminchrist84.animalpark.core.domain.pick
import io.github.benjaminchrist84.animalpark.core.i18n.LocalizedStrings
import io.github.benjaminchrist84.animalpark.core.i18n.medalNameRes
import io.github.benjaminchrist84.animalpark.core.input.Command
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.Profile
import io.github.benjaminchrist84.animalpark.core.sound.SoundEffect
import io.github.benjaminchrist84.animalpark.core.sound.SoundEffects
import io.github.benjaminchrist84.animalpark.core.speech.Speech
import io.github.benjaminchrist84.animalpark.core.speech.awaitAfterSpeech
import io.github.benjaminchrist84.animalpark.core.ui.messageRes
import io.github.benjaminchrist84.animalpark.core.ui.resultSpeech
import io.github.benjaminchrist84.animalpark.feature.bee.logic.BeePlay
import io.github.benjaminchrist84.animalpark.feature.bee.logic.BeeSteps
import io.github.benjaminchrist84.animalpark.feature.bee.logic.BeeTarget
import io.github.benjaminchrist84.animalpark.feature.bee.logic.BeeTask
import io.github.benjaminchrist84.animalpark.feature.bee.logic.BeeVariant
import io.github.benjaminchrist84.animalpark.feature.bee.logic.BuildTask
import io.github.benjaminchrist84.animalpark.feature.bee.logic.ChoiceTask
import io.github.benjaminchrist84.animalpark.feature.bee.logic.DONE
import io.github.benjaminchrist84.animalpark.feature.bee.logic.EverydayObject
import io.github.benjaminchrist84.animalpark.feature.bee.logic.PlayStep
import io.github.benjaminchrist84.animalpark.feature.bee.logic.Reaction
import io.github.benjaminchrist84.animalpark.feature.bee.logic.SortTask
import io.github.benjaminchrist84.animalpark.feature.bee.logic.createBeeTask
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.random.Random
import io.github.benjaminchrist84.animalpark.core.i18n.R as CoreR

/** How the bee looks for a moment: a happy loop or a thinking tilt. */
enum class BeeMood { NONE, HAPPY, THINK }

/** The chosen option of a question and whether it was right; the right option is shown as well. */
data class ChoiceShown(val index: Int, val correct: Boolean)

/** A piece that did not fit [slot]; [tick] restarts the shake. */
data class Rejection(val pieceId: String, val slot: Int, val tick: Int)

sealed interface BeeUiState {
    data object Loading : BeeUiState

    data class Playing(
        /** 0-based index of the current task. */
        val index: Int,
        val total: Int,
        /** Per finished task: `true` without mistake, `false` with one. */
        val results: List<Boolean>,
        val play: BeePlay,
        val prompt: String,
        /** The bee's last line, shown under the stage; empty when there is none. */
        val feedback: String,
        /** Feedback is shown: input is ignored. */
        val waiting: Boolean,
        val choice: ChoiceShown? = null,
        /** The board or picture is full. */
        val complete: Boolean = false,
        val mood: BeeMood = BeeMood.NONE,
        val moodTick: Int = 0,
        val rejection: Rejection? = null,
        val nudgeTick: Int = 0,
    ) : BeeUiState {
        val task: BeeTask get() = play.task
    }

    data class Finished(val message: String, val stars: Int, val medalEarned: Boolean, val newStand: Animal? = null) : BeeUiState
}

/**
 * Runs the bee's shapes game (web `beeGame.js`). Every round picks one variant at random and has as many tasks
 * as a quiz round, except that building pictures stops at [BeeSteps.MAX_BUILD_TASKS]. Pieces are laid by tapping
 * a piece and then its place, by dragging, or with the arrow keys and Enter; a piece in the wrong place counts as
 * the task's mistake, and the child goes on. Questions have one try, as in a quiz.
 */
class BeeGameViewModel(
    private val profiles: ProfileRepository,
    private val progress: ProgressRepository,
    private val speech: Speech,
    private val sound: SoundEffects,
    private val strings: LocalizedStrings,
    private val random: Random,
) : ViewModel() {
    private val _state = MutableStateFlow<BeeUiState>(BeeUiState.Loading)
    val state: StateFlow<BeeUiState> = _state.asStateFlow()

    private lateinit var profile: Profile
    private var variant: BeeVariant? = null
    private var round: Round<BeeTask>? = null
    private var results = emptyList<Boolean>()
    private var mistakesBefore = 0
    private var tipGiven = false
    private var ticks = 0
    private var timer: Job? = null

    init {
        startRound()
    }

    fun startRound() {
        timer?.cancel()
        viewModelScope.launch {
            profile = profiles.activeProfile.filterNotNull().first()
            val age = profiles.ageOf(profile)
            val step = progress.step(profile.id, BeeSteps.animal) ?: BeeSteps.startStepForAge(age)
            val chosen = BeeSteps.pickVariant(variant, random)
            variant = chosen
            round = Round(BeeSteps.taskCountFor(chosen, age)) { createBeeTask(chosen, step, random) }
            results = emptyList()
            tipGiven = false
            showTask()
        }
    }

    /** Handles generic commands: [Command.Select] with a [BeeTarget] id, arrows and Enter. Quitting is handled by the screen. */
    fun onCommand(command: Command) {
        val playing = _state.value as? BeeUiState.Playing ?: return
        if (playing.waiting) return
        val step = when (command) {
            is Command.Select -> BeeTarget.parse(command.target)?.let { playing.play.select(it) }
            is Command.Direction -> playing.play.move(command.dx, command.dy)
            Command.Confirm -> playing.play.confirm()
            else -> null
        } ?: return
        react(playing, step)
    }

    fun hearAgain() {
        val playing = _state.value as? BeeUiState.Playing ?: return
        speak(playing.prompt)
    }

    fun quit() {
        timer?.cancel()
        speech.stop()
    }

    private fun react(playing: BeeUiState.Playing, step: PlayStep) {
        val next = playing.copy(play = step.play)
        when (val reaction = step.reaction) {
            Reaction.None -> _state.value = next
            is Reaction.Picked -> {
                _state.value = next.copy(feedback = "")
                speak(text(reaction.piece.shape.nameRes))
            }
            Reaction.PickFirst -> {
                val line = text(R.string.bee_pickFirst)
                _state.value = next.copy(feedback = line, nudgeTick = next.nudgeTick + 1)
                speak(line)
            }
            Reaction.Busy -> {
                _state.value = next
                sound.play(SoundEffect.BLOCKED)
            }
            is Reaction.Rejected -> {
                round?.miss()
                sound.play(SoundEffect.WRONG)
                val line = text(R.string.bee_notHere)
                _state.value = next.copy(
                    feedback = line,
                    rejection = Rejection(reaction.pieceId, reaction.slot, ++ticks),
                    mood = BeeMood.THINK,
                    moodTick = next.moodTick + 1,
                )
                speak(line)
            }
            is Reaction.Placed -> {
                sound.play(SoundEffect.CORRECT)
                _state.value = next.copy(feedback = "")
                if (reaction.done) completeTask()
            }
            is Reaction.Answered -> answer(next, reaction.index)
        }
    }

    private fun completeTask() {
        val playing = _state.value as? BeeUiState.Playing ?: return
        val round = round ?: return
        val line = text(if (playing.task is SortTask) R.string.bee_boardDone else R.string.bee_buildDone)
        round.answer(DONE)
        results = results + (round.mistakes == mistakesBefore)
        _state.value = playing.copy(
            results = results,
            waiting = true,
            complete = true,
            feedback = line,
            mood = BeeMood.HAPPY,
            moodTick = playing.moodTick + 1,
        )
        sound.play(SoundEffect.STAR)
        speak(line)
        later(PAUSE_AFTER_COMPLETE_MS)
    }

    private fun answer(playing: BeeUiState.Playing, index: Int) {
        val round = round ?: return
        val task = playing.task as? ChoiceTask ?: return
        val correct = round.answer(task.options[index])
        results = results + correct
        val line = text(if (correct) random.pick(PRAISE_RES) else R.string.bee_wrong)
        _state.value = playing.copy(
            results = results,
            waiting = true,
            choice = ChoiceShown(index, correct),
            feedback = line,
            mood = if (correct) BeeMood.HAPPY else BeeMood.THINK,
            moodTick = playing.moodTick + 1,
        )
        sound.play(if (correct) SoundEffect.CORRECT else SoundEffect.WRONG)
        speak(line)
        later(if (correct) PAUSE_AFTER_CORRECT_MS else PAUSE_AFTER_WRONG_MS)
    }

    /** Moves on once at least [ms] have passed and the voice has finished the feedback (web `afterSpeech`). */
    private fun later(ms: Long) {
        timer = viewModelScope.launch {
            speech.awaitAfterSpeech(ms)
            val round = round ?: return@launch
            if (round.next()) showTask() else finish(round)
        }
    }

    private fun showTask() {
        val round = round ?: return
        mistakesBefore = round.mistakes
        val task = round.current
        val prompt = promptText(task)
        val play = BeePlay.start(task)
        _state.value = BeeUiState.Playing(
            index = round.number - 1,
            total = round.total,
            results = results,
            play = play,
            prompt = prompt,
            feedback = "",
            waiting = false,
        )
        // The first board or picture of a round also explains how to lay the pieces.
        if (play.placement != null && !tipGiven) {
            tipGiven = true
            speak("$prompt ${text(R.string.bee_tip_tap)}")
        } else {
            speak(prompt)
        }
    }

    private suspend fun finish(round: Round<BeeTask>) {
        val age = profiles.ageOf(profile)
        val outcome = applyRoundResult(progress, profile.id, profile.avatar, age, BeeSteps, round.result())
        val language = profile.language
        val base = strings.get(language, outcome.encouragement.messageRes, profile.name)
        val message = if (outcome.medalEarned) {
            base + " " + strings.get(language, CoreR.string.result_medal, strings.get(language, BeeSteps.animal.medalNameRes))
        } else {
            base
        }
        when (outcome.reward) {
            Reward.MEDAL -> sound.play(SoundEffect.MEDAL)
            Reward.STAR -> sound.play(SoundEffect.STAR)
            Reward.NONE -> Unit
        }
        this.round = null
        _state.value = BeeUiState.Finished(message, outcome.stars, outcome.medalEarned, outcome.standOpened)
        speech.speak(strings.resultSpeech(language, message, outcome.standOpened), language)
    }

    /** The prompt with the names behind the ids: objects, pictures and numbers. */
    private fun promptText(task: BeeTask): String {
        val res = promptRes(task.promptKey)
        return when {
            task is BuildTask -> strings.get(profile.language, res, text(task.picture.nameRes))
            task.promptKey == "bee.task.object" -> {
                val thing = EverydayObject.entries.first { it.id == task.params.first() }
                strings.get(profile.language, res, text(thing.nameRes))
            }
            task.promptKey == "bee.task.withCorners" -> strings.get(profile.language, res, task.params.first().toString())
            else -> text(res)
        }
    }

    private fun text(res: Int): String = strings.get(profile.language, res)

    private fun speak(text: String) = speech.speak(text, profile.language)

    override fun onCleared() {
        speech.stop()
    }

    private companion object {
        const val PAUSE_AFTER_CORRECT_MS = 1_400L
        const val PAUSE_AFTER_WRONG_MS = 2_600L
        const val PAUSE_AFTER_COMPLETE_MS = 2_000L
    }
}
