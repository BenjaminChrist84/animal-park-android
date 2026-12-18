package io.github.benjaminchrist84.animalpark.feature.dog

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
import io.github.benjaminchrist84.animalpark.core.ui.AnswerTargets
import io.github.benjaminchrist84.animalpark.feature.dog.logic.DogTaskKind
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
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The quiz flow of the dog (web `quizGame.js` with `dogGame.js`): feedback, waiting for the voice, the result. */
@OptIn(ExperimentalCoroutinesApi::class)
class DogGameViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val progress = FakeProgress()
    private val speech = RecordingSpeech()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(age: Int = 4): DogGameViewModel {
        val profile = Profile(1, "Kim", 2026 - age, Avatar.entries.first(), Language.DE)
        val vm = DogGameViewModel(
            FakeProfiles(profile),
            progress,
            speech,
            object : SoundEffects {
                override val muted: StateFlow<Boolean> = MutableStateFlow(false)

                override fun setMuted(muted: Boolean) = Unit
                override fun play(effect: SoundEffect) = Unit
            },
            // Each text is its resource id and its arguments, so the test can tell them apart.
            object : LocalizedStrings {
                override fun get(language: Language, id: Int, vararg formatArgs: Any) = (listOf(id) + formatArgs).joinToString(" ")
            },
            Random(5),
        )
        runCurrent()
        return vm
    }

    private val DogGameViewModel.playing get() = assertIs<DogUiState.Playing>(state.value)

    private fun DogGameViewModel.tap(index: Int) = onCommand(Command.Select(AnswerTargets.of(index)))

    @Test
    fun `reads the prompt and repeats it on request`() = runTest(dispatcher) {
        val vm = viewModel()
        val playing = vm.playing
        assertEquals(playing.promptText, speech.spoken.last())
        assertEquals(1, playing.current)
        assertEquals(5, playing.total)
        vm.hearAgain()
        assertEquals(listOf(playing.promptText, playing.promptText), speech.spoken)
    }

    @Test
    fun `a wrong answer names the right feeling and the dog`() = runTest(dispatcher) {
        val vm = viewModel()
        val task = vm.playing.task
        assertEquals(DogTaskKind.FACE, task.kind)
        val wrong = task.options.indexOfFirst { it != task.answer }
        vm.tap(wrong)
        val feedback = assertNotNull(vm.playing.feedback)
        assertFalse(feedback.correct)
        assertEquals(wrong, feedback.chosen)
        assertEquals("${R.string.dog_wrong_dog} ${task.answer.nameRes}", feedback.text)
        assertEquals(feedback.text, speech.spoken.last())
        // Taps are ignored while the feedback is shown.
        vm.tap(task.options.indexOf(task.answer))
        assertEquals(feedback, vm.playing.feedback)
    }

    @Test
    fun `waits until the voice has finished the feedback before reading the next task`() = runTest(dispatcher) {
        val vm = viewModel()
        val task = vm.playing.task
        speech.speakingUntil = 5_000
        vm.tap(task.options.indexOf(task.answer))
        assertTrue(vm.playing.feedback!!.correct)
        advanceTimeBy(4_900)
        runCurrent()
        assertEquals(1, vm.playing.current)
        assertNotNull(vm.playing.feedback)
        advanceTimeBy(100 + SPEECH_POLL_MS + SPEECH_BREATH_MS)
        runCurrent()
        assertEquals(2, vm.playing.current)
        assertNull(vm.playing.feedback)
    }

    @Test
    fun `goes on after the short pause when the voice is quiet`() = runTest(dispatcher) {
        val vm = viewModel()
        val task = vm.playing.task
        vm.tap(task.options.indexOf(task.answer))
        advanceTimeBy(901)
        runCurrent()
        assertEquals(2, vm.playing.current)
    }

    @Test
    fun `a round without mistakes earns a star and goes up a step`() = runTest(dispatcher) {
        val vm = viewModel(age = 6)
        repeat(10) {
            val task = vm.playing.task
            vm.tap(task.options.indexOf(task.answer))
            advanceUntilIdle()
        }
        val finished = assertIs<DogUiState.Finished>(vm.state.value)
        assertEquals(1, finished.stars)
        assertEquals(5, progress.steps[Animal.DOG])
    }

    @Test
    fun `a round with mistakes goes down a step`() = runTest(dispatcher) {
        progress.steps[Animal.DOG] = 5
        val vm = viewModel(age = 6)
        repeat(10) { i ->
            val task = vm.playing.task
            val pick = if (i < 2) task.options.indexOfFirst { it != task.answer } else task.options.indexOf(task.answer)
            vm.tap(pick)
            advanceUntilIdle()
        }
        val finished = assertIs<DogUiState.Finished>(vm.state.value)
        assertEquals(0, finished.stars)
        assertEquals(4, progress.steps[Animal.DOG])
    }

    private inner class RecordingSpeech : Speech {
        val spoken = mutableListOf<String>()
        var speakingUntil = 0L

        override fun speak(text: String, language: Language) {
            spoken += text
        }

        override fun stop() = Unit

        override val isSpeaking: Boolean get() = dispatcher.scheduler.currentTime < speakingUntil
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
