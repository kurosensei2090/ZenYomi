package eu.kanade.tachiyomi.ui.webview

import android.net.Uri
import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream

object WebViewAdBlocker {

    private val AD_HOST_SUFFIXES = setOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "googletagmanager.com",
        "google-analytics.com",
        "adservice.google.com",
        "popads.net",
        "popcash.net",
        "exoclick.com",
        "exosrv.com",
        "juicyads.com",
        "propellerads.com",
        "propellerclick.com",
        "adsterra.com",
        "adsterratools.com",
        "highperformanceformat.com",
        "topcreativeformat.com",
        "hilltopads.net",
        "onclickalgo.com",
        "onclickmax.com",
        "adnxs.com",
        "criteo.com",
        "taboola.com",
        "outbrain.com",
        "mgid.com",
        "revcontent.com",
        "trafficjunky.net",
        "trafficfactory.biz",
        "adskeeper.co.uk",
        "adcash.com",
        "a-ads.com",
        "coinzilla.com",
        "bitmedia.io",
        "bidvertiser.com",
        "yllix.com",
        "revenuehits.com",
        "clickadu.com",
        "richpush.co",
        "pushnami.com",
        "onesignal.com",
        "scorecardresearch.com",
        "quantserve.com",
        "hotjar.com",
        "mixpanel.com",
        "amplitude.com",
        "mc.yandex.ru",
        "connect.facebook.net",
    )

    private val MEDIA_OR_CHALLENGE_EXTS = setOf(
        ".m3u8", ".mp4", ".mkv", ".webm", ".mpd", ".ts", ".srt", ".vtt", ".ass",
    )

    fun isAdOrTrackerUrl(url: String): Boolean {
        val lower = url.lowercase()
        val pathOnly = lower.substringBefore('?').substringBefore('#')
        if (MEDIA_OR_CHALLENGE_EXTS.any { pathOnly.endsWith(it) }) {
            return false
        }
        if (lower.contains("/cdn-cgi/challenge-platform")) {
            return false
        }

        val host = runCatching { Uri.parse(lower).host.orEmpty() }.getOrDefault("")
        if (host.isNotBlank()) {
            if (AD_HOST_SUFFIXES.any { suffix -> host == suffix || host.endsWith(".$suffix") }) {
                return true
            }
        }

        return lower.contains("/pagead/") ||
            lower.contains("/popunder") ||
            lower.contains("popads.") ||
            lower.contains("/adserver")
    }

    fun isBlockedNavigationUrl(url: String): Boolean {
        val lower = url.lowercase()
        if (lower.startsWith("intent://") ||
            lower.startsWith("market://") ||
            lower.startsWith("tel:") ||
            lower.startsWith("sms:") ||
            lower.startsWith("tg:") ||
            lower.startsWith("whatsapp:")
        ) {
            return true
        }
        return isAdOrTrackerUrl(url)
    }

    fun emptyResponse(): WebResourceResponse {
        return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
    }

    val POPUP_AND_AD_CLEANUP_JS: String = """
        (function() {
            try {
                window.open = function() { return null; };
                if (!document.getElementById('zenyomi-adblock-css')) {
                    var style = document.createElement('style');
                    style.id = 'zenyomi-adblock-css';
                    style.textContent = [
                        'iframe[src*="doubleclick"]',
                        'iframe[src*="googlesyndication"]',
                        'iframe[src*="adsterra"]',
                        'iframe[src*="exoclick"]',
                        'iframe[src*="popads"]',
                        'ins.adsbygoogle',
                        '.adsbygoogle',
                        '[id^="ads_"]',
                        '.ad-banner',
                        '.popup-ad'
                    ].join(',') + ' { display: none !important; visibility: hidden !important; pointer-events: none !important; }';
                    (document.head || document.documentElement).appendChild(style);
                }
            } catch (e) {}
        })();
    """.trimIndent()
}
