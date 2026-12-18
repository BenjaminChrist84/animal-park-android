package io.github.benjaminchrist84.animalpark.feature.penguin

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
import io.github.benjaminchrist84.animalpark.feature.penguin.PenguinGameViewModel.Companion.PAUSE_AFTER_GOAL_MS
import io.github.benjaminchrist84.animalpark.feature.penguin.PenguinGameViewModel.Companion.PAUSE_AFTER_RIGHT_MS
import io.github.benjaminchrist84.animalpark.feature.penguin.PenguinGameViewModel.Companion.PAUSE_AFTER_SPLASH_MS
import io.github.benjaminchrist84.animalpark.feature.penguin.PenguinGameViewModel.Companion.PAUSE_AFTER_WRONG_MS
import io.github.benjaminchrist84.animalpark.feature.penguin.PenguinGameViewModel.Companion.STEP_MS
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.Arrow
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.Cell
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.PathLevel
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.RunOutcome
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.walk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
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
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The flow of `penguinGame.js`: "Where is …?" as a quiz, "Lay a path" with runs, hints and the frog's step rule. */
@OptIn(ExperimentalCoroutinesApi::class)
class PenguinGameViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val progress = FakeProgress()
    private val sounds = mutableListOf<SoundEffect>()
    private val spoken = mutableListOf<String>()
    private val notes = mutableListOf<Double>()
    private var speaking = false
    private var stops = 0

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(step: Int, age: Int = 6, seed: Int = 1): PenguinGameViewModel {
        progress.steps[Animal.PENGUIN] = step
        val profile = Profile(1, "Kim", 2026 - age, Avatar.entries.first(), Language.DE)
        val vm = PenguinGameViewModel(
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
            { frequency, _ -> notes += frequency },
            object : LocalizedStrings {
                override fun get(language: Language, id: Int, vararg formatArgs: Any) =
                    if (formatArgs.isEmpty()) "text $id" else "text $id ${formatArgs.joinToString()}"
            },
            Random(seed),
        )
        runCurrent()
        return vm
    }

    /** A view model whose round is a path (the variant is picked at random from step 3). */
    private fun TestScope.pathViewModel(step: Int = 3, age: Int = 6): PenguinGameViewModel {
        for (seed in 1..50) {
            val vm = viewModel(step, age, seed)
            if (vm.playing.stage is PenguinStage.Path) return vm
            vm.quit()
        }
        error("No seed picked a path")
    }

    private val PenguinGameViewModel.playing get() = assertIs<PenguinUiState.Playing>(state.value)
    private val PenguinGameViewModel.where get() = assertIs<PenguinStage.Where>(playing.stage)
    private val PenguinGameViewModel.path get() = assertIs<PenguinStage.Path>(playing.stage)

    private fun text(res: Int) = "text $res"

    private fun PenguinGameViewModel.tapItem(id: Int) = onCommand(Command.Select(PenguinTarget.Item(id).id))
    private fun PenguinGameViewModel.lay(cards: List<Arrow>) = cards.forEach { onCommand(Command.Select(PenguinTarget.Card(it).id)) }

    private fun TestScope.runCards(vm: PenguinGameViewModel, cards: List<Arrow>) {
        vm.lay(cards)
        vm.onCommand(Command.Confirm)
        val level = vm.path.level
        advanceTimeBy(walk(level, cards).cells.size * STEP_MS + 1)
    }

    /** Cards that run the penguin into the water without passing the fish. */
    private fun offIce(level: PathLevel): List<Arrow> = Arrow.entries
        .map { arrow -> List(maxOf(level.width, level.height)) { arrow } }
        .map { cards -> walk(level, cards).let { run -> cards.take(run.cells.size) to run } }
        .first { (_, run) -> run.outcome == RunOutcome.WATER }
        .first

    private fun clear(vm: PenguinGameViewModel) = repeat(vm.path.cards.size) { vm.onCommand(Command.Undo) }

    // --- Where is …? -----------------------------------------------------------------------

    @Test
    fun `steps below 3 always ask where, reading the prompt with the thing and the reference`() = runTest(dispatcher) {
        val vm = viewModel(step = 1, age = 4)
        val stage = vm.where
        assertEquals(1, vm.playing.number)
        assertEquals(5, vm.playing.total)
        val task = stage.task
        val expected = "text ${PenguinTexts.where(
            task.relation,
        )} text ${PenguinTexts.thing(task.thing)}, text ${PenguinTexts.ref(task.ref)}"
        assertEquals(expected, vm.playing.prompt)
        assertEquals(listOf(expected), spoken)
        assertTrue(expected in vm.playing.promptCandidates)
    }

    @Test
    fun `a right thing praises, waits for the voice and goes on`() = runTest(dispatcher) {
        val vm = viewModel(step = 1, age = 4)
        val answer = vm.where.task.answer
        speaking = true
        vm.tapItem(answer)
        assertEquals(WhereAnswer(answer, answer, true), vm.where.answer)
        assertTrue(vm.playing.feedback in PenguinTexts.PRAISE.map(::text))
        assertEquals(listOf(SoundEffect.CORRECT), sounds)
        assertEquals(1, vm.playing.cheerTick)
        vm.tapItem(answer) // ignored while the feedback shows
        assertEquals(listOf(SoundEffect.CORRECT), sounds)
        advanceTimeBy(PAUSE_AFTER_RIGHT_MS + 3_000)
        assertEquals(1, vm.playing.number)
        speaking = false
        advanceTimeBy(SPEECH_POLL_MS + SPEECH_BREATH_MS + 1)
        assertEquals(2, vm.playing.number)
        assertNull(vm.where.answer)
        assertEquals("", vm.playing.feedback)
    }

    @Test
    fun `a wrong thing is a mistake and shows the right one`() = runTest(dispatcher) {
        val vm = viewModel(step = 1, age = 4)
        val answer = vm.where.task.answer
        val wrong = vm.where.task.scene.items.first { it.id != answer }.id
        vm.tapItem(wrong)
        assertEquals(WhereAnswer(wrong, answer, false), vm.where.answer)
        assertEquals(text(R.string.penguin_where_wrong), vm.playing.feedback)
        assertEquals(listOf(SoundEffect.WRONG), sounds)
        assertEquals(1, vm.playing.wiggleTick)
        advanceTimeBy(PAUSE_AFTER_WRONG_MS - 1)
        assertNotNull(vm.where.answer)
        advanceTimeBy(2)
        assertEquals(2, vm.playing.number)
    }

    @Test
    fun `a round without mistakes earns a star and goes up, one mistake goes down`() = runTest(dispatcher) {
        val vm = viewModel(step = 1, age = 4)
        repeat(5) {
            vm.tapItem(vm.where.task.answer)
            advanceTimeBy(PAUSE_AFTER_RIGHT_MS + 1)
        }
        val finished = assertIs<PenguinUiState.Finished>(vm.state.value)
        assertEquals(1, finished.stars)
        assertEquals(2, progress.steps[Animal.PENGUIN])
        assertEquals(SoundEffect.STAR, sounds.last())

        vm.startRound()
        runCurrent()
        val wrong = vm.where.task.scene.items.first { it.id != vm.where.task.answer }.id
        vm.tapItem(wrong)
        advanceTimeBy(PAUSE_AFTER_WRONG_MS + 1)
        repeat(4) {
            vm.tapItem(vm.where.task.answer)
            advanceTimeBy(PAUSE_AFTER_RIGHT_MS + 1)
        }
        assertIs<PenguinUiState.Finished>(vm.state.value)
        assertEquals(1, progress.steps[Animal.PENGUIN])
        assertEquals(1, progress.stars)
    }

    @Test
    fun `arrow commands and undo do nothing in where`() = runTest(dispatcher) {
        val vm = viewModel(step = 1, age = 4)
        vm.onCommand(Command.Direction.Left)
        vm.onCommand(Command.Undo)
        vm.onCommand(Command.Confirm)
        assertNull(vm.where.answer)
        assertTrue(sounds.isEmpty())
    }

    @Test
    fun `quitting where changes nothing`() = runTest(dispatcher) {
        val vm = viewModel(step = 1, age = 4)
        vm.tapItem(vm.where.task.answer)
        vm.quit()
        runCurrent()
        assertEquals(1, progress.steps[Animal.PENGUIN])
    }

    // --- Lay a path ------------------------------------------------------------------------

    @Test
    fun `lays and takes back arrow cards by touch and keyboard`() = runTest(dispatcher) {
        val vm = pathViewModel()
        assertEquals(text(R.string.penguin_path_task), vm.playing.prompt)
        vm.lay(listOf(Arrow.UP))
        vm.onCommand(Command.Direction.Left)
        assertEquals(listOf(Arrow.UP, Arrow.LEFT), vm.path.cards)
        vm.onCommand(Command.Undo)
        assertEquals(listOf(Arrow.UP), vm.path.cards)
        vm.onCommand(Command.Select(PenguinTarget.Undo.id))
        assertEquals(emptyList(), vm.path.cards)
        vm.onCommand(Command.Undo)
        assertEquals(listOf(SoundEffect.BLOCKED), sounds)
    }

    @Test
    fun `a full row knocks and says so without reading it`() = runTest(dispatcher) {
        val vm = pathViewModel()
        val spokenBefore = spoken.size
        vm.lay(List(vm.path.level.maxCards + 1) { Arrow.UP })
        assertEquals(vm.path.level.maxCards, vm.path.cards.size)
        assertEquals(text(R.string.penguin_path_full), vm.playing.feedback)
        assertEquals(listOf(SoundEffect.BLOCKED), sounds)
        assertEquals(spokenBefore, spoken.size)
        vm.onCommand(Command.Undo)
        assertEquals("", vm.playing.feedback)
    }

    @Test
    fun `go without cards knocks and asks for cards`() = runTest(dispatcher) {
        val vm = pathViewModel()
        vm.onCommand(Command.Confirm)
        assertEquals(listOf(SoundEffect.BLOCKED), sounds)
        assertEquals(text(R.string.penguin_path_empty), spoken.last())
        assertEquals(false, vm.path.running)
    }

    @Test
    fun `the penguin walks card by card with a note each and eats the fish`() = runTest(dispatcher) {
        val vm = pathViewModel()
        val level = vm.path.level
        vm.lay(level.shortest)
        val stopsBefore = stops
        vm.onCommand(Command.Select(PenguinTarget.Go.id))
        assertEquals(stopsBefore + 1, stops)
        runCurrent()
        assertTrue(vm.path.running)
        assertEquals(0, vm.path.activeCard)
        assertEquals(listOf(PenguinGameViewModel.STEP_NOTES[0]), notes)
        vm.onCommand(Command.Undo) // ignored while walking
        assertEquals(level.shortest.size, vm.path.cards.size)
        advanceTimeBy(level.shortest.size * STEP_MS + 1)
        assertEquals(level.goal, vm.path.walker)
        assertEquals(level.shortest.size, notes.size)
        assertTrue(vm.path.eaten)
        assertEquals(text(R.string.penguin_path_goal), vm.playing.feedback)
        assertEquals(SoundEffect.CORRECT, sounds.last())
        advanceTimeBy(PAUSE_AFTER_GOAL_MS + 1)
        assertEquals(2, vm.playing.number)
        assertEquals(text(R.string.penguin_path_next), vm.playing.prompt)
        assertEquals(emptyList(), vm.path.cards)
    }

    @Test
    fun `go works when the main dispatcher starts coroutines right away, as on a device`() = runTest(dispatcher) {
        // Dispatchers.Main.immediate runs a launched block in place, so the first step (no delay) runs inside go().
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val vm = pathViewModel()
        val level = vm.path.level
        vm.lay(level.shortest)
        vm.onCommand(Command.Confirm)
        assertTrue(vm.path.running)
        assertEquals(0, vm.path.activeCard)
        assertEquals(listOf(PenguinGameViewModel.STEP_NOTES[0]), notes)
        advanceTimeBy(level.shortest.size * STEP_MS + 1)
        assertEquals(level.goal, vm.path.walker)
        assertTrue(vm.path.eaten)
        advanceTimeBy(PAUSE_AFTER_GOAL_MS + 1)
        assertEquals(2, vm.playing.number)
        vm.quit()
    }

    @Test
    fun `a right thing goes on when the main dispatcher starts coroutines right away`() = runTest(dispatcher) {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val vm = viewModel(step = 1, age = 4)
        vm.tapItem(vm.where.task.answer)
        advanceTimeBy(PAUSE_AFTER_RIGHT_MS + SPEECH_BREATH_MS + SPEECH_POLL_MS + 1)
        assertEquals(2, vm.playing.number)
    }

    @Test
    fun `a splash is a mistake, marks the card, and keeps the cards to fix`() = runTest(dispatcher) {
        val vm = pathViewModel()
        val cards = offIce(vm.path.level)
        runCards(vm, cards)
        assertEquals(cards.lastIndex, vm.path.wrongCard)
        assertTrue(vm.path.sinking)
        assertEquals(text(R.string.penguin_path_water), vm.playing.feedback)
        assertEquals(SoundEffect.WRONG, sounds.last())
        vm.lay(listOf(Arrow.UP)) // ignored until the penguin is back
        assertEquals(cards, vm.path.cards)
        advanceTimeBy(PAUSE_AFTER_SPLASH_MS + 1)
        assertEquals(vm.path.level.start, vm.path.walker)
        assertEquals(false, vm.path.running)
        assertEquals(cards, vm.path.cards)
        assertNull(vm.path.hint)
        vm.onCommand(Command.Undo)
        assertNull(vm.path.wrongCard)
        assertEquals("", vm.playing.feedback)
    }

    @Test
    fun `two missed runs show the paw prints of the way`() = runTest(dispatcher) {
        val vm = pathViewModel()
        val level = vm.path.level
        runCards(vm, offIce(level))
        advanceTimeBy(PAUSE_AFTER_SPLASH_MS + 1)
        // Too short: the first card of the way only.
        clear(vm)
        runCards(vm, level.shortest.take(1))
        assertEquals(text(R.string.penguin_path_short), vm.playing.feedback)
        assertEquals(1, vm.path.puzzledTick)
        advanceTimeBy(PAUSE_AFTER_SPLASH_MS + 1)
        assertEquals(PenguinGameViewModel.prints(level), vm.path.hint)
        assertEquals(level.shortest.size - 1, vm.path.hint?.size)
        assertEquals(text(R.string.penguin_path_hint), spoken.last())
    }

    @Test
    fun `a path round played to the end gives a star, two misses keep the step`() = runTest(dispatcher) {
        val vm = pathViewModel(step = 3, age = 4)
        repeat(3) { index ->
            val level = vm.path.level
            if (index == 0) {
                repeat(2) {
                    runCards(vm, offIce(level))
                    advanceTimeBy(PAUSE_AFTER_SPLASH_MS + 1)
                    clear(vm)
                }
            }
            runCards(vm, level.shortest)
            advanceTimeBy(PAUSE_AFTER_GOAL_MS + 1)
        }
        val finished = assertIs<PenguinUiState.Finished>(vm.state.value)
        assertEquals(text(R.string.penguin_result_pathDone) + " Kim", finished.message)
        assertEquals(1, finished.stars)
        assertEquals(3, progress.steps[Animal.PENGUIN])
    }

    @Test
    fun `a perfect path round goes up`() = runTest(dispatcher) {
        val vm = pathViewModel(step = 3, age = 4)
        repeat(3) {
            runCards(vm, vm.path.level.shortest)
            advanceTimeBy(PAUSE_AFTER_GOAL_MS + 1)
        }
        val finished = assertIs<PenguinUiState.Finished>(vm.state.value)
        assertEquals(text(R.string.penguin_result_pathPerfect) + " Kim", finished.message)
        assertEquals(4, progress.steps[Animal.PENGUIN])
    }

    @Test
    fun `quitting a path round after the first run lowers the step, before it changes nothing`() = runTest(dispatcher) {
        val before = pathViewModel(step = 4)
        before.lay(listOf(Arrow.UP))
        before.quit()
        runCurrent()
        assertEquals(4, progress.steps[Animal.PENGUIN])

        val vm = pathViewModel(step = 4)
        runCards(vm, offIce(vm.path.level))
        vm.quit()
        advanceUntilIdle()
        assertEquals(3, progress.steps[Animal.PENGUIN])
        assertEquals(0, progress.stars)
    }

    @Test
    fun `prints are the floes of the shortest way without the fish`() {
        val level = PathLevel(3, 3, emptyList(), Cell(0, 0), Cell(2, 1), listOf(Arrow.RIGHT, Arrow.RIGHT, Arrow.DOWN), 6)
        assertEquals(listOf(Cell(1, 0), Cell(2, 0)), PenguinGameViewModel.prints(level))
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
