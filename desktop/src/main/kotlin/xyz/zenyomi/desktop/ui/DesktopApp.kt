package xyz.zenyomi.desktop.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Update
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import xyz.zenyomi.desktop.ui.components.DesktopTitleBar
import xyz.zenyomi.desktop.ui.components.GlassFilterPill
import xyz.zenyomi.desktop.ui.components.GlassSearchField
import xyz.zenyomi.desktop.ui.components.GlassSurface
import xyz.zenyomi.desktop.ui.customweb.DesktopCustomWebSitesScreen
import xyz.zenyomi.desktop.ui.onboarding.DesktopOnboardingScreen
import xyz.zenyomi.desktop.ui.player.DesktopPlayerScreen
import xyz.zenyomi.desktop.ui.reader.DesktopReaderScreen
import xyz.zenyomi.desktop.ui.settings.DesktopSettingsScreen
import xyz.zenyomi.desktop.ui.settings.SettingsCategory
import xyz.zenyomi.desktop.ui.settings.openPathInExplorer
import xyz.zenyomi.desktop.ui.theme.DesktopAppTheme
import xyz.zenyomi.desktop.ui.theme.ZenYomiDesktopTheme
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
    isMaximized: Boolean = false,
    onToggleFullscreen: () -> Unit,
    titleBar: (@Composable (ImageBitmap?) -> Unit)? = null,
    preferenceStore: PreferenceStore = remember { DesktopPreferenceStore() },
    extensionManager: DesktopExtensionManager = remember { DesktopExtensionManager() },
) {
    val themePref = remember { preferenceStore.getString("app_theme", DesktopAppTheme.DEFAULT.name) }
    val themeName by themePref.changes().collectAsState(initial = themePref.get())
    val appTheme = remember(themeName) {
        runCatching { DesktopAppTheme.valueOf(themeName) }.getOrDefault(DesktopAppTheme.DEFAULT)
    }

    val darkModePref = remember { preferenceStore.getBoolean("dark_mode", true) }
    val darkMode by darkModePref.changes().collectAsState(initial = darkModePref.get())

    val amoledPref = remember { preferenceStore.getBoolean("amoled_dark", false) }
    val amoledDark by amoledPref.changes().collectAsState(initial = amoledPref.get())

    val columnsPref = remember { preferenceStore.getInt("library_columns", 4) }
    val libraryColumns by columnsPref.changes().collectAsState(initial = columnsPref.get())

    val showBadgesPref = remember { preferenceStore.getBoolean("library_show_badges", true) }
    val showBadges by showBadgesPref.changes().collectAsState(initial = showBadgesPref.get())

    val playerDefaultSpeedPref = remember { preferenceStore.getFloat("player_default_speed", 1.0f) }
    val playerDefaultSpeed by playerDefaultSpeedPref.changes().collectAsState(initial = playerDefaultSpeedPref.get())

    val onboardingCompletePref = remember { preferenceStore.getBoolean("onboarding_complete", false) }
    val onboardingComplete by onboardingCompletePref.changes().collectAsState(initial = onboardingCompletePref.get())

    val storageDirPref = remember { preferenceStore.getString("base_storage_dir", DesktopPaths.dataDir.toString()) }
    val configuredStorageDir by storageDirPref.changes().collectAsState(initial = storageDirPref.get())
    LaunchedEffect(configuredStorageDir) {
        DesktopPaths.initStorageDirectory(configuredStorageDir)
    }

    val showLabelsPref = remember { preferenceStore.getBoolean("nav_show_labels", true) }
    val showLabels by showLabelsPref.changes().collectAsState(initial = showLabelsPref.get())

    val floatingGlassNavPref = remember { preferenceStore.getBoolean("floating_glass_nav", true) }
    val floatingGlassNav by floatingGlassNavPref.changes().collectAsState(initial = floatingGlassNavPref.get())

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
    var initialSettingsCategory by remember { mutableStateOf(SettingsCategory.GENERAL) }
    var showCustomWebSites by remember { mutableStateOf(false) }
    var browseSubTab by remember { mutableStateOf(BrowseSubTab.SOURCES) }
    var activeMedia by remember { mutableStateOf<ActiveMedia?>(null) }
    val historyEntries = remember { mutableStateListOf<HistoryEntry>() }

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

    ZenYomiDesktopTheme(
        theme = appTheme,
        isDark = darkMode,
        isAmoled = amoledDark,
    ) {
        val windowCornerRadius by animateDpAsState(
            targetValue = if (isFullscreen || isMaximized) 0.dp else 16.dp,
            animationSpec = tween(durationMillis = 180),
        )
        val windowShape = RoundedCornerShape(windowCornerRadius)
        Surface(
            shape = windowShape,
            border = if (isFullscreen || isMaximized) {
                null
            } else {
                BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            },
            modifier = Modifier.fillMaxSize().clip(windowShape),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (!isFullscreen) {
                    titleBar?.invoke(logoBitmap)
                }
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (!onboardingComplete) {
                        DesktopOnboardingScreen(
                            preferenceStore = preferenceStore,
                            logoBitmap = logoBitmap,
                            onComplete = { onboardingCompletePref.set(true) },
                        )
                    } else when (val media = activeMedia) {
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
                        defaultSpeed = playerDefaultSpeed,
                        isFullscreen = isFullscreen,
                        onToggleFullscreen = onToggleFullscreen,
                        onBack = { activeMedia = null },
                    )
                }
                null -> {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.Top,
                    ) {
                        val navItems = listOf(
                            Triple(DesktopTab.ANIME, Icons.Default.Movie, "Anime"),
                            Triple(DesktopTab.MANGA, Icons.AutoMirrored.Filled.MenuBook, "Manga"),
                            Triple(DesktopTab.UPDATES, Icons.Default.Update, "Updates"),
                            Triple(DesktopTab.HISTORY, Icons.Default.History, "History"),
                            Triple(DesktopTab.BROWSE, Icons.Default.Explore, "Browse"),
                            Triple(DesktopTab.MORE, Icons.Default.MoreHoriz, "More"),
                        )

                        if (floatingGlassNav) {
                            GlassSurface(
                                isDark = darkMode,
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier
                                    .padding(start = 12.dp, top = 12.dp, end = 4.dp)
                                    .width(72.dp)
                                    .wrapContentHeight(),
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
                                ) {
                                    if (logoBitmap != null) {
                                        Image(
                                            bitmap = logoBitmap,
                                            contentDescription = "ZenYomi Logo",
                                            modifier = Modifier.size(36.dp),
                                        )
                                        Text(
                                            text = "ZenYomi",
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
                                        )
                                    }
                                    navItems.forEach { (tab, icon, label) ->
                                        val isSelected = !showSettings && !showCustomWebSites && currentTab == tab
                                        val pillColor by animateColorAsState(
                                            targetValue = if (isSelected) {
                                                MaterialTheme.colorScheme.secondaryContainer
                                            } else {
                                                Color.Transparent
                                            },
                                            animationSpec = tween(durationMillis = 150),
                                        )
                                        val iconColor by animateColorAsState(
                                            targetValue = if (isSelected) {
                                                MaterialTheme.colorScheme.onSecondaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            animationSpec = tween(durationMillis = 150),
                                        )
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable {
                                                    showSettings = false
                                                    showCustomWebSites = false
                                                    currentTab = tab
                                                }
                                                .padding(vertical = 4.dp),
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .width(48.dp)
                                                    .height(28.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(pillColor),
                                            ) {
                                                Icon(
                                                    imageVector = icon,
                                                    contentDescription = label,
                                                    tint = iconColor,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                            if (showLabels) {
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isSelected) {
                                                        MaterialTheme.colorScheme.onSurface
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                    maxLines = 1,
                                                    modifier = Modifier.padding(top = 2.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            NavigationRail(
                                modifier = Modifier.fillMaxHeight(),
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                header = {
                                    if (logoBitmap != null) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.padding(vertical = 12.dp),
                                        ) {
                                            Image(
                                                bitmap = logoBitmap,
                                                contentDescription = "ZenYomi Logo",
                                                modifier = Modifier.size(40.dp),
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
                                navItems.forEach { (tab, icon, label) ->
                                    NavigationRailItem(
                                        selected = !showSettings && !showCustomWebSites && currentTab == tab,
                                        onClick = {
                                            showSettings = false
                                            showCustomWebSites = false
                                            currentTab = tab
                                        },
                                        icon = { Icon(icon, contentDescription = label) },
                                        label = if (showLabels) { { Text(label) } } else null,
                                    )
                                }
                            }
                            VerticalDivider(modifier = Modifier.fillMaxHeight().padding(vertical = 8.dp))
                        }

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
                                        initialCategory = initialSettingsCategory,
                                        onOpenBrowseRepos = {
                                            showSettings = false
                                            browseSubTab = BrowseSubTab.REPOS
                                            currentTab = DesktopTab.BROWSE
                                        },
                                    )
                                }
                            } else if (showCustomWebSites) {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                    ) {
                                        IconButton(onClick = { showCustomWebSites = false }) {
                                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                                        }
                                        Text("Custom Web Sites", style = MaterialTheme.typography.titleMedium)
                                    }
                                    DesktopCustomWebSitesScreen()
                                }
                            } else {
                                when (currentTab) {
                                    DesktopTab.ANIME -> LocalAnimeTab(
                                        storageKey = configuredStorageDir,
                                        columns = libraryColumns,
                                        showBadges = showBadges,
                                        isDark = darkMode,
                                        floatingGlass = floatingGlassNav,
                                        onOpenEpisode = { seriesTitle, episode ->
                                            recordHistory(seriesTitle, episode.title)
                                            activeMedia = ActiveMedia.Watching(seriesTitle, episode)
                                        },
                                    )
                                    DesktopTab.MANGA -> LocalMangaTab(
                                        storageKey = configuredStorageDir,
                                        columns = libraryColumns,
                                        showBadges = showBadges,
                                        isDark = darkMode,
                                        floatingGlass = floatingGlassNav,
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
                                        isDark = darkMode,
                                        onOpenLocalManga = { currentTab = DesktopTab.MANGA },
                                        onOpenLocalAnime = { currentTab = DesktopTab.ANIME },
                                    )
                                    DesktopTab.MORE -> DesktopMoreTab(
                                        logoBitmap = logoBitmap,
                                        downloadedOnly = downloadedOnly,
                                        onDownloadedOnlyChange = { downloadedOnlyPref.set(it) },
                                        incognitoMode = incognitoMode,
                                        onIncognitoModeChange = { incognitoPref.set(it) },
                                        onOpenCustomWebSites = { showCustomWebSites = true },
                                        onOpenSettings = {
                                            initialSettingsCategory = SettingsCategory.GENERAL
                                            showSettings = true
                                        },
                                        onOpenAbout = {
                                            initialSettingsCategory = SettingsCategory.ABOUT
                                            showSettings = true
                                        },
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
    }
}

private object DesktopAppMarker

@Composable
private fun LibraryCoverCard(
    title: String,
    count: Int,
    showBadge: Boolean,
    isSelected: Boolean,
    coverBitmap: ImageBitmap?,
    fallbackIcon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .aspectRatio(2f / 3f)
            .clip(RoundedCornerShape(10.dp))
            .border(
                width = if (isSelected) 2.dp else 0.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = RoundedCornerShape(10.dp),
            )
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick),
    ) {
        if (coverBitmap != null) {
            Image(
                bitmap = coverBitmap,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = fallbackIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(48.dp).align(Alignment.Center),
            )
        }

        if (showBadge) {
            Surface(
                color = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
            ) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f)),
                    ),
                )
                .padding(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun LocalMangaTab(
    storageKey: String,
    columns: Int,
    showBadges: Boolean,
    isDark: Boolean,
    floatingGlass: Boolean,
    onOpenChapter: (String, LocalMangaChapter) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var archivesOnly by remember { mutableStateOf(false) }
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

    LaunchedEffect(storageKey) { refresh() }

    val filtered = remember(seriesList, query, archivesOnly) {
        seriesList
            .filter { query.isBlank() || it.title.contains(query, ignoreCase = true) }
            .filter { !archivesOnly || it.chapters.any { ch -> ch.isArchive } }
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
                GlassSearchField(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Search manga...",
                    isDark = isDark,
                    modifier = Modifier.size(width = 240.dp, height = 42.dp),
                )
                GlassFilterPill(
                    selected = !archivesOnly,
                    label = "All",
                    icon = Icons.AutoMirrored.Filled.MenuBook,
                    isDark = isDark,
                    onClick = { archivesOnly = false },
                )
                GlassFilterPill(
                    selected = archivesOnly,
                    label = "CBZ/ZIP",
                    icon = Icons.Default.FolderOpen,
                    isDark = isDark,
                    onClick = { archivesOnly = true },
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
            val active = selectedSeries ?: filtered.firstOrNull()
            Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns.coerceIn(2, 8)),
                    contentPadding = PaddingValues(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1.4f).fillMaxHeight(),
                ) {
                    items(filtered, key = { it.directory.toString() }) { series ->
                        val coverBitmap = remember(series.directory) {
                            series.chapters.firstOrNull()?.let { ch ->
                                runCatching {
                                    LocalLibraryScanner.loadChapterPages(ch).firstOrNull()?.let { bytes ->
                                        SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap()
                                    }
                                }.getOrNull()
                            }
                        }
                        LibraryCoverCard(
                            title = series.title,
                            count = series.chapters.size,
                            showBadge = showBadges,
                            isSelected = active?.directory == series.directory,
                            coverBitmap = coverBitmap,
                            fallbackIcon = Icons.AutoMirrored.Filled.MenuBook,
                            onClick = { selectedSeries = series },
                        )
                    }
                }

                if (active != null) {
                    val activeCover = remember(active.directory) {
                        active.chapters.firstOrNull()?.let { ch ->
                            runCatching {
                                LocalLibraryScanner.loadChapterPages(ch).firstOrNull()?.let { bytes ->
                                    SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap()
                                }
                            }.getOrNull()
                        }
                    }
                    val detailContent: @Composable () -> Unit = {
                        Box(modifier = Modifier.fillMaxSize()) {
                            if (activeCover != null) {
                                Image(
                                    bitmap = activeCover,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    alpha = 0.16f,
                                    modifier = Modifier.fillMaxWidth().height(160.dp).blur(14.dp),
                                )
                            }
                            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                                Text(active.title, style = MaterialTheme.typography.titleLarge)
                                Text(
                                    text = "${active.chapters.size} chapters • Local Manga",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                val firstChapter = active.chapters.firstOrNull()
                                if (firstChapter != null) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Button(onClick = { onOpenChapter(active.title, firstChapter) }) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                                        Text("Start Reading", modifier = Modifier.padding(start = 6.dp))
                                    }
                                }
                                Spacer(modifier = Modifier.height(12.dp))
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
                    if (floatingGlass) {
                        GlassSurface(
                            isDark = isDark,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            content = detailContent,
                        )
                    } else {
                        Card(modifier = Modifier.weight(1f).fillMaxHeight(), content = { detailContent() })
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalAnimeTab(
    storageKey: String,
    columns: Int,
    showBadges: Boolean,
    isDark: Boolean,
    floatingGlass: Boolean,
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

    LaunchedEffect(storageKey) { refresh() }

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
                GlassSearchField(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Search videos...",
                    isDark = isDark,
                    modifier = Modifier.size(width = 240.dp, height = 42.dp),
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
            val active = selectedSeries ?: filtered.firstOrNull()
            Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns.coerceIn(2, 8)),
                    contentPadding = PaddingValues(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1.4f).fillMaxHeight(),
                ) {
                    items(filtered, key = { it.directory.toString() }) { series ->
                        LibraryCoverCard(
                            title = series.title,
                            count = series.episodes.size,
                            showBadge = showBadges,
                            isSelected = active?.directory == series.directory,
                            coverBitmap = null,
                            fallbackIcon = Icons.Default.Movie,
                            onClick = { selectedSeries = series },
                        )
                    }
                }

                if (active != null) {
                    val detailContent: @Composable () -> Unit = {
                        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                            Text(active.title, style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = "${active.episodes.size} episodes • Local Video",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            val firstEp = active.episodes.firstOrNull()
                            if (firstEp != null) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(onClick = { onOpenEpisode(active.title, firstEp) }) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                                    Text("Play First Episode", modifier = Modifier.padding(start = 6.dp))
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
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
                    if (floatingGlass) {
                        GlassSurface(
                            isDark = isDark,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            content = detailContent,
                        )
                    } else {
                        Card(modifier = Modifier.weight(1f).fillMaxHeight(), content = { detailContent() })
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
    onOpenCustomWebSites: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenDataStorage: () -> Unit,
) {
    var infoDialogTitle by remember { mutableStateOf<String?>(null) }
    var infoDialogBody by remember { mutableStateOf<String?>(null) }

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
                modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable { onDownloadedOnlyChange(!downloadedOnly) },
            )
        }
        item {
            ListItem(
                headlineContent = { Text("Incognito mode") },
                supportingContent = { Text("Pause reading and watch history") },
                leadingContent = { Icon(Icons.Default.VisibilityOff, contentDescription = null) },
                trailingContent = { Switch(checked = incognitoMode, onCheckedChange = onIncognitoModeChange) },
                modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable { onIncognitoModeChange(!incognitoMode) },
            )
        }
        item {
            ListItem(
                headlineContent = { Text("Download queue") },
                supportingContent = { Text("No active downloads") },
                leadingContent = { Icon(Icons.Default.CloudDownload, contentDescription = null) },
                modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable {
                    infoDialogTitle = "Download queue"
                    infoDialogBody = "No active downloads. Local files in ${DesktopPaths.localMangaDir} and ${DesktopPaths.localAnimeDir} are ready for offline viewing."
                },
            )
        }
        item {
            ListItem(
                headlineContent = { Text("Categories") },
                supportingContent = { Text("Organize anime and manga into categories") },
                leadingContent = { Icon(Icons.Default.Category, contentDescription = null) },
                modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable {
                    infoDialogTitle = "Categories"
                    infoDialogBody = "Categories currently group your local library by series folder inside ${DesktopPaths.localMangaDir} and ${DesktopPaths.localAnimeDir}."
                },
            )
        }
        item {
            ListItem(
                headlineContent = { Text("Statistics") },
                supportingContent = { Text("Local reading & watching summary") },
                leadingContent = { Icon(Icons.Default.BarChart, contentDescription = null) },
                modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable {
                    val manga = LocalLibraryScanner.scanLocalManga()
                    val anime = LocalLibraryScanner.scanLocalAnime()
                    val chapters = manga.sumOf { it.chapters.size }
                    val episodes = anime.sumOf { it.episodes.size }
                    infoDialogTitle = "Statistics"
                    infoDialogBody = "Manga series: ${manga.size} ($chapters chapters)\nVideo series: ${anime.size} ($episodes episodes)"
                },
            )
        }
        item {
            ListItem(
                headlineContent = { Text("Data and storage") },
                supportingContent = { Text(DesktopPaths.dataDir.toString()) },
                leadingContent = { Icon(Icons.Default.Storage, contentDescription = null) },
                modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onOpenDataStorage),
            )
        }
        item {
            ListItem(
                headlineContent = { Text("Custom web sites") },
                supportingContent = { Text("Bookmark and open websites in your browser") },
                leadingContent = { Icon(Icons.Default.Public, contentDescription = null) },
                modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onOpenCustomWebSites),
            )
        }
        item {
            ListItem(
                headlineContent = { Text("Settings") },
                supportingContent = { Text("General, Appearance, Reader, Player, Tracking, Browse, Security") },
                leadingContent = { Icon(Icons.Default.Settings, contentDescription = null) },
                modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onOpenSettings),
            )
        }
        item {
            ListItem(
                headlineContent = { Text("About") },
                supportingContent = { Text("ZenYomi v1.1.2 (Build 183) • github.com/kurosensei2090/ZenYomi") },
                leadingContent = { Icon(Icons.Default.Info, contentDescription = null) },
                modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onOpenAbout),
            )
        }
    }

    if (infoDialogTitle != null) {
        AlertDialog(
            onDismissRequest = { infoDialogTitle = null },
            title = { Text(infoDialogTitle.orEmpty()) },
            text = { Text(infoDialogBody.orEmpty()) },
            confirmButton = {
                TextButton(onClick = { infoDialogTitle = null }) {
                    Text("OK")
                }
            },
        )
    }
}
