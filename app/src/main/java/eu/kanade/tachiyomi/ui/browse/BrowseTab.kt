package eu.kanade.tachiyomi.ui.browse

import androidx.compose.animation.graphics.res.animatedVectorResource
import androidx.compose.animation.graphics.res.rememberAnimatedVectorPainter
import androidx.compose.animation.graphics.vector.AnimatedImageVector
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import cafe.adriel.voyager.navigator.tab.TabOptions
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.presentation.components.TabContent
import eu.kanade.presentation.components.TabbedScreen
import eu.kanade.presentation.util.Tab
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.ui.browse.anime.extension.AnimeExtensionsScreenModel
import eu.kanade.tachiyomi.ui.browse.anime.extension.animeExtensionsTab
import eu.kanade.tachiyomi.ui.browse.anime.migration.sources.migrateAnimeSourceTab
import eu.kanade.tachiyomi.ui.browse.anime.source.AnimeSourcesScreenModel
import eu.kanade.tachiyomi.ui.browse.anime.source.animeSourcesTab
import eu.kanade.tachiyomi.ui.browse.anime.source.globalsearch.GlobalAnimeSearchScreen
import eu.kanade.tachiyomi.ui.browse.cloudstream.csExtensionsTab
import eu.kanade.tachiyomi.ui.browse.cloudstream.csSourcesTab
import eu.kanade.tachiyomi.ui.browse.manga.extension.MangaExtensionsScreenModel
import eu.kanade.tachiyomi.ui.browse.manga.extension.mangaExtensionsTab
import eu.kanade.tachiyomi.ui.browse.manga.migration.sources.migrateMangaSourceTab
import eu.kanade.tachiyomi.ui.browse.manga.source.mangaSourcesTab
import eu.kanade.tachiyomi.ui.main.MainActivity
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

data object BrowseTab : Tab {

    override val options: TabOptions
        @Composable
        get() {
            val isSelected = LocalTabNavigator.current.current is BrowseTab
            val image = AnimatedImageVector.animatedVectorResource(R.drawable.anim_browse_enter)
            return TabOptions(
                index = 3u,
                title = stringResource(MR.strings.browse),
                icon = rememberAnimatedVectorPainter(image, isSelected),
            )
        }

    // TODO: Find a way to let it open Global Anime/Manga Search depending on what Tab(e.g. Anime/Manga Source Tab) is open
    override suspend fun onReselect(navigator: Navigator) {
        navigator.push(GlobalAnimeSearchScreen())
    }

    enum class SubTab {
        AnimeSources,
        MangaSources,
        CsSources,
        AnimeExtensions,
        MangaExtensions,
        CsExtensions,
    }

    private val switchToSubTabChannel = Channel<SubTab>(1, BufferOverflow.DROP_OLDEST)

    fun showExtension() {
        switchToSubTabChannel.trySend(SubTab.MangaExtensions)
    }

    fun showAnimeExtension() {
        switchToSubTabChannel.trySend(SubTab.AnimeExtensions)
    }

    fun showCsExtension() {
        switchToSubTabChannel.trySend(SubTab.CsExtensions)
    }

    fun showCsSources() {
        switchToSubTabChannel.trySend(SubTab.CsSources)
    }

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val sourcePreferences = remember { Injekt.get<SourcePreferences>() }
        val showAnime by sourcePreferences.showAnimeInBrowse().collectAsState()
        val showManga by sourcePreferences.showMangaInBrowse().collectAsState()
        val showCloudStream by sourcePreferences.showCloudStreamInBrowse().collectAsState()

        // Hoisted for extensions tab's search bar only if corresponding section is enabled
        val mangaExtensionsScreenModel = if (showManga) rememberScreenModel { MangaExtensionsScreenModel() } else null
        val mangaExtensionsState = mangaExtensionsScreenModel?.state?.collectAsState()?.value

        val animeExtensionsScreenModel = if (showAnime) rememberScreenModel { AnimeExtensionsScreenModel() } else null
        val animeExtensionsState = animeExtensionsScreenModel?.state?.collectAsState()?.value

        val animeSourcesScreenModel = if (showAnime) rememberScreenModel { AnimeSourcesScreenModel() } else null

        val animeSources = if (showAnime && animeSourcesScreenModel != null) animeSourcesTab(animeSourcesScreenModel) else null
        val mangaSources = if (showManga) mangaSourcesTab() else null
        val csSources = if (showCloudStream) csSourcesTab() else null
        val animeExtensions = if (showAnime && animeExtensionsScreenModel != null) animeExtensionsTab(animeExtensionsScreenModel) else null
        val mangaExtensions = if (showManga && mangaExtensionsScreenModel != null) mangaExtensionsTab(mangaExtensionsScreenModel) else null
        val csExtensions = if (showCloudStream) csExtensionsTab() else null
        val migrateAnime = if (showAnime) migrateAnimeSourceTab() else null
        val migrateManga = if (showManga) migrateMangaSourceTab() else null

        var animeSubIndex by rememberSaveable { mutableIntStateOf(0) }
        var mangaSubIndex by rememberSaveable { mutableIntStateOf(0) }
        var csSubIndex by rememberSaveable { mutableIntStateOf(0) }

        val animeTab = if (showAnime && animeSources != null && animeExtensions != null && migrateAnime != null) {
            buildGroupedBrowseTab(
                titleRes = AYMR.strings.label_anime,
                subTabs = listOf(
                    MR.strings.label_sources to animeSources,
                    MR.strings.label_extensions to animeExtensions,
                    MR.strings.label_migration to migrateAnime,
                ),
                selectedIndex = animeSubIndex,
                onSelectIndex = { animeSubIndex = it },
            )
        } else {
            null
        }

        val mangaTab = if (showManga && mangaSources != null && mangaExtensions != null && migrateManga != null) {
            buildGroupedBrowseTab(
                titleRes = AYMR.strings.label_manga,
                subTabs = listOf(
                    MR.strings.label_sources to mangaSources,
                    MR.strings.label_extensions to mangaExtensions,
                    MR.strings.label_migration to migrateManga,
                ),
                selectedIndex = mangaSubIndex,
                onSelectIndex = { mangaSubIndex = it },
            )
        } else {
            null
        }

        val csTab = if (showCloudStream && csSources != null && csExtensions != null) {
            buildGroupedBrowseTab(
                titleRes = AYMR.strings.label_cloudstream,
                subTabs = listOf(
                    MR.strings.label_sources to csSources,
                    MR.strings.label_extensions to csExtensions,
                ),
                selectedIndex = csSubIndex,
                onSelectIndex = { csSubIndex = it },
            )
        } else {
            null
        }

        val tabs = listOfNotNull(
            animeTab,
            mangaTab,
            csTab,
        ).ifEmpty {
            listOf(
                buildGroupedBrowseTab(
                    titleRes = AYMR.strings.label_anime,
                    subTabs = listOf(MR.strings.label_sources to (animeSources ?: animeSourcesTab())),
                    selectedIndex = 0,
                    onSelectIndex = {},
                ),
            )
        }.toPersistentList()

        val state = rememberPagerState { tabs.size }

        TabbedScreen(
            titleRes = MR.strings.browse,
            tabs = tabs,
            state = state,
            mangaSearchQuery = mangaExtensionsState?.searchQuery,
            onChangeMangaSearchQuery = { mangaExtensionsScreenModel?.search(it) },
            animeSearchQuery = animeExtensionsState?.searchQuery,
            onChangeAnimeSearchQuery = { animeExtensionsScreenModel?.search(it) },
            scrollable = false,
        )
        val currentTabs by rememberUpdatedState(tabs)
        LaunchedEffect(Unit) {
            switchToSubTabChannel.receiveAsFlow()
                .collectLatest { subTab ->
                    val targetTitleRes = when (subTab) {
                        SubTab.AnimeSources -> {
                            animeSubIndex = 0
                            AYMR.strings.label_anime
                        }
                        SubTab.AnimeExtensions -> {
                            animeSubIndex = 1
                            AYMR.strings.label_anime
                        }
                        SubTab.MangaSources -> {
                            mangaSubIndex = 0
                            AYMR.strings.label_manga
                        }
                        SubTab.MangaExtensions -> {
                            mangaSubIndex = 1
                            AYMR.strings.label_manga
                        }
                        SubTab.CsSources -> {
                            csSubIndex = 0
                            AYMR.strings.label_cloudstream
                        }
                        SubTab.CsExtensions -> {
                            csSubIndex = 1
                            AYMR.strings.label_cloudstream
                        }
                    }
                    val index = currentTabs.indexOfFirst { it.titleRes == targetTitleRes }
                    if (index in 0 until currentTabs.size) {
                        state.scrollToPage(index)
                    }
                }
        }

        LaunchedEffect(Unit) {
            (context as? MainActivity)?.ready = true
        }
    }

    @Composable
    private fun buildGroupedBrowseTab(
        titleRes: StringResource,
        subTabs: List<Pair<StringResource, TabContent>>,
        selectedIndex: Int,
        onSelectIndex: (Int) -> Unit,
    ): TabContent {
        val safeIndex = selectedIndex.coerceIn(0, subTabs.lastIndex)
        val activeSubTab = subTabs[safeIndex].second
        val badgeNumber = subTabs.firstNotNullOfOrNull { it.second.badgeNumber }

        return TabContent(
            titleRes = titleRes,
            badgeNumber = badgeNumber,
            searchEnabled = activeSubTab.searchEnabled,
            actions = activeSubTab.actions,
            numberTitle = activeSubTab.numberTitle,
            cancelAction = activeSubTab.cancelAction,
            navigateUp = activeSubTab.navigateUp,
            content = { contentPadding, snackbarHostState ->
                Column(modifier = Modifier.fillMaxSize()) {
                    if (subTabs.size > 1) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.68f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(3.dp),
                            ) {
                                subTabs.forEachIndexed { index, (labelRes, subTab) ->
                                    val selected = safeIndex == index
                                    val baseLabel = stringResource(labelRes)
                                    val badge = subTab.badgeNumber
                                    val label = if (badge != null && badge > 0) {
                                        "$baseLabel ($badge)"
                                    } else {
                                        baseLabel
                                    }
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(17.dp))
                                            .clickable { onSelectIndex(index) },
                                        shape = RoundedCornerShape(17.dp),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
                                        } else {
                                            Color.Transparent
                                        },
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(vertical = 6.dp, horizontal = 6.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.onSurface
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) {
                        activeSubTab.content(contentPadding, snackbarHostState)
                    }
                }
            },
        )
    }
}
