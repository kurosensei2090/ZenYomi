package xyz.zenyomi.desktop.ui.reader

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image
import xyz.zenyomi.desktop.data.LocalLibraryScanner
import xyz.zenyomi.desktop.data.LocalMangaChapter

enum class ReaderMode(val label: String) {
    LTR("Left to Right"),
    RTL("Right to Left"),
    WEBTOON("Vertical / Webtoon"),
}

@Composable
fun DesktopReaderScreen(
    seriesTitle: String,
    chapter: LocalMangaChapter,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onBack: () -> Unit,
) {
    var pages by remember(chapter) { mutableStateOf<List<ImageBitmap>>(emptyList()) }
    var isLoading by remember(chapter) { mutableStateOf(true) }
    var errorMessage by remember(chapter) { mutableStateOf<String?>(null) }
    var currentPage by remember(chapter) { mutableIntStateOf(0) }
    var readerMode by remember { mutableStateOf(ReaderMode.RTL) }
    var zoomScale by remember { mutableFloatStateOf(1f) }

    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(chapter) {
        isLoading = true
        errorMessage = null
        try {
            val decoded = withContext(Dispatchers.IO) {
                LocalLibraryScanner.loadChapterPages(chapter).mapNotNull { bytes ->
                    runCatching { Image.makeFromEncoded(bytes).toComposeImageBitmap() }.getOrNull()
                }
            }
            pages = decoded
            currentPage = 0
        } catch (e: Exception) {
            errorMessage = e.message ?: "Failed to load chapter"
        } finally {
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    fun nextPage() {
        if (currentPage < pages.lastIndex) currentPage++
    }

    fun prevPage() {
        if (currentPage > 0) currentPage--
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.Escape -> {
                        onBack()
                        true
                    }
                    Key.F -> {
                        onToggleFullscreen()
                        true
                    }
                    Key.DirectionRight, Key.Spacebar -> {
                        if (readerMode == ReaderMode.RTL) prevPage() else nextPage()
                        true
                    }
                    Key.DirectionLeft -> {
                        if (readerMode == ReaderMode.RTL) nextPage() else prevPage()
                        true
                    }
                    Key.Equals, Key.NumPadAdd -> {
                        zoomScale = (zoomScale + 0.15f).coerceAtMost(3f)
                        true
                    }
                    Key.Minus, Key.NumPadSubtract -> {
                        zoomScale = (zoomScale - 0.15f).coerceAtLeast(0.5f)
                        true
                    }
                    else -> false
                }
            },
    ) {
        Surface(tonalElevation = 2.dp) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Column(modifier = Modifier.padding(start = 8.dp)) {
                        Text(seriesTitle, style = MaterialTheme.typography.titleSmall)
                        Text(chapter.title, style = MaterialTheme.typography.bodySmall)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    ReaderMode.entries.forEach { mode ->
                        FilterChip(
                            selected = readerMode == mode,
                            onClick = { readerMode = mode },
                            label = { Text(mode.label) },
                        )
                    }
                    IconButton(onClick = { zoomScale = (zoomScale - 0.15f).coerceAtLeast(0.5f) }) {
                        Icon(Icons.Default.ZoomOut, contentDescription = "Zoom out")
                    }
                    IconButton(onClick = { zoomScale = (zoomScale + 0.15f).coerceAtMost(3f) }) {
                        Icon(Icons.Default.ZoomIn, contentDescription = "Zoom in")
                    }
                    IconButton(onClick = onToggleFullscreen) {
                        Icon(
                            imageVector = if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                            contentDescription = "Toggle fullscreen",
                        )
                    }
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            when {
                isLoading -> CircularProgressIndicator()
                errorMessage != null -> Text(errorMessage.orEmpty(), color = MaterialTheme.colorScheme.error)
                pages.isEmpty() -> Text("No readable pages found in this chapter.", color = Color.White)
                readerMode == ReaderMode.WEBTOON -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        itemsIndexed(pages) { _, bitmap ->
                            Image(
                                bitmap = bitmap,
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth(0.75f * zoomScale.coerceAtMost(1.33f))
                                    .padding(vertical = 2.dp),
                            )
                        }
                    }
                }
                else -> {
                    val bitmap = pages.getOrNull(currentPage)
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = "Page ${currentPage + 1}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(scaleX = zoomScale, scaleY = zoomScale),
                        )
                    }
                }
            }
        }

        if (pages.isNotEmpty() && readerMode != ReaderMode.WEBTOON) {
            Surface(tonalElevation = 2.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    IconButton(onClick = { if (readerMode == ReaderMode.RTL) nextPage() else prevPage() }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous")
                    }
                    Text("${currentPage + 1} / ${pages.size}", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = currentPage.toFloat(),
                        onValueChange = { currentPage = it.toInt().coerceIn(0, pages.lastIndex) },
                        valueRange = 0f..pages.lastIndex.toFloat().coerceAtLeast(1f),
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { if (readerMode == ReaderMode.RTL) prevPage() else nextPage() }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next")
                    }
                }
            }
        }
    }
}
