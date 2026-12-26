package xyz.zenyomi.desktop.ui.customweb

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import xyz.zenyomi.desktop.data.DesktopPaths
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
    var statusMessage by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("Custom Web Sites", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "Save your own web bookmarks and open them in your default browser.",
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
                        text = "Tap Add Site to bookmark any website you want quick access to.",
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
                                                statusMessage = "Failed to open URL: ${it.message}"
                                            }
                                        },
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open in browser")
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
                            modifier = Modifier.clickable {
                                openSiteInBrowser(site.url).onFailure {
                                    statusMessage = "Failed to open URL: ${it.message}"
                                }
                            },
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

private fun openSiteInBrowser(url: String): Result<Unit> = runCatching {
    if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
        Desktop.getDesktop().browse(URI(url))
    } else {
        error("System browser integration is unavailable")
    }
}
