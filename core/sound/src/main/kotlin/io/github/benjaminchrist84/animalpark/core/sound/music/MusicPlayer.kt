package io.github.benjaminchrist84.animalpark.core.sound.music

/**
 * The background music without the audio output (web `music/music.js`): it keeps the [MusicState], fades towards
 * [MusicLevel.target], drives the [Transport] and renders the samples block by block. The state may change from any
 * thread; [render] runs on the audio thread. While [running] is false, nothing needs to be rendered.
 *
 * [isSpeaking] and [isNight] are asked once per block, like the web asks them on every scheduler tick.
 */
internal class MusicPlayer(
    sampleRate: Int = MusicSynth.SAMPLE_RATE,
    private val isSpeaking: () -> Boolean = { false },
    private val isNight: () -> Boolean = { false },
) {
    private val lock = Any()
    private val synth = MusicSynth(sampleRate)
    private val transport = Transport<BarPlan>()
    private var current = MusicState()
    private var level = 0.0
    private var stopAt = Double.POSITIVE_INFINITY
    private var nextBar = 0
    private var buffer = DoubleArray(0)

    /** The current state. */
    val state: MusicState get() = synchronized(lock) { current }

    /** Whether the music is wanted now (level above 0). */
    val playing: Boolean get() = synchronized(lock) { level > 0 }

    /** Whether samples must be rendered: the music plays or is still fading out. */
    val running: Boolean get() = synchronized(lock) { transport.running }

    /** The bar the transport schedules next, for tests. */
    internal val bar: Int get() = synchronized(lock) { transport.bar }

    /** The synth's fade level, for tests. */
    internal val outputLevel: Double get() = synchronized(lock) { synth.currentLevel }

    /** Changes the state and fades towards its level. */
    fun update(change: (MusicState) -> MusicState) {
        synchronized(lock) {
            current = change(current)
            refresh()
        }
    }

    private fun refresh() {
        val target = MusicLevel.target(current)
        if (target == level) return
        val from = level
        level = target
        val timeConstant = MusicLevel.fadeConstant(from, target, current.muted)
        synth.fadeTo(target, timeConstant)
        if (target == 0.0) {
            stopAt = synth.time + timeConstant * 5
            return
        }
        stopAt = Double.POSITIVE_INFINITY
        if (!transport.running) transport.start(synth.time + 0.1, nextBar)
    }

    /**
     * Renders the next [frames] samples into [out] as 16-bit PCM. Returns false, and renders nothing, once the music
     * has faded out: the output may stop then.
     */
    fun render(out: ShortArray, frames: Int = out.size): Boolean {
        val speaking = isSpeaking()
        val night = isNight()
        synchronized(lock) {
            if (speaking != current.speaking) {
                current = current.copy(speaking = speaking)
                refresh()
            }
            if (!transport.running) return false
            if (synth.time >= stopAt) {
                // Faded out: stop until the music is wanted again, then go on with the next phrase.
                nextBar = MusicLevel.resumeBar(transport.bar)
                transport.stop()
                stopAt = Double.POSITIVE_INFINITY
                synth.reset()
                return false
            }
            for (step in transport.advance(synth.time) { planBar(it, night) }) synth.playStep(step)
        }
        if (buffer.size < frames) buffer = DoubleArray(frames)
        // Only the audio thread renders; the synth's fade target is the one value other threads change meanwhile.
        synth.render(buffer, 0, frames)
        for (i in 0 until frames) out[i] = (buffer[i].coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        return true
    }
}
