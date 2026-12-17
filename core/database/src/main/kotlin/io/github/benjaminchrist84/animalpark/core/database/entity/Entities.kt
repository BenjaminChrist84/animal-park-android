package io.github.benjaminchrist84.animalpark.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** A child's profile. Enums are stored by their stable ids (`girl`, `de`, `fox` ...). */
@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(name = "birth_year") val birthYear: Int,
    val avatar: String,
    val language: String,
)

/** The difficulty step of a profile with one animal (ADR 0002). */
@Entity(
    tableName = "difficulty_steps",
    primaryKeys = ["profile_id", "animal"],
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profile_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("profile_id")],
)
data class DifficultyStepEntity(
    @ColumnInfo(name = "profile_id") val profileId: Long,
    val animal: String,
    val step: Int,
)

/** The stars of a profile's avatar with one animal (ADR 0002). */
@Entity(
    tableName = "stars",
    primaryKeys = ["profile_id", "avatar", "animal"],
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profile_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("profile_id")],
)
data class StarCountEntity(
    @ColumnInfo(name = "profile_id") val profileId: Long,
    val avatar: String,
    val animal: String,
    val stars: Int,
)

/** The medal a profile's avatar wears (an animal id). */
@Entity(
    tableName = "worn_medals",
    primaryKeys = ["profile_id", "avatar"],
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profile_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("profile_id")],
)
data class WornMedalEntity(
    @ColumnInfo(name = "profile_id") val profileId: Long,
    val avatar: String,
    val animal: String,
)
