package io.github.benjaminchrist84.animalpark.core.model

/**
 * The language of a profile: decides all texts, the read-aloud voice and language-dependent content.
 *
 * @property code ISO 639-1 code, also used as the resource qualifier.
 * @property speechLocaleTag BCP 47 tag of the read-aloud voice.
 */
enum class Language(val code: String, val speechLocaleTag: String) {
    DE("de", "de-DE"),
    SV("sv", "sv-SE"),
    ;

    companion object {
        fun fromCode(code: String): Language? = entries.firstOrNull { it.code == code }

        /** Default for a new profile: Swedish when the device language starts with `sv`, otherwise German. */
        fun defaultForDevice(deviceLanguageTag: String): Language =
            if (deviceLanguageTag.lowercase().startsWith("sv")) SV else DE
    }
}
