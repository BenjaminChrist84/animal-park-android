package io.github.benjaminchrist84.animalpark.feature.dog.logic

/**
 * The feelings of the dog's mini-game (web `dog/feelings.js`), in the order the answer faces stand on the
 * screen. [id] is the web's id (texts `dog.feeling.<id>`), [emoji] the face on the answer button.
 */
enum class Feeling(val id: String, val emoji: String) {
    HAPPY("happy", "😄"),
    SAD("sad", "😢"),
    ANGRY("angry", "😠"),
    SCARED("scared", "😨"),
    SURPRISED("surprised", "😮"),
    TIRED("tired", "😴"),
}

/**
 * A short everyday situation with one clear [feeling], kind and never frightening. [scene]: a few pictures
 * shown with the sentence; they never show a face, so they do not give the answer away. [hard]: the feeling
 * has to be worked out a little more (only at the highest step). The sentence is `dog.situation.<id>`.
 */
data class Situation(val id: String, val feeling: Feeling, val scene: List<String>, val hard: Boolean = false)

/** All situations, as in the web app. */
val SITUATIONS: List<Situation> = listOf(
    Situation("present", Feeling.HAPPY, listOf("🐰", "🎁")),
    Situation("birthdayCake", Feeling.HAPPY, listOf("🐻", "🎂")),
    Situation("winsRace", Feeling.HAPPY, listOf("🦊", "🏆")),
    Situation("iceCreamFalls", Feeling.SAD, listOf("🐰", "🍦", "⬇️")),
    Situation("balloonFliesAway", Feeling.SAD, listOf("🐻", "🎈", "☁️")),
    Situation("rainNoPlaying", Feeling.SAD, listOf("🦉", "🌧️", "⚽")),
    Situation("nutTaken", Feeling.ANGRY, listOf("🐿️", "🌰", "✋")),
    Situation("towerKnockedOver", Feeling.ANGRY, listOf("🦫", "🧱", "💥")),
    Situation("queueJumping", Feeling.ANGRY, listOf("🐓", "🚶", "🚶")),
    Situation("thunder", Feeling.SCARED, listOf("🐰", "⛈️")),
    Situation("rustleInTheDark", Feeling.SCARED, listOf("🦔", "🌙", "🌳")),
    Situation("bigDogBarks", Feeling.SCARED, listOf("🐱", "🐕", "💬")),
    Situation("elephantInGarden", Feeling.SURPRISED, listOf("🐰", "🐘", "🌷")),
    Situation("snowInSummer", Feeling.SURPRISED, listOf("🐸", "☀️", "❄️")),
    Situation("frogInBox", Feeling.SURPRISED, listOf("🦉", "📦", "🐸")),
    Situation("playedAllDay", Feeling.TIRED, listOf("🐻", "🌙")),
    Situation("awakeAllNight", Feeling.TIRED, listOf("🐓", "🌙", "⭐")),
    Situation("workedAllDay", Feeling.TIRED, listOf("🐿️", "🌰", "🌰", "🌰")),
    Situation("grandmaVisits", Feeling.HAPPY, listOf("🐰", "👵", "🏡"), hard = true),
    Situation("friendHasNoTime", Feeling.SAD, listOf("🐧", "🧸"), hard = true),
    Situation("scribbledPicture", Feeling.ANGRY, listOf("🐻", "🖼️", "🖍️"), hard = true),
    Situation("kittenInTree", Feeling.SCARED, listOf("🐱", "🌳"), hard = true),
    Situation("cowCrows", Feeling.SURPRISED, listOf("🐓", "🐄", "🎶"), hard = true),
)
