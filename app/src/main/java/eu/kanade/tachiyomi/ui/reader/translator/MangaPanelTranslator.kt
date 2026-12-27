package eu.kanade.tachiyomi.ui.reader.translator

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.graphics.withTranslation
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadProvider
import eu.kanade.tachiyomi.data.notification.NotificationReceiver
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.source.MangaSource
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.ui.player.utils.SubtitleTranslator
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.util.storage.DiskUtil
import eu.kanade.tachiyomi.util.system.cancelNotification
import eu.kanade.tachiyomi.util.system.notificationBuilder
import eu.kanade.tachiyomi.util.system.notify
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okio.buffer
import okio.source
import org.json.JSONArray
import org.json.JSONObject
import tachiyomi.decoder.ImageDecoder
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.storage.service.StorageManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class OcrScript(val label: String) {
    AUTO("Auto-detect (All Scripts)"),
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

data class ChapterTranslationState(
    val chapterId: Long = -1L,
    val chapterName: String = "",
    val done: Int,
    val total: Int,
    val translatedCount: Int,
    val isPaused: Boolean,
    val queueIndex: Int = 0,
    val queueTotal: Int = 1,
)

data class ChapterTranslationTask(
    val chapterId: Long,
    val chapterName: String,
    val loadPages: suspend () -> List<ReaderPage>,
    val onFinished: () -> Unit = {},
)

data class ChapterTranslationStats(
    val translatedCount: Int,
    val totalPages: Int,
) {
    val percent: Int
        get() = when {
            totalPages > 0 -> ((translatedCount * 100f) / totalPages).toInt().coerceIn(0, 100)
            translatedCount > 0 -> 100
            else -> 0
        }
}

object MangaPanelTranslator {

    private val _translationsState = MutableStateFlow<Map<String, PageTranslationResult>>(emptyMap())
    val translationsState: StateFlow<Map<String, PageTranslationResult>> = _translationsState.asStateFlow()

    private val _chapterStatsMap = MutableStateFlow<Map<Long, ChapterTranslationStats>>(emptyMap())
    val chapterStatsMap: StateFlow<Map<Long, ChapterTranslationStats>> = _chapterStatsMap.asStateFlow()

    private val _overlayVisible = MutableStateFlow(true)
    val overlayVisible: StateFlow<Boolean> = _overlayVisible.asStateFlow()

    private val _overlayTheme = MutableStateFlow("light")
    val overlayTheme: StateFlow<String> = _overlayTheme.asStateFlow()

    private val _overlayAlpha = MutableStateFlow(255)
    val overlayAlpha: StateFlow<Int> = _overlayAlpha.asStateFlow()

    private val _translatingPages = MutableStateFlow<Set<String>>(emptySet())
    val translatingPages: StateFlow<Set<String>> = _translatingPages.asStateFlow()

    private val _chapterTranslationState = MutableStateFlow<ChapterTranslationState?>(null)
    val chapterTranslationState: StateFlow<ChapterTranslationState?> = _chapterTranslationState.asStateFlow()

    private val _chapterBannerMessage = MutableStateFlow<String?>(null)
    val chapterBannerMessage: StateFlow<String?> = _chapterBannerMessage.asStateFlow()

    private val chapterScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var chapterJob: Job? = null
    @Volatile
    private var chapterPaused = false
    @Volatile
    private var lastAppContext: Context? = null
    private val pendingAutoTasks = mutableListOf<ChapterTranslationTask>()
    private val ocrSemaphore = Semaphore(2)
    private val chapterDetectedScripts = java.util.concurrent.ConcurrentHashMap<Long, OcrScript>()
    private const val MAX_DECODE_PIXELS = 16_000_000

    fun setOverlayVisible(visible: Boolean) {
        _overlayVisible.value = visible
    }

    fun setOverlayTheme(theme: String) {
        _overlayTheme.value = theme
    }

    fun setOverlayAlpha(alpha: Int) {
        _overlayAlpha.value = alpha.coerceIn(100, 255)
    }

    fun pageKey(page: ReaderPage): String {
        val chId = page.chapter.chapter.id ?: 0L
        return "${chId}_${page.index}"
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
        }.onFailure {
            runCatching { file.delete() }
        }.getOrNull()
    }

    fun clearPageTranslation(context: Context, key: String) {
        _translationsState.update { it - key }
        cacheFile(context, key).delete()
    }

    fun clearChapterTranslations(context: Context, pages: List<ReaderPage>) {
        val keys = pages.map { pageKey(it) }
        _translationsState.update { it - keys.toSet() }
        keys.forEach { cacheFile(context, it).delete() }
    }

    fun clearChapterTranslationsById(context: Context, chapterId: Long) {
        val prefix = "${chapterId}_"
        _translationsState.update { map ->
            map.filterKeys { !it.startsWith(prefix) }
        }
        _chapterStatsMap.update { it - chapterId }
        chapterMetaFile(context, chapterId).delete()
        val dir = File(context.cacheDir, "manga_panel_translations")
        if (dir.exists()) {
            dir.listFiles()?.forEach { file ->
                if (file.name.startsWith(prefix)) {
                    file.delete()
                }
            }
        }
    }

    fun preloadChapterStats(context: Context, chapterIds: Collection<Long>) {
        if (chapterIds.isEmpty()) return
        val updates = mutableMapOf<Long, ChapterTranslationStats>()
        for (id in chapterIds) {
            if (_chapterStatsMap.value.containsKey(id)) continue
            readChapterStatsFromDisk(context, id)?.let { stats ->
                updates[id] = stats
            }
        }
        if (updates.isNotEmpty()) {
            _chapterStatsMap.update { it + updates }
        }
    }

    private fun chapterMetaFile(context: Context, chapterId: Long): File {
        val dir = File(context.filesDir, "translated_manga").apply { mkdirs() }
        return File(dir, "chapter_meta_$chapterId.json")
    }

    private fun readChapterStatsFromDisk(context: Context, chapterId: Long): ChapterTranslationStats? {
        val file = chapterMetaFile(context, chapterId)
        if (!file.exists()) return null
        return runCatching {
            val obj = JSONObject(file.readText())
            val total = obj.optInt("totalPages", 0)
            val pagesArr = obj.optJSONArray("translatedPages") ?: JSONArray()
            if (pagesArr.length() == 0) return null
            ChapterTranslationStats(translatedCount = pagesArr.length(), totalPages = total)
        }.getOrNull()
    }

    private fun updateChapterMeta(
        context: Context,
        chapterId: Long,
        pageIndex: Int? = null,
        totalPages: Int? = null,
    ) {
        if (chapterId <= 0L) return
        runCatching {
            val file = chapterMetaFile(context, chapterId)
            val existingObj = if (file.exists()) runCatching { JSONObject(file.readText()) }.getOrNull() else null
            val existingTotal = existingObj?.optInt("totalPages", 0) ?: 0
            val resolvedTotal = totalPages?.takeIf { it > 0 } ?: existingTotal
            val pageSet = mutableSetOf<Int>()
            val arr = existingObj?.optJSONArray("translatedPages")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    pageSet.add(arr.optInt(i))
                }
            }
            if (pageIndex != null && pageIndex >= 0) {
                pageSet.add(pageIndex)
            }
            val newArr = JSONArray()
            pageSet.sorted().forEach { newArr.put(it) }
            val outObj = JSONObject().apply {
                put("totalPages", resolvedTotal)
                put("translatedPages", newArr)
            }
            file.writeText(outObj.toString())
            if (pageSet.isNotEmpty()) {
                val stats = ChapterTranslationStats(translatedCount = pageSet.size, totalPages = resolvedTotal)
                _chapterStatsMap.update { it + (chapterId to stats) }
            }
        }
    }

    fun clearChaptersTranslationsByIds(context: Context, chapterIds: Collection<Long>) {
        chapterIds.forEach { clearChapterTranslationsById(context, it) }
    }

    internal fun buildTranslationNotification(
        context: Context,
        state: ChapterTranslationState,
    ): android.app.Notification {
        val pct = if (state.total > 0) ((state.done * 100f) / state.total).toInt().coerceIn(0, 100) else 0
        val queuePrefix = if (state.queueTotal > 1) "(${state.queueIndex + 1}/${state.queueTotal}) " else ""
        val namePart = state.chapterName.ifBlank { "chapter" }
        val title = if (state.isPaused) {
            "Paused: $queuePrefix$namePart"
        } else {
            "Translating $queuePrefix$namePart"
        }
        return context.notificationBuilder(Notifications.CHANNEL_DOWNLOADER_PROGRESS) {
            setSmallIcon(if (state.isPaused) android.R.drawable.ic_media_pause else android.R.drawable.stat_sys_download)
            setContentTitle(title)
            setContentText("${state.done}/${state.total} pages · $pct%")
            setProgress(state.total.coerceAtLeast(1), state.done.coerceAtLeast(0), false)
            setOngoing(true)
            setOnlyAlertOnce(true)
            setSilent(true)
            if (state.isPaused) {
                addAction(
                    android.R.drawable.ic_media_play,
                    context.stringResource(MR.strings.zenyomi_resume),
                    NotificationReceiver.resumeTranslationPendingBroadcast(context),
                )
            } else {
                addAction(
                    android.R.drawable.ic_media_pause,
                    context.stringResource(MR.strings.zenyomi_pause),
                    NotificationReceiver.pauseTranslationPendingBroadcast(context),
                )
            }
            addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                context.stringResource(MR.strings.action_cancel),
                NotificationReceiver.cancelTranslationPendingBroadcast(context),
            )
        }.build()
    }

    private fun updateTranslationNotification(
        context: Context,
        state: ChapterTranslationState,
    ) {
        val notification = buildTranslationNotification(context, state)
        runCatching { context.notify(Notifications.ID_TRANSLATE_CHAPTER_PROGRESS, notification) }
    }

    private fun finishTranslationNotification(
        context: Context,
        title: String,
        text: String,
    ) {
        val notification = context.notificationBuilder(Notifications.CHANNEL_DOWNLOADER_PROGRESS) {
            setSmallIcon(android.R.drawable.stat_sys_download_done)
            setContentTitle(title)
            setContentText(text)
            setProgress(0, 0, false)
            setOngoing(false)
            setAutoCancel(true)
            setSilent(true)
        }.build()
        runCatching { context.notify(Notifications.ID_TRANSLATE_CHAPTER_PROGRESS, notification) }
    }

    fun startChapterTranslation(
        context: Context,
        pages: List<ReaderPage>,
        startIndex: Int,
        script: OcrScript,
        targetLang: String,
        client: OkHttpClient,
        onFinished: (() -> Unit)? = null,
    ) {
        if (pages.isEmpty()) return
        val firstPage = pages.first()
        val chId = firstPage.chapter.chapter.id ?: -1L
        val chName = firstPage.chapter.chapter.name
        val safeStart = startIndex.coerceIn(0, pages.lastIndex)
        val orderedPages = pages.drop(safeStart) + pages.take(safeStart)
        startMultiChapterTranslation(
            context = context,
            tasks = listOf(
                ChapterTranslationTask(
                    chapterId = chId,
                    chapterName = chName,
                    loadPages = { orderedPages },
                    onFinished = { onFinished?.invoke() },
                ),
            ),
            script = script,
            targetLang = targetLang,
            client = client,
        )
    }

    fun enqueueChapterTranslation(
        context: Context,
        task: ChapterTranslationTask,
        script: OcrScript,
        targetLang: String,
        client: OkHttpClient,
    ) {
        val shouldStart = synchronized(pendingAutoTasks) {
            if (chapterJob?.isActive == true) {
                if (pendingAutoTasks.none { it.chapterId == task.chapterId } &&
                    _chapterTranslationState.value?.chapterId != task.chapterId
                ) {
                    pendingAutoTasks.add(task)
                }
                false
            } else {
                true
            }
        }
        if (shouldStart) {
            startMultiChapterTranslation(
                context = context,
                tasks = listOf(task),
                script = script,
                targetLang = targetLang,
                client = client,
            )
        }
    }

    fun startMultiChapterTranslation(
        context: Context,
        tasks: List<ChapterTranslationTask>,
        script: OcrScript,
        targetLang: String,
        client: OkHttpClient,
    ) {
        if (tasks.isEmpty()) return
        synchronized(pendingAutoTasks) {
            pendingAutoTasks.clear()
        }
        chapterJob?.cancel()
        chapterPaused = false
        _chapterBannerMessage.value = null
        val appContext = context.applicationContext
        lastAppContext = appContext

        MangaTranslationService.start(appContext)
        chapterJob = chapterScope.launch {
            var totalChaptersTranslated = 0
            val dynamicTasks = tasks.toMutableList()
            try {
                var qIdx = 0
                while (true) {
                    val task = synchronized(pendingAutoTasks) {
                        if (qIdx < dynamicTasks.size) {
                            dynamicTasks[qIdx]
                        } else if (pendingAutoTasks.isNotEmpty()) {
                            val next = pendingAutoTasks.removeAt(0)
                            dynamicTasks.add(next)
                            next
                        } else {
                            null
                        }
                    } ?: break
                    val queueTotal = synchronized(pendingAutoTasks) {
                        dynamicTasks.size + pendingAutoTasks.size
                    }
                    currentCoroutineContext().ensureActive()
                    try {
                        val pages = task.loadPages()
                        if (pages.isEmpty()) {
                            qIdx++
                            continue
                        }
                        val total = pages.size
                        updateChapterMeta(appContext, task.chapterId, totalPages = total)
                        var done = 0
                        var translatedCount = 0
                        val initialState = ChapterTranslationState(
                            chapterId = task.chapterId,
                            chapterName = task.chapterName,
                            done = 0,
                            total = total,
                            translatedCount = 0,
                            isPaused = chapterPaused,
                            queueIndex = qIdx,
                            queueTotal = queueTotal,
                        )
                        _chapterTranslationState.value = initialState
                        updateTranslationNotification(appContext, initialState)

                        for ((pageIdx, page) in pages.withIndex()) {
                            while (chapterPaused) {
                                currentCoroutineContext().ensureActive()
                                delay(200L)
                            }
                            currentCoroutineContext().ensureActive()
                            val nextPage = pages.getOrNull(pageIdx + 1)
                            val prefetchJob = if (nextPage != null && getCachedForPage(appContext, pageKey(nextPage)) == null) {
                                launch {
                                    withTimeoutOrNull(10_000L) {
                                        runCatching { loadPageBytes(nextPage) }
                                    }
                                }
                            } else {
                                null
                            }
                            try {
                                val key = pageKey(page)
                                if (getCachedForPage(appContext, key) == null) {
                                    var pageDone = false
                                    for (attempt in 0..1) {
                                        if (pageDone) break
                                        try {
                                            withTimeout(45_000L) {
                                                translatePage(appContext, page, script, targetLang, client)
                                            }
                                            translatedCount++
                                            pageDone = true
                                        } catch (_: TimeoutCancellationException) {
                                            if (attempt == 0) delay(500L)
                                        } catch (e: CancellationException) {
                                            throw e
                                        } catch (_: Throwable) {
                                            if (attempt == 0) delay(500L)
                                        }
                                    }
                                } else {
                                    translatedCount++
                                }
                            } finally {
                                prefetchJob?.cancel()
                            }
                            done++
                            val latestQueueTotal = synchronized(pendingAutoTasks) {
                                dynamicTasks.size + pendingAutoTasks.size
                            }
                            val updatedState = ChapterTranslationState(
                                chapterId = task.chapterId,
                                chapterName = task.chapterName,
                                done = done,
                                total = total,
                                translatedCount = translatedCount,
                                isPaused = chapterPaused,
                                queueIndex = qIdx,
                                queueTotal = latestQueueTotal,
                            )
                            _chapterTranslationState.value = updatedState
                            updateTranslationNotification(appContext, updatedState)
                        }
                        totalChaptersTranslated++
                    } finally {
                        runCatching { task.onFinished() }
                    }
                    qIdx++
                }
                val finalTotal = dynamicTasks.size
                val summary = if (finalTotal > 1) {
                    "Translated $totalChaptersTranslated/$finalTotal chapters"
                } else {
                    val last = _chapterTranslationState.value
                    "Chapter translated (${last?.translatedCount ?: 0}/${last?.total ?: 0})"
                }
                _chapterBannerMessage.value = summary
                MangaTranslationService.stop(appContext)
                finishTranslationNotification(
                    appContext,
                    appContext.stringResource(MR.strings.zenyomi_translation_complete),
                    summary,
                )
            } catch (e: CancellationException) {
                _chapterBannerMessage.value = appContext.stringResource(MR.strings.zenyomi_translation_cancelled)
                MangaTranslationService.stop(appContext)
                runCatching { appContext.cancelNotification(Notifications.ID_TRANSLATE_CHAPTER_PROGRESS) }
                throw e
            } finally {
                val thisJob = currentCoroutineContext()[Job]
                if (chapterJob == thisJob) {
                    MangaTranslationService.stop(appContext)
                    chapterPaused = false
                    _chapterTranslationState.value = null
                }
            }
        }
    }

    fun pauseChapterTranslation(context: Context? = null) {
        val current = _chapterTranslationState.value ?: return
        chapterPaused = true
        val updated = current.copy(isPaused = true)
        _chapterTranslationState.value = updated
        val ctx = context?.applicationContext ?: lastAppContext
        if (ctx != null) {
            updateTranslationNotification(ctx, updated)
            chapterScope.launch(Dispatchers.Main) {
                ctx.toast(ctx.stringResource(MR.strings.zenyomi_translation_paused))
            }
        }
    }

    fun resumeChapterTranslation(context: Context? = null) {
        val current = _chapterTranslationState.value ?: return
        chapterPaused = false
        val updated = current.copy(isPaused = false)
        _chapterTranslationState.value = updated
        val ctx = context?.applicationContext ?: lastAppContext
        if (ctx != null) {
            updateTranslationNotification(ctx, updated)
            chapterScope.launch(Dispatchers.Main) {
                ctx.toast(ctx.stringResource(MR.strings.zenyomi_translation_resumed))
            }
        }
    }

    fun cancelChapterTranslation(context: Context? = null) {
        chapterPaused = false
        synchronized(pendingAutoTasks) {
            pendingAutoTasks.clear()
        }
        chapterJob?.cancel()
        chapterJob = null
        val ctx = context?.applicationContext ?: lastAppContext
        if (ctx != null) {
            runCatching { ctx.cancelNotification(Notifications.ID_TRANSLATE_CHAPTER_PROGRESS) }
            chapterScope.launch(Dispatchers.Main) {
                ctx.toast(ctx.stringResource(MR.strings.zenyomi_translation_cancelled))
            }
        }
    }

    fun clearChapterBannerMessage() {
        _chapterBannerMessage.value = null
    }

    suspend fun translateChapter(
        context: Context,
        pages: List<ReaderPage>,
        script: OcrScript,
        targetLang: String,
        client: OkHttpClient,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): Int = withContext(Dispatchers.IO) {
        val total = pages.size
        var done = 0
        var translatedCount = 0
        onProgress(0, total)
        for (page in pages) {
            currentCoroutineContext().ensureActive()
            val key = pageKey(page)
            if (getCachedForPage(context, key) == null) {
                runCatching {
                    translatePage(context, page, script, targetLang, client)
                    translatedCount++
                }
            } else {
                translatedCount++
            }
            done++
            onProgress(done, total)
        }
        translatedCount
    }

    private fun readPageBytesOrNull(page: ReaderPage): ByteArray? {
        val streamFn = page.stream ?: return null
        return runCatching {
            streamFn().use { it.readBytes() }
        }.getOrNull()?.takeIf { it.isNotEmpty() }
    }

    private suspend fun loadPageBytes(page: ReaderPage): ByteArray = coroutineScope {
        readPageBytesOrNull(page)?.let { return@coroutineScope it }

        val loader = page.chapter.pageLoader
        if (loader != null) {
            // HttpPageLoader.loadPage() suspends until cancelled and re-queues pages
            // whose cached file in chapter_disk_cache was evicted.
            val loadJob = launch {
                runCatching { loader.loadPage(page) }
            }
            try {
                withTimeoutOrNull(15_000L) {
                    page.statusFlow.first { status ->
                        status == Page.State.ERROR ||
                            (status == Page.State.READY && readPageBytesOrNull(page) != null)
                    }
                }
            } finally {
                loadJob.cancel()
            }
        }

        readPageBytesOrNull(page)
            ?: throw IllegalStateException("Page image is not available yet; please reload the page and try again")
    }

    private fun decodePageBitmap(bytes: ByteArray): Bitmap {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
        var sampleSize = 1
        if (boundsOpts.outWidth > 0 && boundsOpts.outHeight > 0) {
            val totalPixels = boundsOpts.outWidth.toLong() * boundsOpts.outHeight.toLong()
            while (totalPixels / (sampleSize.toLong() * sampleSize.toLong()) > MAX_DECODE_PIXELS) {
                sampleSize *= 2
            }
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)?.let { return it }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                val source = android.graphics.ImageDecoder.createSource(ByteBuffer.wrap(bytes))
                android.graphics.ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = true
                    val pixels = info.size.width.toLong() * info.size.height.toLong()
                    if (pixels > MAX_DECODE_PIXELS) {
                        val scale = kotlin.math.sqrt(MAX_DECODE_PIXELS.toDouble() / pixels.toDouble())
                        decoder.setTargetSize(
                            (info.size.width * scale).toInt().coerceAtLeast(1),
                            (info.size.height * scale).toInt().coerceAtLeast(1),
                        )
                    }
                }
            }.getOrNull()?.let { return it }
        }

        val decoder = bytes.inputStream().use { stream ->
            ImageDecoder.newInstance(stream)
        }
        if (decoder != null) {
            try {
                if (decoder.width > 0 && decoder.height > 0) {
                    val pixels = decoder.width.toLong() * decoder.height.toLong()
                    var fallbackSample = 1
                    while (pixels / (fallbackSample.toLong() * fallbackSample.toLong()) > MAX_DECODE_PIXELS) {
                        fallbackSample *= 2
                    }
                    decoder.decode(sampleSize = fallbackSample)?.let { return it }
                }
            } finally {
                decoder.recycle()
            }
        }
        throw IllegalStateException("Unable to decode page image")
    }

    suspend fun translatePage(
        context: Context,
        page: ReaderPage,
        script: OcrScript,
        targetLang: String,
        client: OkHttpClient,
    ): PageTranslationResult = withContext(Dispatchers.IO) {
        val key = pageKey(page)
        val chapterId = page.chapter.chapter.id ?: 0L
        _translatingPages.update { it + key }
        try {
            val bytes = loadPageBytes(page)

            val bitmap = decodePageBitmap(bytes)

            val imgW = bitmap.width
            val imgH = bitmap.height

            val merged = try {
                val cachedScript = if (script == OcrScript.AUTO && chapterId > 0L) {
                    chapterDetectedScripts[chapterId]
                } else {
                    null
                }
                var (rawBlocks, detectedScript) = runOcrOnBitmapTiled(bitmap, script, preferredScript = cachedScript)
                if (rawBlocks.isEmpty() && cachedScript != null) {
                    val fallback = runOcrOnBitmapTiled(bitmap, OcrScript.AUTO, preferredScript = null)
                    rawBlocks = fallback.first
                    detectedScript = fallback.second
                }
                if (rawBlocks.isEmpty()) {
                    val emptyResult = PageTranslationResult(imgW, imgH, emptyList())
                    saveCache(context, key, emptyResult)
                    _translationsState.update { it + (key to emptyResult) }
                    return@withContext emptyResult
                }
                if (script == OcrScript.AUTO && chapterId > 0L && detectedScript != OcrScript.AUTO) {
                    chapterDetectedScripts[chapterId] = detectedScript
                }
                mergeOverlappingBlocks(rawBlocks, bitmap)
            } finally {
                bitmap.recycle()
            }
            val cleanedMerged = merged.map { block ->
                block.copy(originalText = deduplicateRepeatedText(block.originalText))
            }
            val translatedTexts = SubtitleTranslator.translateLinesBatch(
                client = client,
                texts = cleanedMerged.map { it.originalText },
                targetLang = targetLang,
            )

            val finalBlocks = cleanedMerged.mapIndexed { idx, block ->
                val rawTranslated = translatedTexts.getOrElse(idx) { block.originalText }
                block.copy(translatedText = deduplicateRepeatedText(rawTranslated))
            }

            val result = PageTranslationResult(imgW, imgH, finalBlocks)
            saveCache(context, key, result)
            _translationsState.update { it + (key to result) }
            _overlayVisible.value = true
            result
        } finally {
            _translatingPages.update { it - key }
        }
    }

    private fun createRecognizer(script: OcrScript): com.google.mlkit.vision.text.TextRecognizer {
        return TextRecognition.getClient(
            when (script) {
                OcrScript.JAPANESE -> JapaneseTextRecognizerOptions.Builder().build()
                OcrScript.KOREAN -> KoreanTextRecognizerOptions.Builder().build()
                OcrScript.CHINESE -> ChineseTextRecognizerOptions.Builder().build()
                OcrScript.LATIN, OcrScript.AUTO -> TextRecognizerOptions.DEFAULT_OPTIONS
            },
        )
    }

    private suspend fun runQuadrantPassOnBitmap(
        bitmap: Bitmap,
        script: OcrScript,
        includeStylized: Boolean = true,
    ): List<TranslatedPanelBlock> = coroutineScope {
        if (bitmap.width < 400 || bitmap.height < 400) return@coroutineScope emptyList()
        val recognizer = createRecognizer(script)
        try {
            val cols = 2
            val rows = if (bitmap.height > 2000) ((bitmap.height + 1199) / 1200).coerceAtLeast(2) else 2
            val overlapX = (bitmap.width * 0.15f).toInt().coerceAtLeast(60)
            val overlapY = ((bitmap.height / rows) * 0.15f).toInt().coerceAtLeast(60)
            val stepX = (bitmap.width / cols).coerceAtLeast(1)
            val stepY = (bitmap.height / rows).coerceAtLeast(1)

            val jobs = buildList {
                for (r in 0 until rows) {
                    val y0 = (r * stepY - if (r > 0) overlapY / 2 else 0).coerceIn(0, bitmap.height - 1)
                    val y1 = ((r + 1) * stepY + if (r < rows - 1) overlapY / 2 else 0).coerceIn(y0 + 1, bitmap.height)
                    for (c in 0 until cols) {
                        val x0 = (c * stepX - if (c > 0) overlapX / 2 else 0).coerceIn(0, bitmap.width - 1)
                        val x1 = ((c + 1) * stepX + if (c < cols - 1) overlapX / 2 else 0).coerceIn(x0 + 1, bitmap.width)
                        add(
                            async(Dispatchers.Default) {
                                ocrSemaphore.withPermit {
                                    val crop = Bitmap.createBitmap(bitmap, x0, y0, x1 - x0, y1 - y0)
                                    try {
                                        runTileBothPasses(
                                            recognizer = recognizer,
                                            tile = crop,
                                            fullBitmap = bitmap,
                                            xOffset = x0.toFloat(),
                                            yOffset = y0.toFloat(),
                                            includeStylized = includeStylized,
                                        )
                                    } finally {
                                        crop.recycle()
                                    }
                                }
                            },
                        )
                    }
                }
            }
            jobs.awaitAll().flatten()
        } finally {
            runCatching { recognizer.close() }
        }
    }

    private suspend fun runOcrOnBitmapTiled(
        bitmap: Bitmap,
        script: OcrScript,
        preferredScript: OcrScript? = null,
    ): Pair<List<TranslatedPanelBlock>, OcrScript> = coroutineScope {
        val scriptsToRun = when {
            script != OcrScript.AUTO -> listOf(script)
            preferredScript != null && preferredScript != OcrScript.AUTO ->
                listOf(preferredScript, OcrScript.LATIN).distinct()
            else -> listOf(OcrScript.JAPANESE, OcrScript.KOREAN, OcrScript.CHINESE, OcrScript.LATIN)
        }

        val tileHeight = 1800
        val overlap = 200
        val allCandidatesByScript = scriptsToRun.map { s ->
            async(Dispatchers.Default) {
                val recognizer = createRecognizer(s)
                val blocks = mutableListOf<TranslatedPanelBlock>()
                try {
                    if (bitmap.height <= tileHeight + 200) {
                        ocrSemaphore.withPermit {
                            blocks.addAll(runTileBothPasses(recognizer, bitmap, bitmap, yOffset = 0f))
                        }
                    } else {
                        var y = 0
                        while (y < bitmap.height) {
                            val h = min(tileHeight, bitmap.height - y)
                            ocrSemaphore.withPermit {
                                val tile = Bitmap.createBitmap(bitmap, 0, y, bitmap.width, h)
                                try {
                                    blocks.addAll(runTileBothPasses(recognizer, tile, bitmap, yOffset = y.toFloat()))
                                } finally {
                                    tile.recycle()
                                }
                            }
                            if (y + h >= bitmap.height) break
                            y += (tileHeight - overlap)
                        }
                    }
                } finally {
                    runCatching { recognizer.close() }
                }
                s to blocks
            }
        }.awaitAll().toMap()

        if (script != OcrScript.AUTO) {
            val baseBlocks = allCandidatesByScript[script].orEmpty()
            val needsQuadrants = baseBlocks.size <= 2 || bitmap.width >= 900 || bitmap.height >= 1400
            val combined = if (needsQuadrants) {
                baseBlocks + runQuadrantPassOnBitmap(bitmap, script, includeStylized = baseBlocks.isEmpty())
            } else {
                baseBlocks
            }
            return@coroutineScope deduplicateTileBlocks(combined) to script
        }

        // In AUTO mode, pick the script that detected the most characters/blocks,
        // run an overlapping 2x2 quadrant pass on it only when needed (sparse/no blocks or large page),
        // and include non-overlapping Latin blocks when present.
        val bestEntry = allCandidatesByScript.maxByOrNull { (_, blocks) ->
            blocks.sumOf { it.originalText.length }
        }
        val bestScript = bestEntry?.key ?: (preferredScript ?: OcrScript.LATIN)
        val bestBaseBlocks = bestEntry?.value.orEmpty()
        val needsBestQuadrants = bestBaseBlocks.size <= 2 || bitmap.width >= 900 || bitmap.height >= 1400

        val primaryDeferred = async(Dispatchers.Default) {
            val combined = if (needsBestQuadrants) {
                bestBaseBlocks + runQuadrantPassOnBitmap(
                    bitmap,
                    bestScript,
                    includeStylized = bestBaseBlocks.isEmpty(),
                )
            } else {
                bestBaseBlocks
            }
            deduplicateTileBlocks(combined).toMutableList()
        }

        val latinBaseBlocks = allCandidatesByScript[OcrScript.LATIN].orEmpty()
        val latinDeferred = if (bestScript != OcrScript.LATIN && (latinBaseBlocks.isNotEmpty() || bestBaseBlocks.isEmpty())) {
            async(Dispatchers.Default) {
                val latinCombined = if (latinBaseBlocks.isEmpty() && bestBaseBlocks.isEmpty()) {
                    latinBaseBlocks + runQuadrantPassOnBitmap(bitmap, OcrScript.LATIN, includeStylized = true)
                } else {
                    latinBaseBlocks
                }
                deduplicateTileBlocks(latinCombined)
            }
        } else {
            null
        }
        val primary = primaryDeferred.await()
        if (latinDeferred != null) {
            val latinBlocks = latinDeferred.await()
            for (lb in latinBlocks) {
                val overlapsPrimary = primary.any { p ->
                    p.x < (lb.x + lb.width) && (p.x + p.width) > lb.x &&
                        p.y < (lb.y + lb.height) && (p.y + p.height) > lb.y
                }
                if (!overlapsPrimary) {
                    primary.add(lb)
                }
            }
        }
        val resolvedScript = if (primary.isEmpty()) OcrScript.AUTO else bestScript
        primary to resolvedScript
    }

    private fun runTileBothPasses(
        recognizer: com.google.mlkit.vision.text.TextRecognizer,
        tile: Bitmap,
        fullBitmap: Bitmap,
        xOffset: Float = 0f,
        yOffset: Float,
        includeStylized: Boolean = true,
    ): List<TranslatedPanelBlock> {
        val normalBlocks = run {
            val (ocrBmp, invScale, ownsBmp) = prepareTileForOcr(tile, invert = false)
            try {
                val vt = runCatching {
                    Tasks.await(recognizer.process(InputImage.fromBitmap(ocrBmp, 0)), 15, TimeUnit.SECONDS)
                }.getOrNull() ?: return@run emptyList()
                extractBlocksFromVisionText(vt, fullBitmap, xOffset = xOffset, yOffset = yOffset, invScale = invScale, isInverted = false)
            } finally {
                if (ownsBmp) ocrBmp.recycle()
            }
        }
        val invertedBlocks = run {
            val (invBmp, invScale, ownsBmp) = prepareTileForOcr(tile, invert = true)
            try {
                val vt = runCatching {
                    Tasks.await(recognizer.process(InputImage.fromBitmap(invBmp, 0)), 15, TimeUnit.SECONDS)
                }.getOrNull() ?: return@run emptyList()
                extractBlocksFromVisionText(vt, fullBitmap, xOffset = xOffset, yOffset = yOffset, invScale = invScale, isInverted = true)
            } finally {
                if (ownsBmp) invBmp.recycle()
            }
        }
        val stylizedBlocks = if (includeStylized) {
            run {
                val (styBmp, invScale, ownsBmp) = prepareTileForOcr(tile, invert = false, highContrast = true)
                try {
                    val vt = runCatching {
                        Tasks.await(recognizer.process(InputImage.fromBitmap(styBmp, 0)), 15, TimeUnit.SECONDS)
                    }.getOrNull() ?: return@run emptyList()
                    extractBlocksFromVisionText(vt, fullBitmap, xOffset = xOffset, yOffset = yOffset, invScale = invScale, isInverted = false)
                } finally {
                    if (ownsBmp) styBmp.recycle()
                }
            }
        } else {
            emptyList()
        }
        val combined = normalBlocks.toMutableList()
        fun addNonOverlapping(candidates: List<TranslatedPanelBlock>) {
            for (cand in candidates) {
                val overlapsExisting = combined.any { existing ->
                    val ix = max(existing.x, cand.x)
                    val iy = max(existing.y, cand.y)
                    val ir = min(existing.x + existing.width, cand.x + cand.width)
                    val ibot = min(existing.y + existing.height, cand.y + cand.height)
                    if (ir <= ix || ibot <= iy) return@any false
                    val interArea = (ir - ix) * (ibot - iy)
                    val minArea = min(existing.width * existing.height, cand.width * cand.height).coerceAtLeast(1f)
                    interArea / minArea > 0.3f
                }
                if (!overlapsExisting && cand.originalText.length >= 2) {
                    combined.add(cand)
                }
            }
        }
        addNonOverlapping(invertedBlocks)
        addNonOverlapping(stylizedBlocks)
        return combined
    }

    private fun prepareTileForOcr(
        source: Bitmap,
        invert: Boolean = false,
        highContrast: Boolean = false,
    ): Triple<Bitmap, Float, Boolean> {
        val scale = if (source.width < 1200) {
            (1800f / source.width.coerceAtLeast(1)).coerceIn(1.35f, 2.4f)
        } else {
            1f
        }
        val targetW = (source.width * scale).toInt().coerceAtLeast(1)
        val targetH = (source.height * scale).toInt().coerceAtLeast(1)
        val out = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val cm = when {
            invert -> {
                val contrast = 1.25f
                val translate = (0.5f * contrast + 0.5f) * 255f
                ColorMatrix(
                    floatArrayOf(
                        -contrast, 0f, 0f, 0f, translate,
                        0f, -contrast, 0f, 0f, translate,
                        0f, 0f, -contrast, 0f, translate,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                )
            }
            highContrast -> {
                val gray = ColorMatrix().apply { setSaturation(0f) }
                val contrast = 1.55f
                val translate = (-0.5f * contrast + 0.5f) * 255f
                val boost = ColorMatrix(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, translate,
                        0f, contrast, 0f, 0f, translate,
                        0f, 0f, contrast, 0f, translate,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                )
                gray.postConcat(boost)
                gray
            }
            else -> {
                val contrast = 1.2f
                val translate = (-0.5f * contrast + 0.5f) * 255f
                ColorMatrix(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, translate,
                        0f, contrast, 0f, 0f, translate,
                        0f, 0f, contrast, 0f, translate,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                )
            }
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(cm)
        }
        canvas.drawBitmap(
            source,
            android.graphics.Rect(0, 0, source.width, source.height),
            android.graphics.Rect(0, 0, targetW, targetH),
            paint,
        )
        return Triple(out, 1f / scale, true)
    }

    private fun extractBlocksFromVisionText(
        visionText: Text,
        sourceBitmap: Bitmap,
        xOffset: Float = 0f,
        yOffset: Float,
        invScale: Float = 1f,
        isInverted: Boolean = false,
    ): List<TranslatedPanelBlock> {
        val out = mutableListOf<TranslatedPanelBlock>()
        for (block in visionText.textBlocks) {
            val box = block.boundingBox ?: continue
            if (box.width() <= 4 || box.height() <= 4) continue

            val lines = block.lines
            val isVerticalBlock = box.height() > box.width() * 1.15f && containsCjk(block.text)

            if (lines.size >= 2 && !isVerticalBlock) {
                val lineRects = lines.mapNotNull { line ->
                    val lb = line.boundingBox ?: return@mapNotNull null
                    val txt = line.text.trim()
                    if (txt.isBlank()) return@mapNotNull null
                    Triple(
                        line,
                        android.graphics.RectF(
                            lb.left * invScale + xOffset,
                            lb.top * invScale + yOffset,
                            lb.right * invScale + xOffset,
                            lb.bottom * invScale + yOffset,
                        ),
                        txt,
                    )
                }
                if (lineRects.isEmpty()) continue
                val heights = lineRects.map { it.second.height() }.sorted()
                val medianH = heights[heights.size / 2].coerceAtLeast(8f)

                val n = lineRects.size
                val visited = BooleanArray(n)
                for (i in 0 until n) {
                    if (visited[i]) continue
                    val clusterIndices = mutableListOf(i)
                    visited[i] = true
                    var qIdx = 0
                    while (qIdx < clusterIndices.size) {
                        val cur = lineRects[clusterIndices[qIdx++]].second
                        for (j in 0 until n) {
                            if (visited[j]) continue
                            val cand = lineRects[j].second
                            val horizOverlap = min(cur.right, cand.right) - max(cur.left, cand.left)
                            val horizGap = max(0f, -horizOverlap)
                            val sideBySideSeparated = horizOverlap <= 0f && (
                                horizGap > medianH * 1.5f ||
                                    (!isInverted && hasDarkBorderBetween(sourceBitmap, cur, cand))
                                )
                            if (!sideBySideSeparated) {
                                visited[j] = true
                                clusterIndices.add(j)
                            }
                        }
                    }
                    val clusterItems = clusterIndices.map { lineRects[it] }
                        .sortedBy { it.second.top }
                    val minX = clusterItems.minOf { it.second.left }
                    val minY = clusterItems.minOf { it.second.top }
                    val maxX = clusterItems.maxOf { it.second.right }
                    val maxY = clusterItems.maxOf { it.second.bottom }
                    val joined = clusterItems.joinToString(" ") { it.third }.trim()
                    if (joined.isNotBlank()) {
                        out.add(
                            TranslatedPanelBlock(
                                x = minX,
                                y = minY,
                                width = (maxX - minX).coerceAtLeast(8f),
                                height = (maxY - minY).coerceAtLeast(8f),
                                angle = clusterItems.first().first.angle,
                                originalText = joined,
                                translatedText = "",
                            ),
                        )
                    }
                }
                continue
            }

            val cleaned = if (lines.size >= 2) {
                val thicknesses = lines.mapNotNull { line ->
                    line.boundingBox?.let { min(it.width(), it.height()).toFloat() }
                }.sorted()
                val refThickness = thicknesses.getOrElse((thicknesses.size * 3) / 4) { 0f }
                val filteredLines = lines.filter { line ->
                    val lb = line.boundingBox ?: return@filter true
                    min(lb.width(), lb.height()) >= refThickness * 0.45f
                }.ifEmpty { lines }

                val orderedLines = if (isVerticalBlock) {
                    filteredLines.sortedWith(
                        compareByDescending<Text.Line> { it.boundingBox?.centerX() ?: 0 }
                            .thenBy { it.boundingBox?.top ?: 0 },
                    )
                } else {
                    filteredLines
                }
                orderedLines.joinToString(" ") { it.text.trim() }.trim()
            } else {
                block.text.replace("\n", " ").trim()
            }

            if (cleaned.isBlank()) continue
            val firstLine = lines.firstOrNull()
            val angle = firstLine?.angle ?: 0f
            out.add(
                TranslatedPanelBlock(
                    x = box.left.toFloat() * invScale + xOffset,
                    y = box.top.toFloat() * invScale + yOffset,
                    width = box.width().toFloat() * invScale,
                    height = box.height().toFloat() * invScale,
                    angle = angle,
                    originalText = cleaned,
                    translatedText = "",
                ),
            )
        }
        return out
    }

    private fun hasDarkBorderBetween(
        bitmap: Bitmap,
        r1: android.graphics.RectF,
        r2: android.graphics.RectF,
    ): Boolean {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 4 || h <= 4) return false

        val overlapYTop = max(r1.top, r2.top).toInt().coerceIn(0, h - 1)
        val overlapYBottom = min(r1.bottom, r2.bottom).toInt().coerceIn(0, h - 1)
        val rawGapStart = min(r1.right, r2.right).toInt().coerceIn(0, w - 1)
        val rawGapEnd = max(r1.left, r2.left).toInt().coerceIn(0, w - 1)
        val gapXStart = (rawGapStart + 2).coerceAtMost(rawGapEnd)
        val gapXEnd = (rawGapEnd - 2).coerceAtLeast(gapXStart)

        if (overlapYBottom - overlapYTop >= 12 && (rawGapEnd - rawGapStart) in 4..120 && gapXEnd >= gapXStart) {
            val stepY = ((overlapYBottom - overlapYTop) / 12).coerceAtLeast(1)
            var darkRows = 0
            var totalRows = 0
            var y = overlapYTop
            while (y <= overlapYBottom) {
                var rowHasDark = false
                for (x in gapXStart..gapXEnd step 2) {
                    val px = bitmap.getPixel(x, y)
                    val lum = (android.graphics.Color.red(px) * 3 +
                        android.graphics.Color.green(px) * 6 +
                        android.graphics.Color.blue(px)) / 10
                    if (lum < 110) {
                        rowHasDark = true
                        break
                    }
                }
                if (rowHasDark) darkRows++
                totalRows++
                y += stepY
            }
            if (totalRows > 0 && darkRows.toFloat() / totalRows >= 0.6f) return true
        }

        val overlapXLeft = max(r1.left, r2.left).toInt().coerceIn(0, w - 1)
        val overlapXRight = min(r1.right, r2.right).toInt().coerceIn(0, w - 1)
        val rawGapYStart = min(r1.bottom, r2.bottom).toInt().coerceIn(0, h - 1)
        val rawGapYEnd = max(r1.top, r2.top).toInt().coerceIn(0, h - 1)
        val gapYStart = (rawGapYStart + 2).coerceAtMost(rawGapYEnd)
        val gapYEnd = (rawGapYEnd - 2).coerceAtLeast(gapYStart)

        if (overlapXRight - overlapXLeft >= 12 && (rawGapYEnd - rawGapYStart) in 4..90 && gapYEnd >= gapYStart) {
            val stepX = ((overlapXRight - overlapXLeft) / 12).coerceAtLeast(1)
            var darkCols = 0
            var totalCols = 0
            var x = overlapXLeft
            while (x <= overlapXRight) {
                var colHasDark = false
                for (y in gapYStart..gapYEnd step 2) {
                    val px = bitmap.getPixel(x, y)
                    val lum = (android.graphics.Color.red(px) * 3 +
                        android.graphics.Color.green(px) * 6 +
                        android.graphics.Color.blue(px)) / 10
                    if (lum < 110) {
                        colHasDark = true
                        break
                    }
                }
                if (colHasDark) darkCols++
                totalCols++
                x += stepX
            }
            if (totalCols > 0 && darkCols.toFloat() / totalCols >= 0.6f) return true
        }

        return false
    }

    private fun normalizeForComparison(text: String): String {
        return text.lowercase()
            .replace(Regex("[\\p{Punct}\\p{IsPunctuation}\\s]+"), " ")
            .trim()
    }

    private fun textsAreSimilar(a: String, b: String): Boolean {
        val normA = normalizeForComparison(a)
        val normB = normalizeForComparison(b)
        if (normA.isEmpty() || normB.isEmpty()) return false
        if (normA == normB || normA.contains(normB) || normB.contains(normA)) return true
        val tokensA = normA.split(' ').filter { it.isNotEmpty() }.toSet()
        val tokensB = normB.split(' ').filter { it.isNotEmpty() }.toSet()
        if (tokensA.isEmpty() || tokensB.isEmpty()) return false
        val intersection = tokensA.intersect(tokensB).size.toFloat()
        val union = tokensA.union(tokensB).size.coerceAtLeast(1).toFloat()
        return (intersection / union) >= 0.72f
    }

    private fun mergeTextWithoutDuplication(first: String, second: String): String {
        val a = first.trim()
        val b = second.trim()
        if (a.isEmpty()) return b
        if (b.isEmpty()) return a
        val normA = normalizeForComparison(a)
        val normB = normalizeForComparison(b)
        if (normA == normB || normA.contains(normB)) return a
        if (normB.contains(normA)) return b
        if (textsAreSimilar(a, b)) return if (a.length >= b.length) a else b
        return "$a $b"
    }

    private fun deduplicateRepeatedText(text: String): String {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return trimmed

        // Split by lines or sentence boundaries and remove duplicate consecutive/repeated segments
        val parts = trimmed.split(Regex("(?<=[.!?\n؟。！？])\\s+|\\n+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (parts.size > 1) {
            val kept = mutableListOf<String>()
            for (part in parts) {
                val isDup = kept.any { existing -> textsAreSimilar(existing, part) }
                if (!isDup) {
                    kept.add(part)
                }
            }
            return kept.joinToString(" ")
        }

        // Handle unpunctuated exact/near half-string repetition: "hello world hello world"
        val words = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.size >= 4 && words.size % 2 == 0) {
            val half = words.size / 2
            val firstHalf = words.subList(0, half).joinToString(" ")
            val secondHalf = words.subList(half, words.size).joinToString(" ")
            if (textsAreSimilar(firstHalf, secondHalf)) {
                return firstHalf
            }
        }
        return trimmed
    }

    private fun deduplicateTileBlocks(blocks: List<TranslatedPanelBlock>): List<TranslatedPanelBlock> {
        val result = mutableListOf<TranslatedPanelBlock>()
        for (b in blocks) {
            val dupIdx = result.indexOfFirst { existing ->
                val ix = max(existing.x, b.x)
                val iy = max(existing.y, b.y)
                val ir = min(existing.x + existing.width, b.x + b.width)
                val ib = min(existing.y + existing.height, b.y + b.height)
                if (ir <= ix || ib <= iy) return@indexOfFirst false
                val interArea = (ir - ix) * (ib - iy)
                val minArea = min(existing.width * existing.height, b.width * b.height).coerceAtLeast(1f)
                val ratio = interArea / minArea
                ratio > 0.5f || (ratio > 0.25f && textsAreSimilar(existing.originalText, b.originalText))
            }
            if (dupIdx == -1) {
                result.add(b)
            } else if (b.originalText.length > result[dupIdx].originalText.length) {
                result[dupIdx] = b
            }
        }
        return result
    }

    private fun containsCjk(text: String): Boolean {
        return text.any { ch ->
            val code = ch.code
            (code in 0x3040..0x30FF) || (code in 0x4E00..0x9FFF) || (code in 0xAC00..0xD7AF)
        }
    }

    private fun mergeOverlappingBlocks(
        blocks: List<TranslatedPanelBlock>,
        bitmap: Bitmap,
    ): List<TranslatedPanelBlock> {
        var currentList = blocks.toMutableList()
        var mergedAny = true
        while (mergedAny) {
            mergedAny = false
            val nextList = mutableListOf<TranslatedPanelBlock>()
            for (current in currentList) {
                val curRect = android.graphics.RectF(
                    current.x,
                    current.y,
                    current.x + current.width,
                    current.y + current.height,
                )
                val idx = nextList.indexOfLast { existing ->
                    if (abs(existing.angle - current.angle) >= 15f) return@indexOfLast false
                    val exRect = android.graphics.RectF(
                        existing.x,
                        existing.y,
                        existing.x + existing.width,
                        existing.y + existing.height,
                    )
                    if (hasDarkBorderBetween(bitmap, exRect, curRect)) return@indexOfLast false

                    val directOverlap = existing.x < (current.x + current.width + 2f) &&
                        (existing.x + existing.width + 2f) > current.x &&
                        existing.y < (current.y + current.height + 2f) &&
                        (existing.y + existing.height + 2f) > current.y
                    if (directOverlap) return@indexOfLast true

                    // Merge vertically stacked horizontal lines inside the same speech bubble
                    val overlapX = min(existing.x + existing.width, current.x + current.width) - max(existing.x, current.x)
                    val minW = min(existing.width, current.width).coerceAtLeast(1f)
                    val exCenterX = existing.x + existing.width / 2f
                    val curCenterX = current.x + current.width / 2f
                    val centersAligned = (exCenterX in current.x..(current.x + current.width)) ||
                        (curCenterX in existing.x..(existing.x + existing.width))
                    val gapY = max(0f, max(existing.y, current.y) - min(existing.y + existing.height, current.y + current.height))
                    val maxLineGapY = max(min(existing.height, current.height) * 1.5f, 36f).coerceAtMost(70f)
                    if ((overlapX / minW >= 0.30f || centersAligned) && gapY <= maxLineGapY) {
                        return@indexOfLast true
                    }

                    // Merge adjacent vertical Japanese/CJK columns inside the same speech bubble
                    val bothVerticalOrCjk = (existing.height > existing.width * 1.15f && current.height > current.width * 1.15f) ||
                        (containsCjk(existing.originalText) && containsCjk(current.originalText))
                    if (!bothVerticalOrCjk) return@indexOfLast false

                    val overlapY = min(existing.y + existing.height, current.y + current.height) - max(existing.y, current.y)
                    val minH = min(existing.height, current.height).coerceAtLeast(1f)
                    val gapX = max(0f, max(existing.x, current.x) - min(existing.x + existing.width, current.x + current.width))
                    val maxColGap = max(existing.width, current.width).coerceIn(22f, 54f) * 1.15f
                    (overlapY / minH) > 0.35f && gapX <= maxColGap
                }
                if (idx != -1) {
                    val r1 = nextList[idx]
                    val minX = min(r1.x, current.x)
                    val minY = min(r1.y, current.y)
                    val maxX = max(r1.x + r1.width, current.x + current.width)
                    val maxY = max(r1.y + r1.height, current.y + current.height)
                    val isRtlCjk = containsCjk(r1.originalText) || containsCjk(current.originalText)
                    val overlapY = min(r1.y + r1.height, current.y + current.height) - max(r1.y, current.y)
                    val joinedText = if (isRtlCjk && overlapY > 0f) {
                        if (r1.x >= current.x) {
                            mergeTextWithoutDuplication(r1.originalText, current.originalText)
                        } else {
                            mergeTextWithoutDuplication(current.originalText, r1.originalText)
                        }
                    } else {
                        if (r1.y <= current.y) {
                            mergeTextWithoutDuplication(r1.originalText, current.originalText)
                        } else {
                            mergeTextWithoutDuplication(current.originalText, r1.originalText)
                        }
                    }.trim()
                    nextList[idx] = r1.copy(
                        x = minX,
                        y = minY,
                        width = maxX - minX,
                        height = maxY - minY,
                        angle = (r1.angle + current.angle) / 2f,
                        originalText = joinedText,
                    )
                    mergedAny = true
                } else {
                    nextList.add(current)
                }
            }
            currentList = nextList
        }
        return currentList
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
            val parts = key.split('_')
            if (parts.size == 2) {
                val chId = parts[0].toLongOrNull()
                val pIdx = parts[1].toIntOrNull()
                if (chId != null && pIdx != null) {
                    updateChapterMeta(context, chId, pageIndex = pIdx)
                }
            }
        }
    }

    private fun cacheFile(context: Context, key: String): File {
        val dir = File(context.filesDir, "translated_manga").apply { mkdirs() }
        val digest = MessageDigest.getInstance("MD5").digest(key.toByteArray())
            .joinToString("") { "%02x".format(it) }
        return File(dir, "$digest.json")
    }

    data class TranslatedCbzExportResult(
        val exportedFile: UniFile?,
        val bakedPages: Int,
        val totalPages: Int,
    )

    fun bakeTranslationsIntoBitmap(
        sourceBitmap: Bitmap,
        result: PageTranslationResult,
        theme: String = _overlayTheme.value,
        alpha: Int = _overlayAlpha.value,
    ): Bitmap {
        val out = sourceBitmap.copy(Bitmap.Config.ARGB_8888, true)
        if (result.blocks.isEmpty()) return out

        val canvas = Canvas(out)
        val clampedAlpha = alpha.coerceIn(100, 255)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)

        if (theme == "dark") {
            bgPaint.color = Color.argb(clampedAlpha, 22, 22, 26)
            borderPaint.color = Color.argb(clampedAlpha.coerceAtLeast(160), 90, 90, 100)
            textPaint.color = Color.WHITE
        } else {
            bgPaint.color = Color.argb(clampedAlpha, 255, 255, 255)
            borderPaint.color = Color.argb(clampedAlpha.coerceAtLeast(160), 150, 150, 150)
            textPaint.color = Color.BLACK
        }

        val scaleX = if (result.imageWidth > 0) out.width.toFloat() / result.imageWidth else 1f
        val scaleY = if (result.imageHeight > 0) out.height.toFloat() / result.imageHeight else 1f
        val padPx = 6f * ((scaleX + scaleY) / 2f)
        val cornerRadius = 12f * ((scaleX + scaleY) / 2f)
        val rect = RectF()

        for (block in result.blocks) {
            if (block.translatedText.isBlank()) continue
            val left = block.x * scaleX - padPx
            val top = block.y * scaleY - padPx
            val right = (block.x + block.width) * scaleX + padPx
            val bottom = (block.y + block.height) * scaleY + padPx
            val boxW = (right - left).coerceAtLeast(24f)
            val boxH = (bottom - top).coerceAtLeast(20f)

            rect.set(left, top, left + boxW, top + boxH)
            canvas.drawRoundRect(rect, cornerRadius, cornerRadius, bgPaint)
            canvas.drawRoundRect(rect, cornerRadius, cornerRadius, borderPaint)

            val innerW = max(12f, boxW - 8f).toInt()
            val innerH = max(12f, boxH - 6f)

            var low = 8f
            var high = (56f * scaleY).coerceAtLeast(24f)
            var bestLayout: StaticLayout? = null
            while (high - low > 1f) {
                val mid = (low + high) / 2f
                textPaint.textSize = mid
                val layout = StaticLayout.Builder
                    .obtain(block.translatedText, 0, block.translatedText.length, textPaint, innerW)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .setIncludePad(false)
                    .build()
                if (layout.height <= innerH) {
                    bestLayout = layout
                    low = mid
                } else {
                    high = mid
                }
            }
            val finalLayout = bestLayout ?: run {
                textPaint.textSize = low
                StaticLayout.Builder
                    .obtain(block.translatedText, 0, block.translatedText.length, textPaint, innerW)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .setIncludePad(false)
                    .build()
            }
            val yOffset = top + ((boxH - finalLayout.height) / 2f).coerceAtLeast(2f)
            canvas.withTranslation(left + 4f, yOffset) {
                finalLayout.draw(this)
            }
        }
        return out
    }

    suspend fun exportTranslatedCbz(
        context: Context,
        manga: Manga,
        chapter: Chapter,
        source: MangaSource,
        downloadProvider: MangaDownloadProvider = Injekt.get(),
        storageManager: StorageManager = Injekt.get(),
    ): TranslatedCbzExportResult = withContext(Dispatchers.IO) {
        val chapterFile = downloadProvider.findChapterDir(
            chapterName = chapter.name,
            chapterScanlator = chapter.scanlator,
            mangaTitle = manga.title,
            source = source,
        ) ?: throw IllegalStateException("Downloaded chapter not found")

        val imageExtensions = setOf("jpg", "jpeg", "png", "webp", "gif", "avif", "jxl", "heif", "heic", "bmp")
        val imageEntries = mutableListOf<Pair<String, ByteArray>>()
        val otherEntries = mutableListOf<Pair<String, ByteArray>>()

        if (chapterFile.isFile) {
            ZipInputStream(chapterFile.openInputStream()).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val bytes = zis.readBytes()
                        val ext = entry.name.substringAfterLast('.', "").lowercase()
                        if (ext in imageExtensions) {
                            imageEntries.add(entry.name to bytes)
                        } else {
                            otherEntries.add(entry.name to bytes)
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        } else {
            chapterFile.listFiles()?.forEach { file ->
                if (file.isFile) {
                    val name = file.name ?: return@forEach
                    val bytes = file.openInputStream().use { it.readBytes() }
                    val ext = name.substringAfterLast('.', "").lowercase()
                    if (ext in imageExtensions) {
                        imageEntries.add(name to bytes)
                    } else {
                        otherEntries.add(name to bytes)
                    }
                }
            }
        }

        val numRegex = Regex("\\d+")
        imageEntries.sortBy { (name, _) ->
            numRegex.replace(name.lowercase()) { m -> m.value.padStart(8, '0') }
        }
        val chId = chapter.id
        var bakedPages = 0
        val processedImages = imageEntries.mapIndexed { idx, (name, bytes) ->
            val key = "${chId}_$idx"
            val cached = getCachedForPage(context, key)
            if (cached != null && cached.blocks.isNotEmpty()) {
                val exported = runCatching {
                    val decoded = decodePageBitmap(bytes)
                    val baked = bakeTranslationsIntoBitmap(decoded, cached)
                    if (decoded !== baked) {
                        decoded.recycle()
                    }
                    val baos = ByteArrayOutputStream()
                    baked.compress(Bitmap.CompressFormat.JPEG, 92, baos)
                    baked.recycle()
                    val baseName = name.substringBeforeLast('.', name)
                    "$baseName.jpg" to baos.toByteArray()
                }.getOrNull()
                if (exported != null) {
                    bakedPages++
                    exported
                } else {
                    name to bytes
                }
            } else {
                name to bytes
            }
        }

        if (bakedPages == 0) {
            return@withContext TranslatedCbzExportResult(
                exportedFile = null,
                bakedPages = 0,
                totalPages = imageEntries.size,
            )
        }

        val downloadsDir = storageManager.getDownloadsDirectory()
            ?: throw IllegalStateException("Downloads directory is not configured")
        val translatedRoot = downloadsDir.createDirectory("Translated")
            ?: throw IllegalStateException("Unable to create Translated directory")
        val mangaOutDir = translatedRoot.createDirectory(DiskUtil.buildValidFilename(manga.title))
            ?: throw IllegalStateException("Unable to create manga export directory")
        val chapterBase = downloadProvider.getChapterDirName(chapter.name, chapter.scanlator)
        val outName = "$chapterBase [Translated].cbz"
        mangaOutDir.findFile(outName)?.delete()
        val outFile = mangaOutDir.createFile(outName)
            ?: throw IllegalStateException("Unable to create exported CBZ file")

        ZipOutputStream(BufferedOutputStream(outFile.openOutputStream())).use { zos ->
            (processedImages + otherEntries).forEach { (entryName, bytes) ->
                zos.putNextEntry(ZipEntry(entryName))
                zos.write(bytes)
                zos.closeEntry()
            }
        }

        TranslatedCbzExportResult(
            exportedFile = outFile,
            bakedPages = bakedPages,
            totalPages = imageEntries.size,
        )
    }
}
