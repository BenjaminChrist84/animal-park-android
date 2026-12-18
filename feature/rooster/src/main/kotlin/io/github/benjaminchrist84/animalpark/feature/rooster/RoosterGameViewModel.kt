package io.github.benjaminchrist84.animalpark.feature.rooster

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
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.ChoiceTask
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.NeighbourTask
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.OrderTask
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.Reaction
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.RoosterSteps
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.RoosterTask
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.RoosterTaskGenerator
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.RoosterTexts
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.RoosterVariant
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.SetClockTask
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.StepSettings
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.TaskPlay
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.WhenTask
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.activityName
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.optionLabel
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.promptOf
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.wrongText
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.random.Random
import io.github.benjaminchrist84.animalpark.core.i18n.R as CoreR

/** How the rooster's speech bubble looks. */
enum class Mood { NONE, HAPPY, SORRY }

/** The answer a task got, to mark the options or the clock: [value] chosen, [correct] or not. */
data class Marked(val value: Any, val correct: Boolean)

/** A picture card of the day that wiggles; [tick] restarts it. */
data class Shake(val index: Int, val tick: Int)

sealed interface RoosterUiState {
    data object Loading : RoosterUiState

    data class Playing(
        val variant: RoosterVariant,
        /** 1-based number of the task and tasks in the round. */
        val current: Int,
        val total: Int,
        val play: TaskPlay,
        /** The clocks write 05, 10 … 00 on the rim. */
        val minuteNumbers: Boolean,
        val prompt: String,
        /** What the rooster's bubble says, and how it looks. */
        val bubble: String,
        val mood: Mood,
        /** The labels of the options (choice tasks) or picture cards (order). */
        val labels: List<String>,
        /** The name of the picture shown above the answers (when, before, after); empty otherwise. */
        val pictureName: String,
        /** Feedback is shown: input is ignored. */
        val waiting: Boolean,
        val marked: Marked? = null,
        /** Setting: after a wrong time the hands turn to the right one ([shownClock]); the try stays as pale hands. */
        val shownClock: Int? = null,
        val crowTick: Int = 0,
        val sorryTick: Int = 0,
        val shake: Shake? = null,
    ) : RoosterUiState {
        val task: RoosterTask get() = play.task
        val clock: Int get() = shownClock ?: play.clock
    }

    data class Finished(val message: String, val stars: Int, val medalEarned: Boolean, val newStand: Animal? = null) : RoosterUiState
}

/**
 * Runs the rooster's telling-the-time game (web `roosterGame.js`): a round plays one variant chosen at random
 * by the step's weights, with [RoosterSteps.taskCountFor] tasks. One try per task; in the day's picture row
 * every wrong card counts as the task's mistake ([Round.miss]) and the child goes on. A round without
 * mistakes is completed and gives a star.
 */
class RoosterGameViewModel(
    private val profiles: ProfileRepository,
    private val progress: ProgressRepository,
    private val speech: Speech,
    private val sound: SoundEffects,
    private val strings: LocalizedStrings,
    private val random: Random,
) : ViewModel() {
    private val _state = MutableStateFlow<RoosterUiState>(RoosterUiState.Loading)
    val state: StateFlow<RoosterUiState> = _state.asStateFlow()

    private lateinit var profile: Profile
    private lateinit var texts: RoosterTexts
    private lateinit var settings: StepSettings
    private lateinit var variant: RoosterVariant
    private var round: Round<RoosterTask>? = null
    private val timers = mutableSetOf<Job>()
    private var ticks = 0

    init {
        startRound()
    }

    fun startRound() {
        cancelTimers()
        viewModelScope.launch {
            profile = profiles.activeProfile.filterNotNull().first()
            texts = roosterTexts(strings, profile.language)
            val age = profiles.ageOf(profile)
            val step = progress.step(profile.id, RoosterSteps.animal) ?: RoosterSteps.startStepForAge(age)
            settings = RoosterSteps.settingsForStep(step)
            variant = RoosterSteps.pickVariant(step, random)
            val generator = RoosterTaskGenerator(random)
            round = Round(RoosterSteps.taskCountFor(variant, age)) { generator.createTask(variant, settings) }
            showTask(first = true)
        }
    }

    /** Handles generic commands (ADR 0001); quitting is handled by the screen. */
    fun onCommand(command: Command) {
        val playing = _state.value as? RoosterUiState.Playing ?: return
        if (playing.waiting) return
        val step = playing.play.on(command)
        val next = playing.copy(play = step.play)
        when (val reaction = step.reaction) {
            Reaction.None -> Unit
            Reaction.Moved -> _state.value = next
            is Reaction.Placed -> {
                val name = activityName(texts, reaction.activity)
                _state.value = next.copy(bubble = name, mood = Mood.NONE)
                speech.speak(name, profile.language)
            }
            is Reaction.NotYet -> notYet(next, reaction.index)
            is Reaction.Answered -> answer(next, reaction.value)
        }
    }

    fun hearAgain() {
        val playing = _state.value as? RoosterUiState.Playing ?: return
        speech.speak(playing.prompt, profile.language)
    }

    fun quit() {
        cancelTimers()
        speech.stop()
    }

    private fun notYet(next: RoosterUiState.Playing, index: Int) {
        round?.miss()
        sound.play(SoundEffect.WRONG)
        val text = texts.text("rooster.day.notYet")
        _state.value = next.copy(bubble = text, mood = Mood.SORRY, sorryTick = ++ticks, shake = Shake(index, ticks))
        speech.speak(text, profile.language)
    }

    private fun answer(next: RoosterUiState.Playing, value: Any) {
        val round = round ?: return
        val task = next.task
        val correct = round.answer(value)
        val text = if (correct) texts.text(random.pick(PRAISE_KEYS)) else wrongText(texts, task)
        sound.play(if (correct) SoundEffect.CORRECT else SoundEffect.WRONG)
        _state.value = next.copy(
            bubble = text,
            mood = if (correct) Mood.HAPPY else Mood.SORRY,
            waiting = true,
            marked = Marked(value, correct),
            crowTick = if (correct) ++ticks else next.crowTick,
            sorryTick = if (correct) next.sorryTick else ++ticks,
        )
        speech.speak(text, profile.language)
        if (!correct && task is SetClockTask) {
            later(TURN_TO_ANSWER_MS) {
                val current = _state.value as? RoosterUiState.Playing ?: return@later
                _state.value = current.copy(shownClock = task.answer)
            }
        }
        afterSpeech(if (correct) PAUSE_AFTER_CORRECT_MS else PAUSE_AFTER_WRONG_MS) {
            if (round.next()) showTask(first = false) else finish(round)
        }
    }

    private fun showTask(first: Boolean) {
        val round = round ?: return
        val task = round.current
        val prompt = promptOf(texts, task)
        val labels = when (task) {
            is ChoiceTask -> task.options.map { optionLabel(texts, task, it) }
            is OrderTask -> task.cards.map { activityName(texts, it) }
            is SetClockTask -> emptyList()
        }
        _state.value = RoosterUiState.Playing(
            variant = variant,
            current = round.number,
            total = round.total,
            play = TaskPlay(task),
            minuteNumbers = when (variant) {
                RoosterVariant.DAY -> false
                RoosterVariant.READ -> settings.read?.minuteNumbers == true
                RoosterVariant.SET -> settings.set?.minuteNumbers == true
            },
            prompt = prompt,
            bubble = prompt,
            mood = Mood.NONE,
            labels = labels,
            pictureName = when (task) {
                is WhenTask -> activityName(texts, task.activity)
                is NeighbourTask -> activityName(texts, task.activity)
                else -> ""
            },
            waiting = false,
        )
        speech.speak(if (first) "${texts.text("rooster.intro.${variant.id}")} $prompt" else prompt, profile.language)
    }

    private suspend fun finish(round: Round<RoosterTask>) {
        val age = profiles.ageOf(profile)
        val outcome = applyRoundResult(progress, profile.id, profile.avatar, age, RoosterSteps, round.result())
        val language = profile.language
        val base = strings.get(language, outcome.encouragement.messageRes, profile.name)
        val message = if (outcome.medalEarned) {
            base + " " + strings.get(language, CoreR.string.result_medal, strings.get(language, RoosterSteps.animal.medalNameRes))
        } else {
            base
        }
        when (outcome.reward) {
            Reward.MEDAL -> sound.play(SoundEffect.MEDAL)
            Reward.STAR -> sound.play(SoundEffect.STAR)
            Reward.NONE -> Unit
        }
        this.round = null
        _state.value = RoosterUiState.Finished(message, outcome.stars, outcome.medalEarned, outcome.standOpened)
        speech.speak(strings.resultSpeech(language, message, outcome.standOpened), language)
    }

    private fun later(ms: Long, block: suspend () -> Unit) = schedule({ delay(ms) }, block)

    /** Runs [block] once at least [ms] have passed and the voice has finished the feedback (web `afterSpeech`). */
    private fun afterSpeech(ms: Long, block: suspend () -> Unit) = schedule({ speech.awaitAfterSpeech(ms) }, block)

    private fun schedule(wait: suspend () -> Unit, block: suspend () -> Unit) {
        lateinit var job: Job
        job = viewModelScope.launch {
            wait()
            timers.remove(job)
            block()
        }
        timers += job
    }

    private fun cancelTimers() {
        timers.forEach { it.cancel() }
        timers.clear()
    }

    override fun onCleared() {
        speech.stop()
    }

    private companion object {
        const val PAUSE_AFTER_CORRECT_MS = 1_600L
        const val PAUSE_AFTER_WRONG_MS = 3_200L
        const val TURN_TO_ANSWER_MS = 500L
        val PRAISE_KEYS = listOf("rooster.praise.1", "rooster.praise.2", "rooster.praise.3")
    }
}
