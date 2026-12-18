package io.github.benjaminchrist84.animalpark.core.domain

import io.github.benjaminchrist84.animalpark.core.model.Avatar

/** What one avatar of a profile has collected over all animals (web `store.getAvatarProgress`). */
data class AvatarProgress(val stars: Int, val medals: Int) {
    companion object {
        val NONE = AvatarProgress(0, 0)

        /** Sums the stars per animal; every animal with at least [MEDAL_STARS] stars counts as a medal. */
        fun of(starsPerAnimal: Iterable<Int>): AvatarProgress {
            var stars = 0
            var medals = 0
            for (count in starsPerAnimal) {
                stars += count
                if (hasMedal(count)) medals += 1
            }
            return AvatarProgress(stars, medals)
        }
    }
}

/**
 * What choosing an avatar in the avatar chooser does (ADR 0002, web `showAvatarChooser`): stars and medals stay with
 * each avatar, while the open stands and the difficulty steps stay with the profile.
 */
sealed interface AvatarSwitch {
    /** The current avatar was chosen: the chooser just closes. */
    data object Stay : AvatarSwitch

    /** The chosen avatar has [stars] already: it switches at once and says the stars are still there. */
    data class WelcomeBack(val avatar: Avatar, val stars: Int) : AvatarSwitch

    /**
     * The chosen avatar starts at 0 stars: the child is asked first. [oldKeepsStars] tells whether the current
     * avatar has stars that it keeps (then the question says so).
     */
    data class Confirm(val avatar: Avatar, val current: Avatar, val oldKeepsStars: Boolean) : AvatarSwitch

    companion object {
        /** [progressOf] gives what an avatar of the profile has collected. */
        fun of(current: Avatar, chosen: Avatar, progressOf: (Avatar) -> AvatarProgress): AvatarSwitch {
            if (chosen == current) return Stay
            val stars = progressOf(chosen).stars
            if (stars > 0) return WelcomeBack(chosen, stars)
            return Confirm(chosen, current, oldKeepsStars = progressOf(current).stars > 0)
        }
    }
}
