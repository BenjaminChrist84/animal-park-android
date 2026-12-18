package io.github.benjaminchrist84.animalpark.feature.frog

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
import io.github.benjaminchrist84.animalpark.feature.frog.FrogGameViewModel.Companion.AFTER_DONE_MS
import io.github.benjaminchrist84.animalpark.feature.frog.FrogGameViewModel.Companion.AFTER_GROWN_MS
import io.github.benjaminchrist84.animalpark.feature.frog.FrogGameViewModel.Companion.AFTER_TUNE_MS
import io.github.benjaminchrist84.animalpark.feature.frog.FrogGameViewModel.Companion.AFTER_WRONG_MS
import io.github.benjaminchrist84.animalpark.feature.frog.FrogGameViewModel.Companion.LEAD_IN_MS
import io.github.benjaminchrist84.animalpark.feature.frog.FrogGameViewModel.Companion.SPEECH_START_MS
import io.github.benjaminchrist84.animalpark.feature.frog.logic.FrogNotes
import io.github.benjaminchrist84.animalpark.feature.frog.logic.FrogSteps
import io.github.benjaminchrist84.animalpark.feature.frog.logic.FrogTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** The flow of `frogGame.js`: listen, repeat, grow; a wrong tone is a mistake and the tune is played again. */
@OptIn(ExperimentalCoroutinesApi::class)
class FrogGameViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val progress = FakeProgress()
    private val sounds = mutableListOf<SoundEffect>()
    private val spoken = mutableListOf<String>()
    private val tones = mutableListOf<Double>()
    private var speaking = false

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(step: Int? = 1, age: Int = 6): FrogGameViewModel {
        step?.let { progress.steps[Animal.FROG] = it }
        val profile = Profile(1, "Kim", 2026 - age, Avatar.entries.first(), Language.DE)
        val vm = FrogGameViewModel(
            FakeProfiles(profile),
            progress,
            object : Speech {
                override fun speak(text: String, language: Language) {
                    spoken += text
                }
                override fun stop() = Unit
                override val isSpeaking: Boolean get() = speaking
            },
            object : SoundEffects {
                override val muted: StateFlow<Boolean> = MutableStateFlow(false)
                override fun setMuted(muted: Boolean) = Unit
                override fun play(effect: SoundEffect) {
                    sounds += effect
                }
            },
            { frequency, _ -> tones += frequency },
            object : LocalizedStrings {
                override fun get(language: Language, id: Int, vararg formatArgs: Any) = "text $id"
            },
            Random(1),
        )
        runCurrent()
        return vm
    }

    private val FrogGameViewModel.playing get() = assertIs<FrogUiState.Playing>(state.value)

    private fun FrogGameViewModel.tap(frog: Int) = onCommand(Command.Select(FrogTarget.Frog(frog).id))

    /** Lets the big frog play [length] tones and returns the frogs it played, from their tones. */
    private fun TestScope.listen(vm: FrogGameViewModel, length: Int, step: Int): List<Int> {
        tones.clear()
        val gap = FrogSteps.toneGapMs(step)
        advanceTimeBy(LEAD_IN_MS + length * gap + AFTER_TUNE_MS - gap / 2 + 1)
        assertTrue(vm.playing.turn)
        val frequencies = FrogNotes.frogFrequencies(FrogSteps.frogCount(step))
        return tones.map { frequencies.indexOf(it) }.also { assertEquals(length, it.size) }
    }

    @Test
    fun `starts with the intro, plays one tone, then it is the child's turn`() = runTest(dispatcher) {
        val vm = viewModel(step = null, age = 6)
        val playing = vm.playing
        assertEquals(4, playing.frogs)
        assertEquals(9, playing.targetLength)
        assertEquals(listOf("text ${R.string.frog_intro}"), spoken)
        assertFalse(playing.turn)
        vm.tap(0) // ignored: not yet the child's turn
        assertTrue(tones.isEmpty())
        advanceTimeBy(SPEECH_START_MS + LEAD_IN_MS + 1)
        assertEquals(1, tones.size)
        assertEquals("text ${R.string.frog_listen}", vm.playing.bubble)
        assertEquals(1, vm.playing.bigSingTick)
        assertEquals(1, vm.playing.singTicks.sum())
        // Step 4 (age 6): the turn starts half a tone gap plus a moment after the last tone.
        advanceTimeBy(FrogSteps.toneGapMs(4) / 2 + AFTER_TUNE_MS - 2)
        assertFalse(vm.playing.turn)
        advanceTimeBy(2)
        assertTrue(vm.playing.turn)
        assertEquals("text ${R.string.frog_yourTurn}", vm.playing.bubble)
    }

    @Test
    fun `waits until the voice is quiet before playing`() = runTest(dispatcher) {
        speaking = true
        val vm = viewModel()
        advanceTimeBy(SPEECH_START_MS + LEAD_IN_MS + 2_000)
        assertTrue(tones.isEmpty())
        speaking = false
        advanceTimeBy(150 + LEAD_IN_MS + 1)
        assertEquals(1, tones.size)
        assertFalse(vm.playing.turn)
    }

    @Test
    fun `a completed round earns a star and goes up with no mistakes`() = runTest(dispatcher) {
        val vm = viewModel(step = 1)
        advanceTimeBy(SPEECH_START_MS)
        for (length in 1..3) {
            val tune = listen(vm, length, step = 1)
            tune.forEach { vm.tap(it) }
            assertFalse(vm.playing.turn)
            if (length < 3) {
                assertEquals(length, vm.playing.progress)
                assertEquals("text ${R.string.frog_grown}", vm.playing.bubble)
                advanceTimeBy(AFTER_GROWN_MS)
            }
        }
        assertEquals(3, vm.playing.progress)
        assertEquals("text ${R.string.frog_done}", vm.playing.bubble)
        advanceTimeBy(AFTER_DONE_MS + 1)
        val finished = assertIs<FrogUiState.Finished>(vm.state.value)
        assertEquals("text ${R.string.frog_result_perfect}", finished.message)
        assertEquals(1, finished.stars)
        assertEquals(2, progress.steps[Animal.FROG])
        assertEquals(listOf(SoundEffect.CORRECT, SoundEffect.STAR), sounds)
    }

    @Test
    fun `a wrong tone is a mistake, the tune is played again, two mistakes keep the step`() = runTest(dispatcher) {
        val vm = viewModel(step = 1)
        advanceTimeBy(SPEECH_START_MS)
        var tune = listen(vm, 1, step = 1)
        repeat(2) {
            vm.tap((tune[0] + 1) % 3)
            assertFalse(vm.playing.turn)
            assertEquals(1, vm.playing.bigShakeTick - it)
            assertEquals("text ${R.string.frog_wrong}", vm.playing.bubble)
            assertEquals("text ${R.string.frog_wrong}", spoken.last())
            advanceTimeBy(AFTER_WRONG_MS)
            assertEquals(SoundEffect.WRONG, sounds.last())
            tune = listen(vm, 1, step = 1)
        }
        for (length in 1..3) {
            if (length > 1) {
                advanceTimeBy(AFTER_GROWN_MS)
                tune = listen(vm, length, step = 1)
            }
            tune.forEach { vm.tap(it) }
        }
        advanceUntilIdle()
        val finished = assertIs<FrogUiState.Finished>(vm.state.value)
        assertEquals("text ${R.string.frog_result_done}", finished.message)
        assertEquals(1, finished.stars)
        assertEquals(1, progress.steps[Animal.FROG])
    }

    @Test
    fun `listen again replays the part without a mistake`() = runTest(dispatcher) {
        val vm = viewModel(step = 1)
        advanceTimeBy(SPEECH_START_MS)
        val tune = listen(vm, 1, step = 1)
        vm.onCommand(Command.Select(FrogTarget.Listen.id))
        assertFalse(vm.playing.turn)
        assertEquals(tune, listen(vm, 1, step = 1))
        vm.tap(tune[0])
        assertEquals(1, vm.playing.progress)
    }

    @Test
    fun `quitting after the first tap lowers the step, before it changes nothing`() = runTest(dispatcher) {
        val before = viewModel(step = 3)
        advanceTimeBy(SPEECH_START_MS + 5_000)
        before.quit()
        runCurrent()
        assertEquals(3, progress.steps[Animal.FROG])

        val vm = viewModel(step = 3)
        advanceTimeBy(SPEECH_START_MS)
        val tune = listen(vm, 1, step = 3)
        vm.tap(tune[0])
        vm.quit()
        runCurrent()
        assertEquals(2, progress.steps[Animal.FROG])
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
