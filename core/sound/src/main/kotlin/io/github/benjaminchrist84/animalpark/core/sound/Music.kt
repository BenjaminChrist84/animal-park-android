package io.github.benjaminchrist84.animalpark.core.sound

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * The background music (web `music/music.js`): plays on the island and, more softly, on the start screens; fades out
 * during a mini-game and while the app is in the background; gets quieter while the read-aloud voice speaks. It
 * shares the mute switch of [SoundEffects]. Generated in code like the sound effects (docs/spec/music.md).
 */
interface Music {
    /**
     * True while the child is on the island or on the start screens, false in a mini-game and on the title screen.
     * [menu] marks the start screens (choosing or creating a profile), where the music plays more softly.
     */
    fun setActive(active: Boolean, menu: Boolean = false)
}

/**
 * The app's [Music]. [isSpeaking] tells whether the read-aloud voice speaks (`Speech.isSpeaking`); [isNight] switches
 * to the night arrangement (`:app` passes the island's `IslandDaylight.isNight`). Both are asked on the audio thread
 * about 30 times a second.
 */
fun createMusic(context: Context, sound: SoundEffects, isSpeaking: () -> Boolean, isNight: () -> Boolean = { false }): Music =
    AndroidMusic(context.applicationContext, sound, isSpeaking, isNight, CoroutineScope(SupervisorJob() + Dispatchers.Default))
