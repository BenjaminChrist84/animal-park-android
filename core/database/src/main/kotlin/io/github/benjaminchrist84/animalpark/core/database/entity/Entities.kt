package io.github.benjaminchrist84.animalpark.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A child's profile. Enums are stored by their stable ids (`girl`, `de`, `fox` ...). [challengeMode] is the only
 * setting of challenge mode (GLOSSARY.md); which stands are open is never stored but computed from the stars.
 * Profiles from before the column (database version 3) get it on, like the web's profiles without the setting.
 */
@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(name = "birth_year") val birthYear: Int,
    val avatar: String,
    val language: String,
    @ColumnInfo(name = "challenge_mode", defaultValue = "1") val challengeMode: Boolean = true,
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
data class DifficultyStepEntity(@ColumnInfo(name = "profile_id") val profileId: Long, val animal: String, val step: Int)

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
data class StarCountEntity(@ColumnInfo(name = "profile_id") val profileId: Long, val avatar: String, val animal: String, val stars: Int)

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
data class WornMedalEntity(@ColumnInfo(name = "profile_id") val profileId: Long, val avatar: String, val animal: String)

/**
 * The record of one course of an animal's mini-game (the rabbit's courses) for a profile's avatar, like stars
 * (ADR 0002): whether it was finished once and the most carrots of a finished run.
 */
@Entity(
    tableName = "course_records",
    primaryKeys = ["profile_id", "avatar", "animal", "course"],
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
data class CourseRecordEntity(
    @ColumnInfo(name = "profile_id") val profileId: Long,
    val avatar: String,
    val animal: String,
    val course: Int,
    val done: Boolean,
    @ColumnInfo(name = "best_carrots") val bestCarrots: Int,
)

/**
 * When a profile last ended a round with one animal, in milliseconds since 1970 (the parent area's "last played").
 * Written by `applyRoundResult`; profiles from before this table have no rows and read as never played.
 */
@Entity(
    tableName = "last_played",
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
data class LastPlayedEntity(
    @ColumnInfo(name = "profile_id") val profileId: Long,
    val animal: String,
    @ColumnInfo(name = "played_at") val playedAt: Long,
)
