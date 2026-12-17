package io.github.benjaminchrist84.animalpark.feature.rooster.logic

import kotlin.math.floor

// Times on a 12-hour clock face, counted as minutes after twelve o'clock (0 … 719), and moving the hands
// of the clock the child sets (web `time.js` and `hands.js`). How a time is said is in RoosterPhrases.kt.

/** Minutes once round the dial. */
const val DIAL_MINUTES = 12 * 60

/** [total] brought into 0 … 719. */
fun normalize(total: Int): Int = ((total % DIAL_MINUTES) + DIAL_MINUTES) % DIAL_MINUTES

/** 1 … 12; twelve o'clock is 12, not 0. */
fun hourOf(total: Int): Int = (normalize(total) / 60).takeIf { it != 0 } ?: 12

fun minuteOf(total: Int): Int = normalize(total) % 60

fun timeOf(hour: Int, minute: Int = 0): Int = normalize((hour % 12) * 60 + minute)

/** "2:30", "12:05" – how a digital clock shows it. */
fun digitalTime(total: Int): String = "${hourOf(total)}:${minuteOf(total).toString().padStart(2, '0')}"

/** JavaScript's `Math.round`: halves go up. */
internal fun jsRound(value: Double): Int = floor(value + 0.5).toInt()

// --- The hands ------------------------------------------------------------------
// The minute hand moves in steps (60, 30, 15 or 5 minutes) and the hour hand follows it, as on a real clock.

/** One step of the minute hand forwards (+1) or backwards (−1). */
fun stepMinutes(total: Int, direction: Int, step: Int): Int = normalize(jsRound(total.toDouble() / step) * step + direction * step)

fun stepHours(total: Int, direction: Int): Int = normalize(total + direction * 60)

/**
 * The minute hand dragged to [turn] (0 … 1 of a full turn, 0 at twelve). It snaps to the [step] and takes the
 * shorter way, so crossing twelve moves the hour on.
 */
fun dragMinuteHand(total: Int, turn: Double, step: Int): Int {
    if (step >= 60) return normalize(total)
    val minute = (jsRound(turn * 60 / step) * step) % 60
    var delta = minute - minuteOf(total)
    if (delta > 30) delta -= 60
    if (delta < -30) delta += 60
    return normalize(total + delta)
}

/**
 * The hour hand dragged to [turn]: it snaps to the nearest hour and keeps the minutes. The hand of 2:30 stands
 * halfway between 2 and 3, so its minutes are taken off first.
 */
fun dragHourHand(total: Int, turn: Double): Int {
    val minute = minuteOf(total)
    val hour = jsRound(turn * 12 - minute / 60.0)
    return timeOf(((hour % 12) + 12) % 12, minute)
}

/** Angle of the hour hand in degrees, clockwise from twelve. */
fun hourAngle(total: Int): Double = normalize(total) / 720.0 * 360

/** Angle of the minute hand in degrees, clockwise from twelve. */
fun minuteAngle(total: Int): Double = minuteOf(total) / 60.0 * 360
