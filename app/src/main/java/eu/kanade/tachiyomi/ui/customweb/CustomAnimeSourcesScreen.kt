package eu.kanade.tachiyomi.ui.customweb

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.source.anime.custom.CustomAnimeSourceConfig
import eu.kanade.tachiyomi.source.anime.custom.CustomAnimeSourceManager
import eu.kanade.tachiyomi.util.system.toast

object CustomAnimeSourcesScreen : Screen() {

    private fun readResolve(): Any = CustomAnimeSourcesScreen

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow
        val manager = remember { CustomAnimeSourceManager.getInstance(context) }
        val configs by manager.configsFlow.collectAsState()

        var showEditorDialog by remember { mutableStateOf(false) }
        var editingOriginal by remember { mutableStateOf<CustomAnimeSourceConfig?>(null) }
        var editorJson by remember { mutableStateOf("") }
        var editorError by remember { mutableStateOf<String?>(null) }

        val importLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument(),
        ) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Unable to read selected file")
                val imported = manager.importJson(raw)
                context.toast("Imported ${imported.size} custom source(s)")
            }.onFailure { e ->
                context.toast("Import failed: ${e.message}")
            }
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Custom JSON Sources") },
                    navigationIcon = {
                        IconButton(onClick = { navigator.pop() }) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                editingOriginal = null
                                editorJson = CustomAnimeSourceConfig.SAMPLE_TEMPLATE_JSON
                                editorError = null
                                showEditorDialog = true
                            },
                        ) {
                            Icon(Icons.Outlined.Code, contentDescription = "Paste or create JSON")
                        }
                        IconButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(
                                    ClipData.newPlainText(
                                        "ZenYomi Custom Source Template",
                                        CustomAnimeSourceConfig.SAMPLE_TEMPLATE_JSON,
                                    ),
                                )
                                context.toast("JSON source template copied to clipboard")
                            },
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy JSON template")
                        }
                        IconButton(
                            onClick = {
                                try {
                                    importLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
                                } catch (_: Exception) {
                                    importLauncher.launch(arrayOf("*/*"))
                                }
                            },
                        ) {
                            Icon(Icons.Outlined.FileOpen, contentDescription = "Import JSON file")
                        }
                    },
                )
            },
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = {
                        context.startActivity(VisualSourceBuilderActivity.newIntent(context))
                    },
                    icon = { Icon(Icons.Outlined.TouchApp, contentDescription = null) },
                    text = { Text("Visual Builder") },
                )
            },
        ) { padding ->
            if (configs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Extension,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "No custom JSON sources yet",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Tap Visual Builder below to create a source by tapping an anime card and episode on any website (no coding needed), or import a .json file.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                ) {
                    items(configs, key = { it.stableNumericId }) { cfg ->
                        ListItem(
                            headlineContent = {
                                Text(
                                    text = "${cfg.name} (${cfg.lang.uppercase()})",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            supportingContent = {
                                Text(
                                    text = "${cfg.baseUrl} • video: ${cfg.video.mode}",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            leadingContent = {
                                Icon(Icons.Outlined.Extension, contentDescription = null)
                            },
                            trailingContent = {
                                Row {
                                    IconButton(
                                        onClick = {
                                            editingOriginal = cfg
                                            editorJson = cfg.toPrettyJson()
                                            editorError = null
                                            showEditorDialog = true
                                        },
                                    ) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit JSON")
                                    }
                                    IconButton(
                                        onClick = {
                                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "application/json"
                                                putExtra(Intent.EXTRA_SUBJECT, "${cfg.name}.json")
                                                putExtra(Intent.EXTRA_TEXT, cfg.toPrettyJson())
                                            }
                                            context.startActivity(
                                                Intent.createChooser(sendIntent, "Export ${cfg.name} JSON"),
                                            )
                                        },
                                    ) {
                                        Icon(Icons.Outlined.Share, contentDescription = "Export JSON")
                                    }
                                    IconButton(
                                        onClick = {
                                            manager.deleteConfig(cfg)
                                            context.toast("Removed ${cfg.name}")
                                        },
                                    ) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete")
                                    }
                                }
                            },
                            modifier = Modifier.clickable {
                                editingOriginal = cfg
                                editorJson = cfg.toPrettyJson()
                                editorError = null
                                showEditorDialog = true
                            },
                        )
                    }
                }
            }
        }

        if (showEditorDialog) {
            AlertDialog(
                onDismissRequest = { showEditorDialog = false },
                title = {
                    Text(if (editingOriginal == null) "Add Custom JSON Source" else "Edit ${editingOriginal?.name}")
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Paste or edit a ZenYomi JSON source definition:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedTextField(
                            value = editorJson,
                            onValueChange = {
                                editorJson = it
                                editorError = null
                            },
                            textStyle = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 220.dp, max = 360.dp),
                        )
                        if (editorError != null) {
                            Text(
                                text = editorError!!,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            runCatching {
                                val parsed = CustomAnimeSourceConfig.fromJsonString(editorJson)
                                val prev = editingOriginal
                                if (prev != null && prev.stableNumericId != parsed.stableNumericId) {
                                    manager.deleteConfig(prev)
                                }
                                manager.saveConfig(parsed)
                                showEditorDialog = false
                                context.toast("Saved ${parsed.name} [JSON]")
                            }.onFailure { e ->
                                editorError = e.message ?: "Invalid JSON"
                            }
                        },
                    ) {
                        Text("Save")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showEditorDialog = false }) {
                        Text("Cancel")
                    }
                },
            )
        }
    }
}
