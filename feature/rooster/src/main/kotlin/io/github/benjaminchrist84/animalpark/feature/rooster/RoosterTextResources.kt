package io.github.benjaminchrist84.animalpark.feature.rooster

import io.github.benjaminchrist84.animalpark.core.i18n.LocalizedStrings
import io.github.benjaminchrist84.animalpark.core.model.Language
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.RoosterTexts
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.resourceNameOf

/** The rooster's texts in [language], read from its string resources. */
internal fun roosterTexts(strings: LocalizedStrings, language: Language): RoosterTexts = RoosterTexts { key, args ->
    val id = requireNotNull(ROOSTER_STRINGS[resourceNameOf(key)]) { "No string for $key" }
    strings.get(language, id, *args)
}

/** Every string resource of the rooster's game by name (kept explicit so resource shrinking sees them). */
internal val ROOSTER_STRINGS: Map<String, Int> = mapOf(
    "rooster_crow" to R.string.rooster_crow,
    "rooster_intro_day" to R.string.rooster_intro_day,
    "rooster_intro_read" to R.string.rooster_intro_read,
    "rooster_intro_set" to R.string.rooster_intro_set,
    "rooster_day_order" to R.string.rooster_day_order,
    "rooster_day_when2" to R.string.rooster_day_when2,
    "rooster_day_when4" to R.string.rooster_day_when4,
    "rooster_day_after" to R.string.rooster_day_after,
    "rooster_day_before" to R.string.rooster_day_before,
    "rooster_day_earlier" to R.string.rooster_day_earlier,
    "rooster_day_later" to R.string.rooster_day_later,
    "rooster_day_notYet" to R.string.rooster_day_notYet,
    "rooster_activity_wakeUp" to R.string.rooster_activity_wakeUp,
    "rooster_activity_breakfast" to R.string.rooster_activity_breakfast,
    "rooster_activity_kindergarten" to R.string.rooster_activity_kindergarten,
    "rooster_activity_lunch" to R.string.rooster_activity_lunch,
    "rooster_activity_play" to R.string.rooster_activity_play,
    "rooster_activity_dinner" to R.string.rooster_activity_dinner,
    "rooster_activity_bath" to R.string.rooster_activity_bath,
    "rooster_activity_sleep" to R.string.rooster_activity_sleep,
    "rooster_part_morning" to R.string.rooster_part_morning,
    "rooster_part_noon" to R.string.rooster_part_noon,
    "rooster_part_evening" to R.string.rooster_part_evening,
    "rooster_part_night" to R.string.rooster_part_night,
    "rooster_read_findClock" to R.string.rooster_read_findClock,
    "rooster_read_findDigital" to R.string.rooster_read_findDigital,
    "rooster_read_nameTime" to R.string.rooster_read_nameTime,
    "rooster_read_hourLater" to R.string.rooster_read_hourLater,
    "rooster_set_time" to R.string.rooster_set_time,
    "rooster_set_later" to R.string.rooster_set_later,
    "rooster_set_confirm" to R.string.rooster_set_confirm,
    "rooster_hand_hour" to R.string.rooster_hand_hour,
    "rooster_hand_minute" to R.string.rooster_hand_minute,
    "rooster_praise_1" to R.string.rooster_praise_1,
    "rooster_praise_2" to R.string.rooster_praise_2,
    "rooster_praise_3" to R.string.rooster_praise_3,
    "rooster_wrong_time" to R.string.rooster_wrong_time,
    "rooster_wrong_day" to R.string.rooster_wrong_day,
    "rooster_time_hour_1" to R.string.rooster_time_hour_1,
    "rooster_time_hour_2" to R.string.rooster_time_hour_2,
    "rooster_time_hour_3" to R.string.rooster_time_hour_3,
    "rooster_time_hour_4" to R.string.rooster_time_hour_4,
    "rooster_time_hour_5" to R.string.rooster_time_hour_5,
    "rooster_time_hour_6" to R.string.rooster_time_hour_6,
    "rooster_time_hour_7" to R.string.rooster_time_hour_7,
    "rooster_time_hour_8" to R.string.rooster_time_hour_8,
    "rooster_time_hour_9" to R.string.rooster_time_hour_9,
    "rooster_time_hour_10" to R.string.rooster_time_hour_10,
    "rooster_time_hour_11" to R.string.rooster_time_hour_11,
    "rooster_time_hour_12" to R.string.rooster_time_hour_12,
    "rooster_time_oclockOne" to R.string.rooster_time_oclockOne,
    "rooster_time_oclock" to R.string.rooster_time_oclock,
    "rooster_time_oclockLabel" to R.string.rooster_time_oclockLabel,
    "rooster_time_half" to R.string.rooster_time_half,
    "rooster_time_quarterPast" to R.string.rooster_time_quarterPast,
    "rooster_time_quarterTo" to R.string.rooster_time_quarterTo,
    "rooster_time_past" to R.string.rooster_time_past,
    "rooster_time_to" to R.string.rooster_time_to,
    "rooster_time_beforeHalf" to R.string.rooster_time_beforeHalf,
    "rooster_time_afterHalf" to R.string.rooster_time_afterHalf,
    "rooster_time_minutesPast" to R.string.rooster_time_minutesPast,
    "rooster_time_minutesTo" to R.string.rooster_time_minutesTo,
    "rooster_time_minutes_5" to R.string.rooster_time_minutes_5,
    "rooster_time_minutes_10" to R.string.rooster_time_minutes_10,
    "rooster_time_minutes_20" to R.string.rooster_time_minutes_20,
)
