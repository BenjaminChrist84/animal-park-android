package io.github.benjaminchrist84.animalpark.core.sound

import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/** One note: [frequency] in Hz (0 = rest) for [durationMs]. */
data class Tone(val frequency: Double, val durationMs: Int)

/** Generates 16-bit mono PCM for short melodies. Pure Kotlin, so it can be tested without a device. */
object ToneSynth {
    const val SAMPLE_RATE = 44_100
    private const val VOLUME = 0.35
    private const val FADE_MS = 8

    fun render(tones: List<Tone>, sampleRate: Int = SAMPLE_RATE): ShortArray {
        val total = tones.sumOf { samplesFor(it.durationMs, sampleRate) }
        val out = ShortArray(total)
        var offset = 0
        for (tone in tones) {
            val count = samplesFor(tone.durationMs, sampleRate)
            val fade = min(samplesFor(FADE_MS, sampleRate), count / 2)
            for (i in 0 until count) {
                if (tone.frequency <= 0.0) continue
                val envelope = when {
                    i < fade -> i.toDouble() / fade
                    i >= count - fade -> (count - i).toDouble() / fade
                    else -> 1.0
                }
                val sample = sin(2 * PI * tone.frequency * i / sampleRate) * envelope * VOLUME
                out[offset + i] = (sample * Short.MAX_VALUE).toInt().toShort()
            }
            offset += count
        }
        return out
    }

    private fun samplesFor(durationMs: Int, sampleRate: Int) = durationMs * sampleRate / 1000

    /** The sound of [effect]: its melody, or the generated noise of the [SoundEffect.FIREWORK]. */
    fun pcm(effect: SoundEffect): ShortArray = if (effect == SoundEffect.FIREWORK) FireworkSynth.render() else render(melody(effect))

    /** The melodies of the effects: rising for success, falling for a mistake. The firework has none ([FireworkSynth]). */
    fun melody(effect: SoundEffect): List<Tone> = when (effect) {
        SoundEffect.CORRECT -> listOf(Tone(C5, 90), Tone(E5, 90), Tone(G5, 160))
        SoundEffect.WRONG -> listOf(Tone(E4, 140), Tone(C4, 220))
        SoundEffect.STAR -> listOf(Tone(G5, 90), Tone(C6, 90), Tone(E6, 90), Tone(G6, 240))
        SoundEffect.FIREWORK -> emptyList()
        SoundEffect.BLOCKED -> listOf(Tone(G3, 80), Tone(0.0, 20), Tone(G3, 80))
        SoundEffect.MEDAL -> listOf(
            Tone(C5, 120),
            Tone(C5, 120),
            Tone(C5, 120),
            Tone(G5, 300),
            Tone(0.0, 60),
            Tone(E5, 120),
            Tone(G5, 120),
            Tone(C6, 420),
        )
    }

    private const val G3 = 196.0
    private const val C4 = 261.63
    private const val E4 = 329.63
    private const val C5 = 523.25
    private const val E5 = 659.25
    private const val G5 = 783.99
    private const val C6 = 1046.50
    private const val E6 = 1318.51
    private const val G6 = 1567.98
}
