package eu.kanade.tachiyomi.ui.browse.cloudstream

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Precision
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.TabContent
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.extension.anime.cloudstream.CloudStreamManager
import eu.kanade.tachiyomi.extension.anime.cloudstream.CloudStreamPluginItem
import eu.kanade.tachiyomi.extension.anime.cloudstream.CloudStreamRepo
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import tachiyomi.i18n.aniyomi.AYMR

@Composable
fun Screen.csExtensionsTab(): TabContent {
    val context = LocalContext.current
    val manager = remember { CloudStreamManager.getInstance(context) }
    val badgePlugins by manager.availablePluginsFlow.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }

    return TabContent(
        titleRes = AYMR.strings.label_cs_extensions,
        badgeNumber = if (badgePlugins.isNotEmpty()) badgePlugins.count { it.hasUpdate }.takeIf { it > 0 } else null,
        actions = persistentListOf(
            AppBar.Action(
                title = "Add Repository",
                icon = Icons.Outlined.Add,
                onClick = { showAddDialog = true },
            ),
            AppBar.Action(
                title = "Refresh",
                icon = Icons.Outlined.Refresh,
                onClick = { manager.refreshRepositories() },
            ),
        ),
        content = { contentPadding, _ ->
            val scope = rememberCoroutineScope()
            val repos by manager.repositoriesFlow.collectAsState()
            val plugins by manager.availablePluginsFlow.collectAsState()
            val isLoading by manager.isLoadingFlow.collectAsState()
            val statusMessage by manager.statusMessageFlow.collectAsState()

            var searchQuery by remember { mutableStateOf("") }
            var selectedRepoUrl by remember { mutableStateOf<String?>(null) }
            var installingPluginKey by remember { mutableStateOf<String?>(null) }
            var isUpdatingAll by remember { mutableStateOf(false) }
            var repoToEdit by remember { mutableStateOf<CloudStreamRepo?>(null) }
            var selectedPluginKeys by remember { mutableStateOf(emptySet<String>()) }
            var showBulkDeleteConfirm by remember { mutableStateOf(false) }
            val inSelection = selectedPluginKeys.isNotEmpty()
            BackHandler(enabled = inSelection) { selectedPluginKeys = emptySet() }

            val filteredPlugins = remember(plugins, searchQuery, selectedRepoUrl) {
                plugins.filter { plugin ->
                    val matchesRepo = selectedRepoUrl == null ||
                        plugin.repoUrl == selectedRepoUrl ||
                        (selectedRepoUrl!!.isNotBlank() && (plugin.repoUrl.contains(selectedRepoUrl!!) || selectedRepoUrl!!.contains(plugin.repoUrl)))
                    val matchesSearch = searchQuery.isBlank() ||
                        plugin.name.contains(searchQuery, ignoreCase = true) ||
                        plugin.internalName.contains(searchQuery, ignoreCase = true) ||
                        plugin.tvTypes.any { type -> type.contains(searchQuery, ignoreCase = true) }
                    matchesRepo && matchesSearch
                }.sortedByDescending { it.hasUpdate }
            }
            val updatablePlugins = remember(filteredPlugins) {
                filteredPlugins.filter { it.hasUpdate }
            }

            Box(modifier = Modifier.fillMaxSize()) {
                tachiyomi.presentation.core.components.material.PullRefresh(
                    refreshing = isLoading,
                    enabled = true,
                    onRefresh = { manager.refreshRepositories() },
                    indicatorPadding = contentPadding,
                ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    contentPadding = contentPadding,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (isLoading) {
                        item {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("Search CS extensions...") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                        )
                    }

                    // Repository Filter Bar (horizontal chips without large stacked cards)
                    if (repos.isNotEmpty()) {
                        item {
                            LazyRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                item {
                                    FilterChip(
                                        selected = selectedRepoUrl == null,
                                        onClick = { selectedRepoUrl = null },
                                        label = { Text("All (${plugins.size})") },
                                    )
                                }
                                items(repos, key = { it.url }) { repo ->
                                    val count = plugins.count {
                                        it.repoUrl == repo.url ||
                                            (it.repoUrl.isNotBlank() && (repo.url.contains(it.repoUrl) || it.repoUrl.contains(repo.url)))
                                    }
                                    FilterChip(
                                        selected = selectedRepoUrl == repo.url,
                                        onClick = {
                                            selectedRepoUrl = if (selectedRepoUrl == repo.url) null else repo.url
                                        },
                                        label = { Text("${repo.cleanName} ($count)") },
                                    )
                                }
                            }
                        }
                    }

                    // Available Providers Section Header
                    item {
                        val activeRepo = repos.find { it.url == selectedRepoUrl }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f, fill = false),
                            ) {
                                Text(
                                    text = if (activeRepo != null) {
                                        "${activeRepo.cleanName} (${filteredPlugins.size})"
                                    } else {
                                        "Available CS Providers (${filteredPlugins.size})"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (activeRepo != null) {
                                    IconButton(
                                        onClick = { repoToEdit = activeRepo },
                                        modifier = Modifier
                                            .size(28.dp)
                                            .padding(start = 4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Edit,
                                            contentDescription = "Edit Repository Name",
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                            if (selectedRepoUrl != null) {
                                TextButton(onClick = { selectedRepoUrl = null }) {
                                    Text("Show All")
                                }
                            }
                        }
                    }

                    if (repos.isEmpty()) {
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                ),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = "No Repositories Configured",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Add a CloudStream repository URL (repo.json or plugins.json) to browse and install providers.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Button(onClick = { showAddDialog = true }) {
                                        Text("+ Add Repository")
                                    }
                                }
                            }
                        }
                    } else if (filteredPlugins.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (isLoading) {
                                        statusMessage ?: "Loading providers from repositories..."
                                    } else if (selectedRepoUrl != null) {
                                        "No matching providers found in this repository."
                                    } else {
                                        "No providers found in connected repositories."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        if (updatablePlugins.isNotEmpty()) {
                            item(key = "update_all_banner") {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "${updatablePlugins.size} update${if (updatablePlugins.size > 1) "s" else ""} available",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        )
                                        Button(
                                            enabled = !isUpdatingAll,
                                            onClick = {
                                                scope.launch {
                                                    isUpdatingAll = true
                                                    var updatedCount = 0
                                                    try {
                                                        for (target in updatablePlugins) {
                                                            val key = "${target.repoUrl}_${target.internalName}"
                                                            installingPluginKey = key
                                                            if (manager.installPlugin(target)) {
                                                                updatedCount++
                                                            }
                                                        }
                                                    } finally {
                                                        installingPluginKey = null
                                                        isUpdatingAll = false
                                                    }
                                                    context.toast("Updated $updatedCount of ${updatablePlugins.size} providers")
                                                }
                                            },
                                        ) {
                                            if (isUpdatingAll) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp,
                                                )
                                            } else {
                                                Text("Update All (${updatablePlugins.size})")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        items(filteredPlugins, key = { "${it.repoUrl}_${it.internalName}" }) { plugin ->
                            val pluginKey = "${plugin.repoUrl}_${plugin.internalName}"
                            val isCurrentlyInstalling = installingPluginKey == pluginKey
                            val repoName = remember(plugin.repoUrl, repos) {
                                repos.find { it.url == plugin.repoUrl }?.cleanName
                                    ?: repos.find { plugin.repoUrl.isNotBlank() && (it.url.contains(plugin.repoUrl) || plugin.repoUrl.contains(it.url)) }?.cleanName
                            }
                            val installedRepoName = remember(plugin.installedRepoUrl, repos) {
                                if (!plugin.installedRepoUrl.isNullOrBlank()) {
                                    repos.find { it.url == plugin.installedRepoUrl }?.cleanName
                                        ?: repos.find { it.url.contains(plugin.installedRepoUrl) || plugin.installedRepoUrl.contains(it.url) }?.cleanName
                                        ?: "another repo"
                                } else {
                                    null
                                }
                            }
                            val isSelected = pluginKey in selectedPluginKeys
                            @OptIn(ExperimentalFoundationApi::class)
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .combinedClickable(
                                        onClick = {
                                            if (inSelection && plugin.isInstalled) {
                                                selectedPluginKeys = if (isSelected) {
                                                    selectedPluginKeys - pluginKey
                                                } else {
                                                    selectedPluginKeys + pluginKey
                                                }
                                            }
                                        },
                                        onLongClick = {
                                            if (plugin.isInstalled) {
                                                selectedPluginKeys = if (isSelected) {
                                                    selectedPluginKeys - pluginKey
                                                } else {
                                                    selectedPluginKeys + pluginKey
                                                }
                                            }
                                        },
                                    ),
                                border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                    },
                                ),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        if (!plugin.iconUrl.isNullOrBlank()) {
                                            val iconModel = remember(plugin.iconUrl) {
                                                ImageRequest.Builder(context)
                                                    .data(plugin.iconUrl)
                                                    .size(128)
                                                    .precision(Precision.INEXACT)
                                                    .build()
                                            }
                                            Box(
                                                modifier = Modifier.size(42.dp),
                                                contentAlignment = Alignment.BottomEnd,
                                            ) {
                                                AsyncImage(
                                                    model = iconModel,
                                                    contentDescription = plugin.name,
                                                    placeholder = painterResource(R.mipmap.ic_default_source),
                                                    error = painterResource(R.mipmap.ic_default_source),
                                                    modifier = Modifier
                                                        .size(42.dp)
                                                        .clip(RoundedCornerShape(8.dp)),
                                                    contentScale = ContentScale.Crop,
                                                )
                                                if (plugin.hasUpdate) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(16.dp)
                                                            .clip(CircleShape)
                                                            .background(MaterialTheme.colorScheme.tertiary),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Outlined.ArrowUpward,
                                                            contentDescription = "Update Available",
                                                            modifier = Modifier.size(11.dp),
                                                            tint = MaterialTheme.colorScheme.onTertiary,
                                                        )
                                                    }
                                                }
                                            }
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .size(42.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        when {
                                                            plugin.hasUpdate -> MaterialTheme.colorScheme.tertiaryContainer
                                                            plugin.isInstalled -> MaterialTheme.colorScheme.primaryContainer
                                                            else -> MaterialTheme.colorScheme.secondaryContainer
                                                        },
                                                    ),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                when {
                                                    plugin.hasUpdate -> {
                                                        Icon(
                                                            imageVector = Icons.Outlined.ArrowUpward,
                                                            contentDescription = "Update Available",
                                                            modifier = Modifier.size(20.dp),
                                                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                                        )
                                                    }
                                                    plugin.isInstalled -> {
                                                        Icon(
                                                            imageVector = Icons.Outlined.Check,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(20.dp),
                                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        )
                                                    }
                                                    else -> {
                                                        Icon(
                                                            imageVector = Icons.Outlined.Download,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(20.dp),
                                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.size(12.dp))

                                        Column {
                                            if (!repoName.isNullOrBlank() && repos.size > 1) {
                                                Surface(
                                                    shape = RoundedCornerShape(4.dp),
                                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f),
                                                    modifier = Modifier.padding(bottom = 3.dp),
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Outlined.Folder,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(11.dp),
                                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                        )
                                                        Spacer(modifier = Modifier.width(3.dp))
                                                        Text(
                                                            text = repoName,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Medium,
                                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = plugin.name,
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Text(
                                                text = "${plugin.language.uppercase()} • v${plugin.version}" +
                                                    if (plugin.tvTypes.isNotEmpty()) " • ${plugin.tvTypes.joinToString()}" else "",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                            )
                                            if (plugin.hasUpdate) {
                                                Text(
                                                    text = "Update available: v${plugin.installedVersion ?: "?"} → v${plugin.version}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(top = 2.dp),
                                                )
                                            } else if (!plugin.isInstalled && plugin.installedVersion != null) {
                                                Text(
                                                    text = "Installed v${plugin.installedVersion}" + if (!installedRepoName.isNullOrBlank()) " ($installedRepoName)" else "",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.outline,
                                                    modifier = Modifier.padding(top = 2.dp),
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.size(8.dp))

                                    if (isCurrentlyInstalling) {
                                        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                                    } else if (plugin.hasUpdate) {
                                        Button(
                                            onClick = {
                                                scope.launch {
                                                    installingPluginKey = pluginKey
                                                    try {
                                                        val success = manager.installPlugin(plugin)
                                                        if (success) {
                                                            context.toast("Updated ${plugin.name} to v${plugin.version}")
                                                        } else {
                                                            val err = manager.lastErrorFlow.value ?: "Failed to update ${plugin.name}"
                                                            context.toast(err, Toast.LENGTH_LONG)
                                                        }
                                                    } finally {
                                                        installingPluginKey = null
                                                    }
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                            ),
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Outlined.ArrowUpward,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Update")
                                            }
                                        }
                                    } else if (plugin.isInstalled) {
                                        OutlinedButton(
                                            onClick = {
                                                scope.launch {
                                                    manager.uninstallPlugin(plugin.internalName, plugin.repoUrl)
                                                    context.toast("Uninstalled ${plugin.name}")
                                                }
                                            },
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                contentColor = MaterialTheme.colorScheme.error,
                                            ),
                                        ) {
                                            Text("Uninstall")
                                        }
                                    } else {
                                        Button(
                                            onClick = {
                                                scope.launch {
                                                    installingPluginKey = pluginKey
                                                    try {
                                                        val success = manager.installPlugin(plugin)
                                                        if (success) {
                                                            context.toast("Installed ${plugin.name} successfully")
                                                        } else {
                                                            val err = manager.lastErrorFlow.value ?: "Failed to load providers from ${plugin.name}"
                                                            context.toast(err, Toast.LENGTH_LONG)
                                                        }
                                                    } finally {
                                                        installingPluginKey = null
                                                    }
                                                }
                                            },
                                        ) {
                                            Text(if (plugin.installedVersion != null) "Reinstall" else "Install")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(32.dp))
                    }
                }
            }

                if (inSelection) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(bottom = contentPadding.calculateBottomPadding()),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        tonalElevation = 3.dp,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(onClick = { selectedPluginKeys = emptySet() }) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Cancel",
                                )
                            }
                            Text(
                                text = "${selectedPluginKeys.size}",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            IconButton(
                                onClick = {
                                    selectedPluginKeys = filteredPlugins
                                        .filter { it.isInstalled }
                                        .map { "${it.repoUrl}|${it.internalName}" }
                                        .toSet()
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.SelectAll,
                                    contentDescription = "Select all",
                                )
                            }
                            TextButton(
                                onClick = { showBulkDeleteConfirm = true },
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error,
                                ),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Delete,
                                    contentDescription = null,
                                    modifier = Modifier.padding(end = 4.dp),
                                )
                                Text("Uninstall (${selectedPluginKeys.size})")
                            }
                        }
                    }
                }
            }

            if (showBulkDeleteConfirm) {
                val selectedPlugins = filteredPlugins.filter { "${it.repoUrl}|${it.internalName}" in selectedPluginKeys }
                AlertDialog(
                    onDismissRequest = { showBulkDeleteConfirm = false },
                    title = { Text("Uninstall ${selectedPlugins.size} plugin(s)?") },
                    text = { Text("This will remove the selected CloudStream plugins from your device.") },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showBulkDeleteConfirm = false
                                scope.launch {
                                    selectedPlugins.forEach { plugin ->
                                        manager.uninstallPlugin(plugin.internalName, plugin.repoUrl)
                                    }
                                    context.toast("Uninstalled ${selectedPlugins.size} plugin(s)")
                                    selectedPluginKeys = emptySet()
                                }
                            },
                        ) {
                            Text("Uninstall", color = MaterialTheme.colorScheme.error)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showBulkDeleteConfirm = false }) {
                            Text("Cancel")
                        }
                    },
                )
            }

            if (showAddDialog) {
                var nameInput by remember { mutableStateOf("") }
                var urlInput by remember { mutableStateOf("") }

                AlertDialog(
                    onDismissRequest = { showAddDialog = false },
                    title = { Text("Add CloudStream Repository") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Enter a CloudStream repository URL (repo.json or plugins.json).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedTextField(
                                value = nameInput,
                                onValueChange = { nameInput = it },
                                label = { Text("Repository Name (Optional)") },
                                placeholder = { Text("e.g. My Repository") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = urlInput,
                                onValueChange = { urlInput = it },
                                label = { Text("Repository URL") },
                                placeholder = { Text("https://.../repo.json") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                if (urlInput.isNotBlank() || nameInput.isNotBlank()) {
                                    manager.addRepository(urlInput, nameInput)
                                    showAddDialog = false
                                }
                            },
                        ) {
                            Text("Add")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showAddDialog = false }) {
                            Text("Cancel")
                        }
                    },
                )
            }
            if (repoToEdit != null) {
                val targetRepo = repoToEdit!!
                var editName by remember(targetRepo) { mutableStateOf(targetRepo.cleanName) }

                AlertDialog(
                    onDismissRequest = { repoToEdit = null },
                    title = { Text("Edit Repository Name") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = editName,
                                onValueChange = { editName = it },
                                label = { Text("Repository Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                if (editName.isNotBlank()) {
                                    manager.renameRepository(targetRepo.url, editName)
                                }
                                repoToEdit = null
                            },
                        ) {
                            Text("Save")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { repoToEdit = null }) {
                            Text("Cancel")
                        }
                    },
                )
            }
        },
    )
}
