package eu.kanade.presentation.more.settings.screen.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.tachiyomi.util.CrashLogUtil
import eu.kanade.tachiyomi.util.system.copyToClipboard
import eu.kanade.tachiyomi.util.system.openInBrowser
import java.net.URLEncoder

private enum class FeedbackType(
    val label: String,
    val githubLabel: String,
    val titlePlaceholder: String,
    val bodyPlaceholder: String,
) {
    BUG(
        label = "Bug Report",
        githubLabel = "bug",
        titlePlaceholder = "e.g. MPV player times out on 2Dhive",
        bodyPlaceholder = "Describe what happened, which player/source you used, and steps to reproduce...",
    ),
    FEATURE(
        label = "Feature Request",
        githubLabel = "enhancement",
        titlePlaceholder = "e.g. Add subtitle font selector in ExoPlayer",
        bodyPlaceholder = "Describe the feature or improvement you would like to see...",
    ),
}

@Composable
fun FeedbackReportDialog(
    onDismissRequest: () -> Unit,
) {
    val context = LocalContext.current
    var type by remember { mutableStateOf(FeedbackType.BUG) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var includeDeviceInfo by remember { mutableStateOf(true) }

    fun buildFormattedBody(): String {
        val sb = StringBuilder()
        if (type == FeedbackType.BUG) {
            sb.append("### Problem Description\n")
        } else {
            sb.append("### Feature / Improvement Request\n")
        }
        sb.append(description.trim().ifBlank { "(Please describe here)" })
        if (includeDeviceInfo) {
            sb.append("\n\n### App & Device Info\n```\n")
            sb.append(CrashLogUtil(context).getDebugInfo().trim())
            sb.append("\n```")
        }
        return sb.toString()
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text("Report a Bug / Request a Feature") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FeedbackType.entries.forEach { entry ->
                        FilterChip(
                            selected = type == entry,
                            onClick = {
                                type = entry
                                includeDeviceInfo = entry == FeedbackType.BUG
                            },
                            label = { Text(entry.label, fontSize = 12.sp) },
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    placeholder = { Text(type.titlePlaceholder, fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Details") },
                    placeholder = { Text(type.bodyPlaceholder, fontSize = 12.sp) },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Checkbox(
                        checked = includeDeviceInfo,
                        onCheckedChange = { includeDeviceInfo = it },
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Include app version & device info",
                        fontSize = 13.sp,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val encodedTitle = URLEncoder.encode(title.trim(), "UTF-8")
                    val encodedBody = URLEncoder.encode(buildFormattedBody(), "UTF-8")
                    val encodedLabel = URLEncoder.encode(type.githubLabel, "UTF-8")
                    val url = "https://github.com/kurosensei2090/ZenYomi/issues/new" +
                        "?title=$encodedTitle&body=$encodedBody&labels=$encodedLabel"
                    context.openInBrowser(url)
                    onDismissRequest()
                },
            ) {
                Text("Submit on GitHub")
            }
        },
        dismissButton = {
            Row {
                TextButton(
                    onClick = {
                        val fullText = buildString {
                            if (title.isNotBlank()) append("# ${title.trim()}\n\n")
                            append(buildFormattedBody())
                        }
                        context.copyToClipboard("Feedback report", fullText)
                    },
                ) {
                    Text("Copy")
                }
                TextButton(onClick = onDismissRequest) {
                    Text("Cancel")
                }
            }
        },
    )
}
