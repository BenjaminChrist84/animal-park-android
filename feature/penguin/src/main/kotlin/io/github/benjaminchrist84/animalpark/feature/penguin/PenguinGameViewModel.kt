package io.github.benjaminchrist84.animalpark.feature.penguin

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.benjaminchrist84.animalpark.core.data.ProfileRepository
import io.github.benjaminchrist84.animalpark.core.data.ProgressRepository
import io.github.benjaminchrist84.animalpark.core.domain.Reward
import io.github.benjaminchrist84.animalpark.core.domain.Round
import io.github.benjaminchrist84.animalpark.core.domain.applyRoundResult
import io.github.benjaminchrist84.animalpark.core.domain.pick
import io.github.benjaminchrist84.animalpark.core.domain.tasksPerRound
import io.github.benjaminchrist84.animalpark.core.i18n.LocalizedStrings
import io.github.benjaminchrist84.animalpark.core.i18n.medalNameRes
import io.github.benjaminchrist84.animalpark.core.input.Command
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.Profile
import io.github.benjaminchrist84.animalpark.core.model.RoundResult
import io.github.benjaminchrist84.animalpark.core.sound.NotePlayer
import io.github.benjaminchrist84.animalpark.core.sound.SoundEffect
import io.github.benjaminchrist84.animalpark.core.sound.SoundEffects
import io.github.benjaminchrist84.animalpark.core.speech.Speech
import io.github.benjaminchrist84.animalpark.core.speech.awaitAfterSpeech
import io.github.benjaminchrist84.animalpark.core.ui.messageRes
import io.github.benjaminchrist84.animalpark.core.ui.resultSpeech
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.Arrow
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.Cell
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.PathLevel
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.PathRound
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.PenguinSteps
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.PenguinVariant
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.RefKind
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.RunOutcome
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.Thing
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.WhereTask
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.createPathLevel
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.createWhereTask
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.directionFrom
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random
import io.github.benjaminchrist84.animalpark.core.i18n.R as CoreR

/** The answer shown on a "Where is …?" scene: [chosen] was tapped, [right] is the thing that was meant. */
data class WhereAnswer(val chosen: Int, val right: Int, val correct: Boolean)

/** What the stage of the card shows. `…Tick` counters restart an animation each time they grow (web `restart()`). */
sealed interface PenguinStage {
    data class Where(val task: WhereTask, val answer: WhereAnswer? = null) : PenguinStage

    data class Path(
        val level: PathLevel,
        val cards: List<Arrow> = emptyList(),
        /** The penguin walks: the buttons step back. */
        val running: Boolean = false,
        /** Where the penguin is; may be off the ice or in a hole after a splash. */
        val walker: Cell = level.start,
        val facingLeft: Boolean = false,
        val stepTick: Int = 0,
        /** The card being walked. */
        val activeCard: Int? = null,
        /** The card that led into the water, until the cards change. */
        val wrongCard: Int? = null,
        /** Grows with every card laid, so the newest pops in. */
        val newCardTick: Int = 0,
        val splashTick: Int = 0,
        val sinking: Boolean = false,
        val puzzledTick: Int = 0,
        /** The paw prints of the way, after two missed runs. */
        val hint: List<Cell>? = null,
        val eaten: Boolean = false,
    ) : PenguinStage
}

sealed interface PenguinUiState {
    data object Loading : PenguinUiState

    data class Playing(
        val number: Int,
        val total: Int,
        val prompt: String,
        /** Every prompt this round may show, so the prompt keeps one size. */
        val promptCandidates: List<String>,
        val feedback: String,
        /** Every feedback this variant may show, so the line keeps one size. */
        val feedbackCandidates: List<String>,
        val stage: PenguinStage,
        val cheerTick: Int = 0,
        val wiggleTick: Int = 0,
    ) : PenguinUiState

    data class Finished(val message: String, val stars: Int, val medalEarned: Boolean, val newStand: Animal? = null) : PenguinUiState
}

/**
 * Runs the penguin's directions game (web `penguinGame.js`). Each round picks one variant open at the step:
 * - "Where is …?": tasks per round by age, one try each as in a quiz; a wrong thing is a mistake, a round without
 *   mistakes gives a star.
 * - "Lay a path": paths per round by age; a run that misses the fish is a mistake and the child fixes the cards and
 *   tries again. All paths solved completes the round and gives a star; the mistakes only move the step.
 *
 * It only listens to commands (ADR 0001): [Command.Select] with a [PenguinTarget] id; in a path also
 * [Command.Direction] (add that arrow card), [Command.Confirm] (go) and [Command.Undo] (take back the last card).
 * In "Where is …?" the screen moves the keyboard focus and turns confirm into a select.
 */
class PenguinGameViewModel(
    private val profiles: ProfileRepository,
    private val progress: ProgressRepository,
    private val speech: Speech,
    private val sound: SoundEffects,
    private val notes: NotePlayer,
    private val strings: LocalizedStrings,
    private val random: Random,
) : ViewModel() {
    private val _state = MutableStateFlow<PenguinUiState>(PenguinUiState.Loading)
    val state: StateFlow<PenguinUiState> = _state.asStateFlow()

    private lateinit var profile: Profile
    private var variant: PenguinVariant? = null
    private var playing = false
    private var waiting = false
    private var round: Round<WhereTask>? = null
    private var paths: PathRound? = null
    private val timers = mutableSetOf<Job>()

    init {
        startRound()
    }

    fun startRound() {
        clearTimers()
        viewModelScope.launch {
            profile = profiles.activeProfile.filterNotNull().first()
            val age = profiles.ageOf(profile)
            val step = progress.step(profile.id, PenguinSteps.animal) ?: PenguinSteps.startStepForAge(age)
            val picked = PenguinSteps.pickVariant(step, random)
            variant = picked
            playing = true
            waiting = false
            round = null
            paths = null
            if (picked == PenguinVariant.WHERE) {
                round = Round(tasksPerRound(age)) { createWhereTask(step, random) }
                showWhereTask(promptCandidates = wherePrompts(step))
            } else {
                paths = PathRound(PenguinSteps.pathsPerRound(age)) { createPathLevel(step, random) }
                showPath()
            }
        }
    }

    fun onCommand(command: Command) {
        if (!playing) return
        val path = variant == PenguinVariant.PATH
        when (command) {
            is Command.Direction -> if (path) directionFrom(command.dx, command.dy)?.let { select(PenguinTarget.Card(it)) }
            Command.Undo -> if (path) select(PenguinTarget.Undo)
            Command.Confirm -> if (path) select(PenguinTarget.Go)
            is Command.Select -> PenguinTarget.parse(command.target)?.let(::select)
            else -> Unit
        }
    }

    /** Reads the prompt again (the 🔊 button). */
    fun hearAgain() {
        val playing = _state.value as? PenguinUiState.Playing ?: return
        if (playing.prompt.isNotEmpty()) speech.speak(playing.prompt, profile.language)
    }

    /** Leaves the game; in the middle of a path round (after the first run) that lowers the step. */
    fun quit() {
        recordStopEarly()
        clearTimers()
        speech.stop()
    }

    private fun select(target: PenguinTarget) {
        if (!playing || waiting) return
        if (variant == PenguinVariant.WHERE && target is PenguinTarget.Item) return chooseItem(target.item)
        if (variant != PenguinVariant.PATH) return
        when (target) {
            is PenguinTarget.Card -> addCard(target.arrow)
            PenguinTarget.Undo -> removeCard()
            PenguinTarget.Go -> go()
            is PenguinTarget.Item -> Unit
        }
    }

    // --- Where is …? ---------------------------------------------------------------------

    private fun showWhereTask(promptCandidates: List<String>? = null) {
        val round = round ?: return
        val task = round.current
        waiting = false
        val prompt = wherePrompt(task.relation.let(PenguinTexts::where), task.thing, task.ref)
        val previous = _state.value as? PenguinUiState.Playing
        _state.value = PenguinUiState.Playing(
            number = round.number,
            total = round.total,
            prompt = prompt,
            promptCandidates = promptCandidates ?: previous?.promptCandidates.orEmpty(),
            feedback = "",
            feedbackCandidates = PenguinTexts.WHERE_FEEDBACK.map(::text),
            stage = PenguinStage.Where(task),
            cheerTick = previous?.cheerTick ?: 0,
            wiggleTick = previous?.wiggleTick ?: 0,
        )
        speech.speak(prompt, profile.language)
    }

    private fun chooseItem(id: Int) {
        val round = round ?: return
        val task = round.current
        if (task.scene.items.none { it.id == id }) return
        waiting = true
        val correct = round.answer(id)
        val feedback = if (correct) text(random.pick(PenguinTexts.PRAISE)) else text(R.string.penguin_where_wrong)
        update {
            it.copy(
                stage = PenguinStage.Where(task, WhereAnswer(id, task.answer, correct)),
                feedback = feedback,
                cheerTick = if (correct) it.cheerTick + 1 else it.cheerTick,
                wiggleTick = if (correct) it.wiggleTick else it.wiggleTick + 1,
            )
        }
        sound.play(if (correct) SoundEffect.CORRECT else SoundEffect.WRONG)
        speech.speak(feedback, profile.language)
        later(0) {
            speech.awaitAfterSpeech(if (correct) PAUSE_AFTER_RIGHT_MS else PAUSE_AFTER_WRONG_MS)
            if (round.isOver) {
                showResult(round.result(), messageRes = null)
            } else {
                round.next()
                showWhereTask()
            }
        }
    }

    // --- Lay a path ------------------------------------------------------------------------

    private fun showPath() {
        val paths = paths ?: return
        val level = paths.level ?: return
        waiting = false
        val prompt = text(if (paths.index == 0) R.string.penguin_path_task else R.string.penguin_path_next)
        val previous = _state.value as? PenguinUiState.Playing
        _state.value = PenguinUiState.Playing(
            number = paths.index + 1,
            total = paths.pathCount,
            prompt = prompt,
            promptCandidates = listOf(R.string.penguin_path_task, R.string.penguin_path_next).map(::text),
            feedback = "",
            feedbackCandidates = PenguinTexts.PATH_FEEDBACK.map(::text),
            stage = PenguinStage.Path(level),
            cheerTick = previous?.cheerTick ?: 0,
            wiggleTick = previous?.wiggleTick ?: 0,
        )
        speech.speak(prompt, profile.language)
    }

    private fun addCard(arrow: Arrow) {
        val board = pathStage() ?: return
        if (board.cards.size >= board.level.maxCards) {
            sound.play(SoundEffect.BLOCKED)
            update { it.copy(feedback = text(R.string.penguin_path_full)) }
            return
        }
        updatePath(feedback = "") { it.copy(cards = it.cards + arrow, wrongCard = null, newCardTick = it.newCardTick + 1) }
    }

    private fun removeCard() {
        val board = pathStage() ?: return
        if (board.cards.isEmpty()) {
            sound.play(SoundEffect.BLOCKED)
            return
        }
        updatePath(feedback = "") { it.copy(cards = it.cards.dropLast(1), wrongCard = null) }
    }

    private fun go() {
        val board = pathStage() ?: return
        val paths = paths ?: return
        if (board.cards.isEmpty()) {
            sound.play(SoundEffect.BLOCKED)
            say(R.string.penguin_path_empty)
            return
        }
        waiting = true
        speech.stop()
        val run = paths.run(board.cards)
        updatePath(feedback = "") { it.copy(running = true) }
        run.cells.forEachIndexed { i, cell ->
            later(i * STEP_MS) {
                updatePath {
                    val facingLeft = if (cell.x != it.walker.x) cell.x < it.walker.x else it.facingLeft
                    it.copy(walker = cell, facingLeft = facingLeft, activeCard = i, stepTick = it.stepTick + 1)
                }
                notes.note(STEP_NOTES[i % STEP_NOTES.size], NOTE_S)
            }
        }
        later(run.cells.size * STEP_MS) {
            if (run.outcome == RunOutcome.GOAL) return@later reachedGoal()
            sound.play(SoundEffect.WRONG)
            update { it.copy(wiggleTick = it.wiggleTick + 1) }
            if (run.outcome == RunOutcome.WATER) {
                updatePath { it.copy(wrongCard = run.failedAt, sinking = true, splashTick = it.splashTick + 1) }
                say(R.string.penguin_path_water)
            } else {
                updatePath { it.copy(puzzledTick = it.puzzledTick + 1) }
                say(R.string.penguin_path_short)
            }
            speech.awaitAfterSpeech(PAUSE_AFTER_SPLASH_MS)
            updatePath { it.copy(walker = it.level.start, facingLeft = false, sinking = false, running = false, activeCard = null) }
            val stage = pathStage()
            if (stage != null && paths.failsHere >= HINT_AFTER_FAILS && stage.hint == null) {
                updatePath { it.copy(hint = prints(it.level)) }
                say(R.string.penguin_path_hint)
            }
            waiting = false
        }
    }

    private suspend fun reachedGoal() {
        val paths = paths ?: return
        sound.play(SoundEffect.CORRECT)
        update { it.copy(cheerTick = it.cheerTick + 1) }
        updatePath { it.copy(eaten = true) }
        say(R.string.penguin_path_goal)
        speech.awaitAfterSpeech(PAUSE_AFTER_GOAL_MS)
        paths.next()
        if (paths.finished) {
            val result = paths.finishedResult()
            val closing = if (PenguinSteps.pathPerfect(
                    result.mistakes,
                )
            ) {
                R.string.penguin_result_pathPerfect
            } else {
                R.string.penguin_result_pathDone
            }
            showResult(result, closing)
        } else {
            showPath()
        }
    }

    // --- Shared ----------------------------------------------------------------------------

    /** The shared end of a round (web `finishRound`), with the path variant's own closing words. */
    private suspend fun showResult(result: RoundResult, @StringRes messageRes: Int?) {
        playing = false
        round = null
        paths = null
        val age = profiles.ageOf(profile)
        val outcome = applyRoundResult(progress, profile.id, profile.avatar, age, PenguinSteps, result)
        val language = profile.language
        val base = strings.get(language, messageRes ?: outcome.encouragement.messageRes, profile.name)
        val message = if (outcome.medalEarned) {
            base + " " + strings.get(language, CoreR.string.result_medal, strings.get(language, PenguinSteps.animal.medalNameRes))
        } else {
            base
        }
        when (outcome.reward) {
            Reward.MEDAL -> sound.play(SoundEffect.MEDAL)
            Reward.STAR -> sound.play(SoundEffect.STAR)
            Reward.NONE -> Unit
        }
        _state.value = PenguinUiState.Finished(message, outcome.stars, outcome.medalEarned, outcome.standOpened)
        speech.speak(strings.resultSpeech(language, message, outcome.standOpened), language)
    }

    /** Stopping in the middle of a path round, after the first run, lowers the step (web `recordStopEarly`). */
    private fun recordStopEarly() {
        val paths = paths ?: return
        if (!playing || variant != PenguinVariant.PATH || !paths.started) return
        playing = false
        this.paths = null
        viewModelScope.launch {
            // The screen is left right away; the step must still be stored.
            withContext(NonCancellable) {
                val age = profiles.ageOf(profile)
                applyRoundResult(progress, profile.id, profile.avatar, age, PenguinSteps, paths.stoppedEarlyResult())
            }
        }
    }

    private fun say(@StringRes res: Int) {
        val said = text(res)
        update { it.copy(feedback = said) }
        speech.speak(said, profile.language)
    }

    private fun wherePrompt(@StringRes res: Int, thing: Thing, ref: RefKind): String =
        strings.get(profile.language, res, text(PenguinTexts.thing(thing)), text(PenguinTexts.ref(ref)))

    /** Every prompt "Where is …?" can ask at [step]. */
    private fun wherePrompts(step: Int): List<String> {
        val settings = PenguinSteps.settingsFor(step).where
        val things = if (settings.mixed) Thing.entries else listOf(Thing.FISH)
        val refs = if (settings.refs == 1) listOf(RefKind.PENGUIN) else RefKind.entries
        return settings.relations.flatMap { relation ->
            things.flatMap { thing -> refs.map { ref -> wherePrompt(PenguinTexts.where(relation), thing, ref) } }
        }
    }

    private fun pathStage(): PenguinStage.Path? = (_state.value as? PenguinUiState.Playing)?.stage as? PenguinStage.Path

    private fun update(change: (PenguinUiState.Playing) -> PenguinUiState.Playing) {
        val playing = _state.value as? PenguinUiState.Playing ?: return
        _state.value = change(playing)
    }

    private fun updatePath(feedback: String? = null, change: (PenguinStage.Path) -> PenguinStage.Path) {
        update { playing ->
            val stage = playing.stage as? PenguinStage.Path ?: return@update playing
            playing.copy(stage = change(stage), feedback = feedback ?: playing.feedback)
        }
    }

    private fun text(@StringRes res: Int): String = strings.get(profile.language, res)

    /**
     * Runs [block] after [ms]. The job is registered before it starts: on `Dispatchers.Main.immediate` a launched
     * block runs in place up to its first suspension, so with no delay it may even finish inside this call.
     */
    private fun later(ms: Long, block: suspend () -> Unit): Job {
        val job = viewModelScope.launch(start = CoroutineStart.LAZY) {
            delay(ms)
            block()
        }
        timers += job
        job.invokeOnCompletion { timers.remove(job) }
        job.start()
        return job
    }

    private fun clearTimers() {
        // Cancelling completes a job, whose completion handler removes it from [timers]: iterate over a copy.
        val running = timers.toList()
        timers.clear()
        running.forEach { it.cancel() }
    }

    override fun onCleared() {
        speech.stop()
    }

    internal companion object {
        const val PAUSE_AFTER_RIGHT_MS = 1_500L
        const val PAUSE_AFTER_WRONG_MS = 2_600L
        const val STEP_MS = 480L
        const val PAUSE_AFTER_GOAL_MS = 1_900L
        const val PAUSE_AFTER_SPLASH_MS = 1_700L
        const val HINT_AFTER_FAILS = 2

        /** A cheerful scale for the penguin's steps. */
        val STEP_NOTES = listOf(523.0, 587.0, 659.0, 784.0, 880.0, 1047.0)

        /** How long a step note sounds, in seconds (web `sound.note(frequency, 0.25)`). */
        const val NOTE_S = 0.25

        /** The paw prints of the shortest way, on every floe but the fish's. */
        fun prints(level: PathLevel): List<Cell> {
            var at = level.start
            return level.shortest.dropLast(1).map { arrow ->
                at += arrow
                at
            }
        }
    }
}
