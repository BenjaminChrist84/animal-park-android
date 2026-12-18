package io.github.benjaminchrist84.animalpark.feature.island

import io.github.benjaminchrist84.animalpark.core.model.Animal

/**
 * Which stands the island should open with a celebration (challenge mode, like the web's `startGame`/`onDone`): the
 * stands open now that the island has not shown open yet. Entering the island with a profile shows its open stands at
 * once, without a celebration, and so does switching challenge mode off; stands that close again (the mode switched
 * back on) are forgotten, so they are celebrated when a star opens them.
 */
internal class StandCelebrations {
    private var profileId: Long? = null
    private var shown: Set<Animal> = emptySet()

    /** The stands to celebrate for [profileId] with [open] stands now. */
    fun pending(profileId: Long, challengeMode: Boolean, open: Set<Animal>): Set<Animal> {
        if (profileId != this.profileId || !challengeMode) {
            this.profileId = profileId
            shown = open
            return emptySet()
        }
        shown = shown intersect open
        return open - shown
    }

    /** The island has started to open [stands]. */
    fun celebrated(stands: Set<Animal>) {
        shown = shown + stands
    }
}
