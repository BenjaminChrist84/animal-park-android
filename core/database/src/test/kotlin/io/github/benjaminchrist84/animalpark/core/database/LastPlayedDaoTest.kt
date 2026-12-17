package io.github.benjaminchrist84.animalpark.core.database

import android.content.Context
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import io.github.benjaminchrist84.animalpark.core.database.entity.DifficultyStepEntity
import io.github.benjaminchrist84.animalpark.core.database.entity.LastPlayedEntity
import io.github.benjaminchrist84.animalpark.core.database.entity.ProfileEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** "Last played" and the steps of a profile, for the parent area. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LastPlayedDaoTest {
    private lateinit var db: AnimalParkDatabase

    @get:Rule
    val migrations = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AnimalParkDatabase::class.java)

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AnimalParkDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() = db.close()

    private suspend fun newProfile() =
        db.profileDao().insert(ProfileEntity(name = "Mia", birthYear = 2019, avatar = "girl", language = "de"))

    @Test
    fun keepsTheLatestTimePerAnimalAndGoesWithItsProfile() = runTest {
        val id = newProfile()
        val dao = db.progressDao()
        assertTrue(dao.observeLastPlayed(id).first().isEmpty())
        dao.upsertLastPlayed(LastPlayedEntity(id, "fox", 1_000))
        dao.upsertLastPlayed(LastPlayedEntity(id, "fox", 2_000))
        dao.upsertLastPlayed(LastPlayedEntity(id, "owl", 1_500))
        assertEquals(
            setOf(LastPlayedEntity(id, "fox", 2_000), LastPlayedEntity(id, "owl", 1_500)),
            dao.observeLastPlayed(id).first().toSet(),
        )
        db.profileDao().delete(id)
        assertTrue(dao.observeLastPlayed(id).first().isEmpty())
    }

    @Test
    fun observesAllStepsOfAProfile() = runTest {
        val id = newProfile()
        val dao = db.progressDao()
        dao.upsertStep(DifficultyStepEntity(id, "fox", 4))
        dao.upsertStep(DifficultyStepEntity(id, "owl", 2))
        assertEquals(setOf(DifficultyStepEntity(id, "fox", 4), DifficultyStepEntity(id, "owl", 2)), dao.observeSteps(id).first().toSet())
    }

    @Test
    fun migratesFromVersionTwoKeepingProgress() {
        migrations.createDatabase(MIGRATION_DB, 2).use { old ->
            old.execSQL("INSERT INTO profiles (id, name, birth_year, avatar, language) VALUES (1, 'Mia', 2019, 'girl', 'de')")
            old.execSQL("INSERT INTO difficulty_steps (profile_id, animal, step) VALUES (1, 'fox', 4)")
        }
        migrations.runMigrationsAndValidate(MIGRATION_DB, 3, true).use { migrated ->
            migrated.query("SELECT step FROM difficulty_steps WHERE profile_id = 1 AND animal = 'fox'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(4, cursor.getInt(0))
            }
            // Profiles stored before "last played" existed read as never played.
            migrated.query("SELECT COUNT(*) FROM last_played").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(0, cursor.getInt(0))
            }
        }
    }

    private companion object {
        const val MIGRATION_DB = "migration-test-3.db"
    }
}
