@file:Suppress("ktlint:standard:filename")

package io.github.benjaminchrist84.animalpark.core.speech

/** What voice selection needs to know about an installed voice (pure, so it can be tested on the JVM). */
data class VoiceCandidate(
    val name: String,
    /** BCP 47 tag of the voice, e.g. `de-DE`. */
    val localeTag: String,
    val requiresNetwork: Boolean,
    val quality: Int,
    val notInstalled: Boolean = false,
)

/**
 * Picks the voice for [targetTag] (e.g. `sv-SE`). Only voices of the same language qualify, so a text is
 * never read with a voice of another language. Prefers the exact region, then offline voices, then quality.
 * Returns `null` when no voice of the language is installed: the app then stays silent.
 */
fun selectVoice(candidates: List<VoiceCandidate>, targetTag: String): VoiceCandidate? {
    val (language, region) = splitTag(targetTag)
    return candidates
        .filter { !it.notInstalled && splitTag(it.localeTag).first == language }
        .sortedWith(
            compareByDescending<VoiceCandidate> { splitTag(it.localeTag).second == region }
                .thenBy { it.requiresNetwork }
                .thenByDescending { it.quality }
                .thenBy { it.name },
        )
        .firstOrNull()
}

private fun splitTag(tag: String): Pair<String, String> {
    val parts = tag.replace('_', '-').split('-')
    return parts[0].lowercase() to parts.getOrElse(1) { "" }.uppercase()
}
