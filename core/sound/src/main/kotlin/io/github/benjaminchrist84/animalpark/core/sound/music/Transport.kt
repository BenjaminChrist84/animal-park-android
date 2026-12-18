package io.github.benjaminchrist84.animalpark.core.sound.music

/** After a long stall, skip ahead instead of playing a burst of old notes (s). */
private const val MAX_LAG = 0.3

/**
 * Delay of each 16th within a beat, in steps, for a laid-back swing: the offbeat 8th moves by [swing], the 16ths
 * around it by half of that.
 */
fun swingOffset(step: Int, swing: Double): Double = when (step % 4) {
    1, 3 -> swing / 2
    2 -> swing
    else -> 0.0
}

/** One 16th [step] of [bar] that starts at [time] (s, on the music clock), with the [plan] of its bar. */
data class TransportStep<P : BarTiming>(val bar: Int, val step: Int, val time: Double, val stepDuration: Double, val plan: P)

/**
 * A look-ahead clock for the music (web `music/transport.js`): called often, it returns the 16th steps that start
 * within [lookAhead] seconds, each with its exact time. `planBar(bar)` is asked once at the start of every bar, so
 * tempo and arrangement may change from one bar to the next. Pure Kotlin, tested with a fake clock.
 */
class Transport<P : BarTiming>(private val lookAhead: Double = 0.2) {
    var running: Boolean = false
        private set

    /** The bar that is about to be scheduled. */
    var bar: Int = 0
        private set

    private var step = 0
    private var nextTime = 0.0
    private var plan: P? = null

    fun start(time: Double, startBar: Int = 0) {
        running = true
        bar = startBar
        step = 0
        nextTime = time
        plan = null
    }

    fun stop() {
        running = false
    }

    fun advance(now: Double, planBar: (Int) -> P): List<TransportStep<P>> {
        if (!running) return emptyList()
        if (nextTime < now - MAX_LAG) nextTime = now + 0.05
        val due = mutableListOf<TransportStep<P>>()
        while (nextTime < now + lookAhead) {
            val current = plan?.takeIf { step != 0 } ?: planBar(bar).also { plan = it }
            val stepDuration = 60.0 / current.bpm / 4
            due += TransportStep(bar, step, nextTime + swingOffset(step, current.swing) * stepDuration, stepDuration, current)
            nextTime += stepDuration
            step += 1
            if (step == STEPS_PER_BAR) {
                step = 0
                bar += 1
            }
        }
        return due
    }
}
