package io.github.benjaminchrist84.animalpark.core.world3d.daylight

import java.net.URLDecoder
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime

/**
 * A clock for the island (web `createClock`). For debugging, a query like the web's URL can override the time:
 * - `time=21:30`: today at 21:30 (device-local time)
 * - `date=2026-06-21`: that day, at the current time
 * - `speed=600`: time runs 600 times as fast (a day in 2.4 minutes)
 *
 * The overridden clock runs on from the given moment. On Android the query comes only from a debug build's launch
 * intent (see `MainActivity`), never from a switch the child can see.
 */
class IslandClock private constructor(
    /** The current date and time of the island. */
    val now: () -> ZonedDateTime,
    val overridden: Boolean,
    val speed: Double,
) {
    companion object {
        private val TIME = Regex("""^(\d{1,2}):(\d{2})$""")
        private val DATE = Regex("""^(\d{4})-(\d{2})-(\d{2})$""")

        /** The real clock. */
        val REAL: IslandClock = create()

        /** A clock from the query [search] (with or without a leading `?`), running on [now]. */
        fun create(search: String = "", now: () -> ZonedDateTime = ZonedDateTime::now): IslandClock {
            val params = parse(search)
            val time = TIME.find(params["time"] ?: "")
            val day = DATE.find(params["date"] ?: "")
            // JavaScript's `Number(x) || 1`: empty, malformed and 0 mean normal speed.
            val speed = params["speed"]?.trim()?.toDoubleOrNull()?.takeIf { it != 0.0 && !it.isNaN() } ?: 1.0
            if (time == null && day == null && speed == 1.0) return IslandClock(now, overridden = false, speed = speed)

            val start = now()
            var base = start
            if (day != null) {
                val (year, month, dayOfMonth) = day.destructured
                // Like `setFullYear`, a day past the month's end rolls over into the next month.
                val date = LocalDate.of(year.toInt(), 1, 1).plusMonths(month.toLong() - 1).plusDays(dayOfMonth.toLong() - 1)
                base = date.atTime(base.toLocalTime()).atZone(base.zone)
            }
            if (time != null) {
                val (hours, minutes) = time.destructured
                base = base.toLocalDate().atStartOfDay().plusHours(hours.toLong()).plusMinutes(minutes.toLong()).atZone(base.zone)
            }
            val from = base
            return IslandClock(
                now = {
                    val elapsed = Duration.between(start, now()).toMillis()
                    from.plus(Duration.ofMillis((elapsed * speed).toLong()))
                },
                overridden = true,
                speed = speed,
            )
        }

        /** The first value of each key of a URL query, like `URLSearchParams.get`. */
        private fun parse(search: String): Map<String, String> {
            val result = LinkedHashMap<String, String>()
            for (pair in search.removePrefix("?").split('&')) {
                if (pair.isEmpty()) continue
                val key = decode(pair.substringBefore('='))
                val value = if ('=' in pair) decode(pair.substringAfter('=')) else ""
                result.putIfAbsent(key, value)
            }
            return result
        }

        private fun decode(text: String): String = try {
            URLDecoder.decode(text, "UTF-8")
        } catch (_: IllegalArgumentException) {
            text
        }
    }
}
