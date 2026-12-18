package io.github.benjaminchrist84.animalpark.feature.frog

import androidx.annotation.StringRes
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
import io.github.benjaminchrist84.animalpark.core.sound.MalletSynth
import io.github.benjaminchrist84.animalpark.core.sound.NotePlayer
import io.github.benjaminchrist84.animalpark.core.sound.SoundEffect
import io.github.benjaminchrist84.animalpark.core.sound.SoundEffects
import io.github.benjaminchrist84.animalpark.core.speech.Speech
import io.github.benjaminchrist84.animalpark.core.ui.resultSpeech
import io.github.benjaminchrist84.animalpark.feature.frog.logic.FrogClosing
import io.github.benjaminchrist84.animalpark.feature.frog.logic.FrogNotes
import io.github.benjaminchrist84.animalpark.feature.frog.logic.FrogSteps
import io.github.benjaminchrist84.animalpark.feature.frog.logic.FrogTarget
import io.github.benjaminchrist84.animalpark.feature.frog.logic.TapOutcome
import io.github.benjaminchrist84.animalpark.feature.frog.logic.TuneRound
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
import kotlin.math.min
import kotlin.random.Random
import io.github.benjaminchrist84.animalpark.core.i18n.R as CoreR

sealed interface FrogUiState {
    data object Loading : FrogUiState

    /**
     * A running round. The `…Tick` counters restart an animation each time they grow (web `restart(node, class)`);
     * one entry per little frog in [singTicks] and [wrongTicks].
     */
    data class Playing(
        val frogs: Int,
        val targetLength: Int,
        /** Tones of the tune already mastered (the dots). */
        val progress: Int,
        /** The big frog's speech bubble. */
        val bubble: String,
        /** The child may tap: the little frogs look lively and "listen again" works. */
        val turn: Boolean,
        /** How long a frog sings (hops and glows) for one tone. */
        val singMs: Int,
        val singTicks: List<Int>,
        val wrongTicks: List<Int>,
        val bigSingTick: Int = 0,
        val bigShakeTick: Int = 0,
        val cheerTick: Int = 0,
    ) : FrogUiState

    data class Finished(val message: String, val stars: Int, val medalEarned: Boolean, val newStand: Animal? = null) : FrogUiState
}

/**
 * Runs the frog's tune game (web `frogGame.js`), like "Simon says": the big frog plays a tune on the little frogs, and
 * the child taps them in the same order. Each right repeat makes the tune one tone longer, until the target length of
 * the difficulty step is reached; that completes the round and earns a star. A wrong tap is one mistake, and the big
 * frog plays the same tones again. There is no game over. Every tone also lights up its frog, so the game works
 * without sound.
 */
class FrogGameViewModel(
    private val profiles: ProfileRepository,
    private val progress: ProgressRepository,
    private val speech: Speech,
    private val sound: SoundEffects,
    private val tones: NotePlayer,
    private val strings: LocalizedStrings,
    private val random: Random,
) : ViewModel() {
    private val _state = MutableStateFlow<FrogUiState>(FrogUiState.Loading)
    val state: StateFlow<FrogUiState> = _state.asStateFlow()

    /** Shows the hint that the game is more fun with sound. */
    val muted: StateFlow<Boolean> = sound.muted

    private lateinit var profile: Profile
    private var round: TuneRound? = null
    private var step = 1
    private var frequencies: List<Double> = emptyList()
    private var phase = Phase.WAIT
    private val timers = mutableSetOf<Job>()

    /** `LISTEN` while the big frog plays, `TURN` while the child may tap, `WAIT` in between. */
    private enum class Phase { LISTEN, TURN, WAIT }

    init {
        startRound()
    }

    fun startRound() {
        clearTimers()
        viewModelScope.launch {
            profile = profiles.activeProfile.filterNotNull().first()
            val age = profiles.ageOf(profile)
            step = progress.step(profile.id, FrogSteps.animal) ?: FrogSteps.startStepForAge(age)
            val frogs = FrogSteps.frogCount(step)
            frequencies = FrogNotes.frogFrequencies(frogs)
            val tune = TuneRound(FrogSteps.targetLength(step), frogs, random)
            round = tune
            phase = Phase.WAIT
            val intro = text(R.string.frog_intro)
            _state.value = FrogUiState.Playing(
                frogs = frogs,
                targetLength = tune.targetLength,
                progress = 0,
                bubble = intro,
                turn = false,
                singMs = singMs(),
                singTicks = List(frogs) { 0 },
                wrongTicks = List(frogs) { 0 },
            )
            speech.speak(intro, profile.language)
            // The voice may need a moment to start; then wait until it is done.
            later(SPEECH_START_MS) { afterSpeech { playTune() } }
        }
    }

    /** Handles [Command.Select] with a [FrogTarget] id. Quitting and keyboard focus are handled by the screen. */
    fun onCommand(command: Command) {
        val target = (command as? Command.Select)?.let { FrogTarget.parse(it.target) } ?: return
        when (target) {
            is FrogTarget.Frog -> tapFrog(target.frog)
            FrogTarget.Listen -> listenAgain()
        }
    }

    /** Leaves the game; in the middle of a round (after the first tap) that lowers the step. */
    fun quit() {
        recordStopEarly()
        clearTimers()
        speech.stop()
    }

    private fun playTune() {
        val round = round ?: return
        phase = Phase.LISTEN
        update { it.copy(turn = false, bubble = text(R.string.frog_listen)) }
        val gap = FrogSteps.toneGapMs(step)
        round.played.forEachIndexed { i, frog ->
            later(LEAD_IN_MS + i * gap) {
                update { it.copy(bigSingTick = it.bigSingTick + 1) }
                sing(frog)
            }
        }
        later(LEAD_IN_MS + round.played.size * gap + AFTER_TUNE_MS - gap / 2) {
            phase = Phase.TURN
            update { it.copy(turn = true, bubble = text(R.string.frog_yourTurn)) }
        }
    }

    private fun tapFrog(frog: Int) {
        val round = round ?: return
        if (phase != Phase.TURN || frog !in frequencies.indices) return
        sing(frog)
        val outcome = round.tap(frog)
        if (outcome == TapOutcome.RIGHT) return
        phase = Phase.WAIT
        update { it.copy(turn = false) }
        if (outcome == TapOutcome.WRONG) {
            val wrong = text(R.string.frog_wrong)
            update {
                it.copy(
                    wrongTicks = it.wrongTicks.bump(frog),
                    bigShakeTick = it.bigShakeTick + 1,
                    bubble = wrong,
                )
            }
            later(WRONG_SOUND_DELAY_MS) { sound.play(SoundEffect.WRONG) }
            speech.speak(wrong, profile.language)
            later(AFTER_WRONG_MS) { afterSpeech { playTune() } }
            return
        }
        update { it.copy(progress = round.length - 1, cheerTick = it.cheerTick + 1) }
        if (outcome == TapOutcome.GROWN) {
            update { it.copy(bubble = text(R.string.frog_grown)) }
            later(AFTER_GROWN_MS) { playTune() }
            return
        }
        update { it.copy(progress = round.targetLength, bubble = text(R.string.frog_done)) }
        later(CORRECT_SOUND_DELAY_MS) { sound.play(SoundEffect.CORRECT) }
        later(AFTER_DONE_MS) { showResult() }
    }

    private fun listenAgain() {
        val round = round ?: return
        if (phase != Phase.TURN) return
        round.listenAgain()
        phase = Phase.WAIT
        playTune()
    }

    /** Frog [frog] sings: it hops and glows (drawn by the screen) and its tone plays. */
    private fun sing(frog: Int) {
        update { it.copy(singTicks = it.singTicks.bump(frog)) }
        tones.note(frequencies[frog], MalletSynth.DURATION_S)
    }

    private fun singMs(): Int = min(MAX_SING_MS, (FrogSteps.toneGapMs(step) - 120).toInt())

    /** The shared end of a round (web `finishRound`) with the frog's own closing words. */
    private suspend fun showResult() {
        val round = round ?: return
        val result = round.result()
        val age = profiles.ageOf(profile)
        val outcome = applyRoundResult(progress, profile.id, profile.avatar, age, FrogSteps, result)
        val language = profile.language
        val closing = if (round.closing == FrogClosing.PERFECT) R.string.frog_result_perfect else R.string.frog_result_done
        val base = strings.get(language, closing, profile.name)
        val message = if (outcome.medalEarned) {
            base + " " + strings.get(language, CoreR.string.result_medal, strings.get(language, FrogSteps.animal.medalNameRes))
        } else {
            base
        }
        when (outcome.reward) {
            Reward.MEDAL -> sound.play(SoundEffect.MEDAL)
            Reward.STAR -> sound.play(SoundEffect.STAR)
            Reward.NONE -> Unit
        }
        this.round = null
        phase = Phase.WAIT
        _state.value = FrogUiState.Finished(message, outcome.stars, outcome.medalEarned, outcome.standOpened)
        speech.speak(strings.resultSpeech(language, message, outcome.standOpened), language)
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
                applyRoundResult(progress, profile.id, profile.avatar, age, FrogSteps, round.stoppedEarlyResult())
            }
        }
    }

    /** Waits until the read-aloud voice is quiet, so it does not talk over the tune. */
    private suspend fun afterSpeech(block: suspend () -> Unit) {
        var waited = 0L
        while (speech.isSpeaking && waited < MAX_SPEECH_WAIT_MS) {
            delay(SPEECH_POLL_MS)
            waited += SPEECH_POLL_MS
        }
        block()
    }

    private fun update(change: (FrogUiState.Playing) -> FrogUiState.Playing) {
        val playing = _state.value as? FrogUiState.Playing ?: return
        _state.value = change(playing)
    }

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
        const val LEAD_IN_MS = 700L
        const val AFTER_TUNE_MS = 350L
        const val AFTER_GROWN_MS = 1_200L
        const val AFTER_WRONG_MS = 1_500L
        const val AFTER_DONE_MS = 1_600L
        const val SPEECH_START_MS = 400L
        const val SPEECH_POLL_MS = 150L
        const val MAX_SPEECH_WAIT_MS = 7_000L
        const val WRONG_SOUND_DELAY_MS = 250L
        const val CORRECT_SOUND_DELAY_MS = 400L
        const val MAX_SING_MS = 520
        private fun List<Int>.bump(index: Int): List<Int> = mapIndexed { i, tick -> if (i == index) tick + 1 else tick }
    }
}
