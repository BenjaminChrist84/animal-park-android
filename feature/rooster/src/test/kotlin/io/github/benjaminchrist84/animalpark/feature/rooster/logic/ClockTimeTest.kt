package io.github.benjaminchrist84.animalpark.feature.rooster.logic

import kotlin.test.Test
import kotlin.test.assertEquals

/** Ports of the web tests "time" and "hands" (`rooster.test.js`). */
class ClockTimeTest {
    @Test
    fun `counts minutes after twelve on a 12-hour face`() {
        assertEquals(0, timeOf(12, 0))
        assertEquals(150, timeOf(2, 30))
        assertEquals(12, hourOf(0))
        assertEquals(11, hourOf(-30))
        assertEquals(30, minuteOf(-30))
        assertEquals(65, normalize(720 + 65))
        assertEquals("12:05", digitalTime(timeOf(12, 5)))
    }

    @Test
    fun `moves the minute hand in steps and the hour follows`() {
        assertEquals(timeOf(3, 0), stepMinutes(timeOf(2, 45), 1, 15))
        assertEquals(timeOf(2, 30), stepMinutes(timeOf(3, 0), -1, 30))
        assertEquals(timeOf(11, 55), stepMinutes(timeOf(12, 0), -1, 5))
        assertEquals(timeOf(6, 0), stepMinutes(timeOf(5, 0), 1, 60))
        assertEquals(timeOf(1, 30), stepHours(timeOf(12, 30), 1))
    }

    @Test
    fun `snaps a dragged minute hand and moves the hour on across twelve`() {
        assertEquals(timeOf(2, 15), dragMinuteHand(timeOf(2, 0), 0.26, 15))
        assertEquals(timeOf(3, 0), dragMinuteHand(timeOf(2, 50), 0.02, 5))
        assertEquals(timeOf(2, 55), dragMinuteHand(timeOf(3, 5), 0.95, 5))
        assertEquals(timeOf(3, 0), dragMinuteHand(timeOf(3, 0), 0.5, 60))
    }

    @Test
    fun `snaps a dragged hour hand to an hour and keeps the minutes`() {
        assertEquals(timeOf(3, 0), dragHourHand(timeOf(12, 0), 3.0 / 12))
        assertEquals(timeOf(2, 30), dragHourHand(timeOf(1, 30), 2.5 / 12))
        assertEquals(timeOf(12, 0), dragHourHand(timeOf(1, 0), 0.99))
    }

    @Test
    fun `turns the hour hand with the minutes`() {
        assertEquals(90.0, hourAngle(timeOf(3, 0)))
        assertEquals(75.0, hourAngle(timeOf(2, 30)))
        assertEquals(270.0, minuteAngle(timeOf(2, 45)))
    }
}
