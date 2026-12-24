package eu.kanade.tachiyomi.ui.library.anime

import androidx.activity.compose.BackHandler
import androidx.compose.animation.graphics.ExperimentalAnimationGraphicsApi
import androidx.compose.animation.graphics.res.animatedVectorResource
import androidx.compose.animation.graphics.res.rememberAnimatedVectorPainter
import androidx.compose.animation.graphics.vector.AnimatedImageVector
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import eu.kanade.core.preference.asState
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.presentation.components.LocalFloatingBottomBarPadding
import eu.kanade.presentation.home.discover.AnimeDiscoverContent
import eu.kanade.presentation.library.components.LibraryToolbarTitle
import eu.kanade.tachiyomi.ui.browse.anime.source.browse.BrowseAnimeSourceScreen
import eu.kanade.tachiyomi.ui.home.discover.AnimeDiscoverScreenModel
import tachiyomi.domain.source.anime.interactor.GetRemoteAnime
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.util.fastAll
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import cafe.adriel.voyager.navigator.tab.TabOptions
import eu.kanade.presentation.category.components.ChangeCategoryDialog
import eu.kanade.presentation.entries.components.LibraryBottomActionMenu
import eu.kanade.presentation.library.DeleteLibraryEntryDialog
import eu.kanade.presentation.library.anime.AnimeLibraryContent
import eu.kanade.presentation.library.anime.AnimeLibrarySettingsDialog
import eu.kanade.presentation.library.components.LibraryToolbar
import eu.kanade.presentation.more.onboarding.GETTING_STARTED_URL
import eu.kanade.presentation.util.Tab
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.library.anime.AnimeLibraryUpdateJob
import eu.kanade.tachiyomi.ui.browse.anime.source.globalsearch.AnimeSourceFilter
import eu.kanade.tachiyomi.ui.browse.anime.source.globalsearch.GlobalAnimeSearchScreen
import eu.kanade.tachiyomi.ui.category.CategoriesTab
import eu.kanade.tachiyomi.ui.entries.anime.AnimeScreen
import eu.kanade.tachiyomi.ui.home.HomeScreen
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.ui.player.settings.PlayerPreferences
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.library.anime.LibraryAnime
import tachiyomi.i18n.MR
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds
import tachiyomi.presentation.core.components.material.PullRefresh
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.EmptyScreenAction
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.util.plus
import tachiyomi.source.local.entries.anime.isLocal
import uy.kohesive.injekt.injectLazy

data object AnimeLibraryTab : Tab {

    @OptIn(ExperimentalAnimationGraphicsApi::class)
    override val options: TabOptions
        @Composable
        get() {
            val title = AYMR.strings.label_anime_library
            val isSelected = LocalTabNavigator.current.current.key == key
            val image = AnimatedImageVector.animatedVectorResource(
                R.drawable.anim_animelibrary_leave,
            )
            return TabOptions(
                index = 0u,
                title = stringResource(title),
                icon = rememberAnimatedVectorPainter(image, isSelected),
            )
        }

    override suspend fun onReselect(navigator: Navigator) {
        requestOpenSettingsSheet()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val haptic = LocalHapticFeedback.current

        val screenModel = rememberScreenModel { AnimeLibraryScreenModel() }
        val settingsScreenModel = rememberScreenModel { AnimeLibrarySettingsScreenModel() }
        val state by screenModel.state.collectAsState()

        val snackbarHostState = remember { SnackbarHostState() }

        val onClickRefresh: (Category?) -> Boolean = { category ->
            val started = AnimeLibraryUpdateJob.startNow(context, category)
            scope.launch {
                val msgRes = if (started) MR.strings.updating_category else MR.strings.update_already_running
                snackbarHostState.showSnackbar(context.stringResource(msgRes))
            }
            started
        }

        suspend fun openEpisode(episode: Episode) {
            val playerPreferences: PlayerPreferences by injectLazy()
            val extPlayer = playerPreferences.alwaysUseExternalPlayer().get()
            MainActivity.startPlayerActivity(context, episode.animeId, episode.id, extPlayer)
        }

        val defaultTitle = stringResource(AYMR.strings.label_anime_library)

        val sourcePreferences: SourcePreferences by injectLazy()
        val showAnimeHome by sourcePreferences.showAnimeHome().asState(scope)
        val animeStartPage by sourcePreferences.animeStartPage().asState(scope)
        val discoverScreenModel = if (showAnimeHome) rememberScreenModel { AnimeDiscoverScreenModel() } else null
        val discoverState = discoverScreenModel?.state?.collectAsState()?.value

        var currentMode by rememberSaveable(animeStartPage) { mutableStateOf(animeStartPage) }
        val effectiveMode = if (showAnimeHome) currentMode else "LIBRARY"
        val isDiscover = effectiveMode == "DISCOVER"

        Scaffold(
            topBar = { scrollBehavior ->
                Column {
                    val activeSearchQuery = if (isDiscover && discoverState != null) discoverState.searchQuery else state.searchQuery
                    val title = if (isDiscover) {
                        LibraryToolbarTitle(
                            text = stringResource(AYMR.strings.tab_discover),
                        )
                    } else {
                        state.getToolbarTitle(
                            defaultTitle = defaultTitle,
                            defaultCategoryTitle = stringResource(MR.strings.label_default),
                            page = screenModel.activeCategoryIndex,
                        )
                    }
                    val tabVisible = state.showCategoryTabs && state.categories.size > 1 && !isDiscover
                    LibraryToolbar(
                        hasActiveFilters = state.hasActiveFilters && !isDiscover,
                        selectedCount = if (!isDiscover) state.selection.size else 0,
                        title = title,
                        onClickUnselectAll = screenModel::clearSelection,
                        onClickSelectAll = { screenModel.selectAll(screenModel.activeCategoryIndex) },
                        onClickInvertSelection = {
                            screenModel.invertSelection(
                                screenModel.activeCategoryIndex,
                            )
                        },
                        onClickFilter = screenModel::showSettingsDialog,
                        onClickRefresh = {
                            if (isDiscover && discoverScreenModel != null) {
                                discoverScreenModel.refresh()
                            } else {
                                onClickRefresh(
                                    state.categories.getOrNull(screenModel.activeCategoryIndex),
                                )
                            }
                        },
                        onClickGlobalUpdate = { onClickRefresh(null) },
                        onClickOpenRandomEntry = {
                            scope.launch {
                                val randomItem = screenModel.getRandomAnimelibItemForCurrentCategory()
                                if (randomItem != null) {
                                    navigator.push(AnimeScreen(randomItem.libraryAnime.anime.id))
                                } else {
                                    snackbarHostState.showSnackbar(
                                        context.stringResource(MR.strings.information_no_entries_found),
                                    )
                                }
                            }
                        },
                        searchQuery = activeSearchQuery,
                        onSearchQueryChange = { q ->
                            if (isDiscover && discoverScreenModel != null) {
                                discoverScreenModel.search(q)
                            } else {
                                screenModel.search(q)
                            }
                        },
                        onSearch = { q ->
                            if (isDiscover && q.isNotBlank()) {
                                navigator.push(GlobalAnimeSearchScreen(searchQuery = q, initialFilter = AnimeSourceFilter.All))
                            }
                        },
                        scrollBehavior = scrollBehavior.takeIf { !tabVisible }, // For scroll overlay when no tab
                    )

                    if (showAnimeHome && activeSearchQuery == null && state.selection.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(4.dp),
                            ) {
                                val tabs = listOf(
                                    Triple("DISCOVER", AYMR.strings.tab_discover, Icons.Outlined.Explore),
                                    Triple("LIBRARY", AYMR.strings.tab_library, Icons.Outlined.CollectionsBookmark),
                                )
                                tabs.forEach { (mode, titleRes, icon) ->
                                    val selected = effectiveMode == mode
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(20.dp))
                                            .clickable { currentMode = mode },
                                        shape = RoundedCornerShape(20.dp),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
                                        } else {
                                            Color.Transparent
                                        },
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                                tint = if (selected) {
                                                    MaterialTheme.colorScheme.onSurface
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = stringResource(titleRes),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.onSurface
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            bottomBar = {
                if (effectiveMode == "LIBRARY") {
                    LibraryBottomActionMenu(
                        visible = state.selectionMode,
                        onChangeCategoryClicked = screenModel::openChangeCategoryDialog,
                        onMarkAsViewedClicked = { screenModel.markSeenSelection(true) },
                        onMarkAsUnviewedClicked = { screenModel.markSeenSelection(false) },
                        onDownloadClicked = screenModel::runDownloadActionSelection
                            .takeIf { state.selection.fastAll { !it.anime.isLocal() } },
                        onDeleteClicked = screenModel::openDeleteAnimeDialog,
                        isManga = false,
                    )
                }
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        ) { rawContentPadding ->
            val contentPadding = rawContentPadding + PaddingValues(bottom = LocalFloatingBottomBarPadding.current)
            when {
                isDiscover && discoverState != null && discoverScreenModel != null -> {
                    AnimeDiscoverContent(
                        state = discoverState,
                        contentPadding = contentPadding,
                        onRefresh = discoverScreenModel::refresh,
                        onAnimeClick = { navigator.push(AnimeScreen(it.id, true)) },
                        onAnimeLongClick = { anime ->
                            navigator.push(AnimeScreen(anime.id, true))
                        },
                        onMorePopularClick = {
                            discoverState.currentSource?.let {
                                navigator.push(
                                    BrowseAnimeSourceScreen(
                                        sourceId = it.id,
                                        listingQuery = GetRemoteAnime.QUERY_POPULAR,
                                    ),
                                )
                            }
                        },
                        onMoreLatestClick = {
                            discoverState.currentSource?.let {
                                navigator.push(
                                    BrowseAnimeSourceScreen(
                                        sourceId = it.id,
                                        listingQuery = GetRemoteAnime.QUERY_LATEST,
                                    ),
                                )
                            }
                        },
                        onSelectSource = discoverScreenModel::selectSource,
                        onTogglePin = discoverScreenModel::togglePin,
                        onExploreExtensionsClick = {
                            scope.launch {
                                HomeScreen.openTab(HomeScreen.Tab.Browse(toExtensions = true, anime = true))
                            }
                        },
                        onGlobalSearchClick = { q ->
                            navigator.push(GlobalAnimeSearchScreen(searchQuery = q, initialFilter = AnimeSourceFilter.All))
                        },
                    )
                }
                state.isLoading -> LoadingScreen(Modifier.padding(contentPadding))
                state.searchQuery.isNullOrEmpty() && !state.hasActiveFilters && state.isLibraryEmpty -> {
                    val handler = LocalUriHandler.current
                    var isRefreshing by remember { mutableStateOf(false) }
                    PullRefresh(
                        refreshing = isRefreshing,
                        onRefresh = {
                            onClickRefresh(null)
                            scope.launch {
                                isRefreshing = true
                                delay(1.seconds)
                                isRefreshing = false
                            }
                        },
                        enabled = true,
                        indicatorPadding = contentPadding,
                    ) {
                        EmptyScreen(
                            stringRes = MR.strings.information_empty_library,
                            modifier = Modifier.padding(contentPadding),
                            actions = persistentListOf(
                                EmptyScreenAction(
                                    stringRes = AYMR.strings.tab_discover,
                                    icon = Icons.Outlined.Explore,
                                    onClick = { currentMode = "DISCOVER" },
                                ),
                                EmptyScreenAction(
                                    stringRes = MR.strings.getting_started_guide,
                                    icon = Icons.AutoMirrored.Outlined.HelpOutline,
                                    onClick = { handler.openUri(GETTING_STARTED_URL) },
                                ),
                            ),
                        )
                    }
                }
                else -> {
                    AnimeLibraryContent(
                        categories = state.categories,
                        searchQuery = state.searchQuery,
                        selection = state.selection,
                        contentPadding = contentPadding,
                        currentPage = { screenModel.activeCategoryIndex },
                        hasActiveFilters = state.hasActiveFilters,
                        showPageTabs = state.showCategoryTabs || !state.searchQuery.isNullOrEmpty(),
                        onChangeCurrentPage = { screenModel.activeCategoryIndex = it },
                        onAnimeClicked = remember(navigator) {
                            { navigator.push(AnimeScreen(it)) }
                        },
                        onContinueWatchingClicked = { it: LibraryAnime ->
                            scope.launchIO {
                                val episode = screenModel.getNextUnseenEpisode(it.anime)
                                if (episode != null) openEpisode(episode)
                            }
                            Unit
                        }.takeIf { state.showAnimeContinueButton },
                        onToggleSelection = screenModel::toggleSelection,
                        onToggleRangeSelection = {
                            screenModel.toggleRangeSelection(it)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onRefresh = onClickRefresh,
                        onGlobalSearchClicked = {
                            navigator.push(
                                GlobalAnimeSearchScreen(screenModel.state.value.searchQuery ?: ""),
                            )
                        },
                        getNumberOfAnimeForCategory = { state.getAnimeCountForCategory(it) },
                        getDisplayMode = { screenModel.getDisplayMode() },
                        getColumnsForOrientation = {
                            screenModel.getColumnsPreferenceForCurrentOrientation(
                                it,
                            )
                        },
                    ) { state.getAnimelibItemsByPage(it) }
                }
            }
        }

        val onDismissRequest = screenModel::closeDialog
        when (val dialog = state.dialog) {
            is AnimeLibraryScreenModel.Dialog.SettingsSheet -> run {
                val category = state.categories.getOrNull(screenModel.activeCategoryIndex)
                if (category == null) {
                    onDismissRequest()
                    return@run
                }
                AnimeLibrarySettingsDialog(
                    onDismissRequest = onDismissRequest,
                    screenModel = settingsScreenModel,
                    category = category,
                )
            }
            is AnimeLibraryScreenModel.Dialog.ChangeCategory -> {
                ChangeCategoryDialog(
                    initialSelection = dialog.initialSelection,
                    onDismissRequest = onDismissRequest,
                    onEditCategories = {
                        screenModel.clearSelection()
                        navigator.push(CategoriesTab)
                    },
                    onConfirm = { include, exclude ->
                        screenModel.clearSelection()
                        screenModel.setAnimeCategories(dialog.anime, include, exclude)
                    },
                )
            }
            is AnimeLibraryScreenModel.Dialog.DeleteAnime -> {
                DeleteLibraryEntryDialog(
                    containsLocalEntry = dialog.anime.any(Anime::isLocal),
                    onDismissRequest = onDismissRequest,
                    onConfirm = { deleteAnime, deleteEpisode ->
                        screenModel.removeAnimes(dialog.anime, deleteAnime, deleteEpisode)
                        screenModel.clearSelection()
                    },
                    isManga = false,
                )
            }
            null -> {}
        }

        val isDiscoverSearching = isDiscover && discoverState?.searchQuery != null
        BackHandler(enabled = isDiscoverSearching || state.selectionMode || state.searchQuery != null) {
            when {
                isDiscoverSearching -> discoverScreenModel?.search(null)
                state.selectionMode -> screenModel.clearSelection()
                state.searchQuery != null -> screenModel.search(null)
            }
        }

        LaunchedEffect(state.selectionMode, state.dialog) {
            HomeScreen.showBottomNav(!state.selectionMode)
        }

        LaunchedEffect(state.isLoading) {
            if (!state.isLoading) {
                (context as? MainActivity)?.ready = true
            }
        }

        LaunchedEffect(Unit) {
            launch { queryEvent.receiveAsFlow().collect(screenModel::search) }
            launch { requestSettingsSheetEvent.receiveAsFlow().collectLatest { screenModel.showSettingsDialog() } }
        }
    }

    // For invoking search from other screen
    private val queryEvent = Channel<String>()
    suspend fun search(query: String) = queryEvent.send(query)

    // For opening settings sheet in LibraryController
    private val requestSettingsSheetEvent = Channel<Unit>()
    private suspend fun requestOpenSettingsSheet() = requestSettingsSheetEvent.send(Unit)
}
