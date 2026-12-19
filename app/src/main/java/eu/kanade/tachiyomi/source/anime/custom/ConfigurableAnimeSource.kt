package eu.kanade.tachiyomi.source.anime.custom

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.animesource.model.AnimesPage
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode
import eu.kanade.tachiyomi.animesource.model.Track
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.ui.webview.WebViewAdBlocker
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Headers
import okhttp3.Request
import okhttp3.Response
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.net.URLEncoder
import java.util.concurrent.CopyOnWriteArrayList

@Suppress("OVERRIDE_DEPRECATION")
class ConfigurableAnimeSource(
    private val context: Context,
    val config: CustomAnimeSourceConfig,
) : AnimeHttpSource() {

    override val id: Long = config.stableNumericId
    override val name: String = "${config.name} [JSON]"
    override val lang: String = config.lang
    override val baseUrl: String = config.baseUrl
    override val supportsLatest: Boolean = config.latestUrl.isNotBlank()

    override fun headersBuilder(): Headers.Builder {
        val builder = super.headersBuilder()
        if (config.userAgent.isNotBlank()) {
            builder.set("User-Agent", config.userAgent)
        }
        config.headers.forEach { (k, v) ->
            builder.set(k, v)
        }
        return builder
    }

    private fun buildPageUrl(template: String, page: Int, query: String = ""): String {
        val encodedQuery = URLEncoder.encode(query, "UTF-8")
        val replaced = template
            .replace("{page}", page.toString())
            .replace("{query}", encodedQuery)
        return resolveUrl(replaced, baseUrl)
    }

    private fun resolveUrl(raw: String, pageBase: String = baseUrl): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        return when {
            trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.startsWith("//") -> "https:$trimmed"
            trimmed.startsWith("/") -> "${pageBase.trimEnd('/')}$trimmed"
            else -> "${pageBase.trimEnd('/')}/$trimmed"
        }
    }

    private fun toRelativeOrFullUrl(raw: String): String {
        val resolved = resolveUrl(raw, baseUrl)
        return if (resolved.startsWith(baseUrl)) {
            resolved.removePrefix(baseUrl).ifBlank { "/" }
        } else {
            resolved
        }
    }

    private fun fetchDocument(url: String, referer: String = baseUrl): Document {
        val reqBuilder = Request.Builder()
            .url(url)
            .headers(headers)
        if (referer.isNotBlank()) {
            reqBuilder.header("Referer", referer)
        }
        client.newCall(reqBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code} for $url")
            }
            val html = response.body.string()
            return Jsoup.parse(html, url)
        }
    }

    private fun extractAttrOrText(root: Element, selector: String, attr: String = ""): String {
        val target = if (selector.isBlank()) root else root.selectFirst(selector) ?: return ""
        if (attr.isBlank() || attr.equals("text", ignoreCase = true)) {
            return target.text().trim()
        }
        val primary = target.attr(attr).trim()
        if (primary.isNotBlank() && !primary.startsWith("data:image")) {
            return primary
        }
        if (attr.equals("src", ignoreCase = true)) {
            for (fallback in listOf("data-src", "data-lazy-src", "data-original", "srcset")) {
                val v = target.attr(fallback).trim().substringBefore(" ").trim()
                if (v.isNotBlank() && !v.startsWith("data:image")) return v
            }
        }
        return primary
    }

    private fun parseCatalog(doc: Document): AnimesPage {
        val sel = config.catalog
        if (sel.itemSelector.isBlank()) return AnimesPage(emptyList(), false)
        val items = doc.select(sel.itemSelector).mapNotNull { el ->
            val title = extractAttrOrText(el, sel.titleSelector, sel.titleAttr)
            val rawUrl = extractAttrOrText(el, sel.urlSelector, sel.urlAttr)
            if (title.isBlank() || rawUrl.isBlank()) return@mapNotNull null
            val rawCover = if (sel.coverSelector.isNotBlank()) {
                extractAttrOrText(el, sel.coverSelector, sel.coverAttr)
            } else {
                ""
            }
            SAnime.create().apply {
                this.title = title
                this.url = toRelativeOrFullUrl(rawUrl)
                this.thumbnail_url = if (rawCover.isNotBlank()) resolveUrl(rawCover, doc.location().ifBlank { baseUrl }) else null
            }
        }
        val hasNext = sel.nextPageSelector.isNotBlank() && doc.selectFirst(sel.nextPageSelector) != null
        return AnimesPage(items, hasNext)
    }

    override suspend fun getPopularAnime(page: Int): AnimesPage = withContext(Dispatchers.IO) {
        val urlTemplate = config.popularUrl.ifBlank { "/" }
        val url = buildPageUrl(urlTemplate, page)
        parseCatalog(fetchDocument(url))
    }

    override suspend fun getLatestUpdates(page: Int): AnimesPage = withContext(Dispatchers.IO) {
        val urlTemplate = config.latestUrl.ifBlank { config.popularUrl.ifBlank { "/" } }
        val url = buildPageUrl(urlTemplate, page)
        parseCatalog(fetchDocument(url))
    }

    override suspend fun getSearchAnime(page: Int, query: String, filters: AnimeFilterList): AnimesPage =
        withContext(Dispatchers.IO) {
            if (config.searchUrl.isBlank()) {
                return@withContext AnimesPage(emptyList(), false)
            }
            val url = buildPageUrl(config.searchUrl, page, query)
            parseCatalog(fetchDocument(url))
        }

    override suspend fun getAnimeDetails(anime: SAnime): SAnime = withContext(Dispatchers.IO) {
        val url = resolveUrl(anime.url)
        val doc = fetchDocument(url)
        val sel = config.details
        SAnime.create().apply {
            this.url = anime.url
            this.title = extractAttrOrText(doc, sel.titleSelector).ifBlank { anime.title }
            val cover = if (sel.coverSelector.isNotBlank()) {
                extractAttrOrText(doc, sel.coverSelector, sel.coverAttr)
            } else {
                ""
            }
            this.thumbnail_url = if (cover.isNotBlank()) resolveUrl(cover, url) else anime.thumbnail_url
            this.description = if (sel.descriptionSelector.isNotBlank()) {
                doc.select(sel.descriptionSelector).joinToString("\n") { it.text().trim() }.ifBlank { anime.description }
            } else {
                anime.description
            }
            this.author = if (sel.authorSelector.isNotBlank()) {
                extractAttrOrText(doc, sel.authorSelector).ifBlank { anime.author }
            } else {
                anime.author
            }
            this.genre = if (sel.genreSelector.isNotBlank()) {
                doc.select(sel.genreSelector).joinToString(", ") { it.text().trim() }.ifBlank { anime.genre }
            } else {
                anime.genre
            }
            this.status = anime.status
            this.initialized = true
        }
    }

    override suspend fun getEpisodeList(anime: SAnime): List<SEpisode> = withContext(Dispatchers.IO) {
        val url = resolveUrl(anime.url)
        val doc = fetchDocument(url)
        val sel = config.episodes
        if (sel.itemSelector.isBlank()) return@withContext emptyList()
        val numRegex = runCatching {
            if (sel.numberRegex.isNotBlank()) Regex(sel.numberRegex) else null
        }.getOrNull()

        val elements = doc.select(sel.itemSelector)
        val list = elements.mapIndexedNotNull { idx, el ->
            val rawUrl = extractAttrOrText(el, sel.urlSelector, sel.urlAttr)
            if (rawUrl.isBlank()) return@mapIndexedNotNull null
            val epName = extractAttrOrText(el, sel.nameSelector, sel.nameAttr)
                .ifBlank { "Episode ${idx + 1}" }
            val epNum = numRegex?.find(epName)?.groupValues?.getOrNull(1)?.toFloatOrNull()
                ?: (idx + 1).toFloat()
            SEpisode.create().apply {
                this.url = toRelativeOrFullUrl(rawUrl)
                this.name = epName
                this.episode_number = epNum
            }
        }
        if (sel.reverseOrder) list.reversed() else list
    }

    override suspend fun getVideoList(episode: SEpisode): List<Video> = withContext(Dispatchers.IO) {
        val epUrl = resolveUrl(episode.url)
        val vidCfg = config.video
        val mode = vidCfg.mode.lowercase()

        if (mode != "webview") {
            val direct = runCatching { extractFromHtml(epUrl) }.getOrNull().orEmpty()
            if (direct.isNotEmpty() || mode == "selector") {
                return@withContext direct
            }
        }
        sniffWithWebView(epUrl, vidCfg.webviewTimeoutSeconds)
    }

    private fun extractFromHtml(epUrl: String): List<Video> {
        val doc = fetchDocument(epUrl)
        val vidCfg = config.video
        val videos = mutableListOf<Video>()
        val subtitles = mutableListOf<Track>()

        fun scanDoc(targetDoc: Document, referer: String) {
            val docBase = targetDoc.location().ifBlank { referer }
            if (vidCfg.subtitleSelector.isNotBlank()) {
                targetDoc.select(vidCfg.subtitleSelector).forEach { el ->
                    val subUrl = resolveUrl(extractAttrOrText(el, "", vidCfg.subtitleAttr), docBase)
                    if (subUrl.isNotBlank() && subtitles.none { it.url == subUrl }) {
                        val lang = el.attr("label").ifBlank { el.attr("srclang") }.ifBlank { "Subtitle" }
                        subtitles.add(Track(subUrl, lang))
                    }
                }
            }
            if (vidCfg.videoSelector.isNotBlank()) {
                targetDoc.select(vidCfg.videoSelector).forEach { el ->
                    val streamUrl = resolveUrl(extractAttrOrText(el, "", vidCfg.videoAttr), docBase)
                    if (streamUrl.isNotBlank() && videos.none { it.videoUrl == streamUrl }) {
                        videos.add(makeVideo(streamUrl, referer, subtitles))
                    }
                }
            }
            if (vidCfg.regex.isNotBlank()) {
                val regex = runCatching { Regex(vidCfg.regex) }.getOrNull()
                if (regex != null) {
                    val rawHtml = targetDoc.outerHtml()
                    regex.findAll(rawHtml).forEach { m ->
                        val matchUrl = (m.groupValues.getOrNull(1) ?: m.value).replace("\\/", "/")
                        val resolved = resolveUrl(matchUrl, docBase)
                        if (resolved.isNotBlank() && videos.none { it.videoUrl == resolved }) {
                            videos.add(makeVideo(resolved, referer, subtitles))
                        }
                    }
                }
            }
        }

        scanDoc(doc, epUrl)
        if (videos.isEmpty() && vidCfg.iframeSelector.isNotBlank()) {
            doc.select(vidCfg.iframeSelector).forEach { iframe ->
                val iframeUrl = resolveUrl(iframe.attr("src").ifBlank { iframe.attr("data-src") }, epUrl)
                if (iframeUrl.isNotBlank()) {
                    runCatching {
                        val iframeDoc = fetchDocument(iframeUrl, referer = epUrl)
                        scanDoc(iframeDoc, iframeUrl)
                    }
                }
            }
        }
        return videos
    }

    private fun makeVideo(streamUrl: String, referer: String, subtitles: List<Track>): Video {
        val videoHeaders = headers.newBuilder()
            .set("Referer", referer)
            .build()
        return Video(
            url = streamUrl,
            quality = "${config.name} - Auto",
            videoUrl = streamUrl,
            headers = videoHeaders,
            subtitleTracks = subtitles.toList(),
        )
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun sniffWithWebView(epUrl: String, timeoutSeconds: Int): List<Video> {
        val foundStreams = CopyOnWriteArrayList<Pair<String, String>>() // url to referer
        val foundSubs = CopyOnWriteArrayList<Track>()
        val firstStreamSignal = CompletableDeferred<Unit>()
        val mainHandler = Handler(Looper.getMainLooper())
        var webViewRef: WebView? = null

        withContext(Dispatchers.Main) {
            val wv = WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                if (config.userAgent.isNotBlank()) {
                    settings.userAgentString = config.userAgent
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?,
                    ): WebResourceResponse? {
                        val reqUrl = request?.url?.toString().orEmpty()
                        if (reqUrl.isBlank()) return null
                        if (WebViewAdBlocker.isAdOrTrackerUrl(reqUrl)) {
                            return WebViewAdBlocker.emptyResponseFor(reqUrl)
                        }
                        val lower = reqUrl.substringBefore('?').lowercase()
                        if (lower.endsWith(".m3u8") || lower.endsWith(".mp4") ||
                            lower.endsWith(".mkv") || lower.endsWith(".webm") || lower.endsWith(".mpd")
                        ) {
                            val ref = request?.requestHeaders?.get("Referer") ?: epUrl
                            if (foundStreams.none { it.first == reqUrl }) {
                                foundStreams.add(reqUrl to ref)
                                firstStreamSignal.complete(Unit)
                            }
                        } else if (lower.endsWith(".vtt") || lower.endsWith(".srt") ||
                            lower.endsWith(".ass") || lower.endsWith(".ssa")
                        ) {
                            if (foundSubs.none { it.url == reqUrl }) {
                                val ext = lower.substringAfterLast('.')
                                foundSubs.add(Track(reqUrl, "Subtitle ($ext)"))
                            }
                        }
                        return null
                    }
                }
            }
            webViewRef = wv
            val extraHeaders = mutableMapOf<String, String>()
            config.headers.forEach { (k, v) -> extraHeaders[k] = v }
            extraHeaders.putIfAbsent("Referer", baseUrl)
            wv.loadUrl(epUrl, extraHeaders)
        }

        try {
            withTimeoutOrNull(timeoutSeconds * 1000L) {
                firstStreamSignal.await()
                delay(1500L) // allow subtitles or additional qualities to arrive
            }
        } finally {
            withContext(Dispatchers.Main) {
                webViewRef?.apply {
                    stopLoading()
                    destroy()
                }
            }
        }

        val cookies = runCatching { CookieManager.getInstance().getCookie(epUrl) }.getOrNull()
        return foundStreams.mapIndexed { idx, (streamUrl, ref) ->
            val hb = headers.newBuilder().set("Referer", ref)
            if (!cookies.isNullOrBlank()) {
                hb.set("Cookie", cookies)
            }
            val label = if (foundStreams.size > 1) "${config.name} - Stream ${idx + 1}" else "${config.name} - Auto"
            Video(
                url = streamUrl,
                quality = label,
                videoUrl = streamUrl,
                headers = hb.build(),
                subtitleTracks = foundSubs.toList(),
            )
        }
    }

    override fun popularAnimeRequest(page: Int): Request =
        Request.Builder().url(buildPageUrl(config.popularUrl.ifBlank { "/" }, page)).headers(headers).build()

    override fun popularAnimeParse(response: Response): AnimesPage = throw UnsupportedOperationException()
    override fun latestUpdatesRequest(page: Int): Request =
        Request.Builder().url(buildPageUrl(config.latestUrl.ifBlank { "/" }, page)).headers(headers).build()

    override fun latestUpdatesParse(response: Response): AnimesPage = throw UnsupportedOperationException()
    override fun searchAnimeRequest(page: Int, query: String, filters: AnimeFilterList): Request =
        Request.Builder().url(buildPageUrl(config.searchUrl.ifBlank { "/" }, page, query)).headers(headers).build()

    override fun searchAnimeParse(response: Response): AnimesPage = throw UnsupportedOperationException()
    override fun animeDetailsParse(response: Response): SAnime = throw UnsupportedOperationException()
    override fun episodeListParse(response: Response): List<SEpisode> = throw UnsupportedOperationException()
    override fun videoListParse(response: Response): List<Video> = throw UnsupportedOperationException()
}
