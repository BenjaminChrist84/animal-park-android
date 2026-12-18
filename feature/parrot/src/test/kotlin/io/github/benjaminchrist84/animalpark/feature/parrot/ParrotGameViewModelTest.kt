package io.github.benjaminchrist84.animalpark.feature.parrot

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
import io.github.benjaminchrist84.animalpark.core.speech.SpeechPart
import io.github.benjaminchrist84.animalpark.core.ui.AnswerTargets
import io.github.benjaminchrist84.animalpark.feature.parrot.logic.ParrotTaskKind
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

/** The quiz flow of the parrot (web `quizGame.js` with `parrotGame.js`): spoken parts, feedback, the round result. */
@OptIn(ExperimentalCoroutinesApi::class)
class ParrotGameViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val progress = FakeProgress()
    private val speech = RecordingSpeech()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(age: Int = 4, language: Language = Language.DE): ParrotGameViewModel {
        val profile = Profile(1, "Kim", 2026 - age, Avatar.entries.first(), language)
        val vm = ParrotGameViewModel(
            FakeProfiles(profile),
            progress,
            speech,
            object : SoundEffects {
                override val muted: StateFlow<Boolean> = MutableStateFlow(false)

                override fun setMuted(muted: Boolean) = Unit
                override fun play(effect: SoundEffect) = Unit
            },
            object : LocalizedStrings {
                override fun get(language: Language, id: Int, vararg formatArgs: Any) = "text ${formatArgs.joinToString()}".trim()
            },
            Random(3),
        )
        advanceTimeBy(2_000)
        runCurrent()
        return vm
    }

    private val ParrotGameViewModel.playing get() = assertIs<ParrotUiState.Playing>(state.value)

    private fun ParrotGameViewModel.tap(index: Int) = onCommand(Command.Select(AnswerTargets.of(index)))

    @Test
    fun `reads the prompt in the child's language, then the word twice in the practice language`() = runTest(dispatcher) {
        val vm = viewModel(age = 5)
        val task = vm.playing.task
        assertEquals(ParrotTaskKind.LISTEN, task.kind)
        assertEquals(
            listOf(
                SpeechPart(vm.playing.promptText, Language.DE),
                SpeechPart(task.answer, Language.SV),
                SpeechPart(task.answer, Language.SV),
            ),
            speech.lastAll,
        )
        speech.lastAll = null
        vm.hearAgain()
        assertEquals(3, speech.lastAll?.size)
    }

    @Test
    fun `a wrong answer names the meaning and says the right word in the practice language`() = runTest(dispatcher) {
        val vm = viewModel(age = 5)
        val task = vm.playing.task
        vm.tap(task.options.indexOfFirst { it != task.answer })
        val feedback = vm.playing.feedback!!
        assertFalse(feedback.correct)
        assertEquals("text ${task.feedback.meaning} ${task.answer}", feedback.text)
        assertEquals(listOf(SpeechPart("text ${task.feedback.meaning}", Language.DE), SpeechPart(task.answer, Language.SV)), speech.lastAll)
    }

    @Test
    fun `without a voice for the practice language the word is shown with the hint for parents`() = runTest(dispatcher) {
        speech.voices = setOf(Language.DE)
        val vm = viewModel(age = 4)
        val task = vm.playing.task
        assertTrue(task.showNoVoiceNote)
        assertEquals(task.answer, task.text)
        assertEquals(SpeechPart(vm.playing.promptText, Language.DE), speech.spoken.last())
    }

    @Test
    fun `a round without mistakes earns a star and goes up a step`() = runTest(dispatcher) {
        val vm = viewModel(age = 4)
        repeat(5) {
            val task = vm.playing.task
            vm.tap(task.options.indexOf(task.answer))
            assertTrue(vm.playing.feedback!!.correct)
            advanceUntilIdle()
        }
        val finished = assertIs<ParrotUiState.Finished>(vm.state.value)
        assertEquals(1, finished.stars)
        assertEquals(2, progress.steps[Animal.PARROT])
    }

    private class RecordingSpeech : Speech {
        var voices: Set<Language> = Language.entries.toSet()
        val spoken = mutableListOf<SpeechPart>()
        var lastAll: List<SpeechPart>? = null

        override fun speak(text: String, language: Language) {
            spoken += SpeechPart(text, language)
        }

        override fun speakAll(parts: List<SpeechPart>) {
            lastAll = parts
            spoken += parts
        }

        override fun hasVoice(language: Language): Boolean = language in voices

        override fun stop() = Unit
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
