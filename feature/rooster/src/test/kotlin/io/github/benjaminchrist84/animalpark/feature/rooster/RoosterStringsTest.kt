package io.github.benjaminchrist84.animalpark.feature.rooster

import io.github.benjaminchrist84.animalpark.feature.rooster.logic.stringsOf
import kotlin.test.Test
import kotlin.test.assertEquals

class RoosterStringsTest {
    @Test
    fun `both languages have the same texts, and the app knows each of them`() {
        val german = stringsOf("values")
        assertEquals(german.keys, stringsOf("values-sv").keys)
        assertEquals(german.keys, ROOSTER_STRINGS.keys)
        for ((name, id) in ROOSTER_STRINGS) assertEquals(R.string::class.java.getField(name).getInt(null), id, name)
    }
}
