package xyz.zenyomi.desktop.data

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

object DesktopPaths {

    val isWindows: Boolean
        get() = System.getProperty("os.name").orEmpty().lowercase().contains("win")

    val isMac: Boolean
        get() = System.getProperty("os.name").orEmpty().lowercase().contains("mac")

    val dataDir: Path by lazy {
        val userHome = System.getProperty("user.home").orEmpty()
        val dir = when {
            isWindows -> {
                val appData = System.getenv("APPDATA")
                if (!appData.isNullOrBlank()) {
                    Paths.get(appData, "ZenYomi")
                } else {
                    Paths.get(userHome, "AppData", "Roaming", "ZenYomi")
                }
            }
            isMac -> Paths.get(userHome, "Library", "Application Support", "ZenYomi")
            else -> {
                val xdgData = System.getenv("XDG_DATA_HOME")
                if (!xdgData.isNullOrBlank()) {
                    Paths.get(xdgData, "ZenYomi")
                } else {
                    Paths.get(userHome, ".local", "share", "ZenYomi")
                }
            }
        }
        Files.createDirectories(dir)
        dir
    }

    @Volatile
    private var customStorageDir: Path? = null

    val storageDir: Path
        get() = (customStorageDir ?: dataDir).also { Files.createDirectories(it) }

    fun setStorageDirectory(path: Path) {
        val normalized = path.toAbsolutePath()
        Files.createDirectories(normalized)
        Files.createDirectories(normalized.resolve("local"))
        Files.createDirectories(normalized.resolve("localanime"))
        Files.createDirectories(normalized.resolve("extensions"))
        customStorageDir = normalized
    }

    fun initStorageDirectory(rawPath: String?) {
        if (rawPath.isNullOrBlank()) {
            customStorageDir = null
            return
        }
        runCatching {
            val candidate = Paths.get(rawPath.trim()).toAbsolutePath()
            setStorageDirectory(candidate)
        }
    }

    val localMangaDir: Path
        get() = storageDir.resolve("local").also { Files.createDirectories(it) }

    val localAnimeDir: Path
        get() = storageDir.resolve("localanime").also { Files.createDirectories(it) }

    val extensionsDir: Path
        get() = storageDir.resolve("extensions").also { Files.createDirectories(it) }

    val preferencesFile: Path
        get() = dataDir.resolve("preferences.properties")

    val extensionReposFile: Path
        get() = dataDir.resolve("extension_repos.json")

    val customWebSitesFile: Path
        get() = dataDir.resolve("custom_web_sites.json")

    val databaseFile: Path
        get() = dataDir.resolve("zenyomi.db")

    val animeDatabaseFile: Path
        get() = dataDir.resolve("zenyomi_anime.db")
}
