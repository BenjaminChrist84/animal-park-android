package io.github.benjaminchrist84.animalpark.core.domain

import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.Avatar
import io.github.benjaminchrist84.animalpark.core.model.RoundResult

/** Stars with one animal that earn its medal. */
const val MEDAL_STARS = 5

fun hasMedal(stars: Int): Boolean = stars >= MEDAL_STARS

/**
 * Storage of progress (ADR 0002): the difficulty step per profile and animal,
 * stars per profile, avatar and animal, and the worn medal per profile and avatar.
 */
interface ProgressStore {
    /** The stored step, or `null` when none is stored yet. */
    suspend fun step(profileId: Long, animal: Animal): Int?

    suspend fun setStep(profileId: Long, animal: Animal, step: Int)

    suspend fun stars(profileId: Long, avatar: Avatar, animal: Animal): Int

    /** Adds one star and returns the new count. */
    suspend fun addStar(profileId: Long, avatar: Avatar, animal: Animal): Int

    suspend fun wearMedal(profileId: Long, avatar: Avatar, animal: Animal)

    /**
     * Remembers that a round with [animal] just ended, for the parent area's "last played". Optional, as on the
     * web (`store.markPlayed?.()`): test doubles may leave it out; the app's repository stores it.
     */
    suspend fun markPlayed(profileId: Long, animal: Animal) = Unit
}

/** The encouragement message picked by the number of mistakes. */
enum class Encouragement { PERFECT, ALMOST, GOOD, KEEP_GOING }

/** The sound that celebrates the outcome of a round. */
enum class Reward { NONE, STAR, MEDAL }

/** What applying a finished round changed. */
data class RoundOutcome(
    val previousStep: Int,
    val step: Int,
    val starsBefore: Int,
    val stars: Int,
    val starEarned: Boolean,
    val medalEarned: Boolean,
    val encouragement: Encouragement,
) {
    val reward: Reward
        get() = when {
            medalEarned -> Reward.MEDAL
            starEarned -> Reward.STAR
            else -> Reward.NONE
        }
}

/** 0 mistakes: perfect; 1: almost; at most 30 % of the tasks: good; else keep going. */
fun encouragementFor(mistakes: Int, total: Int): Encouragement = when {
    mistakes == 0 -> Encouragement.PERFECT
    mistakes == 1 -> Encouragement.ALMOST
    mistakes * 10 <= total * 3 -> Encouragement.GOOD
    else -> Encouragement.KEEP_GOING
}

/** The step after a round: the explicit change, else 0 when kept, else +1 completed / −1 failed; clamped. */
fun nextStep(previousStep: Int, result: RoundResult, minStep: Int, maxStep: Int): Int {
    val change = result.stepChange ?: when {
        result.keepStep -> 0
        result.completed -> 1
        else -> -1
    }
    return (previousStep + change).coerceIn(minStep, maxStep)
}

/** A medal is earned only at the moment the stars go from `MEDAL_STARS - 1` to `MEDAL_STARS`. */
fun isMedalEarned(starsBefore: Int, stars: Int): Boolean = starsBefore == MEDAL_STARS - 1 && stars == MEDAL_STARS

/**
 * Applies a finished round to the stored progress (core-rules.md, "Applying a finished round"):
 * stores the new step, adds a star when earned, wears a newly earned medal and remembers when the animal was played.
 */
suspend fun applyRoundResult(
    store: ProgressStore,
    profileId: Long,
    avatar: Avatar,
    age: Int,
    game: MiniGameDefinition,
    result: RoundResult,
): RoundOutcome {
    val animal = game.animal
    val previousStep = store.step(profileId, animal) ?: game.startStepForAge(age)
    val starsBefore = store.stars(profileId, avatar, animal)
    val starEarned = result.star ?: result.completed
    val stars = if (starEarned) store.addStar(profileId, avatar, animal) else starsBefore
    val step = nextStep(previousStep, result, game.minStep, game.maxStep)
    store.setStep(profileId, animal, step)
    store.markPlayed(profileId, animal)
    val medalEarned = isMedalEarned(starsBefore, stars)
    if (medalEarned) store.wearMedal(profileId, avatar, animal)
    return RoundOutcome(
        previousStep = previousStep,
        step = step,
        starsBefore = starsBefore,
        stars = stars,
        starEarned = starEarned,
        medalEarned = medalEarned,
        encouragement = encouragementFor(result.mistakes, result.total),
    )
}
