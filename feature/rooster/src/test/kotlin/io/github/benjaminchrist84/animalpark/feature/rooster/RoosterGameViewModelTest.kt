package io.github.benjaminchrist84.animalpark.feature.rooster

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
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.ChoiceTask
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.Hand
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.OrderTask
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.RoosterTarget
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.RoosterVariant
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.SetClockTask
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.hourOf
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.minuteOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class RoosterGameViewModelTest {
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

    /** Returns the resource id and arguments, so tests can tell texts apart without Android resources. */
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

    private fun TestScope.start(step: Int, age: Int = 6, variant: RoosterVariant? = null): RoosterGameViewModel {
        for (seed in 0 until 200) {
            progress = FakeProgress(step)
            speech.spoken.clear()
            val viewModel = RoosterGameViewModel(FakeProfiles(mia, age), progress, speech, sound, FakeStrings(), Random(seed))
            advanceUntilIdle()
            if (variant == null || viewModel.playing.variant == variant) return viewModel
        }
        error("No seed gives $variant")
    }

    private val RoosterGameViewModel.playing get() = assertIs<RoosterUiState.Playing>(state.value)

    private fun select(target: RoosterTarget) = Command.Select(target.id)

    /** Solves the current task without a mistake. */
    private fun TestScope.solve(viewModel: RoosterGameViewModel) {
        when (val task = viewModel.playing.task) {
            is OrderTask -> task.order.forEach { viewModel.onCommand(select(RoosterTarget.Choice(task.cards.indexOf(it)))) }
            is ChoiceTask -> viewModel.onCommand(select(RoosterTarget.Choice(task.options.indexOf(task.answer))))
            is SetClockTask -> {
                val minute = minuteOf(task.answer)
                viewModel.onCommand(select(RoosterTarget.HandAt(Hand.MINUTE, minute / 60.0)))
                viewModel.onCommand(select(RoosterTarget.HandAt(Hand.HOUR, (hourOf(task.answer) % 12 + minute / 60.0) / 12)))
                viewModel.onCommand(Command.Confirm)
            }
        }
        advanceUntilIdle()
    }

    @Test
    fun `the intro of the variant comes before the first prompt`() = runTest {
        val viewModel = start(step = 3, variant = RoosterVariant.SET)
        val intro = R.string.rooster_intro_set.toString()
        assertEquals(listOf("$intro ${viewModel.playing.prompt}"), speech.spoken)
    }

    @Test
    fun `a round without mistakes is completed and gives a star`() = runTest {
        for (variant in RoosterVariant.entries) {
            val viewModel = start(step = 4, variant = variant)
            assertEquals(if (variant == RoosterVariant.DAY) 8 else 10, viewModel.playing.total)
            while (viewModel.state.value is RoosterUiState.Playing) solve(viewModel)
            assertEquals(1, assertIs<RoosterUiState.Finished>(viewModel.state.value).stars, "$variant")
            assertEquals(5, progress.storedStep)
        }
    }

    @Test
    fun `a round about the day stops at eight tasks`() = runTest {
        val viewModel = start(step = 1, age = 9, variant = RoosterVariant.DAY)
        assertEquals(8, viewModel.playing.total)
    }

    @Test
    fun `a wrong picture of the day counts once and the child goes on`() = runTest {
        val viewModel = start(step = 3, variant = RoosterVariant.DAY)
        while (viewModel.playing.task !is OrderTask) solve(viewModel)
        val task = viewModel.playing.task as OrderTask
        val wrong = task.cards.indexOf(task.order.last())
        repeat(2) { viewModel.onCommand(select(RoosterTarget.Choice(wrong))) }
        assertEquals(Mood.SORRY, viewModel.playing.mood)
        assertEquals(R.string.rooster_day_notYet.toString(), viewModel.playing.bubble)
        solve(viewModel)
        while (viewModel.state.value is RoosterUiState.Playing) solve(viewModel)
        assertEquals(0, assertIs<RoosterUiState.Finished>(viewModel.state.value).stars)
        assertEquals(2, progress.storedStep)
    }

    @Test
    fun `a wrong time turns the hands to the right one`() = runTest {
        val viewModel = start(step = 6, variant = RoosterVariant.SET)
        val task = viewModel.playing.task as SetClockTask
        viewModel.onCommand(Command.Confirm)
        runCurrent()
        assertEquals(false, viewModel.playing.marked?.correct)
        assertEquals(task.start, viewModel.playing.clock)
        assertTrue(SoundEffect.WRONG in sound.played)
        // Input is ignored while the feedback shows.
        viewModel.onCommand(Command.Direction.Right)
        assertEquals(task.start, viewModel.playing.clock)
        advanceTimeBy(600)
        assertEquals(task.answer, viewModel.playing.clock)
        advanceTimeBy(3_000)
        assertEquals(2, viewModel.playing.current)
    }
}
