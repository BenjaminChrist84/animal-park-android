package io.github.benjaminchrist84.animalpark.feature.chameleon

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.benjaminchrist84.animalpark.core.data.ProfileRepository
import io.github.benjaminchrist84.animalpark.core.data.ProgressRepository
import io.github.benjaminchrist84.animalpark.core.domain.Reward
import io.github.benjaminchrist84.animalpark.core.domain.Round
import io.github.benjaminchrist84.animalpark.core.domain.applyRoundResult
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
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.CamouflageTask
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.ChameleonColor
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.ChameleonLine
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.ChameleonSteps
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.ChameleonTarget
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.ChameleonTask
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.ChameleonTaskGenerator
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.FindTask
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.PaintTask
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.PlayStep
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.Reaction
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.TaskPlay
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.Thing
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

/** A short animation to replay on [target] (shake); [tick] restarts it. */
data class Shake(val target: ChameleonTarget, val tick: Int)

sealed interface ChameleonUiState {
    data object Loading : ChameleonUiState

    data class Playing(
        val current: Int,
        val total: Int,
        val play: TaskPlay,
        val prompt: String,
        /** The chameleon's last line, shown under the stage; empty when there is none. */
        val feedback: String,
        /** A solved task or a mix is shown: choices are ignored. */
        val waiting: Boolean,
        /** Restart the chameleon's jump / shake. */
        val cheerTick: Int,
        val wiggleTick: Int,
        val shake: Shake?,
        /** Painting: areas that show a wrong paint for a moment. */
        val flashes: Map<Thing, ChameleonColor>,
    ) : ChameleonUiState {
        val task: ChameleonTask get() = play.task
    }

    data class Finished(val message: String, val stars: Int, val medalEarned: Boolean, val newStand: Animal? = null) : ChameleonUiState
}

/**
 * Runs the chameleon's colours game (web `chameleonGame.js`): each round picks one variant and asks
 * [ChameleonSteps.taskCountFor] tasks of it. A task goes on until it is solved; every wrong tap counts as the
 * task's mistake, at most once per task ([Round.miss]). A round without mistakes gives a star.
 */
class ChameleonGameViewModel(
    private val profiles: ProfileRepository,
    private val progress: ProgressRepository,
    private val speech: Speech,
    private val sound: SoundEffects,
    private val strings: LocalizedStrings,
    private val random: Random,
) : ViewModel() {
    private val _state = MutableStateFlow<ChameleonUiState>(ChameleonUiState.Loading)
    val state: StateFlow<ChameleonUiState> = _state.asStateFlow()

    private lateinit var profile: Profile
    private var round: Round<ChameleonTask>? = null
    private val timers = mutableSetOf<Job>()
    private var ticks = 0
    private val flashIds = mutableMapOf<Thing, Int>()

    init {
        startRound()
    }

    fun startRound() {
        cancelTimers()
        viewModelScope.launch {
            profile = profiles.activeProfile.filterNotNull().first()
            val age = profiles.ageOf(profile)
            val step = progress.step(profile.id, ChameleonSteps.animal) ?: ChameleonSteps.startStepForAge(age)
            val generator = ChameleonTaskGenerator(random)
            val variant = generator.pickVariant(step)
            round = Round(ChameleonSteps.taskCountFor(variant, age)) { generator.createTask(variant, step) }
            showTask()
        }
    }

    /** Handles generic commands: [Command.Select] with a [ChameleonTarget] id. Quitting is handled by the screen. */
    fun onCommand(command: Command) {
        val target = (command as? Command.Select)?.let { ChameleonTarget.parse(it.target) } ?: return
        val playing = _state.value as? ChameleonUiState.Playing ?: return
        if (playing.waiting) return
        react(playing, playing.play.select(target), target)
    }

    fun hearAgain() {
        val playing = _state.value as? ChameleonUiState.Playing ?: return
        speech.speak(playing.prompt, profile.language)
    }

    fun quit() {
        cancelTimers()
        speech.stop()
    }

    private fun react(playing: ChameleonUiState.Playing, step: PlayStep, target: ChameleonTarget?) {
        val next = playing.copy(play = step.play)
        when (val reaction = step.reaction) {
            Reaction.None -> Unit
            Reaction.Picked -> _state.value = next.copy(feedback = "")
            Reaction.MixReady -> {
                _state.value = next.copy(feedback = "", waiting = true)
                later(PAUSE_BEFORE_MIX_MS) { mix() }
            }
            Reaction.Progress -> {
                sound.play(SoundEffect.CORRECT)
                _state.value = next.copy(cheerTick = next.cheerTick + 1)
            }
            Reaction.NeedsColor -> {
                sound.play(SoundEffect.BLOCKED)
                val text = line(ChameleonLine.PICK_COLOR)
                _state.value = next.copy(feedback = text)
                speech.speak(text, profile.language)
            }
            is Reaction.Mistake -> slip(next, reaction, target)
            is Reaction.Solved -> cheer(next, reaction.line)
        }
    }

    private fun mix() {
        val playing = _state.value as? ChameleonUiState.Playing ?: return
        val step = playing.play.mix()
        react(playing, step, target = null)
        if (step.reaction is Reaction.Mistake) {
            afterSpeech(PAUSE_AFTER_WRONG_MIX_MS) {
                val current = _state.value as? ChameleonUiState.Playing ?: return@afterSpeech
                _state.value = current.copy(play = current.play.clearMix(), waiting = false)
            }
        }
    }

    private fun slip(next: ChameleonUiState.Playing, mistake: Reaction.Mistake, target: ChameleonTarget?) {
        round?.miss()
        sound.play(SoundEffect.WRONG)
        val text = line(mistake.line)
        var state = next.copy(feedback = text, wiggleTick = next.wiggleTick + 1)
        if (target is ChameleonTarget.Item || target is ChameleonTarget.Area) state = state.copy(shake = Shake(target, ++ticks))
        val brush = next.play.brush
        if (target is ChameleonTarget.Area && brush != null) {
            // The wrong paint shows for a moment; a later wrong paint on the same area restarts it.
            state = state.copy(flashes = state.flashes + (target.thing to brush))
            val flashId = ticks
            flashIds[target.thing] = flashId
            later(FLASH_MS) {
                val current = _state.value as? ChameleonUiState.Playing ?: return@later
                if (flashIds[target.thing] == flashId) {
                    flashIds -= target.thing
                    _state.value = current.copy(flashes = current.flashes - target.thing)
                }
            }
        }
        _state.value = state
        speech.speak(if (mistake.repeatPrompt) "$text ${next.prompt}" else text, profile.language)
    }

    private fun cheer(next: ChameleonUiState.Playing, solvedLine: ChameleonLine) {
        val round = round ?: return
        sound.play(SoundEffect.CORRECT)
        val text = line(solvedLine)
        _state.value = next.copy(feedback = text, waiting = true, cheerTick = next.cheerTick + 1)
        speech.speak(text, profile.language)
        round.answer(next.task.answer)
        afterSpeech(PAUSE_AFTER_SOLVED_MS) {
            if (round.next()) showTask() else finish(round)
        }
    }

    private fun showTask() {
        val round = round ?: return
        val task = round.current
        val prompt = promptText(task)
        _state.value = ChameleonUiState.Playing(
            current = round.number,
            total = round.total,
            play = TaskPlay(task),
            prompt = prompt,
            feedback = "",
            waiting = false,
            cheerTick = 0,
            wiggleTick = 0,
            shake = null,
            flashes = emptyMap(),
        )
        speech.speak(prompt, profile.language)
    }

    private suspend fun finish(round: Round<ChameleonTask>) {
        val age = profiles.ageOf(profile)
        val outcome = applyRoundResult(progress, profile.id, profile.avatar, age, ChameleonSteps, round.result())
        val language = profile.language
        val base = strings.get(language, outcome.encouragement.messageRes, profile.name)
        val message = if (outcome.medalEarned) {
            base + " " + strings.get(language, CoreR.string.result_medal, strings.get(language, ChameleonSteps.animal.medalNameRes))
        } else {
            base
        }
        when (outcome.reward) {
            Reward.MEDAL -> sound.play(SoundEffect.MEDAL)
            Reward.STAR -> sound.play(SoundEffect.STAR)
            Reward.NONE -> Unit
        }
        this.round = null
        _state.value = ChameleonUiState.Finished(message, outcome.stars, outcome.medalEarned, outcome.standOpened)
        speech.speak(strings.resultSpeech(language, message, outcome.standOpened), language)
    }

    /** The prompt with the names behind the ids: colours, places and things. */
    private fun promptText(task: ChameleonTask): String {
        val language = profile.language
        fun name(res: Int) = strings.get(language, res)
        return when (task) {
            is CamouflageTask -> strings.get(
                language,
                if (task.mix) R.string.chameleon_task_mix else R.string.chameleon_task_hide,
                name(task.place.nameRes),
            )
            is FindTask -> if (task.two) {
                strings.get(language, R.string.chameleon_task_findTwo, name(task.colors[0].nameRes), name(task.colors[1].nameRes))
            } else {
                strings.get(language, R.string.chameleon_task_find, name(task.colors[0].nameRes))
            }
            is PaintTask -> {
                val names = task.goals.flatMap { listOf(name(it.thing.nameRes), name(it.color.nameRes)) }
                strings.get(
                    language,
                    if (task.two) R.string.chameleon_task_paintTwo else R.string.chameleon_task_paint,
                    *names.toTypedArray(),
                )
            }
        }
    }

    private fun line(line: ChameleonLine): String = strings.get(profile.language, line.textRes)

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
        flashIds.clear()
    }

    override fun onCleared() {
        speech.stop()
    }

    private companion object {
        const val PAUSE_AFTER_SOLVED_MS = 1_800L
        const val PAUSE_AFTER_WRONG_MIX_MS = 1_300L
        const val PAUSE_BEFORE_MIX_MS = 450L
        const val FLASH_MS = 1_200L
    }
}
