package xyz.zenyomi.desktop.ui.browse

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import xyz.zenyomi.desktop.data.DesktopPaths
import xyz.zenyomi.desktop.extension.DesktopExtensionManager
import xyz.zenyomi.desktop.extension.DesktopExtensionPlugin
import xyz.zenyomi.desktop.extension.DesktopExtensionRepo
import xyz.zenyomi.desktop.ui.components.GlassSearchField
import xyz.zenyomi.desktop.ui.settings.openPathInExplorer
import java.awt.FileDialog
import java.awt.Frame
import java.nio.file.Paths

enum class BrowseSubTab(val label: String) {
    SOURCES("Sources"),
    EXTENSIONS("Extensions"),
    REPOS("Extension Repos"),
    MIGRATE("Migrate"),
}

@Composable
fun DesktopBrowseScreen(
    extensionManager: DesktopExtensionManager,
    initialSubTab: BrowseSubTab = BrowseSubTab.SOURCES,
    isDark: Boolean = true,
    onOpenLocalManga: () -> Unit,
    onOpenLocalAnime: () -> Unit,
) {
    var selectedSubTab by remember(initialSubTab) { mutableStateOf(initialSubTab) }
    var repos by remember { mutableStateOf<List<DesktopExtensionRepo>>(emptyList()) }
    var plugins by remember { mutableStateOf<List<DesktopExtensionPlugin>>(emptyList()) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    fun refreshAll() {
        repos = extensionManager.loadRepos()
        plugins = extensionManager.scanPlugins()
    }

    LaunchedEffect(Unit) { refreshAll() }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.75f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
            ) {
                BrowseSubTab.entries.forEach { tab ->
                    val selected = selectedSubTab == tab
                    val bgColor by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
                        } else {
                            Color.Transparent
                        },
                        animationSpec = tween(durationMillis = 160),
                    )
                    val textColor by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = tween(durationMillis = 160),
                    )
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = bgColor,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { selectedSubTab = tab },
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                                color = textColor,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
            if (statusMessage != null) {
                Text(
                    text = statusMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }

            when (selectedSubTab) {
                BrowseSubTab.SOURCES -> {
                    Text("Available Sources", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                ListItem(
                                    headlineContent = { Text("Local manga source") },
                                    supportingContent = { Text("Read .cbz, .zip, and image folders from ${DesktopPaths.localMangaDir}") },
                                    trailingContent = {
                                        OutlinedButton(onClick = onOpenLocalManga) {
                                            Text("Open")
                                        }
                                    },
                                )
                            }
                        }
                        item {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                ListItem(
                                    headlineContent = { Text("Local anime / video source") },
                                    supportingContent = { Text("Play .mp4, .mkv, .webm, and .avi files from ${DesktopPaths.localAnimeDir}") },
                                    trailingContent = {
                                        OutlinedButton(onClick = onOpenLocalAnime) {
                                            Text("Open")
                                        }
                                    },
                                )
                            }
                        }
                        plugins.forEach { plugin ->
                            items(plugin.mangaSources) { source ->
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    ListItem(
                                        headlineContent = { Text(source.name) },
                                        supportingContent = { Text("Manga Plugin • ${source.lang.uppercase()} • ${plugin.fileName}") },
                                        leadingContent = { Icon(Icons.Default.Extension, contentDescription = null) },
                                    )
                                }
                            }
                            items(plugin.animeSources) { source ->
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    ListItem(
                                        headlineContent = { Text(source.name) },
                                        supportingContent = { Text("Video Plugin • ${source.lang.uppercase()} • ${plugin.fileName}") },
                                        leadingContent = { Icon(Icons.Default.Extension, contentDescription = null) },
                                    )
                                }
                            }
                        }
                    }
                }

                BrowseSubTab.EXTENSIONS -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("Desktop JVM Plugins (.jar)", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Android .apk extensions cannot run natively on Windows/macOS. Install JVM source-api .jar plugins below.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    val dialog = FileDialog(null as Frame?, "Select ZenYomi Desktop Plugin (.jar)", FileDialog.LOAD)
                                    dialog.file = "*.jar"
                                    dialog.isVisible = true
                                    val dir = dialog.directory
                                    val file = dialog.file
                                    if (dir != null && file != null) {
                                        val result = extensionManager.installJar(Paths.get(dir, file))
                                        statusMessage = result.fold(
                                            onSuccess = {
                                                refreshAll()
                                                "Installed ${it.fileName} (${it.mangaSources.size} manga, ${it.animeSources.size} anime sources)"
                                            },
                                            onFailure = { "Error: ${it.message}" },
                                        )
                                    }
                                },
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Text("Install .jar", modifier = Modifier.padding(start = 6.dp))
                            }
                            OutlinedButton(onClick = { openPathInExplorer(DesktopPaths.extensionsDir) }) {
                                Icon(Icons.Default.FolderOpen, contentDescription = null)
                                Text("Plugins Folder", modifier = Modifier.padding(start = 6.dp))
                            }
                            IconButton(onClick = { refreshAll() }) {
                                Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    if (plugins.isEmpty()) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("No desktop plugins installed", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Place JVM source-api .jar plugins in ${DesktopPaths.extensionsDir} or click Install .jar.",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                        }
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(plugins) { plugin ->
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    ListItem(
                                        headlineContent = { Text(plugin.fileName) },
                                        supportingContent = {
                                            Text(
                                                plugin.loadError
                                                    ?: "${plugin.mangaSources.size} manga sources, ${plugin.animeSources.size} video sources",
                                            )
                                        },
                                        trailingContent = {
                                            IconButton(
                                                onClick = {
                                                    extensionManager.removePlugin(plugin.jarPath)
                                                    refreshAll()
                                                    statusMessage = "Removed ${plugin.fileName}"
                                                },
                                            ) {
                                                Icon(Icons.Default.Delete, contentDescription = "Remove plugin")
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                BrowseSubTab.REPOS -> {
                    var repoInput by remember { mutableStateOf("") }
                    Text("Extension Repositories", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Add user-configured repository URLs. ZenYomi does not bundle or endorse any third-party repositories.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GlassSearchField(
                            query = repoInput,
                            onQueryChange = { repoInput = it },
                            placeholder = "Repository URL (https://...)",
                            isDark = isDark,
                            leadingIcon = Icons.Default.Link,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            shape = RoundedCornerShape(22.dp),
                            onClick = {
                                val result = extensionManager.addRepo(repoInput)
                                statusMessage = result.fold(
                                    onSuccess = {
                                        repos = it
                                        repoInput = ""
                                        "Repository added"
                                    },
                                    onFailure = { "Error: ${it.message}" },
                                )
                            },
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Text("Add", modifier = Modifier.padding(start = 6.dp))
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    if (repos.isEmpty()) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "No extension repositories configured.",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(repos) { repo ->
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    ListItem(
                                        headlineContent = { Text(repo.name) },
                                        supportingContent = { Text(repo.baseUrl) },
                                        trailingContent = {
                                            IconButton(
                                                onClick = {
                                                    repos = extensionManager.removeRepo(repo.baseUrl)
                                                    statusMessage = "Removed ${repo.name}"
                                                },
                                            ) {
                                                Icon(Icons.Default.Delete, contentDescription = "Delete repo")
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                BrowseSubTab.MIGRATE -> {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Library Migration", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Transfer manga or video series between installed sources while preserving your local reading/watching progress and categories.",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
        }
    }
}
