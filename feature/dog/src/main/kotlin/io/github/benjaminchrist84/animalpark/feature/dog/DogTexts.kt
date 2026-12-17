package io.github.benjaminchrist84.animalpark.feature.dog

import androidx.annotation.StringRes
import io.github.benjaminchrist84.animalpark.feature.dog.logic.DogFeedbackAbout
import io.github.benjaminchrist84.animalpark.feature.dog.logic.DogTask
import io.github.benjaminchrist84.animalpark.feature.dog.logic.DogTaskKind
import io.github.benjaminchrist84.animalpark.feature.dog.logic.Feeling
import io.github.benjaminchrist84.animalpark.feature.dog.logic.Situation

/** The name of a feeling (web `dog.feeling.<id>`). */
@get:StringRes
val Feeling.nameRes: Int
    get() = when (this) {
        Feeling.HAPPY -> R.string.dog_feeling_happy
        Feeling.SAD -> R.string.dog_feeling_sad
        Feeling.ANGRY -> R.string.dog_feeling_angry
        Feeling.SCARED -> R.string.dog_feeling_scared
        Feeling.SURPRISED -> R.string.dog_feeling_surprised
        Feeling.TIRED -> R.string.dog_feeling_tired
    }

/** The sentence of a situation (web `dog.situation.<id>`). */
@get:StringRes
val Situation.textRes: Int
    get() = situationTextRes(id)

@StringRes
internal fun situationTextRes(id: String): Int = when (id) {
    "present" -> R.string.dog_situation_present
    "birthdayCake" -> R.string.dog_situation_birthday_cake
    "winsRace" -> R.string.dog_situation_wins_race
    "iceCreamFalls" -> R.string.dog_situation_ice_cream_falls
    "balloonFliesAway" -> R.string.dog_situation_balloon_flies_away
    "rainNoPlaying" -> R.string.dog_situation_rain_no_playing
    "nutTaken" -> R.string.dog_situation_nut_taken
    "towerKnockedOver" -> R.string.dog_situation_tower_knocked_over
    "queueJumping" -> R.string.dog_situation_queue_jumping
    "thunder" -> R.string.dog_situation_thunder
    "rustleInTheDark" -> R.string.dog_situation_rustle_in_the_dark
    "bigDogBarks" -> R.string.dog_situation_big_dog_barks
    "elephantInGarden" -> R.string.dog_situation_elephant_in_garden
    "snowInSummer" -> R.string.dog_situation_snow_in_summer
    "frogInBox" -> R.string.dog_situation_frog_in_box
    "playedAllDay" -> R.string.dog_situation_played_all_day
    "awakeAllNight" -> R.string.dog_situation_awake_all_night
    "workedAllDay" -> R.string.dog_situation_worked_all_day
    "grandmaVisits" -> R.string.dog_situation_grandma_visits
    "friendHasNoTime" -> R.string.dog_situation_friend_has_no_time
    "scribbledPicture" -> R.string.dog_situation_scribbled_picture
    "kittenInTree" -> R.string.dog_situation_kitten_in_tree
    "cowCrows" -> R.string.dog_situation_cow_crows
    else -> error("No text for situation $id")
}

/** The prompt of a task (web `promptKey`). */
@get:StringRes
val DogTask.promptRes: Int
    get() = if (kind == DogTaskKind.FACE) R.string.dog_task_face else situation!!.textRes

@get:StringRes
val DogFeedbackAbout.correctRes: Int
    get() = if (this == DogFeedbackAbout.DOG) R.string.dog_correct_dog else R.string.dog_correct_situation

@get:StringRes
val DogFeedbackAbout.wrongRes: Int
    get() = if (this == DogFeedbackAbout.DOG) R.string.dog_wrong_dog else R.string.dog_wrong_situation
