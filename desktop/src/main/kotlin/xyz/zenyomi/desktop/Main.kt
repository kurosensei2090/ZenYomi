package xyz.zenyomi.desktop

import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import javafx.application.Platform
import org.jetbrains.skia.Image
import xyz.zenyomi.desktop.data.DesktopDatabase
import xyz.zenyomi.desktop.data.DesktopPaths
import xyz.zenyomi.desktop.ui.DesktopApp
import xyz.zenyomi.desktop.ui.components.DesktopTitleBar
import xyz.zenyomi.desktop.ui.player.DesktopPlayerRegistry
import java.io.PrintWriter
import java.io.StringWriter
import java.nio.file.Files
import java.time.Instant

private fun recordStartupError(throwable: Throwable) {
    runCatching {
        val sw = StringWriter()
        PrintWriter(sw).use { pw -> throwable.printStackTrace(pw) }
        val logFile = DesktopPaths.dataDir.resolve("startup-error.log")
        val content = "[${Instant.now()}]\n$sw\n"
        Files.writeString(logFile, content)
    }
}

fun main() {
    Thread.setDefaultUncaughtExceptionHandler { _, throwable ->
        recordStartupError(throwable)
        throwable.printStackTrace()
    }

    try {
        application {
            val database = remember { DesktopDatabase() }
            val windowState = rememberWindowState(width = 1200.dp, height = 800.dp)
            val windowIcon = remember {
                DesktopDatabase::class.java.getResourceAsStream("/logo.png")?.use { stream ->
                    runCatching { BitmapPainter(Image.makeFromEncoded(stream.readBytes()).toComposeImageBitmap()) }.getOrNull()
                }
            }

            fun closeApp() {
                runCatching { DesktopPlayerRegistry.disposeActivePlayer() }
                runCatching { Platform.exit() }
                runCatching { database.close() }
                exitApplication()
            }

            Window(
                onCloseRequest = ::closeApp,
                state = windowState,
                title = "ZenYomi",
                icon = windowIcon,
                undecorated = true,
                transparent = true,
            ) {
                DesktopApp(
                    isFullscreen = windowState.placement == WindowPlacement.Fullscreen,
                    isMaximized = windowState.placement == WindowPlacement.Maximized,
                    onToggleFullscreen = {
                        windowState.placement = if (windowState.placement == WindowPlacement.Fullscreen) {
                            WindowPlacement.Floating
                        } else {
                            WindowPlacement.Fullscreen
                        }
                    },
                    titleBar = { logoBitmap ->
                        DesktopTitleBar(
                            logoBitmap = logoBitmap,
                            title = "ZenYomi",
                            isMaximized = windowState.placement == WindowPlacement.Maximized,
                            onMinimize = { windowState.isMinimized = true },
                            onToggleMaximize = {
                                windowState.placement = if (windowState.placement == WindowPlacement.Maximized) {
                                    WindowPlacement.Floating
                                } else {
                                    WindowPlacement.Maximized
                                }
                            },
                            onClose = ::closeApp,
                        )
                    },
                )
            }
        }
    } catch (t: Throwable) {
        recordStartupError(t)
        throw t
    }
}
