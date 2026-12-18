package io.github.benjaminchrist84.animalpark.feature.elephant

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
import io.github.benjaminchrist84.animalpark.feature.elephant.logic.ElephantTarget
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
import kotlin.test.assertTrue

/** The flow of `elephantGame.js`: memory counts only avoidable mistakes, "What is missing?" follows the quiz rule. */
@OptIn(ExperimentalCoroutinesApi::class)
class ElephantGameViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val progress = FakeProgress()
    private val sounds = mutableListOf<SoundEffect>()
    private val spoken = mutableListOf<String>()

    /** The voice reads until this virtual time (web `speech.speaking`). */
    private var speakingUntil = 0L

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    /** A seed whose first draw picks the [memory] or the "missing" variant. */
    private fun seedFor(memory: Boolean): Int = (1..100).first { (Random(it).nextInt(2) == 0) == memory }

    private fun TestScope.viewModel(memory: Boolean, step: Int = 1, age: Int = 4): ElephantGameViewModel {
        progress.steps[Animal.ELEPHANT] = step
        val profile = Profile(1, "Kim", 2026 - age, Avatar.entries.first(), Language.DE)
        val vm = ElephantGameViewModel(
            FakeProfiles(profile),
            progress,
            object : Speech {
                override fun speak(text: String, language: Language) {
                    spoken += text
                }
                override fun stop() = Unit
                override val isSpeaking: Boolean get() = testScheduler.currentTime < speakingUntil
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
            Random(seedFor(memory)),
        )
        runCurrent()
        return vm
    }

    private val ElephantGameViewModel.playing get() = assertIs<ElephantUiState.Playing>(state.value)

    private fun ElephantGameViewModel.select(target: ElephantTarget) = onCommand(Command.Select(target.id))

    /** Finds all pairs of the board on show. */
    private fun ElephantGameViewModel.clearBoard() {
        val board = assertIs<ElephantStage.Memory>(playing.stage)
        board.cards.groupBy { it.picture }.values.forEach { (first, second) ->
            select(ElephantTarget.Card(first.id))
            select(ElephantTarget.Card(second.id))
        }
    }

    @Test
    fun `memory - several boards, avoidable mistakes count over the round, up to three per board give a star`() = runTest(dispatcher) {
        val vm = viewModel(memory = true)
        val board = assertIs<ElephantStage.Memory>(vm.playing.stage)
        assertEquals(0 to 3, board.board to board.boards)
        assertEquals(3, board.pairs)
        val byPicture = board.cards.groupBy { it.picture }.values.map { cards -> cards.map { it.id } }
        val (a, b) = byPicture
        // A try of two new cards: no mistake. Then the same known cards again: a mistake each time.
        repeat(5) {
            vm.select(ElephantTarget.Card(a[0]))
            vm.select(ElephantTarget.Card(b[0]))
            assertTrue(vm.playing.waiting)
            vm.select(ElephantTarget.Card(a[1])) // ignored while two are shown
            advanceTimeBy(ElephantGameViewModel.SHOW_NO_PAIR_MS + 1)
            assertTrue(vm.playing.stage.let { it as ElephantStage.Memory }.cards.none { it.up })
        }
        assertEquals(4, sounds.count { it == SoundEffect.WRONG })
        vm.clearBoard()
        // "Super! Noch eins!", then the next, a little bigger board is dealt in.
        assertEquals("text ${R.string.elephant_nextBoard}", vm.playing.feedback)
        assertTrue(vm.playing.waiting)
        advanceTimeBy(ElephantGameViewModel.PAUSE_BEFORE_NEXT_BOARD_MS + 1)
        val second = assertIs<ElephantStage.Memory>(vm.playing.stage)
        assertEquals(1 to 4, second.board to second.pairs)
        assertTrue(second.found.isEmpty())
        assertEquals("", vm.playing.feedback)
        vm.clearBoard()
        advanceTimeBy(ElephantGameViewModel.PAUSE_BEFORE_NEXT_BOARD_MS + 1)
        assertEquals(2, assertIs<ElephantStage.Memory>(vm.playing.stage).board)
        vm.clearBoard()
        advanceUntilIdle()
        // 4 mistakes on the first board are fine: 3 per board are allowed over the round of 3 boards.
        val finished = assertIs<ElephantUiState.Finished>(vm.state.value)
        assertEquals(1, finished.stars)
        assertEquals(2, progress.steps[Animal.ELEPHANT])
        assertEquals("text ${R.string.elephant_result_memoryStar}", finished.message)
    }

    @Test
    fun `memory - the next board waits until the voice has finished`() = runTest(dispatcher) {
        val vm = viewModel(memory = true)
        speakingUntil = 5_000
        vm.clearBoard()
        advanceTimeBy(ElephantGameViewModel.PAUSE_BEFORE_NEXT_BOARD_MS + 1)
        assertEquals(0, assertIs<ElephantStage.Memory>(vm.playing.stage).board)
        advanceTimeBy(5_000 + SPEECH_BREATH_MS + SPEECH_POLL_MS)
        assertEquals(1, assertIs<ElephantStage.Memory>(vm.playing.stage).board)
    }

    @Test
    fun `missing - ready covers early, a wrong picture is a mistake and costs the star`() = runTest(dispatcher) {
        val vm = viewModel(memory = false, step = 3)
        var stage = assertIs<ElephantStage.Missing>(vm.playing.stage)
        assertEquals(5, stage.total)
        assertEquals("text ${R.string.elephant_task_look}", vm.playing.prompt)
        vm.select(ElephantTarget.Option(stage.task.answer)) // not yet: the pictures are still shown
        assertEquals(MissingPhase.LOOK, assertIs<ElephantStage.Missing>(vm.playing.stage).phase)
        vm.select(ElephantTarget.Ready)
        assertEquals(MissingPhase.COVERED, assertIs<ElephantStage.Missing>(vm.playing.stage).phase)
        advanceTimeBy(ElephantGameViewModel.COVERED_MS + 1)
        stage = assertIs<ElephantStage.Missing>(vm.playing.stage)
        assertEquals(MissingPhase.ANSWER, stage.phase)
        vm.select(ElephantTarget.Option(stage.task.options.first { it != stage.task.answer }))
        assertEquals(MissingPhase.DONE, assertIs<ElephantStage.Missing>(vm.playing.stage).phase)
        assertEquals(listOf(SoundEffect.WRONG), sounds)
        advanceTimeBy(ElephantGameViewModel.PAUSE_AFTER_WRONG_MS + 1)
        repeat(stage.total - 1) {
            val task = assertIs<ElephantStage.Missing>(vm.playing.stage)
            assertEquals(MissingPhase.LOOK, task.phase)
            // Without "Ready!" the pictures are covered when the time to look is up.
            advanceTimeBy(task.task.lookMs + ElephantGameViewModel.COVERED_MS + 2)
            vm.select(ElephantTarget.Option(assertIs<ElephantStage.Missing>(vm.playing.stage).task.answer))
            advanceTimeBy(ElephantGameViewModel.PAUSE_AFTER_RIGHT_MS + 1)
        }
        val finished = assertIs<ElephantUiState.Finished>(vm.state.value)
        assertEquals(0, finished.stars)
        assertEquals(2, progress.steps[Animal.ELEPHANT])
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
