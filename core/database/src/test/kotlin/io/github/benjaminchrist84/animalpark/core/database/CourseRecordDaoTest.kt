package io.github.benjaminchrist84.animalpark.core.database

import android.content.Context
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import io.github.benjaminchrist84.animalpark.core.database.entity.CourseRecordEntity
import io.github.benjaminchrist84.animalpark.core.database.entity.ProfileEntity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CourseRecordDaoTest {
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
    fun mergeKeepsDoneAndTheBestCarrots() = runTest {
        val id = newProfile()
        val dao = db.courseRecordDao()
        assertNull(dao.merge(id, "girl", "rabbit", 1, done = true, carrots = 7))
        assertEquals(
            CourseRecordEntity(id, "girl", "rabbit", 1, done = true, bestCarrots = 7),
            dao.merge(id, "girl", "rabbit", 1, false, 3),
        )
        assertEquals(listOf(CourseRecordEntity(id, "girl", "rabbit", 1, done = true, bestCarrots = 7)), dao.records(id, "girl", "rabbit"))
        assertTrue(dao.records(id, "cat", "rabbit").isEmpty())
    }

    @Test
    fun recordsGoWithTheirProfile() = runTest {
        val id = newProfile()
        db.courseRecordDao().merge(id, "girl", "rabbit", 2, done = true, carrots = 1)
        db.profileDao().delete(id)
        assertTrue(db.courseRecordDao().records(id, "girl", "rabbit").isEmpty())
    }

    @Test
    fun migratesFromVersionOneKeepingProfiles() {
        migrations.createDatabase(MIGRATION_DB, 1).use { old ->
            old.execSQL("INSERT INTO profiles (id, name, birth_year, avatar, language) VALUES (1, 'Mia', 2019, 'girl', 'de')")
        }
        migrations.runMigrationsAndValidate(MIGRATION_DB, 2, true).use { migrated ->
            migrated.query("SELECT name FROM profiles").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Mia", cursor.getString(0))
            }
            migrated.query("SELECT COUNT(*) FROM course_records").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(0, cursor.getInt(0))
            }
        }
    }

    private companion object {
        const val MIGRATION_DB = "migration-test.db"
    }
}
