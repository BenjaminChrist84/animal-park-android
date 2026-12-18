package io.github.benjaminchrist84.animalpark.core.domain

import io.github.benjaminchrist84.animalpark.core.model.Animal

/**
 * Challenge mode (GLOSSARY.md): which stands are open, ported from the web's `src/progress/stands.js`.
 *
 * At first only the first [FIRST_OPEN] stands of [order] are open; every [STARS_PER_STAND] stars open the next one.
 * The stars of all the profile's avatars count together (ADR 0002, addendum). Nothing about opening is stored: it is
 * computed from the stars every time, so a stand never closes again.
 */
object Stands {
    /** The easy games first. */
    val order: List<Animal> = listOf(
        Animal.CHAMELEON,
        Animal.BEE,
        Animal.FOX,
        Animal.OWL,
        Animal.ELEPHANT,
        Animal.FROG,
        Animal.OCTOPUS,
        Animal.DOG,
        Animal.SQUIRREL,
        Animal.BEAR,
        Animal.RABBIT,
        Animal.PENGUIN,
        Animal.BEAVER,
        Animal.ROOSTER,
        Animal.PARROT,
    )

    const val FIRST_OPEN = 2
    const val STARS_PER_STAND = 2

    private fun starsOrZero(stars: Int) = stars.coerceAtLeast(0)

    /** How many stands [totalStars] open in challenge mode. */
    fun openCount(totalStars: Int): Int = minOf(order.size, FIRST_OPEN + starsOrZero(totalStars) / STARS_PER_STAND)

    /** How many stars in all it takes to open [animal]'s stand (0 for the first two). */
    fun starsToOpen(animal: Animal): Int {
        val index = order.indexOf(animal)
        if (index < 0) return 0
        return maxOf(0, index - FIRST_OPEN + 1) * STARS_PER_STAND
    }

    /** With challenge mode off every stand is open. Animals not in the order are always open. */
    fun isOpen(animal: Animal, progress: StandProgress): Boolean =
        !progress.challengeMode || starsOrZero(progress.totalStars) >= starsToOpen(animal)

    /** All open stands, in [order]. */
    fun open(progress: StandProgress): Set<Animal> = order.filterTo(LinkedHashSet()) { isOpen(it, progress) }

    /** How many stars are still missing until [animal]'s stand opens (0 once open). */
    fun starsMissing(animal: Animal, progress: StandProgress): Int {
        if (!progress.challengeMode) return 0
        return maxOf(0, starsToOpen(animal) - starsOrZero(progress.totalStars))
    }

    /** The next stand to open and the stars still missing for it, or `null` when every stand is open (or the mode is off). */
    fun next(progress: StandProgress): NextStand? {
        if (!progress.challengeMode) return null
        val animal = order.getOrNull(openCount(progress.totalStars)) ?: return null
        return NextStand(animal, starsMissing(animal, progress))
    }

    /**
     * The stand that a star just opened, when the total went from [before] to [after] stars, or `null`. With several
     * new stars only the last stand opened is named.
     */
    fun openedBy(before: Int, after: Int): Animal? {
        val from = openCount(before)
        val to = openCount(after)
        return if (to > from) order[to - 1] else null
    }
}

/** What decides which stands are open: whether challenge mode is on and the stars of all the profile's avatars. */
data class StandProgress(val challengeMode: Boolean, val totalStars: Int)

/** The next stand that opens and the stars still missing for it. */
data class NextStand(val animal: Animal, val stars: Int)
