package io.github.benjaminchrist84.animalpark.feature.frog

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertTrue

/** Port of the web test "has every frog text in both languages". */
class FrogStringsTest {
    private fun texts(folder: String): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/$folder/strings.xml"))
        val nodes = doc.getElementsByTagName("string")
        return (0 until nodes.length).associate { i ->
            val node = nodes.item(i)
            node.attributes.getNamedItem("name").nodeValue to node.textContent
        }
    }

    @Test
    fun `has every frog text in both languages`() {
        val de = texts("values")
        val sv = texts("values-sv")
        val keys = de.keys.filter { it.startsWith("frog_") }
        assertTrue(keys.size >= 12)
        for (key in keys) assertTrue(!sv[key].isNullOrBlank(), key)
        assertTrue(sv.keys == de.keys, "values-sv has the same keys as values")
        val required = listOf(
            "frog_intro", "frog_listen", "frog_yourTurn", "frog_wrong", "frog_grown", "frog_done",
            "frog_listenAgain", "frog_mutedHint", "frog_progress", "frog_frog", "frog_result_perfect", "frog_result_done",
        )
        for (key in required) assertTrue(!de[key].isNullOrBlank(), key)
    }
}
