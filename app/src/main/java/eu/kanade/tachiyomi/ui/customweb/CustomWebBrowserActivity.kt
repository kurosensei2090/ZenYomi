package eu.kanade.tachiyomi.ui.customweb

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.GppGood
import androidx.compose.material.icons.outlined.GppMaybe
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.ViewList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import eu.kanade.presentation.theme.TachiyomiTheme
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.ui.base.activity.BaseActivity
import eu.kanade.tachiyomi.ui.player.ExoPlayerActivity
import eu.kanade.tachiyomi.ui.player.PlayerActivity
import eu.kanade.tachiyomi.ui.webview.WebViewAdBlocker
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.File

private data class DetectedStream(
    val url: String,
    val label: String,
    val referer: String,
    val userAgent: String,
)

private data class DetectedSubtitle(
    val url: String,
    val ext: String,
    val label: String,
    val referer: String,
    val userAgent: String,
)

private data class PageEpisodeLink(
    val title: String,
    val url: String,
)

class CustomWebBrowserActivity : BaseActivity() {

    private var webViewRef: WebView? = null
    private val detectedStreams = mutableStateListOf<DetectedStream>()
    private val detectedSubtitles = mutableStateListOf<DetectedSubtitle>()
    private val parsedPlaylists = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    private val currentTitleState = mutableStateOf("")
    private val currentUrlState = mutableStateOf("")
    private var initialSiteUrl: String = ""
    private var lastSafeSiteUrl: String = ""
    private val loadingProgressState = mutableIntStateOf(0)
    private val adBlockEnabledState = mutableStateOf(true)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val initialUrl = intent.getStringExtra(EXTRA_URL).orEmpty()
        val initialTitle = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        if (initialUrl.isBlank()) {
            finish()
            return
        }
        currentTitleState.value = initialTitle.ifBlank { initialUrl }
        currentUrlState.value = initialUrl
        initialSiteUrl = initialUrl
        lastSafeSiteUrl = initialUrl

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    navigateBackSafely()
                }
            },
        )

        setContent {
            TachiyomiTheme {
                CustomWebBrowserScreen(initialUrl = initialUrl)
            }
        }
    }

    override fun onDestroy() {
        webViewRef?.destroy()
        webViewRef = null
        super.onDestroy()
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Composable
    private fun CustomWebBrowserScreen(initialUrl: String) {
        val pageTitle by currentTitleState
        val pageUrl by currentUrlState
        val progress by loadingProgressState
        val adBlockEnabled by adBlockEnabledState

        var showStreamsDialog by remember { mutableStateOf(false) }
        var selectedStreamForPlayer by remember { mutableStateOf<DetectedStream?>(null) }
        var showEpisodesDialog by remember { mutableStateOf(false) }
        var pageEpisodes by remember { mutableStateOf<List<PageEpisodeLink>>(emptyList()) }
        var isScanningEpisodes by remember { mutableStateOf(false) }

        if (showStreamsDialog) {
            AlertDialog(
                onDismissRequest = { showStreamsDialog = false },
                title = { Text("Streams (${detectedStreams.size}) & Subtitles (${detectedSubtitles.size})") },
                text = {
                    if (detectedStreams.isEmpty() && detectedSubtitles.isEmpty()) {
                        Text(
                            "No video stream or subtitle detected yet. Tap play on the video player inside the page and wait a moment.",
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp),
                        ) {
                            items(detectedStreams) { stream ->
                                ListItem(
                                    modifier = Modifier.clickable {
                                        showStreamsDialog = false
                                        selectedStreamForPlayer = stream
                                    },
                                    leadingContent = {
                                        Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                                    },
                                    headlineContent = {
                                        Text(
                                            text = stream.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    supportingContent = {
                                        Text(
                                            text = stream.url,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                    },
                                )
                            }
                            items(detectedSubtitles) { sub ->
                                ListItem(
                                    modifier = Modifier.clickable {
                                        downloadSubtitleFile(sub)
                                    },
                                    leadingContent = {
                                        Icon(Icons.Outlined.Download, contentDescription = "Download Subtitle")
                                    },
                                    headlineContent = {
                                        Text(
                                            text = "${sub.label} (Download .${sub.ext})",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    supportingContent = {
                                        Text(
                                            text = sub.url,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                    },
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showStreamsDialog = false }) {
                        Text("Close")
                    }
                },
            )
        }

        selectedStreamForPlayer?.let { stream ->
            AlertDialog(
                onDismissRequest = { selectedStreamForPlayer = null },
                title = { Text("Choose Player") },
                text = {
                    Text(
                        text = "Play \"${stream.label}\" in ExoPlayer or MPV?",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
                confirmButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = {
                                selectedStreamForPlayer = null
                                launchStreamInPlayer(stream, useMpv = true)
                            },
                        ) {
                            Text("MPV")
                        }
                        TextButton(
                            onClick = {
                                selectedStreamForPlayer = null
                                launchStreamInPlayer(stream, useMpv = false)
                            },
                        ) {
                            Text("ExoPlayer")
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = { selectedStreamForPlayer = null }) {
                        Text("Cancel")
                    }
                },
            )
        }

        if (showEpisodesDialog) {
            AlertDialog(
                onDismissRequest = { showEpisodesDialog = false },
                title = { Text("Episodes on Page (${pageEpisodes.size})") },
                text = {
                    when {
                        isScanningEpisodes -> {
                            Text("Scanning page for episodes...")
                        }
                        pageEpisodes.isEmpty() -> {
                            Text("No episode links detected on this page.")
                        }
                        else -> {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 360.dp),
                            ) {
                                items(pageEpisodes) { ep ->
                                    ListItem(
                                        modifier = Modifier.clickable {
                                            showEpisodesDialog = false
                                            detectedStreams.clear()
                                            detectedSubtitles.clear()
                                            webViewRef?.loadUrl(ep.url)
                                        },
                                        headlineContent = {
                                            Text(
                                                text = ep.title,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        },
                                        supportingContent = {
                                            Text(
                                                text = ep.url,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                style = MaterialTheme.typography.bodySmall,
                                            )
                                        },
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

        Scaffold(
            topBar = {
                Column {
                    TopAppBar(
                        title = {
                            Column {
                                Text(
                                    text = pageTitle.ifBlank { "Web Browser" },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = pageUrl,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        navigationIcon = {
                            IconButton(onClick = { navigateBackSafely() }) {
                                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = {
                                    val target = lastSafeSiteUrl.ifBlank { initialSiteUrl }
                                    if (target.isNotBlank()) {
                                        webViewRef?.loadUrl(target)
                                    }
                                },
                            ) {
                                Icon(Icons.Outlined.Home, contentDescription = "Return to Site")
                            }
                            IconButton(
                                onClick = {
                                    val next = !adBlockEnabled
                                    adBlockEnabledState.value = next
                                    webViewRef?.settings?.javaScriptCanOpenWindowsAutomatically = !next
                                    toast(if (next) "Ad & popup blocker enabled" else "Ad & popup blocker paused")
                                },
                            ) {
                                Icon(
                                    imageVector = if (adBlockEnabled) Icons.Outlined.GppGood else Icons.Outlined.GppMaybe,
                                    contentDescription = "Toggle Ad & Popup Blocker",
                                )
                            }
                            IconButton(
                                onClick = {
                                    isScanningEpisodes = true
                                    showEpisodesDialog = true
                                    scanPageEpisodes { found ->
                                        pageEpisodes = found
                                        isScanningEpisodes = false
                                    }
                                },
                            ) {
                                Icon(Icons.Outlined.ViewList, contentDescription = "Page Episodes")
                            }
                            IconButton(
                                onClick = {
                                    scanDomMediaAndSubtitles()
                                    showStreamsDialog = true
                                },
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (detectedStreams.isNotEmpty()) {
                                            Badge { Text("${detectedStreams.size}") }
                                        }
                                    },
                                ) {
                                    Icon(Icons.Outlined.PlayArrow, contentDescription = "Play Stream")
                                }
                            }
                            IconButton(
                                onClick = {
                                    val urlToOpen = currentUrlState.value
                                    if (urlToOpen.startsWith("http://", true) || urlToOpen.startsWith("https://", true)) {
                                        runCatching {
                                            startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(urlToOpen)))
                                        }.onFailure {
                                            toast("No browser app found")
                                        }
                                    }
                                },
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = "Open in Browser")
                            }
                            IconButton(onClick = { webViewRef?.reload() }) {
                                Icon(Icons.Outlined.Refresh, contentDescription = "Reload")
                            }
                            IconButton(onClick = { finish() }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Close")
                            }
                        },
                    )
                    if (progress in 1..99) {
                        LinearProgressIndicator(
                            progress = { progress / 100f },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
        ) { contentPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
            ) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.javaScriptCanOpenWindowsAutomatically = false
                            settings.setSupportMultipleWindows(true)
                            settings.mediaPlaybackRequiresUserGesture = false
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                            val ua = WebViewAdBlocker.cleanUserAgentForBrowser(settings.userAgentString)
                            if (ua.isNotBlank() && ua != settings.userAgentString) {
                                settings.userAgentString = ua
                            }
                            webChromeClient = object : WebChromeClient() {
                                override fun onCreateWindow(
                                    view: WebView?,
                                    isDialog: Boolean,
                                    isUserGesture: Boolean,
                                    resultMsg: android.os.Message?,
                                ): Boolean {
                                    if (adBlockEnabledState.value) {
                                        return false
                                    }
                                    return super.onCreateWindow(view, isDialog, isUserGesture, resultMsg)
                                }

                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    loadingProgressState.intValue = newProgress
                                }

                                override fun onReceivedTitle(view: WebView?, title: String?) {
                                    if (!title.isNullOrBlank()) {
                                        currentTitleState.value = title
                                    }
                                }
                            }
                            webViewClient = object : WebViewClient() {
                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    super.onPageStarted(view, url, favicon)
                                    if (!url.isNullOrBlank() && url != currentUrlState.value) {
                                        currentUrlState.value = url
                                        if (WebViewAdBlocker.isSameSiteHost(url, initialSiteUrl)) {
                                            lastSafeSiteUrl = url
                                        }
                                        detectedStreams.clear()
                                        detectedSubtitles.clear()
                                        parsedPlaylists.clear()
                                        detectGoogleDriveStreams(url, ua)
                                    }
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    if (!url.isNullOrBlank()) {
                                        currentUrlState.value = url
                                        if (WebViewAdBlocker.isSameSiteHost(url, initialSiteUrl)) {
                                            lastSafeSiteUrl = url
                                        }
                                        detectGoogleDriveStreams(url, ua)
                                    }
                                    if (adBlockEnabledState.value) {
                                        view?.evaluateJavascript(WebViewAdBlocker.POPUP_AND_AD_CLEANUP_JS, null)
                                    }
                                    scanDomMediaAndSubtitles()
                                }

                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                ): Boolean {
                                    val reqUrl = request?.url?.toString().orEmpty()
                                    if (adBlockEnabledState.value && reqUrl.isNotBlank()) {
                                        if (WebViewAdBlocker.isBlockedNavigationUrl(reqUrl)) {
                                            return true
                                        }
                                        val isMainFrame = request?.isForMainFrame == true
                                        if (isMainFrame &&
                                            !WebViewAdBlocker.isSameSiteHost(reqUrl, initialSiteUrl) &&
                                            !WebViewAdBlocker.isAuthOrDriveHost(reqUrl)
                                        ) {
                                            runOnUiThread { toast("Blocked popup redirect") }
                                            return true
                                        }
                                    }
                                    return super.shouldOverrideUrlLoading(view, request)
                                }

                                override fun shouldInterceptRequest(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                ): WebResourceResponse? {
                                    val reqUrl = request?.url?.toString().orEmpty()
                                    if (reqUrl.isNotBlank()) {
                                        val ref = request?.requestHeaders?.entries
                                            ?.firstOrNull { it.key.equals("Referer", ignoreCase = true) }
                                            ?.value
                                            ?: currentUrlState.value
                                        inspectNetworkUrl(reqUrl, ref, ua)
                                        if (adBlockEnabledState.value && WebViewAdBlocker.isAdOrTrackerUrl(reqUrl)) {
                                            return WebViewAdBlocker.emptyResponseFor(reqUrl)
                                        }
                                    }
                                    return super.shouldInterceptRequest(view, request)
                                }
                            }
                            loadUrl(initialUrl)
                            webViewRef = this
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    private fun navigateBackSafely() {
        val wv = webViewRef
        if (wv == null) {
            finish()
            return
        }
        val cur = currentUrlState.value
        if (!WebViewAdBlocker.isSameSiteHost(cur, initialSiteUrl) && lastSafeSiteUrl.isNotBlank()) {
            wv.loadUrl(lastSafeSiteUrl)
            return
        }
        if (wv.canGoBack()) {
            wv.goBack()
        } else {
            finish()
        }
    }

    private fun detectGoogleDriveStreams(pageUrl: String, userAgent: String) {
        val driveId = extractGoogleDriveFileId(pageUrl) ?: return
        val directUserContent = "https://drive.usercontent.google.com/download?id=$driveId&export=download&confirm=t"
        val directUc = "https://drive.google.com/uc?export=download&id=$driveId"
        runOnUiThread {
            if (detectedStreams.none { it.url == directUserContent }) {
                detectedStreams.add(
                    DetectedStream(
                        url = directUserContent,
                        label = "Google Drive (Direct)",
                        referer = "https://drive.google.com/",
                        userAgent = userAgent,
                    ),
                )
            }
            if (detectedStreams.none { it.url == directUc }) {
                detectedStreams.add(
                    DetectedStream(
                        url = directUc,
                        label = "Google Drive (Mirror)",
                        referer = "https://drive.google.com/",
                        userAgent = userAgent,
                    ),
                )
            }
        }
    }

    private fun extractGoogleDriveFileId(url: String): String? {
        val lower = url.lowercase()
        if (!lower.contains("drive.google.com") && !lower.contains("drive.usercontent.google.com")) {
            return null
        }
        val pathMatch = Regex("/file/d/([a-zA-Z0-9_-]{10,})").find(url)?.groupValues?.getOrNull(1)
        if (!pathMatch.isNullOrBlank()) return pathMatch
        return runCatching { android.net.Uri.parse(url).getQueryParameter("id") }
            .getOrNull()
            ?.takeIf { it.length >= 10 }
    }

    private fun inspectNetworkUrl(url: String, referer: String, userAgent: String) {
        val lower = url.lowercase()
        val clean = lower.substringBefore('?').substringBefore('#')
        when {
            lower.contains("googlevideo.com/videoplayback") ||
                (lower.contains("drive.usercontent.google.com/download") && lower.contains("id=")) -> {
                runOnUiThread {
                    if (detectedStreams.none { it.url == url }) {
                        detectedStreams.add(0, DetectedStream(url, "Google Drive Stream", referer, userAgent))
                    }
                }
            }
            clean.endsWith(".m3u8") ||
                clean.endsWith(".mp4") ||
                clean.endsWith(".mkv") ||
                clean.endsWith(".webm") ||
                clean.endsWith(".mpd") ||
                lower.contains(".m3u8?") -> {
                val typeLabel = when {
                    clean.endsWith(".m3u8") || lower.contains(".m3u8?") -> "HLS Stream (.m3u8)"
                    clean.endsWith(".mpd") -> "DASH Stream (.mpd)"
                    clean.endsWith(".mkv") -> "MKV Video"
                    clean.endsWith(".webm") -> "WebM Video"
                    else -> "MP4 Video"
                }
                runOnUiThread {
                    if (detectedStreams.none { it.url == url }) {
                        detectedStreams.add(0, DetectedStream(url, typeLabel, referer, userAgent))
                    }
                }
                if ((clean.endsWith(".m3u8") || lower.contains(".m3u8?")) && parsedPlaylists.add(url)) {
                    expandHlsMasterPlaylist(url, referer, userAgent)
                }
            }
            clean.endsWith(".srt") ||
                clean.endsWith(".vtt") ||
                clean.endsWith(".ass") ||
                lower.contains(".srt?") ||
                lower.contains(".vtt?") ||
                lower.contains(".ass?") -> {
                val ext = when {
                    clean.endsWith(".ass") || lower.contains(".ass?") -> "ass"
                    clean.endsWith(".vtt") || lower.contains(".vtt?") -> "vtt"
                    else -> "srt"
                }
                val fileName = clean.substringAfterLast('/').ifBlank { "subtitle.$ext" }
                runOnUiThread {
                    if (detectedSubtitles.none { it.url == url }) {
                        detectedSubtitles.add(DetectedSubtitle(url, ext, fileName, referer, userAgent))
                    }
                }
            }
        }
    }

    private fun expandHlsMasterPlaylist(playlistUrl: String, referer: String, userAgent: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching {
                val client = Injekt.get<NetworkHelper>().client
                val reqBuilder = Request.Builder().url(playlistUrl)
                if (referer.isNotBlank()) reqBuilder.header("Referer", referer)
                if (userAgent.isNotBlank()) reqBuilder.header("User-Agent", userAgent)
                val cookies = runCatching { CookieManager.getInstance().getCookie(playlistUrl) }.getOrNull()
                if (!cookies.isNullOrBlank()) reqBuilder.header("Cookie", cookies)

                val body = client.newCall(reqBuilder.build()).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching
                    resp.body.string()
                }
                if (!body.contains("#EXTM3U")) return@runCatching

                val baseUri = runCatching { java.net.URI(playlistUrl) }.getOrNull()
                val lines = body.lines()
                val foundStreams = mutableListOf<Pair<Int, DetectedStream>>()
                val foundSubs = mutableListOf<DetectedSubtitle>()

                for (i in lines.indices) {
                    val line = lines[i].trim()
                    if (line.startsWith("#EXT-X-STREAM-INF:", ignoreCase = true)) {
                        val resMatch = Regex("""RESOLUTION=\d+x(\d+)""", RegexOption.IGNORE_CASE).find(line)
                        val height = resMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
                        val nextUrl = lines.getOrNull(i + 1)?.trim().orEmpty()
                        if (nextUrl.isNotBlank() && !nextUrl.startsWith("#")) {
                            val resolved = runCatching { baseUri?.resolve(nextUrl)?.toString() }.getOrNull() ?: nextUrl
                            val label = if (height > 0) "HLS ${height}p" else "HLS Variant"
                            foundStreams.add(height to DetectedStream(resolved, label, referer, userAgent))
                        }
                    } else if (line.startsWith("#EXT-X-MEDIA:", ignoreCase = true) &&
                        line.contains("TYPE=SUBTITLES", ignoreCase = true)
                    ) {
                        val uriMatch = Regex("""URI="([^"]+)"""").find(line)
                        val nameMatch = Regex("""NAME="([^"]+)"""").find(line)
                        val subUri = uriMatch?.groupValues?.getOrNull(1).orEmpty()
                        if (subUri.isNotBlank()) {
                            val resolved = runCatching { baseUri?.resolve(subUri)?.toString() }.getOrNull() ?: subUri
                            val ext = when {
                                resolved.lowercase().contains(".ass") -> "ass"
                                resolved.lowercase().contains(".srt") -> "srt"
                                else -> "vtt"
                            }
                            val label = nameMatch?.groupValues?.getOrNull(1)?.ifBlank { null } ?: "HLS Subtitle"
                            foundSubs.add(DetectedSubtitle(resolved, ext, label, referer, userAgent))
                        }
                    }
                }

                if (foundStreams.isNotEmpty() || foundSubs.isNotEmpty()) {
                    withContext(Dispatchers.Main) {
                        foundStreams.sortedByDescending { it.first }.forEach { (_, stream) ->
                            if (detectedStreams.none { it.url == stream.url }) {
                                detectedStreams.add(stream)
                            }
                        }
                        foundSubs.forEach { sub ->
                            if (detectedSubtitles.none { it.url == sub.url }) {
                                detectedSubtitles.add(sub)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun scanDomMediaAndSubtitles() {
        val wv = webViewRef ?: return
        val ua = wv.settings.userAgentString
        val pageUrl = currentUrlState.value
        val js = """
            (function() {
                var out = { videos: [], subs: [] };
                function scanDoc(doc) {
                    if (!doc) return;
                    var vids = doc.querySelectorAll('video, video source');
                    for (var i = 0; i < vids.length; i++) {
                        var src = vids[i].currentSrc || vids[i].src || vids[i].getAttribute('src') || '';
                        if (src && src.startsWith('http')) {
                            var label = vids[i].getAttribute('label') || vids[i].getAttribute('size') || '';
                            out.videos.push({ url: src, label: label ? ('Video ' + label) : 'DOM Video' });
                        }
                    }
                    var tracks = doc.querySelectorAll('track');
                    for (var j = 0; j < tracks.length; j++) {
                        var tSrc = tracks[j].src || tracks[j].getAttribute('src') || '';
                        if (tSrc && tSrc.startsWith('http')) {
                            var tLabel = tracks[j].getAttribute('label') || tracks[j].getAttribute('srclang') || 'Web Subtitle';
                            out.subs.push({ url: tSrc, label: tLabel });
                        }
                    }
                }
                scanDoc(document);
                var frames = document.querySelectorAll('iframe');
                for (var f = 0; f < frames.length; f++) {
                    try { scanDoc(frames[f].contentDocument); } catch (e) {}
                }
                return JSON.stringify(out);
            })();
        """.trimIndent()

        wv.evaluateJavascript(js) { raw ->
            runCatching {
                val jsonStr = if (raw.startsWith("\"") && raw.endsWith("\"")) {
                    org.json.JSONTokener(raw).nextValue().toString()
                } else {
                    raw
                }
                val obj = org.json.JSONObject(jsonStr)
                val vids = obj.optJSONArray("videos")
                if (vids != null) {
                    for (i in 0 until vids.length()) {
                        val v = vids.optJSONObject(i) ?: continue
                        val u = v.optString("url").trim()
                        val l = v.optString("label", "DOM Video").trim()
                        if (u.isNotBlank() && detectedStreams.none { it.url == u }) {
                            detectedStreams.add(DetectedStream(u, l, pageUrl, ua))
                        }
                    }
                }
                val subs = obj.optJSONArray("subs")
                if (subs != null) {
                    for (i in 0 until subs.length()) {
                        val s = subs.optJSONObject(i) ?: continue
                        val u = s.optString("url").trim()
                        val l = s.optString("label", "Web Subtitle").trim()
                        val ext = when {
                            u.lowercase().contains(".ass") -> "ass"
                            u.lowercase().contains(".srt") -> "srt"
                            else -> "vtt"
                        }
                        if (u.isNotBlank() && detectedSubtitles.none { it.url == u }) {
                            detectedSubtitles.add(DetectedSubtitle(u, ext, l, pageUrl, ua))
                        }
                    }
                }
            }
        }
    }

    private fun scanPageEpisodes(onResult: (List<PageEpisodeLink>) -> Unit) {
        val wv = webViewRef
        if (wv == null) {
            onResult(emptyList())
            return
        }
        val js = """
            (function() {
                var seen = {};
                var out = [];
                var epRegex = /(episode|ep[-_/]?\d+|s\d+e\d+|\/e\/|\/v\/|watch|play|stream|الحلقة|حلقة|ح\s*\d+|episodio|capitulo|第.*集|集|話)/i;
                function scanDoc(doc) {
                    if (!doc) return;
                    var els = Array.from(doc.querySelectorAll('a[href], [data-href], [data-url]'));
                    for (var i = 0; i < els.length; i++) {
                        var el = els[i];
                        var href = el.href || el.getAttribute('data-href') || el.getAttribute('data-url') || '';
                        if (!href || href.startsWith('javascript:') || href.startsWith('#')) continue;
                        var text = (el.innerText || el.textContent || el.title || el.getAttribute('aria-label') || '').replace(/\s+/g, ' ').trim();
                        if (!text || text.length > 100) continue;
                        if (epRegex.test(href) || epRegex.test(text) || /^(ep\.?\s*)?\d{1,4}$/i.test(text)) {
                            if (!seen[href]) {
                                seen[href] = true;
                                out.push({ title: text, url: href });
                            }
                        }
                    }
                }
                scanDoc(document);
                var frames = document.querySelectorAll('iframe');
                for (var f = 0; f < frames.length; f++) {
                    try { scanDoc(frames[f].contentDocument); } catch (e) {}
                }
                return JSON.stringify(out.slice(0, 250));
            })();
        """.trimIndent()

        wv.evaluateJavascript(js) { raw ->
            val parsed = runCatching {
                val unquoted = if (raw.startsWith("\"") && raw.endsWith("\"")) {
                    JSONArray(org.json.JSONTokener(raw).nextValue().toString())
                } else {
                    JSONArray(raw)
                }
                buildList {
                    for (i in 0 until unquoted.length()) {
                        val obj = unquoted.optJSONObject(i) ?: continue
                        val title = obj.optString("title", "").trim()
                        val url = obj.optString("url", "").trim()
                        if (title.isNotBlank() && url.isNotBlank()) {
                            add(PageEpisodeLink(title, url))
                        }
                    }
                }
            }.getOrDefault(emptyList())
            onResult(parsed)
        }
    }

    private fun launchStreamInPlayer(stream: DetectedStream, useMpv: Boolean) {
        val headersMap = hashMapOf<String, String>()
        if (stream.referer.isNotBlank()) {
            headersMap["Referer"] = stream.referer
        }
        if (stream.userAgent.isNotBlank()) {
            headersMap["User-Agent"] = stream.userAgent
        }
        val cookies = runCatching { CookieManager.getInstance().getCookie(stream.url) }.getOrNull()
        if (!cookies.isNullOrBlank()) {
            headersMap["Cookie"] = cookies
        }
        val title = currentTitleState.value.ifBlank { "Web Stream" }
        val subtitleUrls = ArrayList(detectedSubtitles.map { it.url })
        val allStreamUrls = ArrayList(detectedStreams.map { it.url })
        val allStreamLabels = ArrayList(detectedStreams.map { it.label })
        val intent = if (useMpv) {
            PlayerActivity.newDirectStreamIntent(
                context = this,
                streamUrl = stream.url,
                title = title,
                headers = headersMap,
                subtitleUrls = subtitleUrls,
            )
        } else {
            ExoPlayerActivity.newDirectStreamIntent(
                context = this,
                streamUrl = stream.url,
                title = title,
                headers = headersMap,
                subtitleUrls = subtitleUrls,
                allStreamUrls = allStreamUrls,
                allStreamLabels = allStreamLabels,
            )
        }
        startActivity(intent)
        toast(if (useMpv) "Opening stream in MPV..." else "Opening stream in ExoPlayer...")
    }

    private fun downloadSubtitleFile(sub: DetectedSubtitle) {
        toast("Downloading .${sub.ext} subtitle...")
        lifecycleScope.launch(Dispatchers.IO) {
            val result = runCatching {
                val client = Injekt.get<NetworkHelper>().client
                val reqBuilder = Request.Builder().url(sub.url)
                if (sub.referer.isNotBlank()) reqBuilder.header("Referer", sub.referer)
                if (sub.userAgent.isNotBlank()) reqBuilder.header("User-Agent", sub.userAgent)
                val cookies = runCatching { CookieManager.getInstance().getCookie(sub.url) }.getOrNull()
                if (!cookies.isNullOrBlank()) reqBuilder.header("Cookie", cookies)

                val bytes = client.newCall(reqBuilder.build()).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("HTTP ${resp.code}")
                    }
                    resp.body.bytes()
                }
                if (bytes.isEmpty()) throw IllegalStateException("Empty subtitle file")

                val safeBase = currentTitleState.value
                    .ifBlank { sub.label.substringBeforeLast('.') }
                    .replace(Regex("""[^\p{L}\p{N}._-]+"""), "_")
                    .trim('_')
                    .take(40)
                    .ifBlank { "subtitle" }
                val fileName = "${safeBase}_${System.currentTimeMillis() % 100000}.${sub.ext}"

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val mime = when (sub.ext) {
                        "vtt" -> "text/vtt"
                        "srt" -> "application/x-subrip"
                        else -> "text/plain"
                    }
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                        put(MediaStore.Downloads.MIME_TYPE, mime)
                        put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/ZenYomi")
                    }
                    val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        ?: throw IllegalStateException("Unable to create download file")
                    contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                        ?: throw IllegalStateException("Unable to write download file")
                    "Downloads/ZenYomi/$fileName"
                } else {
                    @Suppress("DEPRECATION")
                    val dir = File(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                        "ZenYomi",
                    ).apply { mkdirs() }
                    val outFile = File(dir, fileName)
                    outFile.writeBytes(bytes)
                    "Downloads/ZenYomi/$fileName"
                }
            }
            withContext(Dispatchers.Main) {
                result.onSuccess { savedPath ->
                    toast("Saved subtitle to $savedPath")
                }.onFailure { err ->
                    toast("Subtitle download failed: ${err.message}")
                }
            }
        }
    }

    companion object {
        private const val EXTRA_URL = "extra_custom_web_url"
        private const val EXTRA_TITLE = "extra_custom_web_title"

        fun newIntent(context: Context, url: String, title: String = ""): Intent {
            return Intent(context, CustomWebBrowserActivity::class.java).apply {
                putExtra(EXTRA_URL, url)
                putExtra(EXTRA_TITLE, title)
            }
        }
    }
}
