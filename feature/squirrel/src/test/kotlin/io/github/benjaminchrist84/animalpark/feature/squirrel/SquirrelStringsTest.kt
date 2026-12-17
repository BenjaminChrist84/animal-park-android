package io.github.benjaminchrist84.animalpark.feature.squirrel

import io.github.benjaminchrist84.animalpark.feature.squirrel.logic.SquirrelGroup
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Port of the web test "has every squirrel text in both languages, and a name for every group". */
class SquirrelStringsTest {
    private fun texts(folder: String): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/$folder/strings.xml"))
        val nodes = doc.getElementsByTagName("string")
        return (0 until nodes.length).associate { i ->
            val node = nodes.item(i)
            node.attributes.getNamedItem("name").nodeValue to node.textContent
        }
    }

    @Test
    fun `has every squirrel text in both languages, and a name for every group`() {
        val de = texts("values")
        val sv = texts("values-sv")
        val keys = de.keys.filter { it.startsWith("squirrel_") }
        assertTrue(keys.size > 20)
        for (key in keys) assertTrue(!sv[key].isNullOrBlank(), key)
        assertEquals(de.keys, sv.keys, "values-sv has the same keys as values")
        for (group in SquirrelGroup.entries) assertTrue(!de["squirrel_group_${group.id}"].isNullOrBlank(), group.id)
        val required = listOf(
            "squirrel_task_sort",
            "squirrel_task_order",
            "squirrel_task_orderBigFirst",
            "squirrel_task_orderReal",
            "squirrel_task_odd",
            "squirrel_odd_right",
            "squirrel_odd_wrong",
            "squirrel_pickFirst",
        )
        for (key in required) assertTrue(!de[key].isNullOrBlank(), key)
        // The group name goes into these sentences.
        for (texts in listOf(de, sv)) {
            assertTrue("%1\$s" in texts.getValue("squirrel_odd_right"))
            assertTrue("%1\$s" in texts.getValue("squirrel_odd_wrong"))
        }
    }
}
