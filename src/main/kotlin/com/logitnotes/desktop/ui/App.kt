package com.logitnotes.desktop.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

fun appIcon(): Painter {
    val bytes = AppState::class.java.getResourceAsStream("/icon.png")!!.use { it.readBytes() }
    return BitmapPainter(org.jetbrains.skia.Image.makeFromEncoded(bytes).toComposeImageBitmap())
}

/** The view mode and keyboard shortcuts of the window. */
class Shell(private val state: AppState) {
    var mode by mutableStateOf(ViewMode.SPLIT)
        private set
    val searchFocus = FocusRequester()

    fun nextMode() {
        mode = ViewMode.entries[(mode.ordinal + 1) % ViewMode.entries.size]
    }

    /** A new note cannot be written in the preview. */
    fun newNote() {
        if (mode == ViewMode.PREVIEW) mode = ViewMode.SPLIT
        state.newNote()
    }

    fun onKey(event: KeyEvent): Boolean {
        if (state.phase != Phase.OPEN) return false
        when {
            event.isShortcut(Key.N) -> newNote()
            event.isShortcut(Key.F) -> {
                // The graph has its own search, and the list is not on screen
                if (state.graphScope != null) return false
                searchFocus.requestFocus()
            }
            event.isShortcut(Key.G) -> state.showGraph(if (state.graphScope == null) GraphScope.All else null)
            event.isShortcut(Key.L) -> state.lock()
            event.isShortcut(Key.E) -> nextMode()
            else -> return false
        }
        return true
    }
}

@Composable
fun App(state: AppState, shell: Shell, icon: Painter) = LogitTheme(state.settings.dark) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        if (state.phase != Phase.OPEN) LockScreen(state, icon)
        else Column {
            Surface(Modifier.weight(1f), color = MaterialTheme.colorScheme.background) {
                MainScreen(state, shell)
            }
            val message = state.message
            LaunchedEffect(message) {
                delay(8000)
                if (message != null && state.message == message) state.message = null
            }
            if (state.saveFailed) Text(
                S.SAVE_FAILED(), Modifier.fillMaxWidth().padding(16.dp, 8.dp), MaterialTheme.colorScheme.error
            )
            if (message != null) Surface(color = MaterialTheme.colorScheme.primaryContainer) {
                Row(Modifier.fillMaxWidth().padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(message, Modifier.weight(1f))
                    Tool(Icons.Outlined.Close, S.CLOSE()) { state.message = null }
                }
            }
        }
    }
}
