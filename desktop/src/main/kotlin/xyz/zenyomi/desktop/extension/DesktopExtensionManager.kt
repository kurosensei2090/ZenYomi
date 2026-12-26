package xyz.zenyomi.desktop.extension

import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.source.Source
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import xyz.zenyomi.desktop.data.DesktopPaths
import java.net.URLClassLoader
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.ServiceLoader
import kotlin.io.path.extension
import kotlin.io.path.isRegularFile
import kotlin.io.path.name

@Serializable
data class DesktopExtensionRepo(
    val baseUrl: String,
    val name: String,
)

data class DesktopExtensionPlugin(
    val jarPath: Path,
    val fileName: String,
    val mangaSources: List<Source>,
    val animeSources: List<AnimeSource>,
    val loadError: String? = null,
)

class DesktopExtensionManager(
    private val extensionsDir: Path = DesktopPaths.extensionsDir,
    private val reposFile: Path = DesktopPaths.extensionReposFile,
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    fun loadRepos(): List<DesktopExtensionRepo> {
        if (!Files.isRegularFile(reposFile)) return emptyList()
        return runCatching {
            json.decodeFromString<List<DesktopExtensionRepo>>(Files.readString(reposFile))
        }.getOrDefault(emptyList())
    }

    fun addRepo(url: String): Result<List<DesktopExtensionRepo>> = runCatching {
        val trimmed = url.trim().trimEnd('/')
        require(trimmed.startsWith("https://") || trimmed.startsWith("http://")) {
            "Repository URL must start with https:// or http://"
        }
        val current = loadRepos().toMutableList()
        if (current.none { it.baseUrl.equals(trimmed, ignoreCase = true) }) {
            val host = runCatching { java.net.URI(trimmed).host }.getOrNull().orEmpty().ifBlank { trimmed }
            current.add(DesktopExtensionRepo(baseUrl = trimmed, name = host))
            saveRepos(current)
        }
        current
    }

    fun removeRepo(baseUrl: String): List<DesktopExtensionRepo> {
        val updated = loadRepos().filterNot { it.baseUrl == baseUrl }
        saveRepos(updated)
        return updated
    }

    private fun saveRepos(repos: List<DesktopExtensionRepo>) {
        Files.createDirectories(reposFile.parent)
        Files.writeString(reposFile, json.encodeToString(repos))
    }

    fun scanPlugins(): List<DesktopExtensionPlugin> {
        if (!Files.isDirectory(extensionsDir)) return emptyList()
        return Files.list(extensionsDir).use { stream ->
            stream
                .filter { it.isRegularFile() && it.extension.equals("jar", ignoreCase = true) }
                .sorted(compareBy { it.name.lowercase() })
                .map { loadJarPlugin(it) }
                .toList()
        }
    }

    fun installJar(sourceJar: Path): Result<DesktopExtensionPlugin> = runCatching {
        require(Files.isRegularFile(sourceJar) && sourceJar.extension.equals("jar", ignoreCase = true)) {
            "Please select a valid .jar plugin file"
        }
        Files.createDirectories(extensionsDir)
        val target = extensionsDir.resolve(sourceJar.fileName)
        Files.copy(sourceJar, target, StandardCopyOption.REPLACE_EXISTING)
        loadJarPlugin(target)
    }

    fun removePlugin(jarPath: Path): Boolean {
        return Files.deleteIfExists(jarPath)
    }

    private fun loadJarPlugin(jarPath: Path): DesktopExtensionPlugin {
        return try {
            val loader = URLClassLoader(arrayOf(jarPath.toUri().toURL()), this::class.java.classLoader)
            val mangaSources = ServiceLoader.load(Source::class.java, loader).toList()
            val animeSources = ServiceLoader.load(AnimeSource::class.java, loader).toList()
            DesktopExtensionPlugin(
                jarPath = jarPath,
                fileName = jarPath.name,
                mangaSources = mangaSources,
                animeSources = animeSources,
            )
        } catch (t: Throwable) {
            DesktopExtensionPlugin(
                jarPath = jarPath,
                fileName = jarPath.name,
                mangaSources = emptyList(),
                animeSources = emptyList(),
                loadError = t.message ?: "Failed to load plugin JAR",
            )
        }
    }
}
