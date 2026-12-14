package eu.kanade.tachiyomi.ui.player.controls.components.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.tachiyomi.ui.player.controls.components.panels.SubtitlesBorderStyle
import eu.kanade.tachiyomi.ui.player.settings.SubtitlePreferences
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import kotlin.math.roundToInt

private val TEXT_COLOR_PRESETS = listOf(
    "White" to Color.White.toArgb(),
    "Yellow" to Color(0xFFFFEB3B).toArgb(),
    "Cyan" to Color(0xFF4DD0E1).toArgb(),
    "Green" to Color(0xFF81C784).toArgb(),
    "Black" to Color.Black.toArgb(),
)

private val BG_OR_BORDER_PRESETS = listOf(
    "Black" to Color.Black.toArgb(),
    "Dark" to Color(0xAA000000).toArgb(),
    "Clear" to Color.Transparent.toArgb(),
    "White" to Color.White.toArgb(),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExoSubtitleStyleDialog(
    onDismissRequest: () -> Unit,
    onStyleChanged: () -> Unit,
) {
    val prefs = remember { Injekt.get<SubtitlePreferences>() }

    var fontFamily by remember { mutableStateOf(prefs.subtitleFont().get()) }
    var fontSize by remember { mutableIntStateOf(prefs.subtitleFontSize().get()) }
    var subPos by remember { mutableIntStateOf(prefs.subtitlePos().get()) }
    var isBold by remember { mutableStateOf(prefs.boldSubtitles().get()) }
    var isItalic by remember { mutableStateOf(prefs.italicSubtitles().get()) }
    var textColor by remember { mutableIntStateOf(prefs.textColorSubtitles().get()) }
    var borderColor by remember { mutableIntStateOf(prefs.borderColorSubtitles().get()) }
    var bgColor by remember { mutableIntStateOf(prefs.backgroundColorSubtitles().get()) }
    var borderStyle by remember { mutableStateOf(prefs.borderStyleSubtitles().get()) }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text("Subtitle Style & Position") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Font size", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                        Text("${(fontSize * 0.35f).roundToInt()} sp", fontSize = 13.sp)
                    }
                    Slider(
                        value = fontSize.toFloat(),
                        onValueChange = {
                            val v = it.roundToInt().coerceIn(30, 100)
                            fontSize = v
                            prefs.subtitleFontSize().set(v)
                            onStyleChanged()
                        },
                        valueRange = 30f..100f,
                    )
                }

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Vertical position", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                        Text(
                            text = if (subPos >= 95) "Bottom ($subPos%)" else "$subPos%",
                            fontSize = 13.sp,
                        )
                    }
                    Slider(
                        value = subPos.toFloat(),
                        onValueChange = {
                            val v = it.roundToInt().coerceIn(10, 100)
                            subPos = v
                            prefs.subtitlePos().set(v)
                            onStyleChanged()
                        },
                        valueRange = 10f..100f,
                    )
                }

                Text("Font & Weight", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf("Sans Serif", "Serif", "Monospace").forEach { family ->
                        FilterChip(
                            selected = fontFamily.equals(family, ignoreCase = true),
                            onClick = {
                                fontFamily = family
                                prefs.subtitleFont().set(family)
                                onStyleChanged()
                            },
                            label = { Text(family, fontSize = 12.sp) },
                        )
                    }
                    FilterChip(
                        selected = isBold,
                        onClick = {
                            isBold = !isBold
                            prefs.boldSubtitles().set(isBold)
                            onStyleChanged()
                        },
                        label = { Text("Bold", fontSize = 12.sp) },
                    )
                    FilterChip(
                        selected = isItalic,
                        onClick = {
                            isItalic = !isItalic
                            prefs.italicSubtitles().set(isItalic)
                            onStyleChanged()
                        },
                        label = { Text("Italic", fontSize = 12.sp) },
                    )
                }

                Text("Border & Background", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(
                        SubtitlesBorderStyle.OutlineAndShadow to "Outline",
                        SubtitlesBorderStyle.OpaqueBox to "Opaque box",
                        SubtitlesBorderStyle.BackgroundBox to "Window box",
                    ).forEach { (style, label) ->
                        FilterChip(
                            selected = borderStyle == style,
                            onClick = {
                                borderStyle = style
                                prefs.borderStyleSubtitles().set(style)
                                onStyleChanged()
                            },
                            label = { Text(label, fontSize = 12.sp) },
                        )
                    }
                }

                Text("Text color", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TEXT_COLOR_PRESETS.forEach { (_, argb) ->
                        val selected = textColor == argb
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else Color.Gray,
                                    shape = CircleShape,
                                )
                                .clickable {
                                    textColor = argb
                                    prefs.textColorSubtitles().set(argb)
                                    onStyleChanged()
                                },
                        )
                    }
                }

                val isBoxStyle = borderStyle != SubtitlesBorderStyle.OutlineAndShadow
                Text(
                    text = if (isBoxStyle) "Box color" else "Outline color",
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BG_OR_BORDER_PRESETS.forEach { (_, argb) ->
                        val currentArgb = if (isBoxStyle) bgColor else borderColor
                        val selected = currentArgb == argb
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(if (argb == Color.Transparent.toArgb()) Color.DarkGray.copy(alpha = 0.25f) else Color(argb))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else Color.Gray,
                                    shape = CircleShape,
                                )
                                .clickable {
                                    if (isBoxStyle) {
                                        bgColor = argb
                                        prefs.backgroundColorSubtitles().set(argb)
                                    } else {
                                        borderColor = argb
                                        prefs.borderColorSubtitles().set(argb)
                                    }
                                    onStyleChanged()
                                },
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
            }
        },
        confirmButton = {
            TextButton(onClick = onDismissRequest) {
                Text("Done")
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    fontFamily = "Sans Serif"
                    fontSize = 55
                    subPos = 100
                    isBold = false
                    isItalic = false
                    textColor = Color.White.toArgb()
                    borderColor = Color.Black.toArgb()
                    bgColor = Color.Transparent.toArgb()
                    borderStyle = SubtitlesBorderStyle.OutlineAndShadow

                    prefs.subtitleFont().set(fontFamily)
                    prefs.subtitleFontSize().set(fontSize)
                    prefs.subtitleFontScale().set(1f)
                    prefs.subtitlePos().set(subPos)
                    prefs.boldSubtitles().set(isBold)
                    prefs.italicSubtitles().set(isItalic)
                    prefs.textColorSubtitles().set(textColor)
                    prefs.borderColorSubtitles().set(borderColor)
                    prefs.backgroundColorSubtitles().set(bgColor)
                    prefs.borderStyleSubtitles().set(borderStyle)
                    onStyleChanged()
                },
            ) {
                Text("Reset")
            }
        },
    )
}
