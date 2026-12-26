package xyz.zenyomi.desktop.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ChromeReaderMode
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import tachiyomi.core.common.preference.PreferenceStore
import xyz.zenyomi.desktop.data.DesktopPaths
import xyz.zenyomi.desktop.ui.components.DesktopFolderPickerDialog
import xyz.zenyomi.desktop.ui.player.DesktopPlayerController
import xyz.zenyomi.desktop.ui.theme.DesktopAppTheme
import xyz.zenyomi.desktop.ui.theme.resolveDesktopColorScheme
import java.awt.Desktop
import java.nio.file.Path

enum class SettingsCategory(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
) {
    GENERAL("General", "App language, start screen, behavior", Icons.Default.Settings),
    APPEARANCE("Appearance", "Theme, AMOLED dark mode, navigation", Icons.Default.Palette),
    LIBRARY("Library", "Categories, update behavior, display", Icons.Default.CollectionsBookmark),
    READER("Reader", "Reading mode, zoom, border cropping", Icons.AutoMirrored.Filled.ChromeReaderMode),
    PLAYER("Player", "mpv backend, playback speed, subtitles", Icons.Default.PlayCircle),
    DOWNLOADS("Downloads", "Download location, CBZ archive format", Icons.Default.CloudDownload),
    TRACKING("Tracking", "AniList, MyAnimeList, Kitsu, Shikimori, Bangumi", Icons.Default.Sync),
    BROWSE("Browse", "Extension repos, local sources, plugin JARs", Icons.Default.Explore),
    DATA_STORAGE("Data and storage", "Data directory, local folders, backup", Icons.Default.Storage),
    SECURITY("Security", "App lock, incognito behavior", Icons.Default.Security),
    ADVANCED("Advanced", "Logging, network, reset preferences", Icons.Default.Code),
    ABOUT("About", "ZenYomi v1.1.2 (Build 183)", Icons.Default.Info),
}

@Composable
fun DesktopSettingsScreen(
    preferenceStore: PreferenceStore,
    logoBitmap: ImageBitmap?,
    initialCategory: SettingsCategory = SettingsCategory.GENERAL,
    onOpenBrowseRepos: () -> Unit,
) {
    var selectedCategory by remember(initialCategory) { mutableStateOf(initialCategory) }

    Row(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(0.38f).fillMaxHeight().padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            item {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
            items(SettingsCategory.entries) { category ->
                val isSelected = category == selectedCategory
                val containerColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        androidx.compose.ui.graphics.Color.Transparent
                    },
                    animationSpec = tween(durationMillis = 160),
                )
                ListItem(
                    headlineContent = { Text(category.title) },
                    supportingContent = { Text(category.subtitle, maxLines = 1) },
                    leadingContent = { Icon(category.icon, contentDescription = null) },
                    colors = ListItemDefaults.colors(
                        containerColor = containerColor,
                        headlineColor = if (isSelected) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        leadingIconColor = if (isSelected) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    ),
                    modifier = Modifier
                        .padding(horizontal = 10.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { selectedCategory = category },
                )
            }
        }

        VerticalDivider(modifier = Modifier.fillMaxHeight().padding(vertical = 8.dp))

        LazyColumn(
            modifier = Modifier.weight(0.62f).fillMaxHeight().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    text = selectedCategory.title,
                    style = MaterialTheme.typography.headlineSmall,
                )
                HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
            }

            item {
                when (selectedCategory) {
                    SettingsCategory.GENERAL -> GeneralSettingsContent(preferenceStore)
                    SettingsCategory.APPEARANCE -> AppearanceSettingsContent(preferenceStore)
                    SettingsCategory.LIBRARY -> LibrarySettingsContent(preferenceStore)
                    SettingsCategory.READER -> ReaderSettingsContent(preferenceStore)
                    SettingsCategory.PLAYER -> PlayerSettingsContent(preferenceStore)
                    SettingsCategory.DOWNLOADS -> DownloadsSettingsContent(preferenceStore)
                    SettingsCategory.TRACKING -> TrackingSettingsContent(preferenceStore)
                    SettingsCategory.BROWSE -> BrowseSettingsContent(preferenceStore, onOpenBrowseRepos)
                    SettingsCategory.DATA_STORAGE -> DataStorageSettingsContent(preferenceStore)
                    SettingsCategory.SECURITY -> SecuritySettingsContent(preferenceStore)
                    SettingsCategory.ADVANCED -> AdvancedSettingsContent(preferenceStore)
                    SettingsCategory.ABOUT -> AboutSettingsContent(logoBitmap)
                }
            }
        }
    }
}

@Composable
private fun SwitchSettingItem(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        trailingContent = {
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        },
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { onCheckedChange(!checked) },
    )
}

@Composable
private fun GeneralSettingsContent(store: PreferenceStore) {
    val confirmExitPref = remember { store.getBoolean("confirm_exit", false) }
    val confirmExit by confirmExitPref.changes().collectAsState(initial = confirmExitPref.get())

    val startTabPref = remember { store.getString("start_tab", "MANGA") }
    val startTab by startTabPref.changes().collectAsState(initial = startTabPref.get())

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Start screen", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("ANIME" to "Anime", "MANGA" to "Manga", "UPDATES" to "Updates", "HISTORY" to "History", "BROWSE" to "Browse").forEach { (key, label) ->
                FilterChip(
                    selected = startTab == key,
                    onClick = { startTabPref.set(key) },
                    label = { Text(label) },
                )
            }
        }
        SwitchSettingItem(
            title = "Confirm exit",
            subtitle = "Ask for confirmation before closing ZenYomi",
            checked = confirmExit,
            onCheckedChange = { confirmExitPref.set(it) },
        )
        OutlinedButton(
            shape = RoundedCornerShape(20.dp),
            onClick = { store.getBoolean("onboarding_complete", false).set(false) },
        ) {
            Text("Run first-time setup wizard again")
        }
    }
}

@Composable
private fun AppearanceSettingsContent(store: PreferenceStore) {
    val themePref = remember { store.getString("app_theme", DesktopAppTheme.DEFAULT.name) }
    val selectedThemeName by themePref.changes().collectAsState(initial = themePref.get())
    val selectedTheme = remember(selectedThemeName) {
        runCatching { DesktopAppTheme.valueOf(selectedThemeName) }.getOrDefault(DesktopAppTheme.DEFAULT)
    }

    val darkModePref = remember { store.getBoolean("dark_mode", true) }
    val darkMode by darkModePref.changes().collectAsState(initial = darkModePref.get())

    val amoledPref = remember { store.getBoolean("amoled_dark", false) }
    val amoled by amoledPref.changes().collectAsState(initial = amoledPref.get())

    val showLabelsPref = remember { store.getBoolean("nav_show_labels", true) }
    val showLabels by showLabelsPref.changes().collectAsState(initial = showLabelsPref.get())

    val floatingGlassNavPref = remember { store.getBoolean("floating_glass_nav", true) }
    val floatingGlassNav by floatingGlassNavPref.changes().collectAsState(initial = floatingGlassNavPref.get())

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("App theme", style = MaterialTheme.typography.titleSmall)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(DesktopAppTheme.entries) { theme ->
                val scheme = resolveDesktopColorScheme(theme, darkMode, amoled)
                val isSelected = theme == selectedTheme
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(96.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) scheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            shape = RoundedCornerShape(12.dp),
                        )
                        .background(scheme.background)
                        .clickable { themePref.set(theme.name) }
                        .padding(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(scheme.surfaceContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(scheme.primary))
                            Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(scheme.secondary))
                            Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(scheme.tertiary))
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = theme.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onBackground,
                        maxLines = 1,
                    )
                }
            }
        }
        SwitchSettingItem(
            title = "Dark theme",
            subtitle = "Use Material 3 dark color scheme",
            checked = darkMode,
            onCheckedChange = { darkModePref.set(it) },
        )
        SwitchSettingItem(
            title = "Pure black dark mode (AMOLED)",
            subtitle = "Use pure black backgrounds in dark mode",
            checked = amoled,
            onCheckedChange = { amoledPref.set(it) },
        )
        SwitchSettingItem(
            title = "Floating Glass Navigation",
            subtitle = "Use frosted liquid-glass styling for navigation, search, and detail panels",
            checked = floatingGlassNav,
            onCheckedChange = { floatingGlassNavPref.set(it) },
        )
        SwitchSettingItem(
            title = "Navigation rail labels",
            subtitle = "Show text labels under navigation icons",
            checked = showLabels,
            onCheckedChange = { showLabelsPref.set(it) },
        )
    }
}

@Composable
private fun LibrarySettingsContent(store: PreferenceStore) {
    val columnsPref = remember { store.getInt("library_columns", 4) }
    val columns by columnsPref.changes().collectAsState(initial = columnsPref.get())

    val autoScanPref = remember { store.getBoolean("library_auto_scan", true) }
    val autoScan by autoScanPref.changes().collectAsState(initial = autoScanPref.get())

    val showBadgesPref = remember { store.getBoolean("library_show_badges", true) }
    val showBadges by showBadgesPref.changes().collectAsState(initial = showBadgesPref.get())

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Grid columns: $columns", style = MaterialTheme.typography.titleSmall)
        Slider(
            value = columns.toFloat(),
            onValueChange = { columnsPref.set(it.toInt().coerceIn(2, 8)) },
            valueRange = 2f..8f,
            steps = 5,
        )
        SwitchSettingItem(
            title = "Auto-scan local folders on startup",
            subtitle = "Automatically refresh local manga and video libraries",
            checked = autoScan,
            onCheckedChange = { autoScanPref.set(it) },
        )
        SwitchSettingItem(
            title = "Show item count badges",
            subtitle = "Display chapter and episode counts on library cards",
            checked = showBadges,
            onCheckedChange = { showBadgesPref.set(it) },
        )
    }
}

@Composable
private fun ReaderSettingsContent(store: PreferenceStore) {
    val modePref = remember { store.getString("reader_default_mode", "RTL") }
    val mode by modePref.changes().collectAsState(initial = modePref.get())

    val cropBordersPref = remember { store.getBoolean("reader_crop_borders", false) }
    val cropBorders by cropBordersPref.changes().collectAsState(initial = cropBordersPref.get())

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Default reading mode", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("RTL" to "Right to Left", "LTR" to "Left to Right", "WEBTOON" to "Vertical / Webtoon").forEach { (key, label) ->
                FilterChip(
                    selected = mode == key,
                    onClick = { modePref.set(key) },
                    label = { Text(label) },
                )
            }
        }
        SwitchSettingItem(
            title = "Crop borders",
            subtitle = "Automatically trim excess whitespace around pages",
            checked = cropBorders,
            onCheckedChange = { cropBordersPref.set(it) },
        )
    }
}

@Composable
private fun PlayerSettingsContent(store: PreferenceStore) {
    val mpvPath = remember { DesktopPlayerController.findMpvExecutable() }
    val vlcPath = remember { DesktopPlayerController.findVlcExecutable() }

    val backendPref = remember { store.getString("player_external_backend", "AUTO") }
    val backend by backendPref.changes().collectAsState(initial = backendPref.get())

    val speedPref = remember { store.getFloat("player_default_speed", 1.0f) }
    val speed by speedPref.changes().collectAsState(initial = speedPref.get())

    val fullscreenPref = remember { store.getBoolean("player_fullscreen", false) }
    val fullscreen by fullscreenPref.changes().collectAsState(initial = fullscreenPref.get())

    val hwdecPref = remember { store.getBoolean("player_hwdec", true) }
    val hwdec by hwdecPref.changes().collectAsState(initial = hwdecPref.get())

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Detected Video Backends", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "mpv: ${mpvPath?.toString() ?: "Not detected"}",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = "VLC: ${vlcPath?.toString() ?: "Not detected"}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        Text("Preferred external backend", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("AUTO" to "Auto", "MPV" to "mpv", "VLC" to "VLC", "SYSTEM" to "System").forEach { (key, label) ->
                FilterChip(
                    selected = backend == key,
                    onClick = { backendPref.set(key) },
                    label = { Text(label) },
                )
            }
        }
        Text("Default playback speed: ${speed}x", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0.5f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { value ->
                FilterChip(
                    selected = speed == value,
                    onClick = { speedPref.set(value) },
                    label = { Text("${value}x") },
                )
            }
        }
        SwitchSettingItem(
            title = "Start playback in fullscreen",
            subtitle = "Pass --fullscreen when launching mpv",
            checked = fullscreen,
            onCheckedChange = { fullscreenPref.set(it) },
        )
        SwitchSettingItem(
            title = "Hardware decoding",
            subtitle = "Enable GPU hardware acceleration when supported by mpv",
            checked = hwdec,
            onCheckedChange = { hwdecPref.set(it) },
        )
    }
}

@Composable
private fun DownloadsSettingsContent(store: PreferenceStore) {
    val saveCbzPref = remember { store.getBoolean("downloads_save_cbz", true) }
    val saveCbz by saveCbzPref.changes().collectAsState(initial = saveCbzPref.get())

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SwitchSettingItem(
            title = "Save chapters as CBZ archives",
            subtitle = "Package downloaded chapters into .cbz files",
            checked = saveCbz,
            onCheckedChange = { saveCbzPref.set(it) },
        )
        OutlinedButton(onClick = { openPathInExplorer(DesktopPaths.dataDir) }) {
            Icon(Icons.Default.FolderOpen, contentDescription = null)
            Text("Open Data & Downloads Folder", modifier = Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
private fun TrackingSettingsContent(store: PreferenceStore) {
    val services = listOf("AniList", "MyAnimeList", "Kitsu", "Shikimori", "Bangumi")
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "Sync reading and watching progress with external trackers:",
            style = MaterialTheme.typography.bodyMedium,
        )
        services.forEach { service ->
            val key = "tracker_${service.lowercase()}_enabled"
            val pref = remember(key) { store.getBoolean(key, false) }
            val enabled by pref.changes().collectAsState(initial = pref.get())
            SwitchSettingItem(
                title = service,
                subtitle = if (enabled) "Sync enabled (configure token in Browse/Tracking)" else "Not connected",
                checked = enabled,
                onCheckedChange = { pref.set(it) },
            )
        }
    }
}

@Composable
private fun BrowseSettingsContent(
    store: PreferenceStore,
    onOpenBrowseRepos: () -> Unit,
) {
    val showNsfwPref = remember { store.getBoolean("browse_show_nsfw", false) }
    val showNsfw by showNsfwPref.changes().collectAsState(initial = showNsfwPref.get())

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(onClick = onOpenBrowseRepos) {
            Text("Manage Extension Repositories & Plugins")
        }
        SwitchSettingItem(
            title = "Show in sources and extensions (18+)",
            subtitle = "Toggle visibility of mature-rated entries in user-added plugins",
            checked = showNsfw,
            onCheckedChange = { showNsfwPref.set(it) },
        )
    }
}

@Composable
private fun DataStorageSettingsContent(store: PreferenceStore) {
    val storagePref = remember { store.getString("base_storage_dir", DesktopPaths.storageDir.toString()) }
    val selectedDir by storagePref.changes().collectAsState(initial = storagePref.get())
    val darkModePref = remember { store.getBoolean("dark_mode", true) }
    val darkMode by darkModePref.changes().collectAsState(initial = darkModePref.get())
    var showPicker by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Storage directory: $selectedDir", style = MaterialTheme.typography.bodySmall)
                Text("Local Manga directory: ${DesktopPaths.localMangaDir}", style = MaterialTheme.typography.bodySmall)
                Text("Local Video directory: ${DesktopPaths.localAnimeDir}", style = MaterialTheme.typography.bodySmall)
                Text("Desktop Plugins directory: ${DesktopPaths.extensionsDir}", style = MaterialTheme.typography.bodySmall)
                Text("App data directory: ${DesktopPaths.dataDir}", style = MaterialTheme.typography.bodySmall)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(shape = RoundedCornerShape(20.dp), onClick = { showPicker = true }) {
                Text("Change Storage Folder")
            }
            OutlinedButton(shape = RoundedCornerShape(20.dp), onClick = { openPathInExplorer(DesktopPaths.localMangaDir) }) {
                Text("Open Local Manga")
            }
            OutlinedButton(shape = RoundedCornerShape(20.dp), onClick = { openPathInExplorer(DesktopPaths.localAnimeDir) }) {
                Text("Open Local Video")
            }
            OutlinedButton(shape = RoundedCornerShape(20.dp), onClick = { openPathInExplorer(DesktopPaths.extensionsDir) }) {
                Text("Open Plugins Folder")
            }
        }
    }

    if (showPicker) {
        DesktopFolderPickerDialog(
            initialPath = java.nio.file.Paths.get(selectedDir),
            isDark = darkMode,
            onDismiss = { showPicker = false },
            onSelect = { chosen ->
                runCatching { DesktopPaths.setStorageDirectory(chosen) }
                    .onSuccess { storagePref.set(chosen.toAbsolutePath().toString()) }
                showPicker = false
            },
        )
    }
}

@Composable
private fun SecuritySettingsContent(store: PreferenceStore) {
    val incognitoPref = remember { store.getBoolean("incognito_mode", false) }
    val incognito by incognitoPref.changes().collectAsState(initial = incognitoPref.get())

    val hidePreviewPref = remember { store.getBoolean("hide_notification_preview", false) }
    val hidePreview by hidePreviewPref.changes().collectAsState(initial = hidePreviewPref.get())

    Column {
        SwitchSettingItem(
            title = "Incognito mode",
            subtitle = "Pause reading and watch history tracking",
            checked = incognito,
            onCheckedChange = { incognitoPref.set(it) },
        )
        SwitchSettingItem(
            title = "Secure screen",
            subtitle = "Hide sensitive library previews when minimized",
            checked = hidePreview,
            onCheckedChange = { hidePreviewPref.set(it) },
        )
    }
}

@Composable
private fun AdvancedSettingsContent(store: PreferenceStore) {
    val verbosePref = remember { store.getBoolean("verbose_logging", false) }
    val verbose by verbosePref.changes().collectAsState(initial = verbosePref.get())
    var statusMessage by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SwitchSettingItem(
            title = "Verbose logging",
            subtitle = "Enable detailed network and plugin diagnostics",
            checked = verbose,
            onCheckedChange = { verbosePref.set(it) },
        )
        OutlinedButton(
            onClick = {
                store.getAll().keys.toList().forEach { key ->
                    store.getString(key).delete()
                }
                statusMessage = "All desktop preferences reset to defaults."
            },
        ) {
            Text("Reset all desktop preferences")
        }
        if (statusMessage != null) {
            Text(
                text = statusMessage.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun AboutSettingsContent(logoBitmap: ImageBitmap?) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (logoBitmap != null) {
                    Image(
                        bitmap = logoBitmap,
                        contentDescription = "ZenYomi Logo",
                        modifier = Modifier.size(56.dp),
                    )
                }
                Column {
                    Text("ZenYomi Desktop", style = MaterialTheme.typography.titleLarge)
                    Text("Version v1.1.2 (Build 183)", style = MaterialTheme.typography.bodyMedium)
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text("OS: ${System.getProperty("os.name")} (${System.getProperty("os.arch")})", style = MaterialTheme.typography.bodySmall)
            Text("JVM: ${System.getProperty("java.version")}", style = MaterialTheme.typography.bodySmall)
            OutlinedButton(
                onClick = {
                    runCatching {
                        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                            Desktop.getDesktop().browse(java.net.URI("https://github.com/kurosensei2090/ZenYomi"))
                        }
                    }
                },
            ) {
                Text("Open GitHub (kurosensei2090/ZenYomi)")
            }
            Text(
                text = "ZenYomi is an independent open-source reader and media player utility. It does not host, store, index, or distribute any media files or copyrighted content.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

internal fun openPathInExplorer(path: Path) {
    runCatching {
        if (Desktop.isDesktopSupported()) {
            Desktop.getDesktop().open(path.toFile())
        }
    }
}
