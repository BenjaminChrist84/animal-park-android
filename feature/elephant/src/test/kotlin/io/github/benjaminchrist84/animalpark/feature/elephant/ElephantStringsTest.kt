package io.github.benjaminchrist84.animalpark.feature.elephant

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertTrue

/** Port of the web test "has every elephant text in both languages". */
class ElephantStringsTest {
    private fun texts(folder: String): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/$folder/strings.xml"))
        val nodes = doc.getElementsByTagName("string")
        return (0 until nodes.length).associate { i ->
            val node = nodes.item(i)
            node.attributes.getNamedItem("name").nodeValue to node.textContent
        }
    }

    @Test
    fun `has every elephant text in both languages`() {
        val de = texts("values")
        val sv = texts("values-sv")
        val keys = de.keys.filter { it.startsWith("elephant_") }
        assertTrue(keys.size > 10)
        for (key in keys) assertTrue(!sv[key].isNullOrBlank(), key)
        assertTrue(sv.keys == de.keys, "values-sv has the same keys as values")
        val required = listOf(
            "elephant_task_memory",
            "elephant_task_look",
            "elephant_task_missing",
            "elephant_result_memoryStar",
            "elephant_result_memoryTry",
            "elephant_mistake_seenCard",
            "elephant_mistake_seenPartner",
            "elephant_boardProgress",
            "elephant_nextBoard",
        )
        for (key in required) assertTrue(!de[key].isNullOrBlank(), key)
    }
}
