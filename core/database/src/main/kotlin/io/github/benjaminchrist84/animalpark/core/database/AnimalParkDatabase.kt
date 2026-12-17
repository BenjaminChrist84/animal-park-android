package io.github.benjaminchrist84.animalpark.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import io.github.benjaminchrist84.animalpark.core.database.dao.ProfileDao
import io.github.benjaminchrist84.animalpark.core.database.dao.ProgressDao
import io.github.benjaminchrist84.animalpark.core.database.entity.DifficultyStepEntity
import io.github.benjaminchrist84.animalpark.core.database.entity.ProfileEntity
import io.github.benjaminchrist84.animalpark.core.database.entity.StarCountEntity
import io.github.benjaminchrist84.animalpark.core.database.entity.WornMedalEntity

@Database(
    entities = [ProfileEntity::class, DifficultyStepEntity::class, StarCountEntity::class, WornMedalEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class AnimalParkDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao

    abstract fun progressDao(): ProgressDao

    companion object {
        const val NAME = "animal-park.db"
    }
}
