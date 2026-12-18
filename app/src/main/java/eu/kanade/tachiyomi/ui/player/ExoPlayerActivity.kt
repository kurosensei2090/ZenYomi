package eu.kanade.tachiyomi.ui.player

import android.annotation.SuppressLint
import android.app.PictureInPictureParams
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Typeface
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.util.Rational
import android.util.TypedValue
import android.view.WindowManager
import eu.kanade.tachiyomi.data.download.anime.AnimeDownloadJob
import eu.kanade.tachiyomi.data.torrent.service.TorrentServerService
import eu.kanade.tachiyomi.ui.player.controls.components.PlayerLoadingStatusBadge
import eu.kanade.tachiyomi.ui.player.controls.components.dialogs.ExoSubtitleStyleDialog
import eu.kanade.tachiyomi.ui.player.controls.components.dialogs.SubtitleTranslateDialog
import eu.kanade.tachiyomi.ui.player.controls.components.dialogs.TranslationEngineDialog
import eu.kanade.tachiyomi.ui.player.controls.components.panels.SubtitlesBorderStyle
import eu.kanade.tachiyomi.ui.player.settings.AudioPreferences
import eu.kanade.tachiyomi.ui.player.settings.SubtitlePreferences
import eu.kanade.tachiyomi.ui.player.utils.SubtitleTranslator
import androidx.media3.exoplayer.DefaultLoadControl
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioCapabilities
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.SingleSampleMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.SubtitleView
import androidx.media3.ui.PlayerView
import eu.kanade.presentation.theme.TachiyomiTheme
import eu.kanade.tachiyomi.animesource.model.Hoster
import eu.kanade.tachiyomi.animesource.model.Track
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.extension.anime.cloudstream.CloudStreamAnimeSource
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.ui.base.activity.BaseActivity
import eu.kanade.tachiyomi.ui.player.loader.EpisodeLoader
import eu.kanade.tachiyomi.ui.player.loader.HosterLoader
import eu.kanade.tachiyomi.ui.player.settings.PlayerPreferences
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entries.anime.interactor.GetAnime
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.history.anime.interactor.UpsertAnimeHistory
import tachiyomi.domain.history.anime.model.AnimeHistoryUpdate
import tachiyomi.domain.items.episode.interactor.GetEpisodesByAnimeId
import tachiyomi.domain.items.episode.interactor.UpdateEpisode
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.items.episode.model.EpisodeUpdate
import tachiyomi.domain.items.episode.service.getEpisodeSort
import java.io.File
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.Date

/**
 * Track representation for ExoPlayer audio and subtitle stream tracks.
 */
data class ExoTrackInfo(
    val group: Tracks.Group,
    val trackIndex: Int,
    val name: String,
    val language: String,
    val isSelected: Boolean,
    val sourceUrl: String? = null,
    val embeddedSubIndex: Int = -1,
    val mimeType: String? = null,
)

/**
 * Track representation for ExoPlayer video quality stream tracks.
 */
data class ExoVideoQualityInfo(
    val group: Tracks.Group,
    val trackIndex: Int,
    val height: Int,
    val width: Int,
    val bitrate: Int,
    val isSelected: Boolean,
) {
    val resolutionLabel: String
        get() = "${height}p" + (if (width > 0) " (${width}x${height})" else "")
}

/**
 * Native Android ExoPlayer engine with full CloudStream player UI overlay and episode switching.
 */
class ExoPlayerActivity : BaseActivity() {

    private var player: ExoPlayer? = null
    private var playerView: PlayerView? = null

    private var animeId: Long = -1L
    private var episodeId: Long = -1L

    private var currentAnime: Anime? = null
    private var currentEpisode: Episode? = null
    private var allEpisodes: List<Episode> = emptyList()
    private var currentHosters: List<Hoster> = emptyList()
    private var currentVideo: Video? = null

    private val playerPreferences: PlayerPreferences by lazy { Injekt.get() }
    private val networkHelper: NetworkHelper by lazy { Injekt.get() }
    private val getAnime: GetAnime by lazy { Injekt.get() }
    private val getEpisodesByAnimeId: GetEpisodesByAnimeId by lazy { Injekt.get() }
    private val updateEpisode: UpdateEpisode by lazy { Injekt.get() }
    private val upsertAnimeHistory: UpsertAnimeHistory by lazy { Injekt.get() }
    private val sourceManager: AnimeSourceManager by lazy { Injekt.get() }

    private var currentLoadingJob: Job? = null

    // State holders
    private var currentEpisodeIdState = mutableLongStateOf(-1L)
    private var isPlayingState = mutableStateOf(false)
    private var isBufferingState = mutableStateOf(true)
    private var loadingStatusTextState = mutableStateOf("Searching servers…")
    private var positionState = mutableLongStateOf(0L)
    private var durationState = mutableLongStateOf(0L)
    private var animeTitleState = mutableStateOf("")
    private var episodeNameState = mutableStateOf("")
    private var qualityInfoState = mutableStateOf("")
    private var speedState = mutableFloatStateOf(1.0f)
    private var resizeModeState = mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT)
    private var hasPrevEpisodeState = mutableStateOf(false)
    private var hasNextEpisodeState = mutableStateOf(false)
    private var episodesListState = mutableStateOf<List<Episode>>(emptyList())
    private var hostersListState = mutableStateOf<List<Hoster>>(emptyList())
    private var selectedHosterNameState = mutableStateOf("")
    private val failedHosterNames = mutableSetOf<String>()
    private var availableSubtitlesState = mutableStateOf<List<ExoTrackInfo>>(emptyList())
    private var availableAudioTracksState = mutableStateOf<List<ExoTrackInfo>>(emptyList())
    private var availableVideoQualitiesState = mutableStateOf<List<ExoVideoQualityInfo>>(emptyList())
    private var selectedQualityLabelState = mutableStateOf("Auto")
    private var isSubtitleDisabledState = mutableStateOf(false)
    private var isInPipModeState = mutableStateOf(false)
    private var showStatsOverlayState = mutableStateOf(false)
    private val externalSubtitleConfigs = mutableListOf<MediaItem.SubtitleConfiguration>()
    private var pendingSelectedSubtitleLabel: String? = null
    private var pipReceiver: BroadcastReceiver? = null
    private var isPipClosing = false
    private var playerSessionId: Long = 0L
    private var isTranslatingSubtitlesState = mutableStateOf(false)
    private var translationProgressState = mutableStateOf(0 to 0)
    private var pendingTranslateLang: String = "en"

    private val subtitlePickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            addExternalSubtitle(uri)
        }
    }

    private val translateSubtitlePickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            translateExternalSubtitle(uri, pendingTranslateLang)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        volumeControlStream = AudioManager.STREAM_MUSIC
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (audioManager != null) {
            val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            val isMuted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                audioManager.isStreamMute(AudioManager.STREAM_MUSIC)
            } else {
                curVol == 0
            }
            if (isMuted || curVol == 0) {
                val targetVol = (maxVol / 2).coerceAtLeast(1)
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
            }
        }

        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        hideSystemUI()

        val directUrl = intent.getStringExtra(EXTRA_DIRECT_STREAM_URL)
        animeId = intent.getLongExtra(EXTRA_ANIME_ID, -1L)
        episodeId = intent.getLongExtra(EXTRA_EPISODE_ID, -1L)
        currentEpisodeIdState.longValue = episodeId

        if (directUrl.isNullOrBlank() && (animeId == -1L || episodeId == -1L)) {
            toast("Invalid episode parameters")
            finish()
            return
        }

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    saveProgress()
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                        playerPreferences.enablePip().get() &&
                        playerPreferences.pipOnExit().get() &&
                        player?.isPlaying == true
                    ) {
                        enterPip()
                    } else {
                        finish()
                    }
                }
            },
        )

        setContent {
            TachiyomiTheme {
                ExoPlayerScreen()
            }
        }

        lifecycleScope.launch {
            CloudStreamAnimeSource.discoveredHostersFlow.collect { event ->
                val ep = currentEpisode
                if (ep != null && (ep.url == event.episodeUrl || event.episodeUrl.endsWith(ep.url) || ep.url.endsWith(event.episodeUrl))) {
                    val updatedList = hostersListState.value.toMutableList()
                    var hasChanges = false
                    for (newHoster in event.hosters) {
                        val existingIdx = updatedList.indexOfFirst { it.hosterName.equals(newHoster.hosterName, ignoreCase = true) }
                        if (existingIdx != -1) {
                            val existing = updatedList[existingIdx]
                            val existingVids = existing.videoList.orEmpty()
                            val newVids = (newHoster.videoList.orEmpty()).filter { nv ->
                                existingVids.none { it.videoUrl == nv.videoUrl || it.videoTitle == nv.videoTitle }
                            }
                            if (newVids.isNotEmpty()) {
                                updatedList[existingIdx] = existing.copy(videoList = existingVids + newVids)
                                hasChanges = true
                            }
                        } else {
                            updatedList.add(newHoster)
                            hasChanges = true
                        }
                    }
                    if (hasChanges) {
                        hostersListState.value = updatedList
                        currentHosters = updatedList
                    }
                }
            }
        }

        if (!directUrl.isNullOrBlank()) {
            playDirectStreamFromIntent(intent)
        } else {
            loadEpisodeAndPlay(episodeId)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val newDirectUrl = intent.getStringExtra(EXTRA_DIRECT_STREAM_URL)
        if (!newDirectUrl.isNullOrBlank()) {
            playDirectStreamFromIntent(intent)
            return
        }
        val newAnimeId = intent.getLongExtra(EXTRA_ANIME_ID, -1L)
        val newEpisodeId = intent.getLongExtra(EXTRA_EPISODE_ID, -1L)
        if (newAnimeId != -1L && newEpisodeId != -1L) {
            val isDifferentAnime = newAnimeId != animeId
            animeId = newAnimeId
            episodeId = newEpisodeId
            currentEpisodeIdState.longValue = newEpisodeId
            saveProgress()
            if (isDifferentAnime) {
                currentAnime = null
                allEpisodes = emptyList()
                episodesListState.value = emptyList()
            }
            loadEpisodeAndPlay(newEpisodeId, 0L)
        }
    }

    private fun hideSystemUI() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insetsController.hide(WindowInsetsCompat.Type.systemBars())
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun onResume() {
        super.onResume()
        volumeControlStream = AudioManager.STREAM_MUSIC
        hideSystemUI()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemUI()
        }
    }

    private fun loadEpisodeAndPlay(targetEpisodeId: Long, resumePosition: Long = -1L) {
        playerSessionId = CloudStreamAnimeSource.beginPlayerSession()
        currentLoadingJob?.cancel()
        currentLoadingJob = lifecycleScope.launch {
            try {
                // Halt any currently running playback immediately so it doesn't continue in the background
                player?.stop()
                player?.clearMediaItems()
                externalSubtitleConfigs.clear()
                pendingSelectedSubtitleLabel = null

                currentEpisode = null
                currentHosters = emptyList()
                hostersListState.value = emptyList()
                selectedHosterNameState.value = ""
                failedHosterNames.clear()
                currentVideo = null
                qualityInfoState.value = ""
                availableSubtitlesState.value = emptyList()
                availableAudioTracksState.value = emptyList()
                availableVideoQualitiesState.value = emptyList()
                selectedQualityLabelState.value = "Auto"

                isBufferingState.value = true
                loadingStatusTextState.value = "Searching servers…"
                currentEpisodeIdState.longValue = targetEpisodeId
                episodeId = targetEpisodeId

                val anime = if (currentAnime?.id == animeId) {
                    currentAnime!!
                } else {
                    currentAnime = null
                    allEpisodes = emptyList()
                    episodesListState.value = emptyList()
                    withContext(Dispatchers.IO) { getAnime.await(animeId) }
                }
                if (anime == null) {
                    toast("Failed to load anime details")
                    finish()
                    return@launch
                }
                currentAnime = anime
                animeTitleState.value = anime.title

                if (allEpisodes.isEmpty() || allEpisodes.none { it.animeId == anime.id }) {
                    val rawEpisodes = withContext(Dispatchers.IO) { getEpisodesByAnimeId.await(animeId) }
                    allEpisodes = rawEpisodes.sortedWith(getEpisodeSort(anime, sortDescending = false))
                    episodesListState.value = allEpisodes
                }

                val episode = allEpisodes.find { it.id == targetEpisodeId }
                if (episode == null) {
                    toast("Episode not found")
                    isBufferingState.value = false
                    return@launch
                }

                currentEpisode = episode
                episodeNameState.value = episode.name

                val currIdx = allEpisodes.indexOfFirst { it.id == episode.id }
                hasPrevEpisodeState.value = currIdx > 0
                hasNextEpisodeState.value = currIdx != -1 && currIdx < allEpisodes.size - 1

                val source = sourceManager.get(anime.source) ?: run {
                    toast("Source not found")
                    finish()
                    return@launch
                }

                val hosters = withContext(Dispatchers.IO) {
                    EpisodeLoader.getHosters(episode, anime, source)
                }
                currentHosters = hosters
                hostersListState.value = hosters

                if (hosters.isEmpty()) {
                    toast("No servers available for this episode")
                    isBufferingState.value = false
                    return@launch
                }

                val initialHosterName = intent.getStringExtra(EXTRA_INITIAL_HOSTER_NAME)
                intent.removeExtra(EXTRA_INITIAL_HOSTER_NAME)
                val preferredServer = eu.kanade.tachiyomi.ui.player.loader.PreferredServerPreferences
                    .getPreferredServer(this@ExoPlayerActivity, source.id)
                val targetHoster = if (!initialHosterName.isNullOrEmpty()) {
                    hosters.find { it.hosterName.equals(initialHosterName, ignoreCase = true) }
                } else if (preferredServer != null) {
                    val matched = eu.kanade.tachiyomi.ui.player.loader.PreferredServerPreferences
                        .findMatchingHoster(hosters, preferredServer)
                    if (matched == null && hosters.any { it.hosterName != Hoster.NO_HOSTER_LIST }) {
                        toast("Preferred server $preferredServer unavailable for ${episode.name}")
                    }
                    matched
                } else {
                    null
                }

                val preferredQuality = eu.kanade.tachiyomi.ui.player.loader.PreferredServerPreferences
                    .getPreferredQuality(this@ExoPlayerActivity, source.id)
                val hosterAndVideo = withContext(Dispatchers.IO) {
                    if (targetHoster != null) {
                        try {
                            val chosenVideo = resolveFirstPlayableVideo(source, targetHoster, preferredQuality)
                            if (chosenVideo != null) {
                                Pair(targetHoster, chosenVideo)
                            } else {
                                HosterLoader.getBestHosterAndVideo(source, hosters)
                            }
                        } catch (e: Exception) {
                            HosterLoader.getBestHosterAndVideo(source, hosters)
                        }
                    } else {
                        HosterLoader.getBestHosterAndVideo(source, hosters)
                    }
                }

                if (hosterAndVideo == null || hosterAndVideo.second.videoUrl.isEmpty()) {
                    val startPos = if (resumePosition >= 0) resumePosition else episode.lastSecondSeen
                    switchToNextServer(startPos, "No playable stream found")
                    return@launch
                }

                val (chosenHoster, bestVideo) = hosterAndVideo
                selectedHosterNameState.value = chosenHoster.hosterName
                loadingStatusTextState.value = "Connecting to ${chosenHoster.hosterName}…"
                currentVideo = bestVideo
                qualityInfoState.value = buildString {
                    append(bestVideo.videoTitle.ifEmpty { "Default" })
                    if (!bestVideo.quality.isNullOrEmpty() && bestVideo.quality != bestVideo.videoTitle) {
                        append(" • ${bestVideo.quality}")
                    }
                }

                val startPos = if (resumePosition >= 0) resumePosition else episode.lastSecondSeen
                initExoPlayer(bestVideo, startPos)
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                logcat(LogPriority.ERROR, t) { "ExoPlayer loading error: ${t.message}" }
                toast("Error loading episode: ${t.message}")
                isBufferingState.value = false
            }
        }
    }

    private suspend fun resolveFirstPlayableVideo(
        source: eu.kanade.tachiyomi.animesource.AnimeSource,
        hoster: Hoster,
        preferredQuality: String?,
    ): Video? {
        val hosterState = EpisodeLoader.loadHosterVideos(source, hoster)
        if (hosterState !is eu.kanade.tachiyomi.ui.player.controls.components.sheets.HosterState.Ready ||
            hosterState.videoList.isEmpty()
        ) {
            return null
        }
        val candidates = eu.kanade.tachiyomi.ui.player.loader.PreferredServerPreferences
            .prioritizeVideosByQuality(hosterState.videoList, preferredQuality)
        for (candidate in candidates) {
            try {
                val resolved = HosterLoader.getResolvedVideo(source, candidate)
                if (resolved != null && resolved.videoUrl.isNotEmpty()) {
                    return resolved
                }
            } catch (_: Throwable) {
            }
        }
        return null
    }

    private fun switchToNextServer(resumePosition: Long = -1L, reason: String? = null) {
        val currentHosterName = selectedHosterNameState.value
        if (currentHosterName.isNotEmpty()) {
            failedHosterNames.add(currentHosterName)
        }

        val allHosters = hostersListState.value
        val availableHosters = allHosters.filter { it.hosterName !in failedHosterNames }

        if (availableHosters.isEmpty()) {
            toast(if (!reason.isNullOrEmpty()) "All servers failed ($reason)" else "All servers failed")
            isBufferingState.value = false
            return
        }

        val nextHoster = availableHosters.first()
        val currentPosSec = if (resumePosition >= 0) {
            resumePosition
        } else {
            (player?.currentPosition ?: 0L) / 1000L
        }

        toast(
            if (currentHosterName.isNotEmpty()) {
                "Server '$currentHosterName' failed. Switching to '${nextHoster.hosterName}'..."
            } else {
                "Switching to '${nextHoster.hosterName}'..."
            }
        )

        lifecycleScope.launch {
            try {
                isBufferingState.value = true
                val source = sourceManager.get(currentAnime?.source ?: -1L) ?: run {
                    isBufferingState.value = false
                    return@launch
                }
                val preferredQuality = eu.kanade.tachiyomi.ui.player.loader.PreferredServerPreferences
                    .getPreferredQuality(this@ExoPlayerActivity, source.id)
                val chosenVideo = withContext(Dispatchers.IO) {
                    resolveFirstPlayableVideo(source, nextHoster, preferredQuality)
                }

                if (chosenVideo != null) {
                    currentVideo = chosenVideo
                    selectedHosterNameState.value = nextHoster.hosterName
                    loadingStatusTextState.value = "Switching to ${nextHoster.hosterName}…"
                    qualityInfoState.value = chosenVideo.videoTitle
                    initExoPlayer(chosenVideo, currentPosSec)
                } else {
                    failedHosterNames.add(nextHoster.hosterName)
                    switchToNextServer(currentPosSec, "Failed to load from ${nextHoster.hosterName}")
                }
            } catch (e: Throwable) {
                if (e is CancellationException) throw e
                failedHosterNames.add(nextHoster.hosterName)
                switchToNextServer(currentPosSec, e.message)
            }
        }
    }

    private fun createMediaSource(video: Video): MediaSource {
        val client = networkHelper.client.newBuilder().build()
        val httpDataSourceFactory = OkHttpDataSource.Factory(client).apply {
            setUserAgent(networkHelper.defaultUserAgentProvider())
            val headersMap = mutableMapOf<String, String>()
            video.headers?.forEach { (k, v) ->
                headersMap[k] = v
            }
            if (headersMap.isNotEmpty()) {
                setDefaultRequestProperties(headersMap)
            }
        }
        val dataSourceFactory = DefaultDataSource.Factory(this, httpDataSourceFactory)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)

        val allSubtitleConfigs = mutableListOf<MediaItem.SubtitleConfiguration>()

        // Embedded / network subtitle tracks from video object
        if (video.subtitleTracks.isNotEmpty()) {
            for (track in video.subtitleTracks) {
                try {
                    val path = (Uri.parse(track.url).path ?: track.url).lowercase()
                    val mimeType = when {
                        path.endsWith(".vtt") -> MimeTypes.TEXT_VTT
                        path.endsWith(".srt") -> MimeTypes.APPLICATION_SUBRIP
                        path.endsWith(".ass") || path.endsWith(".ssa") -> MimeTypes.TEXT_SSA
                        else -> MimeTypes.APPLICATION_SUBRIP
                    }
                    val subConfig = MediaItem.SubtitleConfiguration.Builder(Uri.parse(track.url))
                        .setId(track.url)
                        .setLabel(track.lang)
                        .setMimeType(mimeType)
                        .setLanguage(track.lang)
                        .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                        .build()
                    allSubtitleConfigs.add(subConfig)
                } catch (e: Throwable) {
                    logcat(LogPriority.WARN, e) { "Failed to create subtitle source for ${track.url}" }
                }
            }
        }

        // Attach local external sidecar subtitle files directly to MediaItem.SubtitleConfiguration
        if (externalSubtitleConfigs.isNotEmpty()) {
            allSubtitleConfigs.addAll(externalSubtitleConfigs)
        }

        // Auto-attach saved translated subtitles for this episode
        val savedEpId = currentEpisode?.id ?: episodeId
        val existingUris = allSubtitleConfigs.map { it.uri }.toSet()
        for (savedFile in SubtitleTranslator.getSavedTranslatedForEpisode(this, savedEpId)) {
            val savedUri = Uri.fromFile(savedFile)
            if (savedUri in existingUris) continue
            val ext = savedFile.extension.lowercase()
            val mimeType = when (ext) {
                "vtt" -> MimeTypes.TEXT_VTT
                "ass", "ssa" -> MimeTypes.TEXT_SSA
                else -> MimeTypes.APPLICATION_SUBRIP
            }
            allSubtitleConfigs.add(
                MediaItem.SubtitleConfiguration.Builder(savedUri)
                    .setId(savedFile.nameWithoutExtension)
                    .setMimeType(mimeType)
                    .setLabel(savedFile.nameWithoutExtension)
                    .setLanguage("und")
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                    .build(),
            )
        }

        // Build main video media item with all subtitles attached
        val mediaItem = MediaItem.Builder()
            .setUri(video.videoUrl)
            .setSubtitleConfigurations(allSubtitleConfigs)
            .build()
        val videoSource = mediaSourceFactory.createMediaSource(mediaItem)

        val extraSources = mutableListOf<MediaSource>(videoSource)

        // Additional audio tracks if present
        if (video.audioTracks.isNotEmpty()) {
            for (audioTrack in video.audioTracks) {
                val audioItem = MediaItem.Builder()
                    .setUri(audioTrack.url)
                    .build()
                extraSources.add(mediaSourceFactory.createMediaSource(audioItem))
            }
        }

        return if (extraSources.size > 1) {
            MergingMediaSource(*extraSources.toTypedArray())
        } else {
            videoSource
        }
    }

    private fun decodeSubtitleToUtf8(rawBytes: ByteArray): ByteArray {
        if (rawBytes.size >= 3 &&
            rawBytes[0] == 0xEF.toByte() &&
            rawBytes[1] == 0xBB.toByte() &&
            rawBytes[2] == 0xBF.toByte()
        ) {
            return rawBytes.copyOfRange(3, rawBytes.size)
        }
        if (rawBytes.size >= 2 &&
            rawBytes[0] == 0xFF.toByte() &&
            rawBytes[1] == 0xFE.toByte()
        ) {
            return String(rawBytes, 2, rawBytes.size - 2, Charsets.UTF_16LE).toByteArray(Charsets.UTF_8)
        }
        if (rawBytes.size >= 2 &&
            rawBytes[0] == 0xFE.toByte() &&
            rawBytes[1] == 0xFF.toByte()
        ) {
            return String(rawBytes, 2, rawBytes.size - 2, Charsets.UTF_16BE).toByteArray(Charsets.UTF_8)
        }
        val utf8Decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
            .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
        return try {
            utf8Decoder.decode(java.nio.ByteBuffer.wrap(rawBytes)).toString().toByteArray(Charsets.UTF_8)
        } catch (_: java.nio.charset.CharacterCodingException) {
            val fallbackCharset = runCatching { java.nio.charset.Charset.forName("windows-1256") }
                .getOrDefault(Charsets.ISO_8859_1)
            String(rawBytes, fallbackCharset).toByteArray(Charsets.UTF_8)
        }
    }

    private fun addExternalSubtitle(uri: Uri) {
        try {
            var displayName = "External Subtitle"
            contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex != -1 && cursor.moveToFirst()) {
                    val n = cursor.getString(nameIndex)
                    if (!n.isNullOrBlank()) displayName = n
                }
            }

            // Copy subtitle stream to local cache directory, converting legacy encodings (e.g. windows-1256/UTF-16) to UTF-8
            val subCacheDir = File(cacheDir, "subtitles").apply { mkdirs() }
            val rawBytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("Unable to read subtitle file")
            val utf8Bytes = decodeSubtitleToUtf8(rawBytes)

            // Sniff format from filename or decoded content
            var mimeType = MimeTypes.APPLICATION_SUBRIP
            var ext = "srt"
            val lowerName = displayName.lowercase()
            if (lowerName.endsWith(".vtt")) {
                mimeType = MimeTypes.TEXT_VTT
                ext = "vtt"
            } else if (lowerName.endsWith(".ass") || lowerName.endsWith(".ssa")) {
                mimeType = MimeTypes.TEXT_SSA
                ext = if (lowerName.endsWith(".ssa")) "ssa" else "ass"
            } else if (lowerName.endsWith(".srt")) {
                mimeType = MimeTypes.APPLICATION_SUBRIP
                ext = "srt"
            } else if (utf8Bytes.isNotEmpty()) {
                val header = String(utf8Bytes, 0, minOf(utf8Bytes.size, 1024), Charsets.UTF_8)
                if (header.contains("WEBVTT", ignoreCase = true)) {
                    mimeType = MimeTypes.TEXT_VTT
                    ext = "vtt"
                } else if (header.contains("[Script Info]", ignoreCase = true) || header.contains("[Events]", ignoreCase = true)) {
                    mimeType = MimeTypes.TEXT_SSA
                    ext = "ass"
                }
            }

            val baseSafeName = displayName.substringBeforeLast('.').replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val localSubFile = File(subCacheDir, "${System.currentTimeMillis()}_${baseSafeName}.$ext")
            localSubFile.outputStream().use { it.write(utf8Bytes) }

            val targetUri = if (localSubFile.exists() && localSubFile.length() > 0) {
                Uri.fromFile(localSubFile)
            } else {
                uri
            }

            val subConfig = MediaItem.SubtitleConfiguration.Builder(targetUri)
                .setId(displayName)
                .setMimeType(mimeType)
                .setLabel(displayName)
                .setLanguage("und")
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()

            externalSubtitleConfigs.add(subConfig)
            pendingSelectedSubtitleLabel = displayName

            val exo = player
            val video = currentVideo
            if (exo != null && video != null) {
                val currentPos = exo.currentPosition
                val wasPlaying = exo.isPlaying
                exo.trackSelectionParameters = exo.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .build()
                isSubtitleDisabledState.value = false
                val mediaSource = createMediaSource(video)
                exo.setMediaSource(mediaSource, currentPos)
                exo.prepare()
                if (wasPlaying) exo.play()
                toast("Loaded subtitle: $displayName")
            }
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Failed to load external subtitle: ${e.message}" }
            toast("Failed to load subtitle: ${e.message}")
        }
    }

    private fun translateExternalSubtitle(uri: Uri, targetLang: String) {
        if (isTranslatingSubtitlesState.value) return
        Injekt.get<SubtitlePreferences>().subtitleTranslationTargetLang().set(targetLang)
        val epId = currentEpisode?.id ?: episodeId
        lifecycleScope.launch {
            isTranslatingSubtitlesState.value = true
            translationProgressState.value = 0 to 0
            try {
                val result = SubtitleTranslator.translateFromUri(
                    context = this@ExoPlayerActivity,
                    client = Injekt.get<NetworkHelper>().client,
                    uri = uri,
                    targetLang = targetLang,
                    episodeId = epId,
                    onProgress = { done, total -> translationProgressState.value = done to total },
                )
                addExternalSubtitle(Uri.fromFile(result.file))
                result.exportedLocation?.let { toast("Saved to $it") }
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "Failed to translate external subtitle" }
                toast("Translation failed: ${e.message}")
            } finally {
                isTranslatingSubtitlesState.value = false
            }
        }
    }

    private fun downloadSourceSubtitle(track: Track) {
        val httpSource = currentAnime?.let { sourceManager.get(it.source) } as? AnimeHttpSource
        val client = httpSource?.client ?: networkHelper.client
        val videoHeaders = currentVideo?.headers
        val sourceHeaders = httpSource?.headers
        val defaultUa = networkHelper.defaultUserAgentProvider()
        val animeName = currentAnime?.title.orEmpty()
        val epName = currentEpisode?.name.orEmpty()
        val label = listOf(animeName, epName, track.lang).filter { it.isNotBlank() }.joinToString(" - ")
        toast("Downloading subtitle...")
        lifecycleScope.launch {
            try {
                val savedPath = SubtitleTranslator.downloadOriginalSubtitleToDownloads(
                    context = this@ExoPlayerActivity,
                    client = client,
                    url = track.url,
                    label = label.ifBlank { track.lang },
                    headers = videoHeaders,
                    sourceHeaders = sourceHeaders,
                    defaultUserAgent = defaultUa,
                )
                toast("Saved subtitle to $savedPath")
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "Failed to download source subtitle" }
                toast("Subtitle download failed: ${e.message}")
            }
        }
    }

    private fun downloadExoSubtitleTrack(sub: ExoTrackInfo) {
        val httpSource = currentAnime?.let { sourceManager.get(it.source) } as? AnimeHttpSource
        val client = httpSource?.client ?: networkHelper.client
        val videoHeaders = currentVideo?.headers
        val sourceHeaders = httpSource?.headers
        val defaultUa = networkHelper.defaultUserAgentProvider()
        val animeName = currentAnime?.title.orEmpty()
        val epName = currentEpisode?.name.orEmpty()
        val trackDesc = listOf(sub.name, sub.language)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" ")
            .ifBlank { "Subtitle" }
        val label = listOf(animeName, epName, trackDesc).filter { it.isNotBlank() }.joinToString(" - ")

        lifecycleScope.launch {
            try {
                val savedPath = if (!sub.sourceUrl.isNullOrBlank()) {
                    toast("Downloading subtitle...")
                    SubtitleTranslator.downloadOriginalSubtitleToDownloads(
                        context = this@ExoPlayerActivity,
                        client = client,
                        url = sub.sourceUrl,
                        label = label,
                        headers = videoHeaders,
                        sourceHeaders = sourceHeaders,
                        defaultUserAgent = defaultUa,
                    )
                } else {
                    val videoUrl = currentVideo?.videoUrl.orEmpty()
                    if (videoUrl.isBlank() || sub.embeddedSubIndex < 0) {
                        throw IllegalStateException("Subtitle track source is unavailable")
                    }
                    toast("Extracting subtitle...")
                    SubtitleTranslator.extractEmbeddedSubtitleToDownloads(
                        context = this@ExoPlayerActivity,
                        videoUrl = videoUrl,
                        embeddedSubIndex = sub.embeddedSubIndex,
                        label = label,
                        codecHint = sub.mimeType,
                        headers = videoHeaders,
                        sourceHeaders = sourceHeaders,
                        defaultUserAgent = defaultUa,
                    )
                }
                toast("Saved subtitle to $savedPath")
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "Failed to download subtitle track" }
                toast("Subtitle download failed: ${e.message}")
            }
        }
    }

    private fun translateSourceSubtitle(track: Track, targetLang: String) {
        if (isTranslatingSubtitlesState.value) return
        Injekt.get<SubtitlePreferences>().subtitleTranslationTargetLang().set(targetLang)
        val httpSource = currentAnime?.let { sourceManager.get(it.source) } as? AnimeHttpSource
        val client = httpSource?.client ?: networkHelper.client
        val videoHeaders = currentVideo?.headers
        val sourceHeaders = httpSource?.headers
        val defaultUa = networkHelper.defaultUserAgentProvider()
        val epId = currentEpisode?.id ?: episodeId
        lifecycleScope.launch {
            isTranslatingSubtitlesState.value = true
            translationProgressState.value = 0 to 0
            try {
                val result = SubtitleTranslator.translateFromUrl(
                    context = this@ExoPlayerActivity,
                    client = client,
                    url = track.url,
                    label = track.lang,
                    targetLang = targetLang,
                    headers = videoHeaders,
                    sourceHeaders = sourceHeaders,
                    defaultUserAgent = defaultUa,
                    episodeId = epId,
                    onProgress = { done, total -> translationProgressState.value = done to total },
                )
                addExternalSubtitle(Uri.fromFile(result.file))
                result.exportedLocation?.let { toast("Saved to $it") }
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "Failed to translate source subtitle" }
                toast("Translation failed: ${e.message}")
            } finally {
                isTranslatingSubtitlesState.value = false
            }
        }
    }

    private fun initExoPlayer(video: Video, startPositionSeconds: Long) {
        if (TorrentServerService.isTorrentUrl(video.videoUrl)) {
            isBufferingState.value = true
            loadingStatusTextState.value = "Starting TorrServer…"
            lifecycleScope.launch {
                try {
                    val playableUrl = withContext(Dispatchers.IO) {
                        TorrentServerService.resolvePlayableUrl(video.videoUrl, video.videoTitle, video.headers)
                    }
                    val resolvedVideo = video.copy(videoUrl = playableUrl)
                    currentVideo = resolvedVideo
                    initExoPlayer(resolvedVideo, startPositionSeconds)
                } catch (e: Exception) {
                    logcat(LogPriority.ERROR, e) { "Torrent playback failed in ExoPlayer: ${e.message}" }
                    isBufferingState.value = false
                    loadingStatusTextState.value = ""
                    toast("Torrent error: ${e.message}")
                }
            }
            return
        }

        val client = networkHelper.client.newBuilder().build()
        val httpDataSourceFactory = OkHttpDataSource.Factory(client).apply {
            setUserAgent(networkHelper.defaultUserAgentProvider())
            val headersMap = mutableMapOf<String, String>()
            video.headers?.forEach { (k, v) ->
                headersMap[k] = v
            }
            if (headersMap.isNotEmpty()) {
                setDefaultRequestProperties(headersMap)
            }
        }
        val dataSourceFactory = DefaultDataSource.Factory(this, httpDataSourceFactory)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink? {
                return DefaultAudioSink.Builder(context)
                    .setAudioCapabilities(AudioCapabilities.getCapabilities(context))
                    .setEnableFloatOutput(true)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .build()
            }
        }.apply {
            setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
            setEnableDecoderFallback(true)
        }

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                30_000,
                60_000,
                2_000,
                5_000,
            )
            .setBackBuffer(30_000, true)
            .build()

        // Reuse existing player if available to prevent Surface detachment or recreation flicker
        val exo = player ?: ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setSeekBackIncrementMs(10000L)
            .setSeekForwardIncrementMs(10000L)
            .build().also { newPlayer ->
                player = newPlayer
                playerView?.player = newPlayer

                newPlayer.addListener(
                    object : Player.Listener {
                        override fun onIsPlayingChanged(isPlaying: Boolean) {
                            isPlayingState.value = isPlaying
                            updatePipParams()
                        }

                        override fun onPlaybackStateChanged(state: Int) {
                            isBufferingState.value = (state == Player.STATE_BUFFERING)
                            if (state == Player.STATE_BUFFERING) {
                                val pct = newPlayer.bufferedPercentage
                                loadingStatusTextState.value = if (pct in 1..99) {
                                    "Buffering ($pct%)…"
                                } else {
                                    "Buffering…"
                                }
                            } else if (state == Player.STATE_READY) {
                                durationState.longValue = newPlayer.duration.coerceAtLeast(0L)
                                updatePipParams()
                            } else if (state == Player.STATE_ENDED) {
                                markEpisodeSeen()
                                playNextEpisodeIfExists()
                            }
                        }

                        override fun onTracksChanged(tracks: Tracks) {
                            val subs = mutableListOf<ExoTrackInfo>()
                            val audios = mutableListOf<ExoTrackInfo>()
                            val videos = mutableListOf<ExoVideoQualityInfo>()
                            var embeddedSubIdx = 0
                            val savedEpId = currentEpisode?.id ?: episodeId
                            val savedSubFiles = SubtitleTranslator.getSavedTranslatedForEpisode(
                                this@ExoPlayerActivity,
                                savedEpId,
                            ).associateBy { it.nameWithoutExtension }

                            for (group in tracks.groups) {
                                val type = group.type
                                val isAudio = type == C.TRACK_TYPE_AUDIO ||
                                    (group.length > 0 && group.getTrackFormat(0).sampleMimeType?.startsWith("audio/") == true)
                                if (type == C.TRACK_TYPE_TEXT) {
                                    for (i in 0 until group.length) {
                                        val format = group.getTrackFormat(i)
                                        val lang = format.language?.uppercase() ?: ""
                                        val label = format.label ?: format.id ?: if (lang.isNotEmpty()) lang else "Subtitle ${subs.size + 1}"
                                        val selected = group.isTrackSelected(i)
                                        val idStr = format.id.orEmpty()
                                        val isUrlSource = idStr.startsWith("http://") ||
                                            idStr.startsWith("https://") ||
                                            idStr.startsWith("content://") ||
                                            idStr.startsWith("file://") ||
                                            idStr.startsWith("/")
                                        val savedMatch = savedSubFiles[idStr] ?: savedSubFiles[format.label.orEmpty()]
                                        val extConfigMatch = externalSubtitleConfigs.firstOrNull {
                                            (it.id != null && it.id == format.id) ||
                                                (it.label != null && it.label == format.label)
                                        }
                                        val resolvedSourceUrl = when {
                                            isUrlSource -> idStr
                                            savedMatch != null -> Uri.fromFile(savedMatch).toString()
                                            extConfigMatch != null -> extConfigMatch.uri.toString()
                                            else -> null
                                        }
                                        val embIdx = if (resolvedSourceUrl == null) embeddedSubIdx++ else -1
                                        subs.add(
                                            ExoTrackInfo(
                                                group = group,
                                                trackIndex = i,
                                                name = label,
                                                language = lang,
                                                isSelected = selected,
                                                sourceUrl = resolvedSourceUrl,
                                                embeddedSubIndex = embIdx,
                                                mimeType = format.sampleMimeType,
                                            ),
                                        )
                                    }
                                } else if (isAudio) {
                                    for (i in 0 until group.length) {
                                        val format = group.getTrackFormat(i)
                                        val lang = format.language?.uppercase() ?: ""
                                        val label = format.label ?: if (lang.isNotEmpty()) lang else "Audio ${audios.size + 1}"
                                        val selected = group.isTrackSelected(i)
                                        audios.add(ExoTrackInfo(group, i, label, lang, selected))
                                    }
                                } else if (type == C.TRACK_TYPE_VIDEO) {
                                    for (i in 0 until group.length) {
                                        val format = group.getTrackFormat(i)
                                        if (format.height > 0) {
                                            val selected = group.isTrackSelected(i)
                                            videos.add(ExoVideoQualityInfo(group, i, format.height, format.width, format.bitrate, selected))
                                        }
                                    }
                                }
                            }

                            availableSubtitlesState.value = subs
                            availableAudioTracksState.value = audios

                            // Auto-select pending external subtitle if requested
                            val pendingLabel = pendingSelectedSubtitleLabel
                            if (pendingLabel != null) {
                                val targetSub = subs.find {
                                    it.name.equals(pendingLabel, ignoreCase = true) ||
                                        it.group.getTrackFormat(it.trackIndex).label?.equals(pendingLabel, ignoreCase = true) == true ||
                                        it.group.getTrackFormat(it.trackIndex).id?.equals(pendingLabel, ignoreCase = true) == true
                                } ?: subs.lastOrNull()
                                if (targetSub != null) {
                                    val exoInstance = player ?: newPlayer
                                    exoInstance.trackSelectionParameters = exoInstance.trackSelectionParameters
                                        .buildUpon()
                                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                        .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                                        .setOverrideForType(TrackSelectionOverride(targetSub.group.mediaTrackGroup, targetSub.trackIndex))
                                        .build()
                                    isSubtitleDisabledState.value = false
                                    pendingSelectedSubtitleLabel = null
                                }
                            }

                            if (audios.isNotEmpty() && !audios.any { it.isSelected }) {
                                val firstAudio = audios.first()
                                newPlayer.trackSelectionParameters = newPlayer.trackSelectionParameters
                                    .buildUpon()
                                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                                    .setOverrideForType(TrackSelectionOverride(firstAudio.group.mediaTrackGroup, firstAudio.trackIndex))
                                    .build()
                            }
                            val distinctVideos = videos.groupBy { it.height }
                                .mapValues { entry -> entry.value.maxByOrNull { it.bitrate } ?: entry.value.first() }
                                .values
                                .sortedByDescending { it.height }
                            availableVideoQualitiesState.value = distinctVideos
                            isSubtitleDisabledState.value = newPlayer.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)
                        }

                        override fun onPlayerError(error: PlaybackException) {
                            logcat(LogPriority.WARN, error) { "ExoPlayer error: ${error.message}" }
                            if (externalSubtitleConfigs.isNotEmpty()) {
                                toast("Subtitle error: ${error.message ?: "Failed to display subtitle"}")
                                externalSubtitleConfigs.clear()
                                pendingSelectedSubtitleLabel = null
                                currentVideo?.let { vid ->
                                    val exo = player ?: return
                                    val curPos = exo.currentPosition
                                    val wasPlaying = exo.isPlaying
                                    val mediaSource = createMediaSource(vid)
                                    exo.setMediaSource(mediaSource, curPos)
                                    exo.prepare()
                                    if (wasPlaying) exo.play()
                                }
                                return
                            }
                            val remaining = hostersListState.value.filter { it.hosterName !in failedHosterNames && it.hosterName != selectedHosterNameState.value }
                            if (playerPreferences.autoServerSwitch().get() && remaining.isNotEmpty()) {
                                switchToNextServer(reason = error.errorCodeName)
                            } else {
                                isBufferingState.value = false
                                loadingStatusTextState.value = ""
                                val isCodecOrFormatError = error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
                                    error.errorCode == PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED ||
                                    error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ||
                                    error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
                                    error.errorCode == PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED
                                if (isCodecOrFormatError) {
                                    saveProgress(blocking = true)
                                    toast("Hardware decoder failed. Retrying in MPV Player...")
                                    val targetAnimeId = currentAnime?.id ?: animeId
                                    val targetEpisodeId = currentEpisodeIdState.longValue.takeIf { it != -1L } ?: episodeId
                                    val intent = PlayerActivity.newIntent(this@ExoPlayerActivity, targetAnimeId, targetEpisodeId)
                                    startActivity(intent)
                                    finish()
                                    return
                                }
                                toast("Playback error: ${error.message ?: error.errorCodeName}")
                            }
                        }
                    },
                )
            }

        // Clean slate for new media: clear stale overrides, reset volume
        exo.stop()
        exo.clearMediaItems()
        exo.volume = 1.0f

        val audioLangs = Injekt.get<AudioPreferences>().preferredAudioLanguages().get()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toTypedArray()
        val subLangs = Injekt.get<SubtitlePreferences>().preferredSubLanguages().get()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toTypedArray()

        val paramsBuilder = exo.trackSelectionParameters
            .buildUpon()
            .clearOverrides()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
        if (audioLangs.isNotEmpty()) {
            paramsBuilder.setPreferredAudioLanguages(*audioLangs)
        }
        if (subLangs.isNotEmpty()) {
            paramsBuilder.setPreferredTextLanguages(*subLangs)
        }
        exo.trackSelectionParameters = paramsBuilder.build()

        val mediaSource = createMediaSource(video)
        exo.setMediaSource(mediaSource)
        exo.setPlaybackSpeed(speedState.value)

        if (startPositionSeconds > 0) {
            exo.seekTo(startPositionSeconds * 1000L)
        }

        exo.prepare()
        exo.playWhenReady = true
    }

    private fun playPreviousEpisodeIfExists() {
        val currIdx = allEpisodes.indexOfFirst { it.id == currentEpisodeIdState.longValue }
        if (currIdx > 0) {
            val prev = allEpisodes[currIdx - 1]
            if (playerPreferences.pipEpisodeToasts().get()) {
                toast("Playing: ${prev.name}")
            }
            loadEpisodeAndPlay(prev.id, 0L)
        }
    }

    private fun playNextEpisodeIfExists() {
        val currIdx = allEpisodes.indexOfFirst { it.id == currentEpisodeIdState.longValue }
        if (currIdx != -1 && currIdx < allEpisodes.size - 1) {
            val next = allEpisodes[currIdx + 1]
            if (playerPreferences.pipEpisodeToasts().get()) {
                toast("Playing: ${next.name}")
            }
            loadEpisodeAndPlay(next.id, 0L)
        }
    }

    private fun saveProgress(blocking: Boolean = false) {
        val exo = player ?: return
        val episode = currentEpisode ?: return
        val currentPositionSec = exo.currentPosition / 1000L
        val totalSec = exo.duration / 1000L

        if (totalSec > 0 && currentPositionSec >= 0) {
            val progressThreshold = playerPreferences.progressPreference().get()
            val isWatched = (currentPositionSec.toFloat() / totalSec.toFloat()) >= progressThreshold
            val persist: suspend () -> Unit = {
                updateEpisode.await(
                    EpisodeUpdate(
                        id = episode.id,
                        lastSecondSeen = currentPositionSec,
                        totalSeconds = totalSec,
                        seen = isWatched || episode.seen,
                    ),
                )
                upsertAnimeHistory.await(
                    AnimeHistoryUpdate(
                        episodeId = episode.id,
                        seenAt = Date(),
                    ),
                )
            }
            if (blocking) {
                kotlinx.coroutines.runBlocking(Dispatchers.IO) {
                    runCatching { persist() }
                }
            } else {
                CoroutineScope(Dispatchers.IO + NonCancellable).launch {
                    persist()
                }
            }
        }
    }

    private fun markEpisodeSeen() {
        val episode = currentEpisode ?: return
        val exo = player ?: return
        val totalSec = exo.duration / 1000L

        CoroutineScope(Dispatchers.IO + NonCancellable).launch {
            updateEpisode.await(
                EpisodeUpdate(
                    id = episode.id,
                    lastSecondSeen = totalSec,
                    totalSeconds = totalSec,
                    seen = true,
                ),
            )
            upsertAnimeHistory.await(
                AnimeHistoryUpdate(
                    episodeId = episode.id,
                    seenAt = Date(),
                ),
            )
        }
    }

    private fun createPipParams(): PictureInPictureParams {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            error("PiP is not supported on Android < O")
        }
        val builder = PictureInPictureParams.Builder()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val animeTitle = animeTitleState.value
            val epName = episodeNameState.value
            if (animeTitle.isNotBlank()) {
                builder.setTitle(animeTitle)
            }
            if (epName.isNotBlank()) {
                builder.setSubtitle(epName)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val autoEnter = playerPreferences.pipOnExit().get()
            val isPlaying = player?.isPlaying == true
            builder.setAutoEnterEnabled(isPlaying && autoEnter)
            builder.setSeamlessResizeEnabled(isPlaying && autoEnter)
        }
        val currIdx = allEpisodes.indexOfFirst { it.id == episodeId }
        val actions = createPipActions(
            context = this,
            isPaused = player?.isPlaying != true,
            replaceWithPrevious = playerPreferences.pipReplaceWithPrevious().get(),
            playlistCount = allEpisodes.size,
            playlistPosition = currIdx.coerceAtLeast(0),
        )
        builder.setActions(actions)

        try {
            val videoFormat = player?.videoFormat
            if (videoFormat != null && videoFormat.width > 0 && videoFormat.height > 0) {
                val ratio = videoFormat.width.toFloat() / videoFormat.height.toFloat()
                if (ratio in 0.42f..2.38f) {
                    builder.setAspectRatio(Rational(videoFormat.width, videoFormat.height))
                } else {
                    builder.setAspectRatio(Rational(16, 9))
                }
            } else {
                builder.setAspectRatio(Rational(16, 9))
            }
        } catch (_: Throwable) {
            builder.setAspectRatio(Rational(16, 9))
        }

        return builder.build()
    }

    private fun updatePipParams() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                if (isInPictureInPictureMode) {
                    setPictureInPictureParams(createPipParams())
                }
            } catch (_: Throwable) {}
        }
    }

    private fun enterPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val params = createPipParams()
                enterPictureInPictureMode(params)
            } catch (_: Throwable) {}
        }
    }

    private fun selectVideoQuality(track: ExoVideoQualityInfo?) {
        val exo = player ?: return
        val params = exo.trackSelectionParameters.buildUpon()
        if (track == null) {
            params.clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            params.setMaxVideoSize(Int.MAX_VALUE, Int.MAX_VALUE)
            selectedQualityLabelState.value = "Auto"
            qualityInfoState.value = currentVideo?.videoTitle?.let { "$it • Auto" } ?: "Auto"
        } else {
            params.clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            params.setOverrideForType(TrackSelectionOverride(track.group.mediaTrackGroup, track.trackIndex))
            selectedQualityLabelState.value = "${track.height}p"
            qualityInfoState.value = currentVideo?.videoTitle?.let { "$it • ${track.height}p" } ?: "${track.height}p"
        }
        exo.trackSelectionParameters = params.build()
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    private fun registerPipReceiver() {
        if (pipReceiver == null) {
            pipReceiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    if (intent == null || intent.action != PIP_INTENTS_FILTER) return
                    when (intent.getIntExtra(PIP_INTENT_ACTION, 0)) {
                        PIP_PAUSE -> player?.pause()
                        PIP_PLAY -> player?.play()
                        PIP_NEXT -> playNextEpisodeIfExists()
                        PIP_PREVIOUS -> playPreviousEpisodeIfExists()
                        PIP_SKIP -> {
                            player?.let { p ->
                                val target = (p.currentPosition + 10_000L).coerceIn(0L, p.duration.coerceAtLeast(0L))
                                p.seekTo(target)
                            }
                        }
                    }
                    updatePipParams()
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(pipReceiver, IntentFilter(PIP_INTENTS_FILTER), RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(pipReceiver, IntentFilter(PIP_INTENTS_FILTER))
            }
        }
    }

    private fun unregisterPipReceiver() {
        pipReceiver?.let {
            try {
                unregisterReceiver(it)
            } catch (_: Exception) {}
            pipReceiver = null
        }
    }

    private fun releasePlayerAndFinish() {
        currentLoadingJob?.cancel()
        currentLoadingJob = null
        unregisterPipReceiver()
        saveProgress()
        player?.let { p ->
            try {
                p.stop()
                p.clearMediaItems()
                p.release()
            } catch (_: Throwable) {}
        }
        player = null
        playerView = null
        if (!isFinishing) {
            finish()
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        isInPipModeState.value = isInPictureInPictureMode
        playerView?.useController = false
        if (!isInPictureInPictureMode) {
            unregisterPipReceiver()
            if (isPipClosing || isFinishing) {
                releasePlayerAndFinish()
            }
        } else {
            isPipClosing = false
            updatePipParams()
            registerPipReceiver()
            player?.play()
        }

        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
    }

    override fun onPause() {
        super.onPause()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode && !isFinishing && !isPipClosing) {
            return
        }
        saveProgress()
        player?.pause()
    }

    override fun onStop() {
        super.onStop()
        saveProgress()
        player?.pause()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode) {
            isPipClosing = true
            releasePlayerAndFinish()
            return
        }

        if (isFinishing || isPipClosing) {
            releasePlayerAndFinish()
        }
    }

    override fun onDestroy() {
        CloudStreamAnimeSource.cancelExtractionIfSession(playerSessionId)
        if (!AnimeDownloadJob.isRunning(this)) {
            TorrentServerService.stop()
        }
        super.onDestroy()
        releasePlayerAndFinish()
    }

    // -------------------------------------------------------------
    // Compose CloudStream Player UI
    // -------------------------------------------------------------
    @Composable
    private fun ExoPlayerScreen() {
        val isPlaying by isPlayingState
        val isBuffering by isBufferingState
        val loadingStatusText by loadingStatusTextState
        val duration by durationState
        val animeTitle by animeTitleState
        val episodeName by episodeNameState
        val qualityInfo by qualityInfoState
        val speed by speedState
        val resizeMode by resizeModeState
        val hasPrevEpisode by hasPrevEpisodeState
        val hasNextEpisode by hasNextEpisodeState
        val episodesList by episodesListState
        val currentEpisodeId by currentEpisodeIdState
        val hostersList by hostersListState
        val availableSubtitles by availableSubtitlesState
        val availableAudioTracks by availableAudioTracksState
        val availableVideoQualities by availableVideoQualitiesState
        val selectedQualityLabel by selectedQualityLabelState
        val isSubtitleDisabled by isSubtitleDisabledState
        val isInPipMode by isInPipModeState

        var currentPosition by remember { mutableLongStateOf(0L) }
        var isScrubbing by remember { mutableStateOf(false) }
        var scrubPosition by remember { mutableFloatStateOf(0f) }

        var controlsVisible by remember { mutableStateOf(true) }
        var isLocked by remember { mutableStateOf(false) }
        var showUnlockBriefly by remember { mutableStateOf(false) }
        var userInteractionTick by remember { mutableIntStateOf(0) }

        var showEpisodesDialog by remember { mutableStateOf(false) }
        var showServersDialog by remember { mutableStateOf(false) }
        var showQualityDialog by remember { mutableStateOf(false) }
        var showSpeedDialog by remember { mutableStateOf(false) }
        var showTracksDialog by remember { mutableStateOf(false) }
        var showTranslateFileDialog by remember { mutableStateOf(false) }
        var showTranslateSourceDialog by remember { mutableStateOf(false) }
        var showDownloadSourceDialog by remember { mutableStateOf(false) }
        var showEngineDialog by remember { mutableStateOf(false) }
        var showSubtitleStyleDialog by remember { mutableStateOf(false) }
        var subtitleStyleVersion by remember { mutableIntStateOf(0) }
        val subtitlePrefs = remember { Injekt.get<SubtitlePreferences>() }

        var is2xSpeedActive by remember { mutableStateOf(false) }
        var brightnessOverlay by remember { mutableStateOf<Float?>(null) }
        var volumeOverlay by remember { mutableStateOf<Float?>(null) }
        var seekOverlayText by remember { mutableStateOf<String?>(null) }

        val scope = rememberCoroutineScope()

        // Position tracking ticker
        LaunchedEffect(player, isPlaying) {
            var ticks = 0
            while (isActive) {
                player?.let { p ->
                    if (!isScrubbing) {
                        currentPosition = p.currentPosition
                        durationState.longValue = p.duration.coerceAtLeast(0L)
                    }
                    if (isPlaying && ++ticks >= 50) {
                        ticks = 0
                        saveProgress()
                    }
                }
                delay(200)
            }
        }

        // Auto-hide controls after 4 seconds
        LaunchedEffect(controlsVisible, isPlaying, userInteractionTick, isLocked) {
            if (controlsVisible && isPlaying && !isLocked) {
                delay(4000)
                controlsVisible = false
            }
        }

        fun notifyInteraction() {
            userInteractionTick++
            controlsVisible = true
        }

        fun flashSeek(text: String) {
            seekOverlayText = text
            scope.launch {
                delay(800)
                seekOverlayText = null
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            // Video Surface
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        this.player = this@ExoPlayerActivity.player
                        this.useController = false
                        this.resizeMode = resizeMode
                        this.setBackgroundColor(android.graphics.Color.BLACK)
                        this.subtitleView?.let { sv ->
                            applyExoSubtitleStyle(sv, subtitlePrefs, this.height)
                        }
                        this@ExoPlayerActivity.playerView = this
                    }
                },
                update = { pv ->
                    pv.player = player
                    pv.resizeMode = resizeMode
                    subtitleStyleVersion // Trigger recomposition update when style preferences change
                    pv.subtitleView?.let { sv ->
                        applyExoSubtitleStyle(sv, subtitlePrefs, pv.height)
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )

            if (!isInPipMode) {
                // Gesture Detector Layer
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(isLocked, isPlaying) {
                            detectTapGestures(
                            onPress = {
                                if (!isLocked && isPlaying) {
                                    val originalSpeed = player?.playbackParameters?.speed ?: 1.0f
                                    val speedJob = scope.launch {
                                        delay(450L)
                                        is2xSpeedActive = true
                                        player?.setPlaybackSpeed(2.0f)
                                    }
                                    try {
                                        tryAwaitRelease()
                                    } finally {
                                        speedJob.cancel()
                                        if (is2xSpeedActive) {
                                            is2xSpeedActive = false
                                            player?.setPlaybackSpeed(originalSpeed)
                                        }
                                    }
                                }
                            },
                            onTap = {
                                if (isLocked) {
                                    showUnlockBriefly = !showUnlockBriefly
                                } else {
                                    controlsVisible = !controlsVisible
                                    if (controlsVisible) notifyInteraction()
                                }
                            },
                            onDoubleTap = { offset ->
                                if (!isLocked) {
                                    val screenWidth = size.width
                                    val current = player?.currentPosition ?: 0L
                                    if (offset.x < screenWidth / 2) {
                                        val target = (current - 10000L).coerceAtLeast(0L)
                                        player?.seekTo(target)
                                        currentPosition = target
                                        flashSeek("-10s")
                                    } else {
                                        val target = (current + 10000L).coerceAtMost(player?.duration ?: Long.MAX_VALUE)
                                        player?.seekTo(target)
                                        currentPosition = target
                                        flashSeek("+10s")
                                    }
                                    if (controlsVisible) {
                                        userInteractionTick++
                                    }
                                }
                            },
                        )
                    }
                    .pointerInput(isLocked) {
                        if (!isLocked) {
                            var isDraggingLeft = false
                            detectVerticalDragGestures(
                                onDragStart = { offset ->
                                    isDraggingLeft = offset.x < size.width / 2
                                },
                                onDragEnd = {
                                    brightnessOverlay = null
                                    volumeOverlay = null
                                },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    val delta = -dragAmount / size.height
                                    if (isDraggingLeft) {
                                        val cur = window.attributes.screenBrightness.let { if (it < 0) 0.5f else it }
                                        val newB = (cur + delta * 1.5f).coerceIn(0.01f, 1.0f)
                                        val lp = window.attributes
                                        lp.screenBrightness = newB
                                        window.attributes = lp
                                        brightnessOverlay = newB
                                    } else {
                                        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
                                        val maxV = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                        val curV = am.getStreamVolume(AudioManager.STREAM_MUSIC)
                                        val step = (delta * maxV * 1.5f).toInt()
                                        if (step != 0) {
                                            val newV = (curV + step).coerceIn(0, maxV)
                                            am.setStreamVolume(AudioManager.STREAM_MUSIC, newV, 0)
                                            volumeOverlay = newV.toFloat() / maxV.toFloat()
                                        }
                                    }
                                    notifyInteraction()
                                },
                            )
                        }
                    },
            )

            // Overlays: Brightness & Volume Feedback Badges
            brightnessOverlay?.let { b ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Black.copy(alpha = 0.7f),
                    modifier = Modifier.align(Alignment.CenterStart).padding(start = 48.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Icon(Icons.Default.BrightnessMedium, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${(b * 100).toInt()}%",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            volumeOverlay?.let { v ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Black.copy(alpha = 0.7f),
                    modifier = Modifier.align(Alignment.CenterEnd).padding(end = 48.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Icon(Icons.Default.VolumeUp, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${(v * 100).toInt()}%",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // Seek Indicator (+10s / -10s)
            seekOverlayText?.let { txt ->
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.7f),
                    modifier = Modifier.align(Alignment.Center),
                ) {
                    Text(
                        text = txt,
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                    )
                }
            }

            // 2X Speed Press-and-Hold Indicator
            if (is2xSpeedActive) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Black.copy(alpha = 0.8f),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 28.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Speed,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "2X Speed",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                        )
                    }
                }
            }

            // Lock Overlay Button
            if (isLocked) {
                AnimatedVisibility(
                    visible = showUnlockBriefly,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(24.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = Color.Black.copy(alpha = 0.75f),
                        modifier = Modifier.clickable {
                            isLocked = false
                            controlsVisible = true
                            notifyInteraction()
                        },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            Icon(Icons.Default.LockOpen, contentDescription = null, tint = Color.White)
                            Spacer(Modifier.width(8.dp))
                            Text("Unlock", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Full CloudStream Controls Overlay
            AnimatedVisibility(
                visible = controlsVisible && !isLocked,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.8f),
                                    Color.Transparent,
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.85f),
                                ),
                            ),
                        ),
                ) {
                    // TOP BAR: Back, Title, Episode, Quality
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        IconButton(onClick = {
                            saveProgress()
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                                playerPreferences.enablePip().get() &&
                                player?.isPlaying == true
                            ) {
                                enterPip()
                            } else {
                                finish()
                            }
                        }) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White,
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp),
                        ) {
                            Text(
                                text = animeTitle,
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                            if (episodeName.isNotEmpty()) {
                                Text(
                                    text = episodeName,
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                )
                            }
                            if (qualityInfo.isNotEmpty()) {
                                Text(
                                    text = qualityInfo,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.clickable {
                                        notifyInteraction()
                                        showQualityDialog = true
                                    },
                                )
                            }
                        }

                        Spacer(Modifier.width(48.dp))
                    }

                    // CENTER CONTROLS: Prev, -10s, Play/Pause/Buffer, +10s, Next
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth(),
                    ) {
                        // Previous Episode Button
                        IconButton(
                            enabled = hasPrevEpisode,
                            onClick = {
                                notifyInteraction()
                                saveProgress()
                                playPreviousEpisodeIfExists()
                            },
                            modifier = Modifier.size(54.dp),
                        ) {
                            Icon(
                                Icons.Default.SkipPrevious,
                                contentDescription = "Previous Episode",
                                tint = if (hasPrevEpisode) Color.White else Color.White.copy(alpha = 0.3f),
                                modifier = Modifier.size(36.dp),
                            )
                        }

                        Spacer(Modifier.width(20.dp))

                        // Rewind 10s Button
                        IconButton(
                            onClick = {
                                notifyInteraction()
                                val target = ((player?.currentPosition ?: 0L) - 10000L).coerceAtLeast(0L)
                                player?.seekTo(target)
                                currentPosition = target
                                flashSeek("-10s")
                            },
                            modifier = Modifier.size(54.dp),
                        ) {
                            Icon(
                                Icons.Default.Replay10,
                                contentDescription = "Rewind 10s",
                                tint = Color.White,
                                modifier = Modifier.size(36.dp),
                            )
                        }

                        Spacer(Modifier.width(24.dp))

                        // Play/Pause/Buffering Big Center Button
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.5f),
                            modifier = Modifier.size(72.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isBuffering) {
                                    CircularProgressIndicator(
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(44.dp),
                                    )
                                } else {
                                    IconButton(
                                        onClick = {
                                            notifyInteraction()
                                            player?.let { p ->
                                                if (p.isPlaying) p.pause() else p.play()
                                            }
                                        },
                                        modifier = Modifier.fillMaxSize(),
                                    ) {
                                        Icon(
                                            if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                            contentDescription = if (isPlaying) "Pause" else "Play",
                                            tint = Color.White,
                                            modifier = Modifier.size(44.dp),
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.width(24.dp))

                        // Fast Forward 10s Button
                        IconButton(
                            onClick = {
                                notifyInteraction()
                                val target = ((player?.currentPosition ?: 0L) + 10000L).coerceAtMost(player?.duration ?: Long.MAX_VALUE)
                                player?.seekTo(target)
                                currentPosition = target
                                flashSeek("+10s")
                            },
                            modifier = Modifier.size(54.dp),
                        ) {
                            Icon(
                                Icons.Default.Forward10,
                                contentDescription = "Forward 10s",
                                tint = Color.White,
                                modifier = Modifier.size(36.dp),
                            )
                        }

                        Spacer(Modifier.width(20.dp))

                        // Next Episode Button
                        IconButton(
                            enabled = hasNextEpisode,
                            onClick = {
                                notifyInteraction()
                                saveProgress()
                                playNextEpisodeIfExists()
                            },
                            modifier = Modifier.size(54.dp),
                        ) {
                            Icon(
                                Icons.Default.SkipNext,
                                contentDescription = "Next Episode",
                                tint = if (hasNextEpisode) Color.White else Color.White.copy(alpha = 0.3f),
                                modifier = Modifier.size(36.dp),
                            )
                        }
                    }

                    if (isBuffering && !isInPipMode) {
                        PlayerLoadingStatusBadge(
                            statusText = loadingStatusText,
                            active = true,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(top = 124.dp),
                        )
                    }

                    // BOTTOM CONTROLS: Scrubber & CloudStream Action Bar
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                    ) {
                        // Time & Scrubber Slider Row
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            val displayPos = if (isScrubbing) scrubPosition.toLong() else currentPosition
                            Text(
                                text = formatDuration(displayPos),
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )

                            Slider(
                                value = if (isScrubbing) scrubPosition else currentPosition.toFloat(),
                                onValueChange = {
                                    isScrubbing = true
                                    scrubPosition = it
                                    notifyInteraction()
                                },
                                onValueChangeFinished = {
                                    player?.seekTo(scrubPosition.toLong())
                                    currentPosition = scrubPosition.toLong()
                                    isScrubbing = false
                                    saveProgress()
                                    notifyInteraction()
                                },
                                valueRange = 0f..duration.toFloat().coerceAtLeast(1f),
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.3f),
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 12.dp),
                            )

                            val remaining = (duration - displayPos).coerceAtLeast(0L)
                            Text(
                                text = "-${formatDuration(remaining)}",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }

                        Spacer(Modifier.height(4.dp))

                        // CloudStream Action Bar (Sources, Speed, Resize, Rotate, Lock, PiP)
                        Row(
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            CloudStreamActionButton(
                                icon = Icons.Default.VideoLibrary,
                                label = "Sources",
                                onClick = {
                                    notifyInteraction()
                                    showServersDialog = true
                                },
                            )

                            CloudStreamActionButton(
                                icon = Icons.Default.HighQuality,
                                label = "Quality",
                                onClick = {
                                    notifyInteraction()
                                    showQualityDialog = true
                                },
                            )

                            CloudStreamActionButton(
                                icon = Icons.Default.ViewList,
                                label = "Episodes",
                                onClick = {
                                    notifyInteraction()
                                    showEpisodesDialog = true
                                },
                            )

                            CloudStreamActionButton(
                                icon = Icons.Default.Speed,
                                label = "${speed}x",
                                onClick = {
                                    notifyInteraction()
                                    showSpeedDialog = true
                                },
                            )

                            val resizeLabel = when (resizeMode) {
                                AspectRatioFrameLayout.RESIZE_MODE_FIT -> "Fit"
                                AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "Zoom"
                                AspectRatioFrameLayout.RESIZE_MODE_FILL -> "Stretch"
                                else -> "Fit"
                            }
                            CloudStreamActionButton(
                                icon = Icons.Default.AspectRatio,
                                label = resizeLabel,
                                onClick = {
                                    notifyInteraction()
                                    val nextMode = when (resizeMode) {
                                        AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                        AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                                        else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                                    }
                                    resizeModeState.intValue = nextMode
                                },
                            )

                            CloudStreamActionButton(
                                icon = Icons.Default.ScreenRotation,
                                label = "Rotate",
                                onClick = {
                                    notifyInteraction()
                                    requestedOrientation = when (requestedOrientation) {
                                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
                                        ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                                        else -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                    }
                                },
                            )

                            CloudStreamActionButton(
                                icon = Icons.Default.Lock,
                                label = "Lock",
                                onClick = {
                                    isLocked = true
                                    controlsVisible = false
                                    showUnlockBriefly = true
                                },
                            )

                            CloudStreamActionButton(
                                icon = Icons.Outlined.Subtitles,
                                label = "Tracks",
                                onClick = {
                                    notifyInteraction()
                                    showTracksDialog = true
                                },
                            )

                            CloudStreamActionButton(
                                icon = Icons.Outlined.Info,
                                label = "Stats",
                                onClick = {
                                    notifyInteraction()
                                    showStatsOverlayState.value = !showStatsOverlayState.value
                                },
                            )

                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && playerPreferences.enablePip().get()) {
                                CloudStreamActionButton(
                                    icon = Icons.Default.PictureInPictureAlt,
                                    label = "PiP",
                                    onClick = {
                                        notifyInteraction()
                                        enterPip()
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // Stream Info ("Stats for Nerds") HUD Overlay
            val showStatsOverlay by showStatsOverlayState
            AnimatedVisibility(
                visible = showStatsOverlay && !isInPipMode,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 16.dp, top = 56.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.82f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                ) {
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .widthIn(min = 230.dp, max = 320.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Stream Info",
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close Stats",
                                tint = Color.White.copy(alpha = 0.7f),
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable { showStatsOverlayState.value = false },
                            )
                        }

                        Spacer(Modifier.height(6.dp))

                        // Video Stats
                        val vf = player?.videoFormat
                        val res = if (vf != null && vf.width > 0 && vf.height > 0) "${vf.width}x${vf.height}" else "Unknown"
                        val fps = if (vf != null && vf.frameRate > 0) "%.1f fps".format(vf.frameRate) else "N/A"
                        val vBitrate = if (vf != null && vf.bitrate > 0) "${vf.bitrate / 1000} kbps" else "Adaptive / N/A"
                        val vCodec = vf?.codecs ?: vf?.sampleMimeType?.substringAfter('/')?.uppercase() ?: "Auto"

                        // Audio Stats
                        val af = player?.audioFormat
                        val aCodec = af?.codecs ?: af?.sampleMimeType?.substringAfter('/')?.uppercase() ?: "Auto"
                        val aChannels = when (af?.channelCount) {
                            1 -> "Mono (1ch)"
                            2 -> "Stereo (2ch)"
                            6 -> "5.1 Surround"
                            null -> "Auto"
                            else -> "${af.channelCount} ch"
                        }
                        val aSampleRate = if (af != null && af.sampleRate > 0) "${af.sampleRate / 1000.0} kHz" else "N/A"

                        // Connection & Buffer
                        val bufMs = ((player?.bufferedPosition ?: 0L) - currentPosition).coerceAtLeast(0L)
                        val bufSec = "%.1f s".format(bufMs / 1000.0)

                        val url = currentVideo?.videoUrl?.lowercase() ?: ""
                        val protocol = when {
                            url.contains(".m3u8") -> "HLS"
                            url.contains(".mpd") -> "DASH"
                            url.startsWith("https") -> "HTTPS Direct"
                            url.startsWith("http") -> "HTTP Direct"
                            else -> "Direct Stream"
                        }

                        StreamInfoRow("Resolution", res)
                        StreamInfoRow("Bitrate", vBitrate)
                        StreamInfoRow("Framerate", fps)
                        StreamInfoRow("Video Codec", vCodec)
                        StreamInfoRow("Audio Codec", "$aCodec ($aChannels)")
                        StreamInfoRow("Sample Rate", aSampleRate)
                        StreamInfoRow("Buffer Health", bufSec)
                        StreamInfoRow("Protocol", protocol)
                    }
                }
            }

            // DIALOG: Episodes List
            if (showEpisodesDialog) {
                AlertDialog(
                    onDismissRequest = { showEpisodesDialog = false },
                    title = { Text("Episodes (${episodesList.size})") },
                    text = {
                        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp)) {
                            items(episodesList) { ep ->
                                val isSelected = ep.id == currentEpisodeId
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            showEpisodesDialog = false
                                            saveProgress()
                                            loadEpisodeAndPlay(ep.id, 0L)
                                        }
                                        .padding(vertical = 10.dp, horizontal = 8.dp),
                                ) {
                                    Text(
                                        text = ep.name,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.White,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (ep.seen) {
                                        Text(
                                            text = "Seen",
                                            fontSize = 11.sp,
                                            color = Color.Gray,
                                        )
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showEpisodesDialog = false }) {
                            Text("Close")
                        }
                    },
                )
            }

            // DIALOG: Servers / Quality
            if (showServersDialog) {
                AlertDialog(
                    onDismissRequest = { showServersDialog = false },
                    title = { Text("Servers / Quality") },
                    text = {
                        if (hostersList.isEmpty()) {
                            Text("No alternate servers available.")
                        } else {
                            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 350.dp)) {
                                items(hostersList) { hoster ->
                                    val isCurrent = hoster.hosterName.equals(selectedHosterNameState.value, ignoreCase = true) ||
                                        (selectedHosterNameState.value.isEmpty() && currentVideo?.videoTitle?.contains(hoster.hosterName, ignoreCase = true) == true)
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else Color.Transparent)
                                            .clickable {
                                                showServersDialog = false
                                                lifecycleScope.launch {
                                                    try {
                                                        isBufferingState.value = true
                                                        val source = sourceManager.get(currentAnime?.source ?: -1L) ?: return@launch
                                                        val preferredQuality = eu.kanade.tachiyomi.ui.player.loader.PreferredServerPreferences
                                                            .getPreferredQuality(this@ExoPlayerActivity, source.id)
                                                        val chosenVideo = withContext(Dispatchers.IO) {
                                                            resolveFirstPlayableVideo(source, hoster, preferredQuality)
                                                        }

                                                        if (chosenVideo != null) {
                                                            eu.kanade.tachiyomi.ui.player.loader.PreferredServerPreferences
                                                                .setPreferredServer(this@ExoPlayerActivity, source.id, hoster.hosterName, chosenVideo.videoTitle)
                                                            currentVideo = chosenVideo
                                                            selectedHosterNameState.value = hoster.hosterName
                                                            failedHosterNames.remove(hoster.hosterName)
                                                            qualityInfoState.value = chosenVideo.videoTitle
                                                            val resumePos = player?.currentPosition ?: 0L
                                                            initExoPlayer(chosenVideo, resumePos / 1000L)
                                                        } else {
                                                            toast("Failed to load stream from ${hoster.hosterName}")
                                                            isBufferingState.value = false
                                                        }
                                                    } catch (e: Exception) {
                                                        toast("Server switch failed: ${e.message}")
                                                        isBufferingState.value = false
                                                    }
                                                }
                                            }
                                            .padding(vertical = 10.dp, horizontal = 12.dp),
                                    ) {
                                        if (isCurrent) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Active server",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp).padding(end = 8.dp),
                                            )
                                        }
                                        Text(
                                            text = hoster.hosterName,
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isCurrent) MaterialTheme.colorScheme.primary else Color.White,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (isCurrent) {
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                                                modifier = Modifier.padding(start = 8.dp),
                                            ) {
                                                Text(
                                                    text = "Active",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showServersDialog = false }) {
                            Text("Close")
                        }
                    },
                )
            }

            // DIALOG: Playback Speed
            if (showSpeedDialog) {
                val speedOptions = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
                AlertDialog(
                    onDismissRequest = { showSpeedDialog = false },
                    title = { Text("Playback Speed") },
                    text = {
                        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp)) {
                            items(speedOptions) { s ->
                                val isSelected = (s == speed)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            speedState.floatValue = s
                                            player?.setPlaybackSpeed(s)
                                            showSpeedDialog = false
                                        }
                                        .padding(vertical = 10.dp, horizontal = 8.dp),
                                ) {
                                    Text(
                                        text = "${s}x",
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.White,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (isSelected) {
                                        Text(
                                            text = "✓",
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showSpeedDialog = false }) {
                            Text("Cancel")
                        }
                    },
                )
            }

            // DIALOG: Video Quality
            if (showQualityDialog) {
                AlertDialog(
                    onDismissRequest = { showQualityDialog = false },
                    title = { Text("Video Quality") },
                    text = {
                        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp)) {
                            // Auto option
                            item {
                                val isAuto = selectedQualityLabel == "Auto"
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectVideoQuality(null)
                                            showQualityDialog = false
                                        }
                                        .padding(vertical = 12.dp, horizontal = 8.dp),
                                ) {
                                    Text(
                                        text = "Auto (Adaptive)",
                                        fontWeight = if (isAuto) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isAuto) MaterialTheme.colorScheme.primary else Color.White,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (isAuto) {
                                        Text(
                                            text = "Active",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }

                            if (availableVideoQualities.isNotEmpty()) {
                                items(availableVideoQualities) { q ->
                                    val isSelected = selectedQualityLabel == "${q.height}p"
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                selectVideoQuality(q)
                                                showQualityDialog = false
                                            }
                                            .padding(vertical = 12.dp, horizontal = 8.dp),
                                    ) {
                                        Text(
                                            text = q.resolutionLabel,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else Color.White,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (isSelected) {
                                            Text(
                                                text = "Active",
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showQualityDialog = false }) {
                            Text("Close")
                        }
                    },
                )
            }

            // DIALOG: Audio & Subtitles
            val isTranslatingSubtitles by isTranslatingSubtitlesState
            val translationProgress by translationProgressState
            val initialTranslateLang = remember(showTranslateFileDialog, showTranslateSourceDialog) {
                Injekt.get<SubtitlePreferences>().subtitleTranslationTargetLang().get()
            }

            if (showTranslateFileDialog || (isTranslatingSubtitles && !showTranslateSourceDialog)) {
                SubtitleTranslateDialog(
                    initialTargetLang = initialTranslateLang,
                    isTranslating = isTranslatingSubtitles,
                    progressDone = translationProgress.first,
                    progressTotal = translationProgress.second,
                    onConfirmFilePick = { lang ->
                        pendingTranslateLang = lang
                        showTranslateFileDialog = false
                        try {
                            translateSubtitlePickerLauncher.launch(
                                arrayOf(
                                    "text/*",
                                    "application/x-subrip",
                                    "application/octet-stream",
                                    "*/*",
                                ),
                            )
                        } catch (_: Exception) {
                            translateSubtitlePickerLauncher.launch(arrayOf("*/*"))
                        }
                    },
                    onDismissRequest = { showTranslateFileDialog = false },
                )
            }

            if (showTranslateSourceDialog) {
                SubtitleTranslateDialog(
                    initialTargetLang = initialTranslateLang,
                    sourceTracks = currentVideo?.subtitleTracks.orEmpty(),
                    isTranslating = isTranslatingSubtitles,
                    progressDone = translationProgress.first,
                    progressTotal = translationProgress.second,
                    onConfirmSourceTrack = { track, lang ->
                        showTranslateSourceDialog = false
                        translateSourceSubtitle(track, lang)
                    },
                    onDismissRequest = { showTranslateSourceDialog = false },
                )
            }

            if (showEngineDialog) {
                val subPrefs = remember { Injekt.get<SubtitlePreferences>() }
                TranslationEngineDialog(
                    currentProvider = subPrefs.subtitleTranslationProvider().get(),
                    hasApiKey = subPrefs.subtitleTranslationApiKey().get().isNotBlank(),
                    onSelectProvider = { subPrefs.subtitleTranslationProvider().set(it) },
                    onDismissRequest = { showEngineDialog = false },
                )
            }

            if (showDownloadSourceDialog) {
                val sourceSubTracks = currentVideo?.subtitleTracks.orEmpty()
                AlertDialog(
                    onDismissRequest = { showDownloadSourceDialog = false },
                    title = { Text("Download Source Subtitle") },
                    text = {
                        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp)) {
                            items(sourceSubTracks) { track ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            showDownloadSourceDialog = false
                                            downloadSourceSubtitle(track)
                                        }
                                        .padding(vertical = 10.dp, horizontal = 8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Download,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = track.lang.ifBlank { "Subtitle" },
                                        fontSize = 14.sp,
                                    )
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showDownloadSourceDialog = false }) {
                            Text("Cancel")
                        }
                    },
                )
            }

            if (showSubtitleStyleDialog) {
                ExoSubtitleStyleDialog(
                    onDismissRequest = { showSubtitleStyleDialog = false },
                    onStyleChanged = {
                        subtitleStyleVersion++
                        playerView?.let { pv ->
                            pv.subtitleView?.let { sv ->
                                applyExoSubtitleStyle(sv, subtitlePrefs, pv.height)
                            }
                        }
                    },
                )
            }

            if (showTracksDialog) {
                AlertDialog(
                    onDismissRequest = { showTracksDialog = false },
                    title = { Text("Audio & Subtitles") },
                    text = {
                        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 350.dp)) {
                            // Subtitles Section
                            item {
                                Text(
                                    text = "SUBTITLES",
                                    color = MaterialTheme.colorScheme.primary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                                )
                            }
                            item {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            showSubtitleStyleDialog = true
                                        }
                                        .padding(vertical = 10.dp, horizontal = 8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Tune,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Subtitle style & position...",
                                        color = MaterialTheme.colorScheme.primary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                            item {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            try {
                                                subtitlePickerLauncher.launch(
                                                    arrayOf(
                                                        "text/*",
                                                        "application/x-subrip",
                                                        "application/octet-stream",
                                                        "*/*",
                                                    ),
                                                )
                                            } catch (_: Exception) {
                                                subtitlePickerLauncher.launch(arrayOf("*/*"))
                                            }
                                        }
                                        .padding(vertical = 10.dp, horizontal = 8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Add external subtitle (.srt, .vtt, .ass)...",
                                        color = MaterialTheme.colorScheme.primary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                            val sourceSubsForDownload = currentVideo?.subtitleTracks.orEmpty()
                            if (sourceSubsForDownload.isNotEmpty()) {
                                item {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { showDownloadSourceDialog = true }
                                            .padding(vertical = 10.dp, horizontal = 8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Download,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "Download source subtitle...",
                                            color = MaterialTheme.colorScheme.primary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    }
                                }
                            }
                            if (subtitlePrefs.enableSubtitleTranslator().get()) {
                                item {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = !isTranslatingSubtitlesState.value) {
                                                pendingTranslateLang = Injekt.get<SubtitlePreferences>().subtitleTranslationTargetLang().get()
                                                showTranslateFileDialog = true
                                            }
                                            .padding(vertical = 10.dp, horizontal = 8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Translate,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "Translate external subtitle...",
                                            color = MaterialTheme.colorScheme.primary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    }
                                }
                                val sourceSubTracks = currentVideo?.subtitleTracks.orEmpty()
                                if (sourceSubTracks.isNotEmpty()) {
                                    item {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable(enabled = !isTranslatingSubtitlesState.value) {
                                                    showTranslateSourceDialog = true
                                                }
                                                .padding(vertical = 10.dp, horizontal = 8.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Translate,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp),
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = "Translate source subtitle...",
                                                color = MaterialTheme.colorScheme.primary,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                            )
                                        }
                                    }
                                }
                                item {
                                    val engineName = when (Injekt.get<SubtitlePreferences>().subtitleTranslationProvider().get()) {
                                        "gemini" -> "Google Gemini"
                                        "openai" -> "OpenAI-Compatible"
                                        else -> "Google Translate (Free)"
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { showEngineDialog = true }
                                            .padding(vertical = 10.dp, horizontal = 8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Translate,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "Translation Engine: $engineName",
                                            color = MaterialTheme.colorScheme.primary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    }
                                }
                                val epIdForClear = currentEpisode?.id ?: episodeId
                                if (SubtitleTranslator.getSavedTranslatedForEpisode(this@ExoPlayerActivity, epIdForClear).isNotEmpty()) {
                                    item {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable(enabled = !isTranslatingSubtitlesState.value) {
                                                    val deleted = SubtitleTranslator.clearSavedTranslationsForEpisode(this@ExoPlayerActivity, epIdForClear)
                                                    toast("Deleted $deleted translated subtitle file(s)")
                                                }
                                                .padding(vertical = 10.dp, horizontal = 8.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp),
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = "Clear saved translations",
                                                color = MaterialTheme.colorScheme.primary,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                            )
                                        }
                                    }
                                }
                            }
                            item {
                                val isOff = isSubtitleDisabled
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            player?.let { p ->
                                                p.trackSelectionParameters = p.trackSelectionParameters
                                                    .buildUpon()
                                                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                                                    .build()
                                            }
                                            isSubtitleDisabledState.value = true
                                        }
                                        .padding(vertical = 10.dp, horizontal = 8.dp),
                                ) {
                                    Text(
                                        text = "Off",
                                        fontWeight = if (isOff) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isOff) MaterialTheme.colorScheme.primary else Color.White,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (isOff) {
                                        Text(
                                            text = "✓",
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                            if (availableSubtitles.isEmpty()) {
                                item {
                                    Text(
                                        text = "No subtitle tracks found.",
                                        fontSize = 12.sp,
                                        color = Color.Gray,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            } else {
                                items(availableSubtitles) { sub ->
                                    val isCurrent = sub.isSelected && !isSubtitleDisabled
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                player?.let { p ->
                                                    p.trackSelectionParameters = p.trackSelectionParameters
                                                        .buildUpon()
                                                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                                        .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                                                        .setOverrideForType(TrackSelectionOverride(sub.group.mediaTrackGroup, sub.trackIndex))
                                                        .build()
                                                }
                                                isSubtitleDisabledState.value = false
                                            }
                                            .padding(vertical = 10.dp, horizontal = 8.dp),
                                    ) {
                                        Text(
                                            text = sub.name,
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isCurrent) MaterialTheme.colorScheme.primary else Color.White,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (isCurrent) {
                                            Text(
                                                text = "✓",
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                        IconButton(
                                            onClick = { downloadExoSubtitleTrack(sub) },
                                            modifier = Modifier.size(32.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Download,
                                                contentDescription = "Download subtitle",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }

                            // Audio Section
                            item {
                                Text(
                                    text = "AUDIO TRACKS",
                                    color = MaterialTheme.colorScheme.primary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
                                )
                            }
                            if (availableAudioTracks.isEmpty()) {
                                item {
                                    Text(
                                        text = "Default audio only.",
                                        fontSize = 12.sp,
                                        color = Color.Gray,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            } else {
                                items(availableAudioTracks) { audio ->
                                    val isCurrent = audio.isSelected
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                player?.let { p ->
                                                    p.trackSelectionParameters = p.trackSelectionParameters
                                                        .buildUpon()
                                                        .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                                                        .setOverrideForType(TrackSelectionOverride(audio.group.mediaTrackGroup, audio.trackIndex))
                                                        .build()
                                                }
                                            }
                                            .padding(vertical = 10.dp, horizontal = 8.dp),
                                    ) {
                                        Text(
                                            text = audio.name,
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isCurrent) MaterialTheme.colorScheme.primary else Color.White,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (isCurrent) {
                                            Text(
                                                text = "✓",
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showTracksDialog = false }) {
                            Text("Done")
                        }
                    },
                )
            }
        }
    }
}

    @Composable
    private fun CloudStreamActionButton(
        icon: ImageVector,
        label: String,
        onClick: () -> Unit,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick,
                )
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }

    @Composable
    private fun StreamInfoRow(label: String, value: String) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 1.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "$label:",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = value,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }

    private fun applyExoSubtitleStyle(
        subtitleView: SubtitleView,
        prefs: SubtitlePreferences,
        containerHeightPx: Int = 0,
    ) {
        val textColor = prefs.textColorSubtitles().get()
        val borderColor = prefs.borderColorSubtitles().get()
        val bgColor = prefs.backgroundColorSubtitles().get()
        val borderStyle = prefs.borderStyleSubtitles().get()

        val baseTypeface = when (prefs.subtitleFont().get().lowercase()) {
            "serif" -> Typeface.SERIF
            "monospace" -> Typeface.MONOSPACE
            else -> Typeface.SANS_SERIF
        }
        val styleFlags = when {
            prefs.boldSubtitles().get() && prefs.italicSubtitles().get() -> Typeface.BOLD_ITALIC
            prefs.boldSubtitles().get() -> Typeface.BOLD
            prefs.italicSubtitles().get() -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        val typeface = Typeface.create(baseTypeface, styleFlags)

        val effectiveBg = if (borderStyle == SubtitlesBorderStyle.OpaqueBox) {
            if (bgColor == android.graphics.Color.TRANSPARENT) 0xAA000000.toInt() else bgColor
        } else {
            android.graphics.Color.TRANSPARENT
        }
        val effectiveWindow = if (borderStyle == SubtitlesBorderStyle.BackgroundBox) {
            if (bgColor == android.graphics.Color.TRANSPARENT) 0xAA000000.toInt() else bgColor
        } else {
            android.graphics.Color.TRANSPARENT
        }
        val edgeType = if (borderStyle == SubtitlesBorderStyle.OutlineAndShadow) {
            CaptionStyleCompat.EDGE_TYPE_OUTLINE
        } else {
            CaptionStyleCompat.EDGE_TYPE_NONE
        }

        subtitleView.setApplyEmbeddedStyles(false)
        subtitleView.setApplyEmbeddedFontSizes(false)
        subtitleView.setStyle(
            CaptionStyleCompat(
                textColor,
                effectiveBg,
                effectiveWindow,
                edgeType,
                borderColor,
                typeface,
            ),
        )

        val fontSizeSp = (prefs.subtitleFontSize().get() * prefs.subtitleFontScale().get() * 0.35f)
            .coerceIn(10f, 44f)
        subtitleView.setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, fontSizeSp)

        val pos = prefs.subtitlePos().get().coerceIn(10, 100)
        subtitleView.setBottomPaddingFraction(0.08f)
        val effectiveHeight = when {
            containerHeightPx > 0 -> containerHeightPx
            subtitleView.height > 0 -> subtitleView.height
            else -> subtitleView.resources.displayMetrics.heightPixels
        }
        subtitleView.translationY = -((100 - pos) / 100f) * (effectiveHeight * 0.65f)
    }

    private fun playDirectStreamFromIntent(intent: Intent) {
        val streamUrl = intent.getStringExtra(EXTRA_DIRECT_STREAM_URL).orEmpty()
        if (streamUrl.isBlank()) return
        val title = intent.getStringExtra(EXTRA_DIRECT_STREAM_TITLE).orEmpty().ifBlank { "Web Stream" }
        @Suppress("UNCHECKED_CAST", "DEPRECATION")
        val rawHeaders = intent.getSerializableExtra(EXTRA_DIRECT_HEADERS) as? HashMap<String, String>
        val headersBuilder = okhttp3.Headers.Builder()
        rawHeaders?.forEach { (k, v) ->
            if (k.isNotBlank() && v.isNotBlank()) headersBuilder.add(k, v)
        }
        val subtitleUrls = intent.getStringArrayListExtra(EXTRA_DIRECT_SUBTITLE_URLS).orEmpty()
        val subs = subtitleUrls.mapIndexed { idx, url ->
            eu.kanade.tachiyomi.animesource.model.Track(url = url, lang = "Web Subtitle ${idx + 1}")
        }
        val builtHeaders = headersBuilder.build()
        val video = Video(
            videoUrl = streamUrl,
            videoTitle = title,
            headers = builtHeaders,
            subtitleTracks = subs,
        )
        val allUrls = intent.getStringArrayListExtra(EXTRA_DIRECT_ALL_STREAM_URLS).orEmpty()
        val allLabels = intent.getStringArrayListExtra(EXTRA_DIRECT_ALL_STREAM_LABELS).orEmpty()
        if (allUrls.isNotEmpty()) {
            val webVideos = allUrls.mapIndexed { idx, u ->
                val lbl = allLabels.getOrNull(idx)?.ifBlank { null } ?: "Stream ${idx + 1}"
                Video(
                    videoUrl = u,
                    videoTitle = lbl,
                    headers = builtHeaders,
                    subtitleTracks = subs,
                )
            }
            val webHoster = eu.kanade.tachiyomi.animesource.model.Hoster(
                hosterName = "Web Streams",
                videoList = webVideos,
            )
            hostersListState.value = listOf(webHoster)
            currentHosters = listOf(webHoster)
        }
        animeTitleState.value = title
        currentVideo = video
        isBufferingState.value = false
        loadingStatusTextState.value = ""
        initExoPlayer(video, 0L)
    }

    companion object {
        const val EXTRA_ANIME_ID = "extra_anime_id"
        const val EXTRA_EPISODE_ID = "extra_episode_id"
        const val EXTRA_INITIAL_HOSTER_NAME = "extra_initial_hoster_name"
        const val EXTRA_INITIAL_VIDEO_URL = "extra_initial_video_url"
        const val EXTRA_DIRECT_STREAM_URL = "extra_direct_stream_url"
        const val EXTRA_DIRECT_STREAM_TITLE = "extra_direct_stream_title"
        const val EXTRA_DIRECT_HEADERS = "extra_direct_headers"
        const val EXTRA_DIRECT_SUBTITLE_URLS = "extra_direct_subtitle_urls"
        const val EXTRA_DIRECT_ALL_STREAM_URLS = "extra_direct_all_stream_urls"
        const val EXTRA_DIRECT_ALL_STREAM_LABELS = "extra_direct_all_stream_labels"

        fun newDirectStreamIntent(
            context: Context,
            streamUrl: String,
            title: String,
            headers: HashMap<String, String> = hashMapOf(),
            subtitleUrls: ArrayList<String> = arrayListOf(),
            allStreamUrls: ArrayList<String> = arrayListOf(),
            allStreamLabels: ArrayList<String> = arrayListOf(),
        ): Intent {
            return Intent(context, ExoPlayerActivity::class.java).apply {
                putExtra(EXTRA_DIRECT_STREAM_URL, streamUrl)
                putExtra(EXTRA_DIRECT_STREAM_TITLE, title)
                putExtra(EXTRA_DIRECT_HEADERS, headers)
                putStringArrayListExtra(EXTRA_DIRECT_SUBTITLE_URLS, subtitleUrls)
                putStringArrayListExtra(EXTRA_DIRECT_ALL_STREAM_URLS, allStreamUrls)
                putStringArrayListExtra(EXTRA_DIRECT_ALL_STREAM_LABELS, allStreamLabels)
            }
        }

        fun newIntent(
            context: Context,
            animeId: Long,
            episodeId: Long,
            initialHosterName: String? = null,
            initialVideoUrl: String? = null,
        ): Intent {
            return Intent(context, ExoPlayerActivity::class.java).apply {
                putExtra(EXTRA_ANIME_ID, animeId)
                putExtra(EXTRA_EPISODE_ID, episodeId)
                if (!initialHosterName.isNullOrEmpty()) {
                    putExtra(EXTRA_INITIAL_HOSTER_NAME, initialHosterName)
                }
                if (!initialVideoUrl.isNullOrEmpty()) {
                    putExtra(EXTRA_INITIAL_VIDEO_URL, initialVideoUrl)
                }
            }
        }

        fun formatDuration(millis: Long): String {
            if (millis <= 0) return "00:00"
            val totalSeconds = millis / 1000
            val seconds = totalSeconds % 60
            val minutes = (totalSeconds / 60) % 60
            val hours = totalSeconds / 3600
            return if (hours > 0) {
                "%d:%02d:%02d".format(hours, minutes, seconds)
            } else {
                "%02d:%02d".format(minutes, seconds)
            }
        }
    }
}
