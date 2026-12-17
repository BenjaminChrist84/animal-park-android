package io.github.benjaminchrist84.animalpark.core.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.benjaminchrist84.animalpark.core.database.entity.DifficultyStepEntity
import io.github.benjaminchrist84.animalpark.core.database.entity.ProfileEntity
import io.github.benjaminchrist84.animalpark.core.database.entity.WornMedalEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ProgressDaoTest {
    private lateinit var db: AnimalParkDatabase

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
    fun addStarCountsUpFromZero() = runTest {
        val id = newProfile()
        val dao = db.progressDao()
        assertNull(dao.stars(id, "girl", "fox"))
        assertEquals(1, dao.addStar(id, "girl", "fox"))
        assertEquals(2, dao.addStar(id, "girl", "fox"))
        assertEquals(1, dao.addStar(id, "cat", "fox"))
        assertEquals(2, dao.observeStars(id, "girl").first().single().stars)
    }

    @Test
    fun deletingAProfileCascades() = runTest {
        val id = newProfile()
        val dao = db.progressDao()
        dao.upsertStep(DifficultyStepEntity(id, "fox", 4))
        dao.addStar(id, "girl", "fox")
        dao.upsertWornMedal(WornMedalEntity(id, "girl", "fox"))

        db.profileDao().delete(id)

        assertNull(dao.step(id, "fox"))
        assertNull(dao.stars(id, "girl", "fox"))
        assertNull(dao.observeWornMedal(id, "girl").first())
        assertTrue(db.profileDao().observeAll().first().isEmpty())
    }

    @Test
    fun stepAndWornMedalAreReplaced() = runTest {
        val id = newProfile()
        val dao = db.progressDao()
        dao.upsertStep(DifficultyStepEntity(id, "fox", 4))
        dao.upsertStep(DifficultyStepEntity(id, "fox", 5))
        assertEquals(5, dao.step(id, "fox"))
        dao.upsertWornMedal(WornMedalEntity(id, "girl", "fox"))
        dao.upsertWornMedal(WornMedalEntity(id, "girl", "owl"))
        assertEquals("owl", dao.observeWornMedal(id, "girl").first())
    }
}
