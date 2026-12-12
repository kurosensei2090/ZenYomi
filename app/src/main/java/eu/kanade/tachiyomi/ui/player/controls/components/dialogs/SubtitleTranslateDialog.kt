package eu.kanade.tachiyomi.ui.player.controls.components.dialogs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.animesource.model.Track
import eu.kanade.tachiyomi.ui.player.utils.SubtitleTranslator
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun SubtitleTranslateDialog(
    initialTargetLang: String,
    sourceTracks: List<Track> = emptyList(),
    isTranslating: Boolean = false,
    progressDone: Int = 0,
    progressTotal: Int = 0,
    onConfirmFilePick: ((targetLang: String) -> Unit)? = null,
    onConfirmSourceTrack: ((track: Track, targetLang: String) -> Unit)? = null,
    onDismissRequest: () -> Unit,
) {
    var selectedLang by remember(initialTargetLang) {
        mutableStateOf(
            SubtitleTranslator.SUPPORTED_LANGUAGES.firstOrNull { it.code == initialTargetLang }?.code
                ?: SubtitleTranslator.SUPPORTED_LANGUAGES.first().code,
        )
    }
    var selectedTrackIndex by remember(sourceTracks) { mutableStateOf(0) }

    AlertDialog(
        onDismissRequest = { if (!isTranslating) onDismissRequest() },
        title = {
            Text(
                text = if (sourceTracks.isNotEmpty() && onConfirmSourceTrack != null) {
                    "Translate source subtitle"
                } else {
                    "Translate subtitle file"
                },
            )
        },
        text = {
            if (isTranslating) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val pct = if (progressTotal > 0) (progressDone * 100 / progressTotal) else 0
                    Text(
                        text = if (progressTotal > 0) {
                            "Translating subtitles... $pct% ($progressDone/$progressTotal)"
                        } else {
                            "Preparing subtitle translation..."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (progressTotal > 0) {
                        LinearProgressIndicator(
                            progress = { progressDone.toFloat() / progressTotal.toFloat() },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                ) {
                    if (sourceTracks.isNotEmpty() && onConfirmSourceTrack != null) {
                        item {
                            Text(
                                text = "SOURCE SUBTITLE TRACK",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(vertical = 4.dp),
                            )
                        }
                        items(sourceTracks.indices.toList()) { idx ->
                            val track = sourceTracks[idx]
                            val label = track.lang.ifBlank { "Track ${idx + 1}" }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedTrackIndex = idx }
                                    .padding(vertical = 4.dp),
                            ) {
                                RadioButton(
                                    selected = selectedTrackIndex == idx,
                                    onClick = { selectedTrackIndex = idx },
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(text = label, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        item { Spacer(Modifier.height(8.dp)) }
                    }

                    item {
                        Text(
                            text = "TARGET LANGUAGE",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    }
                    items(SubtitleTranslator.SUPPORTED_LANGUAGES) { lang ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedLang = lang.code }
                                .padding(vertical = 2.dp),
                        ) {
                            RadioButton(
                                selected = selectedLang == lang.code,
                                onClick = { selectedLang = lang.code },
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(text = lang.displayName, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (!isTranslating) {
                TextButton(
                    onClick = {
                        if (sourceTracks.isNotEmpty() && onConfirmSourceTrack != null) {
                            val track = sourceTracks.getOrNull(selectedTrackIndex)
                            if (track != null) {
                                onConfirmSourceTrack(track, selectedLang)
                            }
                        } else {
                            onConfirmFilePick?.invoke(selectedLang)
                        }
                    },
                ) {
                    Text(text = if (onConfirmFilePick != null && sourceTracks.isEmpty()) "Choose file" else "Translate")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
    )
}
