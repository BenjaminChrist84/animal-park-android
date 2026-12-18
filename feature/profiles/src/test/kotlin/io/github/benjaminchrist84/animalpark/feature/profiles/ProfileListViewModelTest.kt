package io.github.benjaminchrist84.animalpark.feature.profiles

import io.github.benjaminchrist84.animalpark.core.data.ProfileRepository
import io.github.benjaminchrist84.animalpark.core.data.ProgressRepository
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
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileListViewModelTest {
    private val mia = Profile(1, "Mia", 2020, Avatar.GIRL, Language.DE)

    private class FakeProfiles(initial: List<Profile>) : ProfileRepository {
        val list = MutableStateFlow(initial)
        val active = MutableStateFlow<Long?>(null)
        override val profiles: Flow<List<Profile>> = list
        override val activeProfile: Flow<Profile?> = active.map { id -> list.value.firstOrNull { it.id == id } }
        override fun profile(id: Long) = list.map { l -> l.firstOrNull { it.id == id } }
        override suspend fun create(name: String, age: Int, avatar: Avatar, language: Language) = 0L
        override suspend fun delete(id: Long) {
            list.value = list.value.filterNot { it.id == id }
        }
        override suspend fun select(id: Long?) {
            active.value = id
        }
        override suspend fun setLanguage(id: Long, language: Language) = Unit
        override suspend fun setAvatar(id: Long, avatar: Avatar) = Unit
        override suspend fun setChallengeMode(id: Long, on: Boolean) = Unit
        override fun ageOf(profile: Profile) = 6
    }

    private class FakeProgress : ProgressRepository {
        override fun observeStars(profileId: Long, avatar: Avatar) = flowOf(mapOf(Animal.FOX to 3, Animal.OWL to 1))
        override fun observeWornMedal(profileId: Long, avatar: Avatar) = flowOf<Animal?>(null)
        override suspend fun step(profileId: Long, animal: Animal): Int? = null
        override suspend fun setStep(profileId: Long, animal: Animal, step: Int) = Unit
        override suspend fun stars(profileId: Long, avatar: Avatar, animal: Animal) = 0
        override suspend fun addStar(profileId: Long, avatar: Avatar, animal: Animal) = 1
        override suspend fun wearMedal(profileId: Long, avatar: Avatar, animal: Animal) = Unit
    }

    private val profiles = FakeProfiles(listOf(mia))
    private lateinit var viewModel: ProfileListViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = ProfileListViewModel(profiles, FakeProgress(), Random(1))
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `cards show the stars of the current avatar`() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.cards.collect {} }
        assertEquals(listOf(ProfileCard(mia, 4)), viewModel.cards.value)
    }

    @Test
    fun `a wrong parent gate answer clears the field and does not delete`() = runTest {
        viewModel.requestDelete(mia)
        viewModel.onGateInput("1")
        viewModel.confirmGate(onOpenParentArea = { error("must not open") })
        val gate = viewModel.gate.value!!
        assertTrue(gate.wrong)
        assertEquals("", gate.input)
        assertEquals(listOf(mia), profiles.list.value)
    }

    @Test
    fun `the right answer deletes the profile`() = runTest {
        viewModel.requestDelete(mia)
        val task = viewModel.gate.value!!.task
        assertTrue(task.a in 6..9 && task.b in 6..9)
        viewModel.onGateInput("${task.answer}")
        viewModel.confirmGate(onOpenParentArea = { error("must not open") })
        assertNull(viewModel.gate.value)
        assertTrue(profiles.list.value.isEmpty())
    }

    @Test
    fun `the parent area opens only behind the parent gate`() = runTest {
        var opened = 0
        viewModel.requestParentArea()
        assertEquals(GatePurpose.OpenParentArea, viewModel.gate.value!!.purpose)
        viewModel.onGateInput("1")
        viewModel.confirmGate { opened++ }
        assertEquals(0, opened)
        viewModel.onGateInput("${viewModel.gate.value!!.task.answer}")
        viewModel.confirmGate { opened++ }
        assertEquals(1, opened)
        assertNull(viewModel.gate.value)
        assertEquals(listOf(mia), profiles.list.value)
    }

    @Test
    fun `choosing selects the profile`() = runTest {
        var chosen = false
        viewModel.choose(mia) { chosen = true }
        assertEquals(1L, profiles.active.value)
        assertTrue(chosen)
    }
}
