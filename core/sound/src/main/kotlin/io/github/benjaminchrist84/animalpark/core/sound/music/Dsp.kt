package io.github.benjaminchrist84.animalpark.core.sound.music

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Small signal-processing blocks for the music, modelled on the Web Audio nodes the web version uses (oscillators,
 * gain automation, biquad filters, dynamics compressor, delay, convolver). Pure Kotlin, mono, double precision.
 */

/** The oscillator shapes of Web Audio that the music uses. Each starts at 0 and rises, like Web Audio's. */
internal enum class Waveform { SINE, TRIANGLE, SAWTOOTH }

private const val TABLE_SIZE = 4096
private val SINE_TABLE = DoubleArray(TABLE_SIZE + 1) { sin(2 * PI * it / TABLE_SIZE) }

/** sin(2π · [phase]) for a phase in [0, 1), from a table with linear interpolation. */
internal fun tableSine(phase: Double): Double {
    val position = phase * TABLE_SIZE
    val index = position.toInt()
    val fraction = position - index
    return SINE_TABLE[index] + (SINE_TABLE[index + 1] - SINE_TABLE[index]) * fraction
}

/** PolyBLEP correction, so the sawtooth's jump does not alias into audible whistles. */
private fun polyBlep(phase: Double, increment: Double): Double = when {
    phase < increment -> {
        val t = phase / increment
        t + t - t * t - 1
    }
    phase > 1 - increment -> {
        val t = (phase - 1) / increment
        t * t + t + t + 1
    }
    else -> 0.0
}

/** One sample of [waveform] at [phase] in [0, 1); [increment] is the phase step per sample. */
internal fun waveSample(waveform: Waveform, phase: Double, increment: Double): Double = when (waveform) {
    Waveform.SINE -> tableSine(phase)
    Waveform.TRIANGLE -> when {
        phase < 0.25 -> 4 * phase
        phase < 0.75 -> 2 - 4 * phase
        else -> 4 * phase - 4
    }
    Waveform.SAWTOOTH -> {
        // Starts at 0, rises to 1 at half the period, jumps to -1.
        val shifted = (phase + 0.5) % 1.0
        2 * shifted - 1 - polyBlep(shifted, increment)
    }
}

/**
 * A gain or frequency automation like a Web Audio `AudioParam`, as segments that follow each other from the start of a
 * voice. It runs sample by sample without powers or logarithms per sample.
 */
internal class Envelope(private val start: Double, private val segments: List<Segment>, private val sampleRate: Int) {
    sealed interface Segment {
        /** Length in seconds. */
        val seconds: Double
    }

    /** `linearRampToValueAtTime`. */
    data class Linear(override val seconds: Double, val to: Double) : Segment

    /** `exponentialRampToValueAtTime`. */
    data class Exponential(override val seconds: Double, val to: Double) : Segment

    /** `setTargetAtTime`. */
    data class Target(override val seconds: Double, val target: Double, val timeConstant: Double) : Segment

    /** Keeps the value. */
    data class Hold(override val seconds: Double) : Segment

    private var value = start
    private var index = -1
    private var left = 0
    private var add = 0.0
    private var multiply = 1.0
    private var target = 0.0
    private var kind = 0

    /** The next sample's value. */
    fun next(): Double {
        while (left <= 0) {
            index++
            if (index >= segments.size) {
                kind = HOLD
                left = Int.MAX_VALUE
                break
            }
            enter(segments[index])
        }
        val current = value
        when (kind) {
            LINEAR -> value += add
            EXPONENTIAL -> value *= multiply
            TARGET -> value = target + (value - target) * multiply
        }
        left--
        return current
    }

    private fun enter(segment: Segment) {
        val samples = (segment.seconds * sampleRate).toInt()
        left = samples
        if (samples <= 0) {
            // A segment shorter than one sample jumps to its end value.
            when (segment) {
                is Linear -> value = segment.to
                is Exponential -> value = segment.to
                else -> Unit
            }
            return
        }
        when (segment) {
            is Linear -> {
                kind = LINEAR
                add = (segment.to - value) / samples
            }
            is Exponential -> {
                kind = EXPONENTIAL
                val from = if (value > 0) value else segment.to
                value = from
                multiply = (segment.to / from).pow(1.0 / samples)
            }
            is Target -> {
                kind = TARGET
                target = segment.target
                multiply = exp(-1.0 / (segment.timeConstant * sampleRate))
            }
            is Hold -> kind = HOLD
        }
    }

    /** Back to the start value and the first segment. */
    fun reset() {
        value = start
        index = -1
        left = 0
    }

    private companion object {
        const val HOLD = 0
        const val LINEAR = 1
        const val EXPONENTIAL = 2
        const val TARGET = 3
    }
}

/**
 * A biquad filter with the coefficients of the Web Audio `BiquadFilterNode`. Note: for low-pass the Web Audio Q is in
 * dB, for band-pass it is the usual linear Q.
 */
internal class Biquad(private val type: Type, private val sampleRate: Int, frequency: Double, private val q: Double) {
    enum class Type { LOWPASS, BANDPASS }

    private var b0 = 0.0
    private var b1 = 0.0
    private var b2 = 0.0
    private var a1 = 0.0
    private var a2 = 0.0
    private var z1 = 0.0
    private var z2 = 0.0

    var frequency: Double = frequency
        private set

    init {
        setFrequency(frequency)
    }

    fun setFrequency(hz: Double) {
        frequency = hz
        val nyquist = sampleRate / 2.0
        val f = hz.coerceIn(1.0, nyquist * 0.999)
        val w0 = 2 * PI * f / sampleRate
        val cosW = cos(w0)
        val alpha = when (type) {
            Type.LOWPASS -> sin(w0) / (2 * 10.0.pow(q / 20))
            Type.BANDPASS -> sin(w0) / (2 * q)
        }
        val a0 = 1 + alpha
        when (type) {
            Type.LOWPASS -> {
                b0 = (1 - cosW) / 2 / a0
                b1 = (1 - cosW) / a0
                b2 = b0
            }
            Type.BANDPASS -> {
                b0 = alpha / a0
                b1 = 0.0
                b2 = -alpha / a0
            }
        }
        a1 = -2 * cosW / a0
        a2 = (1 - alpha) / a0
    }

    fun process(x: Double): Double {
        val y = b0 * x + z1
        z1 = b1 * x - a1 * y + z2
        z2 = b2 * x - a2 * y
        return y
    }

    fun reset() {
        z1 = 0.0
        z2 = 0.0
    }
}

/**
 * A feed-forward compressor with a soft knee, like the Web Audio `DynamicsCompressorNode` with its automatic make-up
 * gain (the gain at 0 dBFS, raised to the power 0.6, as in Chromium).
 */
internal class Compressor(
    sampleRate: Int,
    private val threshold: Double = -22.0,
    private val knee: Double = 12.0,
    private val ratio: Double = 3.0,
    attack: Double = 0.01,
    release: Double = 0.3,
) {
    private val attackCoefficient = exp(-1.0 / (attack * sampleRate))
    private val releaseCoefficient = exp(-1.0 / (release * sampleRate))
    private val makeup = 10.0.pow(reductionAt(0.0) * 0.6 / 20)
    private var reduction = 0.0

    /** Gain reduction (dB, ≥ 0) of the static curve for an input level in dB. */
    private fun reductionAt(inDb: Double): Double {
        val over = inDb - threshold
        val out = when {
            2 * over < -knee -> inDb
            2 * abs(over) <= knee -> inDb + (1 / ratio - 1) * (over + knee / 2).pow(2) / (2 * knee)
            else -> threshold + over / ratio
        }
        return inDb - out
    }

    fun process(x: Double): Double {
        val level = abs(x)
        val wanted = if (level < 1e-6) 0.0 else reductionAt(20 * log10(level))
        val coefficient = if (wanted > reduction) attackCoefficient else releaseCoefficient
        reduction = wanted + (reduction - wanted) * coefficient
        return x * 10.0.pow(-reduction / 20) * makeup
    }

    fun reset() {
        reduction = 0.0
    }
}

/** A delay line of a whole number of samples. */
internal class DelayLine(length: Int) {
    private val buffer = DoubleArray(length.coerceAtLeast(1))
    private var position = 0

    /** The sample written [buffer]`.size` samples ago. */
    fun read(): Double = buffer[position]

    fun write(x: Double) {
        buffer[position] = x
        position = (position + 1) % buffer.size
    }

    fun reset() {
        buffer.fill(0.0)
        position = 0
    }
}

/**
 * A soft room (Freeverb: eight damped combs and four all-passes) in place of the web's convolver with 2.2 s of
 * decaying noise, which would be far too costly on a phone. Its output is scaled so that its energy gain matches the
 * web's normalized convolver ([TARGET_GAIN]).
 */
internal class Reverb(private val sampleRate: Int, decaySeconds: Double = 1.8, private val damping: Double = 0.2) {
    private val combs = COMB_TUNING.map { DelayLine(it * sampleRate / 44_100) }
    private val combFeedback = COMB_TUNING.map { 10.0.pow(-3.0 * (it.toDouble() / 44_100) / decaySeconds) }
    private val combStore = DoubleArray(combs.size)
    private val allPasses = ALL_PASS_TUNING.map { DelayLine(it * sampleRate / 44_100) }
    private val gain: Double

    init {
        var energy = 0.0
        for (i in 0 until sampleRate * 3) {
            val y = wet(if (i == 0) 1.0 else 0.0)
            energy += y * y
        }
        gain = TARGET_GAIN / sqrt(energy)
        reset()
    }

    private fun wet(x: Double): Double {
        var sum = 0.0
        for (i in combs.indices) {
            val comb = combs[i]
            val out = comb.read()
            combStore[i] = out * (1 - damping) + combStore[i] * damping
            comb.write(x + combStore[i] * combFeedback[i])
            sum += out
        }
        for (allPass in allPasses) {
            val buffered = allPass.read()
            val out = buffered - sum
            allPass.write(sum + buffered * 0.5)
            sum = out
        }
        return sum
    }

    fun process(x: Double): Double = wet(x) * gain

    fun reset() {
        combs.forEach(DelayLine::reset)
        allPasses.forEach(DelayLine::reset)
        combStore.fill(0.0)
    }

    private companion object {
        val COMB_TUNING = listOf(1116, 1188, 1277, 1356, 1422, 1491, 1557, 1617)
        val ALL_PASS_TUNING = listOf(556, 441, 341, 225)

        /** RMS gain of the web's convolver for white noise: impulse normalized to −58 dB per sample. */
        const val TARGET_GAIN = 0.38
    }
}

/** A seeded random generator (mulberry32, like the web's `seededRandom`), so the noise sounds the same every time. */
internal class SeededRandom(seed: Int) {
    private var a = seed

    fun next(): Double {
        a += 0x6d2b79f5
        var t = (a xor (a ushr 15)) * (1 or a)
        t = (t + ((t xor (t ushr 7)) * (61 or t))) xor t
        return ((t xor (t ushr 14)).toLong() and 0xffffffffL).toDouble() / 4_294_967_296.0
    }
}
