package io.github.benjaminchrist84.animalpark.feature.bear

import kotlin.math.PI
import kotlin.math.min
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The fall of a disc, as in the web scene: it falls with gravity from where the next disc floats,
 * lands, bounces once with a little squash and once more softly. Heights are in cells, measured
 * upwards from the centre of the bottom row; the ViewModel waits [durationMs] before it goes on.
 */
object DropMotion {
    private const val GRAVITY = 30.0
    private const val BOUNCE_S = 0.2
    private const val SETTLE_S = 0.12
    private const val BOUNCE_HEIGHT = 0.18
    private const val SETTLE_HEIGHT = 0.05
    private const val SQUASH = 0.12

    /** How far above the top row's centre the next disc floats, in cells. */
    const val FLOAT_ABOVE_TOP = 1.4

    /** Height of the floating disc on a board with [rows] rows. */
    fun floatHeight(rows: Int): Double = rows - 1 + FLOAT_ABOVE_TOP

    private fun fallSeconds(rows: Int, row: Int): Double = sqrt(2 * (floatHeight(rows) - row) / GRAVITY)

    fun durationMs(rows: Int, row: Int): Long = ((fallSeconds(rows, row) + BOUNCE_S + SETTLE_S) * 1000).roundToLong()

    /** Where the disc is after [seconds]: its height and its squash (0 = round). */
    fun at(seconds: Double, rows: Int, row: Int): Pair<Double, Double> {
        val from = floatHeight(rows)
        val to = row.toDouble()
        val fall = fallSeconds(rows, row)
        return when {
            seconds < fall -> {
                val p = seconds / fall
                from + (to - from) * p * p to 0.0
            }
            seconds < fall + BOUNCE_S -> {
                val p = (seconds - fall) / BOUNCE_S
                to + sin(p * PI) * BOUNCE_HEIGHT to sin(min(1.0, p * 2) * PI) * SQUASH
            }
            seconds < fall + BOUNCE_S + SETTLE_S -> {
                val p = (seconds - fall - BOUNCE_S) / SETTLE_S
                to + sin(p * PI) * SETTLE_HEIGHT to 0.0
            }
            else -> to to 0.0
        }
    }
}
