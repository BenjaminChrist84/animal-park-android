package io.github.benjaminchrist84.animalpark.feature.beaver

import io.github.benjaminchrist84.animalpark.feature.beaver.logic.BEAVER_PICTURES
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Port of the web test "each picture has a name in both languages", plus every beaver text in both languages. */
class BeaverStringsTest {
    private fun texts(folder: String): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/$folder/strings.xml"))
        val nodes = doc.getElementsByTagName("string")
        return (0 until nodes.length).associate { i ->
            val node = nodes.item(i)
            node.attributes.getNamedItem("name").nodeValue to node.textContent
        }
    }

    @Test
    fun `has every beaver text in both languages`() {
        val de = texts("values")
        val sv = texts("values-sv")
        assertEquals(de.keys, sv.keys)
        for ((key, value) in de) assertTrue(value.isNotBlank() && !sv[key].isNullOrBlank(), key)
        for (picture in BEAVER_PICTURES) assertTrue("beaver_picture_${picture.id}" in de, picture.id)
        assertEquals(25, de.size)
    }
}
