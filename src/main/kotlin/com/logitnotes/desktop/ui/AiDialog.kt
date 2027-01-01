package com.logitnotes.desktop.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.logitnotes.desktop.mcp.ClaudeSetup
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val READ_TIME = DateTimeFormatter.ofPattern("dd/MM HH:mm")

/** Lets an AI read some folders, and shows what it read. */
@Composable
fun AiDialog(state: AppState, onClose: () -> Unit) {
    var result by remember { mutableStateOf<String?>(null) }
    val program = remember { ClaudeSetup.program() }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(S.AI()) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(S.AI_ALLOW(), Modifier.weight(1f))
                    Switch(state.settings.ai, { result = null; state.allowAi(it) })
                }
                Hint(S.AI_PRIVACY())
                state.message?.let { Text(it, color = MaterialTheme.colorScheme.secondary) }
                if (state.settings.ai) {
                    HorizontalDivider()
                    Text(S.AI_FOLDERS(), style = MaterialTheme.typography.titleMedium)
                    Column {
                        for (folder in state.folders) {
                            val shared = state.isSharedWithAi(folder)
                            Row(
                                Modifier.fillMaxWidth().clickable { state.shareWithAi(folder, !shared) },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(shared, { state.shareWithAi(folder, it) })
                                Text(folder)
                            }
                        }
                    }
                    HorizontalDivider()
                    Button({
                        result = runCatching {
                            val found = ClaudeSetup.claudeFolders()
                            if (found.isEmpty()) S.AI_NO_CLAUDE()
                            else S.AI_CONNECTED().also { ClaudeSetup.connect(found, program!!) }
                        }.getOrElse { S.OPERATION_FAILED(it.message ?: it.javaClass.simpleName) }
                    }, enabled = program != null) { Text(S.AI_CONNECT()) }
                    TextButton({
                        Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(ClaudeSetup.configuration(program!!)), null)
                        result = S.AI_COPIED()
                    }, enabled = program != null) { Text(S.AI_COPY()) }
                    result?.let { Text(it, color = MaterialTheme.colorScheme.secondary) }
                    HorizontalDivider()
                    Text(S.AI_READS(), style = MaterialTheme.typography.titleMedium)
                    if (state.aiReads.isEmpty()) Hint(S.AI_NO_READS())
                    for (read in state.aiReads.asReversed().take(20)) {
                        val time = READ_TIME.format(Instant.ofEpochMilli(read.time).atZone(ZoneId.systemDefault()))
                        val what = when (read.tool) {
                            "search_notes" -> "${S.SEARCH()} ${read.detail}"
                            "read_note", "related_notes" -> read.detail.ifBlank { S.UNTITLED() }
                            else -> S.AI_LISTED()
                        }
                        Text("$time · ${read.client} · $what", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClose) { Text(S.CLOSE()) } }
    )
}

@Composable
private fun Hint(text: String) =
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
