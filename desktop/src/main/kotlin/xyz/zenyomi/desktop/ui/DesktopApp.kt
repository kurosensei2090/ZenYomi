package xyz.zenyomi.desktop.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image as SkiaImage
import xyz.zenyomi.desktop.data.DesktopPaths
import xyz.zenyomi.desktop.data.LocalAnimeEpisode
import xyz.zenyomi.desktop.data.LocalAnimeSeries
import xyz.zenyomi.desktop.data.LocalLibraryScanner
import xyz.zenyomi.desktop.data.LocalMangaChapter
import xyz.zenyomi.desktop.data.LocalMangaSeries
import xyz.zenyomi.desktop.ui.player.DesktopPlayerController
import xyz.zenyomi.desktop.ui.player.DesktopPlayerScreen
import xyz.zenyomi.desktop.ui.reader.DesktopReaderScreen
import java.awt.Desktop
import java.nio.file.Path

private enum class DesktopTab(val label: String) {
    MANGA("Manga"),
    ANIME("Video"),
    SETTINGS("Settings"),
}

private sealed interface ActiveMedia {
    data class Reading(val seriesTitle: String, val chapter: LocalMangaChapter) : ActiveMedia
    data class Watching(val seriesTitle: String, val episode: LocalAnimeEpisode) : ActiveMedia
}

@Composable
fun DesktopApp(
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
) {
    var amoledDark by remember { mutableStateOf(false) }
    var currentTab by remember { mutableStateOf(DesktopTab.MANGA) }
    var activeMedia by remember { mutableStateOf<ActiveMedia?>(null) }

    val colorScheme = remember(amoledDark) {
        if (amoledDark) {
            darkColorScheme(
                background = Color.Black,
                surface = Color.Black,
            )
        } else {
            darkColorScheme()
        }
    }

    val logoBitmap: ImageBitmap? = remember {
        DesktopAppMarker::class.java.getResourceAsStream("/logo.png")?.use { stream ->
            runCatching { SkiaImage.makeFromEncoded(stream.readBytes()).toComposeImageBitmap() }.getOrNull()
        }
    }

    MaterialTheme(colorScheme = colorScheme) {
        Surface(modifier = Modifier.fillMaxSize()) {
            when (val media = activeMedia) {
                is ActiveMedia.Reading -> {
                    DesktopReaderScreen(
                        seriesTitle = media.seriesTitle,
                        chapter = media.chapter,
                        isFullscreen = isFullscreen,
                        onToggleFullscreen = onToggleFullscreen,
                        onBack = { activeMedia = null },
                    )
                }
                is ActiveMedia.Watching -> {
                    DesktopPlayerScreen(
                        seriesTitle = media.seriesTitle,
                        episode = media.episode,
                        onBack = { activeMedia = null },
                    )
                }
                null -> {
                    Row(modifier = Modifier.fillMaxSize()) {
                        NavigationRail(
                            modifier = Modifier.fillMaxHeight(),
                            header = {
                                if (logoBitmap != null) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.padding(vertical = 12.dp),
                                    ) {
                                        Image(
                                            bitmap = logoBitmap,
                                            contentDescription = "ZenYomi Logo",
                                            modifier = Modifier.size(44.dp),
                                        )
                                        Text(
                                            text = "ZenYomi",
                                            style = MaterialTheme.typography.labelMedium,
                                            modifier = Modifier.padding(top = 4.dp),
                                        )
                                    }
                                }
                            },
                        ) {
                            NavigationRailItem(
                                selected = currentTab == DesktopTab.MANGA,
                                onClick = { currentTab = DesktopTab.MANGA },
                                icon = { Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null) },
                                label = { Text(DesktopTab.MANGA.label) },
                            )
                            NavigationRailItem(
                                selected = currentTab == DesktopTab.ANIME,
                                onClick = { currentTab = DesktopTab.ANIME },
                                icon = { Icon(Icons.Default.Movie, contentDescription = null) },
                                label = { Text(DesktopTab.ANIME.label) },
                            )
                            NavigationRailItem(
                                selected = currentTab == DesktopTab.SETTINGS,
                                onClick = { currentTab = DesktopTab.SETTINGS },
                                icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                                label = { Text(DesktopTab.SETTINGS.label) },
                            )
                        }

                        VerticalDivider(modifier = Modifier.fillMaxHeight().padding(vertical = 8.dp))

                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            when (currentTab) {
                                DesktopTab.MANGA -> LocalMangaTab(
                                    onOpenChapter = { seriesTitle, chapter ->
                                        activeMedia = ActiveMedia.Reading(seriesTitle, chapter)
                                    },
                                )
                                DesktopTab.ANIME -> LocalAnimeTab(
                                    onOpenEpisode = { seriesTitle, episode ->
                                        activeMedia = ActiveMedia.Watching(seriesTitle, episode)
                                    },
                                )
                                DesktopTab.SETTINGS -> DesktopSettingsTab(
                                    logoBitmap = logoBitmap,
                                    amoledDark = amoledDark,
                                    onAmoledDarkChange = { amoledDark = it },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private object DesktopAppMarker

@Composable
private fun LocalMangaTab(
    onOpenChapter: (String, LocalMangaChapter) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var seriesList by remember { mutableStateOf<List<LocalMangaSeries>>(emptyList()) }
    var selectedSeries by remember { mutableStateOf<LocalMangaSeries?>(null) }

    fun refresh() {
        scope.launch {
            val scanned = withContext(Dispatchers.IO) { LocalLibraryScanner.scanLocalManga() }
            seriesList = scanned
            if (selectedSeries != null) {
                selectedSeries = scanned.firstOrNull { it.directory == selectedSeries?.directory }
            }
        }
    }

    LaunchedEffect(Unit) { refresh() }

    Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("Local Manga & Comics", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "Folder: ${DesktopPaths.localMangaDir}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { openInFileExplorer(DesktopPaths.localMangaDir) }) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null)
                    Text("Open Folder", modifier = Modifier.padding(start = 6.dp))
                }
                IconButton(onClick = { refresh() }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (seriesList.isEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text("No local manga found", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Place series folders containing .cbz, .zip, or image folders inside ${DesktopPaths.localMangaDir}.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        } else {
            Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(seriesList) { series ->
                        ListItem(
                            headlineContent = { Text(series.title) },
                            supportingContent = { Text("${series.chapters.size} chapters") },
                            modifier = Modifier.clickable { selectedSeries = series },
                        )
                    }
                }
                Column(modifier = Modifier.weight(1.3f)) {
                    val active = selectedSeries ?: seriesList.firstOrNull()
                    if (active != null) {
                        Text(active.title, style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyColumn {
                            items(active.chapters) { chapter ->
                                ListItem(
                                    headlineContent = { Text(chapter.title) },
                                    supportingContent = {
                                        Text(if (chapter.isArchive) "Archive" else "Image Folder")
                                    },
                                    modifier = Modifier.clickable { onOpenChapter(active.title, chapter) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalAnimeTab(
    onOpenEpisode: (String, LocalAnimeEpisode) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var seriesList by remember { mutableStateOf<List<LocalAnimeSeries>>(emptyList()) }
    var selectedSeries by remember { mutableStateOf<LocalAnimeSeries?>(null) }

    fun refresh() {
        scope.launch {
            val scanned = withContext(Dispatchers.IO) { LocalLibraryScanner.scanLocalAnime() }
            seriesList = scanned
            if (selectedSeries != null) {
                selectedSeries = scanned.firstOrNull { it.directory == selectedSeries?.directory }
            }
        }
    }

    LaunchedEffect(Unit) { refresh() }

    Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("Local Videos", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "Folder: ${DesktopPaths.localAnimeDir}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { openInFileExplorer(DesktopPaths.localAnimeDir) }) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null)
                    Text("Open Folder", modifier = Modifier.padding(start = 6.dp))
                }
                IconButton(onClick = { refresh() }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (seriesList.isEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text("No local videos found", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Place series folders containing .mp4, .mkv, .webm, or .avi files inside ${DesktopPaths.localAnimeDir}.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        } else {
            Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(seriesList) { series ->
                        ListItem(
                            headlineContent = { Text(series.title) },
                            supportingContent = { Text("${series.episodes.size} episodes") },
                            modifier = Modifier.clickable { selectedSeries = series },
                        )
                    }
                }
                Column(modifier = Modifier.weight(1.3f)) {
                    val active = selectedSeries ?: seriesList.firstOrNull()
                    if (active != null) {
                        Text(active.title, style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyColumn {
                            items(active.episodes) { episode ->
                                ListItem(
                                    headlineContent = { Text(episode.title) },
                                    supportingContent = { Text("${episode.sizeBytes / (1024 * 1024)} MB") },
                                    modifier = Modifier.clickable { onOpenEpisode(active.title, episode) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopSettingsTab(
    logoBitmap: ImageBitmap?,
    amoledDark: Boolean,
    onAmoledDarkChange: (Boolean) -> Unit,
) {
    val mpvPath = remember { DesktopPlayerController.findMpvExecutable() }

    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (logoBitmap != null) {
                Image(
                    bitmap = logoBitmap,
                    contentDescription = "ZenYomi Logo",
                    modifier = Modifier.size(48.dp),
                )
            }
            Text("ZenYomi Desktop Settings", style = MaterialTheme.typography.headlineSmall)
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Pitch Black AMOLED Dark Mode")
                    Switch(checked = amoledDark, onCheckedChange = onAmoledDarkChange)
                }
                Text("Version: v1.1.2 (Build 183)", style = MaterialTheme.typography.bodySmall)
                Text("OS: ${System.getProperty("os.name")} (${System.getProperty("os.arch")})", style = MaterialTheme.typography.bodySmall)
                Text("Data Directory: ${DesktopPaths.dataDir}", style = MaterialTheme.typography.bodySmall)
                Text(
                    text = "mpv Backend: ${mpvPath?.toString() ?: "Not detected (using system default player)"}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        Button(onClick = { openInFileExplorer(DesktopPaths.dataDir) }) {
            Icon(Icons.Default.FolderOpen, contentDescription = null)
            Text("Open Data Directory", modifier = Modifier.padding(start = 8.dp))
        }
    }
}

private fun openInFileExplorer(path: Path) {
    runCatching {
        if (Desktop.isDesktopSupported()) {
            Desktop.getDesktop().open(path.toFile())
        }
    }
}
