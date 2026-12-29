package com.logitnotes.desktop.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.nio.file.Path

const val MIN_PASSWORD = 8

/** Alt is excluded because AltGr is reported as Ctrl+Alt, and AltGr+E types the euro sign. */
fun KeyEvent.isShortcut(letter: Key) =
    type == KeyEventType.KeyDown && isCtrlPressed && !isAltPressed && key == letter

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Tool(icon: ImageVector, label: String, tint: Color = MaterialTheme.colorScheme.onSurfaceVariant, onClick: () -> Unit) {
    TooltipArea(tooltip = {
        Surface(color = MaterialTheme.colorScheme.inverseSurface, shape = RoundedCornerShape(4.dp)) {
            Text(label, Modifier.padding(6.dp, 4.dp), style = MaterialTheme.typography.bodySmall)
        }
    }) {
        IconButton(onClick, Modifier.size(36.dp)) { Icon(icon, label, Modifier.size(20.dp), tint) }
    }
}

@Composable
fun PasswordField(label: String, value: String, modifier: Modifier = Modifier, onChange: (String) -> Unit, onEnter: () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value, onChange,
        modifier.fillMaxWidth().onPreviewKeyEvent {
            val enter = it.key == Key.Enter || it.key == Key.NumPadEnter
            if (enter && it.type == KeyEventType.KeyDown) onEnter()
            enter
        },
        label = { Text(label) },
        singleLine = true,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            Tool(if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, S.SHOW_PASSWORD()) { visible = !visible }
        }
    )
}

/** The problem with a new password, or null if it can be used. */
fun newPasswordProblem(password: String, repeated: String): String? = when {
    password.length < MIN_PASSWORD -> S.PASSWORD_SHORT()
    password != repeated -> S.PASSWORD_MISMATCH()
    else -> null
}

/** [onAccept] returns the error to show, or null to close the dialog. */
@Composable
fun PasswordDialog(title: String, labels: List<String>, onClose: () -> Unit, onAccept: suspend (List<String>) -> String?) {
    var values by remember { mutableStateOf(labels.map { "" }) }
    var error by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    fun accept() {
        if (working) return
        working = true
        scope.launch {
            error = onAccept(values)
            working = false
            if (error == null) onClose()
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = { if (!working) onClose() },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                labels.forEachIndexed { index, label ->
                    PasswordField(
                        label, values[index], if (index == 0) Modifier.focusRequester(focus) else Modifier,
                        onChange = { new -> values = values.mapIndexed { i, old -> if (i == index) new else old } },
                        onEnter = ::accept
                    )
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton(::accept, enabled = !working) { Text(S.ACCEPT()) } },
        dismissButton = { TextButton(onClose, enabled = !working) { Text(S.CANCEL()) } }
    )
}

@Composable
fun NameDialog(title: String, initial: String, onClose: () -> Unit, onAccept: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    fun accept() {
        if (name.isBlank()) return
        onAccept(name)
        onClose()
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                name, { name = it },
                Modifier.fillMaxWidth().focusRequester(focus).onPreviewKeyEvent {
                    val enter = it.key == Key.Enter || it.key == Key.NumPadEnter
                    if (enter && it.type == KeyEventType.KeyDown) accept()
                    enter
                },
                label = { Text(S.NAME()) }, singleLine = true
            )
        },
        confirmButton = { TextButton(::accept, enabled = name.isNotBlank()) { Text(S.ACCEPT()) } },
        dismissButton = { TextButton(onClose) { Text(S.CANCEL()) } }
    )
}

@Composable
fun ConfirmDialog(title: String, text: String, action: String, onClose: () -> Unit, onAccept: () -> Unit) = AlertDialog(
    onDismissRequest = onClose,
    title = { Text(title) },
    text = { Text(text) },
    confirmButton = {
        TextButton({ onClose(); onAccept() }) { Text(action, color = MaterialTheme.colorScheme.error) }
    },
    dismissButton = { TextButton(onClose) { Text(S.CANCEL()) } }
)

fun chooseFileToOpen(title: String, pattern: String = "*.*"): Path? {
    val dialog = FileDialog(null as Frame?, title, FileDialog.LOAD).apply { file = pattern; isVisible = true }
    return dialog.file?.let { File(dialog.directory, it).toPath() }
}

fun chooseFileToSave(title: String, name: String): Path? {
    val dialog = FileDialog(null as Frame?, title, FileDialog.SAVE).apply { file = name; isVisible = true }
    val typed = dialog.file?.let { File(dialog.directory, it) } ?: return null
    val complete = File(typed.path + "." + name.substringAfterLast('.', ""))
    // The dialog only asked about overwriting the name as it was typed
    val addExtension = typed.extension.isEmpty() && '.' in name && !complete.exists()
    return (if (addExtension) complete else typed).toPath()
}
