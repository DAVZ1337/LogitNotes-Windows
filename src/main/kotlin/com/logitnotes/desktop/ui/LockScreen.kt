package com.logitnotes.desktop.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun LockScreen(state: AppState, icon: Painter) {
    val creating = state.phase == Phase.SETUP
    var password by remember { mutableStateOf("") }
    var repeated by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    var forgotten by remember { mutableStateOf(false) }

    fun submit() {
        if (state.busy) return
        if (creating) {
            error = newPasswordProblem(password, repeated)
            if (error == null) scope.launch { state.setup(password) }
        } else if (password.isNotEmpty()) {
            state.message = null
            scope.launch {
                // A message means something else failed, such as reading the file
                if (!state.unlock(password) && state.message == null) error = S.WRONG_PASSWORD()
            }
        }
    }

    LaunchedEffect(Unit) { focus.requestFocus() }
    Box(Modifier.fillMaxSize(), Alignment.Center) {
        Column(
            Modifier.widthIn(max = 380.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(icon, null, Modifier.size(88.dp))
            Text("LogitNotes", style = MaterialTheme.typography.headlineLarge)
            Text(
                if (creating) S.NEW_VAULT() else S.WELCOME_BACK(),
                style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (creating) Text(S.SETUP_HINT(), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            PasswordField(
                S.PASSWORD(), password, Modifier.focusRequester(focus),
                onChange = { password = it; error = null }, onEnter = ::submit
            )
            if (creating) {
                PasswordField(S.REPEAT_PASSWORD(), repeated, onChange = { repeated = it; error = null }, onEnter = ::submit)
            }
            (error ?: state.message)?.let { Text(it, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center) }
            Button(
                ::submit, Modifier.fillMaxWidth().height(46.dp), enabled = !state.busy,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
            ) {
                if (state.busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                else Text(if (creating) S.CREATE() else S.UNLOCK())
            }
            if (!creating) TextButton({ forgotten = true }, enabled = !state.busy) { Text(S.FORGOT_PASSWORD()) }
        }
    }
    if (forgotten) EraseVaultDialog(onClose = { forgotten = false }) {
        password = ""
        error = null
        scope.launch { state.eraseVault() }
    }
}

@Composable
private fun EraseVaultDialog(onClose: () -> Unit, onErase: () -> Unit) {
    var understood by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(S.FORGOT_PASSWORD()) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(S.ERASE_VAULT_HINT())
                Row(
                    Modifier.fillMaxWidth().toggleable(understood, role = Role.Checkbox) { understood = it },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(understood, null, Modifier.padding(end = 10.dp))
                    Text(S.ERASE_VAULT_CONFIRM())
                }
            }
        },
        confirmButton = {
            TextButton(
                { onClose(); onErase() }, enabled = understood,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) { Text(S.ERASE_VAULT()) }
        },
        dismissButton = { TextButton(onClose) { Text(S.CANCEL()) } }
    )
}
