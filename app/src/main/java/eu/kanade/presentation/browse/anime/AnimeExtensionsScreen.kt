package eu.kanade.presentation.browse.anime

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.GetApp
import androidx.compose.material.icons.outlined.GppBad
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.browse.BaseBrowseItem
import eu.kanade.presentation.browse.anime.components.AnimeExtensionIcon
import eu.kanade.presentation.browse.manga.ExtensionHeader
import eu.kanade.presentation.browse.manga.ExtensionTrustDialog
import eu.kanade.presentation.browse.manga.ExtensionTrustSelectionBar
import eu.kanade.presentation.components.WarningBanner
import eu.kanade.presentation.entries.components.DotSeparatorNoSpaceText
import eu.kanade.presentation.more.settings.screen.browse.AnimeExtensionStoresScreen
import eu.kanade.presentation.util.animateItemFastScroll
import eu.kanade.presentation.util.rememberRequestPackageInstallsPermissionState
import eu.kanade.tachiyomi.extension.InstallStep
import eu.kanade.tachiyomi.extension.anime.model.AnimeExtension
import eu.kanade.tachiyomi.ui.browse.anime.extension.AnimeExtensionUiModel
import eu.kanade.tachiyomi.ui.browse.anime.extension.AnimeExtensionsScreenModel
import eu.kanade.tachiyomi.util.system.LocaleHelper
import eu.kanade.tachiyomi.util.system.launchRequestPackageInstallsPermission
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.FastScrollLazyColumn
import tachiyomi.presentation.core.components.material.PullRefresh
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.components.material.topSmallPaddingValues
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.icons.CustomIcons
import tachiyomi.presentation.core.icons.Magnet
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.EmptyScreenAction
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.util.plus
import tachiyomi.presentation.core.util.secondaryItemAlpha
import tachiyomi.presentation.core.util.selectedBackground

@Composable
fun AnimeExtensionScreen(
    state: AnimeExtensionsScreenModel.State,
    contentPadding: PaddingValues,
    searchQuery: String?,
    onLongClickItem: (AnimeExtension) -> Unit,
    onClickItemCancel: (AnimeExtension) -> Unit,
    onOpenWebView: (AnimeExtension.Available) -> Unit,
    onInstallExtension: (AnimeExtension.Available) -> Unit,
    onUninstallExtension: (AnimeExtension) -> Unit,
    onUpdateExtension: (AnimeExtension.Installed) -> Unit,
    onTrustExtension: (AnimeExtension.Untrusted) -> Unit,
    onUntrustExtension: (AnimeExtension.Installed) -> Unit = {},
    onOpenExtension: (AnimeExtension.Installed) -> Unit,
    onClickUpdateAll: () -> Unit,
    onRefresh: () -> Unit,
    onTrustAllUntrusted: () -> Unit = {},
    onToggleSelection: (String) -> Unit = {},
    onSelectAllTrustable: () -> Unit = {},
    onClearSelection: () -> Unit = {},
    onTrustSelected: () -> Unit = {},
    onUntrustSelected: () -> Unit = {},
) {
    val navigator = LocalNavigator.currentOrThrow

    PullRefresh(
        refreshing = state.isRefreshing,
        onRefresh = onRefresh,
        enabled = !state.isLoading,
        indicatorPadding = contentPadding,
    ) {
        when {
            state.isLoading -> LoadingScreen(Modifier.padding(contentPadding))
            state.isEmpty -> {
                val msg = if (!searchQuery.isNullOrEmpty()) {
                    MR.strings.no_results_found
                } else {
                    MR.strings.empty_screen
                }
                EmptyScreen(
                    stringRes = msg,
                    modifier = Modifier.padding(contentPadding),
                    actions = persistentListOf(
                        EmptyScreenAction(
                            stringRes = MR.strings.extensionStores,
                            icon = Icons.Outlined.Settings,
                            onClick = { navigator.push(AnimeExtensionStoresScreen()) },
                        ),
                    ),
                )
            }
            else -> {
                AnimeExtensionContent(
                    state = state,
                    contentPadding = contentPadding,
                    onLongClickItem = onLongClickItem,
                    onClickItemCancel = onClickItemCancel,
                    onOpenWebView = onOpenWebView,
                    onInstallExtension = onInstallExtension,
                    onUninstallExtension = onUninstallExtension,
                    onUpdateExtension = onUpdateExtension,
                    onTrustExtension = onTrustExtension,
                    onOpenExtension = onOpenExtension,
                    onClickUpdateAll = onClickUpdateAll,
                    onTrustAllUntrusted = onTrustAllUntrusted,
                    onToggleSelection = onToggleSelection,
                    onSelectAllTrustable = onSelectAllTrustable,
                    onClearSelection = onClearSelection,
                    onTrustSelected = onTrustSelected,
                    onUntrustSelected = onUntrustSelected,
                )
            }
        }
    }
}

@Composable
private fun AnimeExtensionContent(
    state: AnimeExtensionsScreenModel.State,
    contentPadding: PaddingValues,
    onLongClickItem: (AnimeExtension) -> Unit,
    onOpenWebView: (AnimeExtension.Available) -> Unit,
    onClickItemCancel: (AnimeExtension) -> Unit,
    onInstallExtension: (AnimeExtension.Available) -> Unit,
    onUninstallExtension: (AnimeExtension) -> Unit,
    onUpdateExtension: (AnimeExtension.Installed) -> Unit,
    onTrustExtension: (AnimeExtension.Untrusted) -> Unit,
    onUntrustExtension: (AnimeExtension.Installed) -> Unit = {},
    onOpenExtension: (AnimeExtension.Installed) -> Unit,
    onClickUpdateAll: () -> Unit,
    onTrustAllUntrusted: () -> Unit,
    onToggleSelection: (String) -> Unit,
    onSelectAllTrustable: () -> Unit,
    onClearSelection: () -> Unit,
    onTrustSelected: () -> Unit,
    onUntrustSelected: () -> Unit,
) {
    val context = LocalContext.current
    var trustState by remember { mutableStateOf<AnimeExtension.Untrusted?>(null) }
    var isSelectionMode by remember { mutableStateOf(false) }
    val inSelection = isSelectionMode || state.selectedPkgNames.isNotEmpty()
    val installGranted = rememberRequestPackageInstallsPermissionState(initialValue = true)

    BackHandler(enabled = inSelection) {
        isSelectionMode = false
        onClearSelection()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        FastScrollLazyColumn(
            contentPadding = contentPadding + topSmallPaddingValues,
        ) {
            if (!installGranted && state.installer?.requiresSystemPermission == true) {
                item(key = "extension-permissions-warning") {
                    WarningBanner(
                        textRes = MR.strings.ext_permission_install_apps_warning,
                        modifier = Modifier.clickable {
                            context.launchRequestPackageInstallsPermission()
                        },
                    )
                }
            }

            state.items.forEach { (header, items) ->
                item(
                    contentType = "header",
                    key = when (header) {
                        is AnimeExtensionUiModel.Header.Resource -> "extensionHeader-res-${header.textRes}"
                        is AnimeExtensionUiModel.Header.Text -> "extensionHeader-text-${header.text}"
                    },
                ) {
                    when (header) {
                        is AnimeExtensionUiModel.Header.Resource -> {
                            val action: @Composable RowScope.() -> Unit =
                                when (header.textRes) {
                                    MR.strings.ext_updates_pending -> {
                                        {
                                            Button(onClick = { onClickUpdateAll() }) {
                                                Text(
                                                    text = stringResource(MR.strings.ext_update_all),
                                                    style = LocalTextStyle.current.copy(
                                                        color = MaterialTheme.colorScheme.onPrimary,
                                                    ),
                                                )
                                            }
                                        }
                                    }
                                    MR.strings.ext_installed -> {
                                        {
                                            if (items.any { it.extension is AnimeExtension.Untrusted }) {
                                                TextButton(onClick = onTrustAllUntrusted) {
                                                    Text(text = "Trust all")
                                                }
                                            }
                                            IconButton(
                                                onClick = {
                                                    if (inSelection) {
                                                        isSelectionMode = false
                                                        onClearSelection()
                                                    } else {
                                                        isSelectionMode = true
                                                    }
                                                },
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.SelectAll,
                                                    contentDescription = stringResource(MR.strings.action_select_all),
                                                )
                                            }
                                        }
                                    }
                                    else -> {
                                        {}
                                    }
                                }
                            ExtensionHeader(
                                textRes = header.textRes,
                                modifier = Modifier,
                                action = action,
                            )
                        }
                        is AnimeExtensionUiModel.Header.Text -> {
                            ExtensionHeader(
                                text = header.text,
                                modifier = Modifier,
                            )
                        }
                    }
                }

                items(
                    items = items,
                    contentType = { "item" },
                    key = { item -> "ext-${item.extension.pkgName}" },
                ) { item ->
                    val ext = item.extension
                    val isTrustable = ext is AnimeExtension.Installed || ext is AnimeExtension.Untrusted
                    val isSelected = ext.pkgName in state.selectedPkgNames
                    AnimeExtensionItem(
                        item = item,
                        modifier = Modifier.selectedBackground(isSelected),
                        onClickItem = {
                            if (inSelection && isTrustable) {
                                onToggleSelection(it.pkgName)
                            } else {
                                when (it) {
                                    is AnimeExtension.Available -> onInstallExtension(it)
                                    is AnimeExtension.Installed -> onOpenExtension(it)
                                    is AnimeExtension.Untrusted -> {
                                        trustState = it
                                    }
                                }
                            }
                        },
                        onLongClickItem = onLongClickItem,
                        onClickItemSecondaryAction = {
                            if (inSelection && isTrustable) {
                                onToggleSelection(it.pkgName)
                            } else {
                                when (it) {
                                    is AnimeExtension.Available -> onOpenWebView(it)
                                    is AnimeExtension.Installed -> onOpenExtension(it)
                                    else -> {}
                                }
                            }
                        },
                        onClickItemUntrust = {
                            if (inSelection && isTrustable) {
                                onToggleSelection(it.pkgName)
                            } else {
                                onUntrustExtension(it)
                            }
                        },
                        onClickItemCancel = onClickItemCancel,
                        onClickItemAction = {
                            if (inSelection && isTrustable) {
                                onToggleSelection(it.pkgName)
                            } else {
                                when (it) {
                                    is AnimeExtension.Available -> onInstallExtension(it)
                                    is AnimeExtension.Installed -> {
                                        if (it.hasUpdate) {
                                            onUpdateExtension(it)
                                        } else {
                                            onOpenExtension(it)
                                        }
                                    }

                                    is AnimeExtension.Untrusted -> {
                                        trustState = it
                                    }
                                }
                            }
                        },
                    )
                }
            }
        }

        if (inSelection) {
            ExtensionTrustSelectionBar(
                selectedCount = state.selectedPkgNames.size,
                onClearSelection = {
                    isSelectionMode = false
                    onClearSelection()
                },
                onSelectAll = onSelectAllTrustable,
                onTrustSelected = {
                    isSelectionMode = false
                    onTrustSelected()
                },
                onUntrustSelected = {
                    isSelectionMode = false
                    onUntrustSelected()
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = contentPadding.calculateBottomPadding()),
            )
        }
    }
    if (trustState != null) {
        ExtensionTrustDialog(
            onClickConfirm = {
                onTrustExtension(trustState!!)
                trustState = null
            },
            onClickDismiss = {
                onUninstallExtension(trustState!!)
                trustState = null
            },
            onDismissRequest = {
                trustState = null
            },
        )
    }
}

@Composable
private fun AnimeExtensionItem(
    item: AnimeExtensionUiModel.Item,
    onClickItem: (AnimeExtension) -> Unit,
    onLongClickItem: (AnimeExtension) -> Unit,
    onClickItemCancel: (AnimeExtension) -> Unit,
    onClickItemAction: (AnimeExtension) -> Unit,
    modifier: Modifier = Modifier,
    onClickItemSecondaryAction: (AnimeExtension) -> Unit,
    onClickItemUntrust: (AnimeExtension.Installed) -> Unit = {},
) {
    val (extension, installStep) = item
    BaseBrowseItem(
        modifier = modifier,
        onClickItem = { onClickItem(extension) },
        onLongClickItem = { onLongClickItem(extension) },
        icon = {
            Box(
                modifier = Modifier
                    .size(40.dp),
                contentAlignment = Alignment.Center,
            ) {
                val idle = installStep.isCompleted()
                if (!idle) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(40.dp),
                        strokeWidth = 2.dp,
                    )
                }

                val padding = if (idle) 0.dp else 8.dp
                AnimeExtensionIcon(
                    extension = extension,
                    modifier = Modifier
                        .matchParentSize()
                        .padding(padding),
                )
            }
        },
        action = {
            AnimeExtensionItemActions(
                extension = extension,
                installStep = installStep,
                onClickItemCancel = onClickItemCancel,
                onClickItemAction = onClickItemAction,
                onClickItemSecondaryAction = onClickItemSecondaryAction,
                onClickItemUntrust = onClickItemUntrust,
            )
        },
    ) {
        AnimeExtensionItemContent(
            extension = extension,
            installStep = installStep,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun AnimeExtensionItemContent(
    extension: AnimeExtension,
    installStep: InstallStep,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(start = MaterialTheme.padding.medium),
    ) {
        val text = buildAnnotatedString {
            if (extension.isTorrent) {
                appendInlineContent(TORRENT_ICON, "(Torrent)")
                append(" ")
            }
            append(extension.name)
        }

        val inlineContent = mapOf(
            Pair(
                TORRENT_ICON,
                InlineTextContent(
                    Placeholder(
                        width = MaterialTheme.typography.bodyMedium.fontSize,
                        height = MaterialTheme.typography.bodyMedium.fontSize,
                        placeholderVerticalAlign = PlaceholderVerticalAlign.Center,
                    ),
                ) {
                    Icon(CustomIcons.Magnet, "")
                },
            ),
        )

        Text(
            text = text,
            inlineContent = inlineContent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium,
        )
        // Won't look good but it's not like we can ellipsize overflowing content
        FlowRow(
            modifier = Modifier.secondaryItemAlpha(),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall),
        ) {
            ProvideTextStyle(value = MaterialTheme.typography.bodySmall) {
                if (extension is AnimeExtension.Installed && extension.lang.isNotEmpty()) {
                    Text(
                        text = LocaleHelper.getSourceDisplayName(
                            extension.lang,
                            LocalContext.current,
                        ),
                    )
                }

                if (extension.versionName.isNotEmpty()) {
                    Text(
                        text = extension.versionName,
                    )
                }

                val warning = when {
                    extension is AnimeExtension.Untrusted -> MR.strings.ext_untrusted
                    extension is AnimeExtension.Installed && extension.isObsolete -> MR.strings.ext_obsolete
                    extension.isNsfw -> MR.strings.ext_nsfw_short
                    else -> null
                }
                if (warning != null) {
                    Text(
                        text = stringResource(warning).uppercase(),
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (!installStep.isCompleted()) {
                    DotSeparatorNoSpaceText()
                    Text(
                        text = when (installStep) {
                            InstallStep.Pending -> stringResource(MR.strings.ext_pending)
                            InstallStep.Downloading -> stringResource(MR.strings.ext_downloading)
                            InstallStep.Installing -> stringResource(MR.strings.ext_installing)
                            else -> error("Must not show non-install process text")
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun AnimeExtensionItemActions(
    extension: AnimeExtension,
    installStep: InstallStep,
    modifier: Modifier = Modifier,
    onClickItemCancel: (AnimeExtension) -> Unit = {},
    onClickItemAction: (AnimeExtension) -> Unit = {},
    onClickItemSecondaryAction: (AnimeExtension) -> Unit = {},
    onClickItemUntrust: (AnimeExtension.Installed) -> Unit = {},
) {
    val isIdle = installStep.isCompleted()

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
    ) {
        when {
            !isIdle -> {
                IconButton(onClick = { onClickItemCancel(extension) }) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(MR.strings.action_cancel),
                    )
                }
            }
            installStep == InstallStep.Error -> {
                IconButton(onClick = { onClickItemAction(extension) }) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = stringResource(MR.strings.action_retry),
                    )
                }
            }
            installStep == InstallStep.Idle -> {
                when (extension) {
                    is AnimeExtension.Installed -> {
                        IconButton(onClick = { onClickItemUntrust(extension) }) {
                            Icon(
                                imageVector = Icons.Outlined.GppBad,
                                contentDescription = "Untrust",
                            )
                        }

                        IconButton(onClick = { onClickItemSecondaryAction(extension) }) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = stringResource(MR.strings.action_settings),
                            )
                        }

                        if (extension.hasUpdate) {
                            IconButton(onClick = { onClickItemAction(extension) }) {
                                Icon(
                                    imageVector = Icons.Outlined.GetApp,
                                    contentDescription = stringResource(MR.strings.ext_update),
                                )
                            }
                        }
                    }
                    is AnimeExtension.Untrusted -> {
                        IconButton(onClick = { onClickItemAction(extension) }) {
                            Icon(
                                imageVector = Icons.Outlined.VerifiedUser,
                                contentDescription = stringResource(MR.strings.ext_trust),
                            )
                        }
                    }
                    is AnimeExtension.Available -> {
                        if (extension.sources.isNotEmpty()) {
                            IconButton(
                                onClick = { onClickItemSecondaryAction(extension) },
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Public,
                                    contentDescription = stringResource(MR.strings.action_open_in_web_view),
                                )
                            }
                        }

                        IconButton(onClick = { onClickItemAction(extension) }) {
                            Icon(
                                imageVector = Icons.Outlined.GetApp,
                                contentDescription = stringResource(MR.strings.ext_install),
                            )
                        }
                    }
                }
            }
        }
    }
}

private const val TORRENT_ICON = "torrentIcon"
