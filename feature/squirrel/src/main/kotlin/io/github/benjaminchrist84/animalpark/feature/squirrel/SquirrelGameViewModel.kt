package io.github.benjaminchrist84.animalpark.feature.squirrel

import androidx.annotation.StringRes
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
import io.github.benjaminchrist84.animalpark.core.model.RoundResult
import io.github.benjaminchrist84.animalpark.core.sound.SoundEffect
import io.github.benjaminchrist84.animalpark.core.sound.SoundEffects
import io.github.benjaminchrist84.animalpark.core.speech.Speech
import io.github.benjaminchrist84.animalpark.core.speech.awaitAfterSpeech
import io.github.benjaminchrist84.animalpark.core.ui.messageRes
import io.github.benjaminchrist84.animalpark.core.ui.resultSpeech
import io.github.benjaminchrist84.animalpark.feature.squirrel.logic.Board
import io.github.benjaminchrist84.animalpark.feature.squirrel.logic.OddTask
import io.github.benjaminchrist84.animalpark.feature.squirrel.logic.PlacingTask
import io.github.benjaminchrist84.animalpark.feature.squirrel.logic.SortTask
import io.github.benjaminchrist84.animalpark.feature.squirrel.logic.SquirrelSteps
import io.github.benjaminchrist84.animalpark.feature.squirrel.logic.SquirrelTarget
import io.github.benjaminchrist84.animalpark.feature.squirrel.logic.SquirrelTask
import io.github.benjaminchrist84.animalpark.feature.squirrel.logic.SquirrelTasks
import io.github.benjaminchrist84.animalpark.feature.squirrel.logic.SquirrelVariant
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.random.Random
import io.github.benjaminchrist84.animalpark.core.i18n.R as CoreR

/** A short animation on [target] (and [thing]) that restarts each time [tick] changes. */
data class TargetTick(val target: SquirrelTarget, val thing: Int?, val tick: Int)

sealed interface SquirrelStage {
    /** Sorting into baskets or ordering by size: tap a thing, then its basket or place. */
    data class Placing(
        val task: PlacingTask,
        /** The things in place, in the order they were placed. */
        val placed: List<Int>,
        /** The thing picked up. */
        val selected: Int?,
        /** The last wrong drop: the thing and the basket or place shake. */
        val reject: TargetTick?,
        /** The last right drop: the basket or place pops. */
        val pop: TargetTick?,
        /** "Tap a picture first": the things hop. */
        val hopTick: Int,
        /** All things are in place: sparks fly. */
        val solved: Boolean,
    ) : SquirrelStage

    /** What does not belong? [chosen] once answered. */
    data class Odd(val task: OddTask, val chosen: String?) : SquirrelStage
}

sealed interface SquirrelUiState {
    data object Loading : SquirrelUiState

    data class Playing(
        val stage: SquirrelStage,
        /** 1-based number of the task and the round's length. */
        val current: Int,
        val total: Int,
        val prompt: String,
        /** The squirrel's last line under the stage; empty when there is none. */
        val feedback: String,
        /** Feedback is shown: selections are ignored. */
        val waiting: Boolean,
        val cheerTick: Int,
        val wiggleTick: Int,
    ) : SquirrelUiState

    data class Finished(val message: String, val stars: Int, val medalEarned: Boolean, val newStand: Animal? = null) : SquirrelUiState
}

/**
 * Runs the squirrel's sorting mini-game (web `squirrelGame.js`). Each round picks one variant open at the step
 * and asks [SquirrelTasks.taskCountFor] tasks of it:
 * - sort, order: tap a thing, then the basket or place where it goes. A task goes on until every thing is in
 *   place; a wrong basket or place counts as the task's mistake, at most once per task ([Round.miss]).
 * - odd: one tap per task as in a quiz: a wrong picture is a mistake.
 *
 * A round without mistakes gives a star (the quiz rule). After spoken feedback the next task waits until the voice
 * is done ([awaitAfterSpeech]).
 */
class SquirrelGameViewModel(
    private val profiles: ProfileRepository,
    private val progress: ProgressRepository,
    private val speech: Speech,
    private val sound: SoundEffects,
    private val strings: LocalizedStrings,
    private val random: Random,
) : ViewModel() {
    private val _state = MutableStateFlow<SquirrelUiState>(SquirrelUiState.Loading)
    val state: StateFlow<SquirrelUiState> = _state.asStateFlow()

    private lateinit var profile: Profile
    private var variant: SquirrelVariant? = null
    private var round: Round<SquirrelTask>? = null
    private var board: Board? = null
    private val timers = mutableSetOf<Job>()
    private var ticks = 0

    init {
        startRound()
    }

    fun startRound() {
        cancelTimers()
        viewModelScope.launch {
            profile = profiles.activeProfile.filterNotNull().first()
            val age = profiles.ageOf(profile)
            val step = progress.step(profile.id, SquirrelSteps.animal) ?: SquirrelSteps.startStepForAge(age)
            val picked = SquirrelSteps.pickVariant(step, variant, random)
            variant = picked
            round = Round(SquirrelTasks.taskCountFor(picked, age)) { SquirrelTasks.createTask(picked, step, random) }
            showTask(cheerTick = 0, wiggleTick = 0)
        }
    }

    /** Handles [Command.Select] with a [SquirrelTarget] id. Quitting and keyboard focus are handled by the screen. */
    fun onCommand(command: Command) {
        val target = (command as? Command.Select)?.let { SquirrelTarget.parse(it.target) } ?: return
        val playing = playing() ?: return
        if (playing.waiting) return
        val stage = playing.stage
        when {
            stage is SquirrelStage.Odd -> if (target is SquirrelTarget.Picture) choose(playing, stage, target.picture)
            stage is SquirrelStage.Placing && target is SquirrelTarget.Thing -> pickUp(playing, stage, target.thing)
            stage is SquirrelStage.Placing && (target is SquirrelTarget.Basket || target is SquirrelTarget.Place) ->
                putDown(playing, stage, target)
        }
    }

    fun hearAgain() {
        val playing = playing() ?: return
        speech.speak(playing.prompt, profile.language)
    }

    fun quit() {
        cancelTimers()
        speech.stop()
    }

    private fun showTask(cheerTick: Int, wiggleTick: Int) {
        val round = round ?: return
        val task = round.current
        val prompt = text(promptRes(task.promptKey))
        val stage = when (task) {
            is OddTask -> {
                board = null
                SquirrelStage.Odd(task, chosen = null)
            }
            is PlacingTask -> {
                board = Board(task.things)
                SquirrelStage.Placing(task, emptyList(), selected = null, reject = null, pop = null, hopTick = 0, solved = false)
            }
        }
        _state.value = SquirrelUiState.Playing(stage, round.number, round.total, prompt, "", waiting = false, cheerTick, wiggleTick)
        speech.speak(prompt, profile.language)
    }

    private fun next() {
        val round = round ?: return
        val playing = playing() ?: return
        if (round.next()) showTask(playing.cheerTick, playing.wiggleTick) else viewModelScope.launch { finish(round.result()) }
    }

    // --- Sort and order: a thing, then its basket or place -------------------------------

    private fun pickUp(playing: SquirrelUiState.Playing, stage: SquirrelStage.Placing, id: Int) {
        val board = board ?: return
        if (board.isPlaced(id) || stage.task.things.none { it.id == id }) return
        val selected = if (stage.selected == id) null else id
        _state.value = playing.copy(stage = stage.copy(selected = selected), feedback = "")
    }

    private fun putDown(playing: SquirrelUiState.Playing, stage: SquirrelStage.Placing, target: SquirrelTarget) {
        val board = board ?: return
        val round = round ?: return
        val id = stage.selected
        if (id == null) {
            sound.play(SoundEffect.BLOCKED)
            say(playing.copy(stage = stage.copy(hopTick = stage.hopTick + 1)), R.string.squirrel_pickFirst)
            return
        }
        val value: Any = when (target) {
            is SquirrelTarget.Basket -> target.group
            is SquirrelTarget.Place -> target.place
            else -> return
        }
        val outcome = board.place(id, value) ?: return
        if (!outcome.correct) {
            round.miss()
            sound.play(SoundEffect.WRONG)
            val next = playing.copy(
                stage = stage.copy(selected = null, reject = TargetTick(target, id, ++ticks)),
                wiggleTick = playing.wiggleTick + 1,
            )
            say(next, if (stage.task is SortTask) R.string.squirrel_wrongBasket else R.string.squirrel_wrongPlace)
            return
        }
        sound.play(SoundEffect.CORRECT)
        val placed = stage.copy(selected = null, placed = board.placedIds, pop = TargetTick(target, id, ++ticks))
        if (!outcome.finished) {
            _state.value = playing.copy(stage = placed, feedback = "")
            return
        }
        round.answer(stage.task.answer)
        say(playing.copy(stage = placed.copy(solved = true), waiting = true, cheerTick = playing.cheerTick + 1), random.pick(PRAISE))
        afterSpeech(PAUSE_AFTER_SOLVED_MS) { next() }
    }

    // --- What does not belong? --------------------------------------------------------------

    private fun choose(playing: SquirrelUiState.Playing, stage: SquirrelStage.Odd, picture: String) {
        val round = round ?: return
        val correct = round.answer(picture)
        val group = text(stage.task.group.nameRes)
        val answered = playing.copy(stage = stage.copy(chosen = picture), waiting = true)
        if (correct) {
            sound.play(SoundEffect.CORRECT)
            say(answered.copy(cheerTick = playing.cheerTick + 1), R.string.squirrel_odd_right, group)
        } else {
            sound.play(SoundEffect.WRONG)
            say(answered.copy(wiggleTick = playing.wiggleTick + 1), R.string.squirrel_odd_wrong, group)
        }
        afterSpeech(if (correct) PAUSE_AFTER_RIGHT_MS else PAUSE_AFTER_WRONG_MS) { next() }
    }

    // --- Shared ---------------------------------------------------------------------------

    /** The shared end of a round (web `finishRound`). */
    private suspend fun finish(result: RoundResult) {
        val age = profiles.ageOf(profile)
        val outcome = applyRoundResult(progress, profile.id, profile.avatar, age, SquirrelSteps, result)
        val language = profile.language
        val base = strings.get(language, outcome.encouragement.messageRes, profile.name)
        val message = if (outcome.medalEarned) {
            base + " " + strings.get(language, CoreR.string.result_medal, strings.get(language, SquirrelSteps.animal.medalNameRes))
        } else {
            base
        }
        when (outcome.reward) {
            Reward.MEDAL -> sound.play(SoundEffect.MEDAL)
            Reward.STAR -> sound.play(SoundEffect.STAR)
            Reward.NONE -> Unit
        }
        round = null
        board = null
        _state.value = SquirrelUiState.Finished(message, outcome.stars, outcome.medalEarned, outcome.standOpened)
        speech.speak(strings.resultSpeech(language, message, outcome.standOpened), language)
    }

    private fun say(next: SquirrelUiState.Playing, @StringRes line: Int, vararg args: Any) {
        val text = text(line, *args)
        _state.value = next.copy(feedback = text)
        speech.speak(text, profile.language)
    }

    private fun text(@StringRes res: Int, vararg args: Any): String = strings.get(profile.language, res, *args)

    private fun playing(): SquirrelUiState.Playing? = _state.value as? SquirrelUiState.Playing

    /** Runs [block] once at least [minMs] have passed and the voice is quiet (web `afterSpeech`). */
    private fun afterSpeech(minMs: Long, block: () -> Unit) {
        lateinit var job: Job
        job = viewModelScope.launch {
            speech.awaitAfterSpeech(minMs)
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

    internal companion object {
        const val PAUSE_AFTER_SOLVED_MS = 1_900L
        const val PAUSE_AFTER_RIGHT_MS = 2_000L
        const val PAUSE_AFTER_WRONG_MS = 3_400L
        private val PRAISE = listOf(R.string.squirrel_praise_1, R.string.squirrel_praise_2, R.string.squirrel_praise_3)
    }
}
