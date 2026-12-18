package io.github.benjaminchrist84.animalpark.core.domain

import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.Avatar
import io.github.benjaminchrist84.animalpark.core.model.RoundResult
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProgressTest {
    private class FakeStore : ProgressStore {
        val steps = mutableMapOf<Pair<Long, Animal>, Int>()
        val stars = mutableMapOf<Triple<Long, Avatar, Animal>, Int>()
        val worn = mutableMapOf<Pair<Long, Avatar>, Animal>()

        override suspend fun step(profileId: Long, animal: Animal) = steps[profileId to animal]
        override suspend fun setStep(profileId: Long, animal: Animal, step: Int) {
            steps[profileId to animal] = step
        }
        override suspend fun stars(profileId: Long, avatar: Avatar, animal: Animal) = stars[Triple(profileId, avatar, animal)] ?: 0
        override suspend fun addStar(profileId: Long, avatar: Avatar, animal: Animal): Int {
            val key = Triple(profileId, avatar, animal)
            val count = (stars[key] ?: 0) + 1
            stars[key] = count
            return count
        }
        override suspend fun wearMedal(profileId: Long, avatar: Avatar, animal: Animal) {
            worn[profileId to avatar] = animal
        }
        val played = mutableListOf<Pair<Long, Animal>>()
        override suspend fun markPlayed(profileId: Long, animal: Animal) {
            played += profileId to animal
        }
        var challengeMode = true
        override suspend fun totalStars(profileId: Long) = stars.filterKeys { it.first == profileId }.values.sum()
        override suspend fun isChallengeMode(profileId: Long) = challengeMode
    }

    /** A store without the optional challenge-mode functions, like the mini-games' test doubles. */
    private class PlainStore : ProgressStore {
        override suspend fun step(profileId: Long, animal: Animal): Int? = null
        override suspend fun setStep(profileId: Long, animal: Animal, step: Int) = Unit
        override suspend fun stars(profileId: Long, avatar: Avatar, animal: Animal) = 1
        override suspend fun addStar(profileId: Long, avatar: Avatar, animal: Animal) = 2
        override suspend fun wearMedal(profileId: Long, avatar: Avatar, animal: Animal) = Unit
    }

    private val game = object : MiniGameDefinition {
        override val animal = Animal.FOX
        override val kind = MiniGameKind.QUIZ
        override val maxStep = 10
        override fun startStepForAge(age: Int) = if (age >= 7) 5 else 1
    }

    private val perfect = RoundResult(completed = true, mistakes = 0, total = 10)
    private val failed = RoundResult(completed = false, mistakes = 4, total = 10)

    @Test
    fun `encouragement by mistakes`() {
        assertEquals(Encouragement.PERFECT, encouragementFor(0, 10))
        assertEquals(Encouragement.ALMOST, encouragementFor(1, 10))
        assertEquals(Encouragement.GOOD, encouragementFor(3, 10))
        assertEquals(Encouragement.KEEP_GOING, encouragementFor(4, 10))
        assertEquals(Encouragement.KEEP_GOING, encouragementFor(2, 5))
        assertEquals(Encouragement.GOOD, encouragementFor(4, 15))
        assertEquals(Encouragement.KEEP_GOING, encouragementFor(5, 15))
    }

    @Test
    fun `step change rules`() {
        assertEquals(4, nextStep(3, perfect, 1, 10))
        assertEquals(2, nextStep(3, failed, 1, 10))
        assertEquals(3, nextStep(3, failed.copy(keepStep = true), 1, 10))
        assertEquals(5, nextStep(3, failed.copy(keepStep = true, stepChange = 2), 1, 10))
        assertEquals(1, nextStep(1, failed, 1, 10))
        assertEquals(10, nextStep(10, perfect, 1, 10))
    }

    @Test
    fun `medal only at the step from 4 to 5 stars`() {
        assertTrue(isMedalEarned(4, 5))
        assertFalse(isMedalEarned(5, 6))
        assertFalse(isMedalEarned(4, 4))
        assertTrue(hasMedal(5))
        assertTrue(hasMedal(7))
        assertFalse(hasMedal(4))
    }

    @Test
    fun `remembers that a round with the animal ended, also a failed one`() = runTest {
        val store = FakeStore()
        applyRoundResult(store, 1, Avatar.GIRL, age = 7, game = game, result = failed)
        assertEquals(listOf(1L to Animal.FOX), store.played)
    }

    @Test
    fun `a store without last played still works`() = runTest {
        val store = object : ProgressStore {
            override suspend fun step(profileId: Long, animal: Animal): Int? = null
            override suspend fun setStep(profileId: Long, animal: Animal, step: Int) = Unit
            override suspend fun stars(profileId: Long, avatar: Avatar, animal: Animal) = 0
            override suspend fun addStar(profileId: Long, avatar: Avatar, animal: Animal) = 1
            override suspend fun wearMedal(profileId: Long, avatar: Avatar, animal: Animal) = Unit
        }
        assertEquals(6, applyRoundResult(store, 1, Avatar.GIRL, age = 7, game = game, result = perfect).step)
    }

    @Test
    fun `missing step starts at the start step for the age`() = runTest {
        val store = FakeStore()
        val outcome = applyRoundResult(store, 1, Avatar.GIRL, age = 7, game = game, result = perfect)
        assertEquals(5, outcome.previousStep)
        assertEquals(6, outcome.step)
        assertEquals(6, store.steps[1L to Animal.FOX])
    }

    @Test
    fun `a completed round earns a star, a failed one does not`() = runTest {
        val store = FakeStore()
        val won = applyRoundResult(store, 1, Avatar.GIRL, 6, game, perfect)
        assertTrue(won.starEarned)
        assertEquals(1, won.stars)
        assertEquals(Reward.STAR, won.reward)
        val lost = applyRoundResult(store, 1, Avatar.GIRL, 6, game, failed)
        assertFalse(lost.starEarned)
        assertEquals(1, lost.stars)
        assertEquals(Reward.NONE, lost.reward)
        assertEquals(Encouragement.KEEP_GOING, lost.encouragement)
    }

    @Test
    fun `the explicit star overrides completed`() = runTest {
        val store = FakeStore()
        val outcome = applyRoundResult(store, 1, Avatar.GIRL, 6, game, failed.copy(star = true))
        assertTrue(outcome.starEarned)
        assertEquals(1, outcome.stars)
        assertEquals(1, outcome.step)
    }

    @Test
    fun `the fifth star earns the medal and wears it, the sixth does not`() = runTest {
        val store = FakeStore()
        repeat(4) { applyRoundResult(store, 1, Avatar.CAT, 6, game, perfect) }
        assertNull(store.worn[1L to Avatar.CAT])
        val fifth = applyRoundResult(store, 1, Avatar.CAT, 6, game, perfect)
        assertTrue(fifth.medalEarned)
        assertEquals(Reward.MEDAL, fifth.reward)
        assertEquals(Animal.FOX, store.worn[1L to Avatar.CAT])
        val sixth = applyRoundResult(store, 1, Avatar.CAT, 6, game, perfect)
        assertFalse(sixth.medalEarned)
        assertEquals(Reward.STAR, sixth.reward)
    }

    @Test
    fun `stars belong to the avatar, the step to the profile`() = runTest {
        val store = FakeStore()
        applyRoundResult(store, 1, Avatar.GIRL, 6, game, perfect)
        val other = applyRoundResult(store, 1, Avatar.FOX, 6, game, perfect)
        assertEquals(0, other.starsBefore)
        assertEquals(2, other.previousStep)
        assertEquals(3, other.step)
    }

    @Test
    fun `step is clamped to the game range`() = runTest {
        val store = FakeStore()
        store.setStep(1, Animal.FOX, 10)
        assertEquals(10, applyRoundResult(store, 1, Avatar.GIRL, 6, game, perfect).step)
        store.setStep(1, Animal.FOX, 1)
        assertEquals(1, applyRoundResult(store, 1, Avatar.GIRL, 6, game, failed).step)
    }

    // --- Challenge mode (web progress.test.js, "applyRoundResult in challenge mode") ---------------------------

    @Test
    fun `names the stand that the second star opens`() = runTest {
        val store = FakeStore()
        assertNull(applyRoundResult(store, 1, Avatar.GIRL, 6, game, perfect).standOpened)
        assertEquals(Animal.FOX, applyRoundResult(store, 1, Avatar.GIRL, 6, game, perfect).standOpened)
        assertNull(applyRoundResult(store, 1, Avatar.GIRL, 6, game, failed).standOpened)
        assertNull(applyRoundResult(store, 1, Avatar.GIRL, 6, game, perfect).standOpened)
        assertEquals(Animal.OWL, applyRoundResult(store, 1, Avatar.GIRL, 6, game, perfect).standOpened)
    }

    @Test
    fun `counts the stars of all avatars for opening stands`() = runTest {
        val store = FakeStore()
        applyRoundResult(store, 1, Avatar.GIRL, 6, game, perfect)
        assertEquals(Animal.FOX, applyRoundResult(store, 1, Avatar.CAT, 6, game, perfect).standOpened)
    }

    @Test
    fun `opens nothing new when challenge mode is off`() = runTest {
        val store = FakeStore().apply { challengeMode = false }
        applyRoundResult(store, 1, Avatar.GIRL, 6, game, perfect)
        assertNull(applyRoundResult(store, 1, Avatar.GIRL, 6, game, perfect).standOpened)
    }

    @Test
    fun `opens nothing with a store that does not know challenge mode`() = runTest {
        assertNull(applyRoundResult(PlainStore(), 1, Avatar.GIRL, 6, game, perfect).standOpened)
    }
}
