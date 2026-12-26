package xyz.zenyomi.desktop.ui.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import xyz.zenyomi.desktop.data.LocalAnimeEpisode

@Composable
fun DesktopPlayerScreen(
    seriesTitle: String,
    episode: LocalAnimeEpisode,
    onBack: () -> Unit,
) {
    val mpvPath = remember { DesktopPlayerController.findMpvExecutable() }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var startFullscreen by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val speedOptions = listOf(0.5f, 1.0f, 1.25f, 1.5f, 2.0f)

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(tonalElevation = 2.dp) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.padding(start = 8.dp)) {
                    Text(seriesTitle, style = MaterialTheme.typography.titleSmall)
                    Text(episode.title, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Card(modifier = Modifier.fillMaxWidth(0.75f)) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Text(
                        text = episode.title,
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "File: ${episode.path.toAbsolutePath()}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = if (mpvPath != null) {
                            "Backend: mpv ($mpvPath)"
                        } else {
                            "Backend: System default player (install mpv for speed & subtitle controls)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp),
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Playback Speed", style = MaterialTheme.typography.labelLarge)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 8.dp),
                    ) {
                        speedOptions.forEach { speed ->
                            FilterChip(
                                selected = playbackSpeed == speed,
                                onClick = { playbackSpeed = speed },
                                label = { Text("${speed}x") },
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 12.dp),
                    ) {
                        Checkbox(
                            checked = startFullscreen,
                            onCheckedChange = { startFullscreen = it },
                        )
                        Text("Start in fullscreen (mpv)")
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = {
                            val result = DesktopPlayerController.launchPlayback(
                                videoPath = episode.path,
                                speed = playbackSpeed,
                                fullscreen = startFullscreen,
                            )
                            statusMessage = result.fold(
                                onSuccess = { it },
                                onFailure = { "Error: ${it.message}" },
                            )
                        },
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Text("Play Video", modifier = Modifier.padding(start = 8.dp))
                    }

                    if (statusMessage != null) {
                        Text(
                            text = statusMessage.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                }
            }
        }
    }
}
