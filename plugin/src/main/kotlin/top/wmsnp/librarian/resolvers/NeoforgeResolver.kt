package top.wmsnp.librarian.resolvers

import java.net.URI
import javax.xml.parsers.DocumentBuilderFactory

class NeoforgeResolver {
    private val mavenUrl = "https://maven.neoforged.net/releases/net/neoforged/neoforge/maven-metadata.xml"

    fun fetch(mcVersion: String): String? {
        val prefix = mcVersion.removePrefix("1.")
        return try {
            val connection = URI(mavenUrl).toURL().openConnection()
            val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(connection.getInputStream())
            val nodes = document.getElementsByTagName("version")
            (0 until nodes.length).asSequence().map { nodes.item(it).textContent }.lastOrNull { it.startsWith("$prefix.") }
        } catch (e: Exception) { null }
    }
}