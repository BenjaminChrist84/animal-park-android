package io.github.benjaminchrist84.animalpark.feature.bear

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.benjaminchrist84.animalpark.core.data.ProfileRepository
import io.github.benjaminchrist84.animalpark.core.data.ProgressRepository
import io.github.benjaminchrist84.animalpark.core.domain.Reward
import io.github.benjaminchrist84.animalpark.core.domain.applyRoundResult
import io.github.benjaminchrist84.animalpark.core.i18n.LocalizedStrings
import io.github.benjaminchrist84.animalpark.core.i18n.medalNameRes
import io.github.benjaminchrist84.animalpark.core.input.Command
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.Profile
import io.github.benjaminchrist84.animalpark.core.sound.SoundEffect
import io.github.benjaminchrist84.animalpark.core.sound.SoundEffects
import io.github.benjaminchrist84.animalpark.core.speech.Speech
import io.github.benjaminchrist84.animalpark.core.ui.resultSpeech
import io.github.benjaminchrist84.animalpark.feature.bear.logic.BearAi
import io.github.benjaminchrist84.animalpark.feature.bear.logic.BearOutcome
import io.github.benjaminchrist84.animalpark.feature.bear.logic.BearSettings
import io.github.benjaminchrist84.animalpark.feature.bear.logic.BearSteps
import io.github.benjaminchrist84.animalpark.feature.bear.logic.Board
import io.github.benjaminchrist84.animalpark.feature.bear.logic.Cell
import io.github.benjaminchrist84.animalpark.feature.bear.logic.Player
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random
import io.github.benjaminchrist84.animalpark.core.i18n.R as CoreR

/** Target ids of columns in [Command.Select]. */
object ColumnTargets {
    private const val PREFIX = "column:"

    fun of(column: Int): String = "$PREFIX$column"

    /** The column of a select command, or `null` if it selects something else. */
    fun columnOf(command: Command): Int? {
        val target = (command as? Command.Select)?.target ?: return null
        if (!target.startsWith(PREFIX)) return null
        return target.removePrefix(PREFIX).toIntOrNull()
    }
}

/** What the bear does beside the board. */
enum class BearMood { IDLE, THINKING, CHEER, SPORT }

/** The disc that was dropped last; a new [serial] starts its fall animation. */
data class DroppedDisc(val cell: Cell, val player: Player, val serial: Int)

sealed interface BearUiState {
    data object Loading : BearUiState

    data class Playing(
        val columns: Int,
        val rows: Int,
        /** The discs, indexed `[column][row]`; row 0 is the bottom. */
        val cells: List<List<Player?>>,
        val prompt: String,
        /** The feedback line; empty hides the status. */
        val feedback: String,
        /** Whose token the status shows, or none. */
        val turnToken: Player?,
        val hoverColumn: Int,
        val hoverVisible: Boolean,
        val lastDrop: DroppedDisc?,
        /** Grows every time the child taps a full column: the floating disc shakes. */
        val shakeSerial: Int,
        val winLine: List<Cell>?,
        val mood: BearMood,
        val outcome: BearOutcome?,
    ) : BearUiState

    data class Finished(val message: String, val stars: Int, val medalEarned: Boolean, val newStand: Animal? = null) : BearUiState
}

/**
 * The bear's Connect Four (web: `bearGame.js`): the child (red) starts, then child and bear take turns.
 * The child taps a column, or chooses one with the arrow keys and drops with Enter.
 * A win gives a star; a draw keeps the step; a loss makes the next game easier.
 */
class BearGameViewModel(
    private val profiles: ProfileRepository,
    private val progress: ProgressRepository,
    private val speech: Speech,
    private val sound: SoundEffects,
    private val strings: LocalizedStrings,
    private val random: Random,
) : ViewModel() {
    private val _state = MutableStateFlow<BearUiState>(BearUiState.Loading)
    val state: StateFlow<BearUiState> = _state.asStateFlow()

    private lateinit var profile: Profile
    private lateinit var settings: BearSettings
    private lateinit var board: Board
    private var turn = Turn.CHILD
    private var hover = 0
    private var dropSerial = 0
    private var gameJob: Job? = null

    private enum class Turn { CHILD, BEAR, OVER }

    init {
        startRound()
    }

    fun startRound() {
        gameJob?.cancel()
        gameJob = viewModelScope.launch {
            profile = profiles.activeProfile.filterNotNull().first()
            val age = profiles.ageOf(profile)
            val step = progress.step(profile.id, BearSteps.animal) ?: BearSteps.startStepForAge(age)
            settings = BearSteps.settings(step)
            board = settings.newBoard()
            turn = Turn.CHILD
            hover = settings.columns / 2
            val prompt = prompt()
            _state.value = BearUiState.Playing(
                columns = settings.columns,
                rows = settings.rows,
                cells = board.snapshot(),
                prompt = prompt,
                feedback = text(R.string.bear_yourTurn),
                turnToken = Player.CHILD,
                hoverColumn = hover,
                hoverVisible = true,
                lastDrop = null,
                shakeSerial = 0,
                winLine = null,
                mood = BearMood.IDLE,
                outcome = null,
            )
            speech.speak(prompt, profile.language)
        }
    }

    /** Handles generic commands: a column ([ColumnTargets]), left/right and confirm; quitting is handled by the screen. */
    fun onCommand(command: Command) {
        if (_state.value !is BearUiState.Playing) return
        val column = ColumnTargets.columnOf(command)
        when {
            column != null -> {
                hover = column
                childPlays(column)
            }
            command is Command.Direction && command.dx != 0 -> moveHover(command.dx)
            command == Command.Confirm -> childPlays(hover)
        }
    }

    fun hearAgain() {
        if (_state.value !is BearUiState.Playing) return
        speech.speak(prompt(), profile.language)
    }

    fun quit() {
        gameJob?.cancel()
        speech.stop()
    }

    private fun prompt(): String = text(if (settings.connect == 3) R.string.bear_task_three else R.string.bear_task_four)

    private fun text(id: Int, vararg args: Any): String = strings.get(profile.language, id, *args)

    private inline fun updatePlaying(change: (BearUiState.Playing) -> BearUiState.Playing) {
        _state.update { if (it is BearUiState.Playing) change(it) else it }
    }

    private fun moveHover(dx: Int) {
        if (turn != Turn.CHILD) return
        hover = (hover + dx).coerceIn(0, settings.columns - 1)
        updatePlaying { it.copy(hoverColumn = hover, hoverVisible = true) }
    }

    private fun childPlays(column: Int) {
        if (turn != Turn.CHILD) return
        if (!board.canDrop(column)) {
            sound.play(SoundEffect.BLOCKED)
            updatePlaying { it.copy(hoverColumn = column, hoverVisible = true, shakeSerial = it.shakeSerial + 1) }
            return
        }
        turn = Turn.BEAR
        gameJob = viewModelScope.launch {
            updatePlaying { it.copy(feedback = "", hoverColumn = column, hoverVisible = false) }
            val childEnd = place(column, Player.CHILD)
            if (childEnd != null) return@launch end(if (childEnd == End.WIN) BearOutcome.WIN else BearOutcome.DRAW)

            updatePlaying { it.copy(feedback = text(R.string.bear_turn), turnToken = Player.BEAR, mood = BearMood.THINKING) }
            delay(BEAR_THINKS_MS)
            updatePlaying { it.copy(mood = BearMood.IDLE) }
            val bearEnd = place(BearAi.chooseColumn(board, settings, random), Player.BEAR)
            if (bearEnd != null) return@launch end(if (bearEnd == End.WIN) BearOutcome.LOSE else BearOutcome.DRAW)

            turn = Turn.CHILD
            // On the easy steps the bear warns when it could win with its next disc.
            val warning = settings.hints && BearAi.bearThreats(board).isNotEmpty()
            val shown = if (board.canDrop(hover)) hover else board.validColumns()[0]
            updatePlaying {
                it.copy(
                    turnToken = Player.CHILD,
                    hoverColumn = shown,
                    hoverVisible = true,
                    feedback = text(if (warning) R.string.bear_hint else R.string.bear_yourTurn),
                )
            }
            if (warning) speech.speak(text(R.string.bear_hint), profile.language)
        }
    }

    private enum class End { WIN, DRAW }

    /** Drops a disc, waits for its fall, and tells whether the game is over. */
    private suspend fun place(column: Int, player: Player): End? {
        val row = board.drop(column, player)
        val disc = DroppedDisc(Cell(column, row), player, ++dropSerial)
        updatePlaying { it.copy(cells = board.snapshot(), lastDrop = disc) }
        delay(DropMotion.durationMs(settings.rows, row))
        val line = board.lineThrough(column, row)
        if (line != null) {
            updatePlaying { it.copy(winLine = line) }
            return End.WIN
        }
        return if (board.isFull()) End.DRAW else null
    }

    private suspend fun end(outcome: BearOutcome) {
        turn = Turn.OVER
        when (outcome) {
            BearOutcome.WIN -> sound.play(SoundEffect.CORRECT)
            BearOutcome.LOSE -> sound.play(SoundEffect.WRONG)
            BearOutcome.DRAW -> Unit
        }
        val endText = text(
            when (outcome) {
                BearOutcome.WIN -> R.string.bear_end_win
                BearOutcome.LOSE -> R.string.bear_end_lose
                BearOutcome.DRAW -> R.string.bear_end_draw
            },
        )
        updatePlaying {
            it.copy(
                hoverVisible = false,
                mood = if (outcome == BearOutcome.LOSE) BearMood.CHEER else BearMood.SPORT,
                outcome = outcome,
                turnToken = when (outcome) {
                    BearOutcome.WIN -> Player.CHILD
                    BearOutcome.LOSE -> Player.BEAR
                    BearOutcome.DRAW -> null
                },
                feedback = endText,
            )
        }
        speech.speak(endText, profile.language)
        delay(PAUSE_BEFORE_RESULT_MS)
        finish(outcome)
    }

    private suspend fun finish(outcome: BearOutcome) {
        val result = outcome.roundResult()
        val age = profiles.ageOf(profile)
        val roundOutcome = applyRoundResult(progress, profile.id, profile.avatar, age, BearSteps, result)
        val base = text(
            when (outcome) {
                BearOutcome.WIN -> R.string.bear_result_win
                BearOutcome.LOSE -> R.string.bear_result_lose
                BearOutcome.DRAW -> R.string.bear_result_draw
            },
            profile.name,
        )
        val message = if (roundOutcome.medalEarned) {
            base + " " + text(CoreR.string.result_medal, text(BearSteps.animal.medalNameRes))
        } else {
            base
        }
        when (roundOutcome.reward) {
            Reward.MEDAL -> sound.play(SoundEffect.MEDAL)
            Reward.STAR -> sound.play(SoundEffect.STAR)
            Reward.NONE -> Unit
        }
        _state.value = BearUiState.Finished(message, roundOutcome.stars, roundOutcome.medalEarned, roundOutcome.standOpened)
        speech.speak(strings.resultSpeech(profile.language, message, roundOutcome.standOpened), profile.language)
    }

    override fun onCleared() {
        speech.stop()
    }

    companion object {
        const val BEAR_THINKS_MS = 700L
        const val PAUSE_BEFORE_RESULT_MS = 2_200L
    }
}
