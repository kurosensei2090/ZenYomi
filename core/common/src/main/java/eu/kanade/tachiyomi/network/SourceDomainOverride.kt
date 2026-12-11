package eu.kanade.tachiyomi.network

import android.content.Context
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.concurrent.ConcurrentHashMap

object SourceDomainOverride {
    private const val PREFS_NAME = "zenyomi_source_domain_overrides"
    private const val KEY_SOURCE_PREFIX = "source_"
    private const val KEY_HOST_PREFIX = "host_"

    @Volatile
    private var loaded = false
    private val hostMap = ConcurrentHashMap<String, String>()

    private fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.all.forEach { (key, value) ->
                if (key.startsWith(KEY_HOST_PREFIX) && value is String && value.isNotBlank()) {
                    hostMap[key.removePrefix(KEY_HOST_PREFIX)] = value
                }
            }
            loaded = true
        }
    }

    fun normalizeBaseUrl(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isEmpty()) return ""
        return if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    fun extractHost(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val normalized = normalizeBaseUrl(url)
        return normalized.toHttpUrlOrNull()?.host?.lowercase()?.takeIf { it.isNotBlank() }
    }

    fun getOverrideUrl(context: Context, sourceId: Long): String? {
        if (sourceId == 0L) return null
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("$KEY_SOURCE_PREFIX$sourceId", null)
            ?.takeIf { it.isNotBlank() }
    }

    fun getEffectiveBaseUrl(context: Context, sourceId: Long, defaultBaseUrl: String): String {
        return getOverrideUrl(context, sourceId) ?: defaultBaseUrl
    }

    fun setOverrideUrl(
        context: Context,
        sourceId: Long,
        defaultBaseUrl: String,
        newBaseUrl: String,
    ) {
        ensureLoaded(context)
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        val oldHost = extractHost(defaultBaseUrl)
        val previousOverrideHost = extractHost(getOverrideUrl(context, sourceId))
        val normalizedNew = normalizeBaseUrl(newBaseUrl)

        if (normalizedNew.isBlank() || normalizedNew.equals(normalizeBaseUrl(defaultBaseUrl), ignoreCase = true)) {
            editor.remove("$KEY_SOURCE_PREFIX$sourceId")
            if (oldHost != null) {
                editor.remove("$KEY_HOST_PREFIX$oldHost")
                hostMap.remove(oldHost)
            }
            if (previousOverrideHost != null) {
                editor.remove("$KEY_HOST_PREFIX$previousOverrideHost")
                hostMap.remove(previousOverrideHost)
            }
        } else {
            editor.putString("$KEY_SOURCE_PREFIX$sourceId", normalizedNew)
            if (oldHost != null) {
                editor.putString("$KEY_HOST_PREFIX$oldHost", normalizedNew)
                hostMap[oldHost] = normalizedNew
            }
            if (previousOverrideHost != null && previousOverrideHost != oldHost) {
                editor.putString("$KEY_HOST_PREFIX$previousOverrideHost", normalizedNew)
                hostMap[previousOverrideHost] = normalizedNew
            }
        }
        editor.apply()
    }

    fun findOverrideForHost(context: Context, host: String): String? {
        ensureLoaded(context)
        return hostMap[host.lowercase()]
    }

    fun rewriteUrl(context: Context, url: String): String {
        val parsed = url.toHttpUrlOrNull() ?: return url
        val overrideBase = findOverrideForHost(context, parsed.host) ?: return url
        val overrideParsed = overrideBase.toHttpUrlOrNull() ?: return url
        return parsed.newBuilder()
            .scheme(overrideParsed.scheme)
            .host(overrideParsed.host)
            .port(overrideParsed.port)
            .build()
            .toString()
    }
}
