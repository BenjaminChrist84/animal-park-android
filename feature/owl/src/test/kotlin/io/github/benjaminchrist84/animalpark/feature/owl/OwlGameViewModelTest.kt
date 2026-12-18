package io.github.benjaminchrist84.animalpark.feature.owl

import io.github.benjaminchrist84.animalpark.core.data.ProfileRepository
import io.github.benjaminchrist84.animalpark.core.data.ProgressRepository
import io.github.benjaminchrist84.animalpark.core.i18n.LocalizedStrings
import io.github.benjaminchrist84.animalpark.core.input.Command
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.Avatar
import io.github.benjaminchrist84.animalpark.core.model.Language
import io.github.benjaminchrist84.animalpark.core.model.Profile
import io.github.benjaminchrist84.animalpark.core.pictures.PictureWords
import io.github.benjaminchrist84.animalpark.core.sound.SoundEffect
import io.github.benjaminchrist84.animalpark.core.sound.SoundEffects
import io.github.benjaminchrist84.animalpark.core.speech.Speech
import io.github.benjaminchrist84.animalpark.core.ui.AnswerTargets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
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
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The quiz flow around spelling (web `quizGame.js`): a wrong letter is the task's one mistake, the child goes on. */
@OptIn(ExperimentalCoroutinesApi::class)
class OwlGameViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val progress = FakeProgress()
    private val sounds = mutableListOf<SoundEffect>()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(step: Int, age: Int = 4): OwlGameViewModel {
        progress.steps[Animal.OWL] = step
        val profile = Profile(1, "Kim", 2026 - age, Avatar.entries.first(), Language.DE)
        val vm = OwlGameViewModel(
            FakeProfiles(profile),
            progress,
            object : Speech {
                override fun speak(text: String, language: Language) = Unit
                override fun stop() = Unit
            },
            object : SoundEffects {
                override val muted: StateFlow<Boolean> = MutableStateFlow(false)

                override fun setMuted(muted: Boolean) = Unit
                override fun play(effect: SoundEffect) {
                    sounds += effect
                }
            },
            object : LocalizedStrings {
                override fun get(language: Language, id: Int, vararg formatArgs: Any) = "text ${formatArgs.joinToString()}"
            },
            Random(1),
        )
        runCurrent()
        return vm
    }

    private val OwlGameViewModel.playing get() = assertIs<OwlUiState.Playing>(state.value)

    private fun OwlGameViewModel.tap(index: Int) = onCommand(Command.Select(AnswerTargets.of(index)))

    /** Spells the current word, tapping one wrong tile first when [slip] is set. */
    private fun OwlGameViewModel.spell(slip: Boolean) {
        val task = playing.task
        val letters = PictureWords.lettersOf(task.answer)
        if (slip) {
            val wrong = task.options.indexOfFirst { it != letters[0] }
            tap(wrong)
            tap(wrong) // a second slip in the same task is not a second mistake
            assertEquals(wrong, playing.wrongTile?.tile)
        }
        letters.forEach { letter ->
            val tile = task.options.indices.first { it !in playing.usedTiles && task.options[it] == letter }
            tap(tile)
        }
    }

    @Test
    fun `a wrong letter counts once, the child goes on and the word still answers the task`() = runTest(dispatcher) {
        val vm = viewModel(step = 7)
        val total = vm.playing.total
        vm.spell(slip = true)
        val answered = vm.playing
        assertEquals(true, answered.feedback?.correct)
        assertEquals(PictureWords.lettersOf(answered.task.answer), answered.spelled)
        assertEquals(listOf(SoundEffect.WRONG, SoundEffect.WRONG, SoundEffect.CORRECT), sounds.take(3))
        advanceUntilIdle()
        repeat(total - 1) {
            assertNull(vm.playing.feedback)
            vm.spell(slip = false)
            advanceUntilIdle()
        }
        val finished = assertIs<OwlUiState.Finished>(vm.state.value)
        // One mistake: not completed, so no star (web finishRound).
        assertTrue(progress.stars == 0, "no star after a mistake")
        assertTrue(finished.stars == 0)
    }

    @Test
    fun `a used tile cannot be tapped again`() = runTest(dispatcher) {
        val vm = viewModel(step = 7)
        val task = vm.playing.task
        val first = task.options.indexOfFirst { it == PictureWords.lettersOf(task.answer)[0] }
        vm.tap(first)
        vm.tap(first)
        assertEquals(1, vm.playing.spelled.size)
        assertNull(vm.playing.wrongTile)
    }

    @Test
    fun `a perfect round earns a star`() = runTest(dispatcher) {
        val vm = viewModel(step = 1)
        repeat(vm.playing.total) {
            val task = vm.playing.task
            vm.tap(task.options.indexOf(task.answer))
            advanceUntilIdle()
        }
        assertIs<OwlUiState.Finished>(vm.state.value)
        assertEquals(1, progress.stars)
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
