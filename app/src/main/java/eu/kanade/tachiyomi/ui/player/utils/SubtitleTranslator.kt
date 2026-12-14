package eu.kanade.tachiyomi.ui.player.utils

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import eu.kanade.tachiyomi.ui.player.settings.SubtitlePreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Headers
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
                text.contains("[Events]", ignoreCase = true) -> SubtitleFormat.ASS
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
        val rawBytes = if (url.startsWith("file://") || url.startsWith("content://")) {
            val uri = Uri.parse(url)
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: File(uri.path ?: "").takeIf { it.exists() }?.readBytes()
                ?: throw IllegalStateException("Unable to read subtitle file")
        } else {
            val requestBuilder = Request.Builder().url(url)
            sourceHeaders?.forEach { (k, v) -> requestBuilder.header(k, v) }
            headers?.forEach { (k, v) -> requestBuilder.header(k, v) }
            val hasUa = headers?.get("User-Agent") != null || sourceHeaders?.get("User-Agent") != null
            if (!hasUa && !defaultUserAgent.isNullOrBlank()) {
                requestBuilder.header("User-Agent", defaultUserAgent)
            }
            client.newCall(requestBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("Failed to download subtitle (HTTP ${response.code})")
                }
                response.body.bytes()
            }
        }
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
            val safeTitle = displayTitle.replace(Regex("[^a-zA-Z0-9._\\-\\[\\] ]"), "_").take(80).trim()
            val fileName = "$safeTitle.$ext"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val relativePath = Environment.DIRECTORY_DOWNLOADS + "/ZenYomi/Subtitles"
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                    put(MediaStore.Downloads.RELATIVE_PATH, relativePath)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
                resolver.openOutputStream(itemUri)?.use { out ->
                    sourceFile.inputStream().use { input -> input.copyTo(out) }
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

        val htmlTagRegex = Regex("""</?(?:i|b|u|font[^>]*|span[^>]*)>""", RegexOption.IGNORE_CASE)
        val wasItalic = spans.map {
            val trimmed = it.text.trim()
            trimmed.startsWith("<i>", ignoreCase = true) && trimmed.endsWith("</i>", ignoreCase = true)
        }
        val cleanInputs = spans.map { span ->
            span.text
                .replace(htmlTagRegex, "")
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
            val translated = translatedList[idx].trim()
            val formatted = if (wasItalic[idx]) "<i>$translated</i>" else translated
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
                val translated = translatedPieces[pieceCursor++].trim()
                mutableTokens[tokIdx] = "$leadingSpace$translated$trailingSpace"
            }
            lines[seg.lineIndex] = seg.prefix + mutableTokens.joinToString("")
        }
        return lines.joinToString("\n")
    }

    private data class MergedGroup(
        val indices: List<Int>,
        val mergedText: String,
    )

    private fun buildMergedSentenceGroups(items: List<String>): List<MergedGroup> {
        val groups = mutableListOf<MergedGroup>()
        val endPunct = setOf('.', '!', '?', '…', '。', '！', '？', '"', '\'', ')', ']', '♪', '~')
        var i = 0
        while (i < items.size) {
            val indices = mutableListOf(i)
            val sb = StringBuilder(items[i].replace("\n", " ").trim())
            while (i + 1 < items.size && indices.size < 3 && sb.length < 280) {
                val cur = sb.toString().trimEnd()
                val next = items[i + 1].replace("\n", " ").trim()
                if (cur.isEmpty() || next.isEmpty()) break
                if (cur.last() in endPunct) break
                if (next.startsWith("-") || next.startsWith("–") || next.startsWith("[") || next.startsWith("(") || next.startsWith("♪")) break
                i++
                indices.add(i)
                sb.append(' ').append(next)
            }
            groups.add(MergedGroup(indices, sb.toString()))
            i++
        }
        return groups
    }

    private fun splitTranslatedProportionally(translated: String, origLengths: List<Int>): List<String> {
        if (origLengths.size <= 1) return listOf(translated)
        val words = translated.trim().split(Regex("""\s+""")).filter { it.isNotEmpty() }
        if (words.size < origLengths.size) {
            return List(origLengths.size) { idx -> if (idx == 0) translated else "" }
        }
        val totalOrig = origLengths.sum().coerceAtLeast(1)
        val result = mutableListOf<String>()
        var wordCursor = 0
        for (g in origLengths.indices) {
            if (g == origLengths.lastIndex) {
                result.add(words.subList(wordCursor, words.size).joinToString(" "))
            } else {
                val remainingGroups = origLengths.size - g - 1
                val targetWords = ((words.size.toDouble() * origLengths[g]) / totalOrig).toInt().coerceAtLeast(1)
                val maxAllowed = (words.size - wordCursor - remainingGroups).coerceAtLeast(1)
                val takeCount = targetWords.coerceAtMost(maxAllowed)
                result.add(words.subList(wordCursor, wordCursor + takeCount).joinToString(" "))
                wordCursor += takeCount
            }
        }
        return result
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

        val groups = buildMergedSentenceGroups(items)
        val groupTexts = groups.map { it.mergedText }

        var gIdx = 0
        var doneCues = 0
        while (gIdx < groups.size) {
            currentCoroutineContext().ensureActive()
            val batch = mutableListOf<String>()
            var charCount = 0
            val maxBatch = if (useAi) 25 else 30
            while (gIdx + batch.size < groups.size && batch.size < maxBatch) {
                val candidate = groupTexts[gIdx + batch.size]
                if (batch.isNotEmpty() && charCount + candidate.length > 2600) break
                batch.add(candidate)
                charCount += candidate.length + 1
            }

            val translatedBatch = if (useAi) {
                runCatching {
                    if (provider == "gemini") {
                        requestGeminiTranslate(client, batch, targetLang, apiKey, customModel.ifBlank { "gemini-2.0-flash" })
                    } else {
                        requestOpenAiTranslate(client, batch, targetLang, apiKey, customModel.ifBlank { "gpt-4o-mini" })
                    }
                }.getOrElse {
                    translateChunkWithFallback(client, batch, targetLang)
                }
            } else {
                translateChunkWithFallback(client, batch, targetLang)
            }

            for (k in translatedBatch.indices) {
                val grp = groups[gIdx + k]
                val splitPieces = splitTranslatedProportionally(
                    translatedBatch[k],
                    grp.indices.map { items[it].length.coerceAtLeast(1) },
                )
                for ((offset, origIdx) in grp.indices.withIndex()) {
                    results[origIdx] = splitPieces[offset]
                }
                doneCues += grp.indices.size
            }
            gIdx += batch.size
            onProgress(doneCues.coerceAtMost(total), total)
        }
        return results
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
        return "Translate the following anime/movie subtitle dialogue lines into natural, idiomatic, conversational $langName. " +
            "Do NOT translate literally or word-for-word; preserve tone, emotion, and natural phrasing. " +
            "Return ONLY a valid JSON array of strings with the exact same length (${batch.size}) in the same order.\n\n$inputJson"
    }

    private fun parseAiJsonArray(text: String, expectedSize: Int): List<String> {
        val trimmed = text.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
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
            return listOf(requestGoogleTranslate(client, batch[0], targetLang))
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
            if (line.isBlank()) line else requestGoogleTranslate(client, line, targetLang)
        }
    }

    private fun requestGoogleTranslate(
        client: OkHttpClient,
        text: String,
        targetLang: String,
    ): String {
        if (text.isBlank()) return text
        val encoded = URLEncoder.encode(text, "UTF-8")
        val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=$targetLang&dt=t&q=$encoded"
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
