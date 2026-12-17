package io.github.benjaminchrist84.animalpark.feature.rooster.logic

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** Ports of the web tests "timePhrase" and "prompts" (`rooster.test.js`), with the app's string resources. */
class TimePhraseTest {
    private val cases = listOf(
        Triple(3 to 0, "drei Uhr", "klockan tre"),
        Triple(1 to 0, "ein Uhr", "klockan ett"),
        Triple(12 to 0, "zwölf Uhr", "klockan tolv"),
        Triple(2 to 30, "halb drei", "halv tre"),
        Triple(12 to 30, "halb eins", "halv ett"),
        Triple(11 to 30, "halb zwölf", "halv tolv"),
        Triple(3 to 15, "Viertel nach drei", "kvart över tre"),
        Triple(2 to 45, "Viertel vor drei", "kvart i tre"),
        Triple(12 to 45, "Viertel vor eins", "kvart i ett"),
        Triple(3 to 5, "fünf nach drei", "fem över tre"),
        Triple(3 to 10, "zehn nach drei", "tio över tre"),
        Triple(3 to 20, "zwanzig nach drei", "tjugo över tre"),
        Triple(2 to 25, "fünf vor halb drei", "fem i halv tre"),
        Triple(2 to 35, "fünf nach halb drei", "fem över halv tre"),
        Triple(2 to 40, "zwanzig vor drei", "tjugo i tre"),
        Triple(2 to 50, "zehn vor drei", "tio i tre"),
        Triple(11 to 55, "fünf vor zwölf", "fem i tolv"),
        Triple(3 to 17, "17 Minuten nach drei", "17 minuter över tre"),
        Triple(3 to 43, "17 Minuten vor vier", "17 minuter i fyra"),
    )

    @Test
    fun `says every kind of time in German and Swedish`() {
        for ((time, german, swedish) in cases) {
            val (hour, minute) = time
            assertEquals(german, timePhrase(de, timeOf(hour, minute)), "$hour:$minute")
            assertEquals(swedish, timePhrase(sv, timeOf(hour, minute)), "$hour:$minute")
        }
    }

    @Test
    fun `drops klockan inside a Swedish sentence`() {
        assertEquals("tre", timePhrase(sv, timeOf(3, 0), PhraseForm.SENTENCE))
        assertEquals("ein Uhr", timePhrase(de, timeOf(1, 0), PhraseForm.SENTENCE))
        assertEquals("halv tre", timePhrase(sv, timeOf(2, 30), PhraseForm.SENTENCE))
    }

    @Test
    fun `has a phrase for every minute of the dial in both languages`() {
        for (total in 0 until DIAL_MINUTES) {
            for (t in listOf(de, sv)) {
                for (form in PhraseForm.entries) {
                    val phrase = timePhrase(t, total, form)
                    assertFalse(Regex("""[{}%]|time\.""").containsMatchIn(phrase), "$total: $phrase")
                }
            }
        }
    }

    @Test
    fun `prompts say the time the child must find or set`() {
        val set = SetClockTask(later = false, time = timeOf(2, 30), start = 0, stepMinutes = 30, answer = timeOf(2, 30))
        assertEquals("Stell die Uhr auf halb drei.", promptOf(de, set))
        assertEquals("Ställ klockan på tre.", promptOf(sv, set.copy(time = timeOf(3, 0), answer = timeOf(3, 0))))
        val find = ReadTask(ReadKind.FIND_CLOCK, timeOf(3, 15), listOf(timeOf(3, 15)), timeOf(3, 15))
        assertEquals("Vilken klocka visar att klockan är kvart över tre?", promptOf(sv, find))
        val after = NeighbourTask(after = true, activity = Activity.BREAKFAST, options = emptyList(), answer = Activity.KINDERGARTEN)
        assertEquals("Frühstück! Und was mache ich danach?", promptOf(de, after))
        val wrong = SetClockTask(later = false, time = timeOf(4, 45), start = 0, stepMinutes = 15, answer = timeOf(4, 45))
        assertEquals("Schau mal, so ist es Viertel vor fünf.", wrongText(de, wrong))
    }

    @Test
    fun `labels answers in words, as digital times, pictures or times of day`() {
        val words = ReadTask(ReadKind.NAME_TIME, timeOf(3, 0), listOf(timeOf(3, 0)), timeOf(3, 0))
        assertEquals("klockan tre", optionLabel(sv, words, timeOf(3, 0)))
        val digital = words.copy(kind = ReadKind.NAME_DIGITAL)
        assertEquals("3:00", optionLabel(sv, digital, timeOf(3, 0)))
        val day = WhenTask(Activity.SLEEP, DayPart.entries, DayPart.NIGHT)
        assertEquals("nachts", optionLabel(de, day, DayPart.NIGHT))
        assertEquals("Sova", optionLabel(sv, day, Activity.SLEEP))
        assertEquals("Schau mal, das hier passt.", wrongText(de, day))
    }
}
