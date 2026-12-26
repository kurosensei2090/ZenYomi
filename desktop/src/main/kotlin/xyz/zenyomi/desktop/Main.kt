package xyz.zenyomi.desktop

import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import org.jetbrains.skia.Image
import xyz.zenyomi.desktop.data.DesktopDatabase
import xyz.zenyomi.desktop.ui.DesktopApp

fun main() = application {
    val database = DesktopDatabase()
    val windowState = rememberWindowState(width = 1200.dp, height = 800.dp)
    val windowIcon = remember {
        DesktopDatabase::class.java.getResourceAsStream("/logo.png")?.use { stream ->
            runCatching { BitmapPainter(Image.makeFromEncoded(stream.readBytes()).toComposeImageBitmap()) }.getOrNull()
        }
    }

    Window(
        onCloseRequest = {
            database.close()
            exitApplication()
        },
        state = windowState,
        title = "ZenYomi",
        icon = windowIcon,
    ) {
        DesktopApp(
            isFullscreen = windowState.placement == WindowPlacement.Fullscreen,
            onToggleFullscreen = {
                windowState.placement = if (windowState.placement == WindowPlacement.Fullscreen) {
                    WindowPlacement.Floating
                } else {
                    WindowPlacement.Fullscreen
                }
            },
        )
    }
}
