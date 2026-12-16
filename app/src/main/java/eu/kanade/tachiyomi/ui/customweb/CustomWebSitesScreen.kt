package eu.kanade.tachiyomi.ui.customweb

import android.content.Context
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.util.Screen
import org.json.JSONArray
import org.json.JSONObject

data class CustomWebSiteBookmark(
    val name: String,
    val url: String,
)

private object CustomWebSiteStore {
    private const val PREFS_NAME = "custom_web_sites"
    private const val KEY_SITES = "saved_sites_json"

    fun load(context: Context): List<CustomWebSiteBookmark> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SITES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val name = obj.optString("name", "").trim()
                    val url = obj.optString("url", "").trim()
                    if (url.isNotBlank()) {
                        add(CustomWebSiteBookmark(name.ifBlank { url }, url))
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun save(context: Context, list: List<CustomWebSiteBookmark>) {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("name", item.name)
                    put("url", item.url)
                },
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SITES, arr.toString())
            .apply()
    }

    fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        return if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }
}

object CustomWebSitesScreen : Screen() {

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow

        var sites by remember { mutableStateOf(CustomWebSiteStore.load(context)) }
        var showAddOrEditDialog by remember { mutableStateOf(false) }
        var editingIndex by remember { mutableStateOf<Int?>(null) }

        if (showAddOrEditDialog) {
            val existing = editingIndex?.let { sites.getOrNull(it) }
            var nameInput by remember(editingIndex) { mutableStateOf(existing?.name.orEmpty()) }
            var urlInput by remember(editingIndex) { mutableStateOf(existing?.url.orEmpty()) }

            AlertDialog(
                onDismissRequest = {
                    showAddOrEditDialog = false
                    editingIndex = null
                },
                title = { Text(if (existing == null) "Add Custom Website" else "Edit Website") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { nameInput = it },
                            label = { Text("Name") },
                            placeholder = { Text("e.g. My Anime Site") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = { urlInput = it },
                            label = { Text("Website URL") },
                            placeholder = { Text("https://example.com") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = urlInput.isNotBlank(),
                        onClick = {
                            val normalizedUrl = CustomWebSiteStore.normalizeUrl(urlInput)
                            if (normalizedUrl.isNotBlank()) {
                                val finalName = nameInput.trim().ifBlank { normalizedUrl }
                                val updated = sites.toMutableList()
                                val idx = editingIndex
                                if (idx != null && idx in updated.indices) {
                                    updated[idx] = CustomWebSiteBookmark(finalName, normalizedUrl)
                                } else {
                                    updated.add(CustomWebSiteBookmark(finalName, normalizedUrl))
                                }
                                sites = updated
                                CustomWebSiteStore.save(context, updated)
                            }
                            showAddOrEditDialog = false
                            editingIndex = null
                        },
                    ) {
                        Text("Save")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            showAddOrEditDialog = false
                            editingIndex = null
                        },
                    ) {
                        Text("Cancel")
                    }
                },
            )
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Custom Web Sites") },
                    navigationIcon = {
                        IconButton(onClick = { navigator.pop() }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Back",
                            )
                        }
                    },
                )
            },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = {
                        editingIndex = null
                        showAddOrEditDialog = true
                    },
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add Website")
                }
            },
        ) { contentPadding ->
            if (sites.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(contentPadding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Outlined.Public,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "No custom websites added yet",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Tap + to add any website URL, browse episodes in-app, and play detected video streams in ZenYomi.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(contentPadding),
                ) {
                    itemsIndexed(sites) { index, site ->
                        ListItem(
                            modifier = Modifier.clickable {
                                context.startActivity(
                                    CustomWebBrowserActivity.newIntent(
                                        context = context,
                                        url = site.url,
                                        title = site.name,
                                    ),
                                )
                            },
                            leadingContent = {
                                Icon(Icons.Outlined.Public, contentDescription = null)
                            },
                            headlineContent = {
                                Text(
                                    text = site.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            supportingContent = {
                                Text(
                                    text = site.url,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            trailingContent = {
                                Row {
                                    IconButton(
                                        onClick = {
                                            editingIndex = index
                                            showAddOrEditDialog = true
                                        },
                                    ) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit")
                                    }
                                    IconButton(
                                        onClick = {
                                            val updated = sites.toMutableList().also { it.removeAt(index) }
                                            sites = updated
                                            CustomWebSiteStore.save(context, updated)
                                        },
                                    ) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete")
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}
