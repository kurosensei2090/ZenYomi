package eu.kanade.tachiyomi.ui.customweb

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import eu.kanade.tachiyomi.source.anime.custom.CatalogSelectors
import eu.kanade.tachiyomi.source.anime.custom.CustomAnimeSourceConfig
import eu.kanade.tachiyomi.source.anime.custom.CustomAnimeSourceManager
import eu.kanade.tachiyomi.source.anime.custom.DetailsSelectors
import eu.kanade.tachiyomi.source.anime.custom.EpisodeSelectors
import eu.kanade.tachiyomi.source.anime.custom.VideoExtractionConfig
import eu.kanade.tachiyomi.ui.base.activity.BaseActivity
import eu.kanade.tachiyomi.ui.webview.WebViewAdBlocker
import eu.kanade.tachiyomi.util.system.toast
import eu.kanade.tachiyomi.util.view.setComposeContent
import org.json.JSONObject

class VisualSourceBuilderActivity : BaseActivity() {

    private val stepState = mutableIntStateOf(1) // 1 = pick anime card, 2 = pick episode link
    private val pickModeState = mutableStateOf(false)
    private val currentUrlState = mutableStateOf("https://")
    private val pageTitleState = mutableStateOf("")

    private val catalogSelectorsState = mutableStateOf<CatalogSelectors?>(null)
    private val catalogCountState = mutableIntStateOf(0)
    private val popularUrlState = mutableStateOf("")
    private val searchUrlState = mutableStateOf("")
    private val sampleAnimeUrlState = mutableStateOf("")

    private val episodeSelectorsState = mutableStateOf<EpisodeSelectors?>(null)
    private val detailsSelectorsState = mutableStateOf(DetailsSelectors())
    private val episodeCountState = mutableIntStateOf(0)
    private val showSaveDialogState = mutableStateOf(false)

    private var webViewRef: WebView? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val initialUrl = intent.getStringExtra(EXTRA_INITIAL_URL)
            ?.takeIf { it.isNotBlank() }
            ?: "https://google.com"
        currentUrlState.value = initialUrl

        setComposeContent {
            val step by stepState
            val pickMode by pickModeState
            val currentUrl by currentUrlState
            val pageTitle by pageTitleState
            val catalogCount by catalogCountState
            val episodeCount by episodeCountState
            val sampleAnimeUrl by sampleAnimeUrlState
            val showSaveDialog by showSaveDialogState

            var urlInput by remember(currentUrl) { mutableStateOf(currentUrl) }

            BackHandler {
                val wv = webViewRef
                if (wv != null && wv.canGoBack()) {
                    wv.goBack()
                } else {
                    finish()
                }
            }

            Scaffold(
                topBar = {
                    Surface(tonalElevation = 3.dp) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                IconButton(onClick = { finish() }) {
                                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Close")
                                }
                                OutlinedTextField(
                                    value = urlInput,
                                    onValueChange = { urlInput = it },
                                    singleLine = true,
                                    placeholder = { Text("Enter anime site URL...") },
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                    keyboardActions = KeyboardActions(
                                        onGo = {
                                            val normalized = normalizeUrl(urlInput)
                                            if (normalized.isNotBlank()) {
                                                pickModeState.value = false
                                                webViewRef?.loadUrl(normalized)
                                            }
                                        },
                                    ),
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(6.dp))
                                FilledTonalButton(
                                    onClick = {
                                        val normalized = normalizeUrl(urlInput)
                                        if (normalized.isNotBlank()) {
                                            pickModeState.value = false
                                            webViewRef?.loadUrl(normalized)
                                        }
                                    },
                                ) {
                                    Text("Go")
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (pickMode) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        },
                                        shape = MaterialTheme.shapes.small,
                                    )
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (step == 1) {
                                            "Step 1/2: Anime List"
                                        } else {
                                            "Step 2/2: Episode List"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = when {
                                            pickMode && step == 1 -> "Now tap any anime card on the page"
                                            pickMode && step == 2 -> "Now tap any episode link on the page"
                                            step == 1 && catalogCount > 0 -> "Detected $catalogCount anime cards"
                                            step == 1 -> "Browse to an anime list, then tap Pick Card"
                                            episodeCount > 0 -> "Detected $episodeCount episodes"
                                            else -> "Open an anime page, then tap Pick Episode"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Button(
                                        onClick = {
                                            val next = !pickMode
                                            pickModeState.value = next
                                            injectPickMode(next, step)
                                        },
                                        colors = if (pickMode) {
                                            ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.error,
                                            )
                                        } else {
                                            ButtonDefaults.buttonColors()
                                        },
                                    ) {
                                        Icon(Icons.Outlined.TouchApp, contentDescription = null)
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            when {
                                                pickMode -> "Cancel"
                                                step == 1 -> "Pick Card"
                                                else -> "Pick Episode"
                                            },
                                        )
                                    }
                                    if (step == 1 && catalogCount > 0) {
                                        FilledTonalButton(
                                            onClick = {
                                                stepState.intValue = 2
                                                pickModeState.value = false
                                                if (sampleAnimeUrl.isNotBlank()) {
                                                    webViewRef?.loadUrl(sampleAnimeUrl)
                                                }
                                            },
                                        ) {
                                            Text("Next")
                                        }
                                    } else if (step == 2 && episodeCount > 0) {
                                        FilledTonalButton(
                                            onClick = { showSaveDialogState.value = true },
                                        ) {
                                            Icon(Icons.Outlined.Check, contentDescription = null)
                                            Spacer(Modifier.width(4.dp))
                                            Text("Save")
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
            ) { padding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                ) {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                )
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                                addJavascriptInterface(PickerJsBridge(), "ZenYomiPicker")
                                webChromeClient = object : WebChromeClient() {
                                    override fun onReceivedTitle(view: WebView?, title: String?) {
                                        if (!title.isNullOrBlank()) pageTitleState.value = title
                                    }
                                }
                                webViewClient = object : WebViewClient() {
                                    override fun shouldInterceptRequest(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                    ): WebResourceResponse? {
                                        val reqUrl = request?.url?.toString().orEmpty()
                                        if (reqUrl.isNotBlank() && WebViewAdBlocker.isAdOrTrackerUrl(reqUrl)) {
                                            return WebViewAdBlocker.emptyResponseFor(reqUrl)
                                        }
                                        return null
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        if (!url.isNullOrBlank()) currentUrlState.value = url
                                        if (pickModeState.value) {
                                            injectPickMode(true, stepState.intValue)
                                        }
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

            if (showSaveDialog) {
                val host = runCatching { Uri.parse(currentUrl).host.orEmpty().removePrefix("www.") }.getOrDefault("")
                val defaultName = pageTitle
                    .substringBefore(" - ")
                    .substringBefore(" | ")
                    .trim()
                    .ifBlank { host.substringBefore('.').replaceFirstChar { it.uppercase() } }
                    .ifBlank { "Custom Source" }
                var sourceName by remember { mutableStateOf(defaultName) }
                var sourceLang by remember { mutableStateOf("en") }

                AlertDialog(
                    onDismissRequest = { showSaveDialogState.value = false },
                    title = { Text("Save Custom Source") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = sourceName,
                                onValueChange = { sourceName = it },
                                label = { Text("Source Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = sourceLang,
                                onValueChange = { sourceLang = it },
                                label = { Text("Language code (e.g. en, ar, ja)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                text = "Detected $catalogCount anime cards and $episodeCount episodes. Video streams will be auto-detected on play.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                val parsedUri = runCatching { Uri.parse(popularUrlState.value.ifBlank { currentUrl }) }.getOrNull()
                                val base = if (parsedUri != null && !parsedUri.scheme.isNullOrBlank() && !parsedUri.host.isNullOrBlank()) {
                                    "${parsedUri.scheme}://${parsedUri.host}"
                                } else {
                                    "https://$host"
                                }
                                val popPath = popularUrlState.value.removePrefix(base).ifBlank { "/" }
                                val config = CustomAnimeSourceConfig(
                                    name = sourceName.trim().ifBlank { defaultName },
                                    lang = sourceLang.trim().ifBlank { "en" },
                                    baseUrl = base,
                                    popularUrl = popPath,
                                    searchUrl = searchUrlState.value,
                                    catalog = catalogSelectorsState.value ?: CatalogSelectors(),
                                    details = detailsSelectorsState.value,
                                    episodes = episodeSelectorsState.value ?: EpisodeSelectors(),
                                    video = VideoExtractionConfig(mode = "webview"),
                                )
                                CustomAnimeSourceManager.getInstance(this@VisualSourceBuilderActivity).saveConfig(config)
                                showSaveDialogState.value = false
                                toast("Saved ${config.name} [JSON] to Browse -> Anime Sources")
                                finish()
                            },
                        ) {
                            Text("Save")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showSaveDialogState.value = false }) {
                            Text("Cancel")
                        }
                    },
                )
            }
        }
    }

    override fun onDestroy() {
        webViewRef?.apply {
            stopLoading()
            destroy()
        }
        webViewRef = null
        super.onDestroy()
    }

    private fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        return if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    private fun injectPickMode(enabled: Boolean, step: Int) {
        val wv = webViewRef ?: return
        val js = """
            (function() {
                if (window.__zyPickerClick) {
                    document.removeEventListener('click', window.__zyPickerClick, true);
                    window.__zyPickerClick = null;
                }
                if (!$enabled) return;

                function cleanClasses(el) {
                    if (!el || !el.classList) return [];
                    return Array.from(el.classList).filter(function(c) {
                        return c && !/^(active|selected|hover|focus|open|show|hidden|swiper-|slick-)/i.test(c) && /^[a-zA-Z0-9_-]+$/.test(c);
                    });
                }

                function buildSelector(el) {
                    if (!el) return '';
                    var tag = el.tagName.toLowerCase();
                    var cls = cleanClasses(el);
                    if (cls.length > 0) {
                        var s = tag + '.' + cls.slice(0, 2).join('.');
                        try { if (document.querySelectorAll(s).length >= 1) return s; } catch(e) {}
                    }
                    var p = el.parentElement;
                    if (p) {
                        var pCls = cleanClasses(p);
                        var pSel = p.tagName.toLowerCase() + (pCls.length ? '.' + pCls[0] : '');
                        var combined = pSel + ' > ' + tag;
                        try { if (document.querySelectorAll(combined).length >= 1) return combined; } catch(e) {}
                    }
                    return tag;
                }

                function findRepeatingAncestor(startEl, requireHref) {
                    var cur = startEl;
                    for (var depth = 0; depth < 7 && cur && cur !== document.body; depth++) {
                        var parent = cur.parentElement;
                        if (parent) {
                            var siblings = Array.from(parent.children).filter(function(c) {
                                return c.tagName === cur.tagName;
                            });
                            var hasLink = !requireHref || cur.tagName === 'A' || cur.querySelector('a[href]');
                            if (siblings.length >= 2 && hasLink) {
                                return cur;
                            }
                        }
                        cur = parent;
                    }
                    return startEl.closest('a[href]') || startEl;
                }

                window.__zyPickerClick = function(e) {
                    e.preventDefault();
                    e.stopPropagation();
                    var step = $step;
                    if (step === 1) {
                        var card = findRepeatingAncestor(e.target, true);
                        var itemSel = buildSelector(card);
                        var count = 0;
                        try { count = document.querySelectorAll(itemSel).length; } catch(err) {}
                        var linkEl = card.tagName === 'A' ? card : card.querySelector('a[href]');
                        var urlSel = card.tagName === 'A' ? '' : (linkEl ? buildSelector(linkEl).split(' > ').pop() : 'a');
                        if (urlSel === itemSel) urlSel = 'a';
                        var titleEl = card.querySelector('h1,h2,h3,h4,.title,.name,[class*=title],[class*=name]');
                        var titleSel = titleEl ? buildSelector(titleEl) : (card.tagName === 'A' ? '' : 'a');
                        var coverEl = card.querySelector('img');
                        var coverSel = coverEl ? 'img' : '';
                        var nextEl = document.querySelector('a[rel=next], a.next, .pagination a.next, a.nextpostslink');
                        var nextSel = nextEl ? buildSelector(nextEl) : '';
                        var searchUrl = '';
                        var sInput = document.querySelector('form input[type=search], form input[name=s], form input[name=q], form input[name=keyword]');
                        if (sInput && sInput.form) {
                            var action = sInput.form.getAttribute('action') || '/';
                            var pName = sInput.getAttribute('name') || 'q';
                            searchUrl = action + (action.indexOf('?') >= 0 ? '&' : '?') + pName + '={query}';
                        }
                        ZenYomiPicker.onElementPicked(JSON.stringify({
                            step: 1,
                            itemSelector: itemSel,
                            urlSelector: urlSel,
                            titleSelector: titleSel,
                            coverSelector: coverSel,
                            nextPageSelector: nextSel,
                            searchUrl: searchUrl,
                            sampleUrl: linkEl ? linkEl.href : '',
                            count: count
                        }));
                    } else {
                        var epEl = findRepeatingAncestor(e.target, true);
                        var epSel = buildSelector(epEl);
                        var epCount = 0;
                        try { epCount = document.querySelectorAll(epSel).length; } catch(err) {}
                        var epLink = epEl.tagName === 'A' ? epEl : epEl.querySelector('a[href]');
                        var epUrlSel = epEl.tagName === 'A' ? '' : 'a';
                        var h1 = document.querySelector('h1');
                        var detTitle = h1 ? buildSelector(h1) : '';
                        var detCoverEl = document.querySelector('.poster img, .thumb img, .cover img, img[class*=poster], img[class*=cover]');
                        var detCover = detCoverEl ? buildSelector(detCoverEl) : '';
                        var detDescEl = document.querySelector('.synopsis, .description, .desc, .summary, [class*=synopsis], [class*=desc]');
                        var detDesc = detDescEl ? buildSelector(detDescEl) : '';
                        ZenYomiPicker.onElementPicked(JSON.stringify({
                            step: 2,
                            itemSelector: epSel,
                            urlSelector: epUrlSel,
                            detailsTitle: detTitle,
                            detailsCover: detCover,
                            detailsDesc: detDesc,
                            count: epCount
                        }));
                    }
                };
                document.addEventListener('click', window.__zyPickerClick, true);
            })();
        """.trimIndent()
        wv.evaluateJavascript(js, null)
    }

    private inner class PickerJsBridge {
        @JavascriptInterface
        fun onElementPicked(jsonStr: String) {
            runOnUiThread {
                runCatching {
                    val obj = JSONObject(jsonStr)
                    val step = obj.optInt("step", 1)
                    pickModeState.value = false
                    injectPickMode(false, step)
                    if (step == 1) {
                        catalogSelectorsState.value = CatalogSelectors(
                            itemSelector = obj.optString("itemSelector"),
                            titleSelector = obj.optString("titleSelector"),
                            urlSelector = obj.optString("urlSelector"),
                            urlAttr = "href",
                            coverSelector = obj.optString("coverSelector"),
                            coverAttr = "src",
                            nextPageSelector = obj.optString("nextPageSelector"),
                        )
                        catalogCountState.intValue = obj.optInt("count", 0)
                        popularUrlState.value = currentUrlState.value
                        val detectedSearch = obj.optString("searchUrl")
                        if (detectedSearch.isNotBlank()) searchUrlState.value = detectedSearch
                        sampleAnimeUrlState.value = obj.optString("sampleUrl")
                        toast("Detected ${catalogCountState.intValue} anime cards! Tap Next to pick episodes.")
                    } else {
                        episodeSelectorsState.value = EpisodeSelectors(
                            itemSelector = obj.optString("itemSelector"),
                            urlSelector = obj.optString("urlSelector"),
                            urlAttr = "href",
                        )
                        detailsSelectorsState.value = DetailsSelectors(
                            titleSelector = obj.optString("detailsTitle"),
                            coverSelector = obj.optString("detailsCover"),
                            descriptionSelector = obj.optString("detailsDesc"),
                        )
                        episodeCountState.intValue = obj.optInt("count", 0)
                        toast("Detected ${episodeCountState.intValue} episodes! Tap Save to finish.")
                    }
                }
            }
        }
    }

    companion object {
        private const val EXTRA_INITIAL_URL = "extra_initial_url"

        fun newIntent(context: Context, initialUrl: String = ""): Intent {
            return Intent(context, VisualSourceBuilderActivity::class.java).apply {
                if (initialUrl.isNotBlank()) putExtra(EXTRA_INITIAL_URL, initialUrl)
            }
        }
    }
}
