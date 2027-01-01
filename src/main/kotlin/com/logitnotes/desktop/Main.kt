package com.logitnotes.desktop

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.logitnotes.desktop.core.VaultStore
import com.logitnotes.desktop.mcp.McpServer
import com.logitnotes.desktop.mcp.askApp
import com.logitnotes.desktop.mcp.socketFile
import com.logitnotes.desktop.ui.App
import com.logitnotes.desktop.ui.AppState
import com.logitnotes.desktop.ui.ConfirmDialog
import com.logitnotes.desktop.ui.LogitTheme
import com.logitnotes.desktop.ui.Phase
import com.logitnotes.desktop.ui.S
import com.logitnotes.desktop.ui.Shell
import com.logitnotes.desktop.ui.appIcon
import java.awt.AWTEvent
import java.awt.Dimension
import java.awt.Toolkit
import javax.swing.JOptionPane
import javax.swing.SwingUtilities
import kotlin.io.path.Path
import kotlin.io.path.deleteIfExists
import kotlin.system.exitProcess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Volatile
private var lastActivity = System.currentTimeMillis()

private fun onInterface(action: () -> Unit) =
    if (SwingUtilities.isEventDispatchThread()) action() else SwingUtilities.invokeAndWait(action)

/** Another program started the app to let an AI read the notes. The window stays in the process that is already open. */
private fun serveAi() {
    val output = System.out
    System.setOut(System.err) // Only the protocol may use the real one
    McpServer(System.getProperty("jpackage.app-version") ?: "dev") { askApp(socketFile(), it) }.serve(System.`in`, output)
}

fun main(args: Array<String>) {
    if ("--mcp" in args) return serveAi()
    val home = System.getenv("LOGITNOTES_HOME")?.let { Path(it) }
        ?: Path(System.getenv("APPDATA") ?: System.getProperty("user.home"), "LogitNotes")
    val store = VaultStore(home)
    val state = AppState(store, home.resolve("settings.json"), ::onInterface, socketFile())
    if (!store.acquireInstanceLock()) {
        JOptionPane.showMessageDialog(null, S.ALREADY_OPEN(), "LogitNotes", JOptionPane.INFORMATION_MESSAGE)
        exitProcess(0)
    }
    if (state.settings.ai) state.allowAi(true)
    // Windows may end the app without closing its window, for example when shutting down
    Runtime.getRuntime().addShutdownHook(Thread { state.flush(); socketFile().deleteIfExists() })
    Toolkit.getDefaultToolkit().addAWTEventListener(
        { lastActivity = System.currentTimeMillis() },
        AWTEvent.KEY_EVENT_MASK or AWTEvent.MOUSE_EVENT_MASK or AWTEvent.MOUSE_MOTION_EVENT_MASK or AWTEvent.MOUSE_WHEEL_EVENT_MASK
    )
    val icon = appIcon()

    application {
        var confirmClose by remember { mutableStateOf(false) }
        val shell = remember { Shell(state) }

        LaunchedEffect(Unit) {
            while (true) {
                delay(700)
                if (state.phase != Phase.OPEN) continue
                withContext(Dispatchers.IO) { state.flush() }
                val limit = state.settings.autoLockMinutes * 60_000L
                if (limit > 0 && System.currentTimeMillis() - lastActivity > limit) state.lock()
            }
        }

        Window(
            onCloseRequest = {
                if (!state.busy) {
                    if (state.lock()) exitApplication() else confirmClose = true
                }
            },
            state = rememberWindowState(position = WindowPosition(Alignment.Center), size = DpSize(1240.dp, 780.dp)),
            title = "LogitNotes",
            icon = icon,
            onPreviewKeyEvent = shell::onKey
        ) {
            LaunchedEffect(Unit) { window.minimumSize = Dimension(900, 560) }
            App(state, shell, icon)
            if (confirmClose) LogitTheme(state.settings.dark) {
                ConfirmDialog(S.CLOSE(), S.CLOSE_ANYWAY(), S.CLOSE(), { confirmClose = false }, ::exitApplication)
            }
        }
    }
}
