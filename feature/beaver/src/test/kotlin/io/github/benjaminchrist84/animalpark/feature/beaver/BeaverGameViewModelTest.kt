package io.github.benjaminchrist84.animalpark.feature.beaver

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
import io.github.benjaminchrist84.animalpark.core.speech.SPEECH_BREATH_MS
import io.github.benjaminchrist84.animalpark.core.speech.SPEECH_POLL_MS
import io.github.benjaminchrist84.animalpark.core.speech.Speech
import io.github.benjaminchrist84.animalpark.feature.beaver.BeaverGameViewModel.Companion.PAUSE_AFTER_PICTURE_MS
import io.github.benjaminchrist84.animalpark.feature.beaver.logic.BeaverTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The flow of `beaverGame.js`: pick a piece, put it on its place, wait for the voice after a finished picture. */
@OptIn(ExperimentalCoroutinesApi::class)
class BeaverGameViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val progress = FakeProgress()
    private val sounds = mutableListOf<SoundEffect>()
    private val spoken = mutableListOf<String>()
    private var stops = 0
    private var speaking = false

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(step: Int? = 1, age: Int = 6): BeaverGameViewModel {
        step?.let { progress.steps[Animal.BEAVER] = it }
        val profile = Profile(1, "Kim", 2026 - age, Avatar.entries.first(), Language.DE)
        val vm = BeaverGameViewModel(
            FakeProfiles(profile),
            progress,
            object : Speech {
                override fun speak(text: String, language: Language) {
                    spoken += text
                }
                override fun stop() {
                    stops++
                }
                override val isSpeaking: Boolean get() = speaking
            },
            object : SoundEffects {
                override val muted: StateFlow<Boolean> = MutableStateFlow(false)
                override fun setMuted(muted: Boolean) = Unit
                override fun play(effect: SoundEffect) {
                    sounds += effect
                }
            },
            object : LocalizedStrings {
                override fun get(language: Language, id: Int, vararg formatArgs: Any) =
                    if (formatArgs.isEmpty()) "text $id" else "text $id ${formatArgs.joinToString()}"
            },
            Random(1),
        )
        runCurrent()
        return vm
    }

    private val BeaverGameViewModel.playing get() = assertIs<BeaverUiState.Playing>(state.value)

    private fun BeaverGameViewModel.piece(id: Int, key: Boolean = false) = onCommand(Command.Select(BeaverTarget.Piece(id, key).id))

    private fun BeaverGameViewModel.place(id: Int, key: Boolean = false) = onCommand(Command.Select(BeaverTarget.Place(id, key).id))

    private fun BeaverGameViewModel.solvePicture() {
        for (id in playing.tray.toList()) {
            piece(id)
            place(id)
        }
    }

    @Test
    fun `starts with the intro, and adds the box hint to what is read when the frame shows no preview`() = runTest(dispatcher) {
        val vm = viewModel(step = 1)
        assertEquals(2, vm.playing.cols)
        assertEquals(3, vm.playing.total)
        assertEquals("text ${R.string.beaver_intro}", vm.playing.prompt)
        assertEquals(listOf("text ${R.string.beaver_intro}"), spoken)

        spoken.clear()
        val noPreview = viewModel(step = 6)
        assertEquals(1, noPreview.playing.total)
        assertEquals("text ${R.string.beaver_intro}", noPreview.playing.prompt)
        assertEquals(listOf("text ${R.string.beaver_intro} text ${R.string.beaver_boxHint}"), spoken)
        noPreview.hearAgain()
        assertEquals(spoken[0], spoken[1])
    }

    @Test
    fun `asks where the piece goes only at the first pick, and praises silently`() = runTest(dispatcher) {
        val vm = viewModel(step = 1)
        val (a, b) = vm.playing.tray
        vm.piece(a)
        assertEquals(a, vm.playing.selected)
        assertEquals("text ${R.string.beaver_picked}", vm.playing.feedback)
        assertEquals("text ${R.string.beaver_picked}", spoken.last())
        vm.place(a)
        assertTrue(a in vm.playing.placed)
        assertNull(vm.playing.selected)
        assertEquals(SoundEffect.CORRECT, sounds.last())
        assertEquals(1, vm.playing.cheerTick)
        assertEquals(1, stops)
        val praise = vm.playing.feedback
        assertTrue(praise in listOf(R.string.beaver_right_1, R.string.beaver_right_2, R.string.beaver_right_3).map { "text $it" })
        assertTrue(praise !in spoken)
        val said = spoken.size
        vm.piece(b)
        assertEquals("", vm.playing.feedback)
        assertEquals(said, spoken.size)
        vm.piece(b)
        assertNull(vm.playing.selected)
    }

    @Test
    fun `a place without a piece asks for one, a wrong place is a mistake, and two wrong tries light up the place`() = runTest(dispatcher) {
        val vm = viewModel(step = 3)
        vm.place(0)
        assertEquals(1, vm.playing.nudgeTick)
        assertEquals("text ${R.string.beaver_pickFirst}", spoken.last())
        val piece = vm.playing.tray[0]
        val wrong = (piece + 1) % 9
        repeat(2) {
            vm.piece(piece)
            vm.place(wrong)
            assertEquals(wrong, vm.playing.wrongPlace?.target)
            assertEquals(piece, vm.playing.backPiece?.target)
            assertEquals(SoundEffect.WRONG, sounds.last())
            assertEquals("text ${R.string.beaver_wrong}", spoken.last())
        }
        assertEquals(2, vm.playing.wiggleTick)
        vm.piece(piece)
        assertEquals(piece, vm.playing.help)
        assertEquals("text ${R.string.beaver_help}", spoken.last())
    }

    @Test
    fun `moves the keyboard focus to the places after a keyboard pick and back to the pieces after placing`() = runTest(dispatcher) {
        val vm = viewModel(step = 1)
        val piece = vm.playing.tray[0]
        vm.piece(piece, key = true)
        assertEquals(false, vm.playing.focusRequest?.pieces)
        vm.place(piece, key = true)
        assertEquals(true, vm.playing.focusRequest?.pieces)
    }

    @Test
    fun `waits for the voice after a finished picture before the next one, ignoring taps meanwhile`() = runTest(dispatcher) {
        val vm = viewModel(step = 1)
        vm.solvePicture()
        assertTrue(vm.playing.done)
        assertTrue(vm.playing.waiting)
        assertTrue(spoken.last().startsWith("text ${R.string.beaver_done} text "))
        speaking = true
        advanceTimeBy(PAUSE_AFTER_PICTURE_MS + 3_000)
        assertTrue(vm.playing.done)
        vm.piece(0)
        assertNull(vm.playing.selected)
        speaking = false
        advanceTimeBy(SPEECH_POLL_MS + 1)
        assertTrue(vm.playing.done) // a short breath after the voice
        advanceTimeBy(SPEECH_BREATH_MS)
        assertEquals(2, vm.playing.current)
        assertEquals(false, vm.playing.done)
        assertEquals(4, vm.playing.tray.size)
        assertEquals("text ${R.string.beaver_next}", vm.playing.prompt)
        assertEquals("text ${R.string.beaver_next}", spoken.last())
    }

    @Test
    fun `goes on after the pause when the voice is already quiet`() = runTest(dispatcher) {
        val vm = viewModel(step = 1)
        vm.solvePicture()
        advanceTimeBy(PAUSE_AFTER_PICTURE_MS - 1)
        assertEquals(1, vm.playing.current)
        advanceTimeBy(2)
        assertEquals(2, vm.playing.current)
    }

    @Test
    fun `a finished round earns a star and goes up with at most one mistake`() = runTest(dispatcher) {
        val vm = viewModel(step = 1)
        val piece = vm.playing.tray[0]
        vm.piece(piece)
        vm.place((piece + 1) % 4)
        repeat(3) {
            vm.solvePicture()
            advanceTimeBy(PAUSE_AFTER_PICTURE_MS + 1)
        }
        val finished = assertIs<BeaverUiState.Finished>(vm.state.value)
        assertEquals("text ${R.string.beaver_result_done} Kim", finished.message)
        assertEquals(1, finished.stars)
        assertEquals(2, progress.steps[Animal.BEAVER])
        assertEquals(SoundEffect.STAR, sounds.last())
        assertEquals(finished.message, spoken.last())
    }

    @Test
    fun `a perfect round says so`() = runTest(dispatcher) {
        val vm = viewModel(step = 8)
        vm.solvePicture()
        advanceTimeBy(PAUSE_AFTER_PICTURE_MS + 1)
        val finished = assertIs<BeaverUiState.Finished>(vm.state.value)
        assertEquals("text ${R.string.beaver_result_perfect} Kim", finished.message)
        assertEquals(8, progress.steps[Animal.BEAVER])
    }

    @Test
    fun `quitting after the first tap lowers the step, before it changes nothing`() = runTest(dispatcher) {
        val before = viewModel(step = 3)
        before.quit()
        runCurrent()
        assertEquals(3, progress.steps[Animal.BEAVER])

        val vm = viewModel(step = 3)
        vm.piece(vm.playing.tray[0])
        vm.quit()
        runCurrent()
        assertEquals(2, progress.steps[Animal.BEAVER])
        assertEquals(0, progress.stars)
    }

    private class FakeProfiles(profile: Profile) : ProfileRepository {
        private val current = MutableStateFlow<Profile?>(profile)
        override val profiles: Flow<List<Profile>> = flowOf(listOf(profile))
        override val activeProfile: Flow<Profile?> = current
        override fun profile(id: Long): Flow<Profile?> = current
        override suspend fun create(name: String, age: Int, avatar: Avatar, language: Language): Long = 1
        override suspend fun delete(id: Long) = Unit
        override suspend fun select(id: Long?) = Unit
        override suspend fun setLanguage(id: Long, language: Language) = Unit
        override suspend fun setAvatar(id: Long, avatar: Avatar) = Unit
        override suspend fun setChallengeMode(id: Long, on: Boolean) = Unit
        override fun ageOf(profile: Profile): Int = 2026 - profile.birthYear
    }

    private class FakeProgress : ProgressRepository {
        val steps = mutableMapOf<Animal, Int>()
        var stars = 0
        override suspend fun step(profileId: Long, animal: Animal): Int? = steps[animal]
        override suspend fun setStep(profileId: Long, animal: Animal, step: Int) {
            steps[animal] = step
        }
        override suspend fun stars(profileId: Long, avatar: Avatar, animal: Animal): Int = stars
        override suspend fun addStar(profileId: Long, avatar: Avatar, animal: Animal): Int = ++stars
        override suspend fun wearMedal(profileId: Long, avatar: Avatar, animal: Animal) = Unit
        override fun observeStars(profileId: Long, avatar: Avatar): Flow<Map<Animal, Int>> = flowOf(emptyMap())
        override fun observeWornMedal(profileId: Long, avatar: Avatar): Flow<Animal?> = flowOf(null)
    }
}
