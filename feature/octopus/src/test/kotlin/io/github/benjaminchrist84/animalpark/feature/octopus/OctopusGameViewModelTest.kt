package io.github.benjaminchrist84.animalpark.feature.octopus

import io.github.benjaminchrist84.animalpark.core.data.ProfileRepository
import io.github.benjaminchrist84.animalpark.core.data.ProgressRepository
import io.github.benjaminchrist84.animalpark.core.i18n.LocalizedStrings
import io.github.benjaminchrist84.animalpark.core.input.Command
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.Avatar
import io.github.benjaminchrist84.animalpark.core.model.Language
import io.github.benjaminchrist84.animalpark.core.model.Profile
import io.github.benjaminchrist84.animalpark.core.sound.SoundEffect
import io.github.benjaminchrist84.animalpark.core.sound.SoundEffects
import io.github.benjaminchrist84.animalpark.core.speech.Speech
import io.github.benjaminchrist84.animalpark.feature.octopus.logic.Cell
import io.github.benjaminchrist84.animalpark.feature.octopus.logic.Maze
import io.github.benjaminchrist84.animalpark.feature.octopus.logic.MazeDirection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class OctopusGameViewModelTest {
    private val mia = Profile(1, "Mia", 2020, Avatar.GIRL, Language.DE)

    private class FakeProfiles(private val child: Profile, private val age: Int) : ProfileRepository {
        override val profiles = flowOf(listOf(child))
        override val activeProfile = flowOf<Profile?>(child)
        override fun profile(id: Long) = flowOf<Profile?>(child)
        override suspend fun create(name: String, age: Int, avatar: Avatar, language: Language) = 0L
        override suspend fun delete(id: Long) = Unit
        override suspend fun select(id: Long?) = Unit
        override suspend fun setLanguage(id: Long, language: Language) = Unit
        override suspend fun setAvatar(id: Long, avatar: Avatar) = Unit
        override suspend fun setChallengeMode(id: Long, on: Boolean) = Unit
        override fun ageOf(profile: Profile) = age
    }

    private class FakeProgress(var storedStep: Int?) : ProgressRepository {
        var stars = 0
        override fun observeStars(profileId: Long, avatar: Avatar) = flowOf(emptyMap<Animal, Int>())
        override fun observeWornMedal(profileId: Long, avatar: Avatar) = flowOf<Animal?>(null)
        override suspend fun step(profileId: Long, animal: Animal): Int? = storedStep
        override suspend fun setStep(profileId: Long, animal: Animal, step: Int) {
            storedStep = step
        }
        override suspend fun stars(profileId: Long, avatar: Avatar, animal: Animal) = stars
        override suspend fun addStar(profileId: Long, avatar: Avatar, animal: Animal) = ++stars
        override suspend fun wearMedal(profileId: Long, avatar: Avatar, animal: Animal) = Unit
    }

    private class FakeSpeech : Speech {
        val spoken = mutableListOf<String>()
        override fun speak(text: String, language: Language) {
            spoken += text
        }
        override fun stop() = Unit
    }

    private class FakeSound : SoundEffects {
        val played = mutableListOf<SoundEffect>()
        override val muted: StateFlow<Boolean> = MutableStateFlow(false)
        override fun setMuted(muted: Boolean) = Unit
        override fun play(effect: SoundEffect) {
            played += effect
        }
    }

    /** Returns the resource id (and arguments), so tests can tell texts apart without Android resources. */
    private class FakeStrings : LocalizedStrings {
        override fun get(language: Language, id: Int, vararg formatArgs: Any) = listOf(id, *formatArgs).joinToString(":")
    }

    private val speech = FakeSpeech()
    private val sound = FakeSound()
    private lateinit var progress: FakeProgress

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.start(step: Int, seed: Int = 1): OctopusGameViewModel {
        progress = FakeProgress(step)
        val viewModel = OctopusGameViewModel(FakeProfiles(mia, age = 6), progress, speech, sound, FakeStrings(), Random(seed))
        advanceUntilIdle()
        return viewModel
    }

    private val OctopusGameViewModel.playing get() = assertIs<OctopusUiState.Playing>(state.value)

    private fun route(maze: Maze, from: Cell, to: Cell): List<MazeDirection> {
        val back = mutableMapOf<Cell, Pair<Cell, MazeDirection>?>(from to null)
        val queue = ArrayDeque(listOf(from))
        while (queue.isNotEmpty()) {
            val cell = queue.removeFirst()
            for (direction in MazeDirection.entries) {
                val next = direction.from(cell)
                if (!maze.canMove(cell, direction) || next in back) continue
                back[next] = cell to direction
                queue.addLast(next)
            }
        }
        val path = ArrayDeque<MazeDirection>()
        var step = back[to]
        while (step != null) {
            path.addFirst(step.second)
            step = back[step.first]
        }
        return path
    }

    private fun TestScope.swim(viewModel: OctopusGameViewModel, directions: List<MazeDirection>) {
        directions.forEach {
            viewModel.onCommand(Command.Direction(it.dx, it.dz))
            advanceUntilIdle()
        }
    }

    @Test
    fun `the prompt is read aloud at the start`() = runTest {
        val viewModel = start(step = 1)
        assertEquals(listOf(viewModel.playing.prompt), speech.spoken)
        assertEquals(R.string.octopus_task_goal.toString(), viewModel.playing.prompt)
    }

    @Test
    fun `with pearls the prompt names their number`() = runTest {
        val viewModel = start(step = 4)
        assertEquals("${R.string.octopus_task_pearls}:2", viewModel.playing.prompt)
    }

    @Test
    fun `a wall is a mistake, the warning comes only once`() = runTest {
        val viewModel = start(step = 1)
        viewModel.onCommand(Command.Direction.Up)
        advanceUntilIdle()
        viewModel.onCommand(Command.Direction.Left)
        advanceUntilIdle()
        assertEquals(listOf(SoundEffect.WRONG, SoundEffect.WRONG), sound.played)
        assertEquals(1, speech.spoken.count { it == R.string.octopus_wall.toString() })
        assertEquals(Cell(0, 0), viewModel.playing.position)
        assertEquals(2, viewModel.playing.bump?.id)
    }

    @Test
    fun `a tap outside the octopus's row and column does nothing`() = runTest {
        val viewModel = start(step = 3)
        viewModel.onCommand(Command.Select(CellTargets.of(Cell(1, 1))))
        advanceUntilIdle()
        assertEquals(Cell(0, 0), viewModel.playing.position)
        assertTrue(sound.played.isEmpty())
    }

    @Test
    fun `a tap swims straight until a wall stops it`() = runTest {
        val viewModel = start(step = 3)
        val maze = viewModel.playing.level.maze
        viewModel.onCommand(Command.Select(CellTargets.of(Cell(4, 0))))
        advanceUntilIdle()
        // Expected: as far east as the passages go, then a bump if the target was not reached.
        var x = 0
        while (x < 4 && maze.canMove(Cell(x, 0), MazeDirection.EAST)) x++
        assertEquals(Cell(x, 0), viewModel.playing.position)
        assertEquals(if (x < 4) listOf(SoundEffect.WRONG) else emptyList(), sound.played)
    }

    @Test
    fun `reaching mother without mistakes gives a star and the next step`() = runTest {
        val viewModel = start(step = 4)
        val level = viewModel.playing.level
        var at = level.start
        for (pearl in level.pearls) {
            swim(viewModel, route(level.maze, at, pearl))
            at = pearl
        }
        assertEquals(level.pearls.size, viewModel.playing.pearlsCollected)
        swim(viewModel, route(level.maze, at, level.goal))
        val finished = assertIs<OctopusUiState.Finished>(viewModel.state.value)
        assertEquals(1, finished.stars)
        assertEquals(5, progress.storedStep)
        assertTrue(speech.spoken.contains(R.string.octopus_home.toString()))
    }

    @Test
    fun `the goal without all pearls asks for them and the round goes on`() = runTest {
        val viewModel = start(step = 4, seed = 3)
        val level = viewModel.playing.level
        swim(viewModel, route(level.maze, level.start, level.goal))
        val playing = viewModel.state.value
        if (playing is OctopusUiState.Playing) {
            assertEquals(R.string.octopus_needPearls.toString(), playing.message?.text)
            assertEquals(level.goal, playing.position)
        } else {
            // All pearls happened to lie on the way.
            assertIs<OctopusUiState.Finished>(playing)
        }
    }

    @Test
    fun `a bumped round is not completed and goes one step down`() = runTest {
        val viewModel = start(step = 2)
        val level = viewModel.playing.level
        viewModel.onCommand(Command.Direction.Up)
        advanceUntilIdle()
        swim(viewModel, route(level.maze, level.start, level.goal))
        val finished = assertIs<OctopusUiState.Finished>(viewModel.state.value)
        assertEquals(0, finished.stars)
        assertEquals(1, progress.storedStep)
    }

    @Test
    fun `commands while swimming are ignored`() = runTest {
        val viewModel = start(step = 3)
        val level = viewModel.playing.level
        val first = route(level.maze, level.start, level.goal).first()
        viewModel.onCommand(Command.Direction(first.dx, first.dz))
        viewModel.onCommand(Command.Direction(first.dx, first.dz))
        advanceUntilIdle()
        assertEquals(first.from(level.start), viewModel.playing.position)
        assertNull(viewModel.playing.flyingPearl)
    }
}
