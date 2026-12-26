package xyz.zenyomi.desktop.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import javafx.application.Platform
import javafx.embed.swing.JFXPanel
import javafx.scene.Scene
import javafx.scene.layout.StackPane
import javafx.scene.media.Media
import javafx.scene.media.MediaPlayer
import javafx.scene.media.MediaView
import javafx.util.Duration
import xyz.zenyomi.desktop.data.LocalAnimeEpisode
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.io.path.extension

object DesktopPlayerRegistry {
    @Volatile
    private var activePlayer: MediaPlayer? = null

    fun register(player: MediaPlayer?) {
        activePlayer = player
    }

    fun disposeActivePlayer() {
        val player = activePlayer ?: return
        activePlayer = null
        if (Platform.isFxApplicationThread()) {
            runCatching {
                player.stop()
                player.dispose()
            }
        } else {
            val latch = CountDownLatch(1)
            runCatching {
                Platform.runLater {
                    runCatching {
                        player.stop()
                        player.dispose()
                    }
                    latch.countDown()
                }
                latch.await(500, TimeUnit.MILLISECONDS)
            }
        }
    }
}

@Composable
fun DesktopPlayerScreen(
    seriesTitle: String,
    episode: LocalAnimeEpisode,
    defaultSpeed: Float = 1.0f,
    isFullscreen: Boolean = false,
    onToggleFullscreen: () -> Unit = {},
    onBack: () -> Unit,
) {
    val mpvPath = remember { DesktopPlayerController.findMpvExecutable() }
    val vlcPath = remember { DesktopPlayerController.findVlcExecutable() }
    val ext = remember(episode) { episode.path.extension.lowercase(Locale.ROOT) }
    val supportsEmbedded = remember(ext) { ext in setOf("mp4", "m4v", "flv", "fxm") }

    var playbackSpeed by remember(defaultSpeed) { mutableFloatStateOf(defaultSpeed) }
    var isPlaying by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var volume by remember { mutableFloatStateOf(0.8f) }
    var currentSeconds by remember { mutableDoubleStateOf(0.0) }
    var totalSeconds by remember { mutableDoubleStateOf(0.0) }
    var mediaError by remember(episode) { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var playerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    val focusRequester = remember { FocusRequester() }

    val speedOptions = listOf(0.5f, 1.0f, 1.25f, 1.5f, 2.0f)

    fun togglePlayPause() {
        runCatching {
            Platform.runLater {
                val mp = playerRef ?: return@runLater
                if (mp.status == MediaPlayer.Status.PLAYING) {
                    mp.pause()
                } else {
                    mp.play()
                }
            }
        }
    }

    fun seekBy(deltaSeconds: Double) {
        runCatching {
            Platform.runLater {
                val mp = playerRef ?: return@runLater
                val target = (mp.currentTime.toSeconds() + deltaSeconds).coerceIn(0.0, totalSeconds.coerceAtLeast(0.0))
                mp.seek(Duration.seconds(target))
            }
        }
    }

    val jfxPanel = remember(episode, supportsEmbedded) {
        if (!supportsEmbedded) return@remember null
        runCatching { Platform.setImplicitExit(false) }
        JFXPanel().also { panel ->
            runCatching {
                Platform.runLater {
                    runCatching {
                        val media = Media(episode.path.toUri().toString())
                        val mp = MediaPlayer(media).apply {
                            isAutoPlay = true
                            rate = playbackSpeed.toDouble()
                            this.volume = volume.toDouble()
                            this.isMute = isMuted
                        }

                        mp.setOnReady {
                            totalSeconds = mp.totalDuration.toSeconds().takeIf { it.isFinite() && it > 0 } ?: 0.0
                            runCatching { mp.play() }
                        }
                        mp.statusProperty().addListener { _, _, newStatus ->
                            isPlaying = newStatus == MediaPlayer.Status.PLAYING
                        }
                        mp.currentTimeProperty().addListener { _, _, newTime ->
                            currentSeconds = newTime.toSeconds().takeIf { it.isFinite() && it >= 0 } ?: 0.0
                        }
                        mp.setOnError {
                            mediaError = mp.error?.message ?: "Embedded player cannot decode .$ext"
                        }

                        val mediaView = MediaView(mp).apply {
                            isPreserveRatio = true
                        }
                        val root = StackPane(mediaView).apply {
                            style = "-fx-background-color: black;"
                        }
                        mediaView.fitWidthProperty().bind(root.widthProperty())
                        mediaView.fitHeightProperty().bind(root.heightProperty())

                        playerRef = mp
                        DesktopPlayerRegistry.register(mp)
                        panel.scene = Scene(root)
                    }.onFailure { err ->
                        mediaError = err.message ?: "Failed to initialize embedded player"
                    }
                }
            }.onFailure { err ->
                mediaError = err.message ?: "JavaFX runtime unavailable"
            }
        }
    }

    DisposableEffect(episode) {
        onDispose {
            DesktopPlayerRegistry.disposeActivePlayer()
            playerRef = null
        }
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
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
                    Key.Spacebar -> {
                        togglePlayPause()
                        true
                    }
                    Key.DirectionRight -> {
                        seekBy(10.0)
                        true
                    }
                    Key.DirectionLeft -> {
                        seekBy(-10.0)
                        true
                    }
                    Key.M -> {
                        isMuted = !isMuted
                        runCatching { Platform.runLater { playerRef?.isMute = isMuted } }
                        true
                    }
                    Key.F -> {
                        onToggleFullscreen()
                        true
                    }
                    else -> false
                }
            },
    ) {
        Surface(tonalElevation = 2.dp) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Column(modifier = Modifier.padding(start = 8.dp)) {
                        Text(seriesTitle, style = MaterialTheme.typography.titleSmall)
                        Text(episode.title, style = MaterialTheme.typography.bodySmall)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (mpvPath != null) {
                        OutlinedButton(
                            shape = RoundedCornerShape(20.dp),
                            onClick = {
                                runCatching { Platform.runLater { playerRef?.pause() } }
                                val result = DesktopPlayerController.launchMpvPlayback(episode.path, playbackSpeed, isFullscreen)
                                statusMessage = result.fold(onSuccess = { it }, onFailure = { "Error: ${it.message}" })
                            },
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("mpv", modifier = Modifier.padding(start = 6.dp))
                        }
                    }
                    if (vlcPath != null) {
                        OutlinedButton(
                            shape = RoundedCornerShape(20.dp),
                            onClick = {
                                runCatching { Platform.runLater { playerRef?.pause() } }
                                val result = DesktopPlayerController.launchVlcPlayback(episode.path, playbackSpeed, isFullscreen)
                                statusMessage = result.fold(onSuccess = { it }, onFailure = { "Error: ${it.message}" })
                            },
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("VLC", modifier = Modifier.padding(start = 6.dp))
                        }
                    }
                    if (mpvPath == null && vlcPath == null) {
                        OutlinedButton(
                            shape = RoundedCornerShape(20.dp),
                            onClick = {
                                runCatching { Platform.runLater { playerRef?.pause() } }
                                val result = DesktopPlayerController.launchPlayback(episode.path, playbackSpeed, isFullscreen)
                                statusMessage = result.fold(onSuccess = { it }, onFailure = { "Error: ${it.message}" })
                            },
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("External Player", modifier = Modifier.padding(start = 6.dp))
                        }
                    }
                    IconButton(onClick = onToggleFullscreen) {
                        Icon(
                            imageVector = if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                            contentDescription = "Fullscreen",
                        )
                    }
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            if (jfxPanel != null && mediaError == null) {
                SwingPanel(
                    factory = { jfxPanel },
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Card(modifier = Modifier.fillMaxWidth(0.72f), shape = RoundedCornerShape(20.dp)) {
                    Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(episode.title, style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = mediaError
                                ?: "The embedded player natively supports H.264/AAC .mp4 / .m4v. For .$ext files (or ASS subtitles / multi-audio), install mpv in Setup or launch your default system player below.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                shape = RoundedCornerShape(20.dp),
                                onClick = {
                                    val result = DesktopPlayerController.launchPlayback(
                                        videoPath = episode.path,
                                        speed = playbackSpeed,
                                        fullscreen = isFullscreen,
                                    )
                                    statusMessage = result.fold(
                                        onSuccess = { it },
                                        onFailure = { "Error: ${it.message}" },
                                    )
                                },
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Text(
                                    text = when {
                                        mpvPath != null -> "Play in mpv"
                                        vlcPath != null -> "Play in VLC"
                                        else -> "Play in System Player"
                                    },
                                    modifier = Modifier.padding(start = 8.dp),
                                )
                            }
                            if (mpvPath != null && vlcPath != null) {
                                OutlinedButton(
                                    shape = RoundedCornerShape(20.dp),
                                    onClick = {
                                        val result = DesktopPlayerController.launchVlcPlayback(episode.path, playbackSpeed, isFullscreen)
                                        statusMessage = result.fold(onSuccess = { it }, onFailure = { "Error: ${it.message}" })
                                    },
                                ) {
                                    Text("Play in VLC")
                                }
                            }
                        }
                        if (statusMessage != null) {
                            Text(statusMessage.orEmpty(), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        if (jfxPanel != null && mediaError == null) {
            Surface(tonalElevation = 2.dp) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(formatTime(currentSeconds), style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = currentSeconds.toFloat().coerceIn(0f, totalSeconds.toFloat().coerceAtLeast(1f)),
                            onValueChange = { value ->
                                currentSeconds = value.toDouble()
                                runCatching { Platform.runLater { playerRef?.seek(Duration.seconds(value.toDouble())) } }
                            },
                            valueRange = 0f..totalSeconds.toFloat().coerceAtLeast(1f),
                            modifier = Modifier.weight(1f),
                        )
                        Text(formatTime(totalSeconds), style = MaterialTheme.typography.labelSmall)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { seekBy(-10.0) }) {
                                Icon(Icons.Default.Replay10, contentDescription = "Rewind 10s")
                            }
                            IconButton(onClick = { togglePlayPause() }) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                )
                            }
                            IconButton(onClick = { seekBy(10.0) }) {
                                Icon(Icons.Default.Forward10, contentDescription = "Forward 10s")
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            IconButton(
                                onClick = {
                                    isMuted = !isMuted
                                    runCatching { Platform.runLater { playerRef?.isMute = isMuted } }
                                },
                            ) {
                                Icon(
                                    imageVector = if (isMuted || volume == 0f) {
                                        Icons.AutoMirrored.Filled.VolumeOff
                                    } else {
                                        Icons.AutoMirrored.Filled.VolumeUp
                                    },
                                    contentDescription = "Mute",
                                )
                            }
                            Slider(
                                value = if (isMuted) 0f else volume,
                                onValueChange = {
                                    volume = it
                                    isMuted = it == 0f
                                    runCatching {
                                        Platform.runLater {
                                            playerRef?.volume = it.toDouble()
                                            playerRef?.isMute = isMuted
                                        }
                                    }
                                },
                                modifier = Modifier.width(100.dp),
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            speedOptions.forEach { speed ->
                                FilterChip(
                                    selected = playbackSpeed == speed,
                                    onClick = {
                                        playbackSpeed = speed
                                        runCatching { Platform.runLater { playerRef?.rate = speed.toDouble() } }
                                    },
                                    label = { Text("${speed}x") },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatTime(seconds: Double): String {
    if (!seconds.isFinite() || seconds < 0) return "00:00"
    val total = seconds.toInt()
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%02d:%02d", m, s)
    }
}
