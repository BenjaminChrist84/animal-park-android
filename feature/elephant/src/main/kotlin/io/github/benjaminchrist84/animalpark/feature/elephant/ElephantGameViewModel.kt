package io.github.benjaminchrist84.animalpark.feature.elephant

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
import io.github.benjaminchrist84.animalpark.core.model.Profile
import io.github.benjaminchrist84.animalpark.core.model.RoundResult
import io.github.benjaminchrist84.animalpark.core.sound.SoundEffect
import io.github.benjaminchrist84.animalpark.core.sound.SoundEffects
import io.github.benjaminchrist84.animalpark.core.speech.Speech
import io.github.benjaminchrist84.animalpark.core.ui.messageRes
import io.github.benjaminchrist84.animalpark.feature.elephant.logic.ElephantSteps
import io.github.benjaminchrist84.animalpark.feature.elephant.logic.ElephantTarget
import io.github.benjaminchrist84.animalpark.feature.elephant.logic.ElephantTasks
import io.github.benjaminchrist84.animalpark.feature.elephant.logic.ElephantVariant
import io.github.benjaminchrist84.animalpark.feature.elephant.logic.MemoryBoard
import io.github.benjaminchrist84.animalpark.feature.elephant.logic.MemoryClosing
import io.github.benjaminchrist84.animalpark.feature.elephant.logic.MissingTask
import io.github.benjaminchrist84.animalpark.feature.elephant.logic.MistakeReason
import io.github.benjaminchrist84.animalpark.feature.elephant.logic.TurnOutcome
import io.github.benjaminchrist84.animalpark.feature.elephant.logic.memoryClosing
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

/** A memory card as drawn: face up while open in a try or found. */
data class MemoryCardUi(val id: Int, val picture: String, val up: Boolean, val matched: Boolean)

/** Cards to shake once; [tick] restarts the shake. */
data class CardShake(val cards: List<Int>, val tick: Int)

/** The phases of a "What is missing?" task (web `phase`). */
enum class MissingPhase {
    /** The pictures are shown; "Ready!" covers them early. */
    LOOK,

    /** The curtain is down. */
    COVERED,

    /** The pictures are back without one; the child chooses. */
    ANSWER,

    /** Answered: the missing picture is back. */
    DONE,
}

sealed interface ElephantStage {
    data class Memory(
        val cards: List<MemoryCardUi>,
        /** Pictures of the found pairs in the order they were found; one dot per pair under the board. */
        val found: List<String>,
        val pairs: Int,
        val shake: CardShake?,
    ) : ElephantStage

    data class Missing(
        val current: Int,
        val total: Int,
        val task: MissingTask,
        val phase: MissingPhase,
        /** The chosen picture once answered. */
        val chosen: String? = null,
    ) : ElephantStage
}

sealed interface ElephantUiState {
    data object Loading : ElephantUiState

    data class Playing(
        val stage: ElephantStage,
        val prompt: String,
        /** The elephant's last line under the stage; empty when there is none. */
        val feedback: String,
        /** Feedback is shown: selections are ignored. */
        val waiting: Boolean,
        /** Restart the elephant's cheer / wiggle. */
        val cheerTick: Int,
        val wiggleTick: Int,
    ) : ElephantUiState

    data class Finished(val message: String, val stars: Int, val medalEarned: Boolean) : ElephantUiState
}

/**
 * Runs the elephant's memory game (web `elephantGame.js`). Each round picks one variant:
 * - memory: one board of cards; the round is completed when all pairs are found with at most
 *   [MemoryBoard.MAX_MISTAKES] mistakes (see [MemoryBoard] for what counts as one)
 * - missing: [tasksPerRound] tasks, one try each as in a quiz: a wrong picture is a mistake, and a round
 *   without mistakes gives a star
 */
class ElephantGameViewModel(
    private val profiles: ProfileRepository,
    private val progress: ProgressRepository,
    private val speech: Speech,
    private val sound: SoundEffects,
    private val strings: LocalizedStrings,
    private val random: Random,
) : ViewModel() {
    private val _state = MutableStateFlow<ElephantUiState>(ElephantUiState.Loading)
    val state: StateFlow<ElephantUiState> = _state.asStateFlow()

    private lateinit var profile: Profile
    private var variant: ElephantVariant? = null
    private var board: MemoryBoard? = null
    private val found = mutableListOf<String>()
    private var round: Round<MissingTask>? = null
    private var lookTimer: Job? = null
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
            val step = progress.step(profile.id, ElephantSteps.animal) ?: ElephantSteps.startStepForAge(age)
            val picked = ElephantSteps.pickVariant(random)
            variant = picked
            board = null
            round = null
            found.clear()
            when (picked) {
                ElephantVariant.MEMORY -> {
                    val memory = MemoryBoard(ElephantTasks.createMemoryDeck(step, random))
                    board = memory
                    val prompt = text(R.string.elephant_task_memory)
                    _state.value = ElephantUiState.Playing(
                        stage = memoryStage(memory, shake = null),
                        prompt = prompt,
                        feedback = "",
                        waiting = false,
                        cheerTick = 0,
                        wiggleTick = 0,
                    )
                    speech.speak(prompt, profile.language)
                }
                ElephantVariant.MISSING -> {
                    round = Round(tasksPerRound(age)) { ElephantTasks.createMissingTask(step, random) }
                    _state.value = ElephantUiState.Playing(
                        stage = missingStage(MissingPhase.LOOK),
                        prompt = "",
                        feedback = "",
                        waiting = false,
                        cheerTick = 0,
                        wiggleTick = 0,
                    )
                    showMissingTask()
                }
            }
        }
    }

    /** Handles [Command.Select] with an [ElephantTarget] id. Quitting and keyboard focus are handled by the screen. */
    fun onCommand(command: Command) {
        val target = (command as? Command.Select)?.let { ElephantTarget.parse(it.target) } ?: return
        val playing = _state.value as? ElephantUiState.Playing ?: return
        if (playing.waiting) return
        when {
            target is ElephantTarget.Card && variant == ElephantVariant.MEMORY -> turnCard(target.card)
            target is ElephantTarget.Ready && variant == ElephantVariant.MISSING -> cover()
            target is ElephantTarget.Option && variant == ElephantVariant.MISSING -> chooseOption(target.picture)
        }
    }

    fun hearAgain() {
        val playing = _state.value as? ElephantUiState.Playing ?: return
        if (playing.prompt.isNotEmpty()) speech.speak(playing.prompt, profile.language)
    }

    fun quit() {
        cancelTimers()
        speech.stop()
    }

    // --- Memory -------------------------------------------------------------------

    private fun turnCard(id: Int) {
        val board = board ?: return
        val outcome = board.turn(id) ?: return
        val playing = playing() ?: return
        var next = playing.copy(stage = memoryStage(board, shake = null), feedback = "")
        when (outcome) {
            is TurnOutcome.First -> _state.value = next
            is TurnOutcome.Pair -> {
                found += board.cards[outcome.cards[0]].picture
                sound.play(SoundEffect.CORRECT)
                next = next.copy(stage = memoryStage(board, shake = null), cheerTick = next.cheerTick + 1)
                if (board.finished) {
                    say(next.copy(waiting = true), praise())
                    later(PAUSE_AFTER_LAST_PAIR_MS) { finish(board.result(), memoryClosing(board.result())) }
                } else {
                    say(next, R.string.elephant_pair)
                }
            }
            is TurnOutcome.NoPair -> {
                next = next.copy(waiting = true)
                if (outcome.mistake) {
                    sound.play(SoundEffect.WRONG)
                    next = next.copy(
                        stage = memoryStage(board, CardShake(outcome.cards, ++ticks)),
                        wiggleTick = next.wiggleTick + 1,
                    )
                    say(
                        next,
                        if (outcome.reason ==
                            MistakeReason.SEEN_CARD
                        ) {
                            R.string.elephant_mistake_seenCard
                        } else {
                            R.string.elephant_mistake_seenPartner
                        },
                    )
                } else {
                    say(next, R.string.elephant_noPair)
                }
                later(SHOW_NO_PAIR_MS) {
                    board.hide()
                    val current = playing() ?: return@later
                    val stage = current.stage as? ElephantStage.Memory
                    _state.value = current.copy(stage = memoryStage(board, stage?.shake), waiting = false)
                }
            }
        }
    }

    private fun memoryStage(board: MemoryBoard, shake: CardShake?) = ElephantStage.Memory(
        cards = board.cards.map { card ->
            val matched = board.isMatched(card.id)
            MemoryCardUi(card.id, card.picture, up = matched || card.id in board.open, matched = matched)
        },
        found = found.toList(),
        pairs = board.pairs,
        shake = shake,
    )

    // --- What is missing? -----------------------------------------------------------

    private fun missingStage(phase: MissingPhase): ElephantStage.Missing {
        val round = checkNotNull(round)
        return ElephantStage.Missing(round.number, round.total, round.current, phase)
    }

    private fun showMissingTask() {
        val round = round ?: return
        val playing = playing() ?: return
        val prompt = text(R.string.elephant_task_look)
        _state.value = playing.copy(stage = missingStage(MissingPhase.LOOK), prompt = prompt, feedback = "", waiting = false)
        speech.speak(prompt, profile.language)
        lookTimer = later(round.current.lookMs) { cover() }
    }

    private fun cover() {
        val playing = playing() ?: return
        val stage = playing.stage as? ElephantStage.Missing ?: return
        if (stage.phase != MissingPhase.LOOK) return
        lookTimer?.let {
            it.cancel()
            timers.remove(it)
        }
        lookTimer = null
        _state.value = playing.copy(stage = stage.copy(phase = MissingPhase.COVERED))
        speech.stop()
        later(COVERED_MS) {
            val current = playing() ?: return@later
            val covered = current.stage as? ElephantStage.Missing ?: return@later
            val prompt = text(R.string.elephant_task_missing)
            _state.value = current.copy(stage = covered.copy(phase = MissingPhase.ANSWER), prompt = prompt)
            speech.speak(prompt, profile.language)
        }
    }

    private fun chooseOption(picture: String) {
        val round = round ?: return
        val playing = playing() ?: return
        val stage = playing.stage as? ElephantStage.Missing ?: return
        if (stage.phase != MissingPhase.ANSWER) return
        val correct = round.answer(picture)
        var next = playing.copy(stage = stage.copy(phase = MissingPhase.DONE, chosen = picture), waiting = true)
        if (correct) {
            sound.play(SoundEffect.CORRECT)
            next = next.copy(cheerTick = next.cheerTick + 1)
            say(next, praise())
        } else {
            sound.play(SoundEffect.WRONG)
            next = next.copy(wiggleTick = next.wiggleTick + 1)
            say(next, R.string.elephant_wrong)
        }
        later(if (correct) PAUSE_AFTER_RIGHT_MS else PAUSE_AFTER_WRONG_MS) {
            if (round.next()) showMissingTask() else finish(round.result(), closing = null)
        }
    }

    // --- Shared ---------------------------------------------------------------------

    /** The shared end of a round (web `finishRound`); [closing] replaces the quiz encouragement in memory. */
    private suspend fun finish(result: RoundResult, closing: MemoryClosing?) {
        val age = profiles.ageOf(profile)
        val outcome = applyRoundResult(progress, profile.id, profile.avatar, age, ElephantSteps, result)
        val language = profile.language
        val base = when (closing) {
            MemoryClosing.STAR -> strings.get(language, R.string.elephant_result_memoryStar, profile.name)
            MemoryClosing.TRY -> strings.get(language, R.string.elephant_result_memoryTry)
            null -> strings.get(language, outcome.encouragement.messageRes, profile.name)
        }
        val message = if (outcome.medalEarned) {
            base + " " + strings.get(language, CoreR.string.result_medal, strings.get(language, ElephantSteps.animal.medalNameRes))
        } else {
            base
        }
        when (outcome.reward) {
            Reward.MEDAL -> sound.play(SoundEffect.MEDAL)
            Reward.STAR -> sound.play(SoundEffect.STAR)
            Reward.NONE -> Unit
        }
        board = null
        round = null
        _state.value = ElephantUiState.Finished(message, outcome.stars, outcome.medalEarned)
        speech.speak(message, language)
    }

    private fun say(next: ElephantUiState.Playing, @StringRes line: Int) {
        val text = text(line)
        _state.value = next.copy(feedback = text)
        speech.speak(text, profile.language)
    }

    @StringRes
    private fun praise(): Int = random.pick(PRAISE)

    private fun text(@StringRes res: Int): String = strings.get(profile.language, res)

    private fun playing(): ElephantUiState.Playing? = _state.value as? ElephantUiState.Playing

    private fun later(ms: Long, block: suspend () -> Unit): Job {
        lateinit var job: Job
        job = viewModelScope.launch {
            delay(ms)
            timers.remove(job)
            block()
        }
        timers += job
        return job
    }

    private fun cancelTimers() {
        timers.forEach { it.cancel() }
        timers.clear()
        lookTimer = null
    }

    override fun onCleared() {
        speech.stop()
    }

    internal companion object {
        const val SHOW_NO_PAIR_MS = 1_300L
        const val PAUSE_AFTER_LAST_PAIR_MS = 1_600L
        const val COVERED_MS = 1_300L
        const val PAUSE_AFTER_RIGHT_MS = 1_800L
        const val PAUSE_AFTER_WRONG_MS = 2_800L
        private val PRAISE = listOf(R.string.elephant_praise_1, R.string.elephant_praise_2, R.string.elephant_praise_3)
    }
}
