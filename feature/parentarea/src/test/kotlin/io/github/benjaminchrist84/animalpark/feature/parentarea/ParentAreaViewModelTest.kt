package io.github.benjaminchrist84.animalpark.feature.parentarea

import io.github.benjaminchrist84.animalpark.core.data.ProfileRepository
import io.github.benjaminchrist84.animalpark.core.data.ProgressOverviewRepository
import io.github.benjaminchrist84.animalpark.core.data.ProgressRepository
import io.github.benjaminchrist84.animalpark.core.domain.MiniGameDefinition
import io.github.benjaminchrist84.animalpark.core.domain.MiniGameKind
import io.github.benjaminchrist84.animalpark.core.domain.MiniGameRegistry
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.Avatar
import io.github.benjaminchrist84.animalpark.core.model.Language
import io.github.benjaminchrist84.animalpark.core.model.Profile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ParentAreaViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val mia = Profile(1, "Mia", 2020, Avatar.GIRL, Language.DE)
    private val ole = Profile(2, "Ole", 2018, Avatar.CAT, Language.SV)
    private val progress = FakeProgress()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun game(animal: Animal) = object : MiniGameDefinition {
        override val animal = animal
        override val kind = MiniGameKind.QUIZ
        override val maxStep = 8
        override fun startStepForAge(age: Int) = age - 3
    }

    private val profiles = FakeProfiles(listOf(mia, ole))

    private fun viewModel() = ParentAreaViewModel(
        profiles,
        progress,
        progress,
        // Registered in another order than the island's: the overview follows the island.
        MiniGameRegistry(listOf(game(Animal.OWL), game(Animal.FOX))),
        Clock.fixed(Instant.parse("2026-12-17T08:00:00Z"), ZoneOffset.UTC),
    )

    @Test
    fun `shows the first child, switches children and stores a changed step`() = runTest(dispatcher) {
        val vm = viewModel()
        backgroundScope.launch { vm.state.collect {} }
        var state = assertNotNull(vm.state.value)
        assertEquals(mia, state.profile)
        assertEquals(6, state.age)
        assertEquals(listOf(Animal.FOX, Animal.OWL), state.overview.animals.map { it.animal })
        val fox = state.overview.animals[0]
        assertTrue(fox.isStartStep)
        assertEquals(3, fox.step)

        vm.changeStep(fox, +1)
        assertEquals(4, progress.steps.value[1L to Animal.FOX])
        state = assertNotNull(vm.state.value)
        assertEquals(4, state.overview.animals[0].step)
        assertEquals(false, state.overview.animals[0].isStartStep)

        vm.chooseProfile(ole)
        state = assertNotNull(vm.state.value)
        assertEquals(ole, state.profile)
        assertEquals(5, state.overview.animals[0].step)
    }

    @Test
    fun `stores nothing at the ends of the range`() = runTest(dispatcher) {
        val vm = viewModel()
        backgroundScope.launch { vm.state.collect {} }
        val owl = assertNotNull(vm.state.value).overview.animals[1].copy(step = 8, isStartStep = false)
        vm.changeStep(owl, +1)
        assertTrue(progress.steps.value.isEmpty())
    }

    @Test
    fun `shows the open and closed stands and switches challenge mode`() = runTest(dispatcher) {
        val vm = viewModel()
        backgroundScope.launch { vm.state.collect {} }
        var stands = assertNotNull(vm.state.value).stands
        assertEquals(true, stands.challengeMode)
        assertEquals(2, stands.open)
        assertEquals(15, stands.total)
        assertTrue(Animal.FOX in stands.closed)
        assertTrue(Animal.CHAMELEON !in stands.closed)

        vm.setChallengeMode(false)
        stands = assertNotNull(vm.state.value).stands
        assertEquals(false, stands.challengeMode)
        assertEquals(15, stands.open)
        assertTrue(stands.closed.isEmpty())
    }

    private class FakeProfiles(list: List<Profile>) : ProfileRepository {
        val all = MutableStateFlow(list)
        override val profiles: Flow<List<Profile>> = all
        override val activeProfile: Flow<Profile?> = flowOf(null)
        override fun profile(id: Long): Flow<Profile?> = flowOf(null)
        override suspend fun create(name: String, age: Int, avatar: Avatar, language: Language): Long = 0
        override suspend fun delete(id: Long) = Unit
        override suspend fun select(id: Long?) = Unit
        override suspend fun setLanguage(id: Long, language: Language) = Unit
        override suspend fun setAvatar(id: Long, avatar: Avatar) = Unit
        override suspend fun setChallengeMode(id: Long, on: Boolean) {
            all.value = all.value.map { if (it.id == id) it.copy(challengeMode = on) else it }
        }
        override fun ageOf(profile: Profile): Int = 2026 - profile.birthYear
    }

    private class FakeProgress :
        ProgressRepository,
        ProgressOverviewRepository {
        val steps = MutableStateFlow<Map<Pair<Long, Animal>, Int>>(emptyMap())
        override suspend fun step(profileId: Long, animal: Animal): Int? = steps.value[profileId to animal]
        override suspend fun setStep(profileId: Long, animal: Animal, step: Int) {
            steps.value = steps.value + ((profileId to animal) to step)
        }
        override suspend fun stars(profileId: Long, avatar: Avatar, animal: Animal): Int = 0
        override suspend fun addStar(profileId: Long, avatar: Avatar, animal: Animal): Int = 1
        override suspend fun wearMedal(profileId: Long, avatar: Avatar, animal: Animal) = Unit
        override fun observeStars(profileId: Long, avatar: Avatar): Flow<Map<Animal, Int>> = flowOf(emptyMap())
        override fun observeWornMedal(profileId: Long, avatar: Avatar): Flow<Animal?> = flowOf(null)
        override fun observeSteps(profileId: Long): Flow<Map<Animal, Int>> =
            steps.map { all -> all.filterKeys { it.first == profileId }.mapKeys { it.key.second } }
        override fun observeLastPlayed(profileId: Long): Flow<Map<Animal, Long>> = flowOf(emptyMap())
    }
}
