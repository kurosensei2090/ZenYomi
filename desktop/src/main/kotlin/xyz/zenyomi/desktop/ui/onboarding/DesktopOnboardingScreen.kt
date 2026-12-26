package xyz.zenyomi.desktop.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp
import tachiyomi.core.common.preference.PreferenceStore
import xyz.zenyomi.desktop.data.DesktopPaths
import xyz.zenyomi.desktop.ui.components.DesktopFolderPickerDialog
import xyz.zenyomi.desktop.ui.components.GlassSurface
import xyz.zenyomi.desktop.ui.player.DesktopPlayerController
import xyz.zenyomi.desktop.ui.settings.openPathInExplorer
import xyz.zenyomi.desktop.ui.theme.DesktopAppTheme
import xyz.zenyomi.desktop.ui.theme.resolveDesktopColorScheme
import java.awt.Desktop
import java.nio.file.Files
import java.nio.file.Paths

private enum class OnboardingStepKind(val title: String) {
    THEME("Theme & Appearance"),
    STORAGE("Storage Location"),
    PERMISSIONS("System Check"),
    GUIDES("Ready to Go"),
}

@Composable
fun DesktopOnboardingScreen(
    preferenceStore: PreferenceStore,
    logoBitmap: ImageBitmap?,
    onComplete: () -> Unit,
) {
    var currentStep by remember { mutableIntStateOf(0) }
    val steps = OnboardingStepKind.entries
    val isLast = currentStep == steps.lastIndex

    val darkModePref = remember { preferenceStore.getBoolean("dark_mode", true) }
    val darkMode by darkModePref.changes().collectAsState(initial = darkModePref.get())

    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (logoBitmap != null) {
                Image(
                    bitmap = logoBitmap,
                    contentDescription = "ZenYomi",
                    modifier = Modifier.size(48.dp),
                )
            } else {
                Icon(
                    imageVector = Icons.Default.RocketLaunch,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp),
                )
            }
            Column {
                Text("Welcome to ZenYomi", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Step ${currentStep + 1} of ${steps.size}: ${steps[currentStep].title}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        LinearProgressIndicator(
            progress = { (currentStep + 1f) / steps.size.toFloat() },
            modifier = Modifier.fillMaxWidth(0.75f).height(6.dp).clip(RoundedCornerShape(3.dp)),
        )

        Spacer(modifier = Modifier.height(20.dp))

        GlassSurface(
            isDark = darkMode,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.weight(1f).fillMaxWidth(0.82f),
        ) {
            AnimatedContent(
                targetState = currentStep,
                transitionSpec = {
                    if (targetState > initialState) {
                        (slideInHorizontally { it / 3 } + fadeIn()) togetherWith
                            (slideOutHorizontally { -it / 3 } + fadeOut())
                    } else {
                        (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith
                            (slideOutHorizontally { it / 3 } + fadeOut())
                    }
                },
            ) { stepIndex ->
                Box(modifier = Modifier.fillMaxSize().padding(28.dp)) {
                    when (steps[stepIndex]) {
                        OnboardingStepKind.THEME -> OnboardingThemeStep(preferenceStore)
                        OnboardingStepKind.STORAGE -> OnboardingStorageStep(preferenceStore)
                        OnboardingStepKind.PERMISSIONS -> OnboardingSystemCheckStep(preferenceStore)
                        OnboardingStepKind.GUIDES -> OnboardingGuidesStep()
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Row(
            modifier = Modifier.fillMaxWidth(0.82f),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                enabled = currentStep > 0,
                onClick = { if (currentStep > 0) currentStep-- },
            ) {
                Text("Back")
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = {
                        preferenceStore.getBoolean("onboarding_complete", false).set(true)
                        onComplete()
                    },
                ) {
                    Text("Skip")
                }
                Button(
                    shape = RoundedCornerShape(20.dp),
                    onClick = {
                        if (isLast) {
                            preferenceStore.getBoolean("onboarding_complete", false).set(true)
                            onComplete()
                        } else {
                            currentStep++
                        }
                    },
                ) {
                    Text(if (isLast) "Finish" else "Next")
                }
            }
        }
    }
}

@Composable
private fun OnboardingThemeStep(store: PreferenceStore) {
    val themePref = remember { store.getString("app_theme", DesktopAppTheme.DEFAULT.name) }
    val selectedThemeName by themePref.changes().collectAsState(initial = themePref.get())
    val selectedTheme = remember(selectedThemeName) {
        runCatching { DesktopAppTheme.valueOf(selectedThemeName) }.getOrDefault(DesktopAppTheme.DEFAULT)
    }

    val darkModePref = remember { store.getBoolean("dark_mode", true) }
    val darkMode by darkModePref.changes().collectAsState(initial = darkModePref.get())

    val amoledPref = remember { store.getBoolean("amoled_dark", false) }
    val amoled by amoledPref.changes().collectAsState(initial = amoledPref.get())

    val glassPref = remember { store.getBoolean("floating_glass_nav", true) }
    val floatingGlass by glassPref.changes().collectAsState(initial = glassPref.get())

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Pick your theme", style = MaterialTheme.typography.titleLarge)
        Text(
            text = "You can change this anytime in Settings → Appearance.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(DesktopAppTheme.entries) { theme ->
                val scheme = resolveDesktopColorScheme(theme, darkMode, amoled)
                val isSelected = theme == selectedTheme
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(104.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) scheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            shape = RoundedCornerShape(14.dp),
                        )
                        .background(scheme.background)
                        .clickable { themePref.set(theme.name) }
                        .padding(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(scheme.surfaceContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(scheme.primary))
                            Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(scheme.secondary))
                            Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(scheme.tertiary))
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = theme.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onBackground,
                        maxLines = 1,
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Dark mode", style = MaterialTheme.typography.bodyLarge)
                Switch(checked = darkMode, onCheckedChange = { darkModePref.set(it) })
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Pure black AMOLED dark mode", style = MaterialTheme.typography.bodyLarge)
                Switch(checked = amoled, onCheckedChange = { amoledPref.set(it) })
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Floating glass navigation", style = MaterialTheme.typography.bodyLarge)
                Switch(checked = floatingGlass, onCheckedChange = { glassPref.set(it) })
            }
        }
    }
}

@Composable
private fun OnboardingStorageStep(store: PreferenceStore) {
    val storagePref = remember { store.getString("base_storage_dir", DesktopPaths.dataDir.toString()) }
    val selectedDir by storagePref.changes().collectAsState(initial = storagePref.get())
    val darkModePref = remember { store.getBoolean("dark_mode", true) }
    val darkMode by darkModePref.changes().collectAsState(initial = darkModePref.get())
    var showPicker by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Choose storage location", style = MaterialTheme.typography.titleLarge)
        Text(
            text = "ZenYomi stores your local manga (local/), local videos (localanime/), desktop plugins (extensions/), and database here.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Selected folder", style = MaterialTheme.typography.labelLarge)
                Text(selectedDir, style = MaterialTheme.typography.bodyMedium)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                shape = RoundedCornerShape(20.dp),
                onClick = { showPicker = true },
            ) {
                Icon(Icons.Default.FolderOpen, contentDescription = null)
                Text("Choose Folder", modifier = Modifier.padding(start = 8.dp))
            }
            OutlinedButton(
                shape = RoundedCornerShape(20.dp),
                onClick = { openPathInExplorer(Paths.get(selectedDir)) },
            ) {
                Text("Open Folder")
            }
        }

        if (statusText != null) {
            Text(statusText.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
    }

    if (showPicker) {
        DesktopFolderPickerDialog(
            initialPath = Paths.get(selectedDir),
            isDark = darkMode,
            onDismiss = { showPicker = false },
            onSelect = { chosen ->
                runCatching {
                    DesktopPaths.setStorageDirectory(chosen)
                }.onSuccess {
                    storagePref.set(chosen.toAbsolutePath().toString())
                    statusText = "Storage location updated to ${chosen.toAbsolutePath()}"
                }.onFailure { err ->
                    statusText = "Could not configure folder: ${err.message}"
                }
                showPicker = false
            },
        )
    }
}

@Composable
private fun OnboardingSystemCheckStep(store: PreferenceStore) {
    val storagePath = remember { Paths.get(store.getString("base_storage_dir", DesktopPaths.storageDir.toString()).get()) }
    val writable = remember(storagePath) { Files.isWritable(storagePath) || !Files.exists(storagePath) }
    var mpvPath by remember { mutableStateOf(DesktopPlayerController.findMpvExecutable()) }
    var vlcPath by remember { mutableStateOf(DesktopPlayerController.findVlcExecutable()) }
    val browserOk = remember { Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE) }
    var setupMessage by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("System & Video Player Setup", style = MaterialTheme.typography.titleLarge)
        Text(
            text = "Verify storage access and install mpv or VLC for full .mkv/.webm/ASS subtitle video playback.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        SystemCheckRow(
            title = "Storage folder writable",
            detail = storagePath.toString(),
            ok = writable,
        )
        SystemCheckRow(
            title = "mpv video backend",
            detail = mpvPath?.toString()
                ?: "Not installed — recommended for .mkv/.webm/.avi and styled ASS subtitles.",
            ok = mpvPath != null,
        )
        SystemCheckRow(
            title = "VLC media player",
            detail = vlcPath?.toString()
                ?: "Not installed — alternative external backend for .mkv/.webm/.avi.",
            ok = vlcPath != null,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (mpvPath == null) {
                Button(
                    shape = RoundedCornerShape(20.dp),
                    onClick = {
                        runCatching {
                            if (browserOk) Desktop.getDesktop().browse(java.net.URI("https://mpv.io/installation/"))
                        }
                        setupMessage = "Opened mpv installation page."
                    },
                ) {
                    Text("Download mpv")
                }
            }
            if (vlcPath == null) {
                OutlinedButton(
                    shape = RoundedCornerShape(20.dp),
                    onClick = {
                        runCatching {
                            if (browserOk) Desktop.getDesktop().browse(java.net.URI("https://www.videolan.org/vlc/"))
                        }
                        setupMessage = "Opened VLC download page."
                    },
                ) {
                    Text("Download VLC")
                }
            }
            OutlinedButton(
                shape = RoundedCornerShape(20.dp),
                onClick = {
                    mpvPath = DesktopPlayerController.findMpvExecutable()
                    vlcPath = DesktopPlayerController.findVlcExecutable()
                    setupMessage = when {
                        mpvPath != null && vlcPath != null -> "Both mpv and VLC detected!"
                        mpvPath != null -> "mpv detected!"
                        vlcPath != null -> "VLC detected!"
                        else -> "Neither mpv nor VLC found yet."
                    }
                },
            ) {
                Text("Re-check")
            }
        }
        SystemCheckRow(
            title = "System browser integration",
            detail = if (browserOk) "Available for external links & GitHub" else "Unavailable on this environment",
            ok = browserOk,
        )
        if (setupMessage != null) {
            Text(setupMessage.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun SystemCheckRow(
    title: String,
    detail: String,
    ok: Boolean,
) {
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = if (ok) Icons.Default.CheckCircle else Icons.Default.Warning,
                contentDescription = null,
                tint = if (ok) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
            )
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun OnboardingGuidesStep() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("You're all set!", style = MaterialTheme.typography.titleLarge)
        Text(
            text = "Here's how to get started with ZenYomi Desktop:",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("• Local Manga: Place .cbz, .zip, or image folders in local/", style = MaterialTheme.typography.bodyMedium)
                Text("• Local Video: Place .mp4, .mkv, .webm, or .avi files in localanime/", style = MaterialTheme.typography.bodyMedium)
                Text("• Custom Web Sites: Open More → Custom web sites to save bookmarks", style = MaterialTheme.typography.bodyMedium)
                Text("• Extensions: Manage user-configured repos & JVM .jar plugins in Browse", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
