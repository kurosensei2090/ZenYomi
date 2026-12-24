package eu.kanade.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.icerock.moko.resources.StringResource
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.TabText
import tachiyomi.presentation.core.i18n.stringResource

val LocalFloatingBottomBarPadding = compositionLocalOf { 0.dp }

@Composable
fun TabbedScreen(
    titleRes: StringResource?,
    tabs: ImmutableList<TabContent>,
    modifier: Modifier = Modifier,
    state: PagerState = rememberPagerState { tabs.size },
    mangaSearchQuery: String? = null,
    onChangeMangaSearchQuery: (String?) -> Unit = {},
    scrollable: Boolean = false,
    animeSearchQuery: String? = null,
    onChangeAnimeSearchQuery: (String?) -> Unit = {},

) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(tabs.size) {
        if (tabs.isNotEmpty() && state.currentPage >= tabs.size) {
            state.scrollToPage(tabs.lastIndex)
        }
    }

    Scaffold(
        topBar = {
            if (titleRes != null && tabs.isNotEmpty()) {
                val safePage = state.currentPage.coerceIn(0, tabs.lastIndex)
                val tab = tabs.getOrNull(safePage) ?: tabs.first()
                val searchEnabled = tab.searchEnabled

                val isManga = tab.titleRes == AYMR.strings.label_manga ||
                    tab.titleRes == AYMR.strings.label_manga_sources ||
                    tab.titleRes == AYMR.strings.label_manga_extensions ||
                    tab.titleRes == AYMR.strings.label_migration_manga

                val actualQuery = if (isManga) mangaSearchQuery else animeSearchQuery
                val actualOnChange = if (isManga) onChangeMangaSearchQuery else onChangeAnimeSearchQuery

                SearchToolbar(
                    titleContent = {
                        AppBarTitle(
                            stringResource(titleRes),
                            modifier = modifier,
                            null,
                            tab.numberTitle,
                        )
                    },
                    searchEnabled = searchEnabled,
                    searchQuery = if (searchEnabled) actualQuery else null,
                    onChangeSearchQuery = actualOnChange,
                    actions = { AppBarActions(tab.actions) },
                    navigateUp = tab.navigateUp,
                )
            }
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { contentPadding ->
        Column(
            modifier = Modifier.padding(
                top = contentPadding.calculateTopPadding(),
                start = contentPadding.calculateStartPadding(LocalLayoutDirection.current),
                end = contentPadding.calculateEndPadding(LocalLayoutDirection.current),
            ),
        ) {
            if (scrollable) {
                FlexibleTabRow(
                    scrollable = true,
                    selectedTabIndex = if (tabs.isNotEmpty()) state.currentPage.coerceIn(0, tabs.lastIndex) else 0,
                ) {
                    tabs.forEachIndexed { index, tab ->
                        Tab(
                            selected = state.currentPage == index,
                            onClick = {
                                scope.launch {
                                    if (kotlin.math.abs(state.currentPage - index) > 1) {
                                        state.scrollToPage(index)
                                    } else {
                                        state.animateScrollToPage(index)
                                    }
                                }
                            },
                            text = {
                                TabText(
                                    text = stringResource(tab.titleRes),
                                    badgeCount = tab.badgeNumber,
                                )
                            },
                            unselectedContentColor = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            } else if (tabs.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.75f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .zIndex(1f),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                    ) {
                        tabs.forEachIndexed { index, tab ->
                            val selected = state.currentPage == index
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable {
                                        scope.launch {
                                            if (kotlin.math.abs(state.currentPage - index) > 1) {
                                                state.scrollToPage(index)
                                            } else {
                                                state.animateScrollToPage(index)
                                            }
                                        }
                                    },
                                shape = RoundedCornerShape(20.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
                                } else {
                                    Color.Transparent
                                },
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    TabText(
                                        text = stringResource(tab.titleRes),
                                        badgeCount = tab.badgeNumber,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalPager(
                modifier = Modifier.fillMaxSize(),
                state = state,
                verticalAlignment = Alignment.Top,
                beyondViewportPageCount = 0,
                key = { page -> tabs.getOrNull(page)?.titleRes?.resourceId ?: page },
            ) { page ->
                tabs.getOrNull(page)?.content(
                    PaddingValues(
                        bottom = contentPadding.calculateBottomPadding() + LocalFloatingBottomBarPadding.current,
                    ),
                    snackbarHostState,
                )
            }
        }
    }
}

data class TabContent(
    val titleRes: StringResource,
    val badgeNumber: Int? = null,
    val searchEnabled: Boolean = false,
    val actions: ImmutableList<AppBar.AppBarAction> = persistentListOf(),
    val content: @Composable (contentPadding: PaddingValues, snackbarHostState: SnackbarHostState) -> Unit,
    val numberTitle: Int = 0,
    val cancelAction: () -> Unit = {},
    val navigateUp: (() -> Unit)? = null,
)

@Composable
private fun FlexibleTabRow(
    scrollable: Boolean,
    selectedTabIndex: Int,
    block: @Composable () -> Unit,
) {
    return if (scrollable) {
        ScrollableTabRow(
            selectedTabIndex = selectedTabIndex,
            edgePadding = 13.dp,
            modifier = Modifier.zIndex(1f),
        ) {
            block()
        }
    } else {
        PrimaryTabRow(
            selectedTabIndex = selectedTabIndex,
            modifier = Modifier.zIndex(1f),
        ) {
            block()
        }
    }
}
