package io.github.benjaminchrist84.animalpark.feature.squirrel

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
import io.github.benjaminchrist84.animalpark.feature.squirrel.logic.OddTask
import io.github.benjaminchrist84.animalpark.feature.squirrel.logic.SortTask
import io.github.benjaminchrist84.animalpark.feature.squirrel.logic.SquirrelTarget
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
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The flow of `squirrelGame.js`: wrong drops are one mistake per task, the next task waits for the voice. */
@OptIn(ExperimentalCoroutinesApi::class)
class SquirrelGameViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val progress = FakeProgress()
    private val sounds = mutableListOf<SoundEffect>()
    private val spoken = mutableListOf<String>()
    private var speaking = false

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(seed: Int, step: Int, age: Int = 4): SquirrelGameViewModel {
        progress.steps[Animal.SQUIRREL] = step
        val profile = Profile(1, "Kim", 2026 - age, Avatar.entries.first(), Language.DE)
        val vm = SquirrelGameViewModel(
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
            object : LocalizedStrings {
                override fun get(language: Language, id: Int, vararg formatArgs: Any) = "text $id"
            },
            Random(seed),
        )
        runCurrent()
        return vm
    }

    private val SquirrelGameViewModel.playing get() = assertIs<SquirrelUiState.Playing>(state.value)

    private fun SquirrelGameViewModel.select(target: SquirrelTarget) = onCommand(Command.Select(target.id))

    /** Sorts every thing of the current task into its basket. */
    private fun SquirrelGameViewModel.sortAll() {
        val task = assertIs<SortTask>(assertIs<SquirrelStage.Placing>(playing.stage).task)
        for (thing in task.things) {
            select(SquirrelTarget.Thing(thing.id))
            select(SquirrelTarget.Basket(thing.target))
        }
    }

    @Test
    fun `sort - wrong baskets cost one mistake per task, and the next task waits for the voice`() = runTest(dispatcher) {
        // Step 1 opens sorting and ordering; the first draw picks the variant.
        val vm = viewModel(seed = (1..100).first { Random(it).nextInt(2) == 0 }, step = 1)
        var stage = assertIs<SquirrelStage.Placing>(vm.playing.stage)
        val task = assertIs<SortTask>(stage.task)
        assertEquals(5, vm.playing.total)
        assertEquals("text ${R.string.squirrel_task_sort}", vm.playing.prompt)

        // A basket before a picture: a soft knock and a hint, not a mistake.
        vm.select(SquirrelTarget.Basket(task.groups.first()))
        assertEquals(listOf(SoundEffect.BLOCKED), sounds)
        assertEquals("text ${R.string.squirrel_pickFirst}", vm.playing.feedback)
        assertEquals(1, assertIs<SquirrelStage.Placing>(vm.playing.stage).hopTick)

        // Picking up, then tapping the same thing again puts it back down.
        val first = task.things.first()
        vm.select(SquirrelTarget.Thing(first.id))
        assertEquals(first.id, assertIs<SquirrelStage.Placing>(vm.playing.stage).selected)
        assertEquals("", vm.playing.feedback)
        vm.select(SquirrelTarget.Thing(first.id))
        assertNull(assertIs<SquirrelStage.Placing>(vm.playing.stage).selected)

        // Two wrong baskets: the thing stays in the pile.
        val wrong = task.groups.first { it != first.target }
        repeat(2) {
            vm.select(SquirrelTarget.Thing(first.id))
            vm.select(SquirrelTarget.Basket(wrong))
        }
        stage = assertIs<SquirrelStage.Placing>(vm.playing.stage)
        assertTrue(stage.placed.isEmpty())
        assertEquals("text ${R.string.squirrel_wrongBasket}", vm.playing.feedback)
        assertEquals(2, sounds.count { it == SoundEffect.WRONG })

        speaking = true
        vm.sortAll()
        assertTrue(vm.playing.waiting)
        assertTrue(assertIs<SquirrelStage.Placing>(vm.playing.stage).solved)
        // The praise is still being read: the task stays.
        advanceTimeBy(SquirrelGameViewModel.PAUSE_AFTER_SOLVED_MS + 2_000)
        assertEquals(1, vm.playing.current)
        speaking = false
        advanceTimeBy(SPEECH_POLL_MS + SPEECH_BREATH_MS + 1)
        assertEquals(2, vm.playing.current)
        assertTrue(!vm.playing.waiting)

        repeat(4) {
            vm.sortAll()
            advanceTimeBy(SquirrelGameViewModel.PAUSE_AFTER_SOLVED_MS + 1)
        }
        advanceUntilIdle()
        val finished = assertIs<SquirrelUiState.Finished>(vm.state.value)
        assertEquals(0, finished.stars)
        assertEquals(1, progress.steps[Animal.SQUIRREL])
    }

    @Test
    fun `odd - right answers in every task give a star and the next step`() = runTest(dispatcher) {
        val vm = viewModel(seed = (1..100).first { Random(it).nextInt(3) == 2 }, step = 2)
        assertIs<SquirrelStage.Odd>(vm.playing.stage)
        repeat(vm.playing.total) {
            val stage = assertIs<SquirrelStage.Odd>(vm.playing.stage)
            vm.select(SquirrelTarget.Thing(0)) // not a picture: ignored
            vm.select(SquirrelTarget.Picture(stage.task.answer))
            assertEquals(stage.task.answer, assertIs<SquirrelStage.Odd>(vm.playing.stage).chosen)
            vm.select(SquirrelTarget.Picture(stage.task.pictures.first { it != stage.task.answer })) // waiting: ignored
            advanceTimeBy(SquirrelGameViewModel.PAUSE_AFTER_RIGHT_MS + 1)
        }
        advanceUntilIdle()
        val finished = assertIs<SquirrelUiState.Finished>(vm.state.value)
        assertEquals(1, finished.stars)
        assertEquals(3, progress.steps[Animal.SQUIRREL])
        assertEquals(5, sounds.count { it == SoundEffect.CORRECT })
    }

    @Test
    fun `odd - a wrong picture is a mistake and waits longer`() = runTest(dispatcher) {
        val vm = viewModel(seed = (1..100).first { Random(it).nextInt(3) == 2 }, step = 2)
        val stage = assertIs<SquirrelStage.Odd>(vm.playing.stage)
        assertIs<OddTask>(stage.task)
        vm.select(SquirrelTarget.Picture(stage.task.pictures.first { it != stage.task.answer }))
        assertEquals(listOf(SoundEffect.WRONG), sounds)
        assertEquals("text ${R.string.squirrel_odd_wrong}", vm.playing.feedback)
        advanceTimeBy(SquirrelGameViewModel.PAUSE_AFTER_RIGHT_MS + 1)
        assertEquals(1, vm.playing.current)
        advanceTimeBy(SquirrelGameViewModel.PAUSE_AFTER_WRONG_MS - SquirrelGameViewModel.PAUSE_AFTER_RIGHT_MS)
        assertEquals(2, vm.playing.current)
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
