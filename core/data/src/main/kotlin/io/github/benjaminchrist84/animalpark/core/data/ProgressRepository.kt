package io.github.benjaminchrist84.animalpark.core.data

import io.github.benjaminchrist84.animalpark.core.database.dao.ProgressDao
import io.github.benjaminchrist84.animalpark.core.database.entity.DifficultyStepEntity
import io.github.benjaminchrist84.animalpark.core.database.entity.WornMedalEntity
import io.github.benjaminchrist84.animalpark.core.domain.ProgressStore
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.Avatar
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Stars, medals and difficulty steps (ADR 0002). `applyRoundResult` works against it as a [ProgressStore]. */
interface ProgressRepository : ProgressStore {
    /** Stars per animal of a profile's avatar; animals without stars are missing (= 0). */
    fun observeStars(profileId: Long, avatar: Avatar): Flow<Map<Animal, Int>>

    /** The medal the avatar wears, or `null`. */
    fun observeWornMedal(profileId: Long, avatar: Avatar): Flow<Animal?>
}

internal class DefaultProgressRepository(private val dao: ProgressDao) : ProgressRepository {
    override suspend fun step(profileId: Long, animal: Animal): Int? = dao.step(profileId, animal.id)

    override suspend fun setStep(profileId: Long, animal: Animal, step: Int) =
        dao.upsertStep(DifficultyStepEntity(profileId, animal.id, step))

    override suspend fun stars(profileId: Long, avatar: Avatar, animal: Animal): Int =
        dao.stars(profileId, avatar.id, animal.id) ?: 0

    override suspend fun addStar(profileId: Long, avatar: Avatar, animal: Animal): Int =
        dao.addStar(profileId, avatar.id, animal.id)

    override suspend fun wearMedal(profileId: Long, avatar: Avatar, animal: Animal) =
        dao.upsertWornMedal(WornMedalEntity(profileId, avatar.id, animal.id))

    override fun observeStars(profileId: Long, avatar: Avatar): Flow<Map<Animal, Int>> =
        dao.observeStars(profileId, avatar.id).map { rows ->
            rows.mapNotNull { row -> Animal.fromId(row.animal)?.let { it to row.stars } }.toMap()
        }

    override fun observeWornMedal(profileId: Long, avatar: Avatar): Flow<Animal?> =
        dao.observeWornMedal(profileId, avatar.id).map { id -> id?.let(Animal::fromId) }
}
