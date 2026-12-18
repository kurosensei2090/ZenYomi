/*
 * Copyright 2024 Abdallah Mehiz
 * https://github.com/abdallahmehiz/mpvKt
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package eu.kanade.tachiyomi.ui.player.controls.components.sheets

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreTime
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.animesource.model.Track
import eu.kanade.tachiyomi.ui.player.PlayerViewModel.VideoTrack
import eu.kanade.tachiyomi.ui.player.controls.components.dialogs.SubtitleTranslateDialog
import eu.kanade.tachiyomi.ui.player.controls.components.dialogs.TranslationEngineDialog
import eu.kanade.tachiyomi.ui.player.settings.SubtitlePreferences
import kotlinx.collections.immutable.ImmutableList
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

@Composable
fun SubtitlesSheet(
    tracks: ImmutableList<VideoTrack>,
    selectedTracks: ImmutableList<Int>,
    onSelect: (Int) -> Unit,
    onAddSubtitle: () -> Unit,
    onOpenSubtitleSettings: () -> Unit,
    onOpenSubtitleDelay: () -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sourceTracks: List<Track> = emptyList(),
    initialTranslateLang: String = "en",
    isTranslating: Boolean = false,
    translationProgress: Pair<Int, Int> = 0 to 0,
    onTranslateSubtitleFile: (Uri, String) -> Unit = { _, _ -> },
    onTranslateSourceSubtitle: (Track, String) -> Unit = { _, _ -> },
    onDownloadSourceSubtitle: (Track) -> Unit = {},
    onDownloadTrack: (VideoTrack) -> Unit = {},
    hasSavedTranslations: Boolean = false,
    onClearSavedTranslations: () -> Unit = {},
) {
    var showTranslatorMenu by remember { mutableStateOf(false) }
    var showTranslateFileDialog by remember { mutableStateOf(false) }
    var showTranslateSourceDialog by remember { mutableStateOf(false) }
    var showDownloadSourceDialog by remember { mutableStateOf(false) }
    var showEngineDialog by remember { mutableStateOf(false) }
    var pendingTargetLang by remember { mutableStateOf(initialTranslateLang) }
    val subtitlePreferences = remember { Injekt.get<SubtitlePreferences>() }
    val currentProvider by subtitlePreferences.subtitleTranslationProvider().collectAsState()
    val apiKey by subtitlePreferences.subtitleTranslationApiKey().collectAsState()

    val engineName = when (currentProvider) {
        "gemini" -> "Gemini"
        "openai" -> "OpenAI"
        else -> "Google"
    }

    if (showTranslatorMenu) {
        AlertDialog(
            onDismissRequest = { showTranslatorMenu = false },
            title = { Text("Subtitle Translator") },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showTranslatorMenu = false
                                showEngineDialog = true
                            }
                            .height(48.dp),
                        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(imageVector = Icons.Outlined.Translate, contentDescription = null)
                        Text(text = "Engine: $engineName")
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isTranslating) {
                                showTranslatorMenu = false
                                showTranslateFileDialog = true
                            }
                            .height(48.dp),
                        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(imageVector = Icons.Outlined.Add, contentDescription = null)
                        Text(text = "Translate external subtitle...")
                    }
                    if (sourceTracks.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isTranslating) {
                                    showTranslatorMenu = false
                                    showTranslateSourceDialog = true
                                }
                                .height(48.dp),
                            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(imageVector = Icons.Outlined.Translate, contentDescription = null)
                            Text(text = "Translate source subtitle...")
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showTranslatorMenu = false
                                    showDownloadSourceDialog = true
                                }
                                .height(48.dp),
                            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(imageVector = Icons.Outlined.Download, contentDescription = null)
                            Text(text = "Download source subtitle...")
                        }
                    }
                    if (hasSavedTranslations) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isTranslating) {
                                    showTranslatorMenu = false
                                    onClearSavedTranslations()
                                }
                            .height(48.dp),
                            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(imageVector = Icons.Outlined.DeleteOutline, contentDescription = null)
                            Text(text = "Clear saved translations")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTranslatorMenu = false }) {
                    Text(text = "Close")
                }
            },
        )
    }

    if (showDownloadSourceDialog) {
        AlertDialog(
            onDismissRequest = { showDownloadSourceDialog = false },
            title = { Text(text = "Download Source Subtitle") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall)) {
                    sourceTracks.forEach { track ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showDownloadSourceDialog = false
                                    onDownloadSourceSubtitle(track)
                                }
                                .height(44.dp),
                            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(imageVector = Icons.Outlined.Download, contentDescription = null)
                            Text(text = track.lang.ifBlank { "Subtitle" })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDownloadSourceDialog = false }) {
                    Text(text = "Cancel")
                }
            },
        )
    }

    if (showEngineDialog) {
        TranslationEngineDialog(
            currentProvider = currentProvider,
            hasApiKey = apiKey.isNotBlank(),
            onSelectProvider = { subtitlePreferences.subtitleTranslationProvider().set(it) },
            onDismissRequest = { showEngineDialog = false },
        )
    }

    val translateFilePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            showTranslateFileDialog = false
            onTranslateSubtitleFile(uri, pendingTargetLang)
        }
    }

    if (showTranslateFileDialog || (isTranslating && !showTranslateSourceDialog)) {
        SubtitleTranslateDialog(
            initialTargetLang = initialTranslateLang,
            isTranslating = isTranslating,
            progressDone = translationProgress.first,
            progressTotal = translationProgress.second,
            onConfirmFilePick = { lang ->
                pendingTargetLang = lang
                translateFilePicker.launch(arrayOf("*/*"))
            },
            onDismissRequest = { showTranslateFileDialog = false },
        )
    }

    if (showTranslateSourceDialog) {
        SubtitleTranslateDialog(
            initialTargetLang = initialTranslateLang,
            sourceTracks = sourceTracks,
            isTranslating = isTranslating,
            progressDone = translationProgress.first,
            progressTotal = translationProgress.second,
            onConfirmSourceTrack = { track, lang ->
                showTranslateSourceDialog = false
                onTranslateSourceSubtitle(track, lang)
            },
            onDismissRequest = { showTranslateSourceDialog = false },
        )
    }

    GenericTracksSheet(
        tracks = tracks,
        onDismissRequest = onDismissRequest,
        header = {
            TrackSheetTitle(
                title = stringResource(AYMR.strings.pref_player_subtitle),
                actions = {
                    TextButton(onClick = onOpenSubtitleSettings) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall),
                        ) {
                            Icon(imageVector = Icons.Default.Palette, contentDescription = null)
                            Text(text = stringResource(AYMR.strings.player_sheets_track_palette))
                        }
                    }
                    TextButton(onClick = onOpenSubtitleDelay) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall),
                        ) {
                            Icon(imageVector = Icons.Default.MoreTime, contentDescription = null)
                            Text(text = stringResource(AYMR.strings.player_sheets_track_delay))
                        }
                    }
                    val translatorEnabled = remember {
                        Injekt.get<eu.kanade.tachiyomi.ui.player.settings.SubtitlePreferences>()
                            .enableSubtitleTranslator()
                            .get()
                    }
                    if (translatorEnabled) {
                        TextButton(onClick = { showTranslatorMenu = true }) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall),
                            ) {
                                Icon(imageVector = Icons.Outlined.Translate, contentDescription = null)
                                Text(text = "Translate ($engineName)")
                            }
                        }
                    } else if (sourceTracks.isNotEmpty()) {
                        TextButton(onClick = { showDownloadSourceDialog = true }) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall),
                            ) {
                                Icon(imageVector = Icons.Outlined.Download, contentDescription = null)
                                Text(text = "Download")
                            }
                        }
                    }
                },
            )
            AddTrackRow(
                title = stringResource(AYMR.strings.player_sheets_add_ext_sub),
                onClick = onAddSubtitle,
            )
        },
        track = { track ->
            SubtitleTrackRow(
                title = getTrackTitle(track),
                selected = selectedTracks.indexOf(track.id),
                onClick = { onSelect(track.id) },
                onDownload = { onDownloadTrack(track) },
            )
        },
        footer = {
            Column(
                modifier = modifier
                    .padding(MaterialTheme.padding.medium)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.medium),
                horizontalAlignment = Alignment.Start,
            ) {
                Icon(Icons.Outlined.Info, null)
                Text(stringResource(AYMR.strings.player_sheets_subtitles_footer_secondary_sid_no_styles))
            }
        },
        modifier = modifier,
    )
}

@Composable
fun SubtitleTrackRow(
    title: String,
    selected: Int, // -1 unselected, otherwise return 0 and 1 for the selected indices
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onDownload: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = MaterialTheme.padding.small, end = MaterialTheme.padding.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = selected > -1,
            onCheckedChange = { _ -> onClick() },
        )
        Text(
            text = title,
            fontStyle = if (selected > -1) FontStyle.Italic else FontStyle.Normal,
            fontWeight = if (selected > -1) FontWeight.ExtraBold else FontWeight.Normal,
            modifier = Modifier.weight(1f),
        )
        if (selected != -1) {
            Text(
                text = "#${selected + 1}",
                fontStyle = if (selected > -1) FontStyle.Italic else FontStyle.Normal,
                fontWeight = if (selected > -1) FontWeight.ExtraBold else FontWeight.Normal,
            )
        }
        if (onDownload != null) {
            IconButton(onClick = onDownload) {
                Icon(
                    imageVector = Icons.Outlined.Download,
                    contentDescription = "Download subtitle",
                )
            }
        }
    }
}
