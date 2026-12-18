package io.github.benjaminchrist84.animalpark.core.domain

import io.github.benjaminchrist84.animalpark.core.model.Avatar
import kotlin.test.Test
import kotlin.test.assertEquals

class AvatarSwitchTest {
    @Test
    fun `counts the stars over all animals and a medal for every animal at the medal stars`() {
        assertEquals(AvatarProgress(MEDAL_STARS + 2, 1), AvatarProgress.of(listOf(MEDAL_STARS, 2)))
        assertEquals(AvatarProgress(2 * MEDAL_STARS + 1, 2), AvatarProgress.of(listOf(MEDAL_STARS + 1, MEDAL_STARS)))
        assertEquals(AvatarProgress.NONE, AvatarProgress.of(emptyList()))
    }

    private fun progress(vararg stars: Pair<Avatar, Int>): (Avatar) -> AvatarProgress {
        val map = stars.toMap()
        return { AvatarProgress(map[it] ?: 0, 0) }
    }

    @Test
    fun `choosing the current avatar just closes the chooser`() {
        assertEquals(AvatarSwitch.Stay, AvatarSwitch.of(Avatar.CAT, Avatar.CAT, progress(Avatar.CAT to 3)))
    }

    @Test
    fun `an avatar with stars switches at once`() {
        assertEquals(
            AvatarSwitch.WelcomeBack(Avatar.FOX, 4),
            AvatarSwitch.of(Avatar.CAT, Avatar.FOX, progress(Avatar.FOX to 4)),
        )
    }

    @Test
    fun `an avatar at 0 stars asks first and says whether the old one keeps its stars`() {
        assertEquals(
            AvatarSwitch.Confirm(Avatar.GIRL, Avatar.CAT, oldKeepsStars = true),
            AvatarSwitch.of(Avatar.CAT, Avatar.GIRL, progress(Avatar.CAT to 1)),
        )
        assertEquals(
            AvatarSwitch.Confirm(Avatar.GIRL, Avatar.CAT, oldKeepsStars = false),
            AvatarSwitch.of(Avatar.CAT, Avatar.GIRL, progress()),
        )
    }
}
