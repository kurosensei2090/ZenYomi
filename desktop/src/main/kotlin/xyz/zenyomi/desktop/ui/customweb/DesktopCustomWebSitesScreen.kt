package xyz.zenyomi.desktop.ui.customweb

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import javafx.application.Platform
import javafx.concurrent.Worker
import javafx.embed.swing.JFXPanel
import javafx.scene.Scene
import javafx.scene.web.WebView
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import xyz.zenyomi.desktop.data.DesktopPaths
import xyz.zenyomi.desktop.ui.player.DesktopPlayerController
import java.awt.Desktop
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path

@Serializable
data class CustomWebSiteBookmark(
    val name: String,
    val url: String,
)

class DesktopCustomWebSiteStore(
    private val file: Path = DesktopPaths.customWebSitesFile,
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    fun load(): List<CustomWebSiteBookmark> {
        if (!Files.isRegularFile(file)) return emptyList()
        return runCatching {
            json.decodeFromString<List<CustomWebSiteBookmark>>(Files.readString(file))
        }.getOrDefault(emptyList())
    }

    fun save(sites: List<CustomWebSiteBookmark>) {
        Files.createDirectories(file.parent)
        Files.writeString(file, json.encodeToString(sites))
    }

    fun normalizeUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null
        if (trimmed.contains("://") && !trimmed.startsWith("http://", ignoreCase = true) && !trimmed.startsWith("https://", ignoreCase = true)) {
            return null
        }
        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            trimmed
        } else {
            "https://$trimmed"
        }
        return runCatching {
            val uri = URI(withScheme)
            if (uri.scheme in setOf("http", "https") && !uri.host.isNullOrBlank()) withScheme else null
        }.getOrNull()
    }
}

@Composable
fun DesktopCustomWebSitesScreen(
    store: DesktopCustomWebSiteStore = remember { DesktopCustomWebSiteStore() },
) {
    var sites by remember { mutableStateOf(store.load()) }
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    var activeBookmark by remember { mutableStateOf<CustomWebSiteBookmark?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val opened = activeBookmark
    if (opened != null) {
        DesktopCustomWebBrowserScreen(
            bookmark = opened,
            store = store,
            onClose = { activeBookmark = null },
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("Custom Web Sites", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "Save your own web bookmarks and open them directly in ZenYomi's in-app browser.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Button(
                onClick = {
                    editingIndex = null
                    showDialog = true
                },
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Text("Add Site", modifier = Modifier.padding(start = 6.dp))
            }
        }

        if (statusMessage != null) {
            Text(
                text = statusMessage.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (sites.isEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text("No custom web sites saved", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Tap Add Site to bookmark any website and browse it inside ZenYomi.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(sites) { index, site ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        ListItem(
                            headlineContent = { Text(site.name) },
                            supportingContent = { Text(site.url) },
                            leadingContent = { Icon(Icons.Default.Public, contentDescription = null) },
                            trailingContent = {
                                Row {
                                    IconButton(
                                        onClick = {
                                            openSiteInBrowser(site.url).onFailure {
                                                statusMessage = "Failed to open external browser: ${it.message}"
                                            }
                                        },
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open externally")
                                    }
                                    IconButton(
                                        onClick = {
                                            editingIndex = index
                                            showDialog = true
                                        },
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit")
                                    }
                                    IconButton(
                                        onClick = {
                                            val updated = sites.toMutableList().apply { removeAt(index) }
                                            sites = updated
                                            store.save(updated)
                                        },
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete")
                                    }
                                }
                            },
                            modifier = Modifier.clickable { activeBookmark = site },
                        )
                    }
                }
            }
        }
    }

    if (showDialog) {
        val initial = editingIndex?.let { sites.getOrNull(it) }
        var nameInput by remember(editingIndex) { mutableStateOf(initial?.name.orEmpty()) }
        var urlInput by remember(editingIndex) { mutableStateOf(initial?.url.orEmpty()) }
        var errorText by remember(editingIndex) { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(if (initial == null) "Add Custom Web Site" else "Edit Custom Web Site") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Name") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = {
                            urlInput = it
                            errorText = null
                        },
                        label = { Text("URL (https://...)") },
                        singleLine = true,
                        isError = errorText != null,
                    )
                    if (errorText != null) {
                        Text(errorText.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val normalized = store.normalizeUrl(urlInput)
                        if (normalized == null) {
                            errorText = "Enter a valid http:// or https:// URL"
                            return@Button
                        }
                        val bookmark = CustomWebSiteBookmark(
                            name = nameInput.trim().ifBlank { URI(normalized).host ?: normalized },
                            url = normalized,
                        )
                        val updated = sites.toMutableList()
                        val idx = editingIndex
                        if (idx != null && idx in updated.indices) {
                            updated[idx] = bookmark
                        } else {
                            updated.add(bookmark)
                        }
                        sites = updated
                        store.save(updated)
                        showDialog = false
                    },
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun DesktopCustomWebBrowserScreen(
    bookmark: CustomWebSiteBookmark,
    store: DesktopCustomWebSiteStore,
    onClose: () -> Unit,
) {
    var currentUrl by remember(bookmark) { mutableStateOf(bookmark.url) }
    var urlInput by remember(bookmark) { mutableStateOf(bookmark.url) }
    var pageTitle by remember(bookmark) { mutableStateOf(bookmark.name) }
    var loadProgress by remember { mutableFloatStateOf(0f) }
    var isLoading by remember { mutableStateOf(true) }
    var showStreamsDialog by remember { mutableStateOf(false) }
    val detectedMedia = remember { mutableStateListOf<String>() }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val jfxPanel = remember(bookmark) {
        Platform.setImplicitExit(false)
        JFXPanel().also { panel ->
            Platform.runLater {
                val webView = WebView()
                val engine = webView.engine
                engine.userAgent =
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Safari/537.36"

                engine.locationProperty().addListener { _, _, newUrl ->
                    if (!newUrl.isNullOrBlank()) {
                        currentUrl = newUrl
                        urlInput = newUrl
                    }
                }
                engine.titleProperty().addListener { _, _, newTitle ->
                    if (!newTitle.isNullOrBlank()) {
                        pageTitle = newTitle
                    }
                }
                engine.loadWorker.progressProperty().addListener { _, _, progress ->
                    loadProgress = progress.toFloat().coerceIn(0f, 1f)
                }
                engine.loadWorker.stateProperty().addListener { _, _, state ->
                    isLoading = state == Worker.State.RUNNING || state == Worker.State.SCHEDULED
                    if (state == Worker.State.SUCCEEDED) {
                        val script = """
                            (function() {
                                var urls = [];
                                document.querySelectorAll('video, video source, source').forEach(function(el) {
                                    var s = el.currentSrc || el.src;
                                    if (s && s.indexOf('http') === 0) urls.push(s);
                                });
                                return urls.join('\n');
                            })();
                        """.trimIndent()
                        runCatching {
                            val result = engine.executeScript(script)?.toString().orEmpty()
                            result.lines()
                                .map { it.trim() }
                                .filter { it.isNotBlank() && it !in detectedMedia }
                                .forEach { detectedMedia.add(it) }
                        }
                    }
                }

                engine.load(bookmark.url)
                webViewRef = webView
                panel.scene = Scene(webView)
            }
        }
    }

    DisposableEffect(bookmark) {
        onDispose {
            Platform.runLater {
                webViewRef?.engine?.load(null)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(tonalElevation = 2.dp) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Default.Close, contentDescription = "Close browser")
                }
                IconButton(
                    onClick = {
                        Platform.runLater {
                            val history = webViewRef?.engine?.history
                            if (history != null && history.currentIndex > 0) {
                                history.go(-1)
                            }
                        }
                    },
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                IconButton(
                    onClick = {
                        Platform.runLater {
                            val history = webViewRef?.engine?.history
                            if (history != null && history.currentIndex < history.entries.size - 1) {
                                history.go(1)
                            }
                        }
                    },
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Forward")
                }
                IconButton(onClick = { Platform.runLater { webViewRef?.engine?.reload() } }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Reload")
                }
                IconButton(onClick = { Platform.runLater { webViewRef?.engine?.load(bookmark.url) } }) {
                    Icon(Icons.Default.Home, contentDescription = "Home")
                }

                Column(modifier = Modifier.weight(1f).padding(horizontal = 6.dp)) {
                    Text(
                        text = pageTitle,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    store.normalizeUrl(urlInput)?.let { target ->
                                        Platform.runLater { webViewRef?.engine?.load(target) }
                                    }
                                },
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Go")
                            }
                        },
                    )
                }

                IconButton(onClick = { showStreamsDialog = true }) {
                    BadgedBox(
                        badge = {
                            if (detectedMedia.isNotEmpty()) {
                                Badge { Text(detectedMedia.size.toString()) }
                            }
                        },
                    ) {
                        Icon(Icons.Default.VideoLibrary, contentDescription = "Detected media")
                    }
                }
                IconButton(onClick = { openSiteInBrowser(currentUrl) }) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open in external browser")
                }
            }
        }

        if (isLoading) {
            LinearProgressIndicator(
                progress = { loadProgress },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            SwingPanel(
                factory = { jfxPanel },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    if (showStreamsDialog) {
        AlertDialog(
            onDismissRequest = { showStreamsDialog = false },
            title = { Text("Detected Media (${detectedMedia.size})") },
            text = {
                if (detectedMedia.isEmpty()) {
                    Text("No video streams detected on this page yet.")
                } else {
                    LazyColumn {
                        items(detectedMedia) { url ->
                            ListItem(
                                headlineContent = { Text(url, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                                trailingContent = {
                                    IconButton(
                                        onClick = {
                                            val mpv = DesktopPlayerController.findMpvExecutable()
                                            if (mpv != null) {
                                                runCatching {
                                                    ProcessBuilder(mpv.toAbsolutePath().toString(), url).start()
                                                }
                                            } else {
                                                openSiteInBrowser(url)
                                            }
                                        },
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = "Play")
                                    }
                                },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showStreamsDialog = false }) {
                    Text("Close")
                }
            },
        )
    }
}

private fun openSiteInBrowser(url: String): Result<Unit> = runCatching {
    if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
        Desktop.getDesktop().browse(URI(url))
    } else {
        error("System browser integration is unavailable")
    }
}
