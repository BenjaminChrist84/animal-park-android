package io.github.benjaminchrist84.animalpark.core.data

import io.github.benjaminchrist84.animalpark.core.database.dao.ProgressDao
import io.github.benjaminchrist84.animalpark.core.database.entity.DifficultyStepEntity
import io.github.benjaminchrist84.animalpark.core.database.entity.LastPlayedEntity
import io.github.benjaminchrist84.animalpark.core.database.entity.WornMedalEntity
import io.github.benjaminchrist84.animalpark.core.domain.AvatarProgress
import io.github.benjaminchrist84.animalpark.core.domain.ProgressStore
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.Avatar
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.time.Clock

/** Stars, medals and difficulty steps (ADR 0002). `applyRoundResult` works against it as a [ProgressStore]. */
interface ProgressRepository : ProgressStore {
    /** Stars per animal of a profile's avatar; animals without stars are missing (= 0). */
    fun observeStars(profileId: Long, avatar: Avatar): Flow<Map<Animal, Int>>

    /** The medal the avatar wears, or `null`. */
    fun observeWornMedal(profileId: Long, avatar: Avatar): Flow<Animal?>

    /**
     * The stars of all the profile's avatars and animals together, which open the stands in challenge mode (ADR 0002,
     * addendum). A default, so the mini-games' test doubles need not implement it.
     */
    fun observeTotalStars(profileId: Long): Flow<Int> = flowOf(0)

    /**
     * What each avatar of the profile has collected over all animals, for the avatar chooser (web
     * `store.getAvatarProgress`); avatars without stars are missing (= [AvatarProgress.NONE]). A default, so the
     * mini-games' test doubles need not implement it.
     */
    fun observeAvatarProgress(profileId: Long): Flow<Map<Avatar, AvatarProgress>> = flowOf(emptyMap())
}

/**
 * What the parent area shows besides the stars: every stored difficulty step of a profile and when it last ended a
 * round with each animal. A separate interface, so the mini-games' test doubles of [ProgressRepository] stay small.
 */
interface ProgressOverviewRepository {
    /** The stored steps per animal; animals without a stored step are missing (they start at the age's step). */
    fun observeSteps(profileId: Long): Flow<Map<Animal, Int>>

    /** When each animal's last round ended, in milliseconds since 1970; animals never played are missing. */
    fun observeLastPlayed(profileId: Long): Flow<Map<Animal, Long>>
}

/** [clock] gives the time of "last played". */
internal class DefaultProgressRepository(private val dao: ProgressDao, private val clock: Clock) :
    ProgressRepository,
    ProgressOverviewRepository {
    override suspend fun step(profileId: Long, animal: Animal): Int? = dao.step(profileId, animal.id)

    override suspend fun setStep(profileId: Long, animal: Animal, step: Int) =
        dao.upsertStep(DifficultyStepEntity(profileId, animal.id, step))

    override suspend fun stars(profileId: Long, avatar: Avatar, animal: Animal): Int = dao.stars(profileId, avatar.id, animal.id) ?: 0

    override suspend fun addStar(profileId: Long, avatar: Avatar, animal: Animal): Int = dao.addStar(profileId, avatar.id, animal.id)

    override suspend fun wearMedal(profileId: Long, avatar: Avatar, animal: Animal) =
        dao.upsertWornMedal(WornMedalEntity(profileId, avatar.id, animal.id))

    override suspend fun markPlayed(profileId: Long, animal: Animal) =
        dao.upsertLastPlayed(LastPlayedEntity(profileId, animal.id, clock.millis()))

    override suspend fun totalStars(profileId: Long): Int = dao.totalStars(profileId)

    override suspend fun isChallengeMode(profileId: Long): Boolean = dao.challengeMode(profileId) ?: false

    override fun observeTotalStars(profileId: Long): Flow<Int> = dao.observeTotalStars(profileId).distinctUntilChanged()

    override fun observeAvatarProgress(profileId: Long): Flow<Map<Avatar, AvatarProgress>> = dao.observeAllStars(profileId).map { rows ->
        rows.groupBy { it.avatar }
            .mapNotNull { (id, perAnimal) -> Avatar.fromId(id)?.let { it to AvatarProgress.of(perAnimal.map { row -> row.stars }) } }
            .toMap()
    }.distinctUntilChanged()

    override fun observeSteps(profileId: Long): Flow<Map<Animal, Int>> = dao.observeSteps(profileId).map { rows ->
        rows.mapNotNull { row -> Animal.fromId(row.animal)?.let { it to row.step } }.toMap()
    }

    override fun observeLastPlayed(profileId: Long): Flow<Map<Animal, Long>> = dao.observeLastPlayed(profileId).map { rows ->
        rows.mapNotNull { row -> Animal.fromId(row.animal)?.let { it to row.playedAt } }.toMap()
    }

    override fun observeStars(profileId: Long, avatar: Avatar): Flow<Map<Animal, Int>> =
        dao.observeStars(profileId, avatar.id).map { rows ->
            rows.mapNotNull { row -> Animal.fromId(row.animal)?.let { it to row.stars } }.toMap()
        }

    override fun observeWornMedal(profileId: Long, avatar: Avatar): Flow<Animal?> =
        dao.observeWornMedal(profileId, avatar.id).map { id -> id?.let(Animal::fromId) }
}
