package eu.kanade.tachiyomi.extension.anime.cloudstream

import android.app.Activity
import android.content.Context
import android.webkit.CookieManager
import com.lagradost.cloudstream3.AnimeLoadResponse
import com.lagradost.cloudstream3.Episode
import com.lagradost.cloudstream3.EpisodeResponse
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MainPageRequest
import com.lagradost.cloudstream3.MovieLoadResponse
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.ShowStatus
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.TvSeriesLoadResponse
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.Qualities
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.animesource.model.AnimesPage
import eu.kanade.tachiyomi.animesource.model.Hoster
import eu.kanade.tachiyomi.animesource.model.Hoster.Companion.toHosterList
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode
import eu.kanade.tachiyomi.animesource.model.Track
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.network.SourceDomainOverride
import eu.kanade.tachiyomi.network.interceptor.DomainOverrideInterceptor
import logcat.LogPriority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Headers.Companion.toHeaders
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import tachiyomi.core.common.util.system.logcat
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

@Suppress("OVERRIDE_DEPRECATION")
class CloudStreamAnimeSource(
    val api: MainAPI,
    val pluginName: String = runCatching { api.name }.getOrDefault("CS-Plugin"),
    val pluginVersion: Int = 1,
    var iconUrl: String? = null,
    val storageKey: String = pluginName,
) : AnimeHttpSource() {

    override val id: Long = abs(
        runCatching {
            val base = api.name.ifBlank { pluginName }
            if (storageKey != pluginName && storageKey.contains("_")) "${storageKey}_$base" else base
        }.getOrDefault(storageKey).hashCode().toLong() xor 0x43534C00L,
    )
    override val name: String = "${runCatching { api.name }.getOrDefault(pluginName)} [CS]"
    override val lang: String = runCatching { api.lang }.getOrDefault("en")
    val originalMainUrl: String = (runCatching { api.mainUrl }.getOrDefault("https://localhost")).ifBlank { "https://localhost" }
    override val baseUrl: String
        get() = runCatching { api.mainUrl }.getOrDefault(originalMainUrl).ifBlank { originalMainUrl }
    override val supportsLatest: Boolean = runCatching { api.hasMainPage }.getOrDefault(false)

    fun updateMainUrl(newUrl: String) {
        val target = SourceDomainOverride.normalizeBaseUrl(newUrl).ifBlank { originalMainUrl }
        runCatching { api.mainUrl = target }
    }

    override val client: OkHttpClient by lazy {
        try {
            val base = api.app.baseClient
            val appCtx = com.lagradost.cloudstream3.AcraApplication.context
            if (appCtx != null && base.interceptors.none { it is DomainOverrideInterceptor }) {
                base.newBuilder().addInterceptor(DomainOverrideInterceptor(appCtx)).build()
            } else {
                base
            }
        } catch (_: Throwable) {
            network.client
        }
    }

    private fun bindActivityContext(targetApi: MainAPI = api) {
        val activity = com.lagradost.cloudstream3.CommonActivity.activity ?: return
        try {
            var clazz: Class<*>? = targetApi.javaClass
            while (clazz != null && clazz != Any::class.java) {
                for (field in clazz.declaredFields) {
                    if (Context::class.java.isAssignableFrom(field.type)) {
                        field.isAccessible = true
                        val current = field.get(targetApi)
                        if (current !is Activity) {
                            field.set(targetApi, activity)
                        }
                    }
                }
                clazz = clazz.superclass
            }
        } catch (t: Throwable) {
            logcat(LogPriority.DEBUG, t) { "Failed to bind activity context to ${targetApi.name}" }
        }
    }

    override fun popularAnimeRequest(page: Int): Request {
        val target = if (baseUrl.startsWith("http://", ignoreCase = true) || baseUrl.startsWith("https://", ignoreCase = true)) baseUrl else "https://$baseUrl"
        return Request.Builder().url(target).build()
    }

    override fun popularAnimeParse(response: Response): AnimesPage {
        throw UnsupportedOperationException("Using suspend getPopularAnime")
    }

    override suspend fun getPopularAnime(page: Int): AnimesPage {
        bindActivityContext()
        val list = mutableListOf<SearchResponse>()
        var hasNext = false

        val mainPages = api.mainPage
        if (mainPages.isNotEmpty()) {
            val pagesToFetch = if (page == 1) mainPages.take(4) else mainPages.take(2)
            coroutineScope {
                val deferredList = pagesToFetch.map { mp ->
                    async {
                        try {
                            withTimeoutOrNull(15_000L) {
                                api.getMainPage(page, MainPageRequest(mp.name, mp.data, mp.horizontalImages))
                            }
                        } catch (e: Throwable) {
                            logcat(LogPriority.WARN, e) { "Failed to load main page row ${mp.name} for ${api.name}" }
                            null
                        }
                    }
                }
                deferredList.awaitAll().forEach { resp ->
                    resp?.items?.forEach { hpList ->
                        list.addAll(hpList.list)
                    }
                    if (resp?.hasNext == true) {
                        hasNext = true
                    }
                }
            }
        } else if (api.hasMainPage) {
            try {
                val resp = withTimeoutOrNull(15_000L) {
                    api.getMainPage(page, MainPageRequest("Home", baseUrl))
                }
                resp?.items?.forEach { hpList ->
                    list.addAll(hpList.list)
                }
                hasNext = resp?.hasNext ?: false
            } catch (e: Throwable) {
                logcat(LogPriority.WARN, e) { "Failed to load Home main page for ${api.name}" }
            }
        }

        if (list.isEmpty()) {
            val fallbackQueries = listOf("", "a")
            for (q in fallbackQueries) {
                try {
                    val searchResults = api.search(q) ?: api.quickSearch(q)
                    if (!searchResults.isNullOrEmpty()) {
                        list.addAll(searchResults)
                        break
                    }
                } catch (e: Throwable) {
                    logcat(LogPriority.DEBUG, e) { "Fallback search '$q' failed for ${api.name}" }
                }
            }
        }

        val animes = list.distinctBy { it.url }.map { it.toSAnime() }
        return AnimesPage(animes, hasNextPage = hasNext)
    }

    override fun latestUpdatesRequest(page: Int): Request = popularAnimeRequest(page)
    override fun latestUpdatesParse(response: Response): AnimesPage = popularAnimeParse(response)

    override suspend fun getLatestUpdates(page: Int): AnimesPage {
        bindActivityContext()
        val list = mutableListOf<SearchResponse>()
        var hasNext = false

        val mainPages = api.mainPage
        val latestRow = mainPages.firstOrNull {
            it.name.contains("latest", ignoreCase = true) ||
                it.name.contains("أحدث", ignoreCase = true) ||
                it.name.contains("جديد", ignoreCase = true) ||
                it.name.contains("recent", ignoreCase = true) ||
                it.data.contains("latest", ignoreCase = true) ||
                it.data.contains("recent", ignoreCase = true)
        }
        if (latestRow != null) {
            try {
                val resp = withTimeoutOrNull(15_000L) {
                    api.getMainPage(page, MainPageRequest(latestRow.name, latestRow.data, latestRow.horizontalImages))
                }
                resp?.items?.forEach { hpList ->
                    list.addAll(hpList.list)
                }
                hasNext = resp?.hasNext ?: false
            } catch (e: Throwable) {
                logcat(LogPriority.WARN, e) { "Failed to load latest row for ${api.name}" }
            }
        }
        if (list.isEmpty()) {
            return getPopularAnime(page)
        }
        val animes = list.distinctBy { it.url }.map { it.toSAnime() }
        return AnimesPage(animes, hasNextPage = hasNext)
    }

    override fun searchAnimeRequest(page: Int, query: String, filters: AnimeFilterList): Request = popularAnimeRequest(page)
    override fun searchAnimeParse(response: Response): AnimesPage = popularAnimeParse(response)

    override suspend fun getSearchAnime(page: Int, query: String, filters: AnimeFilterList): AnimesPage {
        bindActivityContext()
        if (query.isBlank()) {
            return getPopularAnime(page)
        }
        val results = try {
            withTimeoutOrNull(15_000L) {
                api.search(query)
            } ?: emptyList()
        } catch (e: Throwable) {
            emptyList()
        }
        return AnimesPage(results.map { it.toSAnime() }, hasNextPage = false)
    }

    override fun animeDetailsParse(response: Response): SAnime {
        throw UnsupportedOperationException("Using suspend getAnimeDetails")
    }

    override val supportsRelatedAnime: Boolean = true

    override suspend fun getRelatedAnimeList(anime: SAnime): List<eu.kanade.tachiyomi.animesource.model.AnimeRelation> {
        val details = loadDetailsSafely(anime.url) ?: return emptyList()
        val recs = details.recommendations
            ?.map { it.toSAnime() }
            ?.filter { it.url.isNotBlank() && it.url != anime.url }
            .orEmpty()
        return if (recs.isNotEmpty()) {
            listOf(eu.kanade.tachiyomi.animesource.model.AnimeRelation("Recommendations", recs))
        } else {
            emptyList()
        }
    }

    override suspend fun getAnimeDetails(anime: SAnime): SAnime {
        val details = loadDetailsSafely(anime.url) ?: return anime

        anime.title = details.name
        details.posterUrl?.let { anime.thumbnail_url = it }
        anime.description = details.plot
        anime.genre = details.tags?.joinToString(", ")

        if (details is AnimeLoadResponse) {
            details.author?.let { anime.author = it }
            anime.status = when (details.status?.lowercase()) {
                "ongoing", "releasing" -> SAnime.ONGOING
                "completed", "finished" -> SAnime.COMPLETED
                else -> when (details.showStatus) {
                    ShowStatus.Ongoing -> SAnime.ONGOING
                    ShowStatus.Completed -> SAnime.COMPLETED
                    else -> SAnime.UNKNOWN
                }
            }
        } else if (details is EpisodeResponse) {
            anime.status = when (details.showStatus) {
                ShowStatus.Ongoing -> SAnime.ONGOING
                ShowStatus.Completed -> SAnime.COMPLETED
                else -> SAnime.UNKNOWN
            }
        }
        anime.initialized = true
        return anime
    }

    override fun episodeListParse(response: Response): List<SEpisode> {
        throw UnsupportedOperationException("Using suspend getEpisodeList")
    }

    override suspend fun getEpisodeList(anime: SAnime): List<SEpisode> {
        val details = loadDetailsSafely(anime.url) ?: return emptyList()

        val episodes = mutableListOf<SEpisode>()

        when (details) {
            is AnimeLoadResponse -> {
                var order = 1f
                val hasMultipleStatuses = details.episodes.size > 1
                for ((status, epList) in details.episodes) {
                    val statusSuffix = if (hasMultipleStatuses) " (${status?.name ?: status.toString()})" else ""
                    epList?.forEach { ep ->
                        if (ep != null) {
                            val baseName = ep.name ?: "Episode ${ep.episode ?: order.toInt()}"
                            val sEpisode = ep.toSEpisode(order++)
                            if (hasMultipleStatuses && !baseName.contains(status?.name ?: "", ignoreCase = true)) {
                                sEpisode.name = "$baseName$statusSuffix"
                            }
                            episodes.add(sEpisode)
                        }
                    }
                }
            }
            is TvSeriesLoadResponse -> {
                val seasonNamesMap = details.seasonNames?.associate { it.season to it.name }.orEmpty()
                var order = 1f
                details.episodes?.forEach { ep ->
                    if (ep != null) {
                        episodes.add(ep.toSEpisode(order++, seasonNamesMap))
                    }
                }
            }
            is MovieLoadResponse -> {
                val ep = SEpisode.create().apply {
                    name = "Full Movie"
                    url = details.dataUrl.ifBlank { details.url }
                    episode_number = 1f
                }
                episodes.add(ep)
            }
            else -> {}
        }

        if (episodes.isEmpty()) {
            try {
                for (m in details.javaClass.methods) {
                    if (m.name.equals("getEpisodes", ignoreCase = true) && m.parameterTypes.isEmpty()) {
                        val result = m.invoke(details)
                        if (result is Map<*, *>) {
                            var order = 1f
                            result.values.filterIsInstance<Collection<*>>().flatten().forEach { item ->
                                toSEpisodeFromAny(item, order++)?.let { episodes.add(it) }
                            }
                        } else if (result is Collection<*>) {
                            var order = 1f
                            result.forEach { item ->
                                toSEpisodeFromAny(item, order++)?.let { episodes.add(it) }
                            }
                        }
                        if (episodes.isNotEmpty()) break
                    }
                }

                if (episodes.isEmpty()) {
                    var c: Class<*>? = details.javaClass
                    var f: java.lang.reflect.Field? = null
                    while (c != null && c != Any::class.java) {
                        try {
                            f = c.getDeclaredField("episodes")
                            break
                        } catch (_: NoSuchFieldException) {
                            c = c.superclass
                        }
                    }
                    f?.isAccessible = true
                    val result = f?.get(details)
                    if (result is Map<*, *>) {
                        var order = 1f
                        result.values.filterIsInstance<Collection<*>>().flatten().forEach { item ->
                            toSEpisodeFromAny(item, order++)?.let { episodes.add(it) }
                        }
                    } else if (result is Collection<*>) {
                        var order = 1f
                        result.forEach { item ->
                            toSEpisodeFromAny(item, order++)?.let { episodes.add(it) }
                        }
                    }
                }

                if (episodes.isEmpty()) {
                    val dataUrl = runCatching {
                        details.javaClass.methods.firstOrNull { it.name.equals("getDataUrl", ignoreCase = true) }?.invoke(details) as? String
                    }.getOrNull() ?: details.url
                    if (dataUrl.isNotBlank()) {
                        val ep = SEpisode.create().apply {
                            name = "Full Movie / Stream"
                            url = dataUrl
                            episode_number = 1f
                        }
                        episodes.add(ep)
                    }
                }
            } catch (t: Throwable) {
                logcat(LogPriority.WARN, t) { "Reflection fallback failed for ${details.javaClass.name}" }
            }
        }

        logcat(LogPriority.INFO) { "Loaded ${episodes.size} episodes for ${anime.title} from ${api.name}" }
        return episodes.reversed()
    }

    override suspend fun getVideoList(episode: SEpisode): List<Video> {
        bindActivityContext()
        try {
            CookieManager.getInstance()?.flush()
        } catch (_: Exception) {}

        cancelExtraction()
        val isInitialYieldDone = AtomicBoolean(false)
        val videos = CopyOnWriteArrayList<Video>()
        val subtitles = CopyOnWriteArrayList<Track>()

        val isDirectMedia: (String) -> Boolean = { u ->
            val clean = u.lowercase().substringBefore("?")
            clean.endsWith(".m3u8") || clean.endsWith(".mp4") || clean.endsWith(".mkv") || clean.endsWith(".ts")
        }

        val isEmbedUrl: (String) -> Boolean = { u ->
            !isDirectMedia(u) && (
                u.contains("pixeldrain.com/u/", ignoreCase = true) ||
                u.contains("uqload", ignoreCase = true) ||
                u.contains("streamwish", ignoreCase = true) ||
                u.contains("wish", ignoreCase = true) ||
                u.contains("vidhide", ignoreCase = true) ||
                u.contains("streamhide", ignoreCase = true) ||
                u.contains("ahvsh", ignoreCase = true) ||
                u.contains("filelions", ignoreCase = true) ||
                u.contains("alions", ignoreCase = true) ||
                u.contains("voe.sx", ignoreCase = true) ||
                u.contains("mp4upload", ignoreCase = true) ||
                u.contains("dood", ignoreCase = true) ||
                u.contains("megamax", ignoreCase = true) ||
                u.contains("streamruby", ignoreCase = true) ||
                u.contains("rubyvidhub", ignoreCase = true) ||
                u.contains("savefiles", ignoreCase = true) ||
                u.contains("abyss", ignoreCase = true) ||
                u.contains("vidtube", ignoreCase = true) ||
                u.contains("playmogo", ignoreCase = true) ||
                u.contains("embed", ignoreCase = true)
            )
        }

        val onSubtitle: (SubtitleFile) -> Unit = { sub ->
            subtitles.add(Track(url = sub.url, lang = sub.lang))
        }

        lateinit var onLink: (ExtractorLink) -> Unit
        onLink = { link ->
            if (link.url.isNotBlank()) {
                val qualityStr = Qualities.getStringByInt(link.quality)
                val cleanQuality = if (qualityStr.equals("Unknown", ignoreCase = true)) "" else qualityStr.trim()
                val serverName = when {
                    link.name.isNotBlank() && !link.name.equals(cleanQuality, ignoreCase = true) -> link.name.trim()
                    link.source.isNotBlank() -> link.source.trim()
                    else -> "Server"
                }
                val qualityName = if (cleanQuality.isNotBlank() && !serverName.contains(cleanQuality, ignoreCase = true)) {
                    "$serverName - $cleanQuality"
                } else if (serverName.contains(" - ") || serverName.startsWith("[")) {
                    serverName
                } else {
                    "$serverName - Default"
                }

                val okhttpHeaders = link.headers.toMutableMap()
                if (link.referer.isNotEmpty()) {
                    okhttpHeaders["Referer"] = link.referer
                }
                if (!okhttpHeaders.containsKey("User-Agent")) {
                    okhttpHeaders["User-Agent"] = com.lagradost.cloudstream3.USER_AGENT
                }

                // Special handling for Google Photos / googleusercontent streams (AnimeDay, CimaCloud, etc.)
                val isGPhoto = link.url.contains("googleusercontent.com", ignoreCase = true) ||
                    link.url.contains("photos.google.com", ignoreCase = true)
                if (isGPhoto) {
                    if (!okhttpHeaders.containsKey("Origin")) {
                        okhttpHeaders["Origin"] = "https://photos.google.com"
                    }
                    if (!okhttpHeaders.containsKey("Referer") || okhttpHeaders["Referer"].isNullOrBlank()) {
                        okhttpHeaders["Referer"] = "https://photos.google.com/"
                    }
                }

                val cm = CookieManager.getInstance()
                val cookieForUrl = try {
                    cm?.getCookie(link.url) ?: if (link.referer.isNotEmpty()) cm?.getCookie(link.referer) else null
                } catch (_: Exception) {
                    null
                }
                if (!cookieForUrl.isNullOrBlank() && !okhttpHeaders.containsKey("Cookie")) {
                    okhttpHeaders["Cookie"] = cookieForUrl
                }

                val video = Video(
                    videoUrl = link.url,
                    videoTitle = qualityName,
                    headers = okhttpHeaders.toHeaders(),
                    subtitleTracks = subtitles.toList(),
                    initialized = true,
                )
                if (videos.none { it.videoUrl == video.videoUrl }) {
                    videos.add(video)
                    if (isInitialYieldDone.get()) {
                        if (isDirectMedia(video.videoUrl)) {
                            val hosters = listOf(video).toHosterList()
                            if (hosters.isNotEmpty()) {
                                logcat(LogPriority.INFO) { "Streaming newly discovered server: ${video.videoTitle} for ${episode.name}" }
                                discoveredHostersFlow.tryEmit(DiscoveredHostersEvent(episode.url, hosters))
                            }
                        } else if (isEmbedUrl(video.videoUrl)) {
                            extractionScope.launch {
                                try {
                                    withTimeoutOrNull(8_000L) {
                                        com.lagradost.cloudstream3.utils.loadExtractor(
                                            url = video.videoUrl,
                                            referer = baseUrl,
                                            subtitleCallback = onSubtitle,
                                            callback = onLink,
                                        )
                                    }
                                } catch (_: Throwable) {}
                            }
                        }
                    }
                }

                // If this is an HLS master playlist, parse and expand child variant qualities (1080p, 720p, etc.)
                if (link.isM3u8 || link.url.contains(".m3u8", ignoreCase = true)) {
                    extractionScope.launch {
                        try {
                            val req = Request.Builder()
                                .url(link.url)
                                .headers(okhttpHeaders.toHeaders())
                                .build()
                            val res = client.newCall(req).execute()
                            if (res.isSuccessful) {
                                val content = res.body?.string() ?: ""
                                if (content.contains("#EXT-X-STREAM-INF")) {
                                    val variants = parseM3u8Variants(
                                        content = content,
                                        masterUrl = link.url,
                                        serverName = serverName,
                                        headers = okhttpHeaders.toHeaders(),
                                        subtitles = subtitles.toList(),
                                    )
                                    for (v in variants) {
                                        if (videos.none { it.videoUrl == v.videoUrl }) {
                                            videos.add(v)
                                            if (isInitialYieldDone.get()) {
                                                val hosters = listOf(v).toHosterList()
                                                discoveredHostersFlow.tryEmit(DiscoveredHostersEvent(episode.url, hosters))
                                            }
                                        }
                                    }
                                }
                            }
                        } catch (_: Throwable) {}
                    }
                }
            }
        }

        try {
            val loadJob = extractionScope.launch {
                try {
                    val loadData = if (episode.url.contains("anikoto|") && episode.url.startsWith("http", ignoreCase = true)) {
                        "anikoto|" + episode.url.substringAfter("anikoto|")
                    } else {
                        episode.url
                    }
                    api.loadLinks(
                        data = loadData,
                        isCasting = false,
                        subtitleCallback = onSubtitle,
                        callback = onLink,
                    )
                } catch (e: Throwable) {
                    logcat(LogPriority.DEBUG, e) { "api.loadLinks completed or stopped for ${episode.name}" }
                }
            }
            activeExtractionJob = loadJob

            val maxWaitMs = 30_000L
            val pollIntervalMs = 200L
            var waitedMs = 0L

            while (loadJob.isActive && waitedMs < maxWaitMs) {
                delay(pollIntervalMs)
                waitedMs += pollIntervalMs

                // Fast-start eager yield:
                // If we have collected 3+ links after 1.5s, or at least 1 link after 3.5s,
                // yield immediately to the player so users don't wait 30+ seconds for slow/dead hosters!
                if (videos.size >= 3 && waitedMs >= 1_500L) {
                    logcat(LogPriority.INFO) { "Fast-start: Eagerly yielding ${videos.size} links after ${waitedMs}ms" }
                    break
                }
                if (videos.isNotEmpty() && waitedMs >= 3_500L) {
                    logcat(LogPriority.INFO) { "Fast-start: Yielding available ${videos.size} links after ${waitedMs}ms" }
                    break
                }
            }
        } catch (e: Throwable) {
            logcat(LogPriority.ERROR, e) { "Failed to load links for ${episode.name}" }
        }

        // Check if any initial video was added as an embed URL that needs second-pass extraction
        val embedsToExtract = videos.filter { v -> isEmbedUrl(v.videoUrl) }
        if (embedsToExtract.isNotEmpty()) {
            videos.removeAll(embedsToExtract.toSet())
            coroutineScope {
                embedsToExtract.map { embed ->
                    async {
                        try {
                            withTimeoutOrNull(6_000L) {
                                com.lagradost.cloudstream3.utils.loadExtractor(
                                    url = embed.videoUrl,
                                    referer = baseUrl,
                                    subtitleCallback = onSubtitle,
                                    callback = onLink,
                                )
                            }
                        } catch (t: Throwable) {
                            logcat(LogPriority.DEBUG, t) { "Failed deep extract for ${embed.videoUrl}" }
                        }
                    }
                }.awaitAll()
            }
        }

        if (videos.isEmpty() && episode.url.isNotBlank() && (episode.url.startsWith("http://", ignoreCase = true) || episode.url.startsWith("https://", ignoreCase = true))) {
            try {
                withTimeoutOrNull(8_000L) {
                    com.lagradost.cloudstream3.utils.loadExtractor(
                        url = episode.url,
                        referer = baseUrl,
                        subtitleCallback = onSubtitle,
                        callback = onLink,
                    )
                }
            } catch (e: Throwable) {
                logcat(LogPriority.DEBUG, e) { "Direct loadExtractor fallback failed for ${episode.name}" }
            }
        }

        isInitialYieldDone.set(true)
        logcat(LogPriority.INFO) { "Loaded ${videos.size} initial videos for ${episode.name} from ${api.name}. Background extraction continues." }
        return videos.toList()
    }

    override suspend fun getHosterList(episode: SEpisode): List<Hoster> {
        return getVideoList(episode).toHosterList()
    }

    companion object {
        data class DiscoveredHostersEvent(
            val episodeUrl: String,
            val hosters: List<Hoster>,
        )

        val discoveredHostersFlow = MutableSharedFlow<DiscoveredHostersEvent>(
            replay = 8,
            extraBufferCapacity = 64,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )

        private val extractionScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        private var activeExtractionJob: Job? = null
        private val activeSessionId = java.util.concurrent.atomic.AtomicLong(0L)

        fun beginPlayerSession(): Long {
            cancelExtraction()
            return activeSessionId.incrementAndGet()
        }

        fun cancelExtractionIfSession(sessionId: Long) {
            if (activeSessionId.get() == sessionId) {
                cancelExtraction()
            }
        }

        fun cancelExtraction() {
            activeExtractionJob?.cancel()
            activeExtractionJob = null
        }
    }

    private suspend fun loadDetailsSafely(url: String): LoadResponse? {
        bindActivityContext()
        val candidates = linkedSetOf<String>()
        val fixed = api.fixUrl(url)
        candidates.add(fixed)
        candidates.add(url)
        if (url.startsWith(baseUrl, ignoreCase = true)) {
            val rel = url.removePrefix(baseUrl).trimStart('/')
            if (rel.isNotBlank()) {
                candidates.add(rel)
                candidates.add("/$rel")
            }
        } else if (url.startsWith("/")) {
            candidates.add(url.trimStart('/'))
        }
        for (candidate in candidates) {
            try {
                val resp = withTimeoutOrNull(20_000L) {
                    api.load(candidate)
                }
                if (resp != null) return resp
            } catch (e: Throwable) {
                logcat(LogPriority.DEBUG, e) { "api.load failed for candidate '$candidate' in ${api.name}" }
            }
        }
        return null
    }

    private fun toSEpisodeFromAny(obj: Any?, order: Float): SEpisode? {
        if (obj == null) return null
        if (obj is Episode) {
            return obj.toSEpisode(order)
        }
        return try {
            val sEpisode = SEpisode.create()
            val name = obj.javaClass.methods.firstOrNull { it.name == "getName" }?.invoke(obj) as? String
            val data = (obj.javaClass.methods.firstOrNull { it.name == "getData" }?.invoke(obj) as? String)
                ?: (obj.javaClass.methods.firstOrNull { it.name == "getUrl" }?.invoke(obj) as? String)
                ?: ""
            val epNum = (obj.javaClass.methods.firstOrNull { it.name == "getEpisode" }?.invoke(obj) as? Int)?.toFloat()
                ?: order
            sEpisode.name = name ?: "Episode ${epNum.toInt()}"
            sEpisode.url = data
            sEpisode.episode_number = epNum
            sEpisode
        } catch (_: Throwable) {
            null
        }
    }

    private fun SearchResponse.toSAnime(): SAnime {
        val sAnime = SAnime.create()
        sAnime.title = name
        sAnime.url = url
        posterUrl?.let { sAnime.thumbnail_url = api.fixUrl(it) }
        return sAnime
    }

    private fun Episode.toSEpisode(
        index: Float,
        seasonNames: Map<Int, String?> = emptyMap(),
    ): SEpisode {
        val sEpisode = SEpisode.create()
        sEpisode.name = this.name ?: "Episode ${this.episode ?: index.toInt()}"
        sEpisode.url = this.data.ifBlank { this.url }
        sEpisode.episode_number = (this.episode ?: index.toInt()).toFloat()
        val seasonNum = this.season
        if (seasonNum != null && seasonNum > 0) {
            val customName = seasonNames[seasonNum]?.trim()?.takeIf { it.isNotEmpty() }
            sEpisode.scanlator = when {
                customName == null -> "Season $seasonNum"
                customName.startsWith("Season", ignoreCase = true) -> customName
                else -> "Season $seasonNum: $customName"
            }
        }
        return sEpisode
    }

    private fun parseM3u8Variants(
        content: String,
        masterUrl: String,
        serverName: String,
        headers: okhttp3.Headers,
        subtitles: List<Track>,
    ): List<Video> {
        val variants = mutableListOf<Video>()
        val lines = content.lines()
        var currentQuality: String? = null
        val baseUri = try { java.net.URI(masterUrl) } catch (_: Exception) { null }

        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.startsWith("#EXT-X-STREAM-INF:")) {
                val resMatch = Regex("""RESOLUTION=(\d+x\d+)""").find(trimmed)
                if (resMatch != null) {
                    val h = resMatch.groupValues[1].substringAfter("x")
                    currentQuality = "${h}p"
                } else {
                    val bwMatch = Regex("""BANDWIDTH=(\d+)""").find(trimmed)
                    if (bwMatch != null) {
                        val bw = bwMatch.groupValues[1].toLongOrNull() ?: 0L
                        currentQuality = "${bw / 1000}k"
                    }
                }
            } else if (trimmed.isNotEmpty() && !trimmed.startsWith("#")) {
                val q = currentQuality ?: "Default"
                val resolvedUrl = try {
                    baseUri?.resolve(trimmed)?.toString() ?: trimmed
                } catch (_: Exception) {
                    if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                        trimmed
                    } else {
                        "${masterUrl.substringBeforeLast('/')}/$trimmed"
                    }
                }
                variants.add(
                    Video(
                        videoUrl = resolvedUrl,
                        videoTitle = "$serverName - $q",
                        headers = headers,
                        subtitleTracks = subtitles,
                        initialized = true,
                    ),
                )
                currentQuality = null
            }
        }
        return variants
    }
}
