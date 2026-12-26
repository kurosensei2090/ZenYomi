package xyz.zenyomi.desktop.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import xyz.zenyomi.desktop.data.DesktopPaths
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.io.path.isDirectory
import kotlin.io.path.name

@Composable
fun DesktopFolderPickerDialog(
    initialPath: Path,
    isDark: Boolean,
    title: String = "Select Storage Folder",
    onDismiss: () -> Unit,
    onSelect: (Path) -> Unit,
) {
    var currentDir by remember(initialPath) {
        mutableStateOf(
            if (Files.isDirectory(initialPath)) initialPath else DesktopPaths.dataDir,
        )
    }
    var pathInput by remember(currentDir) { mutableStateOf(currentDir.toAbsolutePath().toString()) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val quickShortcuts = remember {
        buildList {
            add("Default" to DesktopPaths.dataDir)
            val userHome = System.getProperty("user.home").orEmpty()
            if (userHome.isNotBlank()) {
                val home = Paths.get(userHome)
                add("Home" to home)
                listOf("Documents", "Downloads", "Desktop").forEach { name ->
                    val candidate = home.resolve(name)
                    if (Files.isDirectory(candidate)) add(name to candidate)
                }
            }
            File.listRoots()?.forEach { root ->
                add(root.absolutePath.trimEnd('\\') to root.toPath())
            }
        }
    }

    val subFolders = remember(currentDir) {
        runCatching {
            Files.list(currentDir).use { stream ->
                stream
                    .filter { it.isDirectory() && !Files.isHidden(it) }
                    .sorted(compareBy { it.name.lowercase() })
                    .toList()
            }
        }.getOrDefault(emptyList())
    }

    Dialog(onDismissRequest = onDismiss) {
        GlassSurface(
            isDark = isDark,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(title, style = MaterialTheme.typography.titleLarge)
                    }
                    IconButton(onClick = { showNewFolderDialog = true }) {
                        Icon(Icons.Default.CreateNewFolder, contentDescription = "New folder")
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(quickShortcuts) { (label, path) ->
                        FilterChip(
                            selected = currentDir.toAbsolutePath() == path.toAbsolutePath(),
                            onClick = {
                                errorMessage = null
                                currentDir = path
                            },
                            label = { Text(label) },
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    IconButton(
                        enabled = currentDir.parent != null,
                        onClick = {
                            currentDir.parent?.let {
                                errorMessage = null
                                currentDir = it
                            }
                        },
                    ) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = "Parent folder")
                    }
                    GlassSearchField(
                        query = pathInput,
                        onQueryChange = { pathInput = it },
                        placeholder = "Enter folder path...",
                        isDark = isDark,
                        leadingIcon = Icons.Default.Folder,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = {
                            val candidate = runCatching { Paths.get(pathInput.trim()) }.getOrNull()
                            if (candidate != null && Files.isDirectory(candidate)) {
                                errorMessage = null
                                currentDir = candidate
                            } else {
                                errorMessage = "Folder does not exist"
                            }
                        },
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Go")
                    }
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth().height(260.dp),
                ) {
                    if (subFolders.isEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "No subfolders here",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "You can select this folder or create a new subfolder above.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        LazyColumn(modifier = Modifier.padding(6.dp)) {
                            items(subFolders, key = { it.toString() }) { folder ->
                                ListItem(
                                    headlineContent = { Text(folder.name) },
                                    leadingContent = {
                                        Icon(
                                            imageVector = Icons.Default.Folder,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    },
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            errorMessage = null
                                            currentDir = folder
                                        },
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(shape = RoundedCornerShape(20.dp), onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                    Button(
                        shape = RoundedCornerShape(20.dp),
                        onClick = { onSelect(currentDir.toAbsolutePath()) },
                    ) {
                        Text("Select Folder")
                    }
                }
            }
        }
    }

    if (showNewFolderDialog) {
        var folderName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text("Create New Folder") },
            text = {
                GlassSearchField(
                    query = folderName,
                    onQueryChange = { folderName = it },
                    placeholder = "Folder name",
                    isDark = isDark,
                    leadingIcon = Icons.Default.CreateNewFolder,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    shape = RoundedCornerShape(20.dp),
                    onClick = {
                        val trimmed = folderName.trim()
                        if (trimmed.isNotBlank()) {
                            runCatching {
                                val target = currentDir.resolve(trimmed)
                                Files.createDirectories(target)
                                currentDir = target
                                errorMessage = null
                            }.onFailure { err ->
                                errorMessage = "Failed to create folder: ${err.message}"
                            }
                        }
                        showNewFolderDialog = false
                    },
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}
