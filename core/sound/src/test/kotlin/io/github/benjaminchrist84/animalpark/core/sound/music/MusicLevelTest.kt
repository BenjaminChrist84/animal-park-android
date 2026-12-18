package io.github.benjaminchrist84.animalpark.core.sound.music

import io.github.benjaminchrist84.animalpark.core.sound.music.MusicLevel.DUCKED
import io.github.benjaminchrist84.animalpark.core.sound.music.MusicLevel.MENU
import io.github.benjaminchrist84.animalpark.core.sound.music.MusicLevel.fadeConstant
import io.github.benjaminchrist84.animalpark.core.sound.music.MusicLevel.resumeBar
import io.github.benjaminchrist84.animalpark.core.sound.music.MusicLevel.target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Ported from the web's `music/level.test.js`. */
class MusicLevelTest {
    private val playing = MusicState(muted = false, active = true, visible = true, speaking = false)

    @Test
    fun `plays at full background level on the island`() {
        assertEquals(1.0, target(playing))
    }

    @Test
    fun `stays silent when muted, off the island, in the background and without audio focus`() {
        assertEquals(0.0, target(playing.copy(muted = true)))
        assertEquals(0.0, target(playing.copy(active = false)))
        assertEquals(0.0, target(playing.copy(visible = false)))
        assertEquals(0.0, target(playing.copy(focused = false)))
    }

    @Test
    fun `plays more softly on the start screens`() {
        assertEquals(MENU, target(playing.copy(menu = true)))
        assertTrue(MENU < 1)
        assertTrue(MENU > DUCKED)
        assertEquals(DUCKED, target(playing.copy(menu = true, speaking = true)))
        assertEquals(0.0, target(playing.copy(menu = true, muted = true)))
    }

    @Test
    fun `gets quieter while the voice speaks`() {
        assertEquals(DUCKED, target(playing.copy(speaking = true)))
        assertEquals(0.0, target(playing.copy(speaking = true, muted = true)))
    }

    @Test
    fun `mutes almost at once`() {
        assertTrue(fadeConstant(1.0, 0.0, muted = true) < 0.1)
    }

    @Test
    fun `fades in slowly, ducks quickly and fades out gently`() {
        assertTrue(fadeConstant(0.0, 1.0) > fadeConstant(DUCKED, 1.0))
        assertTrue(fadeConstant(1.0, DUCKED) < fadeConstant(1.0, 0.0))
        assertTrue(fadeConstant(1.0, 0.0) > 0.2)
    }

    @Test
    fun `continues at the next 4-bar phrase`() {
        assertEquals(0, resumeBar(0))
        assertEquals(4, resumeBar(1))
        assertEquals(4, resumeBar(4))
        assertEquals(32, resumeBar(30))
    }
}
