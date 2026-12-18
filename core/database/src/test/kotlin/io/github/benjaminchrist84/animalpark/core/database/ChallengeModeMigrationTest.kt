package io.github.benjaminchrist84.animalpark.core.database

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Version 4 adds the challenge-mode setting per profile; profiles from before keep everything and have it on. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ChallengeModeMigrationTest {
    @get:Rule
    val migrations = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AnimalParkDatabase::class.java)

    @Test
    fun migratesFromVersionThreeWithChallengeModeOn() {
        migrations.createDatabase(MIGRATION_DB, 3).use { old ->
            old.execSQL("INSERT INTO profiles (id, name, birth_year, avatar, language) VALUES (1, 'Mia', 2019, 'girl', 'de')")
            old.execSQL("INSERT INTO profiles (id, name, birth_year, avatar, language) VALUES (2, 'Ola', 2017, 'fox', 'sv')")
            old.execSQL("INSERT INTO stars (profile_id, avatar, animal, stars) VALUES (1, 'girl', 'fox', 3)")
            old.execSQL("INSERT INTO stars (profile_id, avatar, animal, stars) VALUES (1, 'cat', 'bee', 2)")
            old.execSQL("INSERT INTO difficulty_steps (profile_id, animal, step) VALUES (1, 'fox', 4)")
        }
        migrations.runMigrationsAndValidate(MIGRATION_DB, 4, true).use { migrated ->
            migrated.query("SELECT id, name, avatar, language, challenge_mode FROM profiles ORDER BY id").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Mia", cursor.getString(1))
                assertEquals("girl", cursor.getString(2))
                assertEquals(1, cursor.getInt(4))
                assertTrue(cursor.moveToNext())
                assertEquals("Ola", cursor.getString(1))
                assertEquals("sv", cursor.getString(3))
                assertEquals(1, cursor.getInt(4))
            }
            migrated.query("SELECT SUM(stars) FROM stars WHERE profile_id = 1").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(5, cursor.getInt(0))
            }
            migrated.query("SELECT step FROM difficulty_steps WHERE profile_id = 1 AND animal = 'fox'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(4, cursor.getInt(0))
            }
        }
    }

    @Test
    fun migratesFromVersionOneToFour() {
        migrations.createDatabase(MIGRATION_DB, 1).use { old ->
            old.execSQL("INSERT INTO profiles (id, name, birth_year, avatar, language) VALUES (1, 'Mia', 2019, 'girl', 'de')")
        }
        migrations.runMigrationsAndValidate(MIGRATION_DB, 4, true).use { migrated ->
            migrated.query("SELECT challenge_mode FROM profiles").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1, cursor.getInt(0))
            }
        }
    }

    private companion object {
        const val MIGRATION_DB = "migration-test-4.db"
    }
}
