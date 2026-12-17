package io.github.benjaminchrist84.animalpark.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import io.github.benjaminchrist84.animalpark.core.database.entity.CourseRecordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CourseRecordDao {
    @Query("SELECT * FROM course_records WHERE profile_id = :profileId AND avatar = :avatar AND animal = :animal")
    suspend fun records(profileId: Long, avatar: String, animal: String): List<CourseRecordEntity>

    @Query("SELECT * FROM course_records WHERE profile_id = :profileId AND avatar = :avatar AND animal = :animal")
    fun observeRecords(profileId: Long, avatar: String, animal: String): Flow<List<CourseRecordEntity>>

    @Query(
        "SELECT * FROM course_records WHERE profile_id = :profileId AND avatar = :avatar AND animal = :animal AND course = :course",
    )
    suspend fun record(profileId: Long, avatar: String, animal: String, course: Int): CourseRecordEntity?

    @Upsert
    suspend fun upsert(record: CourseRecordEntity)

    /**
     * Merges a run into the record atomically: `done` stays true once reached and the best carrot count only
     * grows. Returns the record from before (or `null` when the course was never recorded).
     */
    @Transaction
    suspend fun merge(profileId: Long, avatar: String, animal: String, course: Int, done: Boolean, carrots: Int): CourseRecordEntity? {
        val before = record(profileId, avatar, animal, course)
        upsert(
            CourseRecordEntity(
                profileId = profileId,
                avatar = avatar,
                animal = animal,
                course = course,
                done = (before?.done ?: false) || done,
                bestCarrots = maxOf(before?.bestCarrots ?: 0, carrots),
            ),
        )
        return before
    }
}
