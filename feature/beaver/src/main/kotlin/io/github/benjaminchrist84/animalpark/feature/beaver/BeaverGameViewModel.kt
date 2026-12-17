package io.github.benjaminchrist84.animalpark.feature.beaver

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.benjaminchrist84.animalpark.core.data.ProfileRepository
import io.github.benjaminchrist84.animalpark.core.data.ProgressRepository
import io.github.benjaminchrist84.animalpark.core.domain.Reward
import io.github.benjaminchrist84.animalpark.core.domain.applyRoundResult
import io.github.benjaminchrist84.animalpark.core.domain.pick
import io.github.benjaminchrist84.animalpark.core.i18n.LocalizedStrings
import io.github.benjaminchrist84.animalpark.core.i18n.medalNameRes
import io.github.benjaminchrist84.animalpark.core.input.Command
import io.github.benjaminchrist84.animalpark.core.model.Profile
import io.github.benjaminchrist84.animalpark.core.sound.SoundEffect
import io.github.benjaminchrist84.animalpark.core.sound.SoundEffects
import io.github.benjaminchrist84.animalpark.core.speech.Speech
import io.github.benjaminchrist84.animalpark.feature.beaver.logic.BeaverClosing
import io.github.benjaminchrist84.animalpark.feature.beaver.logic.BeaverSteps
import io.github.benjaminchrist84.animalpark.feature.beaver.logic.BeaverTarget
import io.github.benjaminchrist84.animalpark.feature.beaver.logic.PieceEdges
import io.github.benjaminchrist84.animalpark.feature.beaver.logic.PlaceOutcome
import io.github.benjaminchrist84.animalpark.feature.beaver.logic.PuzzleRound
import io.github.benjaminchrist84.animalpark.feature.beaver.logic.SelectOutcome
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

/** A one-off animation on [target] (a piece or a place); a new [tick] restarts it (web `restart(node, class)`). */
data class Flash(val target: Int, val tick: Int)

/** Which kind of target the keyboard focus should jump to (web `focusFirst(kind)`); a new [tick] asks again. */
data class FocusRequest(val pieces: Boolean, val tick: Int)

sealed interface BeaverUiState {
    data object Loading : BeaverUiState

    /** A running round: the frame with its places, the tray, and what the beaver says. */
    data class Playing(
        val cols: Int,
        val rows: Int,
        /** How strongly the finished picture shows in the frame (0: not at all; then a box lid shows it). */
        val preview: Float,
        val picture: String,
        val edges: List<PieceEdges>,
        /** The tray order at the start of the picture (pieces are named "piece 1", "piece 2"… by it). */
        val order: List<Int>,
        /** Pieces not placed yet, in tray order. */
        val tray: List<Int>,
        /** Placed pieces, in the order they were placed. */
        val placed: List<Int>,
        /** The whole picture is built: it shows without seams. */
        val done: Boolean,
        /** Picture number (from 1) and pictures in the round. */
        val current: Int,
        val total: Int,
        /** The lifted piece, and the place that lights up for it after two wrong tries. */
        val selected: Int?,
        val help: Int?,
        val prompt: String,
        /** The beaver's last line under the frame; empty when there is none. */
        val feedback: String,
        /** A finished picture is shown: taps are ignored. */
        val waiting: Boolean,
        val cheerTick: Int = 0,
        val wiggleTick: Int = 0,
        val nudgeTick: Int = 0,
        /** Restarts the frame's pop and the big burst when a picture is done. */
        val doneTick: Int = 0,
        val wrongPlace: Flash? = null,
        val backPiece: Flash? = null,
        val popPlace: Flash? = null,
        val focusRequest: FocusRequest? = null,
    ) : BeaverUiState

    data class Finished(val message: String, val stars: Int, val medalEarned: Boolean) : BeaverUiState
}

/**
 * Runs the beaver's puzzle game (web `beaverGame.js`): the beaver builds pictures with the child. The child taps a
 * piece in the tray, then its place in the frame. A wrong place is one mistake and the piece goes back; after two wrong
 * tries with the same piece its place lights up. A round is one to three pictures; finishing them all completes the
 * round and earns a star. Mistakes only move the step (the rabbit's rule).
 */
class BeaverGameViewModel(
    private val profiles: ProfileRepository,
    private val progress: ProgressRepository,
    private val speech: Speech,
    private val sound: SoundEffects,
    private val strings: LocalizedStrings,
    private val random: Random,
) : ViewModel() {
    private val _state = MutableStateFlow<BeaverUiState>(BeaverUiState.Loading)
    val state: StateFlow<BeaverUiState> = _state.asStateFlow()

    private lateinit var profile: Profile
    private var round: PuzzleRound? = null
    private var waiting = false

    /** What "hear again" reads; may say more than is shown (the box hint: the box picture shows it already). */
    private var spokenPrompt = ""

    /** "Where does it go?" is said only at the first pick of a round. */
    private var pickedOnce = false
    private var ticks = 0
    private val timers = mutableSetOf<Job>()

    init {
        startRound()
    }

    fun startRound() {
        clearTimers()
        viewModelScope.launch {
            profile = profiles.activeProfile.filterNotNull().first()
            val age = profiles.ageOf(profile)
            val step = progress.step(profile.id, BeaverSteps.animal) ?: BeaverSteps.startStepForAge(age)
            val puzzles = PuzzleRound(step, random)
            round = puzzles
            waiting = false
            pickedOnce = false
            _state.value = puzzleState(puzzles, prompt = "")
            val intro = text(R.string.beaver_intro)
            prompt(intro, if (puzzles.settings.preview > 0f) intro else "$intro ${text(R.string.beaver_boxHint)}")
        }
    }

    /** Handles [Command.Select] with a [BeaverTarget] id. Quitting and moving the keyboard focus are handled by the screen. */
    fun onCommand(command: Command) {
        val target = (command as? Command.Select)?.let { BeaverTarget.parse(it.target) } ?: return
        if (round == null || waiting) return
        when (target) {
            is BeaverTarget.Piece -> pickPiece(target.piece, target.viaKeyboard)
            is BeaverTarget.Place -> putOnPlace(target.place, target.viaKeyboard)
        }
    }

    fun hearAgain() {
        if (spokenPrompt.isNotEmpty()) speech.speak(spokenPrompt, profile.language)
    }

    /** Leaves the game; in the middle of a round (after the first tap) that lowers the step. */
    fun quit() {
        recordStopEarly()
        clearTimers()
        speech.stop()
    }

    private fun pickPiece(piece: Int, viaKeyboard: Boolean) {
        val round = round ?: return
        val outcome = round.select(piece) ?: return
        update { it.copy(selected = round.selected, help = round.helpPlace, feedback = "") }
        if (outcome != SelectOutcome.SELECTED) return
        if (round.helpPlace != null) {
            say(R.string.beaver_help)
        } else if (!pickedOnce) {
            say(R.string.beaver_picked)
        }
        pickedOnce = true
        if (viaKeyboard) focusFirst(pieces = false)
    }

    private fun putOnPlace(place: Int, viaKeyboard: Boolean) {
        val round = round ?: return
        val piece = round.selected
        val outcome = round.place(place) ?: return
        if (outcome == PlaceOutcome.NO_PIECE) {
            update { it.copy(nudgeTick = it.nudgeTick + 1) }
            say(R.string.beaver_pickFirst)
            return
        }
        if (outcome == PlaceOutcome.WRONG) {
            ticks++
            update {
                it.copy(
                    selected = null,
                    help = null,
                    wrongPlace = Flash(place, ticks),
                    backPiece = piece?.let { p -> Flash(p, ticks) },
                    wiggleTick = it.wiggleTick + 1,
                )
            }
            sound.play(SoundEffect.WRONG)
            say(R.string.beaver_wrong)
            if (viaKeyboard) focusFirst(pieces = true)
            return
        }
        ticks++
        update {
            it.copy(
                selected = null,
                help = null,
                tray = round.puzzle.tray,
                placed = round.puzzle.placed.toList(),
                popPlace = Flash(place, ticks),
                cheerTick = it.cheerTick + 1,
            )
        }
        sound.play(SoundEffect.CORRECT)
        if (outcome == PlaceOutcome.RIGHT) {
            speech.stop()
            say(random.pick(PRAISE), speak = false)
            if (viaKeyboard) focusFirst(pieces = true)
            return
        }
        // The picture is done.
        waiting = true
        update { it.copy(done = true, waiting = true, doneTick = it.doneTick + 1) }
        say(R.string.beaver_done, text(pictureNameRes(round.puzzle.picture)))
        afterSpeech(PAUSE_AFTER_PICTURE_MS) {
            if (outcome == PlaceOutcome.ROUND_DONE) {
                showResult()
                return@afterSpeech
            }
            round.nextPuzzle()
            _state.value = puzzleState(round, prompt = "", previous = playing())
            prompt(text(R.string.beaver_next))
            waiting = false
        }
    }

    /** The state for the current picture: an empty frame and all its pieces in the tray. */
    private fun puzzleState(round: PuzzleRound, prompt: String, previous: BeaverUiState.Playing? = null): BeaverUiState.Playing {
        val puzzle = round.puzzle
        val playing = BeaverUiState.Playing(
            cols = round.settings.cols,
            rows = round.settings.rows,
            preview = round.settings.preview,
            picture = puzzle.picture,
            edges = puzzle.edges,
            order = puzzle.tray,
            tray = puzzle.tray,
            placed = puzzle.placed.toList(),
            done = false,
            current = round.index + 1,
            total = round.puzzleCount,
            selected = null,
            help = null,
            prompt = prompt,
            feedback = "",
            waiting = false,
        )
        // Keep the beaver's animation counters, so a new picture does not replay them.
        return previous?.let { playing.copy(cheerTick = it.cheerTick, wiggleTick = it.wiggleTick, nudgeTick = it.nudgeTick) } ?: playing
    }

    /** Shows [shown] as the prompt and reads [spoken]. */
    private fun prompt(shown: String, spoken: String = shown) {
        spokenPrompt = spoken
        update { it.copy(prompt = shown) }
        speech.speak(spoken, profile.language)
    }

    private fun say(@StringRes line: Int, vararg args: Any, speak: Boolean = true) {
        val text = strings.get(profile.language, line, *args)
        update { it.copy(feedback = text) }
        if (speak) speech.speak(text, profile.language)
    }

    private fun focusFirst(pieces: Boolean) {
        ticks++
        update { it.copy(focusRequest = FocusRequest(pieces, ticks)) }
    }

    /** The shared end of a round (web `finishRound`) with the beaver's own closing words. */
    private suspend fun showResult() {
        val round = round ?: return
        val result = round.result()
        val age = profiles.ageOf(profile)
        val outcome = applyRoundResult(progress, profile.id, profile.avatar, age, BeaverSteps, result)
        val language = profile.language
        val closing = if (round.closing == BeaverClosing.PERFECT) R.string.beaver_result_perfect else R.string.beaver_result_done
        val base = strings.get(language, closing, profile.name)
        val message = if (outcome.medalEarned) {
            base + " " + strings.get(language, CoreR.string.result_medal, strings.get(language, BeaverSteps.animal.medalNameRes))
        } else {
            base
        }
        when (outcome.reward) {
            Reward.MEDAL -> sound.play(SoundEffect.MEDAL)
            Reward.STAR -> sound.play(SoundEffect.STAR)
            Reward.NONE -> Unit
        }
        this.round = null
        waiting = false
        _state.value = BeaverUiState.Finished(message, outcome.stars, outcome.medalEarned)
        speech.speak(message, language)
    }

    /** Stopping in the middle of a round (after the first tap) lowers the step (web `recordStopEarly`). */
    private fun recordStopEarly() {
        val round = round ?: return
        if (round.completed || !round.started) return
        this.round = null
        viewModelScope.launch {
            // The screen is left right away; the step must still be stored.
            withContext(NonCancellable) {
                val age = profiles.ageOf(profile)
                applyRoundResult(progress, profile.id, profile.avatar, age, BeaverSteps, round.stoppedEarlyResult())
            }
        }
    }

    /**
     * Calls [block] once at least [minMs] have passed and the voice is quiet (web `afterSpeech`): a new text would cut
     * off the feedback being read. If the voice was heard, a short breath follows; a voice that never reports its end
     * is waited for at most [MAX_SPEECH_WAIT_MS].
     */
    private fun afterSpeech(minMs: Long, block: suspend () -> Unit) {
        later(minMs) {
            var waited = 0L
            var heard = false
            while (speech.isSpeaking && waited < MAX_SPEECH_WAIT_MS) {
                heard = true
                delay(SPEECH_POLL_MS)
                waited += SPEECH_POLL_MS
            }
            if (heard) delay(SPEECH_BREATH_MS)
            block()
        }
    }

    private fun update(change: (BeaverUiState.Playing) -> BeaverUiState.Playing) {
        val playing = playing() ?: return
        _state.value = change(playing)
    }

    private fun playing(): BeaverUiState.Playing? = _state.value as? BeaverUiState.Playing

    private fun text(@StringRes res: Int): String = strings.get(profile.language, res)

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

    private fun clearTimers() {
        timers.forEach { it.cancel() }
        timers.clear()
    }

    override fun onCleared() {
        speech.stop()
    }

    internal companion object {
        const val PAUSE_AFTER_PICTURE_MS = 3_200L
        const val SPEECH_POLL_MS = 150L
        const val SPEECH_BREATH_MS = 350L
        const val MAX_SPEECH_WAIT_MS = 12_000L
        private val PRAISE = listOf(R.string.beaver_right_1, R.string.beaver_right_2, R.string.beaver_right_3)
    }
}

/** The name of a picture as said when it is done (web `nameKey`). */
@StringRes
internal fun pictureNameRes(id: String): Int = when (id) {
    "farm" -> R.string.beaver_picture_farm
    "sea" -> R.string.beaver_picture_sea
    "pond" -> R.string.beaver_picture_pond
    "space" -> R.string.beaver_picture_space
    "garden" -> R.string.beaver_picture_garden
    "town" -> R.string.beaver_picture_town
    "jungle" -> R.string.beaver_picture_jungle
    "winter" -> R.string.beaver_picture_winter
    else -> error("Unknown picture $id")
}
