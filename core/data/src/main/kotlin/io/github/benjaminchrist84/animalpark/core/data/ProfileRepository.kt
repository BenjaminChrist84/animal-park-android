package io.github.benjaminchrist84.animalpark.core.data

import io.github.benjaminchrist84.animalpark.core.database.dao.ProfileDao
import io.github.benjaminchrist84.animalpark.core.database.entity.ProfileEntity
import io.github.benjaminchrist84.animalpark.core.model.Avatar
import io.github.benjaminchrist84.animalpark.core.model.Language
import io.github.benjaminchrist84.animalpark.core.model.Profile
import io.github.benjaminchrist84.animalpark.core.model.ProfileAge
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** The profiles on this device and which one is playing. Single source of truth for profiles. */
interface ProfileRepository {
    val profiles: Flow<List<Profile>>

    /** The chosen profile, or `null` before one is chosen (or after it was deleted). */
    val activeProfile: Flow<Profile?>

    fun profile(id: Long): Flow<Profile?>

    /** Creates a profile; [age] becomes a birth year. Returns the new id. */
    suspend fun create(name: String, age: Int, avatar: Avatar, language: Language): Long

    suspend fun delete(id: Long)

    suspend fun select(id: Long?)

    suspend fun setLanguage(id: Long, language: Language)

    suspend fun setAvatar(id: Long, avatar: Avatar)

    /** Turns challenge mode on or off; nothing about the stands is stored, so no stand closes again. */
    suspend fun setChallengeMode(id: Long, on: Boolean)

    /** The profile's age this year. */
    fun ageOf(profile: Profile): Int
}

internal class DefaultProfileRepository(
    private val dao: ProfileDao,
    private val activeStore: ActiveProfileStore,
    private val yearClock: YearClock,
) : ProfileRepository {

    override val profiles: Flow<List<Profile>> = dao.observeAll()
        .map { list -> list.mapNotNull { it.toModel() } }
        .distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    override val activeProfile: Flow<Profile?> = activeStore.activeProfileId.flatMapLatest { id ->
        if (id == null) flowOf(null) else profile(id)
    }

    override fun profile(id: Long): Flow<Profile?> = dao.observe(id).map { it?.toModel() }.distinctUntilChanged()

    override suspend fun create(name: String, age: Int, avatar: Avatar, language: Language): Long {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "A profile needs a name" }
        require(age in ProfileAge.range) { "Age must be in ${ProfileAge.range}" }
        return dao.insert(
            ProfileEntity(
                name = trimmed,
                birthYear = ProfileAge.birthYearFor(age, yearClock.currentYear()),
                avatar = avatar.id,
                language = language.code,
            ),
        )
    }

    override suspend fun delete(id: Long) {
        if (activeStore.activeProfileId.first() == id) activeStore.set(null)
        dao.delete(id)
    }

    override suspend fun select(id: Long?) = activeStore.set(id)

    override suspend fun setLanguage(id: Long, language: Language) = dao.setLanguage(id, language.code)

    override suspend fun setAvatar(id: Long, avatar: Avatar) = dao.setAvatar(id, avatar.id)

    override suspend fun setChallengeMode(id: Long, on: Boolean) = dao.setChallengeMode(id, on)

    override fun ageOf(profile: Profile): Int = profile.ageIn(yearClock.currentYear())
}

internal fun ProfileEntity.toModel(): Profile? {
    val avatar = Avatar.fromId(avatar) ?: return null
    val language = Language.fromCode(language) ?: return null
    return Profile(id = id, name = name, birthYear = birthYear, avatar = avatar, language = language, challengeMode = challengeMode)
}
