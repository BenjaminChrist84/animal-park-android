package io.github.benjaminchrist84.animalpark.feature.rabbit

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.benjaminchrist84.animalpark.core.data.CourseRecordRepository
import io.github.benjaminchrist84.animalpark.core.data.CourseSaveResult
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
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.Course
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.CourseCard
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.CourseProgress
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.CourseRecordState
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.Courses
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.DT
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.JumpInput
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.RabbitSteps
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.Run
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.RunEvent
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.RunPhase
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.createRun
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.stepRun
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.min
import io.github.benjaminchrist84.animalpark.core.i18n.R as CoreR

/** Target ids of courses on the map in [Command.Select]. */
object CourseTargets {
    private const val PREFIX = "course:"

    fun of(number: Int): String = "$PREFIX$number"

    /** The course of a select command, or `null` if it selects something else. */
    fun courseOf(command: Command): Int? {
        val target = (command as? Command.Select)?.target ?: return null
        if (!target.startsWith(PREFIX)) return null
        return target.removePrefix(PREFIX).toIntOrNull()
    }
}

/** A big message in the middle of the course (ready, pause, hints). */
data class Banner(val text: String, val small: Boolean = false)

/** The running course and its run, for drawing. Identity equality: the run changes in place every frame. */
class CoursePlay(val course: Course, val run: Run)

/** The carrots of a finished run on the result screen. */
data class CarrotDetail(val carrots: Int, val total: Int, val golden: Boolean, val newBest: Boolean)

sealed interface RabbitUiState {
    data object Loading : RabbitUiState

    /** The course map; [focus] is the course chosen with the arrow keys. */
    data class Map(val cards: List<CourseCard>, val suggested: Int, val focus: Int) : RabbitUiState

    data class Running(
        val play: CoursePlay,
        val number: Int,
        val totalCarrots: Int,
        val carrots: Int,
        /** Whole seconds left on the timer, or `null` without one. */
        val secondsLeft: Int?,
        val banner: Banner?,
    ) : RabbitUiState

    data class Finished(
        val message: String,
        val stars: Int,
        val medalEarned: Boolean,
        /** The carrots of a finished run; `null` when the time ran out. */
        val detail: CarrotDetail?,
        /** The text of the primary button: "Continue" to the map, or "Play again" after the time ran out. */
        val againText: String,
        /** In challenge mode, the stand the star just opened. */
        val newStand: Animal? = null,
    ) : RabbitUiState
}

/**
 * Runs the rabbit's jump-and-run (web: `rabbitGame.js`). First a map of the five courses; a course opens when
 * the one before it is finished, and finished ones can be played again. In a course the rabbit runs by itself;
 * a tap jumps, holding jumps higher. A trap or a hole sends it back to the last flag and counts as a mistake.
 * One run is a round. The screen calls [frame] once per display frame; physics steps at a fixed rate.
 */
class RabbitGameViewModel(
    private val profiles: ProfileRepository,
    private val progress: ProgressRepository,
    private val courseRecords: CourseRecordRepository,
    private val speech: Speech,
    private val sound: SoundEffects,
    private val blips: RabbitSounds,
    private val strings: LocalizedStrings,
) : ViewModel() {
    private val _state = MutableStateFlow<RabbitUiState>(RabbitUiState.Loading)
    val state: StateFlow<RabbitUiState> = _state.asStateFlow()

    private lateinit var profile: Profile
    private var job: Job? = null
    private var endJob: Job? = null

    /** A course opened by the last run, announced on the map. */
    private var justOpened: Int? = null

    /** The course and outcome shown on the result screen. */
    private var lastNumber = 1
    private var lastCompleted = false

    // The running course.
    private var play: CoursePlay? = null
    private var carry = 0.0
    private var pressQueued = false
    private var held = false
    private var paused = false
    private var blockedFor = 0.0
    private var hinted = false

    private val carrotTotals = HashMap<Int, Int>()
    private var mapPrompt = ""

    init {
        job = viewModelScope.launch {
            profile = profiles.activeProfile.filterNotNull().first()
            showMap()
        }
    }

    private fun text(@StringRes id: Int, vararg args: Any): String = strings.get(profile.language, id, *args)

    private fun carrotTotal(number: Int) = carrotTotals.getOrPut(number) { Courses.carrotTotal(number) }

    private suspend fun records(): kotlin.collections.Map<Int, CourseRecordState> =
        courseRecords.records(profile.id, profile.avatar, RabbitSteps.animal).mapValues { (_, r) ->
            CourseRecordState(r.done, r.bestCarrots)
        }

    // --- The map ---------------------------------------------------------------------

    private suspend fun showMap() {
        closeRun()
        val saved = records()
        val count = Courses.count
        val cards = (1..count).map { CourseProgress.courseCard(saved, it, count, carrotTotal(it)) }
        val suggested = CourseProgress.suggestedCourse(saved, count)
        _state.value = RabbitUiState.Map(cards, suggested, focus = suggested)
        val opened = justOpened
        justOpened = null
        mapPrompt = if (opened != null) text(R.string.rabbit_map_opened, opened) else text(R.string.rabbit_map_prompt)
        speech.speak(mapPrompt, profile.language)
    }

    /** Reads the map's prompt again. */
    fun hearAgain() {
        if (_state.value !is RabbitUiState.Map) return
        speech.speak(mapPrompt, profile.language)
    }

    private fun moveFocus(delta: Int) {
        _state.update { current ->
            if (current !is RabbitUiState.Map) return@update current
            val open = current.cards.count { it.open }
            current.copy(focus = (current.focus + delta).coerceIn(1, open))
        }
    }

    // --- A course ------------------------------------------------------------------------

    private fun startCourse(number: Int) {
        job?.cancel()
        job = viewModelScope.launch {
            closeRun()
            val step = progress.step(profile.id, RabbitSteps.animal) ?: RabbitSteps.startStepForAge(profiles.ageOf(profile))
            val course = Courses.build(number, step)
            val timer = RabbitSteps.timerSeconds(course.goalX, step)
            val run = createRun(course, RabbitSteps.settings(step).speed, timer)
            val current = CoursePlay(course, run)
            play = current
            carry = 0.0
            pressQueued = false
            held = false
            paused = false
            blockedFor = 0.0
            hinted = false
            _state.value = RabbitUiState.Running(
                play = current,
                number = number,
                totalCarrots = course.carrots.size,
                carrots = 0,
                secondsLeft = timer?.let { seconds(it) },
                banner = Banner(text(R.string.rabbit_ready)),
            )
            val name = text(courseNameRes(number))
            speech.speak(text(if (timer == null) R.string.rabbit_intro else R.string.rabbit_introTimer, name), profile.language)
        }
    }

    /**
     * Advances the running course by [elapsed] seconds of display time, in fixed physics steps. Returns the
     * events of this frame (for the pictures).
     */
    fun frame(elapsed: Double): List<RunEvent> {
        val current = play ?: return emptyList()
        if (paused) return emptyList()
        val events = ArrayList<RunEvent>()
        val frameSeconds = min(MAX_FRAME_S, elapsed.coerceAtLeast(0.0))
        carry += frameSeconds
        while (carry >= DT) {
            carry -= DT
            val stepEvents = stepRun(current.course, current.run, JumpInput(pressQueued, held))
            pressQueued = false
            if (stepEvents.isNotEmpty()) {
                events += stepEvents
                react(stepEvents, current)
            }
        }
        watchBlocked(current.run, frameSeconds)
        val secondsLeft = current.run.timeLeft?.let { seconds(it) }
        updateRunning { if (it.secondsLeft != secondsLeft) it.copy(secondsLeft = secondsLeft) else it }
        return events
    }

    private fun react(events: List<RunEvent>, current: CoursePlay) {
        for (event in events) {
            when (event) {
                RunEvent.START -> {
                    updateRunning { it.copy(banner = null) }
                    speech.stop()
                }
                RunEvent.JUMP -> blips.play(Blip.JUMP)
                RunEvent.CARROT -> {
                    blips.play(Blip.CARROT)
                    updateRunning { it.copy(carrots = current.run.carrotCount) }
                }
                RunEvent.CHECKPOINT -> blips.play(Blip.CHECKPOINT)
                RunEvent.OUCH, RunEvent.FALL -> blips.play(Blip.OUCH)
                RunEvent.GOAL -> {
                    blips.play(Blip.GOAL)
                    say(text(R.string.rabbit_goal), speak = true)
                    endJob = viewModelScope.launch {
                        delay(GOAL_PAUSE_MS)
                        finish(current)
                    }
                }
                RunEvent.TIME_UP -> {
                    sound.play(SoundEffect.WRONG)
                    say(text(R.string.rabbit_timeUp), speak = true)
                    endJob = viewModelScope.launch {
                        delay(TIME_UP_PAUSE_MS)
                        finish(current)
                    }
                }
                RunEvent.LAND, RunEvent.DROP, RunEvent.RESPAWN -> Unit
            }
        }
    }

    /** A child who waits in front of a ledge gets a friendly hint, once per run. */
    private fun watchBlocked(run: Run, elapsed: Double) {
        if (run.phase != RunPhase.RUNNING || !run.body.blocked) {
            if (blockedFor > 0 && !paused && run.phase == RunPhase.RUNNING) updateRunning { it.copy(banner = null) }
            blockedFor = 0.0
            return
        }
        blockedFor += elapsed
        if (blockedFor >= BLOCKED_HINT_S && !hinted) {
            hinted = true
            updateRunning { it.copy(banner = Banner(text(R.string.rabbit_hint_jump), small = true)) }
            speech.speak(text(R.string.rabbit_hint_jump), profile.language)
        }
    }

    /** The app went to the background: stop, and wait for a tap when it is back. */
    fun onBackground() {
        val run = play?.run ?: return
        if (run.phase != RunPhase.READY && !run.ending && !paused) {
            paused = true
            held = false
            say(text(R.string.rabbit_paused), speak = false)
        }
    }

    private fun press() {
        if (paused) {
            paused = false
            updateRunning { it.copy(banner = null) }
            return
        }
        pressQueued = true
        held = true
    }

    private fun say(message: String, speak: Boolean) {
        updateRunning { it.copy(banner = Banner(message)) }
        if (speak) speech.speak(message, profile.language)
    }

    /**
     * Ends the course and shows the result. Runs inside [endJob], so it only forgets that job instead of
     * cancelling it (cancelling itself made the next suspension point throw and the goal banner stayed forever).
     * Saving is not cancellable: once the course is over, its record, star and step are always written.
     */
    private suspend fun finish(current: CoursePlay) {
        endJob = null
        play = null
        val result = current.run.result()
        val number = current.course.number
        val total = current.course.carrots.size
        lastNumber = number
        lastCompleted = result.completed
        var beforeBest = 0
        var saved = CourseSaveResult(firstDone = false, newBest = false)
        val outcome = withContext(NonCancellable) {
            beforeBest = records()[number]?.bestCarrots ?: 0
            if (result.completed) {
                saved = courseRecords.saveCourse(
                    profile.id,
                    profile.avatar,
                    RabbitSteps.animal,
                    number,
                    done = true,
                    carrots = result.carrots,
                )
            }
            val roundResult = CourseProgress.courseRoundResult(result.completed, result.mistakes, saved.firstDone)
            applyRoundResult(progress, profile.id, profile.avatar, profiles.ageOf(profile), RabbitSteps, roundResult)
        }
        val golden = result.completed && result.carrots >= total
        if (saved.firstDone && number < Courses.count) justOpened = number + 1

        val base = when {
            !result.completed -> text(R.string.rabbit_result_timeUp)
            saved.firstDone -> text(R.string.rabbit_result_star, profile.name)
            else -> text(R.string.rabbit_result_again, profile.name)
        }
        val message = if (outcome.medalEarned) {
            base + " " + text(CoreR.string.result_medal, text(RabbitSteps.animal.medalNameRes))
        } else {
            base
        }
        when (outcome.reward) {
            Reward.MEDAL -> sound.play(SoundEffect.MEDAL)
            Reward.STAR -> sound.play(SoundEffect.STAR)
            Reward.NONE -> Unit
        }
        val detail = if (result.completed) {
            CarrotDetail(
                carrots = result.carrots,
                total = total,
                golden = golden && beforeBest < total,
                newBest = saved.newBest && beforeBest > 0,
            )
        } else {
            null
        }
        _state.value = RabbitUiState.Finished(
            message = message,
            stars = outcome.stars,
            medalEarned = outcome.medalEarned,
            detail = detail,
            againText = text(if (result.completed) R.string.rabbit_toMap else CoreR.string.game_playAgain),
            newStand = outcome.standOpened,
        )
        speech.speak(strings.resultSpeech(profile.language, message, outcome.standOpened), profile.language)
    }

    /** Stopping in the middle of a course counts like a run that was not finished. */
    private fun quitCourse(current: CoursePlay) {
        job?.cancel()
        job = viewModelScope.launch {
            val started = current.run.phase != RunPhase.READY
            closeRun()
            if (started) {
                val result = CourseProgress.quitRoundResult(current.run.mistakes)
                // The step goes down even when the game is left at once (web rule); do not lose that write.
                withContext(NonCancellable) {
                    applyRoundResult(progress, profile.id, profile.avatar, profiles.ageOf(profile), RabbitSteps, result)
                }
            }
            showMap()
        }
    }

    private fun closeRun() {
        endJob?.cancel()
        endJob = null
        play = null
    }

    // --- Commands ----------------------------------------------------------------------------

    /**
     * Handles [Command.Back]: leaves a course (counts as stopping early) and returns `false`, or returns `true`
     * when the whole game should be left.
     */
    fun back(): Boolean {
        when (val current = _state.value) {
            is RabbitUiState.Running -> {
                if (!current.play.run.ending) quitCourse(current.play)
                return false
            }
            RabbitUiState.Loading, is RabbitUiState.Map, is RabbitUiState.Finished -> {
                leave()
                return true
            }
        }
    }

    /** Handles the generic commands other than [Command.Back]. */
    fun onCommand(command: Command) {
        when (val current = _state.value) {
            is RabbitUiState.Running -> {
                val ending = current.play.run.ending
                when {
                    command == Command.Release -> held = false
                    command == Command.Confirm || command == Command.Direction.Up -> if (!ending) press()
                }
            }
            is RabbitUiState.Map -> {
                val selected = CourseTargets.courseOf(command)
                when {
                    selected != null -> if (current.cards.getOrNull(selected - 1)?.open == true) startCourse(selected)
                    command is Command.Direction -> moveFocus(if (command.dx != 0) command.dx else command.dy)
                    command == Command.Confirm -> startCourse(current.focus)
                }
            }
            RabbitUiState.Loading, is RabbitUiState.Finished -> Unit
        }
    }

    /** The primary button of the result screen: on to the map after the goal, or the same course again. */
    fun again() {
        if (_state.value !is RabbitUiState.Finished) return
        if (lastCompleted) {
            job?.cancel()
            job = viewModelScope.launch { showMap() }
        } else {
            startCourse(lastNumber)
        }
    }

    /** Leaves the game. */
    fun leave() {
        job?.cancel()
        closeRun()
        speech.stop()
    }

    private inline fun updateRunning(change: (RabbitUiState.Running) -> RabbitUiState.Running) {
        _state.update { if (it is RabbitUiState.Running) change(it) else it }
    }

    override fun onCleared() {
        speech.stop()
    }

    companion object {
        const val GOAL_PAUSE_MS = 2_400L
        const val TIME_UP_PAUSE_MS = 2_000L
        const val BLOCKED_HINT_S = 1.2
        const val MAX_FRAME_S = 0.1

        /** Whole seconds shown on the clock. */
        fun seconds(timeLeft: Double): Int = ceil(timeLeft).toInt().coerceAtLeast(0)

        @StringRes
        fun courseNameRes(number: Int): Int = when (number) {
            1 -> R.string.rabbit_course_1
            2 -> R.string.rabbit_course_2
            3 -> R.string.rabbit_course_3
            4 -> R.string.rabbit_course_4
            else -> R.string.rabbit_course_5
        }
    }
}
