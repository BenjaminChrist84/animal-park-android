package io.github.benjaminchrist84.animalpark.core.world3d

import android.os.SystemClock
import io.github.benjaminchrist84.animalpark.core.world3d.daylight.DayNight
import io.github.benjaminchrist84.animalpark.core.world3d.daylight.IslandClock

/**
 * Day and night on the island follow the device's clock (web `daylight.js`, `daynight.js`). This is the one clock
 * of the process: the island's light and the music's night arrangement both read it.
 */
object IslandDaylight {
    /** The island's clock: the real one, unless a debug build overrides it ([useDebugClock]). */
    @Volatile
    var clock: IslandClock = IslandClock.REAL
        private set

    @Volatile
    private var night: Pair<Long, Boolean>? = null

    /**
     * Debug builds only: runs the island on a clock set by [query], in the web's URL form, for example
     * `time=21:30&speed=60` (see [IslandClock]).
     */
    fun useDebugClock(query: String) {
        clock = IslandClock.create(query)
        night = null
    }

    /**
     * Evening and night, when the lamps are on (for the softer night music; web `world.isNight`). The web reads the
     * island's blended light; this reads the clock, so it is also right while the island is not shown. Safe to call
     * from any thread; the answer is cached for a few seconds.
     */
    fun isNight(): Boolean {
        val now = SystemClock.elapsedRealtime()
        val cacheMs = if (clock.speed > 1) FAST_CACHE_MS else CACHE_MS
        night?.let { (at, value) -> if (now - at < cacheMs) return value }
        val value = DayNight.daylightNow(clock).lightsOn > 0.5
        night = now to value
        return value
    }

    private const val CACHE_MS = 10_000L
    private const val FAST_CACHE_MS = 100L
}
