package xyz.zenyomi.desktop.ui.player

import xyz.zenyomi.desktop.data.DesktopPaths
import java.awt.Desktop
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

object DesktopPlayerController {

    fun findMpvExecutable(): Path? {
        val pathEnv = System.getenv("PATH").orEmpty()
        val separator = File.pathSeparator
        val exeName = if (DesktopPaths.isWindows) "mpv.exe" else "mpv"

        for (dir in pathEnv.split(separator)) {
            if (dir.isBlank()) continue
            val candidate = Paths.get(dir, exeName)
            if (Files.isRegularFile(candidate)) return candidate
        }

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

    fun launchPlayback(
        videoPath: Path,
        speed: Float = 1.0f,
        fullscreen: Boolean = false,
    ): Result<String> {
        return runCatching {
            val mpv = findMpvExecutable()
            if (mpv != null) {
                val args = buildList {
                    add(mpv.toAbsolutePath().toString())
                    add("--speed=$speed")
                    if (fullscreen) add("--fullscreen")
                    add(videoPath.toAbsolutePath().toString())
                }
                ProcessBuilder(args)
                    .redirectErrorStream(true)
                    .start()
                "Playing with mpv (${mpv.fileName}) at ${speed}x"
            } else if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(videoPath.toFile())
                "mpv not found on PATH; opened with system default player"
            } else {
                error("No media player available to open ${videoPath.fileName}")
            }
        }
    }
}
