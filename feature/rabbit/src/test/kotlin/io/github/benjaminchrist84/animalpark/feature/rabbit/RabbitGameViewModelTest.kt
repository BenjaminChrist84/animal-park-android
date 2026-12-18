package io.github.benjaminchrist84.animalpark.feature.rabbit

import io.github.benjaminchrist84.animalpark.core.data.CourseRecord
import io.github.benjaminchrist84.animalpark.core.data.CourseRecordRepository
import io.github.benjaminchrist84.animalpark.core.data.CourseSaveResult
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
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.Autoplay
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.DT
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.RunPhase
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
import kotlinx.coroutines.yield
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.math.max
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import io.github.benjaminchrist84.animalpark.core.i18n.R as CoreR

@OptIn(ExperimentalCoroutinesApi::class)
class RabbitGameViewModelTest {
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
            yield() // like the database: a suspension point where a cancelled caller stops
            storedStep = step
        }
        override suspend fun stars(profileId: Long, avatar: Avatar, animal: Animal) = stars
        override suspend fun addStar(profileId: Long, avatar: Avatar, animal: Animal): Int {
            yield()
            return ++stars
        }
        override suspend fun wearMedal(profileId: Long, avatar: Avatar, animal: Animal) = Unit
    }

    private class FakeCourses : CourseRecordRepository {
        val saved = mutableMapOf<Int, CourseRecord>()
        override suspend fun records(profileId: Long, avatar: Avatar, animal: Animal) = saved.toMap()
        override fun observeRecords(profileId: Long, avatar: Avatar, animal: Animal) = flowOf(saved.toMap())
        override suspend fun saveCourse(
            profileId: Long,
            avatar: Avatar,
            animal: Animal,
            course: Int,
            done: Boolean,
            carrots: Int,
        ): CourseSaveResult {
            yield()
            val before = saved[course] ?: CourseRecord(false, 0)
            saved[course] = CourseRecord(before.done || done, max(before.bestCarrots, carrots))
            return CourseSaveResult(firstDone = done && !before.done, newBest = carrots > before.bestCarrots)
        }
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

    private class FakeBlips : RabbitSounds {
        val played = mutableListOf<Blip>()
        override fun play(blip: Blip) {
            played += blip
        }
    }

    /** Returns the resource id (and arguments), so tests can tell texts apart without Android resources. */
    private class FakeStrings : LocalizedStrings {
        override fun get(language: Language, id: Int, vararg formatArgs: Any) = listOf(id, *formatArgs).joinToString(":")
    }

    private val speech = FakeSpeech()
    private val sound = FakeSound()
    private val blips = FakeBlips()
    private val courses = FakeCourses()
    private lateinit var progress: FakeProgress

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.start(step: Int?): RabbitGameViewModel {
        progress = FakeProgress(step)
        val viewModel = RabbitGameViewModel(FakeProfiles(mia, age = 6), progress, courses, speech, sound, blips, FakeStrings())
        advanceUntilIdle()
        return viewModel
    }

    private val RabbitGameViewModel.map get() = assertIs<RabbitUiState.Map>(state.value)
    private val RabbitGameViewModel.running get() = assertIs<RabbitUiState.Running>(state.value)

    /** Plays the running course like a good player, through commands and frames, until it ends. */
    private fun RabbitGameViewModel.playToTheEnd() {
        val play = running.play
        val autoplay = Autoplay(play.course)
        var guard = 0
        while (!play.run.ending && guard++ < 200_000) {
            val input = autoplay.next(play.run)
            if (input.pressed) onCommand(Command.Confirm)
            if (!input.held) onCommand(Command.Release)
            frame(DT)
        }
    }

    @Test
    fun `the map opens the first course and suggests it`() = runTest {
        val viewModel = start(step = null)
        val map = viewModel.map
        assertEquals(5, map.cards.size)
        assertEquals(listOf(true, false, false, false, false), map.cards.map { it.open })
        assertEquals(1, map.suggested)
        assertTrue(map.cards.all { it.totalCarrots > 0 && it.bestCarrots == 0 })
        assertEquals("${R.string.rabbit_map_prompt}", speech.spoken.last())
        // A locked course cannot be started.
        viewModel.onCommand(Command.Select(CourseTargets.of(2)))
        advanceUntilIdle()
        viewModel.map
    }

    @Test
    fun `a finished course saves the carrots, gives a star once and opens the next one`() = runTest {
        val viewModel = start(step = 3)
        viewModel.onCommand(Command.Confirm) // the suggested course
        advanceUntilIdle()
        val running = viewModel.running
        assertEquals(1, running.number)
        assertEquals("${R.string.rabbit_ready}", running.banner?.text)

        viewModel.playToTheEnd()
        assertEquals(RunPhase.GOAL, running.play.run.phase)
        assertTrue(Blip.GOAL in blips.played)
        advanceUntilIdle()

        val finished = assertIs<RabbitUiState.Finished>(viewModel.state.value)
        assertEquals("${R.string.rabbit_result_star}:Mia", finished.message)
        assertEquals("${R.string.rabbit_toMap}", finished.againText)
        val detail = assertNotNull(finished.detail)
        assertEquals(running.play.run.carrotCount, detail.carrots)
        assertEquals(1, progress.stars)
        assertEquals(4, progress.storedStep) // no mistakes: one step up
        assertEquals(true, courses.saved[1]?.done)

        viewModel.again()
        advanceUntilIdle()
        assertEquals("${R.string.rabbit_map_opened}:2", speech.spoken.last())
        assertEquals(2, viewModel.map.suggested)
        assertTrue(viewModel.map.cards[1].open)

        // The same course again: no second star.
        viewModel.onCommand(Command.Select(CourseTargets.of(1)))
        advanceUntilIdle()
        viewModel.playToTheEnd()
        advanceUntilIdle()
        val again = assertIs<RabbitUiState.Finished>(viewModel.state.value)
        assertEquals("${R.string.rabbit_result_again}:Mia", again.message)
        assertEquals(1, progress.stars)
    }

    @Test
    fun `the end of a course is not cancelled by itself while saving`() = runTest {
        // Regression: the goal pause job closed the run, cancelled itself and stopped at the next suspension
        // point, so the goal banner stayed forever and nothing after the course record was saved.
        val viewModel = start(step = 3)
        viewModel.onCommand(Command.Confirm)
        advanceUntilIdle()
        viewModel.playToTheEnd()
        advanceUntilIdle()
        val finished = assertIs<RabbitUiState.Finished>(viewModel.state.value)
        assertEquals("${R.string.rabbit_result_star}:Mia", finished.message)
        assertEquals(1, progress.stars)
        assertEquals(4, progress.storedStep)
        assertEquals(true, courses.saved[1]?.done)
        // The result screen answers: on to the map, where the next course is open.
        viewModel.again()
        advanceUntilIdle()
        assertTrue(viewModel.map.cards[1].open)
    }

    @Test
    fun `the first tap only starts the run, later taps jump`() = runTest {
        val viewModel = start(step = 1)
        viewModel.onCommand(Command.Confirm)
        advanceUntilIdle()
        val run = viewModel.running.play.run
        viewModel.onCommand(Command.Confirm)
        viewModel.frame(DT)
        assertEquals(RunPhase.RUNNING, run.phase)
        assertNull(viewModel.running.banner)
        assertTrue(run.body.onGround)
        viewModel.onCommand(Command.Release)
        repeat(30) { viewModel.frame(DT) }
        viewModel.onCommand(Command.Direction.Up)
        viewModel.frame(DT)
        assertTrue(!run.body.onGround)
        assertTrue(Blip.JUMP in blips.played)
    }

    @Test
    fun `stopping in the middle of a course goes back to the map one step down, without a star`() = runTest {
        val viewModel = start(step = 3)
        viewModel.onCommand(Command.Confirm)
        advanceUntilIdle()
        viewModel.onCommand(Command.Confirm)
        repeat(60) { viewModel.frame(DT) }
        assertEquals(false, viewModel.back())
        advanceUntilIdle()
        viewModel.map
        assertEquals(2, progress.storedStep)
        assertEquals(0, progress.stars)
        assertTrue(courses.saved.isEmpty())
        // On the map, back leaves the game.
        assertEquals(true, viewModel.back())
    }

    @Test
    fun `leaving before the first tap changes nothing`() = runTest {
        val viewModel = start(step = 3)
        viewModel.onCommand(Command.Confirm)
        advanceUntilIdle()
        viewModel.back()
        advanceUntilIdle()
        viewModel.map
        assertEquals(3, progress.storedStep)
    }

    @Test
    fun `when the time runs out the course can be tried again`() = runTest {
        val viewModel = start(step = 5)
        viewModel.onCommand(Command.Confirm)
        advanceUntilIdle()
        val running = viewModel.running
        assertNotNull(running.secondsLeft)
        viewModel.onCommand(Command.Confirm)
        viewModel.onCommand(Command.Release)
        // Play far too long without jumping: falls and gets hurt again and again until the clock stops.
        var guard = 0
        while (!running.play.run.ending && guard++ < 200_000) viewModel.frame(0.05)
        assertEquals(RunPhase.TIME_UP, running.play.run.phase)
        assertTrue(SoundEffect.WRONG in sound.played)
        advanceUntilIdle()
        val finished = assertIs<RabbitUiState.Finished>(viewModel.state.value)
        assertEquals("${R.string.rabbit_result_timeUp}", finished.message)
        assertEquals("${CoreR.string.game_playAgain}", finished.againText)
        assertNull(finished.detail)
        assertEquals(4, progress.storedStep)
        viewModel.again()
        advanceUntilIdle()
        assertEquals(1, viewModel.running.number)
    }

    @Test
    fun `the app in the background pauses the run until the next tap`() = runTest {
        val viewModel = start(step = 1)
        viewModel.onCommand(Command.Confirm)
        advanceUntilIdle()
        val run = viewModel.running.play.run
        viewModel.onCommand(Command.Confirm)
        viewModel.onCommand(Command.Release)
        viewModel.frame(DT)
        viewModel.onBackground()
        assertEquals("${R.string.rabbit_paused}", viewModel.running.banner?.text)
        val x = run.body.x
        repeat(10) { viewModel.frame(DT) }
        assertEquals(x, run.body.x)
        viewModel.onCommand(Command.Confirm) // only wakes up, does not jump
        viewModel.frame(DT)
        assertTrue(run.body.onGround)
        assertTrue(run.body.x > x)
    }

    @Test
    fun `arrow keys move the focus over open courses only`() = runTest {
        courses.saved[1] = CourseRecord(done = true, bestCarrots = 3)
        val viewModel = start(step = 2)
        assertEquals(2, viewModel.map.focus)
        viewModel.onCommand(Command.Direction.Right)
        assertEquals(2, viewModel.map.focus)
        viewModel.onCommand(Command.Direction.Left)
        assertEquals(1, viewModel.map.focus)
        viewModel.onCommand(Command.Confirm)
        advanceUntilIdle()
        assertEquals(1, viewModel.running.number)
    }
}
