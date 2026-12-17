package io.github.benjaminchrist84.animalpark.core.data

import java.time.Clock
import java.time.LocalDate

/** The current calendar year; injectable so age logic can be tested. */
fun interface YearClock {
    fun currentYear(): Int
}

class SystemYearClock(private val clock: Clock = Clock.systemDefaultZone()) : YearClock {
    override fun currentYear(): Int = LocalDate.now(clock).year
}
