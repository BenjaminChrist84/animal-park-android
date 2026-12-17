package io.github.benjaminchrist84.animalpark.feature.parentarea.logic

import io.github.benjaminchrist84.animalpark.core.model.Language
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

// "Last played" in the parent area in simple words (web `parentArea/lastPlayed.js`): today, yesterday, 3 days ago,
// and a date after a week.

/** How "last played" reads; the screen turns it into words. */
sealed interface LastPlayed {
    data object Never : LastPlayed

    /** Today, also for a time in the future (a clock that was set back). */
    data object Today : LastPlayed

    data object Yesterday : LastPlayed

    /** 2 to 6 days ago. */
    data class DaysAgo(val days: Int) : LastPlayed

    /** A week or longer ago: the date, with the year only when it is another year than now. */
    data class OnDate(val date: LocalDate, val withYear: Boolean) : LastPlayed
}

/** Calendar days between [timestamp] and [now] in [zone] (yesterday 23:59 is 1 day ago). */
fun daysAgo(timestamp: Long, now: Instant, zone: ZoneId): Long =
    ChronoUnit.DAYS.between(Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate(), now.atZone(zone).toLocalDate())

/** [timestamp] in milliseconds since 1970, or `null` if never played. */
fun lastPlayed(timestamp: Long?, now: Instant, zone: ZoneId): LastPlayed {
    if (timestamp == null) return LastPlayed.Never
    val days = daysAgo(timestamp, now, zone)
    return when {
        days <= 0 -> LastPlayed.Today
        days == 1L -> LastPlayed.Yesterday
        days < 7 -> LastPlayed.DaysAgo(days.toInt())
        else -> {
            val date = Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()
            LastPlayed.OnDate(date, withYear = date.year != now.atZone(zone).year)
        }
    }
}

/** The date as the web's `Intl.DateTimeFormat` writes it: "1. Dezember", "3 november 2025". */
fun formatDate(date: LocalDate, withYear: Boolean, language: Language): String {
    val pattern = when (language) {
        Language.DE -> if (withYear) "d. MMMM yyyy" else "d. MMMM"
        Language.SV -> if (withYear) "d MMMM yyyy" else "d MMMM"
    }
    return date.format(DateTimeFormatter.ofPattern(pattern, Locale.forLanguageTag(language.code)))
}
