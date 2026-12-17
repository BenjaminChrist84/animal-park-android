package io.github.benjaminchrist84.animalpark.feature.chameleon

import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.ChameleonColor
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.Place
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.Thing
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertTrue

/** Port of the web test "names every colour, place and thing in both languages". */
class ChameleonStringsTest {
    private fun names(folder: String): Map<String, String> {
        val file = File("src/main/res/$folder/strings.xml")
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        return (0 until nodes.length).associate { i ->
            val node = nodes.item(i)
            node.attributes.getNamedItem("name").nodeValue to node.textContent
        }
    }

    @Test
    fun `names every colour, place and thing in both languages`() {
        val keys = ChameleonColor.entries.map { "chameleon_color_${it.id}" } +
            Place.entries.map { "chameleon_place_${it.id}" } +
            Thing.entries.map { "chameleon_thing_${it.id}" }
        for (folder in listOf("values", "values-sv")) {
            val strings = names(folder)
            for (key in keys) assertTrue(!strings[key].isNullOrBlank(), "$folder: $key")
            assertTrue(strings.keys == names("values").keys, "$folder has the same keys as values")
        }
    }
}
