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
        "exdynsrv.com",
        "realsrv.com",
        "tsyndicate.com",
        "magsrv.com",
        "juicyads.com",
        "propellerads.com",
        "propellerclick.com",
        "propu.sh",
        "monetag.com",
        "alwingulla.com",
        "adsterra.com",
        "adsterratools.com",
        "highperformanceformat.com",
        "topcreativeformat.com",
        "hilltopads.net",
        "onclickalgo.com",
        "onclickmax.com",
        "admaven.com",
        "adspyglass.com",
        "bidgear.com",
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
        "yandex.ru",
        "connect.facebook.net",
        "histats.com",
        "amung.us",
        "dtscout.com",
        "aclib.net",
        "adsco.re",
        "pubads.g.doubleclick.net",
        "imrworldwide.com",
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
            if (host.startsWith("ads.") || host.startsWith("ad.") || host.startsWith("pop.")) {
                return true
            }
        }

        return lower.contains("/pagead/") ||
            lower.contains("/popunder") ||
            lower.contains("popads.") ||
            lower.contains("/adserver") ||
            lower.contains("/vast") ||
            lower.contains("/vpaid") ||
            lower.contains("/aclib") ||
            lower.contains("/ads/")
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

    fun isAuthOrDriveHost(url: String): Boolean {
        val host = runCatching { Uri.parse(url).host?.lowercase().orEmpty() }.getOrDefault("")
        if (host.isBlank()) return false
        return host == "accounts.google.com" ||
            host == "drive.google.com" ||
            host == "drive.usercontent.google.com" ||
            host == "docs.google.com" ||
            host.endsWith(".googlevideo.com") ||
            host == "gstatic.com" ||
            host.endsWith(".gstatic.com")
    }

    fun cleanUserAgentForBrowser(ua: String): String {
        if (ua.isBlank()) return ua
        return ua
            .replace("; wv)", ")")
            .replace("Version/4.0 ", "")
    }

    fun isSameSiteHost(urlA: String, urlB: String): Boolean {
        val hostA = runCatching { Uri.parse(urlA.lowercase()).host.orEmpty() }.getOrDefault("").removePrefix("www.")
        val hostB = runCatching { Uri.parse(urlB.lowercase()).host.orEmpty() }.getOrDefault("").removePrefix("www.")
        if (hostA.isBlank() || hostB.isBlank()) return false
        return hostA == hostB || hostA.endsWith(".$hostB") || hostB.endsWith(".$hostA")
    }

    fun emptyResponse(): WebResourceResponse {
        return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
    }

    fun emptyResponseFor(url: String): WebResourceResponse {
        val clean = url.lowercase().substringBefore('?').substringBefore('#')
        return if (clean.endsWith(".js")) {
            WebResourceResponse(
                "application/javascript",
                "utf-8",
                ByteArrayInputStream("/* ok */".toByteArray(Charsets.UTF_8)),
            )
        } else {
            emptyResponse()
        }
    }

    val POPUP_AND_AD_CLEANUP_JS: String = """
        (function() {
            try {
                window.open = function() { return null; };
                window.canRunAds = true;
                window.adblock = false;
                window.isAdBlockActive = false;
                if (!document.getElementById('zenyomi-adblock-css')) {
                    var style = document.createElement('style');
                    style.id = 'zenyomi-adblock-css';
                    style.textContent = [
                        'iframe[src*="doubleclick"]',
                        'iframe[src*="googlesyndication"]',
                        'iframe[src*="adsterra"]',
                        'iframe[src*="exoclick"]',
                        'iframe[src*="popads"]',
                        'iframe[src*="adserver"]',
                        'iframe[src*="admaven"]',
                        '[id*="popunder"]',
                        '.popup-ad'
                    ].join(',') + ' { display: none !important; visibility: hidden !important; pointer-events: none !important; }';
                    (document.head || document.documentElement).appendChild(style);
                }
                function cleanDom() {
                    try {
                        var blankLinks = document.querySelectorAll('a[target="_blank"]');
                        for (var i = 0; i < blankLinks.length; i++) {
                            blankLinks[i].removeAttribute('target');
                        }
                        var w = window.innerWidth || 0;
                        var h = window.innerHeight || 0;
                        if (w > 0 && h > 0) {
                            var els = document.querySelectorAll('div, span, a, ins');
                            for (var j = 0; j < els.length; j++) {
                                var el = els[j];
                                if (el.querySelector && el.querySelector('video, iframe')) continue;
                                var st = window.getComputedStyle(el);
                                if (!st) continue;
                                if ((st.position === 'fixed' || st.position === 'absolute') && parseInt(st.zIndex || '0', 10) >= 999) {
                                    var rect = el.getBoundingClientRect();
                                    if (rect.width >= w * 0.7 && rect.height >= h * 0.7 && (el.innerText || '').trim().length < 20) {
                                        el.style.setProperty('display', 'none', 'important');
                                        el.style.setProperty('pointer-events', 'none', 'important');
                                    }
                                }
                            }
                        }
                    } catch (e) {}
                }
                cleanDom();
                if (!window.__zenyomiAdObserver && document.body) {
                    window.__zenyomiAdObserver = new MutationObserver(function() { cleanDom(); });
                    window.__zenyomiAdObserver.observe(document.body, { childList: true, subtree: true });
                }
            } catch (e) {}
        })();
    """.trimIndent()
}
