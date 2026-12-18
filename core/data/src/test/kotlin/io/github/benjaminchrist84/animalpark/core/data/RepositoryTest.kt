package io.github.benjaminchrist84.animalpark.core.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import io.github.benjaminchrist84.animalpark.core.database.AnimalParkDatabase
import io.github.benjaminchrist84.animalpark.core.domain.AvatarProgress
import io.github.benjaminchrist84.animalpark.core.domain.MEDAL_STARS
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
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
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
    private val clock = MutableClock(Instant.parse("2026-12-01T09:00:00Z"))
    private val progress = DefaultProgressRepository(db.progressDao(), clock)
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
    fun `applyRoundResult remembers when the round with the animal ended`() = runTest {
        val id = profiles.create("Mia", 6, Avatar.GIRL, Language.DE)
        val game = object : MiniGameDefinition {
            override val animal = Animal.FOX
            override val kind = MiniGameKind.QUIZ
            override val maxStep = 10
            override fun startStepForAge(age: Int) = 3
        }
        assertEquals(emptyMap(), progress.observeLastPlayed(id).first())
        applyRoundResult(progress, id, Avatar.GIRL, 6, game, RoundResult(completed = false, mistakes = 3, total = 10))
        assertEquals(mapOf(Animal.FOX to Instant.parse("2026-12-01T09:00:00Z").toEpochMilli()), progress.observeLastPlayed(id).first())
        clock.instant = Instant.parse("2026-12-03T08:00:00Z")
        applyRoundResult(progress, id, Avatar.CAT, 6, game, RoundResult(completed = true, mistakes = 0, total = 10))
        assertEquals(Instant.parse("2026-12-03T08:00:00Z").toEpochMilli(), progress.observeLastPlayed(id).first()[Animal.FOX])
        assertEquals(mapOf(Animal.FOX to 3), progress.observeSteps(id).first())
    }

    // --- Challenge mode (web store.test.js, "challenge mode") ----------------------------------------------------

    @Test
    fun `challenge mode is on for new profiles and can be switched per profile`() = runTest {
        val lina = profiles.create("Lina", 6, Avatar.CAT, Language.DE)
        val ella = profiles.create("Ella", 8, Avatar.GIRL, Language.SV)
        assertEquals(true, profiles.profile(lina).first()?.challengeMode)
        assertEquals(true, progress.isChallengeMode(lina))

        profiles.setChallengeMode(lina, false)
        assertEquals(false, profiles.profile(lina).first()?.challengeMode)
        assertEquals(false, progress.isChallengeMode(lina))
        assertEquals(true, progress.isChallengeMode(ella))
    }

    @Test
    fun `counts the stars of all avatars and animals together`() = runTest {
        val id = profiles.create("Lina", 6, Avatar.CAT, Language.DE)
        assertEquals(0, progress.totalStars(id))
        progress.addStar(id, Avatar.CAT, Animal.FOX)
        progress.addStar(id, Avatar.CAT, Animal.BEE)
        progress.addStar(id, Avatar.GIRL, Animal.FOX)
        assertEquals(1, progress.stars(id, Avatar.GIRL, Animal.FOX))
        assertEquals(3, progress.totalStars(id))
        assertEquals(3, progress.observeTotalStars(id).first())
    }

    // --- Switching the avatar (web store.test.js, "switching the avatar") ------------------------------------------

    @Test
    fun `switching the avatar starts at 0 stars and brings the old ones back on return`() = runTest {
        val id = profiles.create("Lina", 6, Avatar.CAT, Language.DE)
        repeat(MEDAL_STARS) { progress.addStar(id, Avatar.CAT, Animal.FOX) }
        progress.addStar(id, Avatar.CAT, Animal.OWL)
        progress.wearMedal(id, Avatar.CAT, Animal.FOX)
        progress.setStep(id, Animal.FOX, 4)

        profiles.setAvatar(id, Avatar.GIRL)
        assertEquals(Avatar.GIRL, profiles.profile(id).first()?.avatar)
        assertEquals(0, progress.stars(id, Avatar.GIRL, Animal.FOX))
        assertNull(progress.observeWornMedal(id, Avatar.GIRL).first())
        // The difficulty step belongs to the profile, and all avatars' stars still count.
        assertEquals(4, progress.step(id, Animal.FOX))
        assertEquals(MEDAL_STARS + 1, progress.totalStars(id))

        profiles.setAvatar(id, Avatar.CAT)
        assertEquals(MEDAL_STARS, progress.stars(id, Avatar.CAT, Animal.FOX))
        assertEquals(Animal.FOX, progress.observeWornMedal(id, Avatar.CAT).first())
    }

    @Test
    fun `counts the stars and medals of each avatar over all animals`() = runTest {
        val id = profiles.create("Lina", 6, Avatar.CAT, Language.DE)
        assertEquals(emptyMap(), progress.observeAvatarProgress(id).first())
        repeat(MEDAL_STARS) { progress.addStar(id, Avatar.CAT, Animal.FOX) }
        repeat(2) { progress.addStar(id, Avatar.CAT, Animal.OWL) }
        progress.addStar(id, Avatar.BOY, Animal.BEE)
        val other = profiles.create("Ole", 5, Avatar.FOX, Language.DE)
        progress.addStar(other, Avatar.FOX, Animal.BEE)

        assertEquals(
            mapOf(Avatar.CAT to AvatarProgress(MEDAL_STARS + 2, 1), Avatar.BOY to AvatarProgress(1, 0)),
            progress.observeAvatarProgress(id).first(),
        )
    }

    @Test
    fun `applyRoundResult names the stand the second star opens, also across avatars`() = runTest {
        val id = profiles.create("Mia", 6, Avatar.GIRL, Language.DE)
        val game = object : MiniGameDefinition {
            override val animal = Animal.CHAMELEON
            override val kind = MiniGameKind.QUIZ
            override val maxStep = 10
            override fun startStepForAge(age: Int) = 3
        }
        val perfect = RoundResult(completed = true, mistakes = 0, total = 10)
        assertNull(applyRoundResult(progress, id, Avatar.GIRL, 6, game, perfect).standOpened)
        assertEquals(Animal.FOX, applyRoundResult(progress, id, Avatar.CAT, 6, game, perfect).standOpened)
        profiles.setChallengeMode(id, false)
        applyRoundResult(progress, id, Avatar.CAT, 6, game, perfect)
        assertNull(applyRoundResult(progress, id, Avatar.CAT, 6, game, perfect).standOpened)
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

    /** A clock the test moves by hand. */
    private class MutableClock(var instant: Instant) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId?): Clock = this

        override fun instant(): Instant = instant
    }
}
