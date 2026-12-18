package io.github.benjaminchrist84.animalpark.core.world3d.daylight

import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** The web's `daylight.test.js`, one to one. */
class DaylightTest {
    // Central European standard time meridian, so the tests do not depend on the machine's time zone.
    private fun at(iso: String) = computeDaylight(Instant.parse(iso), latitude = 57.0, longitude = 15.0)

    private fun between(low: Double, value: Double, high: Double) = assertTrue(value > low && value < high, "$value not in ($low, $high)")

    // --- sun ---

    @Test
    fun `sun stands high at noon at midsummer`() {
        val noon = at("2026-06-21T11:00:00Z") // 12:00 standard time
        between(55.0, noon.sunElevation, 57.5)
        between(170.0, noon.sunAzimuth, 190.0)
        assertEquals(DayPhase.DAY, noon.phase)
        assertEquals(0.0, noon.lightsOn)
        assertEquals(0.0, noon.stars)
    }

    @Test
    fun `sun stays low even at noon in winter`() {
        val noon = at("2026-12-21T11:00:00Z")
        between(8.0, noon.sunElevation, 11.0)
    }

    @Test
    fun `sun is deep below the horizon at midnight in winter`() {
        val midnight = at("2026-12-21T23:00:00Z")
        assertTrue(midnight.sunElevation < -50)
        assertEquals(DayPhase.NIGHT, midnight.phase)
        assertEquals(1.0, midnight.lightsOn)
        assertEquals(1.0, midnight.stars)
        assertEquals(0.0, midnight.sunIntensity)
    }

    @Test
    fun `sun sets late in the north-west at midsummer, and the lamps come on`() {
        // Solar sunset at 57°N on 21 June is at about 20:50 solar time.
        val sunset = at("2026-06-21T19:50:00Z")
        assertTrue(abs(sunset.sunElevation) < 1.5)
        between(300.0, sunset.sunAzimuth, 330.0)

        val afternoon = at("2026-06-21T16:00:00Z")
        assertEquals(DayPhase.DAY, afternoon.phase)
        assertEquals(0.0, afternoon.lightsOn)

        val golden = at("2026-06-21T19:15:00Z")
        assertEquals(DayPhase.GOLDEN, golden.phase)

        val dusk = at("2026-06-21T20:45:00Z")
        assertEquals(DayPhase.DUSK, dusk.phase)
        assertTrue(dusk.lightsOn > 0.9)
    }

    @Test
    fun `sun sets in the afternoon in winter`() {
        assertEquals(0.0, at("2026-12-21T13:00:00Z").lightsOn)
        val evening = at("2026-12-21T14:50:00Z") // 15:50 standard time
        assertTrue(evening.sunElevation < 0)
        assertEquals(DayPhase.DUSK, evening.phase)
        assertTrue(evening.lightsOn > 0.5)
    }

    @Test
    fun `the morning twilight is called dawn`() {
        val morning = at("2026-03-20T05:00:00Z") // 06:00 standard time, sunrise is near 06:00
        between(-8.0, morning.sunElevation, 0.0)
        assertEquals(DayPhase.DAWN, morning.phase)
    }

    // --- moon ---

    @Test
    fun `moon is full on 2024-01-25`() {
        val full = at("2024-01-25T17:54:00Z")
        between(0.46, full.moonPhase, 0.54)
        assertTrue(full.moonIllumination > 0.97)
    }

    @Test
    fun `moon is new on 2024-01-11`() {
        val phase = moonPhase(Instant.parse("2024-01-11T11:57:00Z"))
        assertTrue(min(phase, 1 - phase) < 0.04)
        assertTrue(at("2024-01-11T11:57:00Z").moonIllumination < 0.02)
    }

    @Test
    fun `moon is half lit at the first quarter on 2024-01-18`() {
        val quarter = at("2024-01-18T03:53:00Z")
        between(0.21, quarter.moonPhase, 0.29)
        between(0.35, quarter.moonIllumination, 0.65)
    }

    @Test
    fun `full moon rises at sunset and stands high at midnight`() {
        val midnight = at("2024-01-25T23:00:00Z")
        assertTrue(midnight.moonElevation > 30)
        assertTrue(midnight.moonIntensity > 0.5)
        val noon = at("2024-01-25T11:00:00Z")
        assertTrue(noon.moonElevation < 0)
    }

    // --- directionOf ---

    @Test
    fun `directionOf points south (+z) for the noon sun and up for the zenith`() {
        assertEquals(1.0, directionOf(0.0, 180.0).z, 1e-6)
        assertEquals(1.0, directionOf(90.0, 0.0).y, 1e-6)
        assertEquals(1.0, directionOf(0.0, 90.0).x, 1e-6)
    }

    // --- createClock ---

    private val zone = ZoneId.of("Europe/Berlin")
    private val fixed = ZonedDateTime.of(2026, 1, 10, 8, 15, 0, 0, zone)

    private fun fields(date: ZonedDateTime) = listOf(date.year, date.monthValue - 1, date.dayOfMonth, date.hour, date.minute)

    @Test
    fun `clock uses the real time without parameters`() {
        val clock = IslandClock.create("") { fixed }
        assertFalse(clock.overridden)
        assertSame(fixed, clock.now())
    }

    @Test
    fun `clock overrides the time and the date from the URL`() {
        val clock = IslandClock.create("?time=21:30&date=2026-06-21") { fixed }
        assertTrue(clock.overridden)
        assertEquals(listOf(2026, 5, 21, 21, 30), fields(clock.now()))
    }

    @Test
    fun `clock keeps today when only the time is given and ignores malformed values`() {
        val date = IslandClock.create("?time=7:05&date=tomorrow") { fixed }.now()
        assertEquals(listOf(2026, 0, 10, 7, 5), fields(date))
    }

    @Test
    fun `clock runs faster with a speed factor`() {
        var current = fixed
        val clock = IslandClock.create("?time=12:00&speed=60") { current }
        current = fixed.plusMinutes(1)
        assertEquals(13, clock.now().hour)
    }

    // --- Android only ---

    @Test
    fun `the standard meridian ignores summer time`() {
        val summer = Instant.parse("2026-07-01T12:00:00Z")
        assertEquals(15.0, standardMeridian(summer, ZoneId.of("Europe/Stockholm")))
        assertEquals(0.0, standardMeridian(summer, ZoneId.of("Europe/London")))
    }
}
