package eu.kanade.tachiyomi.ui.player.controls.components.dialogs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import eu.kanade.tachiyomi.animesource.model.Track
import eu.kanade.tachiyomi.ui.player.utils.SubtitleTranslator
import eu.kanade.tachiyomi.ui.player.utils.TranslationLanguage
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
    val hasSourceTracks = sourceTracks.isNotEmpty() && onConfirmSourceTrack != null

    AlertDialog(
        onDismissRequest = { if (!isTranslating) onDismissRequest() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = if (isTranslating) {
            Modifier.fillMaxWidth(0.85f).widthIn(max = 420.dp)
        } else {
            Modifier.fillMaxWidth(0.88f).widthIn(max = 680.dp)
        },
        title = {
            Text(
                text = if (hasSourceTracks) {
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
            } else if (hasSourceTracks) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    ) {
                        Text(
                            text = "SOURCE SUBTITLE TRACK",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                        LazyColumn(modifier = Modifier.fillMaxWidth()) {
                            items(sourceTracks.indices.toList()) { idx ->
                                val track = sourceTracks[idx]
                                val label = track.lang.ifBlank { "Track ${idx + 1}" }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedTrackIndex = idx }
                                        .padding(vertical = 2.dp),
                                ) {
                                    RadioButton(
                                        selected = selectedTrackIndex == idx,
                                        onClick = { selectedTrackIndex = idx },
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    VerticalDivider(modifier = Modifier.fillMaxHeight())

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    ) {
                        Text(
                            text = "TARGET LANGUAGE",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                        LazyColumn(modifier = Modifier.fillMaxWidth()) {
                            items(SubtitleTranslator.SUPPORTED_LANGUAGES) { lang ->
                                LanguageOptionRow(
                                    lang = lang,
                                    selected = selectedLang == lang.code,
                                    onSelect = { selectedLang = lang.code },
                                )
                            }
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                ) {
                    Text(
                        text = "TARGET LANGUAGE",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                    Spacer(Modifier.height(4.dp))
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(SubtitleTranslator.SUPPORTED_LANGUAGES) { lang ->
                            LanguageOptionRow(
                                lang = lang,
                                selected = selectedLang == lang.code,
                                onSelect = { selectedLang = lang.code },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (!isTranslating) {
                TextButton(
                    onClick = {
                        if (hasSourceTracks) {
                            val track = sourceTracks.getOrNull(selectedTrackIndex)
                            if (track != null) {
                                onConfirmSourceTrack?.invoke(track, selectedLang)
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

@Composable
private fun LanguageOptionRow(
    lang: TranslationLanguage,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .padding(vertical = 2.dp),
    ) {
        RadioButton(
            selected = selected,
            onClick = onSelect,
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = lang.displayName,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun TranslationEngineDialog(
    currentProvider: String,
    hasApiKey: Boolean,
    onSelectProvider: (String) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val options = listOf(
        "google" to "Google Translate (Free, No Key)",
        "gemini" to if (hasApiKey) "Google Gemini (Natural AI)" else "Google Gemini (Needs API Key in Settings)",
        "openai" to if (hasApiKey) "OpenAI-Compatible (Natural AI)" else "OpenAI-Compatible (Needs API Key in Settings)",
    )
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text("Translation Engine") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                options.forEach { (id, label) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectProvider(id)
                                onDismissRequest()
                            }
                            .padding(vertical = 6.dp),
                    ) {
                        RadioButton(
                            selected = currentProvider == id,
                            onClick = {
                                onSelectProvider(id)
                                onDismissRequest()
                            },
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(text = label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
    )
}
