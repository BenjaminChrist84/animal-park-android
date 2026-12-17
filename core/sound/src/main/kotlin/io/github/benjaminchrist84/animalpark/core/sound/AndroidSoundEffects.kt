package io.github.benjaminchrist84.animalpark.core.sound

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/** [SoundEffects] with [AudioTrack] in static mode; the PCM of each effect is generated once. */
internal class AndroidSoundEffects(
    private val dataStore: DataStore<Preferences>,
    private val scope: CoroutineScope,
) : SoundEffects {
    private val pcm = ConcurrentHashMap<SoundEffect, ShortArray>()
    private var current: AudioTrack? = null

    override val muted: StateFlow<Boolean> = dataStore.data
        .map { it[MUTED_KEY] ?: false }
        .stateIn(scope, SharingStarted.Eagerly, false)

    override fun setMuted(muted: Boolean) {
        scope.launch { dataStore.edit { it[MUTED_KEY] = muted } }
    }

    override fun play(effect: SoundEffect) {
        if (muted.value) return
        scope.launch {
            val samples = pcm.getOrPut(effect) { ToneSynth.render(ToneSynth.melody(effect)) }
            val track = playSamples(samples)
            delay(samples.size * 1000L / ToneSynth.SAMPLE_RATE + RELEASE_GRACE_MS)
            releaseIfCurrent(track)
        }
    }

    @Synchronized
    private fun releaseIfCurrent(track: AudioTrack) {
        if (current === track) {
            track.release()
            current = null
        }
    }

    /** Plays [samples], cutting off the effect that is still playing. */
    @Synchronized
    private fun playSamples(samples: ShortArray): AudioTrack {
        current?.release()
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
                    .setSampleRate(ToneSynth.SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(samples.size * 2)
            .build()
        track.write(samples, 0, samples.size)
        track.play()
        current = track
        return track
    }

    private companion object {
        val MUTED_KEY = booleanPreferencesKey("muted")
        const val RELEASE_GRACE_MS = 200L
    }
}
