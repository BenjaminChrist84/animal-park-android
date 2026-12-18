package io.github.benjaminchrist84.animalpark.feature.octopus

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
import io.github.benjaminchrist84.animalpark.core.ui.messageRes
import io.github.benjaminchrist84.animalpark.core.ui.resultSpeech
import io.github.benjaminchrist84.animalpark.feature.octopus.logic.Cell
import io.github.benjaminchrist84.animalpark.feature.octopus.logic.MazeDirection
import io.github.benjaminchrist84.animalpark.feature.octopus.logic.MazeLevel
import io.github.benjaminchrist84.animalpark.feature.octopus.logic.MazeRun
import io.github.benjaminchrist84.animalpark.feature.octopus.logic.MoveOutcome
import io.github.benjaminchrist84.animalpark.feature.octopus.logic.OctopusSteps
import io.github.benjaminchrist84.animalpark.feature.octopus.logic.swimTowards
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

/** Target ids of maze cells in [Command.Select]. */
object CellTargets {
    private const val PREFIX = "cell:"

    fun of(cell: Cell): String = "$PREFIX${cell.x},${cell.z}"

    /** The cell of a select command, or `null` if it selects something else. */
    fun cellOf(command: Command): Cell? {
        val target = (command as? Command.Select)?.target ?: return null
        if (!target.startsWith(PREFIX)) return null
        val parts = target.removePrefix(PREFIX).split(',')
        val x = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val z = parts.getOrNull(1)?.toIntOrNull() ?: return null
        return Cell(x, z)
    }
}

/** A short message under the prompt; [happy] gives it the cheerful look. */
data class MazeMessage(val text: String, val happy: Boolean = false)

/** The octopus bumps into the wall in [direction] from [cell]; [id] tells two bumps apart. */
data class Bump(val id: Int, val cell: Cell, val direction: MazeDirection)

sealed interface OctopusUiState {
    data object Loading : OctopusUiState

    data class Playing(
        /** Changes with every new maze, so the scene starts fresh. */
        val roundId: Int,
        val level: MazeLevel,
        val position: Cell,
        /** Pearls still lying in the maze. */
        val pearlsInMaze: Set<Cell>,
        /** Pearls shown as collected in the counter (it fills after the pearl's flight). */
        val pearlsCollected: Int,
        /** The pearl flying up from its shell right now. */
        val flyingPearl: Cell?,
        val bump: Bump?,
        val prompt: String,
        val message: MazeMessage?,
        val celebrating: Boolean,
    ) : OctopusUiState

    data class Finished(val message: String, val stars: Int, val medalEarned: Boolean, val newStand: Animal? = null) : OctopusUiState
}

/**
 * Runs the octopus maze (the web app's `mazeGame.js`): one maze per round. The child taps a cell in the
 * octopus's row or column (it swims straight there) or uses the arrow keys; swimming against a wall is a
 * mistake. All pearls must be collected before the octopus can reach its mother at the goal.
 */
class OctopusGameViewModel(
    private val profiles: ProfileRepository,
    private val progress: ProgressRepository,
    private val speech: Speech,
    private val sound: SoundEffects,
    private val strings: LocalizedStrings,
    private val random: Random,
) : ViewModel() {
    private val _state = MutableStateFlow<OctopusUiState>(OctopusUiState.Loading)
    val state: StateFlow<OctopusUiState> = _state.asStateFlow()

    private lateinit var profile: Profile
    private var run: MazeRun? = null
    private var roundId = 0
    private var bumpId = 0

    /** True while the octopus swims or bumps, so taps and keys are ignored. */
    private var busy = false
    private var warnedAboutWalls = false
    private var job: Job? = null

    init {
        startRound()
    }

    fun startRound() {
        job?.cancel()
        job = viewModelScope.launch {
            profile = profiles.activeProfile.filterNotNull().first()
            val age = profiles.ageOf(profile)
            val step = progress.step(profile.id, OctopusSteps.animal) ?: OctopusSteps.startStepForAge(age)
            val level = MazeLevel.create(OctopusSteps.settings(step), random)
            run = MazeRun(level)
            busy = false
            warnedAboutWalls = false
            val prompt = if (level.pearls.isNotEmpty()) {
                strings.get(profile.language, R.string.octopus_task_pearls, level.pearls.size)
            } else {
                strings.get(profile.language, R.string.octopus_task_goal)
            }
            _state.value = OctopusUiState.Playing(
                roundId = ++roundId,
                level = level,
                position = level.start,
                pearlsInMaze = level.pearls.toSet(),
                pearlsCollected = 0,
                flyingPearl = null,
                bump = null,
                prompt = prompt,
                message = null,
                celebrating = false,
            )
            speech.speak(prompt, profile.language)
        }
    }

    /** Handles generic commands: a direction, or a selected cell; quitting is handled by the screen. */
    fun onCommand(command: Command) {
        val playing = _state.value as? OctopusUiState.Playing ?: return
        when (command) {
            is Command.Direction -> MazeDirection.of(command.dx, command.dy)?.let { swim(it, 1) }
            is Command.Select -> {
                val target = CellTargets.cellOf(command) ?: return
                if (!playing.level.maze.inside(target)) return
                swimTowards(playing.position, target)?.let { swim(it.direction, it.steps) }
            }
            else -> Unit
        }
    }

    fun hearAgain() {
        val playing = _state.value as? OctopusUiState.Playing ?: return
        speech.speak(playing.prompt, profile.language)
    }

    fun quit() {
        job?.cancel()
        speech.stop()
    }

    /** Swims up to [steps] cells straight in [direction], stopping at a wall or the goal. */
    private fun swim(direction: MazeDirection, steps: Int) {
        val run = run ?: return
        if (busy || run.finished) return
        busy = true
        job = viewModelScope.launch {
            for (i in 0 until steps) {
                val from = run.position
                when (val outcome = run.move(direction)) {
                    MoveOutcome.Wall -> {
                        sound.play(SoundEffect.WRONG)
                        if (!warnedAboutWalls) {
                            warnedAboutWalls = true
                            say(MazeMessage(strings.get(profile.language, R.string.octopus_wall)))
                        }
                        updatePlaying { it.copy(bump = Bump(++bumpId, from, direction)) }
                        delay(BUMP_MS)
                        break
                    }
                    MoveOutcome.Ignored -> break
                    is MoveOutcome.Moved -> {
                        updatePlaying { it.copy(position = run.position, message = null) }
                        delay(MOVE_MS)
                        if (outcome.pearl != null) {
                            sound.play(SoundEffect.CORRECT)
                            updatePlaying { it.copy(pearlsInMaze = run.remainingPearls, flyingPearl = outcome.pearl) }
                            delay(PEARL_FLIGHT_MS)
                            updatePlaying {
                                it.copy(flyingPearl = null, pearlsCollected = it.level.pearls.size - run.pearlsLeft)
                            }
                        }
                        if (outcome.finished) {
                            celebrate(run)
                            return@launch
                        }
                        if (outcome.atGoal) {
                            say(MazeMessage(strings.get(profile.language, R.string.octopus_needPearls)))
                            break
                        }
                    }
                }
            }
            busy = false
        }
    }

    private suspend fun celebrate(run: MazeRun) {
        sound.play(SoundEffect.CORRECT)
        val home = strings.get(profile.language, R.string.octopus_home)
        updatePlaying { it.copy(celebrating = true, message = MazeMessage(home, happy = true)) }
        speech.speak(home, profile.language)
        delay(PAUSE_BEFORE_RESULT_MS)
        finish(run)
    }

    private suspend fun finish(run: MazeRun) {
        val age = profiles.ageOf(profile)
        val outcome = applyRoundResult(progress, profile.id, profile.avatar, age, OctopusSteps, run.result())
        val language = profile.language
        val base = strings.get(language, outcome.encouragement.messageRes, profile.name)
        val message = if (outcome.medalEarned) {
            base + " " + strings.get(language, CoreR.string.result_medal, strings.get(language, OctopusSteps.animal.medalNameRes))
        } else {
            base
        }
        when (outcome.reward) {
            Reward.MEDAL -> sound.play(SoundEffect.MEDAL)
            Reward.STAR -> sound.play(SoundEffect.STAR)
            Reward.NONE -> Unit
        }
        _state.value = OctopusUiState.Finished(message, outcome.stars, outcome.medalEarned, outcome.standOpened)
        speech.speak(strings.resultSpeech(language, message, outcome.standOpened), language)
    }

    private fun say(message: MazeMessage) {
        updatePlaying { it.copy(message = message) }
        speech.speak(message.text, profile.language)
    }

    private inline fun updatePlaying(change: (OctopusUiState.Playing) -> OctopusUiState.Playing) {
        _state.update { current -> if (current is OctopusUiState.Playing) change(current) else current }
    }

    override fun onCleared() {
        speech.stop()
    }

    companion object {
        /** One cell of swimming (the web scene's `MOVE_SECONDS`). */
        const val MOVE_MS = 280L

        /** Bumping into a wall (the web scene's `BUMP_SECONDS` + 0.15). */
        const val BUMP_MS = 450L

        /** A collected pearl flying up (the web scene's `PEARL_FLIGHT_SECONDS`). */
        const val PEARL_FLIGHT_MS = 600L

        const val PAUSE_BEFORE_RESULT_MS = 1_600L
    }
}
