package io.github.benjaminchrist84.animalpark.core.world3d.daylight

import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DayNightTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private var current = ZonedDateTime.of(2026, 12, 21, 12, 0, 0, 0, zone)
    private val clock = IslandClock.create("?date=2026-12-21") { current }

    @Test
    fun `blends smoothly towards the light of a new time`() {
        val dayNight = DayNight(clock)
        assertEquals(0.0, dayNight.state.lightsOn)
        current = current.withHour(23)
        dayNight.update(DayNight.EVALUATION_INTERVAL - 0.5)
        assertEquals(0.0, dayNight.state.lightsOn)
        dayNight.update(0.5)
        // Half a second after the clock was read, the lamps are on their way, not on yet.
        val first = dayNight.state.lightsOn
        assertTrue(first > 0.0 && first < 1.0, "$first")
        repeat(100) { dayNight.update(0.1) }
        assertEquals(1.0, dayNight.state.lightsOn, 1e-3)
    }

    @Test
    fun `reads the clock only now and then`() {
        val dayNight = DayNight(clock)
        current = current.withHour(23)
        repeat(10) { dayNight.update(1.0) }
        assertEquals(0.0, dayNight.state.lightsOn)
    }

    @Test
    fun `snap jumps to the current time`() {
        val dayNight = DayNight(clock)
        current = current.withHour(23)
        dayNight.snap()
        assertEquals(1.0, dayNight.state.lightsOn)
        assertEquals(DayPhase.NIGHT, dayNight.state.phase)
    }

    @Test
    fun `a sped-up clock is followed at once`() {
        var now = current
        val fast = IslandClock.create("?time=12:00&speed=600") { now }
        val dayNight = DayNight(fast)
        now = now.plusSeconds(72) // twelve hours later on the island: midnight
        dayNight.update(0.2)
        assertEquals(1.0, dayNight.state.lightsOn)
    }
}
