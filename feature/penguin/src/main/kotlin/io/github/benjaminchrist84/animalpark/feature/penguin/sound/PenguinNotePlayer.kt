package io.github.benjaminchrist84.animalpark.feature.penguin.sound

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import io.github.benjaminchrist84.animalpark.core.sound.SoundEffects
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/** Plays a note of the penguin's steps (web `sound.note`). Never blocks the caller; silent while muted. */
fun interface PenguinNotePlayer {
    fun note(frequency: Double)
}

/**
 * [PenguinNotePlayer] with one static [AudioTrack] per tone, so quick taps may overlap like on the web. The PCM of each
 * frequency is generated once.
 */
internal class AndroidPenguinNotePlayer(private val sound: SoundEffects) : PenguinNotePlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val pcm = ConcurrentHashMap<Double, ShortArray>()

    override fun note(frequency: Double) {
        if (sound.muted.value) return
        scope.launch {
            val samples = pcm.getOrPut(frequency) { MalletSynth.render(frequency, NOTE_S) }
            val track = runCatching { play(samples) }.getOrNull() ?: return@launch
            delay(samples.size * 1000L / MalletSynth.SAMPLE_RATE + RELEASE_GRACE_MS)
            track.release()
        }
    }

    private fun play(samples: ShortArray): AudioTrack {
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(MalletSynth.SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(samples.size * 2)
            .build()
        track.write(samples, 0, samples.size)
        track.play()
        return track
    }

    private companion object {
        const val RELEASE_GRACE_MS = 200L

        /** Web `sound.note(frequency, 0.25)`. */
        const val NOTE_S = 0.25
    }
}
