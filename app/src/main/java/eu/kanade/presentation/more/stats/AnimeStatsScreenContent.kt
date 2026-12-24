package eu.kanade.presentation.more.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.more.stats.data.StatsData
import eu.kanade.presentation.util.toDurationString
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import java.util.Locale
import kotlin.time.DurationUnit
import kotlin.time.toDuration

@Composable
fun AnimeStatsScreenContent(
    state: StatsScreenState.SuccessAnime,
    paddingValues: PaddingValues,
) {
    val statListState = rememberLazyListState()
    LazyColumn(
        state = statListState,
        contentPadding = paddingValues,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { Spacer(modifier = Modifier.height(4.dp)) }
        item {
            OverviewSection(state.overview)
        }
        item {
            TitlesStats(state.titles)
        }
        item {
            EpisodeStats(state.episodes)
        }
        item {
            TrackerStats(state.trackers)
        }
        item {
            Spacer(
                modifier = Modifier
                    .height(24.dp)
                    .navigationBarsPadding(),
            )
        }
    }
}

@Composable
private fun AnimeStatsSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

@Composable
private fun AnimeStatMetricCard(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun LazyItemScope.OverviewSection(
    data: StatsData.AnimeOverview,
) {
    val none = stringResource(MR.strings.none)
    val context = LocalContext.current
    val readDurationString = remember(data.totalSeenDuration) {
        data.totalSeenDuration
            .toDuration(DurationUnit.MILLISECONDS)
            .toDurationString(context, fallback = none)
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AnimeStatsSectionTitle(stringResource(MR.strings.label_overview_section))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AnimeStatMetricCard(
                value = data.libraryAnimeCount.toString(),
                label = stringResource(MR.strings.in_library),
                modifier = Modifier.weight(1f),
            )
            AnimeStatMetricCard(
                value = data.completedAnimeCount.toString(),
                label = stringResource(MR.strings.label_completed_titles),
                modifier = Modifier.weight(1f),
            )
        }
        AnimeStatMetricCard(
            value = readDurationString,
            label = stringResource(AYMR.strings.label_watched_duration),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        )
    }
}

@Composable
private fun LazyItemScope.TitlesStats(
    data: StatsData.AnimeTitles,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AnimeStatsSectionTitle(stringResource(MR.strings.label_titles_section))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AnimeStatMetricCard(
                value = data.startedAnimeCount.toString(),
                label = stringResource(MR.strings.label_started),
                modifier = Modifier.weight(1f),
            )
            AnimeStatMetricCard(
                value = data.localAnimeCount.toString(),
                label = stringResource(MR.strings.label_local),
                modifier = Modifier.weight(1f),
            )
        }
        AnimeStatMetricCard(
            value = data.globalUpdateItemCount.toString(),
            label = stringResource(MR.strings.label_titles_in_global_update),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        )
    }
}

@Composable
private fun LazyItemScope.EpisodeStats(
    data: StatsData.Episodes,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AnimeStatsSectionTitle(stringResource(AYMR.strings.episodes))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AnimeStatMetricCard(
                value = data.totalEpisodeCount.toString(),
                label = stringResource(MR.strings.label_total_chapters),
                modifier = Modifier.weight(1f),
            )
            AnimeStatMetricCard(
                value = data.readEpisodeCount.toString(),
                label = stringResource(AYMR.strings.label_watched_episodes),
                modifier = Modifier.weight(1f),
            )
        }
        AnimeStatMetricCard(
            value = data.downloadCount.toString(),
            label = stringResource(MR.strings.label_downloaded),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        )
    }
}

@Composable
private fun LazyItemScope.TrackerStats(
    data: StatsData.Trackers,
) {
    val notApplicable = stringResource(MR.strings.not_applicable)
    val meanScoreStr = remember(data.trackedTitleCount, data.meanScore) {
        if (data.trackedTitleCount > 0 && !data.meanScore.isNaN()) {
            // All other numbers are localized in English
            "%.2f ★".format(Locale.ENGLISH, data.meanScore)
        } else {
            notApplicable
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AnimeStatsSectionTitle(stringResource(MR.strings.label_tracker_section))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AnimeStatMetricCard(
                value = data.trackedTitleCount.toString(),
                label = stringResource(MR.strings.label_tracked_titles),
                modifier = Modifier.weight(1f),
            )
            AnimeStatMetricCard(
                value = meanScoreStr,
                label = stringResource(MR.strings.label_mean_score),
                modifier = Modifier.weight(1f),
            )
        }
        AnimeStatMetricCard(
            value = data.trackerCount.toString(),
            label = stringResource(MR.strings.label_used),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        )
    }
}
