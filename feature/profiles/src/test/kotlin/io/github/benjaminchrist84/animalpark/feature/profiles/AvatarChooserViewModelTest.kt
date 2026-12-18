package io.github.benjaminchrist84.animalpark.feature.profiles

import io.github.benjaminchrist84.animalpark.core.data.ProfileRepository
import io.github.benjaminchrist84.animalpark.core.data.ProgressRepository
import io.github.benjaminchrist84.animalpark.core.domain.AvatarProgress
import io.github.benjaminchrist84.animalpark.core.i18n.LocalizedStrings
import io.github.benjaminchrist84.animalpark.core.i18n.R
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.Avatar
import io.github.benjaminchrist84.animalpark.core.model.Language
import io.github.benjaminchrist84.animalpark.core.model.Profile
import io.github.benjaminchrist84.animalpark.core.sound.SoundEffect
import io.github.benjaminchrist84.animalpark.core.sound.SoundEffects
import io.github.benjaminchrist84.animalpark.core.speech.Speech
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class AvatarChooserViewModelTest {
    private val lina = Profile(1, "Lina", 2020, Avatar.CAT, Language.DE)

    private class FakeProfiles(initial: Profile) : ProfileRepository {
        val profile = MutableStateFlow(initial)
        override val profiles: Flow<List<Profile>> = profile.map { listOf(it) }
        override val activeProfile: Flow<Profile?> = profile
        override fun profile(id: Long) = profile
        override suspend fun create(name: String, age: Int, avatar: Avatar, language: Language) = 0L
        override suspend fun delete(id: Long) = Unit
        override suspend fun select(id: Long?) = Unit
        override suspend fun setLanguage(id: Long, language: Language) = Unit
        override suspend fun setAvatar(id: Long, avatar: Avatar) {
            profile.value = profile.value.copy(avatar = avatar)
        }
        override suspend fun setChallengeMode(id: Long, on: Boolean) = Unit
        override fun ageOf(profile: Profile) = 6
    }

    private class FakeProgress(val perAvatar: Map<Avatar, AvatarProgress>) : ProgressRepository {
        override fun observeAvatarProgress(profileId: Long) = flowOf(perAvatar)
        override fun observeStars(profileId: Long, avatar: Avatar) = flowOf(emptyMap<Animal, Int>())
        override fun observeWornMedal(profileId: Long, avatar: Avatar) = flowOf<Animal?>(null)
        override suspend fun step(profileId: Long, animal: Animal): Int? = null
        override suspend fun setStep(profileId: Long, animal: Animal, step: Int) = Unit
        override suspend fun stars(profileId: Long, avatar: Avatar, animal: Animal) = 0
        override suspend fun addStar(profileId: Long, avatar: Avatar, animal: Animal) = 1
        override suspend fun wearMedal(profileId: Long, avatar: Avatar, animal: Animal) = Unit
    }

    private val spoken = mutableListOf<String>()
    private val sounds = mutableListOf<SoundEffect>()
    private var stopped = 0
    private val speech = object : Speech {
        override fun speak(text: String, language: Language) {
            spoken += text
        }
        override fun stop() {
            stopped++
        }
    }
    private val sound = object : SoundEffects {
        override val muted: StateFlow<Boolean> = MutableStateFlow(false)
        override fun setMuted(muted: Boolean) = Unit
        override fun play(effect: SoundEffect) {
            sounds += effect
        }
    }

    /** Strings as their resource id and arguments, so the test sees which text was picked. */
    private val strings = object : LocalizedStrings {
        override fun get(language: Language, id: Int, vararg formatArgs: Any): String = when (id) {
            R.string.avatars_confirm -> "confirm(${formatArgs.joinToString()})"
            R.string.avatars_confirmNoStars -> "confirmNoStars(${formatArgs.joinToString()})"
            R.string.avatars_welcomeBack -> "welcomeBack(${formatArgs.joinToString()})"
            R.string.avatars_welcomeBackOne -> "welcomeBackOne"
            R.string.avatars_newStart -> "newStart"
            R.string.avatars_startFresh_girl -> "freshGirl"
            R.string.avatars_keeps_cat -> "catKeeps"
            else -> "text"
        }
    }

    private val profiles = FakeProfiles(lina)

    private fun TestScope.chooser(vararg progress: Pair<Avatar, AvatarProgress>): AvatarChooserViewModel {
        val viewModel = AvatarChooserViewModel(profiles, FakeProgress(progress.toMap()), speech, sound, strings)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }
        return viewModel
    }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `shows every avatar with its own stars and medals and marks the current one`() = runTest {
        val viewModel = chooser(Avatar.CAT to AvatarProgress(7, 1))
        val avatars = viewModel.state.value!!.avatars
        assertEquals(Avatar.entries, avatars.map { it.avatar })
        assertEquals(AvatarChoice(Avatar.CAT, AvatarProgress(7, 1), current = true), avatars.first { it.avatar == Avatar.CAT })
        assertEquals(AvatarChoice(Avatar.FOX, AvatarProgress.NONE, current = false), avatars.first { it.avatar == Avatar.FOX })
    }

    @Test
    fun `the current avatar just closes the chooser`() = runTest {
        val viewModel = chooser(Avatar.CAT to AvatarProgress(3, 0))
        var left = 0
        viewModel.choose(Avatar.CAT) { left++ }
        assertEquals(1, left)
        assertEquals(Avatar.CAT, profiles.profile.value.avatar)
        assertEquals(emptyList(), sounds)
    }

    @Test
    fun `an avatar with stars switches at once and says its stars are still there`() = runTest {
        val viewModel = chooser(Avatar.FOX to AvatarProgress(4, 0), Avatar.BOY to AvatarProgress(1, 0))
        var left = 0
        viewModel.choose(Avatar.FOX) { left++ }
        assertEquals(Avatar.FOX, profiles.profile.value.avatar)
        assertEquals(1, left)
        assertEquals(listOf(SoundEffect.STAR), sounds)
        assertEquals("welcomeBack(4)", spoken.last())

        // A second tap while the switch is under way does nothing; a new chooser switches again.
        viewModel.choose(Avatar.BOY) {}
        assertEquals(Avatar.FOX, profiles.profile.value.avatar)
        chooser(Avatar.FOX to AvatarProgress(4, 0), Avatar.BOY to AvatarProgress(1, 0)).choose(Avatar.BOY) {}
        assertEquals(Avatar.BOY, profiles.profile.value.avatar)
        assertEquals("welcomeBackOne", spoken.last())
    }

    @Test
    fun `an avatar at 0 stars asks first and says the old one keeps its stars`() = runTest {
        val viewModel = chooser(Avatar.CAT to AvatarProgress(2, 0))
        var left = 0
        viewModel.choose(Avatar.GIRL) { left++ }
        assertEquals(AvatarConfirm(Avatar.GIRL, "confirm(freshGirl, catKeeps)"), viewModel.state.value!!.confirm)
        assertEquals("confirm(freshGirl, catKeeps)", spoken.last())
        assertEquals(Avatar.CAT, profiles.profile.value.avatar)
        assertEquals(0, left)

        viewModel.cancelConfirm()
        assertNull(viewModel.state.value!!.confirm)
        assertEquals(1, stopped)
        assertEquals(Avatar.CAT, profiles.profile.value.avatar)

        viewModel.choose(Avatar.GIRL) { left++ }
        viewModel.confirmSwitch { left++ }
        assertEquals(Avatar.GIRL, profiles.profile.value.avatar)
        assertEquals(1, left)
        assertEquals("newStart", spoken.last())
        assertEquals(listOf(SoundEffect.STAR), sounds)
    }

    @Test
    fun `without stars the question leaves out what the old avatar keeps`() = runTest {
        val viewModel = chooser()
        viewModel.choose(Avatar.GIRL) {}
        assertEquals("confirmNoStars(freshGirl)", viewModel.state.value!!.confirm?.text)
    }
}
