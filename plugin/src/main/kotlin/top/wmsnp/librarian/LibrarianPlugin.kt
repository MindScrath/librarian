package top.wmsnp.librarian

import groovy.lang.Closure
import net.neoforged.moddevgradle.dsl.NeoForgeExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.provider.Property
import org.gradle.api.tasks.SourceSetContainer
import top.wmsnp.librarian.resolvers.ModResolver
import top.wmsnp.librarian.resolvers.ModrinthResolver
import top.wmsnp.librarian.resolvers.NeoforgeResolver
import java.util.Properties
import javax.inject.Inject

class LibrarianPlugin: Plugin<Project> {
    override fun apply(project: Project) {
        val extension = project.extensions.create("librarian", LibrarianExtension::class.java)
        project.afterEvaluate { extension.resolveMod() }
    }
}

abstract class LibrarianExtension @Inject constructor(private val project: Project) {
    abstract val minecraftVersion: Property<String>
    abstract val loader: Property<String>
    abstract val loaderV: Property<String>
    private val mods = mutableListOf<ModDependency>()
    private val resolvers = mutableMapOf<String, ModResolver>()
    private val cacheFile by lazy {
        project.layout.buildDirectory.file("librarian/cache.properties").get().asFile
    }
    val loaderVersion: String get() {
        resolveLoader()
        return loaderV.get()
    }
    fun resolver(name: String, url: String, group: String? = null, action: Any) {
        val resolver = ModResolver(project, url, group)
        when (action) {
            is Function1<*, *> -> {
                @Suppress("UNCHECKED_CAST")
                (action as (ModResolver.() -> Unit)).invoke(resolver)
            }
            is Closure<*> -> {
                action.delegate = resolver
                action.resolveStrategy = Closure.DELEGATE_FIRST
                action.call()
            }
            else -> error("Librarian: Unsupported configuration type: ${action.javaClass.name}")
        }
        resolver(name, resolver)
    }
    fun resolver(name: String, resolver: ModResolver) {
        resolvers[name] = resolver
        project.logger.lifecycle("Librarian: Adding $name repo.")
    }

    fun mod(slug: String, vararg inputs: Any?) {
        val spec = ModSpec()
        val configs = inputs.filterIsInstance<String>().ifEmpty { listOf("localRuntime") }
        inputs.filterNotNull().filter { it !is String }.forEach {
            when (it) {
                is Function1<*, *> -> {
                    @Suppress("UNCHECKED_CAST")
                    (it as (ModSpec.() -> Unit)).invoke(spec)
                }
                is Closure<*> -> {
                    it.delegate = spec
                    it.resolveStrategy = Closure.DELEGATE_FIRST
                    it.call()
                }
                else -> error("Unsupported input type: ${it.javaClass.name}")
            }
        }
        mods += ModDependency(slug, configs, spec.version, spec.resolver)
    }

    internal fun resolveLoader() = withCache { cache ->
        if (loaderV.isPresent) return@withCache
        val mc = minecraftVersion.get()
        val ld = loader.get()
        val key = "${ld}_$mc"
        val version = cache.getProperty(key) ?: NeoforgeResolver().fetch(mc)?.also { cache.setProperty(key, it)}
        if (version != null) {
            loaderV.set(version)
            project.extensions.extraProperties.set("neo_version", version)
            project.logger.lifecycle("Librarian: Resolved $ld -> $version")
        } else project.logger.error("Librarian: Failed to resolve $ld version!")
    }

    internal fun resolveMod() = withCache { cache ->
        val mc = minecraftVersion.get()
        val ld = loader.get()

        mods.forEach {
            val resolver = resolvers[it.resolver] ?: throw IllegalArgumentException("Unknown resolver: ${it.resolver}")
            val key = "${it.slug}_${mc}_${ld}"
            val artifact = resolver.artifact(it.slug, mc, ld).toString()
            val version = it.version ?: (cache.getProperty(key) ?: resolver.resolve(it.slug, mc, ld)?.also { cache.setProperty(key, it) })
            if (version == null) return@forEach project.logger.error("Librarian: Could not find version for ${it.slug}")
            it.configs.forEach { cfg ->
                project.dependencies.add(cfg, resolver.notation(resolver.group(it.slug), artifact, version))
                project.logger.lifecycle("Librarian: Added [${artifact}]($version) to $cfg")
            }
        }
    }
    init {
        minecraftVersion.convention(project.provider { findProperty("minecraft_version") ?: throw IllegalArgumentException("Librarian: minecraft_version is missing!") })
        loader.convention(project.provider { findProperty("loader") ?: "neoforge" })
        loaderV.convention(project.provider { findProperty("neo_version") })
        resolver("modrinth", ModrinthResolver(project))
        setupSourceSets()
        configureNeoForgeRuns()
    }

    data class ModDependency(val slug: String, val configs: List<String>, val version: String?, val resolver: String)
    class ModSpec {
        var version: String? = null
        var resolver: String = "modrinth"
    }
    private fun findProperty(key: String): String? = if (project.hasProperty(key)) project.property(key) as? String else null
    private fun withCache(block: (Properties) -> Unit) {
        val props = Properties().apply { if (cacheFile.exists()) cacheFile.inputStream().use { load(it) } }
        block(props)
        cacheFile.parentFile.mkdirs()
        cacheFile.outputStream().use { props.store(it, "Librarian Cache") }
    }
    private fun setupSourceSets() {
        val sourceSets = project.extensions.getByType(SourceSetContainer::class.java)
        val main = sourceSets.getByName("main")
        project.configurations.run { sourceSets.all { getByName(it.runtimeClasspathConfigurationName).extendsFrom(maybeCreate("localRuntime")) } }
        listOf("client", "server").forEach {
            sourceSets.maybeCreate(it).apply {
                compileClasspath += main.output + main.compileClasspath
                runtimeClasspath += main.output + main.runtimeClasspath
            }
        }
        project.configurations.run {
            listOf("clientRuntimeOnly", "serverRuntimeOnly").forEach { findByName(it)?.extendsFrom(getByName("runtimeOnly")) }
        }
    }
    private fun configureNeoForgeRuns() {
        project.extensions.configure(NeoForgeExtension::class.java) {
            it.runs.all { run ->
                val runName = run.name.lowercase()
                val sourceSets = project.extensions.getByType(SourceSetContainer::class.java)
                if (runName.contains("client")) {
                    sourceSets.findByName("client")?.let { run.sourceSet.set(it) }
                    project.logger.lifecycle("Librarian: Automatically linked run '${run.name}' to 'client' sourceSet.")
                } else if (runName.contains("server")) {
                    sourceSets.findByName("server")?.let { run.sourceSet.set(it) }
                    project.logger.lifecycle("Librarian: Automatically linked run '${run.name}' to 'server' sourceSet.")
                }
            }
        }
    }
}