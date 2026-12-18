package io.github.benjaminchrist84.animalpark.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import io.github.benjaminchrist84.animalpark.core.database.entity.ProfileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profiles ORDER BY id")
    fun observeAll(): Flow<List<ProfileEntity>>

    @Query("SELECT * FROM profiles WHERE id = :id")
    fun observe(id: Long): Flow<ProfileEntity?>

    @Query("SELECT * FROM profiles WHERE id = :id")
    suspend fun get(id: Long): ProfileEntity?

    @Insert
    suspend fun insert(profile: ProfileEntity): Long

    @Update
    suspend fun update(profile: ProfileEntity)

    @Query("UPDATE profiles SET language = :language WHERE id = :id")
    suspend fun setLanguage(id: Long, language: String)

    @Query("UPDATE profiles SET avatar = :avatar WHERE id = :id")
    suspend fun setAvatar(id: Long, avatar: String)

    @Query("UPDATE profiles SET challenge_mode = :on WHERE id = :id")
    suspend fun setChallengeMode(id: Long, on: Boolean)

    @Query("DELETE FROM profiles WHERE id = :id")
    suspend fun delete(id: Long)
}
