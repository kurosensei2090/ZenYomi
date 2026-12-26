package xyz.zenyomi.desktop.ui.player

import xyz.zenyomi.desktop.data.DesktopPaths
import java.awt.Desktop
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

object DesktopPlayerController {

    fun findMpvExecutable(): Path? {
        val exeName = if (DesktopPaths.isWindows) "mpv.exe" else "mpv"
        findOnPath(exeName)?.let { return it }

        val commonPaths = when {
            DesktopPaths.isWindows -> listOf(
                Paths.get("C:\\Program Files\\mpv\\mpv.exe"),
                Paths.get("C:\\Program Files (x86)\\mpv\\mpv.exe"),
                Paths.get(System.getProperty("user.home").orEmpty(), "scoop\\shims\\mpv.exe"),
            )
            DesktopPaths.isMac -> listOf(
                Paths.get("/opt/homebrew/bin/mpv"),
                Paths.get("/usr/local/bin/mpv"),
                Paths.get("/Applications/mpv.app/Contents/MacOS/mpv"),
            )
            else -> listOf(
                Paths.get("/usr/bin/mpv"),
                Paths.get("/usr/local/bin/mpv"),
            )
        }
        return commonPaths.firstOrNull { Files.isRegularFile(it) }
    }

    fun findVlcExecutable(): Path? {
        val exeName = if (DesktopPaths.isWindows) "vlc.exe" else "vlc"
        findOnPath(exeName)?.let { return it }

        val commonPaths = when {
            DesktopPaths.isWindows -> listOf(
                Paths.get("C:\\Program Files\\VideoLAN\\VLC\\vlc.exe"),
                Paths.get("C:\\Program Files (x86)\\VideoLAN\\VLC\\vlc.exe"),
            )
            DesktopPaths.isMac -> listOf(
                Paths.get("/Applications/VLC.app/Contents/MacOS/VLC"),
                Paths.get("/opt/homebrew/bin/vlc"),
                Paths.get("/usr/local/bin/vlc"),
            )
            else -> listOf(
                Paths.get("/usr/bin/vlc"),
                Paths.get("/usr/local/bin/vlc"),
            )
        }
        return commonPaths.firstOrNull { Files.isRegularFile(it) }
    }

    private fun findOnPath(exeName: String): Path? {
        val pathEnv = System.getenv("PATH").orEmpty()
        for (dir in pathEnv.split(File.pathSeparator)) {
            if (dir.isBlank()) continue
            val candidate = Paths.get(dir, exeName)
            if (Files.isRegularFile(candidate)) return candidate
        }
        return null
    }

    fun launchMpvPlayback(
        videoPath: Path,
        speed: Float = 1.0f,
        fullscreen: Boolean = false,
    ): Result<String> = runCatching {
        val mpv = findMpvExecutable() ?: error("mpv is not installed")
        val args = buildList {
            add(mpv.toAbsolutePath().toString())
            add("--speed=$speed")
            if (fullscreen) add("--fullscreen")
            add(videoPath.toAbsolutePath().toString())
        }
        ProcessBuilder(args).redirectErrorStream(true).start()
        "Playing with mpv (${mpv.fileName}) at ${speed}x"
    }

    fun launchVlcPlayback(
        videoPath: Path,
        speed: Float = 1.0f,
        fullscreen: Boolean = false,
    ): Result<String> = runCatching {
        val vlc = findVlcExecutable() ?: error("VLC is not installed")
        val args = buildList {
            add(vlc.toAbsolutePath().toString())
            add("--rate=$speed")
            if (fullscreen) add("--fullscreen")
            add(videoPath.toAbsolutePath().toString())
        }
        ProcessBuilder(args).redirectErrorStream(true).start()
        "Playing with VLC (${vlc.fileName}) at ${speed}x"
    }

    fun launchPlayback(
        videoPath: Path,
        speed: Float = 1.0f,
        fullscreen: Boolean = false,
        preferredBackend: String = "AUTO",
    ): Result<String> {
        return runCatching {
            when (preferredBackend.uppercase()) {
                "MPV" -> launchMpvPlayback(videoPath, speed, fullscreen).getOrThrow()
                "VLC" -> launchVlcPlayback(videoPath, speed, fullscreen).getOrThrow()
                "SYSTEM" -> {
                    if (Desktop.isDesktopSupported()) {
                        Desktop.getDesktop().open(videoPath.toFile())
                        "Opened with system default player"
                    } else {
                        error("No media player available to open ${videoPath.fileName}")
                    }
                }
                else -> {
                    val mpv = findMpvExecutable()
                    val vlc = findVlcExecutable()
                    when {
                        mpv != null -> launchMpvPlayback(videoPath, speed, fullscreen).getOrThrow()
                        vlc != null -> launchVlcPlayback(videoPath, speed, fullscreen).getOrThrow()
                        Desktop.isDesktopSupported() -> {
                            Desktop.getDesktop().open(videoPath.toFile())
                            "mpv/VLC not found; opened with system default player"
                        }
                        else -> error("No media player available to open ${videoPath.fileName}")
                    }
                }
            }
        }
    }
}
