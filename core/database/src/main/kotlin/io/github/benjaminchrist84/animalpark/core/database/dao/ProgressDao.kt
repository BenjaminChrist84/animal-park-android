package io.github.benjaminchrist84.animalpark.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import io.github.benjaminchrist84.animalpark.core.database.entity.DifficultyStepEntity
import io.github.benjaminchrist84.animalpark.core.database.entity.LastPlayedEntity
import io.github.benjaminchrist84.animalpark.core.database.entity.StarCountEntity
import io.github.benjaminchrist84.animalpark.core.database.entity.WornMedalEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProgressDao {
    @Query("SELECT step FROM difficulty_steps WHERE profile_id = :profileId AND animal = :animal")
    suspend fun step(profileId: Long, animal: String): Int?

    @Upsert
    suspend fun upsertStep(step: DifficultyStepEntity)

    @Query("SELECT * FROM difficulty_steps WHERE profile_id = :profileId")
    fun observeSteps(profileId: Long): Flow<List<DifficultyStepEntity>>

    @Upsert
    suspend fun upsertLastPlayed(lastPlayed: LastPlayedEntity)

    @Query("SELECT * FROM last_played WHERE profile_id = :profileId")
    fun observeLastPlayed(profileId: Long): Flow<List<LastPlayedEntity>>

    @Query("SELECT stars FROM stars WHERE profile_id = :profileId AND avatar = :avatar AND animal = :animal")
    suspend fun stars(profileId: Long, avatar: String, animal: String): Int?

    @Query("SELECT * FROM stars WHERE profile_id = :profileId AND avatar = :avatar")
    fun observeStars(profileId: Long, avatar: String): Flow<List<StarCountEntity>>

    /** The stars of all the profile's avatars and animals, one row per avatar and animal (the avatar chooser). */
    @Query("SELECT * FROM stars WHERE profile_id = :profileId")
    fun observeAllStars(profileId: Long): Flow<List<StarCountEntity>>

    /** The stars of all the profile's avatars and animals together (challenge mode, ADR 0002 addendum). */
    @Query("SELECT COALESCE(SUM(stars), 0) FROM stars WHERE profile_id = :profileId")
    suspend fun totalStars(profileId: Long): Int

    @Query("SELECT COALESCE(SUM(stars), 0) FROM stars WHERE profile_id = :profileId")
    fun observeTotalStars(profileId: Long): Flow<Int>

    /** Whether challenge mode is on; `null` for an unknown profile. */
    @Query("SELECT challenge_mode FROM profiles WHERE id = :profileId")
    suspend fun challengeMode(profileId: Long): Boolean?

    @Query("INSERT OR IGNORE INTO stars (profile_id, avatar, animal, stars) VALUES (:profileId, :avatar, :animal, 0)")
    suspend fun insertZeroStars(profileId: Long, avatar: String, animal: String)

    @Query("UPDATE stars SET stars = stars + 1 WHERE profile_id = :profileId AND avatar = :avatar AND animal = :animal")
    suspend fun incrementStars(profileId: Long, avatar: String, animal: String)

    /** Adds one star atomically and returns the new count. */
    @Transaction
    suspend fun addStar(profileId: Long, avatar: String, animal: String): Int {
        insertZeroStars(profileId, avatar, animal)
        incrementStars(profileId, avatar, animal)
        return stars(profileId, avatar, animal) ?: 0
    }

    @Query("SELECT animal FROM worn_medals WHERE profile_id = :profileId AND avatar = :avatar")
    fun observeWornMedal(profileId: Long, avatar: String): Flow<String?>

    @Upsert
    suspend fun upsertWornMedal(medal: WornMedalEntity)
}
