package io.github.benjaminchrist84.animalpark.core.sound

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * Plays one mallet tone (web `sound.note(frequency, duration)`), e.g. the frog's tunes and the penguin's steps. Never
 * blocks the caller; silent while muted.
 */
fun interface NotePlayer {
    /** Plays [frequency] Hz, fading out over [duration] seconds. */
    fun note(frequency: Double, duration: Double)
}

/**
 * [NotePlayer] with one static [AudioTrack] per tone, so quick taps may overlap like on the web. The PCM of each
 * frequency and duration is generated once.
 */
internal class AndroidNotePlayer(private val sound: SoundEffects) : NotePlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val pcm = ConcurrentHashMap<Pair<Double, Double>, ShortArray>()

    override fun note(frequency: Double, duration: Double) {
        if (sound.muted.value) return
        scope.launch {
            val samples = pcm.getOrPut(frequency to duration) { MalletSynth.render(frequency, duration) }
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
    }
}
