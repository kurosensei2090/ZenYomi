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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Update
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import tachiyomi.core.common.preference.PreferenceStore
import xyz.zenyomi.desktop.data.DesktopPaths
import xyz.zenyomi.desktop.data.DesktopPreferenceStore
import xyz.zenyomi.desktop.data.LocalAnimeEpisode
import xyz.zenyomi.desktop.data.LocalAnimeSeries
import xyz.zenyomi.desktop.data.LocalLibraryScanner
import xyz.zenyomi.desktop.data.LocalMangaChapter
import xyz.zenyomi.desktop.data.LocalMangaSeries
import xyz.zenyomi.desktop.extension.DesktopExtensionManager
import xyz.zenyomi.desktop.ui.browse.BrowseSubTab
import xyz.zenyomi.desktop.ui.browse.DesktopBrowseScreen
import xyz.zenyomi.desktop.ui.player.DesktopPlayerScreen
import xyz.zenyomi.desktop.ui.reader.DesktopReaderScreen
import xyz.zenyomi.desktop.ui.settings.DesktopSettingsScreen
import xyz.zenyomi.desktop.ui.settings.openPathInExplorer
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import org.jetbrains.skia.Image as SkiaImage

private enum class DesktopTab(val label: String) {
    ANIME("Anime"),
    MANGA("Manga"),
    UPDATES("Updates"),
    HISTORY("History"),
    BROWSE("Browse"),
    MORE("More"),
}

private data class HistoryEntry(
    val title: String,
    val subtitle: String,
    val timestamp: String,
)

private sealed interface ActiveMedia {
    data class Reading(val seriesTitle: String, val chapter: LocalMangaChapter) : ActiveMedia
    data class Watching(val seriesTitle: String, val episode: LocalAnimeEpisode) : ActiveMedia
}

@Composable
fun DesktopApp(
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    preferenceStore: PreferenceStore = remember { DesktopPreferenceStore() },
    extensionManager: DesktopExtensionManager = remember { DesktopExtensionManager() },
) {
    val darkModePref = remember { preferenceStore.getBoolean("dark_mode", true) }
    val darkMode by darkModePref.changes().collectAsState(initial = darkModePref.get())

    val amoledPref = remember { preferenceStore.getBoolean("amoled_dark", false) }
    val amoledDark by amoledPref.changes().collectAsState(initial = amoledPref.get())

    val showLabelsPref = remember { preferenceStore.getBoolean("nav_show_labels", true) }
    val showLabels by showLabelsPref.changes().collectAsState(initial = showLabelsPref.get())

    val incognitoPref = remember { preferenceStore.getBoolean("incognito_mode", false) }
    val incognitoMode by incognitoPref.changes().collectAsState(initial = incognitoPref.get())

    val downloadedOnlyPref = remember { preferenceStore.getBoolean("downloaded_only", false) }
    val downloadedOnly by downloadedOnlyPref.changes().collectAsState(initial = downloadedOnlyPref.get())

    val startTabPref = remember { preferenceStore.getString("start_tab", "MANGA") }
    var currentTab by remember {
        mutableStateOf(
            runCatching { DesktopTab.valueOf(startTabPref.get()) }.getOrDefault(DesktopTab.MANGA),
        )
    }

    var showSettings by remember { mutableStateOf(false) }
    var browseSubTab by remember { mutableStateOf(BrowseSubTab.SOURCES) }
    var activeMedia by remember { mutableStateOf<ActiveMedia?>(null) }
    val historyEntries = remember { mutableStateListOf<HistoryEntry>() }

    val colorScheme = remember(darkMode, amoledDark) {
        when {
            !darkMode -> lightColorScheme()
            amoledDark -> darkColorScheme(background = Color.Black, surface = Color.Black)
            else -> darkColorScheme()
        }
    }

    val logoBitmap: ImageBitmap? = remember {
        DesktopAppMarker::class.java.getResourceAsStream("/logo.png")?.use { stream ->
            runCatching { SkiaImage.makeFromEncoded(stream.readBytes()).toComposeImageBitmap() }.getOrNull()
        }
    }

    fun recordHistory(title: String, subtitle: String) {
        if (!incognitoMode) {
            val now = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
            historyEntries.add(0, HistoryEntry(title = title, subtitle = subtitle, timestamp = now))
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
                            val navItems = listOf(
                                Triple(DesktopTab.ANIME, Icons.Default.Movie, "Anime"),
                                Triple(DesktopTab.MANGA, Icons.AutoMirrored.Filled.MenuBook, "Manga"),
                                Triple(DesktopTab.UPDATES, Icons.Default.Update, "Updates"),
                                Triple(DesktopTab.HISTORY, Icons.Default.History, "History"),
                                Triple(DesktopTab.BROWSE, Icons.Default.Explore, "Browse"),
                                Triple(DesktopTab.MORE, Icons.Default.MoreHoriz, "More"),
                            )
                            navItems.forEach { (tab, icon, label) ->
                                NavigationRailItem(
                                    selected = !showSettings && currentTab == tab,
                                    onClick = {
                                        showSettings = false
                                        currentTab = tab
                                    },
                                    icon = { Icon(icon, contentDescription = label) },
                                    label = if (showLabels) { { Text(label) } } else null,
                                )
                            }
                        }

                        VerticalDivider(modifier = Modifier.fillMaxHeight().padding(vertical = 8.dp))

                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            if (showSettings) {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                    ) {
                                        IconButton(onClick = { showSettings = false }) {
                                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                                        }
                                        Text("Settings", style = MaterialTheme.typography.titleMedium)
                                    }
                                    DesktopSettingsScreen(
                                        preferenceStore = preferenceStore,
                                        logoBitmap = logoBitmap,
                                        onOpenBrowseRepos = {
                                            showSettings = false
                                            browseSubTab = BrowseSubTab.REPOS
                                            currentTab = DesktopTab.BROWSE
                                        },
                                    )
                                }
                            } else {
                                when (currentTab) {
                                    DesktopTab.ANIME -> LocalAnimeTab(
                                        onOpenEpisode = { seriesTitle, episode ->
                                            recordHistory(seriesTitle, episode.title)
                                            activeMedia = ActiveMedia.Watching(seriesTitle, episode)
                                        },
                                    )
                                    DesktopTab.MANGA -> LocalMangaTab(
                                        onOpenChapter = { seriesTitle, chapter ->
                                            recordHistory(seriesTitle, chapter.title)
                                            activeMedia = ActiveMedia.Reading(seriesTitle, chapter)
                                        },
                                    )
                                    DesktopTab.UPDATES -> DesktopUpdatesTab()
                                    DesktopTab.HISTORY -> DesktopHistoryTab(
                                        entries = historyEntries,
                                        onClear = { historyEntries.clear() },
                                    )
                                    DesktopTab.BROWSE -> DesktopBrowseScreen(
                                        extensionManager = extensionManager,
                                        initialSubTab = browseSubTab,
                                        onOpenLocalManga = { currentTab = DesktopTab.MANGA },
                                        onOpenLocalAnime = { currentTab = DesktopTab.ANIME },
                                    )
                                    DesktopTab.MORE -> DesktopMoreTab(
                                        logoBitmap = logoBitmap,
                                        downloadedOnly = downloadedOnly,
                                        onDownloadedOnlyChange = { downloadedOnlyPref.set(it) },
                                        incognitoMode = incognitoMode,
                                        onIncognitoModeChange = { incognitoPref.set(it) },
                                        onOpenSettings = { showSettings = true },
                                        onOpenDataStorage = { openPathInExplorer(DesktopPaths.dataDir) },
                                    )
                                }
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
    var query by remember { mutableStateOf("") }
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

    val filtered = remember(seriesList, query) {
        if (query.isBlank()) seriesList else seriesList.filter { it.title.contains(query, ignoreCase = true) }
    }

    Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("Manga Library", style = MaterialTheme.typography.headlineSmall)
                Text("Folder: ${DesktopPaths.localMangaDir}", style = MaterialTheme.typography.bodySmall)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search manga...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                )
                OutlinedButton(onClick = { openPathInExplorer(DesktopPaths.localMangaDir) }) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null)
                    Text("Open Folder", modifier = Modifier.padding(start = 6.dp))
                }
                IconButton(onClick = { refresh() }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (filtered.isEmpty()) {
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
                    items(filtered) { series ->
                        ListItem(
                            headlineContent = { Text(series.title) },
                            supportingContent = { Text("${series.chapters.size} chapters") },
                            modifier = Modifier.clickable { selectedSeries = series },
                        )
                    }
                }
                Column(modifier = Modifier.weight(1.3f)) {
                    val active = selectedSeries ?: filtered.firstOrNull()
                    if (active != null) {
                        Text(active.title, style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyColumn {
                            items(active.chapters) { chapter ->
                                ListItem(
                                    headlineContent = { Text(chapter.title) },
                                    supportingContent = { Text(if (chapter.isArchive) "Archive" else "Image Folder") },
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
    var query by remember { mutableStateOf("") }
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

    val filtered = remember(seriesList, query) {
        if (query.isBlank()) seriesList else seriesList.filter { it.title.contains(query, ignoreCase = true) }
    }

    Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("Anime & Video Library", style = MaterialTheme.typography.headlineSmall)
                Text("Folder: ${DesktopPaths.localAnimeDir}", style = MaterialTheme.typography.bodySmall)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search videos...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                )
                OutlinedButton(onClick = { openPathInExplorer(DesktopPaths.localAnimeDir) }) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null)
                    Text("Open Folder", modifier = Modifier.padding(start = 6.dp))
                }
                IconButton(onClick = { refresh() }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (filtered.isEmpty()) {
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
                    items(filtered) { series ->
                        ListItem(
                            headlineContent = { Text(series.title) },
                            supportingContent = { Text("${series.episodes.size} episodes") },
                            modifier = Modifier.clickable { selectedSeries = series },
                        )
                    }
                }
                Column(modifier = Modifier.weight(1.3f)) {
                    val active = selectedSeries ?: filtered.firstOrNull()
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
private fun DesktopUpdatesTab() {
    Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
        Text("Updates", style = MaterialTheme.typography.headlineSmall)
        Spacer(modifier = Modifier.height(16.dp))
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("No recent updates", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "New chapters and episodes from your library or user-installed desktop plugins will appear here.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun DesktopHistoryTab(
    entries: List<HistoryEntry>,
    onClear: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("History", style = MaterialTheme.typography.headlineSmall)
            if (entries.isNotEmpty()) {
                OutlinedButton(onClick = onClear) {
                    Text("Clear")
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        if (entries.isEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Nothing read or watched recently.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(20.dp),
                )
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(entries) { entry ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        ListItem(
                            headlineContent = { Text(entry.title) },
                            supportingContent = { Text(entry.subtitle) },
                            trailingContent = { Text(entry.timestamp, style = MaterialTheme.typography.bodySmall) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopMoreTab(
    logoBitmap: ImageBitmap?,
    downloadedOnly: Boolean,
    onDownloadedOnlyChange: (Boolean) -> Unit,
    incognitoMode: Boolean,
    onIncognitoModeChange: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDataStorage: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(bottom = 12.dp),
            ) {
                if (logoBitmap != null) {
                    Image(
                        bitmap = logoBitmap,
                        contentDescription = "ZenYomi Logo",
                        modifier = Modifier.size(48.dp),
                    )
                }
                Column {
                    Text("ZenYomi", style = MaterialTheme.typography.headlineSmall)
                    Text("v1.1.2 (Build 183) • Desktop", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            ListItem(
                headlineContent = { Text("Downloaded only") },
                supportingContent = { Text("Filter library to local & downloaded items only") },
                leadingContent = { Icon(Icons.Default.CloudDownload, contentDescription = null) },
                trailingContent = { Switch(checked = downloadedOnly, onCheckedChange = onDownloadedOnlyChange) },
                modifier = Modifier.clickable { onDownloadedOnlyChange(!downloadedOnly) },
            )
        }
        item {
            ListItem(
                headlineContent = { Text("Incognito mode") },
                supportingContent = { Text("Pause reading and watch history") },
                leadingContent = { Icon(Icons.Default.VisibilityOff, contentDescription = null) },
                trailingContent = { Switch(checked = incognitoMode, onCheckedChange = onIncognitoModeChange) },
                modifier = Modifier.clickable { onIncognitoModeChange(!incognitoMode) },
            )
        }
        item {
            ListItem(
                headlineContent = { Text("Download queue") },
                supportingContent = { Text("No active downloads") },
                leadingContent = { Icon(Icons.Default.CloudDownload, contentDescription = null) },
            )
        }
        item {
            ListItem(
                headlineContent = { Text("Categories") },
                supportingContent = { Text("Organize anime and manga into categories") },
                leadingContent = { Icon(Icons.Default.Category, contentDescription = null) },
            )
        }
        item {
            ListItem(
                headlineContent = { Text("Statistics") },
                supportingContent = { Text("Local reading & watching summary") },
                leadingContent = { Icon(Icons.Default.BarChart, contentDescription = null) },
            )
        }
        item {
            ListItem(
                headlineContent = { Text("Data and storage") },
                supportingContent = { Text(DesktopPaths.dataDir.toString()) },
                leadingContent = { Icon(Icons.Default.Storage, contentDescription = null) },
                modifier = Modifier.clickable(onClick = onOpenDataStorage),
            )
        }
        item {
            ListItem(
                headlineContent = { Text("Settings") },
                supportingContent = { Text("General, Appearance, Reader, Player, Tracking, Browse, Security") },
                leadingContent = { Icon(Icons.Default.Settings, contentDescription = null) },
                modifier = Modifier.clickable(onClick = onOpenSettings),
            )
        }
        item {
            ListItem(
                headlineContent = { Text("About") },
                supportingContent = { Text("ZenYomi v1.1.2 (Build 183) • github.com/kurosensei2090/ZenYomi") },
                leadingContent = { Icon(Icons.Default.Info, contentDescription = null) },
                modifier = Modifier.clickable(onClick = onOpenSettings),
            )
        }
    }
}
