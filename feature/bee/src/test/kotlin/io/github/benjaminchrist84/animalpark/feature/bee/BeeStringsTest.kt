package io.github.benjaminchrist84.animalpark.feature.bee

import io.github.benjaminchrist84.animalpark.feature.bee.logic.EverydayObject
import io.github.benjaminchrist84.animalpark.feature.bee.logic.Picture
import io.github.benjaminchrist84.animalpark.feature.bee.logic.Shape
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertTrue

/** Port of the web test "names every shape, object and picture in both languages". */
class BeeStringsTest {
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
    fun `names every shape, object and picture in both languages`() {
        val keys = Shape.entries.map { "bee_shape_${it.id}" } +
            EverydayObject.entries.map { "bee_object_${it.id}" } +
            Picture.entries.map { "bee_picture_${it.id}" }
        for (folder in listOf("values", "values-sv")) {
            val strings = names(folder)
            for (key in keys) assertTrue(!strings[key].isNullOrBlank(), "$folder: $key")
            assertTrue(strings.keys == names("values").keys, "$folder has the same keys as values")
        }
    }
}
