package io.github.benjaminchrist84.animalpark.feature.dog

import io.github.benjaminchrist84.animalpark.feature.dog.logic.Feeling
import io.github.benjaminchrist84.animalpark.feature.dog.logic.SITUATIONS
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The web's "has every text in German and Swedish" and "texts of a task", on the string resources. */
class DogStringsTest {
    private fun texts(folder: String): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/$folder/strings.xml"))
        val nodes = doc.getElementsByTagName("string")
        return (0 until nodes.length).associate { i ->
            val node = nodes.item(i)
            node.attributes.getNamedItem("name").nodeValue to node.textContent
        }
    }

    private val de = texts("values")
    private val sv = texts("values-sv")

    /** The resource name of a web key: `dog.situation.iceCreamFalls` → `dog_situation_ice_cream_falls`. */
    private fun name(key: String) = key.replace(Regex("[A-Z]")) { "_" + it.value.lowercase() }.replace('.', '_')

    private fun String.format(feeling: String) = replace("%1\$s", feeling)

    @Test
    fun `has every text in German and Swedish`() {
        val keys = listOf("dog.task.face", "dog.correct.dog", "dog.wrong.dog", "dog.correct.situation", "dog.wrong.situation") +
            Feeling.entries.map { "dog.feeling.${it.id}" } +
            SITUATIONS.map { "dog.situation.${it.id}" }
        for (key in keys) {
            assertTrue(!de[name(key)].isNullOrBlank(), key)
            assertTrue(!sv[name(key)].isNullOrBlank(), key)
        }
        assertEquals(de.keys, sv.keys)
        assertEquals(keys.map(::name).toSet(), de.keys)
    }

    @Test
    fun `names the right feeling after an answer`() {
        val sad = de.getValue("dog_feeling_sad")
        assertEquals("traurig", sad)
        assertEquals("Schau mal genau: Der Hund ist traurig.", de.getValue("dog_wrong_dog").format(sad))
        assertEquals("Genau! Der Hund ist traurig.", de.getValue("dog_correct_dog").format(sad))
        assertEquals("Hm, jag tror att man blir rädd då.", sv.getValue("dog_wrong_situation").format(sv.getValue("dog_feeling_scared")))
    }

    @Test
    fun `every situation has its own text`() {
        assertEquals(SITUATIONS.size, SITUATIONS.map { situationTextRes(it.id) }.toSet().size)
    }
}
