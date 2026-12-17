package io.github.benjaminchrist84.animalpark.feature.rabbit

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
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/** The rabbit's own sounds: short square-wave blips, like an old game console (web: sound.js). */
enum class Blip(val volume: Double, vararg val notes: Note) {
    JUMP(0.05, Note(392.0, 0.0, 0.05), Note(523.0, 0.03, 0.05), Note(698.0, 0.06, 0.07)),
    CARROT(0.05, Note(988.0, 0.0, 0.06), Note(1319.0, 0.05, 0.12)),
    CHECKPOINT(0.05, Note(523.0, 0.0, 0.08), Note(659.0, 0.07, 0.08), Note(784.0, 0.14, 0.08), Note(1047.0, 0.21, 0.18)),
    OUCH(0.06, Note(440.0, 0.0, 0.08), Note(330.0, 0.07, 0.08), Note(220.0, 0.14, 0.18)),
    GOAL(
        0.06,
        Note(523.0, 0.0, 0.1),
        Note(659.0, 0.1, 0.1),
        Note(784.0, 0.2, 0.1),
        Note(1047.0, 0.3, 0.12),
        Note(784.0, 0.42, 0.08),
        Note(1047.0, 0.5, 0.35),
    ),
}

/** A note: [frequency] in Hz, [start] and [duration] in seconds. */
data class Note(val frequency: Double, val start: Double, val duration: Double)

/** Plays the rabbit's [Blip]s. */
interface RabbitSounds {
    fun play(blip: Blip)
}

/** Square waves with the web's envelope: each note starts at the blip's volume and fades exponentially to 0.001. */
object BlipSynth {
    const val SAMPLE_RATE = 44_100

    fun render(blip: Blip, sampleRate: Int = SAMPLE_RATE): ShortArray {
        val length = blip.notes.maxOf { it.start + it.duration }
        val mix = DoubleArray((length * sampleRate).toInt() + 1)
        for (note in blip.notes) {
            val from = (note.start * sampleRate).toInt()
            val count = (note.duration * sampleRate).toInt()
            for (i in 0 until count) {
                val t = i.toDouble() / sampleRate
                val gain = blip.volume * (0.001 / blip.volume).pow(t / note.duration)
                val square = if (sin(2 * PI * note.frequency * t) >= 0) 1.0 else -1.0
                mix[from + i] += square * gain
            }
        }
        return ShortArray(mix.size) { (mix[it].coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort() }
    }
}

/** [RabbitSounds] with one static [AudioTrack] per blip played; follows the app's mute switch. */
internal class AndroidRabbitSounds(private val effects: SoundEffects) : RabbitSounds {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val pcm = ConcurrentHashMap<Blip, ShortArray>()

    override fun play(blip: Blip) {
        if (effects.muted.value) return
        scope.launch {
            val samples = pcm.getOrPut(blip) { BlipSynth.render(blip) }
            val track = runCatching { start(samples) }.getOrNull() ?: return@launch
            delay(samples.size * 1000L / BlipSynth.SAMPLE_RATE + RELEASE_GRACE_MS)
            track.release()
        }
    }

    private fun start(samples: ShortArray): AudioTrack {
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
                    .setSampleRate(BlipSynth.SAMPLE_RATE)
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
        const val RELEASE_GRACE_MS = 150L
    }
}
