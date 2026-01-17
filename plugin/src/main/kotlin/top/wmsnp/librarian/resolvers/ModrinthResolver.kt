package top.wmsnp.librarian.resolvers

import com.google.gson.JsonParser
import org.gradle.api.Project
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

class ModrinthResolver(project: Project): ModResolver(project, "https://api.modrinth.com/maven", "maven.modrinth") {
    private val client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()

    override fun resolve(slug: String, mcVersion: String, loader: String): String? {
        val params = mapOf("loaders" to "[\"$loader\"]", "game_versions" to "[\"$mcVersion\"]", "include_changelog" to "false")
        val queryString = params.map { (k, v) -> "$k=${URLEncoder.encode(v, "UTF-8")}" }.joinToString("&")
        val url = "https://api.modrinth.com/v2/project/$slug/version?$queryString"
        val request = HttpRequest.newBuilder().uri(URI.create(url)).header("User-Agent", "Librarian/1.0.0 (wmsnp/contact@wmsnp.top)").GET().build()
        return runCatching {
            client.send(request, HttpResponse.BodyHandlers.ofString()).takeIf { it.statusCode() == 200 }?.body()?.let {
                JsonParser.parseString(it).asJsonArray.takeIf { it.size() > 0 }?.get(0)?.asJsonObject?.get("id")?.asString
            }
        }.getOrNull()
    }
}