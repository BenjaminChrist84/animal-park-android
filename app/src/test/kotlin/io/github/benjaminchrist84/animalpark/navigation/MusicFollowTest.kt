package io.github.benjaminchrist84.animalpark.navigation

import androidx.navigation3.runtime.NavKey
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.sound.Music
import kotlin.test.Test
import kotlin.test.assertEquals

class MusicFollowTest {
    private class RecordingMusic : Music {
        var last: Pair<Boolean, Boolean>? = null

        override fun setActive(active: Boolean, menu: Boolean) {
            last = active to menu
        }
    }

    private fun musicOn(screen: NavKey?) = RecordingMusic().apply { follow(screen) }.last

    @Test
    fun `plays on the island, softly on the start screens, not in a mini-game or on the title`() {
        assertEquals(true to false, musicOn(Island))
        assertEquals(true to false, musicOn(MedalCollection))
        assertEquals(true to true, musicOn(ProfileList))
        assertEquals(true to true, musicOn(ProfileForm))
        assertEquals(true to true, musicOn(ParentArea))
        // Like the web (`menu: !activeProfile`): from the island the island music goes on, from the profile list the soft one.
        assertEquals(true to false, musicOn(AvatarChooser(fromIsland = true)))
        assertEquals(true to true, musicOn(AvatarChooser(fromIsland = false)))
        assertEquals(false to false, musicOn(Title))
        assertEquals(false to false, musicOn(MiniGame(Animal.FOX.id)))
        assertEquals(false to false, musicOn(null))
    }
}
