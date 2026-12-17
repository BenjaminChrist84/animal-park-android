package io.github.benjaminchrist84.animalpark.core.data

import io.github.benjaminchrist84.animalpark.core.database.dao.CourseRecordDao
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.Avatar
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** The record of one course: finished at least once, and the most carrots of a finished run. */
data class CourseRecord(val done: Boolean, val bestCarrots: Int)

/** What saving a course run changed. */
data class CourseSaveResult(val firstDone: Boolean, val newBest: Boolean)

/**
 * Records of the courses of an animal's mini-game (the rabbit's courses), per profile, avatar and animal like
 * stars (ADR 0002). Courses never played are missing from the maps.
 */
interface CourseRecordRepository {
    /** Course number → record, for the profile's [avatar]. */
    suspend fun records(profileId: Long, avatar: Avatar, animal: Animal): Map<Int, CourseRecord>

    fun observeRecords(profileId: Long, avatar: Avatar, animal: Animal): Flow<Map<Int, CourseRecord>>

    /**
     * Remembers a course run: `done` stays true once reached, and the best carrot count only grows.
     * Tells what is new.
     */
    suspend fun saveCourse(profileId: Long, avatar: Avatar, animal: Animal, course: Int, done: Boolean, carrots: Int): CourseSaveResult
}

internal class DefaultCourseRecordRepository(private val dao: CourseRecordDao) : CourseRecordRepository {
    override suspend fun records(profileId: Long, avatar: Avatar, animal: Animal): Map<Int, CourseRecord> =
        dao.records(profileId, avatar.id, animal.id).associate { it.course to CourseRecord(it.done, it.bestCarrots) }

    override fun observeRecords(profileId: Long, avatar: Avatar, animal: Animal): Flow<Map<Int, CourseRecord>> =
        dao.observeRecords(profileId, avatar.id, animal.id).map { rows ->
            rows.associate { it.course to CourseRecord(it.done, it.bestCarrots) }
        }

    override suspend fun saveCourse(
        profileId: Long,
        avatar: Avatar,
        animal: Animal,
        course: Int,
        done: Boolean,
        carrots: Int,
    ): CourseSaveResult {
        val before = dao.merge(profileId, avatar.id, animal.id, course, done, carrots)
        return CourseSaveResult(
            firstDone = done && before?.done != true,
            newBest = carrots > (before?.bestCarrots ?: 0),
        )
    }
}
