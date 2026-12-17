package io.github.benjaminchrist84.animalpark.feature.penguin.sound

import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * One soft, wooden tone like a marimba bar (web `sound.js` `mallet`): a round fundamental with a quick attack and a
 * short, bright overtone. Generates 16-bit mono PCM; pure Kotlin, so it can be tested without a device.
 */
object MalletSynth {
    const val SAMPLE_RATE = 44_100
    const val DURATION_S = 0.6
    const val VOLUME = 0.28

    /** The web starts each tone 10 ms after "now". */
    private const val START_S = 0.01
    private const val ATTACK_S = 0.006
    private const val FLOOR = 0.0001
    private const val TAIL_S = 0.03

    /** A sine partial: [ratio] to the fundamental, [peak] gain, [decay] time in seconds. */
    private data class Partial(val ratio: Double, val peak: Double, val decay: Double)

    private fun partials(duration: Double, volume: Double) = listOf(
        Partial(1.0, volume, duration),
        Partial(3.98, volume * 0.18, 0.09),
        Partial(2.0, volume * 0.12, duration * 0.5),
    )

    /** The PCM of one tone at [frequency] Hz. */
    fun render(frequency: Double, duration: Double = DURATION_S, volume: Double = VOLUME, sampleRate: Int = SAMPLE_RATE): ShortArray {
        val parts = partials(duration, volume)
        val length = START_S + parts.maxOf { ATTACK_S + it.decay } + TAIL_S
        val out = ShortArray((length * sampleRate).roundToInt())
        for (i in out.indices) {
            val t = i.toDouble() / sampleRate - START_S
            if (t < 0) continue
            var sample = 0.0
            for (part in parts) {
                // Web Audio stops each oscillator at decay + 30 ms after the start.
                if (t > part.decay + TAIL_S) continue
                sample += gain(part, t) * sin(2 * PI * frequency * part.ratio * t)
            }
            out[i] = (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).roundToInt().toShort()
        }
        return out
    }

    /** Linear ramp 0 → peak in [ATTACK_S], then an exponential ramp to [FLOOR] over the decay, then the floor. */
    private fun gain(part: Partial, t: Double): Double = when {
        t < ATTACK_S -> part.peak * t / ATTACK_S
        t < ATTACK_S + part.decay -> part.peak * (FLOOR / part.peak).pow((t - ATTACK_S) / part.decay)
        else -> FLOOR
    }
}
