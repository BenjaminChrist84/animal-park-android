package io.github.benjaminchrist84.animalpark.core.sound.music

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * The music's instruments and the gentle mixing chain behind them (room, echo, low-pass, compressor, fade), ported
 * from the web's `music/instruments.js`. Renders mono samples in [-1, 1] on its own clock ([time]); the transport's
 * steps are played with [playStep] a little ahead of time and start on their exact sample. Pure Kotlin, so whole bars
 * can be rendered and checked in unit tests.
 */
internal class MusicSynth(val sampleRate: Int) {
    @Volatile private var frame = 0L

    /** Seconds rendered so far: the music clock. */
    val time: Double get() = frame.toDouble() / sampleRate

    private val voices = ArrayList<Voice>()
    private val random = SeededRandom(7)
    private val noise = DoubleArray(sampleRate) { random.next() * 2 - 1 }

    // Inputs of the instrument groups, filled by the voices block by block.
    private val inputs = Array(Input.entries.size) { DoubleArray(BLOCK) }

    // Mixing chain.
    private val tone = Biquad(Biquad.Type.LOWPASS, sampleRate, 6500.0, 0.5)
    private val compressor = Compressor(sampleRate)
    private val reverb = Reverb(sampleRate)
    private val delay = DelayLine((0.45 * sampleRate).toInt())
    private val echoTone = Biquad(Biquad.Type.LOWPASS, sampleRate, 2200.0, 0.7)
    private val padTone = Biquad(Biquad.Type.LOWPASS, sampleRate, 1100.0, 0.7)
    private val bassTone = Biquad(Biquad.Type.LOWPASS, sampleRate, 650.0, 0.7)
    private val shakerTone = Biquad(Biquad.Type.BANDPASS, sampleRate, 7500.0, 0.8)
    private var lfoPhase = 0.0

    // The instrument groups' gains follow the day or night mix; the pad starts silent.
    private val busGain = doubleArrayOf(1.0, 1.0, 1.0, 0.0, 1.0, 1.0)
    private val busTarget = busGain.copyOf()
    private var toneFrequency = 6500.0
    private var toneTarget = 6500.0
    private var pendingMix: MusicMix? = null
    private var pendingMixFrame = 0L
    private val mixBlend = 1 - exp(-1.0 / (MIX_BLEND * sampleRate))

    // The overall fade, set from other threads.
    @Volatile private var levelTarget = 0.0

    @Volatile private var levelBlend = 1.0
    private var level = 0.0

    /** The current fade level (0..1), for tests. */
    val currentLevel: Double get() = level

    /** Fades the whole music towards [target] (0..1) with the time constant [timeConstant] (s), from the next block. */
    fun fadeTo(target: Double, timeConstant: Double) {
        levelBlend = 1 - exp(-1.0 / (timeConstant * sampleRate))
        levelTarget = target
    }

    /** Plays one step that the transport returned. */
    fun playStep(step: TransportStep<BarPlan>) {
        if (step.step == 0) {
            pendingMix = step.plan.mix
            pendingMixFrame = frameAt(step.time)
        }
        for (event in step.plan.byStep[step.step]) play(event, step.time, event.steps * step.stepDuration)
    }

    /** Stops every voice and clears the room and the echo; keeps the clock and the fade level. */
    fun reset() {
        voices.clear()
        reverb.reset()
        delay.reset()
        listOf(tone, echoTone, padTone, bassTone, shakerTone).forEach(Biquad::reset)
        compressor.reset()
    }

    /** Renders the next [frames] samples into [out] from [offset]. */
    fun render(out: DoubleArray, offset: Int = 0, frames: Int = out.size - offset) {
        var done = 0
        while (done < frames) {
            val n = min(BLOCK, frames - done)
            renderBlock(out, offset + done, n)
            done += n
        }
    }

    private fun renderBlock(out: DoubleArray, offset: Int, n: Int) {
        val blockStart = frame
        val blockEnd = frame + n
        for (input in inputs) input.fill(0.0, 0, n)
        val iterator = voices.iterator()
        while (iterator.hasNext()) {
            val voice = iterator.next()
            val from = max(voice.startFrame, blockStart)
            val to = min(voice.endFrame, blockEnd)
            val buffer = inputs[voice.input.ordinal]
            for (f in from until to) buffer[(f - blockStart).toInt()] += voice.sample()
            if (voice.endFrame <= blockEnd) iterator.remove()
        }

        pendingMix?.let { mix ->
            if (pendingMixFrame < blockEnd) {
                doubleArrayOf(mix.lead, mix.uke, mix.vibes, mix.pad, mix.bass, mix.perc).copyInto(busTarget)
                toneTarget = mix.tone
                pendingMix = null
            }
        }
        if (toneFrequency != toneTarget) {
            toneFrequency += (toneTarget - toneFrequency) * (1 - (1 - mixBlend).pow(n))
            if (abs(toneFrequency - toneTarget) < 0.5) toneFrequency = toneTarget
            tone.setFrequency(toneFrequency)
        }

        val lead = inputs[Input.LEAD.ordinal]
        val uke = inputs[Input.UKE.ordinal]
        val tremolo = inputs[Input.TREMOLO.ordinal]
        val pad = inputs[Input.PAD.ordinal]
        val bass = inputs[Input.BASS.ordinal]
        val perc = inputs[Input.PERC.ordinal]
        val shaker = inputs[Input.SHAKER.ordinal]
        val lfoIncrement = LFO_HZ / sampleRate
        val target = levelTarget
        val blend = levelBlend
        for (i in 0 until n) {
            for (b in busGain.indices) busGain[b] += (busTarget[b] - busGain[b]) * mixBlend
            val lfo = 0.8 + 0.2 * tableSine(lfoPhase)
            lfoPhase += lfoIncrement
            if (lfoPhase >= 1) lfoPhase -= 1

            val leadBus = lead[i] * busGain[BUS_LEAD]
            val ukeBus = uke[i] * busGain[BUS_UKE]
            val vibesBus = tremolo[i] * lfo * busGain[BUS_VIBES]
            val padBus = pad[i] * busGain[BUS_PAD]
            val bassBus = bassTone.process(bass[i]) * busGain[BUS_BASS]
            val percBus = (perc[i] + shakerTone.process(shaker[i])) * busGain[BUS_PERC]
            val sends = leadBus + ukeBus + vibesBus

            // A soft dotted-8th echo and the room for the melody and the chords.
            val echo = echoTone.process(delay.read())
            delay.write(sends * 0.5 + echo * 0.28)
            val room = reverb.process((sends + padBus) * 0.3)

            val mix = (sends + padTone.process(padBus) + bassBus + percBus + echo * 0.35 + room) * DRIVE
            level += (target - level) * blend
            out[offset + i] = compressor.process(tone.process(mix)) * level * VOLUME
        }
        frame = blockEnd
    }

    private fun frameAt(time: Double): Long = max(frame, (time * sampleRate).roundToLong())

    private fun add(voice: Voice) {
        voices += voice
    }

    // --- Instruments -------------------------------------------------------------------------------------------------

    /** One oscillator with a percussive envelope: quick attack, exponential decay (web `partial`). */
    private fun partial(
        input: Input,
        waveform: Waveform,
        frequency: Double,
        time: Double,
        peak: Double,
        decay: Double,
        attack: Double = 0.004,
        pitch: Envelope? = null,
    ): Tone {
        val gain = Envelope(0.0, listOf(Envelope.Linear(attack, peak), Envelope.Exponential(decay, 0.0001)), sampleRate)
        return Tone(frameAt(time), samples(attack + decay + 0.02), input, waveform, frequency, gain, pitch)
    }

    private fun samples(seconds: Double) = (seconds * sampleRate).roundToLong()

    private fun play(e: MusicEvent, time: Double, length: Double) {
        when (e.instrument) {
            // Wooden bars: a round fundamental and a short, bright fourth partial.
            Instrument.MARIMBA -> {
                val f = midiToFrequency(e.midi)
                val decay = (1.25 - f / 900).coerceIn(0.35, 1.0)
                add(partial(Input.LEAD, Waveform.SINE, f, time, 0.36 * e.velocity, decay))
                add(partial(Input.LEAD, Waveform.SINE, f * 3.98, time, 0.08 * e.velocity, 0.08, 0.002))
            }
            // A thumb piano: longer ring and a slightly out-of-tune metallic ping.
            Instrument.KALIMBA -> {
                val f = midiToFrequency(e.midi)
                add(partial(Input.LEAD, Waveform.SINE, f, time, 0.33 * e.velocity, 1.5))
                add(partial(Input.LEAD, Waveform.TRIANGLE, f, time, 0.1 * e.velocity, 0.25))
                add(partial(Input.LEAD, Waveform.SINE, f * 5.4, time, 0.035 * e.velocity, 0.1, 0.002))
            }
            // A soft vibraphone: the tremolo sits on its group.
            Instrument.VIBES -> {
                val notes = e.notes ?: listOf(e.midi)
                val peak = (if (e.notes != null) 0.14 else 0.26) * e.velocity
                for (midi in notes) {
                    val f = midiToFrequency(midi)
                    add(partial(Input.TREMOLO, Waveform.SINE, f, time, peak, (length + 0.8).coerceIn(1.2, 3.0), 0.006))
                    add(partial(Input.TREMOLO, Waveform.SINE, f * 4, time, peak * 0.12, 0.3, 0.003))
                }
            }
            // A ukulele-like pluck, strummed down on beats and up on offbeats.
            Instrument.UKE -> {
                val notes = e.notes.orEmpty().let { if (e.up) it.reversed() else it }
                notes.forEachIndexed { i, midi ->
                    val at = time + i * 0.014
                    val f = midiToFrequency(midi)
                    val peak = 0.075 * e.velocity * (if (e.up) 0.8 else 1.0)
                    val parts = listOf(
                        partial(Input.UKE, Waveform.TRIANGLE, f, at, peak, min(0.9, length + 0.25)),
                        partial(Input.UKE, Waveform.SAWTOOTH, f, at, peak * 0.35, 0.15),
                    )
                    val brightness = Envelope(2600.0, listOf(Envelope.Exponential(0.3, 700.0)), sampleRate)
                    add(FilteredVoice(parts, Biquad(Biquad.Type.LOWPASS, sampleRate, 2600.0, 0.7), brightness))
                }
            }
            // Warm, slow chords for the night.
            Instrument.PAD -> for (midi in e.notes.orEmpty()) {
                for (detune in listOf(-7.0, 7.0)) {
                    val peak = 0.035 * e.velocity
                    val gain = Envelope(
                        0.0,
                        listOf(Envelope.Linear(0.8, peak), Envelope.Hold(max(0.0, length - 0.8)), Envelope.Linear(1.2, 0.0)),
                        sampleRate,
                    )
                    val f = midiToFrequency(midi) * 2.0.pow(detune / 1200)
                    add(Tone(frameAt(time), samples(length + 1.25), Input.PAD, Waveform.TRIANGLE, f, gain, null))
                }
            }
            // A round, plucked bass.
            Instrument.BASS -> {
                val f = midiToFrequency(e.midi)
                for ((waveform, amount) in listOf(Waveform.TRIANGLE to 0.16, Waveform.SINE to 0.11)) {
                    val peak = amount * e.velocity
                    val gain = Envelope(
                        0.0,
                        listOf(
                            Envelope.Linear(0.008, peak),
                            Envelope.Target(length - 0.008, peak * 0.4, 0.15),
                            Envelope.Target(1.0, 0.0, 0.025),
                        ),
                        sampleRate,
                    )
                    add(Tone(frameAt(time), samples(length + 0.16), Input.BASS, waveform, f, gain, null))
                }
            }
            Instrument.SHAKER -> {
                val gain = Envelope(0.0, listOf(Envelope.Linear(0.012, 0.16 * e.velocity), Envelope.Exponential(0.058, 0.0001)), sampleRate)
                val start = (random.next() * 0.9 * sampleRate).toInt()
                add(NoiseVoice(frameAt(time), samples(0.08), noise, start, gain))
            }
            // A soft thump, felt more than heard.
            Instrument.KICK -> {
                val pitch = Envelope(110.0, listOf(Envelope.Exponential(0.12, 48.0)), sampleRate)
                add(partial(Input.PERC, Waveform.SINE, 110.0, time, 0.35 * e.velocity, 0.28, 0.003, pitch))
            }
            // Hand drum: a short tone with a little pitch drop.
            Instrument.CONGA -> {
                val f = if (e.high) 340.0 else 245.0
                val pitch = Envelope(f * 1.2, listOf(Envelope.Exponential(0.025, f)), sampleRate)
                add(partial(Input.PERC, Waveform.SINE, f, time, 0.21 * e.velocity, 0.17, 0.002, pitch))
            }
            // Clave-like wood block.
            Instrument.BLOCK -> {
                add(partial(Input.PERC, Waveform.SINE, 1900.0, time, 0.09 * e.velocity, 0.05, 0.001))
                add(partial(Input.PERC, Waveform.SINE, 2950.0, time, 0.03 * e.velocity, 0.03, 0.001))
            }
        }
    }

    // --- Voices ------------------------------------------------------------------------------------------------------

    /** Where a voice goes: an instrument group, or the shared filter or tremolo before it. */
    private enum class Input { LEAD, UKE, TREMOLO, PAD, BASS, PERC, SHAKER }

    /** Something that sounds from [startFrame] until [endFrame]; [sample] is asked once per frame in between. */
    private abstract class Voice(val startFrame: Long, val endFrame: Long, val input: Input) {
        abstract fun sample(): Double
    }

    /** One oscillator with a gain envelope and, optionally, a pitch envelope. */
    private inner class Tone(
        start: Long,
        length: Long,
        input: Input,
        private val waveform: Waveform,
        private val frequency: Double,
        private val gain: Envelope,
        private val pitch: Envelope?,
    ) : Voice(start, start + length, input) {
        private var phase = 0.0

        override fun sample(): Double {
            val increment = (pitch?.next() ?: frequency) / sampleRate
            val value = waveSample(waveform, phase, increment) * gain.next()
            phase += increment
            if (phase >= 1) phase -= 1.0
            return value
        }
    }

    /** Oscillators that start together through their own low-pass with a moving corner frequency (the ukulele). */
    private inner class FilteredVoice(private val parts: List<Tone>, private val filter: Biquad, private val cutoff: Envelope) :
        Voice(parts.minOf { it.startFrame }, parts.maxOf { it.endFrame } + FILTER_TAIL, parts.first().input) {
        private var position = startFrame

        override fun sample(): Double {
            var x = 0.0
            for (part in parts) if (position < part.endFrame) x += part.sample()
            val f = cutoff.next()
            if ((position - startFrame) % CUTOFF_EVERY == 0L) filter.setFrequency(f)
            position++
            return filter.process(x)
        }
    }

    /** A slice of the seeded noise with a short envelope (the shaker). */
    private class NoiseVoice(
        start: Long,
        length: Long,
        private val noise: DoubleArray,
        private var index: Int,
        private val gain: Envelope,
    ) : Voice(start, start + length, Input.SHAKER) {
        override fun sample(): Double {
            val value = noise[index % noise.size] * gain.next()
            index++
            return value
        }
    }

    companion object {
        /** Samples per second of the music: enough for its 6.5 kHz tone filter, cheaper than 44.1 kHz. */
        const val SAMPLE_RATE = 32_000

        /** Level into the compressor. */
        private const val DRIVE = 0.5

        /** The background level after the compressor: clearly below the sound effects and the read-aloud voice. */
        private const val VOLUME = 0.3

        /** How quickly the instrument groups follow the day or night mix (s). */
        private const val MIX_BLEND = 1.2
        private const val LFO_HZ = 4.5
        private const val BLOCK = 512
        private const val CUTOFF_EVERY = 16L
        private const val FILTER_TAIL = 400L

        private const val BUS_LEAD = 0
        private const val BUS_UKE = 1
        private const val BUS_VIBES = 2
        private const val BUS_PAD = 3
        private const val BUS_BASS = 4
        private const val BUS_PERC = 5
    }
}
