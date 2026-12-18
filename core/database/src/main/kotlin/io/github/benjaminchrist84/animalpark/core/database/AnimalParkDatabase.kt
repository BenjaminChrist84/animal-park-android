package io.github.benjaminchrist84.animalpark.core.database

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import io.github.benjaminchrist84.animalpark.core.database.dao.CourseRecordDao
import io.github.benjaminchrist84.animalpark.core.database.dao.ProfileDao
import io.github.benjaminchrist84.animalpark.core.database.dao.ProgressDao
import io.github.benjaminchrist84.animalpark.core.database.entity.CourseRecordEntity
import io.github.benjaminchrist84.animalpark.core.database.entity.DifficultyStepEntity
import io.github.benjaminchrist84.animalpark.core.database.entity.LastPlayedEntity
import io.github.benjaminchrist84.animalpark.core.database.entity.ProfileEntity
import io.github.benjaminchrist84.animalpark.core.database.entity.StarCountEntity
import io.github.benjaminchrist84.animalpark.core.database.entity.WornMedalEntity

@Database(
    entities = [
        ProfileEntity::class,
        DifficultyStepEntity::class,
        StarCountEntity::class,
        WornMedalEntity::class,
        CourseRecordEntity::class,
        LastPlayedEntity::class,
    ],
    version = 4,
    exportSchema = true,
    autoMigrations = [
        // 2: course records of the rabbit's courses (a new table only).
        AutoMigration(from = 1, to = 2),
        // 3: when each animal was last played, for the parent area (a new table only).
        AutoMigration(from = 2, to = 3),
        // 4: whether challenge mode is on, per profile (a new column, on for existing profiles).
        AutoMigration(from = 3, to = 4),
    ],
)
abstract class AnimalParkDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao

    abstract fun progressDao(): ProgressDao

    abstract fun courseRecordDao(): CourseRecordDao

    companion object {
        const val NAME = "animal-park.db"
    }
}
