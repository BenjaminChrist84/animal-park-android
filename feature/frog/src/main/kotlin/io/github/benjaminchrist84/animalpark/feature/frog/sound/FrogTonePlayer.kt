package io.github.benjaminchrist84.animalpark.feature.frog.sound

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

/** Plays a tone of the frog's tune game (web `sound.note`). Never blocks the caller; silent while muted. */
fun interface FrogTonePlayer {
    fun note(frequency: Double)
}

/**
 * [FrogTonePlayer] with one static [AudioTrack] per tone, so quick taps may overlap like on the web. The PCM of each
 * frequency is generated once.
 */
internal class AndroidFrogTonePlayer(private val sound: SoundEffects) : FrogTonePlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val pcm = ConcurrentHashMap<Double, ShortArray>()

    override fun note(frequency: Double) {
        if (sound.muted.value) return
        scope.launch {
            val samples = pcm.getOrPut(frequency) { MalletSynth.render(frequency) }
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
