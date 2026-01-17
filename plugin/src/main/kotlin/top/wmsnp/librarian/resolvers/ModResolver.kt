package top.wmsnp.librarian.resolvers

import org.gradle.api.Project
import org.gradle.api.artifacts.repositories.MavenArtifactRepository
import java.net.URI

open class ModResolver(val project: Project, val baseUrl: String, val group: String?) {
    var versionFilter: (versions: List<String>, mc: String, loader: String) -> String? = { v, _, _ ->  v.lastOrNull() }
    var notation: (group: String, artifact: String, version: String) -> String = {g, a, v -> "$g:$a:$v" }
    var metadataUrl: (group: String, artifact: String) -> String = { g, a -> "${baseUrl.removeSuffix("/")}/${g.replace('.', '/')}/$a/maven-metadata.xml" }
    var artifact: (slug: String, mc: String, loader: String) -> Any = { slug, _, _ ->
        val parts = slug.split(":")
        if (parts.size > 1) parts[1] else slug
    }
    fun group(slug: String): String {
        val parts = slug.split(":")
        return if (parts.size > 1) parts[0] else (group ?: error("No group provided for $slug"))
    }
    open fun resolve(slug: String, mcVersion: String, loader: String): String? {
        val artifact = artifact(slug, mcVersion, loader).toString()
        val metadataUrl = metadataUrl(group(slug), artifact)
        return try {
            val connection = URI(metadataUrl).toURL().openConnection()
            val document = javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(connection.getInputStream())
            val nodes = document.getElementsByTagName("version")
            val allVersions = (0 until nodes.length).asSequence().map { nodes.item(it).textContent }.toList()
            val targetVersion = versionFilter(allVersions, mcVersion, loader)
            targetVersion
        } catch (e: Exception) {
            project.logger.error("Librarian: Failed to resolve $artifact from $metadataUrl")
            null
        }
    }
    init {
        val repos = project.repositories
        if (!repos.any { it is MavenArtifactRepository && it.url.toString().trimEnd('/') == baseUrl }) {
            if (group != null) project.afterEvaluate {
                repos.exclusiveContent {
                    it.forRepository { repos.maven { it.url = URI.create(baseUrl) } }
                    it.filter { it.includeGroup(group) }
                }
            } else repos.maven {
                it.url = URI.create(baseUrl)
                it.metadataSources {
                    it.mavenPom()
                    it.artifact()
                }
            }
        }
    }
}