package io.github.benjaminchrist84.animalpark.feature.rooster.logic

/**
 * The rooster's texts by their web translation key (`rooster.day.after`, `time.half` …) in one language.
 * Placeholders are positional: `{minutes}` comes before `{hour}`; every other text has at most one.
 * The app reads them from string resources (`rooster_…`), the tests from the resource files.
 */
fun interface RoosterTexts {
    fun text(key: String, vararg args: Any): String
}

/** The string resource name of a web translation key: `time.half` → `rooster_time_half`. */
fun resourceNameOf(key: String): String = (if (key.startsWith("time.")) "rooster.$key" else key).replace('.', '_')

/** How a time is said: [LABEL] stands alone, as on an answer button ("klockan tre"); [SENTENCE] is inside a sentence. */
enum class PhraseForm { LABEL, SENTENCE }

/**
 * How [total] is said (web `timePhrase`). German and Swedish follow the same patterns; the words are in the texts.
 *
 * ```
 * minutes  German                 Swedish
 * 3:00     drei Uhr               klockan tre (in a sentence: tre)
 * 3:05     fünf nach drei         fem över tre
 * 3:15     Viertel nach drei      kvart över tre
 * 3:25     fünf vor halb vier     fem i halv fyra
 * 3:30     halb vier              halv fyra
 * 3:35     fünf nach halb vier    fem över halv fyra
 * 3:40     zwanzig vor vier       tjugo i fyra
 * 3:45     Viertel vor vier       kvart i fyra
 * 3:17     17 Minuten nach drei   17 minuter över tre
 * ```
 */
fun timePhrase(t: RoosterTexts, total: Int, form: PhraseForm = PhraseForm.LABEL): String {
    val hour = hourOf(total)
    val minute = minuteOf(total)
    fun word(h: Int) = t.text("time.hour.$h")
    val next = word(hourOf(total + 60))
    val now = word(hour)
    fun minutes(m: Int) = t.text("time.minutes.$m")

    return when {
        minute == 0 -> {
            val h = if (hour == 1) t.text("time.oclockOne") else now
            t.text(if (form == PhraseForm.LABEL) "time.oclockLabel" else "time.oclock", h)
        }
        minute == 30 -> t.text("time.half", next)
        minute == 15 -> t.text("time.quarterPast", now)
        minute == 45 -> t.text("time.quarterTo", next)
        minute == 25 -> t.text("time.beforeHalf", minutes(5), next)
        minute == 35 -> t.text("time.afterHalf", minutes(5), next)
        minute in listOf(5, 10, 20) -> t.text("time.past", minutes(minute), now)
        minute in listOf(40, 50, 55) -> t.text("time.to", minutes(60 - minute), next)
        minute < 30 -> t.text("time.minutesPast", minute.toString(), now)
        else -> t.text("time.minutesTo", (60 - minute).toString(), next)
    }
}

fun activityName(t: RoosterTexts, activity: Activity): String = t.text("rooster.activity.${activity.id}")

fun partName(t: RoosterTexts, part: DayPart): String = t.text("rooster.part.${part.id}")

/** The words the rooster says for a task (web `promptOf`). */
fun promptOf(t: RoosterTexts, task: RoosterTask): String = when (task) {
    is WhenTask -> t.text(task.promptKey, activityName(t, task.activity))
    is NeighbourTask -> t.text(task.promptKey, activityName(t, task.activity))
    is ReadTask -> when (task.kind) {
        ReadKind.FIND_CLOCK -> t.text(task.promptKey, timePhrase(t, task.time, PhraseForm.SENTENCE))
        ReadKind.FIND_DIGITAL -> t.text(task.promptKey, digitalTime(task.time))
        else -> t.text(task.promptKey)
    }
    is SetClockTask -> t.text(task.promptKey, timePhrase(t, task.time, PhraseForm.SENTENCE))
    is OrderTask, is CompareTask -> t.text(task.promptKey)
}

/** What the rooster says after a wrong answer: it shows and names the right one. */
fun wrongText(t: RoosterTexts, task: RoosterTask): String = if (task.variant == RoosterVariant.DAY) {
    t.text("rooster.wrong.day")
} else {
    t.text("rooster.wrong.time", timePhrase(t, task.answer as Int, PhraseForm.SENTENCE))
}

/** How an answer is written on its button (pictures and clocks are drawn by the view). */
fun optionLabel(t: RoosterTexts, task: ChoiceTask, value: Any): String = when {
    value is DayPart -> partName(t, value)
    value is Activity -> activityName(t, value)
    task is ReadTask && task.labelsInWords -> timePhrase(t, value as Int, PhraseForm.LABEL)
    else -> digitalTime(value as Int)
}
