package io.github.benjaminchrist84.animalpark.core.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import io.github.benjaminchrist84.animalpark.core.database.AnimalParkDatabase
import io.github.benjaminchrist84.animalpark.core.domain.MiniGameDefinition
import io.github.benjaminchrist84.animalpark.core.domain.MiniGameKind
import io.github.benjaminchrist84.animalpark.core.domain.applyRoundResult
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.Avatar
import io.github.benjaminchrist84.animalpark.core.model.Language
import io.github.benjaminchrist84.animalpark.core.model.RoundResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RepositoryTest {
    @get:Rule val folder = TemporaryFolder()

    private val db = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext<Context>(),
        AnimalParkDatabase::class.java,
    ).allowMainThreadQueries().build()

    private val dataStoreScope = CoroutineScope(SupervisorJob())
    private val activeStore = ActiveProfileStore(
        PreferenceDataStoreFactory.create(scope = dataStoreScope) { folder.newFile("test.preferences_pb") },
    )
    private val year = 2026
    private val profiles = DefaultProfileRepository(db.profileDao(), activeStore) { year }
    private val progress = DefaultProgressRepository(db.progressDao())
    private val courses = DefaultCourseRecordRepository(db.courseRecordDao())

    @After
    fun tearDown() {
        db.close()
        dataStoreScope.cancel()
    }

    @Test
    fun `create stores a trimmed name and the birth year`() = runTest {
        val id = profiles.create("  Mia ", age = 6, avatar = Avatar.CAT, language = Language.SV)
        val profile = profiles.profile(id).first()!!
        assertEquals("Mia", profile.name)
        assertEquals(2020, profile.birthYear)
        assertEquals(6, profiles.ageOf(profile))
        assertEquals(Language.SV, profile.language)
    }

    @Test
    fun `the age grows with the clock`() = runTest {
        val id = profiles.create("Ole", age = 4, avatar = Avatar.BOY, language = Language.DE)
        val profile = profiles.profile(id).first()!!
        val nextYear = DefaultProfileRepository(db.profileDao(), activeStore) { year + 1 }
        assertEquals(5, nextYear.ageOf(profile))
    }

    @Test
    fun `invalid input is rejected`() = runTest {
        assertFailsWith<IllegalArgumentException> { profiles.create("  ", 5, Avatar.GIRL, Language.DE) }
        assertFailsWith<IllegalArgumentException> { profiles.create("Mia", 3, Avatar.GIRL, Language.DE) }
        assertFailsWith<IllegalArgumentException> { profiles.create("Mia", 11, Avatar.GIRL, Language.DE) }
    }

    @Test
    fun `active profile follows selection, changes and deletion`() = runTest {
        val id = profiles.create("Mia", 6, Avatar.GIRL, Language.DE)
        profiles.activeProfile.test {
            assertNull(awaitItem())
            profiles.select(id)
            assertEquals("Mia", awaitItem()?.name)
            profiles.setLanguage(id, Language.SV)
            assertEquals(Language.SV, awaitItem()?.language)
            profiles.delete(id)
            assertNull(awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `progress repository works as the store of applyRoundResult`() = runTest {
        val id = profiles.create("Mia", 6, Avatar.GIRL, Language.DE)
        val game = object : MiniGameDefinition {
            override val animal = Animal.FOX
            override val kind = MiniGameKind.QUIZ
            override val maxStep = 10
            override fun startStepForAge(age: Int) = 3
        }
        val perfect = RoundResult(completed = true, mistakes = 0, total = 10)
        repeat(5) { applyRoundResult(progress, id, Avatar.GIRL, 6, game, perfect) }

        assertEquals(mapOf(Animal.FOX to 5), progress.observeStars(id, Avatar.GIRL).first())
        assertEquals(Animal.FOX, progress.observeWornMedal(id, Avatar.GIRL).first())
        assertEquals(8, progress.step(id, Animal.FOX))
        assertEquals(emptyMap(), progress.observeStars(id, Avatar.FOX).first())
    }

    @Test
    fun `course records per avatar - done once, best carrots only grow`() = runTest {
        val id = profiles.create("Mia", 6, Avatar.GIRL, Language.DE)
        assertEquals(emptyMap(), courses.records(id, Avatar.GIRL, Animal.RABBIT))
        assertEquals(
            CourseSaveResult(firstDone = true, newBest = true),
            courses.saveCourse(id, Avatar.GIRL, Animal.RABBIT, 1, done = true, carrots = 7),
        )
        assertEquals(
            CourseSaveResult(firstDone = false, newBest = false),
            courses.saveCourse(id, Avatar.GIRL, Animal.RABBIT, 1, done = true, carrots = 5),
        )
        assertEquals(
            CourseSaveResult(firstDone = false, newBest = true),
            courses.saveCourse(id, Avatar.GIRL, Animal.RABBIT, 2, done = false, carrots = 3),
        )
        assertEquals(
            mapOf(1 to CourseRecord(done = true, bestCarrots = 7), 2 to CourseRecord(done = false, bestCarrots = 3)),
            courses.observeRecords(id, Avatar.GIRL, Animal.RABBIT).first(),
        )
        // Another avatar starts without records; the first one keeps its own.
        assertEquals(emptyMap(), courses.records(id, Avatar.CAT, Animal.RABBIT))
        assertEquals(emptyMap(), courses.records(id, Avatar.GIRL, Animal.FOX))
        assertEquals(true, courses.records(id, Avatar.GIRL, Animal.RABBIT)[1]?.done)
    }
}
