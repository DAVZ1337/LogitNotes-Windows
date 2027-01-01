package com.logitnotes.desktop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.nio.file.Path
import java.time.LocalDate

private enum class Step { NONE, CHANGE_PASSWORD, EXPORT_BACKUP, AI }

@Composable
fun SettingsDialog(state: AppState, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    val settings = state.settings
    var step by remember { mutableStateOf(Step.NONE) }
    var backupToImport by remember { mutableStateOf<Path?>(null) }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(S.SETTINGS()) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Setting(S.DARK_MODE()) { Switch(settings.dark, { state.changeSettings(settings.copy(dark = it)) }) }
                Setting(S.LANGUAGE()) {
                    Choice(currentLanguage, Language.entries, { it.label }) { state.changeSettings(settings.copy(language = it.code)) }
                }
                Setting(S.AUTO_LOCK()) {
                    Choice(settings.autoLockMinutes, listOf(1, 5, 15, 30, 0), { if (it == 0) S.NEVER() else S.MINUTES(it) }) {
                        state.changeSettings(settings.copy(autoLockMinutes = it))
                    }
                }
                TextButton({ step = Step.CHANGE_PASSWORD }) { Text(S.CHANGE_PASSWORD()) }
                TextButton({ state.message = null; step = Step.AI }) { Text(S.AI()) }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Text(S.COPIES(), style = MaterialTheme.typography.titleMedium)
                TextButton({ step = Step.EXPORT_BACKUP }, enabled = !state.busy) { Text(S.EXPORT_BACKUP()) }
                TextButton({ backupToImport = chooseFileToOpen(S.IMPORT_BACKUP(), "*.logitbackup") }, enabled = !state.busy) {
                    Text(S.IMPORT_BACKUP())
                }
                TextButton({
                    chooseFileToOpen(S.IMPORT_MARKDOWN(), "*.zip;*.md;*.markdown;*.txt")?.let { scope.launch { state.importMarkdown(it) } }
                }, enabled = !state.busy) { Text(S.IMPORT_MARKDOWN()) }
                TextButton({
                    chooseFileToSave(S.EXPORT_MARKDOWN(), "LogitNotes ${LocalDate.now()}.zip")
                        ?.let { scope.launch { state.exportMarkdown(it) } }
                }, enabled = !state.busy) { Text(S.EXPORT_MARKDOWN()) }
                state.message?.let { Text(it, color = MaterialTheme.colorScheme.secondary) }
                Text(
                    "LogitNotes · © 2026 DAVZ1337 · GPL-3.0", Modifier.padding(top = 8.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = { TextButton(onClose) { Text(S.CLOSE()) } }
    )

    when (step) {
        Step.NONE -> {}
        Step.AI -> AiDialog(state) { step = Step.NONE }
        Step.CHANGE_PASSWORD -> PasswordDialog(
            S.CHANGE_PASSWORD(), listOf(S.CURRENT_PASSWORD(), S.NEW_PASSWORD(), S.REPEAT_PASSWORD()), { step = Step.NONE }
        ) { (current, new, repeated) ->
            newPasswordProblem(new, repeated) ?: run {
                state.message = null
                if (state.changePassword(current, new)) null.also { state.message = S.PASSWORD_CHANGED() }
                else state.message ?: S.WRONG_PASSWORD()
            }
        }
        Step.EXPORT_BACKUP -> PasswordDialog(
            S.EXPORT_BACKUP(), listOf(S.BACKUP_PASSWORD(), S.REPEAT_PASSWORD()), { step = Step.NONE }
        ) { (password, repeated) ->
            newPasswordProblem(password, repeated) ?: null.also {
                chooseFileToSave(S.EXPORT_BACKUP(), "LogitNotes ${LocalDate.now()}.logitbackup")
                    ?.let { state.exportBackup(it, password) }
            }
        }
    }
    backupToImport?.let { file ->
        PasswordDialog(S.IMPORT_BACKUP(), listOf(S.BACKUP_PASSWORD()), { backupToImport = null }) { (password) ->
            if (state.importBackup(file, password)) null else S.WRONG_PASSWORD()
        }
    }
}

@Composable
private fun Setting(label: String, control: @Composable () -> Unit) =
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(label)
        control()
    }

@Composable
private fun <T> Choice(selected: T, options: List<T>, label: (T) -> String, onChoose: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton({ open = true }) { Text(label(selected)) }
        DropdownMenu(open, { open = false }) {
            options.forEach { DropdownMenuItem({ Text(label(it)) }, { open = false; onChoose(it) }) }
        }
    }
}
