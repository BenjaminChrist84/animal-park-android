package io.github.benjaminchrist84.animalpark.feature.rooster.logic

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** The rooster's texts of a resource folder (`values`, `values-sv`), formatted as Android does. */
internal fun stringsOf(folder: String): Map<String, String> {
    val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/$folder/strings.xml"))
    val nodes = doc.getElementsByTagName("string")
    return (0 until nodes.length).associate { i ->
        val node = nodes.item(i)
        node.attributes.getNamedItem("name").nodeValue to node.textContent.replace("\\'", "'").replace("\\\"", "\"")
    }
}

internal fun textsOf(folder: String): RoosterTexts {
    val strings = stringsOf(folder)
    return RoosterTexts { key, args ->
        val text = requireNotNull(strings[resourceNameOf(key)]) { "$folder has no ${resourceNameOf(key)}" }
        if (args.isEmpty()) text else String.format(text, *args)
    }
}

internal val de = textsOf("values")
internal val sv = textsOf("values-sv")
