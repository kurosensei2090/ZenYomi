package eu.kanade.tachiyomi.ui.player.utils

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.FFmpegKitConfig
import com.arthenica.ffmpegkit.ReturnCode
import eu.kanade.tachiyomi.ui.player.settings.SubtitlePreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import okhttp3.Headers
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.File
import java.net.URLEncoder
import java.nio.charset.Charset
import java.security.MessageDigest

data class TranslationLanguage(
    val code: String,
    val displayName: String,
)

object SubtitleTranslator {

    val SUPPORTED_LANGUAGES: List<TranslationLanguage> = listOf(
        TranslationLanguage("ar", "Arabic (العربية)"),
        TranslationLanguage("en", "English"),
        TranslationLanguage("es", "Spanish (Español)"),
        TranslationLanguage("fr", "French (Français)"),
        TranslationLanguage("de", "German (Deutsch)"),
        TranslationLanguage("id", "Indonesian (Bahasa Indonesia)"),
        TranslationLanguage("it", "Italian (Italiano)"),
        TranslationLanguage("ja", "Japanese (日本語)"),
        TranslationLanguage("ko", "Korean (한국어)"),
        TranslationLanguage("ms", "Malay (Bahasa Melayu)"),
        TranslationLanguage("pt", "Portuguese (Português)"),
        TranslationLanguage("ru", "Russian (Русский)"),
        TranslationLanguage("tr", "Turkish (Türkçe)"),
        TranslationLanguage("vi", "Vietnamese (Tiếng Việt)"),
        TranslationLanguage("zh-CN", "Chinese Simplified (简体中文)"),
        TranslationLanguage("zh-TW", "Chinese Traditional (繁體中文)"),
        TranslationLanguage("hi", "Hindi (हिन्दी)"),
        TranslationLanguage("bn", "Bengali (বাংলা)"),
        TranslationLanguage("fa", "Persian (فارسی)"),
        TranslationLanguage("ur", "Urdu (اردو)"),
        TranslationLanguage("pl", "Polish (Polski)"),
        TranslationLanguage("nl", "Dutch (Nederlands)"),
        TranslationLanguage("th", "Thai (ไทย)"),
        TranslationLanguage("uk", "Ukrainian (Українська)"),
        TranslationLanguage("sv", "Swedish (Svenska)"),
    )

    private const val NEWLINE_TOKEN = " ⏎ "

    enum class SubtitleFormat(val ext: String) {
        SRT("srt"),
        VTT("vtt"),
        ASS("ass"),
    }

    data class TranslatedSubtitleResult(
        val file: File,
        val displayName: String,
        val format: SubtitleFormat,
        val exportedLocation: String? = null,
    )

    fun decodeSubtitleToUtf8(rawBytes: ByteArray): ByteArray {
        if (rawBytes.isEmpty()) return rawBytes
        if (rawBytes.size >= 3 && rawBytes[0] == 0xEF.toByte() && rawBytes[1] == 0xBB.toByte() && rawBytes[2] == 0xBF.toByte()) {
            return rawBytes.copyOfRange(3, rawBytes.size)
        }
        if (rawBytes.size >= 2 && rawBytes[0] == 0xFF.toByte() && rawBytes[1] == 0xFE.toByte()) {
            return String(rawBytes, 2, rawBytes.size - 2, Charsets.UTF_16LE).toByteArray(Charsets.UTF_8)
        }
        if (rawBytes.size >= 2 && rawBytes[0] == 0xFE.toByte() && rawBytes[1] == 0xFF.toByte()) {
            return String(rawBytes, 2, rawBytes.size - 2, Charsets.UTF_16BE).toByteArray(Charsets.UTF_8)
        }
        return try {
            val decoder = Charsets.UTF_8.newDecoder()
                .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
            decoder.decode(java.nio.ByteBuffer.wrap(rawBytes))
            rawBytes
        } catch (_: Exception) {
            val fallbackCharset = try {
                Charset.forName("windows-1256")
            } catch (_: Exception) {
                Charsets.ISO_8859_1
            }
            String(rawBytes, fallbackCharset).toByteArray(Charsets.UTF_8)
        }
    }

    fun detectFormat(nameOrUrl: String, text: String): SubtitleFormat {
        val lower = nameOrUrl.substringBefore('?').lowercase()
        return when {
            lower.endsWith(".vtt") -> SubtitleFormat.VTT
            lower.endsWith(".ass") || lower.endsWith(".ssa") -> SubtitleFormat.ASS
            lower.endsWith(".srt") -> SubtitleFormat.SRT
            text.trimStart().startsWith("WEBVTT", ignoreCase = true) -> SubtitleFormat.VTT
            text.contains("[Script Info]", ignoreCase = true) ||
                text.contains("[V4+ Styles]", ignoreCase = true) ||
                text.contains("[V4 Styles]", ignoreCase = true) ||
                text.contains("[Events]", ignoreCase = true) ||
                text.contains("\nDialogue:", ignoreCase = true) ||
                text.trimStart().startsWith("Dialogue:", ignoreCase = true) -> SubtitleFormat.ASS
            else -> SubtitleFormat.SRT
        }
    }

    suspend fun translateFromUri(
        context: Context,
        client: OkHttpClient,
        uri: Uri,
        targetLang: String,
        episodeId: Long? = null,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): TranslatedSubtitleResult = withContext(Dispatchers.IO) {
        var displayName = "Subtitle"
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx != -1 && cursor.moveToFirst()) {
                val n = cursor.getString(idx)
                if (!n.isNullOrBlank()) displayName = n
            }
        }
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Unable to read subtitle file")
        translateBytes(context, client, rawBytes, displayName, targetLang, episodeId, onProgress)
    }

    private fun fetchRawBytes(
        context: Context,
        client: OkHttpClient,
        url: String,
        headers: Headers? = null,
        sourceHeaders: Headers? = null,
        defaultUserAgent: String? = null,
    ): ByteArray {
        return if (url.startsWith("file://") || url.startsWith("content://") || url.startsWith("/")) {
            if (url.startsWith("/")) {
                File(url).takeIf { it.exists() }?.readBytes()
                    ?: throw IllegalStateException("Unable to read subtitle file")
            } else {
                val uri = Uri.parse(url)
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: File(uri.path ?: "").takeIf { it.exists() }?.readBytes()
                    ?: throw IllegalStateException("Unable to read subtitle file")
            }
        } else {
            val bytes = executeHttpBytes(client, url, headers, sourceHeaders, defaultUserAgent)
            resolveHlsSubtitleIfNeeded(client, url, bytes, headers, sourceHeaders, defaultUserAgent)
        }
    }

    private fun executeHttpBytes(
        client: OkHttpClient,
        url: String,
        headers: Headers? = null,
        sourceHeaders: Headers? = null,
        defaultUserAgent: String? = null,
    ): ByteArray {
        val requestBuilder = Request.Builder().url(url)
        sourceHeaders?.forEach { (k, v) -> requestBuilder.header(k, v) }
        headers?.forEach { (k, v) -> requestBuilder.header(k, v) }
        val hasUa = headers?.get("User-Agent") != null || sourceHeaders?.get("User-Agent") != null
        if (!hasUa && !defaultUserAgent.isNullOrBlank()) {
            requestBuilder.header("User-Agent", defaultUserAgent)
        }
        return client.newCall(requestBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Failed to download subtitle (HTTP ${response.code})")
            }
            response.body.bytes()
        }
    }

    private fun resolveHlsSubtitleIfNeeded(
        client: OkHttpClient,
        playlistUrl: String,
        rawBytes: ByteArray,
        headers: Headers?,
        sourceHeaders: Headers?,
        defaultUserAgent: String?,
        depth: Int = 0,
    ): ByteArray {
        if (depth > 3 || rawBytes.isEmpty()) return rawBytes
        val text = decodeSubtitleToUtf8(rawBytes).toString(Charsets.UTF_8)
        val trimmedStart = text.trimStart('\uFEFF', ' ', '\t', '\r', '\n')
        if (!trimmedStart.startsWith("#EXTM3U")) return rawBytes

        val baseHttpUrl = playlistUrl.toHttpUrlOrNull()
        val lines = text.lines().map { it.trim() }

        // Handle master playlist pointing to a subtitle media playlist or variant stream
        val mediaSubLine = lines.firstOrNull {
            it.startsWith("#EXT-X-MEDIA:") && it.contains("TYPE=SUBTITLES", ignoreCase = true) && it.contains("URI=")
        }
        if (mediaSubLine != null) {
            val uriMatch = Regex("""URI="([^"]+)"""").find(mediaSubLine)?.groupValues?.getOrNull(1)
            val resolved = uriMatch?.let { baseHttpUrl?.resolve(it)?.toString() ?: it }
            if (!resolved.isNullOrBlank()) {
                val subBytes = executeHttpBytes(client, resolved, headers, sourceHeaders, defaultUserAgent)
                return resolveHlsSubtitleIfNeeded(client, resolved, subBytes, headers, sourceHeaders, defaultUserAgent, depth + 1)
            }
        }

        val segmentUrls = lines.filter { line ->
            line.isNotEmpty() && !line.startsWith("#")
        }.mapNotNull { line ->
            baseHttpUrl?.resolve(line)?.toString() ?: line
        }
        if (segmentUrls.isEmpty()) return rawBytes

        // If the first non-comment entry is itself another .m3u8 playlist, recurse into it
        if (segmentUrls.size == 1 && segmentUrls.first().contains(".m3u8", ignoreCase = true)) {
            val nestedUrl = segmentUrls.first()
            val nestedBytes = executeHttpBytes(client, nestedUrl, headers, sourceHeaders, defaultUserAgent)
            return resolveHlsSubtitleIfNeeded(client, nestedUrl, nestedBytes, headers, sourceHeaders, defaultUserAgent, depth + 1)
        }

        // Fetch and merge all WebVTT / subtitle segments into a single complete VTT file
        val merged = StringBuilder("WEBVTT\n\n")
        var appendedAny = false
        for (segUrl in segmentUrls) {
            val segBytes = runCatching {
                executeHttpBytes(client, segUrl, headers, sourceHeaders, defaultUserAgent)
            }.getOrNull() ?: continue
            if (segBytes.isEmpty()) continue
            val segText = decodeSubtitleToUtf8(segBytes).toString(Charsets.UTF_8)
                .replace("\r\n", "\n")
                .replace("\r", "\n")
                .trimStart('\uFEFF')
            val bodyLines = segText.lines()
                .dropWhile { line ->
                    val t = line.trim()
                    t.isEmpty() || t.startsWith("WEBVTT") || t.startsWith("X-TIMESTAMP-MAP") || t.startsWith("Kind:") || t.startsWith("Language:")
                }
            val cleanedBody = bodyLines.joinToString("\n").trim()
            if (cleanedBody.isNotEmpty()) {
                merged.append(cleanedBody).append("\n\n")
                appendedAny = true
            }
        }
        return if (appendedAny) merged.toString().toByteArray(Charsets.UTF_8) else rawBytes
    }

    suspend fun downloadOriginalSubtitleToDownloads(
        context: Context,
        client: OkHttpClient,
        url: String,
        label: String,
        headers: Headers? = null,
        sourceHeaders: Headers? = null,
        defaultUserAgent: String? = null,
    ): String = withContext(Dispatchers.IO) {
        val rawBytes = fetchRawBytes(context, client, url, headers, sourceHeaders, defaultUserAgent)
        if (rawBytes.isEmpty()) throw IllegalStateException("Empty subtitle file")
        val nameHint = label.ifBlank { url.substringAfterLast('/').substringBefore('?').ifBlank { "Subtitle" } }
        val utf8Bytes = decodeSubtitleToUtf8(rawBytes)
        val preview = utf8Bytes.decodeToString(0, utf8Bytes.size.coerceAtMost(16384))
        val format = detectFormat(url.ifBlank { nameHint }, preview)
        val tmpFile = File.createTempFile("sub_dl_", ".${format.ext}", context.cacheDir)
        try {
            tmpFile.writeBytes(rawBytes)
            val displayTitle = "${nameHint.substringBeforeLast('.')}_${System.currentTimeMillis() % 100000}"
            exportToDownloads(context, tmpFile, displayTitle, format.ext)
                ?: throw IllegalStateException("Unable to save subtitle to Downloads")
        } finally {
            tmpFile.delete()
        }
    }

    suspend fun extractEmbeddedSubtitleToDownloads(
        context: Context,
        videoUrl: String,
        embeddedSubIndex: Int,
        label: String,
        codecHint: String? = null,
        headers: Headers? = null,
        sourceHeaders: Headers? = null,
        defaultUserAgent: String? = null,
    ): String = withContext(Dispatchers.IO) {
        if (videoUrl.isBlank()) throw IllegalStateException("No video source available")
        if (embeddedSubIndex < 0) throw IllegalStateException("Invalid embedded subtitle index")

        val codecLower = codecHint?.lowercase().orEmpty()
        if (
            codecLower.contains("pgs") ||
            codecLower.contains("dvd_sub") ||
            codecLower.contains("dvb_sub") ||
            codecLower.contains("vobsub") ||
            codecLower.contains("xsub")
        ) {
            throw IllegalStateException("Image-based subtitles ($codecHint) cannot be saved as text")
        }

        val inputPath = when {
            videoUrl.startsWith("content://") ->
                FFmpegKitConfig.getSafParameterForRead(context, Uri.parse(videoUrl))
            videoUrl.startsWith("file://") ->
                Uri.parse(videoUrl).path ?: videoUrl
            else -> videoUrl
        }

        val mergedHeaders = linkedMapOf<String, String>()
        sourceHeaders?.forEach { (k, v) -> mergedHeaders[k] = v }
        headers?.forEach { (k, v) -> mergedHeaders[k] = v }
        val uaKey = mergedHeaders.keys.firstOrNull { it.equals("User-Agent", ignoreCase = true) }
        val userAgent = (if (uaKey != null) mergedHeaders.remove(uaKey) else null)
            ?: defaultUserAgent.orEmpty()
        val headersString = mergedHeaders.entries.joinToString("") { (k, v) -> "$k: $v\r\n" }

        val (primaryExt, primaryCodec) = when {
            codecLower.contains("ass") || codecLower.contains("ssa") || codecLower.contains("substation") -> "ass" to "copy"
            codecLower.contains("webvtt") || codecLower.contains("vtt") -> "vtt" to "copy"
            codecLower.contains("subrip") || codecLower.contains("srt") -> "srt" to "copy"
            else -> "srt" to "srt"
        }

        var activeExt = primaryExt
        val primaryFile = File.createTempFile("sub_ext_", ".$activeExt", context.cacheDir)
        var activeFile = primaryFile
        var assFallbackFile: File? = null
        var fallbackFile: File? = null
        try {
            var returnCode = runFfmpegSubtitleExtract(
                inputPath = inputPath,
                embeddedSubIndex = embeddedSubIndex,
                codec = primaryCodec,
                outFile = activeFile,
                userAgent = userAgent,
                headersString = headersString,
            )
            if ((!ReturnCode.isSuccess(returnCode) || !hasValidSubtitleCues(activeFile)) && primaryExt == "ass" && primaryCodec == "copy") {
                assFallbackFile = File.createTempFile("sub_ext_ass_", ".ass", context.cacheDir)
                activeFile = assFallbackFile
                returnCode = runFfmpegSubtitleExtract(
                    inputPath = inputPath,
                    embeddedSubIndex = embeddedSubIndex,
                    codec = "ass",
                    outFile = activeFile,
                    userAgent = userAgent,
                    headersString = headersString,
                )
            }
            if ((!ReturnCode.isSuccess(returnCode) || !hasValidSubtitleCues(activeFile)) && primaryCodec == "copy") {
                activeExt = "srt"
                fallbackFile = File.createTempFile("sub_ext_fb_", ".srt", context.cacheDir)
                activeFile = fallbackFile
                returnCode = runFfmpegSubtitleExtract(
                    inputPath = inputPath,
                    embeddedSubIndex = embeddedSubIndex,
                    codec = "srt",
                    outFile = activeFile,
                    userAgent = userAgent,
                    headersString = headersString,
                )
            }
            if (!ReturnCode.isSuccess(returnCode) || !activeFile.exists() || activeFile.length() == 0L) {
                throw IllegalStateException("Failed to extract subtitle track")
            }
            val nameHint = label.ifBlank { "Subtitle" }
            val displayTitle = "${nameHint.substringBeforeLast('.')}_${System.currentTimeMillis() % 100000}"
            exportToDownloads(context, activeFile, displayTitle, activeExt)
                ?: throw IllegalStateException("Unable to save subtitle to Downloads")
        } finally {
            primaryFile.delete()
            assFallbackFile?.delete()
            fallbackFile?.delete()
        }
    }

    private fun hasValidSubtitleCues(file: File): Boolean {
        if (!file.exists() || file.length() < 16L) return false
        return runCatching {
            val text = file.readText()
            text.contains("-->") || text.contains("Dialogue:", ignoreCase = true)
        }.getOrDefault(false)
    }

    private suspend fun runFfmpegSubtitleExtract(
        inputPath: String,
        embeddedSubIndex: Int,
        codec: String,
        outFile: File,
        userAgent: String,
        headersString: String,
    ): ReturnCode? = suspendCancellableCoroutine { continuation ->
        val isHttp = inputPath.startsWith("http://") || inputPath.startsWith("https://")
        val args = buildList {
            add("-y")
            add("-protocol_whitelist")
            add("file,http,https,tcp,tls,crypto,data")
            if (isHttp) {
                add("-rw_timeout")
                add("30000000")
                add("-reconnect")
                add("1")
                add("-reconnect_streamed")
                add("1")
                add("-reconnect_delay_max")
                add("5")
                add("-fflags")
                add("+discardcorrupt+genpts")
                if (userAgent.isNotBlank()) {
                    add("-user_agent")
                    add(userAgent)
                }
                if (headersString.isNotBlank()) {
                    add("-headers")
                    add(headersString)
                }
            }
            add("-i")
            add(inputPath)
            add("-vn")
            add("-an")
            add("-dn")
            add("-map")
            add("0:s:$embeddedSubIndex")
            add("-c:s")
            add(codec)
            add(outFile.absolutePath)
        }.toTypedArray()

        val session = FFmpegKit.executeWithArgumentsAsync(args) { completed ->
            if (continuation.isActive) {
                continuation.resume(completed.returnCode)
            }
        }
        continuation.invokeOnCancellation {
            session.cancel()
        }
    }

    suspend fun translateFromUrl(
        context: Context,
        client: OkHttpClient,
        url: String,
        label: String,
        targetLang: String,
        headers: Headers? = null,
        sourceHeaders: Headers? = null,
        defaultUserAgent: String? = null,
        episodeId: Long? = null,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): TranslatedSubtitleResult = withContext(Dispatchers.IO) {
        val rawBytes = fetchRawBytes(context, client, url, headers, sourceHeaders, defaultUserAgent)
        val nameHint = label.ifBlank { url.substringAfterLast('/').substringBefore('?').ifBlank { "Subtitle" } }
        translateBytes(context, client, rawBytes, nameHint, targetLang, episodeId, onProgress)
    }

    fun getSavedTranslatedForEpisode(context: Context, episodeId: Long): List<File> {
        if (episodeId <= 0L) return emptyList()
        val epDir = File(context.filesDir, "translated_subtitles/ep_$episodeId")
        if (!epDir.exists() || !epDir.isDirectory) return emptyList()
        return epDir.listFiles()
            ?.filter { it.isFile && it.length() > 0L }
            ?.sortedBy { it.lastModified() }
            .orEmpty()
    }

    fun clearSavedTranslationsForEpisode(context: Context, episodeId: Long): Int {
        if (episodeId <= 0L) return 0
        val epDir = File(context.filesDir, "translated_subtitles/ep_$episodeId")
        if (!epDir.exists()) return 0
        var count = 0
        epDir.listFiles()?.forEach { f ->
            if (f.isFile && f.delete()) count++
        }
        epDir.delete()
        return count
    }

    fun getSavedTranslationsStats(context: Context): Pair<Int, Long> {
        val rootDir = File(context.filesDir, "translated_subtitles")
        if (!rootDir.exists()) return 0 to 0L
        var count = 0
        var bytes = 0L
        rootDir.walkTopDown().forEach { f ->
            if (f.isFile) {
                count++
                bytes += f.length()
            }
        }
        return count to bytes
    }

    fun clearAllSavedTranslations(context: Context): Int {
        var count = 0
        listOf(
            File(context.filesDir, "translated_subtitles"),
            File(context.cacheDir, "subtitles"),
        ).forEach { dir ->
            if (dir.exists()) {
                dir.walkBottomUp().forEach { f ->
                    if (f.isFile && f.delete()) count++
                    else if (f.isDirectory && f != dir) f.delete()
                }
            }
        }
        return count
    }

    private fun saveForEpisode(context: Context, episodeId: Long?, sourceFile: File, displayTitle: String, ext: String): File {
        if (episodeId == null || episodeId <= 0L) return sourceFile
        val epDir = File(context.filesDir, "translated_subtitles/ep_$episodeId").apply { mkdirs() }
        val safeTitle = displayTitle.replace(Regex("[^a-zA-Z0-9._\\-\\[\\] ]"), "_").take(80).trim()
        val epFile = File(epDir, "$safeTitle.$ext")
        sourceFile.copyTo(epFile, overwrite = true)
        return epFile
    }

    private fun exportToDownloads(context: Context, sourceFile: File, displayTitle: String, ext: String): String? {
        return try {
            val safeTitle = displayTitle.replace(Regex("[\\\\/:*?\"<>|\\x00-\\x1F]"), "_").take(80).trim()
            val fileName = "$safeTitle.$ext"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val relativePath = Environment.DIRECTORY_DOWNLOADS + "/ZenYomi/Subtitles"
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/octet-stream")
                    put(MediaStore.Downloads.RELATIVE_PATH, relativePath)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
                resolver.openOutputStream(itemUri)?.use { out ->
                    sourceFile.inputStream().use { input -> input.copyTo(out) }
                    out.flush()
                }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(itemUri, values, null, null)
                "Downloads/ZenYomi/Subtitles/$fileName"
            } else {
                @Suppress("DEPRECATION")
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "ZenYomi/Subtitles",
                ).apply { mkdirs() }
                val dest = File(dir, fileName)
                sourceFile.copyTo(dest, overwrite = true)
                "Downloads/ZenYomi/Subtitles/$fileName"
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun translateLinesBatch(
        client: OkHttpClient,
        texts: List<String>,
        targetLang: String,
    ): List<String> = withContext(Dispatchers.IO) {
        if (texts.isEmpty()) return@withContext emptyList()
        translateBatchStrings(client, texts, targetLang) { _, _ -> }
    }

    private suspend fun translateBytes(
        context: Context,
        client: OkHttpClient,
        rawBytes: ByteArray,
        sourceName: String,
        targetLang: String,
        episodeId: Long?,
        onProgress: (done: Int, total: Int) -> Unit,
    ): TranslatedSubtitleResult {
        val utf8Text = String(decodeSubtitleToUtf8(rawBytes), Charsets.UTF_8)
        val format = detectFormat(sourceName, utf8Text)

        val subCacheDir = File(context.filesDir, "translated_subtitles/cache").apply { mkdirs() }
        val hash = sha256Short(rawBytes)
        val prefs = Injekt.get<SubtitlePreferences>()
        val providerTag = prefs.subtitleTranslationProvider().get().takeIf {
            it != "google" && prefs.subtitleTranslationApiKey().get().isNotBlank()
        } ?: "google"
        val safeBase = sourceName.substringBeforeLast('.').replace(Regex("[^a-zA-Z0-9._-]"), "_").take(40)
        val cachedFile = File(subCacheDir, "v2_${providerTag}_${hash}_${targetLang}_${safeBase}.${format.ext}")
        val displayTitle = "${sourceName.substringBeforeLast('.')} [$targetLang]"

        if (!cachedFile.exists() || cachedFile.length() == 0L) {
            val translatedText = when (format) {
                SubtitleFormat.SRT -> translateSrtOrVtt(client, utf8Text, isVtt = false, targetLang, onProgress)
                SubtitleFormat.VTT -> translateSrtOrVtt(client, utf8Text, isVtt = true, targetLang, onProgress)
                SubtitleFormat.ASS -> translateAss(client, utf8Text, targetLang, onProgress)
            }
            cachedFile.writeText(translatedText, Charsets.UTF_8)
        } else {
            onProgress(1, 1)
        }

        val episodeFile = saveForEpisode(context, episodeId, cachedFile, displayTitle, format.ext)
        val exportedLocation = exportToDownloads(context, episodeFile, displayTitle, format.ext)
        return TranslatedSubtitleResult(episodeFile, displayTitle, format, exportedLocation)
    }

    private suspend fun translateSrtOrVtt(
        client: OkHttpClient,
        content: String,
        isVtt: Boolean,
        targetLang: String,
        onProgress: (done: Int, total: Int) -> Unit,
    ): String {
        val normalized = content.replace("\r\n", "\n").replace("\r", "\n")
        val lines = normalized.split("\n")

        data class CueSpan(val startLine: Int, val endLineExclusive: Int, val text: String)

        val spans = mutableListOf<CueSpan>()
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            if (line.contains("-->")) {
                var j = i + 1
                while (j < lines.size && lines[j].isNotBlank()) {
                    j++
                }
                if (j > i + 1) {
                    val cueText = lines.subList(i + 1, j).joinToString("\n").trim()
                    if (cueText.isNotEmpty() && !(isVtt && (cueText.startsWith("NOTE") || cueText.startsWith("STYLE")))) {
                        spans.add(CueSpan(i + 1, j, cueText))
                    }
                }
                i = j + 1
            } else {
                i++
            }
        }

        if (spans.isEmpty()) return normalized

        val htmlTagRegex = Regex(
            """</?(?:i|b|u|font[^>]*|span[^>]*|c(?:\.[^>]*)?|v(?:\s+[^>]*)?|lang(?:\s+[^>]*)?|ruby|rt)>""",
            RegexOption.IGNORE_CASE,
        )
        val assOverrideRegex = Regex("""\{\\[^}]*\}""")
        val assAlignRegex = Regex("""^(\{\\an\d\})""")
        val wasItalic = spans.map {
            val trimmed = it.text.trim()
            trimmed.startsWith("<i>", ignoreCase = true) && trimmed.endsWith("</i>", ignoreCase = true)
        }
        val leadingAligns = spans.map { span ->
            assAlignRegex.find(span.text.trimStart())?.groupValues?.getOrNull(1).orEmpty()
        }
        val cleanInputs = spans.map { span ->
            span.text
                .replace(htmlTagRegex, "")
                .replace(assOverrideRegex, "")
                .replace(Regex("""\s*\n\s*"""), " ")
                .trim()
        }

        val translatedList = translateBatchStrings(
            client = client,
            items = cleanInputs,
            targetLang = targetLang,
            onProgress = onProgress,
        )

        val out = StringBuilder(normalized.length + 1024)
        var lineCursor = 0
        for ((idx, span) in spans.withIndex()) {
            while (lineCursor < span.startLine) {
                out.append(lines[lineCursor]).append('\n')
                lineCursor++
            }
            val translated = formatTranslatedCue(translatedList[idx].trim(), targetLang)
            val aligned = leadingAligns[idx] + translated
            val formatted = if (wasItalic[idx]) "<i>$aligned</i>" else aligned
            out.append(formatted).append('\n')
            lineCursor = span.endLineExclusive
        }
        while (lineCursor < lines.size) {
            out.append(lines[lineCursor])
            if (lineCursor < lines.lastIndex) out.append('\n')
            lineCursor++
        }
        return out.toString()
    }

    private suspend fun translateAss(
        client: OkHttpClient,
        content: String,
        targetLang: String,
        onProgress: (done: Int, total: Int) -> Unit,
    ): String {
        val normalized = content.replace("\r\n", "\n").replace("\r", "\n")
        val lines = normalized.split("\n").toMutableList()
        val tagRegex = Regex("""(\{[^}]*\})""")

        data class AssSegment(
            val lineIndex: Int,
            val prefix: String,
            val tokens: List<String>, // alternating/mixed tags and text
            val textIndices: List<Int>,
        )

        val segments = mutableListOf<AssSegment>()
        val allTextPieces = mutableListOf<String>()

        val drawingTagRegex = Regex("""\\p[1-9]\d*""")

        for ((lineIdx, line) in lines.withIndex()) {
            if (!line.startsWith("Dialogue:", ignoreCase = true)) continue
            val parts = line.split(",", limit = 10)
            if (parts.size < 10) continue

            val prefix = parts.subList(0, 9).joinToString(",") + ","
            val rawText = parts[9]
            // Never alter ASS vector drawing commands (e.g. {\p1}m 0 0 l 100 0...{\p0})
            if (drawingTagRegex.containsMatchIn(rawText)) continue
            val tokens = mutableListOf<String>()
            val textIndices = mutableListOf<Int>()

            var lastEnd = 0
            for (match in tagRegex.findAll(rawText)) {
                if (match.range.first > lastEnd) {
                    val plain = rawText.substring(lastEnd, match.range.first)
                    if (plain.isNotBlank()) {
                        textIndices.add(tokens.size)
                        allTextPieces.add(plain.replace("\\N", " ").replace("\\n", " ").trim())
                    }
                    tokens.add(plain)
                }
                tokens.add(match.value)
                lastEnd = match.range.last + 1
            }
            if (lastEnd < rawText.length) {
                val tail = rawText.substring(lastEnd)
                if (tail.isNotBlank()) {
                    textIndices.add(tokens.size)
                    allTextPieces.add(tail.replace("\\N", " ").replace("\\n", " ").trim())
                }
                tokens.add(tail)
            }

            if (textIndices.isNotEmpty()) {
                segments.add(AssSegment(lineIdx, prefix, tokens, textIndices))
            }
        }

        if (allTextPieces.isEmpty()) return normalized

        val translatedPieces = translateBatchStrings(client, allTextPieces, targetLang, onProgress)
        var pieceCursor = 0
        for (seg in segments) {
            val mutableTokens = seg.tokens.toMutableList()
            for (tokIdx in seg.textIndices) {
                val orig = seg.tokens[tokIdx]
                val leadingSpace = if (orig.startsWith(" ")) " " else ""
                val trailingSpace = if (orig.endsWith(" ")) " " else ""
                val translated = formatTranslatedCue(translatedPieces[pieceCursor++].trim(), targetLang)
                mutableTokens[tokIdx] = "$leadingSpace$translated$trailingSpace"
            }
            lines[seg.lineIndex] = seg.prefix + mutableTokens.joinToString("")
        }
        return lines.joinToString("\n")
    }

    private val NON_LATIN_TARGET_LANGS = setOf(
        "ar", "fa", "ur", "ru", "uk", "ja", "ko", "zh-CN", "zh-TW", "hi", "bn", "th",
    )

    private val RTL_TARGET_LANGS = setOf("ar", "fa", "ur")

    private val LATIN_WORD_REGEX = Regex("""\b[A-Za-z]{2,}\b""")

    private fun formatTranslatedCue(text: String, targetLang: String): String {
        if (text.isBlank()) return text
        if (targetLang !in RTL_TARGET_LANGS) return text
        return text.split("\n").joinToString("\n") { line ->
            val trimmed = line.trimStart()
            if (trimmed.isEmpty() || trimmed.startsWith('\u200F')) line else "\u200F$line"
        }
    }

    private fun needsUntranslatedWordRetry(original: String, translated: String, targetLang: String): Boolean {
        if (targetLang !in NON_LATIN_TARGET_LANGS) return false
        if (original.isBlank() || translated.isBlank()) return false
        return LATIN_WORD_REGEX.containsMatchIn(translated)
    }

    private suspend fun translateBatchStrings(
        client: OkHttpClient,
        items: List<String>,
        targetLang: String,
        onProgress: (done: Int, total: Int) -> Unit,
    ): List<String> {
        val total = items.size
        val results = MutableList(total) { items[it] }
        onProgress(0, total)

        val prefs = Injekt.get<SubtitlePreferences>()
        val provider = prefs.subtitleTranslationProvider().get()
        val apiKey = prefs.subtitleTranslationApiKey().get().trim()
        val customModel = prefs.subtitleTranslationModel().get().trim()
        val useAi = apiKey.isNotBlank() && (provider == "gemini" || provider == "openai")
        val normalizedItems = items.map { it.replace("\n", " ").trim() }

        var idx = 0
        while (idx < total) {
            currentCoroutineContext().ensureActive()
            val batch = mutableListOf<String>()
            var charCount = 0
            val maxBatch = if (useAi) 20 else 20
            while (idx + batch.size < total && batch.size < maxBatch) {
                val candidate = normalizedItems[idx + batch.size]
                if (batch.isNotEmpty() && charCount + candidate.length > 2200) break
                batch.add(candidate)
                charCount += candidate.length + 1
            }

            val translatedBatch = if (useAi) {
                translateAiChunkWithRetry(
                    client = client,
                    provider = provider,
                    batch = batch,
                    targetLang = targetLang,
                    apiKey = apiKey,
                    customModel = customModel,
                )
            } else {
                translateChunkWithFallback(client, batch, targetLang)
            }

            for (k in translatedBatch.indices) {
                val origText = normalizedItems[idx + k]
                var candidate = translatedBatch[k]
                if (needsUntranslatedWordRetry(origText, candidate, targetLang)) {
                    val retried = runCatching {
                        if (useAi) {
                            translateAiChunkWithRetry(
                                client = client,
                                provider = provider,
                                batch = listOf(origText),
                                targetLang = targetLang,
                                apiKey = apiKey,
                                customModel = customModel,
                            ).firstOrNull()
                        } else {
                            requestGoogleTranslateSingle(client, origText, targetLang)
                        }
                    }.getOrNull()
                    if (!retried.isNullOrBlank() && !LATIN_WORD_REGEX.containsMatchIn(retried)) {
                        candidate = retried
                    }
                }
                results[idx + k] = candidate
            }
            idx += batch.size
            onProgress(idx.coerceAtMost(total), total)
        }
        return results
    }

    private suspend fun translateAiChunkWithRetry(
        client: OkHttpClient,
        provider: String,
        batch: List<String>,
        targetLang: String,
        apiKey: String,
        customModel: String,
    ): List<String> {
        if (batch.isEmpty()) return emptyList()
        val effectiveModel = customModel.ifBlank {
            if (provider == "gemini") "gemini-2.0-flash" else "gpt-4o-mini"
        }
        val firstTry = runCatching {
            if (provider == "gemini") {
                requestGeminiTranslate(client, batch, targetLang, apiKey, effectiveModel)
            } else {
                requestOpenAiTranslate(client, batch, targetLang, apiKey, effectiveModel)
            }
        }
        if (firstTry.isSuccess) return firstTry.getOrThrow()

        // Split larger AI batches before falling back to Google Translate so one misaligned response doesn't drop a whole batch.
        if (batch.size > 5) {
            val mid = batch.size / 2
            return translateAiChunkWithRetry(client, provider, batch.subList(0, mid), targetLang, apiKey, customModel) +
                translateAiChunkWithRetry(client, provider, batch.subList(mid, batch.size), targetLang, apiKey, customModel)
        }
        return translateChunkWithFallback(client, batch, targetLang)
    }

    suspend fun testAiConnection(
        client: OkHttpClient,
        provider: String,
        apiKey: String,
        model: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmedKey = apiKey.trim()
            if (provider == "google") {
                throw IllegalStateException("Select Google Gemini or OpenAI-Compatible as Translation Engine first.")
            }
            if (trimmedKey.isBlank()) {
                throw IllegalStateException("Please enter an AI API Key first.")
            }
            val effectiveModel = model.trim().ifBlank {
                if (provider == "gemini") "gemini-2.0-flash" else "gpt-4o-mini"
            }
            if (provider == "gemini") {
                requestGeminiTranslate(client, listOf("Hello"), "ar", trimmedKey, effectiveModel)
            } else {
                requestOpenAiTranslate(client, listOf("Hello"), "ar", trimmedKey, effectiveModel)
            }
            "API key is working! ($effectiveModel)"
        }
    }

    private fun buildAiPrompt(batch: List<String>, targetLang: String): String {
        val langName = SUPPORTED_LANGUAGES.firstOrNull { it.code == targetLang }?.displayName ?: targetLang
        val inputJson = JSONArray(batch).toString()
        return "Translate every subtitle dialogue line below into natural, idiomatic, conversational $langName. " +
            "Translate EVERY word completely into $langName and never leave untranslated source-language words mixed into a translated sentence (except unavoidable proper names). " +
            "Preserve tone, emotion, and natural phrasing. " +
            "Return ONLY a valid JSON array of strings with the exact same length (${batch.size}) in the exact same order.\n\n$inputJson"
    }

    private fun parseAiJsonArray(text: String, expectedSize: Int): List<String> {
        var trimmed = text.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val firstBracket = trimmed.indexOf('[')
        val lastBracket = trimmed.lastIndexOf(']')
        if (firstBracket != -1 && lastBracket > firstBracket) {
            trimmed = trimmed.substring(firstBracket, lastBracket + 1)
        }
        val arr = JSONArray(trimmed)
        if (arr.length() != expectedSize) {
            throw IllegalStateException("AI returned ${arr.length()} lines instead of $expectedSize")
        }
        return List(expectedSize) { i -> arr.optString(i, "") }
    }

    private fun requestGeminiTranslate(
        client: OkHttpClient,
        batch: List<String>,
        targetLang: String,
        apiKey: String,
        model: String,
    ): List<String> {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
        val payload = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", buildAiPrompt(batch, targetLang))),
                    ),
                ),
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    put("temperature", 0.2)
                    put("responseMimeType", "application/json")
                },
            )
        }
        val req = Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("Gemini HTTP ${resp.code}")
            val root = JSONObject(resp.body.string())
            val outText = root.getJSONArray("candidates")
                .getJSONObject(0)
                .getJSONObject("content")
                .getJSONArray("parts")
                .getJSONObject(0)
                .getString("text")
            parseAiJsonArray(outText, batch.size)
        }
    }

    private fun requestOpenAiTranslate(
        client: OkHttpClient,
        batch: List<String>,
        targetLang: String,
        apiKey: String,
        model: String,
    ): List<String> {
        val url = "https://api.openai.com/v1/chat/completions"
        val payload = JSONObject().apply {
            put("model", model)
            put(
                "messages",
                JSONArray().put(
                    JSONObject().apply {
                        put("role", "user")
                        put("content", buildAiPrompt(batch, targetLang))
                    },
                ),
            )
            put("temperature", 0.3)
        }
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $apiKey")
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("OpenAI HTTP ${resp.code}")
            val root = JSONObject(resp.body.string())
            val outText = root.getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
            parseAiJsonArray(outText, batch.size)
        }
    }

    private suspend fun translateChunkWithFallback(
        client: OkHttpClient,
        batch: List<String>,
        targetLang: String,
    ): List<String> {
        if (batch.isEmpty()) return emptyList()
        if (batch.size == 1) {
            return listOf(requestGoogleTranslateSingle(client, batch[0], targetLang))
        }

        val joined = batch.joinToString("\n")
        val translatedJoined = requestGoogleTranslate(client, joined, targetLang)
        val splitLines = translatedJoined.split("\n")
        if (splitLines.size == batch.size) {
            return splitLines
        }

        // Line count shifted by translator: split into smaller sub-batches or 1-by-1 so cues never misalign
        if (batch.size > 4) {
            val mid = batch.size / 2
            return translateChunkWithFallback(client, batch.subList(0, mid), targetLang) +
                translateChunkWithFallback(client, batch.subList(mid, batch.size), targetLang)
        }

        return batch.map { line ->
            currentCoroutineContext().ensureActive()
            if (line.isBlank()) line else requestGoogleTranslateSingle(client, line, targetLang)
        }
    }

    private fun requestGoogleTranslateSingle(
        client: OkHttpClient,
        text: String,
        targetLang: String,
    ): String {
        val autoResult = requestGoogleTranslate(client, text, targetLang, sourceLang = "auto")
        if (
            targetLang in NON_LATIN_TARGET_LANGS &&
            LATIN_WORD_REGEX.containsMatchIn(text) &&
            LATIN_WORD_REGEX.containsMatchIn(autoResult)
        ) {
            val enResult = runCatching {
                requestGoogleTranslate(client, text, targetLang, sourceLang = "en")
            }.getOrNull()
            if (!enResult.isNullOrBlank() && !LATIN_WORD_REGEX.containsMatchIn(enResult)) {
                return enResult
            }
        }
        return autoResult
    }

    private fun requestGoogleTranslate(
        client: OkHttpClient,
        text: String,
        targetLang: String,
        sourceLang: String = "auto",
    ): String {
        if (text.isBlank()) return text
        val encoded = URLEncoder.encode(text, "UTF-8")
        val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=$sourceLang&tl=$targetLang&dt=t&q=$encoded"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0")
            .build()

        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Translation service returned HTTP ${response.code}")
            }
            val body = response.body.string()
            val root = JSONArray(body)
            val sentences = root.optJSONArray(0) ?: return text
            val sb = StringBuilder()
            for (i in 0 until sentences.length()) {
                val seg = sentences.optJSONArray(i) ?: continue
                val piece = seg.optString(0, "")
                sb.append(piece)
            }
            sb.toString()
        }
    }

    private fun sha256Short(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }
}
