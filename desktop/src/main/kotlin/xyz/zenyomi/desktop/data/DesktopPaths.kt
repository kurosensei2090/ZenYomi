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

    val localMangaDir: Path by lazy {
        dataDir.resolve("local").also { Files.createDirectories(it) }
    }

    val localAnimeDir: Path by lazy {
        dataDir.resolve("localanime").also { Files.createDirectories(it) }
    }

    val extensionsDir: Path by lazy {
        dataDir.resolve("extensions").also { Files.createDirectories(it) }
    }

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
