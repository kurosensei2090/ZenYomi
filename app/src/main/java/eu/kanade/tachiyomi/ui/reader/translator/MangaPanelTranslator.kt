package eu.kanade.tachiyomi.ui.reader.translator

import android.content.Context
import android.graphics.BitmapFactory
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import eu.kanade.tachiyomi.ui.player.utils.SubtitleTranslator
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class OcrScript(val label: String) {
    JAPANESE("Japanese (日本語)"),
    KOREAN("Korean (한국어)"),
    CHINESE("Chinese (中文)"),
    LATIN("English / Latin"),
}

data class TranslatedPanelBlock(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val angle: Float,
    val originalText: String,
    val translatedText: String,
)

data class PageTranslationResult(
    val imageWidth: Int,
    val imageHeight: Int,
    val blocks: List<TranslatedPanelBlock>,
)

object MangaPanelTranslator {

    private val _translationsState = MutableStateFlow<Map<String, PageTranslationResult>>(emptyMap())
    val translationsState: StateFlow<Map<String, PageTranslationResult>> = _translationsState.asStateFlow()

    private val _overlayVisible = MutableStateFlow(true)
    val overlayVisible: StateFlow<Boolean> = _overlayVisible.asStateFlow()

    fun setOverlayVisible(visible: Boolean) {
        _overlayVisible.value = visible
    }

    fun pageKey(page: ReaderPage): String {
        val chId = page.chapter.chapter.id ?: 0L
        return "${chId}_${page.index}_${page.imageUrl.orEmpty().hashCode()}"
    }

    fun getCachedForPage(context: Context, key: String): PageTranslationResult? {
        _translationsState.value[key]?.let { return it }
        val file = cacheFile(context, key)
        if (!file.exists()) return null
        return runCatching {
            val obj = JSONObject(file.readText())
            val w = obj.optInt("imageWidth", 0)
            val h = obj.optInt("imageHeight", 0)
            val arr = obj.optJSONArray("blocks") ?: JSONArray()
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val b = arr.optJSONObject(i) ?: continue
                    add(
                        TranslatedPanelBlock(
                            x = b.optDouble("x", 0.0).toFloat(),
                            y = b.optDouble("y", 0.0).toFloat(),
                            width = b.optDouble("width", 0.0).toFloat(),
                            height = b.optDouble("height", 0.0).toFloat(),
                            angle = b.optDouble("angle", 0.0).toFloat(),
                            originalText = b.optString("originalText", ""),
                            translatedText = b.optString("translatedText", ""),
                        ),
                    )
                }
            }
            PageTranslationResult(w, h, list).also { res ->
                _translationsState.update { it + (key to res) }
            }
        }.getOrNull()
    }

    fun clearPageTranslation(context: Context, key: String) {
        _translationsState.update { it - key }
        cacheFile(context, key).delete()
    }

    suspend fun translatePage(
        context: Context,
        page: ReaderPage,
        script: OcrScript,
        targetLang: String,
        client: OkHttpClient,
    ): PageTranslationResult = withContext(Dispatchers.IO) {
        val key = pageKey(page)
        val streamFn = page.stream ?: throw IllegalStateException("Page image is not loaded yet")
        val bytes = streamFn().use { it.readBytes() }
        if (bytes.isEmpty()) throw IllegalStateException("Empty page image")

        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            ?: throw IllegalStateException("Unable to decode page image")

        val imgW = bitmap.width
        val imgH = bitmap.height

        val recognizer = TextRecognition.getClient(
            when (script) {
                OcrScript.JAPANESE -> JapaneseTextRecognizerOptions.Builder().build()
                OcrScript.KOREAN -> KoreanTextRecognizerOptions.Builder().build()
                OcrScript.CHINESE -> ChineseTextRecognizerOptions.Builder().build()
                OcrScript.LATIN -> TextRecognizerOptions.DEFAULT_OPTIONS
            },
        )

        val visionText: Text = try {
            val inputImage = InputImage.fromBitmap(bitmap, 0)
            Tasks.await(recognizer.process(inputImage))
        } finally {
            runCatching { recognizer.close() }
            bitmap.recycle()
        }

        val rawBlocks = visionText.textBlocks.mapNotNull { block ->
            val box = block.boundingBox ?: return@mapNotNull null
            val cleaned = block.text.replace("\n", " ").trim()
            if (cleaned.isBlank() || box.width() <= 4 || box.height() <= 4) return@mapNotNull null
            val firstLine = block.lines.firstOrNull()
            val angle = firstLine?.angle ?: 0f
            TranslatedPanelBlock(
                x = box.left.toFloat(),
                y = box.top.toFloat(),
                width = box.width().toFloat(),
                height = box.height().toFloat(),
                angle = angle,
                originalText = cleaned,
                translatedText = "",
            )
        }

        if (rawBlocks.isEmpty()) {
            throw IllegalStateException("No text detected on this page")
        }

        val merged = mergeOverlappingBlocks(rawBlocks)
        val translatedTexts = SubtitleTranslator.translateLinesBatch(
            client = client,
            texts = merged.map { it.originalText },
            targetLang = targetLang,
        )

        val finalBlocks = merged.mapIndexed { idx, block ->
            block.copy(translatedText = translatedTexts.getOrElse(idx) { block.originalText })
        }

        val result = PageTranslationResult(imgW, imgH, finalBlocks)
        saveCache(context, key, result)
        _translationsState.update { it + (key to result) }
        _overlayVisible.value = true
        result
    }

    private fun mergeOverlappingBlocks(blocks: List<TranslatedPanelBlock>): List<TranslatedPanelBlock> {
        val result = mutableListOf<TranslatedPanelBlock>()
        for (current in blocks) {
            val idx = result.indexOfLast { existing ->
                abs(existing.angle - current.angle) < 12f &&
                    existing.x < (current.x + current.width + 12f) &&
                    (existing.x + existing.width + 12f) > current.x &&
                    existing.y < (current.y + current.height + 12f) &&
                    (existing.y + existing.height + 12f) > current.y
            }
            if (idx != -1) {
                val r1 = result[idx]
                val minX = min(r1.x, current.x)
                val minY = min(r1.y, current.y)
                val maxX = max(r1.x + r1.width, current.x + current.width)
                val maxY = max(r1.y + r1.height, current.y + current.height)
                result[idx] = r1.copy(
                    x = minX,
                    y = minY,
                    width = maxX - minX,
                    height = maxY - minY,
                    angle = (r1.angle + current.angle) / 2f,
                    originalText = "${r1.originalText} ${current.originalText}".trim(),
                )
            } else {
                result.add(current)
            }
        }
        return result
    }

    private fun saveCache(context: Context, key: String, result: PageTranslationResult) {
        runCatching {
            val arr = JSONArray()
            result.blocks.forEach { b ->
                arr.put(
                    JSONObject().apply {
                        put("x", b.x)
                        put("y", b.y)
                        put("width", b.width)
                        put("height", b.height)
                        put("angle", b.angle)
                        put("originalText", b.originalText)
                        put("translatedText", b.translatedText)
                    },
                )
            }
            val root = JSONObject().apply {
                put("imageWidth", result.imageWidth)
                put("imageHeight", result.imageHeight)
                put("blocks", arr)
            }
            cacheFile(context, key).writeText(root.toString())
        }
    }

    private fun cacheFile(context: Context, key: String): File {
        val dir = File(context.filesDir, "translated_manga").apply { mkdirs() }
        val digest = MessageDigest.getInstance("MD5").digest(key.toByteArray())
            .joinToString("") { "%02x".format(it) }
        return File(dir, "$digest.json")
    }
}
