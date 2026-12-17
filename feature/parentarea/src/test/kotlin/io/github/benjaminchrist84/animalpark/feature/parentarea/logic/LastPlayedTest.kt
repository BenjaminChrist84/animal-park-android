package io.github.benjaminchrist84.animalpark.feature.parentarea.logic

import io.github.benjaminchrist84.animalpark.core.model.Language
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals

/** Port of the web's `parentArea/lastPlayed.test.js`. */
class LastPlayedTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val now = LocalDateTime.parse("2026-12-17T08:00:00").atZone(zone).toInstant()

    private fun at(text: String) = LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `counts calendar days, not hours`() {
        assertEquals(1, daysAgo(at("2026-12-16T23:59:00"), now, zone))
        assertEquals(0, daysAgo(at("2026-12-17T00:01:00"), now, zone))
    }

    @Test
    fun `says never when nothing is stored`() {
        assertEquals(LastPlayed.Never, lastPlayed(null, now, zone))
    }

    @Test
    fun `says today, yesterday and some days ago`() {
        assertEquals(LastPlayed.Today, lastPlayed(at("2026-12-17T07:00:00"), now, zone))
        assertEquals(LastPlayed.Yesterday, lastPlayed(at("2026-12-16T20:00:00"), now, zone))
        assertEquals(LastPlayed.DaysAgo(3), lastPlayed(at("2026-12-14T20:00:00"), now, zone))
    }

    @Test
    fun `treats a time in the future (a clock set back) as today`() {
        assertEquals(LastPlayed.Today, lastPlayed(at("2026-12-18T10:00:00"), now, zone))
    }

    @Test
    fun `gives the date after a week, with the year only for another year`() {
        val december = lastPlayed(at("2026-12-01T10:00:00"), now, zone) as LastPlayed.OnDate
        assertEquals("1. Dezember", formatDate(december.date, december.withYear, Language.DE))
        val lastYear = lastPlayed(at("2025-11-03T10:00:00"), now, zone) as LastPlayed.OnDate
        assertEquals("3 november 2025", formatDate(lastYear.date, lastYear.withYear, Language.SV))
    }
}
