package io.github.benjaminchrist84.animalpark.core.model

/**
 * A child who uses the app. The age is stored as a birth year, so it grows on its own. [challengeMode] tells whether
 * the stands open one by one with stars (GLOSSARY.md: "Challenge mode"); it is on unless grown-ups turn it off.
 */
data class Profile(
    val id: Long,
    val name: String,
    val birthYear: Int,
    val avatar: Avatar,
    val language: Language,
    val challengeMode: Boolean = true,
) {
    fun ageIn(currentYear: Int): Int = ProfileAge.ageFor(birthYear, currentYear)
}

/** Age rules of the profile form. */
object ProfileAge {
    const val MIN_AGE = 4
    const val MAX_AGE = 10

    val range: IntRange = MIN_AGE..MAX_AGE

    fun birthYearFor(age: Int, currentYear: Int): Int = currentYear - age

    fun ageFor(birthYear: Int, currentYear: Int): Int = currentYear - birthYear
}
