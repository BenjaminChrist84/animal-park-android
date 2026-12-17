package io.github.benjaminchrist84.animalpark.feature.penguin

import io.github.benjaminchrist84.animalpark.feature.penguin.logic.Arrow
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.RefKind
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.Relation
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.Thing
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Port of the web test "has every text in German and Swedish". */
class PenguinStringsTest {
    private fun texts(folder: String): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/$folder/strings.xml"))
        val nodes = doc.getElementsByTagName("string")
        return (0 until nodes.length).associate { i ->
            val node = nodes.item(i)
            node.attributes.getNamedItem("name").nodeValue to node.textContent
        }
    }

    @Test
    fun `has every text in German and Swedish`() {
        val de = texts("values")
        val sv = texts("values-sv")
        assertEquals(de.keys, sv.keys, "values-sv has the same keys as values")
        val keys = Relation.entries.map { "penguin_where_${it.id}" } +
            Thing.entries.flatMap { listOf("penguin_thing_${it.id}", "penguin_name_${it.id}") } +
            RefKind.entries.map { "penguin_ref_${it.id}" } +
            Arrow.entries.map { "penguin_path_arrow_${it.id}" } +
            listOf(
                "penguin_where_wrong", "penguin_praise_1", "penguin_praise_2", "penguin_praise_3",
                "penguin_path_task", "penguin_path_next", "penguin_path_go", "penguin_path_undo", "penguin_path_cards",
                "penguin_path_empty", "penguin_path_full", "penguin_path_water", "penguin_path_short", "penguin_path_hint",
                "penguin_path_goal", "penguin_result_pathPerfect", "penguin_result_pathDone",
            )
        for (key in keys) {
            assertTrue(!de[key].isNullOrBlank(), key)
            assertTrue(!sv[key].isNullOrBlank(), key)
        }
        for (relation in Relation.entries) {
            for (texts in listOf(de, sv)) {
                val prompt = texts.getValue("penguin_where_${relation.id}")
                assertTrue("%1\$s" in prompt && "%2\$s" in prompt, prompt)
            }
        }
    }
}
