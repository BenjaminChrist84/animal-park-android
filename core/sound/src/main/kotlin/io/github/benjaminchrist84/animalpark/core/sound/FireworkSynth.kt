package io.github.benjaminchrist84.animalpark.core.sound

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sin
import kotlin.random.Random

/**
 * A small firework rocket, ported from the web's `sound.firework()`: a soft rising "pfff" of band-passed noise
 * (500 → 2600 Hz over [RISE_S]), then a round "plopp" as it bursts (a sine falling 520 → 140 Hz). Pure Kotlin, so it
 * can be tested without a device; the noise comes from a fixed seed, so every rocket sounds the same.
 */
object FireworkSynth {
    /** Seconds until the rocket bursts, like the web's `ROCKET_RISE`; the island's burst follows the same time. */
    const val RISE_S = 0.6
    private const val VOLUME = 0.12
    private const val POP_S = 0.25

    fun render(sampleRate: Int = ToneSynth.SAMPLE_RATE, seed: Int = 7): ShortArray {
        val riseSamples = (RISE_S * sampleRate).toInt()
        val total = ((RISE_S + POP_S) * sampleRate).toInt()
        val out = DoubleArray(total)
        val random = Random(seed)

        // The hiss: white noise through a band-pass (RBJ biquad, Q 1.2) whose centre rises exponentially.
        var x1 = 0.0
        var x2 = 0.0
        var y1 = 0.0
        var y2 = 0.0
        val q = 1.2
        for (i in 0 until riseSamples) {
            val t = i.toDouble() / sampleRate
            val f = 500.0 * exp(ln(2600.0 / 500.0) * t / RISE_S)
            val w = 2 * PI * f / sampleRate
            val alpha = sin(w) / (2 * q)
            val a0 = 1 + alpha
            val b0 = alpha / a0
            val b2 = -alpha / a0
            val a1 = -2 * cos(w) / a0
            val a2 = (1 - alpha) / a0
            val x = random.nextDouble() * 2 - 1
            val y = b0 * x + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1
            x1 = x
            y2 = y1
            y1 = y
            out[i] = y * hissGain(t) * 2.5
        }

        // The pop: a sine sweeping down with a fast attack and an exponential decay.
        var phase = 0.0
        for (i in riseSamples until total) {
            val t = (i - riseSamples).toDouble() / sampleRate
            val f = if (t < 0.14) 520.0 * exp(ln(140.0 / 520.0) * t / 0.14) else 140.0
            phase += 2 * PI * f / sampleRate
            val gain = if (t < 0.008) VOLUME * 2 * t / 0.008 else VOLUME * 2 * exp(ln(0.0001 / (VOLUME * 2)) * (t - 0.008) / 0.212)
            out[i] += sin(phase) * gain.coerceAtLeast(0.0)
        }
        return ShortArray(total) { i -> (out[i].coerceIn(-1.0, 1.0) * Short.MAX_VALUE * 2.5).coerceIn(-32767.0, 32767.0).toInt().toShort() }
    }

    /** Up to 0.7 of the volume at 60 % of the rise, then down to nothing at the burst. */
    private fun hissGain(t: Double): Double {
        val peak = RISE_S * 0.6
        val top = VOLUME * 0.7
        return if (t < peak) top * t / peak else top * (1 - (t - peak) / (RISE_S - peak))
    }
}
