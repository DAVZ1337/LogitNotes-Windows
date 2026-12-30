package com.logitnotes.desktop.ui

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.logitnotes.desktop.core.DEFAULT_FOLDER
import com.logitnotes.desktop.core.Note
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Composable
fun MainScreen(state: AppState, shell: Shell) {
    var showSettings by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxSize()) {
        Sidebar(state, Modifier.width(220.dp)) { showSettings = true }
        VerticalDivider()
        val graph = state.graphScope
        if (graph != null) {
            Surface(Modifier.weight(1f).fillMaxHeight()) { GraphView(state, graph) }
            return@Row
        }
        NoteList(state, shell, Modifier.width(300.dp))
        VerticalDivider()
        Surface(Modifier.weight(1f).fillMaxHeight()) {
            val note = state.selected
            if (note != null) Editor(state, note, shell.mode, shell::nextMode)
            else Box(Modifier.fillMaxSize(), Alignment.Center) {
                Text(S.PICK_NOTE(), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    if (showSettings) SettingsDialog(state) { showSettings = false }
}

@Composable
private fun Sidebar(state: AppState, modifier: Modifier, onSettings: () -> Unit) {
    var creating by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<String?>(null) }
    val scroll = rememberScrollState()
    Column(modifier.fillMaxHeight().padding(10.dp)) {
        Text("LogitNotes", Modifier.padding(10.dp, 8.dp), style = MaterialTheme.typography.titleLarge)
        Column(Modifier.weight(1f).verticalScroll(scroll)) {
            val muted = MaterialTheme.colorScheme.onSurfaceVariant
            SidebarRow(state, Filter.All, S.ALL_NOTES(), Icons.AutoMirrored.Outlined.Notes, muted)
            SidebarRow(state, Filter.Pinned, S.PINNED(), Icons.Outlined.PushPin, muted)
            SidebarRow(
                S.GRAPH() + " (Ctrl+G)", Icons.Outlined.Hub, muted, state.graphScope != null, { state.showGraph(GraphScope.All) }
            )
            SidebarRow(state, Filter.Trash, S.TRASH(), Icons.Outlined.Delete, muted)
            Row(Modifier.padding(start = 10.dp, top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(S.FOLDERS(), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = muted)
                Tool(Icons.Outlined.CreateNewFolder, S.NEW_FOLDER()) { creating = true }
            }
            state.folders.forEach { folder ->
                SidebarRow(state, Filter.Folder(folder), folder, Icons.Outlined.Folder, FolderAmber) {
                    if (folder != DEFAULT_FOLDER) FolderMenu(
                        onRename = { renaming = folder }, onDelete = { state.renameFolder(folder, DEFAULT_FOLDER) }
                    )
                }
            }
            if (state.tags.isNotEmpty()) {
                Text(
                    S.TAGS(), Modifier.padding(start = 10.dp, top = 18.dp, bottom = 6.dp),
                    style = MaterialTheme.typography.labelLarge, color = muted
                )
                state.tags.forEach { tag ->
                    SidebarRow(state, Filter.Tag(tag), tag, Icons.AutoMirrored.Outlined.Label, MaterialTheme.colorScheme.tertiary)
                }
            }
        }
        Row {
            Tool(Icons.Outlined.Lock, S.LOCK(), MaterialTheme.colorScheme.secondary) { state.lock() }
            Tool(Icons.Outlined.Settings, S.SETTINGS(), onClick = onSettings)
        }
    }
    if (creating) NameDialog(S.NEW_FOLDER(), "", { creating = false }, state::addFolder)
    renaming?.let { folder -> NameDialog(S.RENAME(), folder, { renaming = null }) { state.renameFolder(folder, it) } }
}

@Composable
private fun FolderMenu(onRename: () -> Unit, onDelete: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Icon(
            Icons.Outlined.MoreVert, S.RENAME(), Modifier.size(18.dp).clickable { open = true },
            MaterialTheme.colorScheme.onSurfaceVariant
        )
        DropdownMenu(open, { open = false }) {
            DropdownMenuItem({ Text(S.RENAME()) }, { open = false; onRename() })
            DropdownMenuItem({ Text(S.DELETE_FOLDER()) }, { open = false; onDelete() })
        }
    }
}

@Composable
private fun SidebarRow(
    state: AppState, filter: Filter, text: String, icon: ImageVector, tint: Color, trailing: @Composable () -> Unit = {}
) = SidebarRow(text, icon, tint, state.graphScope == null && state.filter == filter, { state.show(filter) }, trailing)

@Composable
private fun SidebarRow(
    text: String, icon: ImageVector, tint: Color, active: Boolean, onClick: () -> Unit, trailing: @Composable () -> Unit = {}
) {
    val background = if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(background)
            .clickable(onClick = onClick).padding(10.dp, 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, Modifier.size(18.dp), tint)
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        trailing()
    }
}

@Composable
private fun NoteList(state: AppState, shell: Shell, modifier: Modifier) {
    var confirmEmpty by remember { mutableStateOf(false) }
    val list = rememberLazyListState()
    val notes = state.visibleNotes
    Column(modifier.fillMaxHeight()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(Modifier.weight(1f), shape = RoundedCornerShape(10.dp)) {
                Row(
                    Modifier.height(38.dp).padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Search, null, Modifier.size(18.dp), MaterialTheme.colorScheme.onSurfaceVariant)
                    PlainField(
                        state.query, { state.query = it }, S.SEARCH(), MaterialTheme.typography.bodyMedium,
                        Modifier.weight(1f).focusRequester(shell.searchFocus), singleLine = true
                    )
                    if (state.query.isNotEmpty()) {
                        Icon(Icons.Outlined.Close, S.CLEAR(), Modifier.size(16.dp).clickable { state.query = "" })
                    }
                }
            }
            Spacer(Modifier.width(6.dp))
            if (state.filter == Filter.Trash) {
                if (notes.isNotEmpty()) Tool(Icons.Outlined.DeleteSweep, S.EMPTY_TRASH(), MaterialTheme.colorScheme.error) { confirmEmpty = true }
            } else {
                Tool(Icons.Outlined.Add, S.NEW_NOTE() + " (Ctrl+N)", MaterialTheme.colorScheme.secondary, shell::newNote)
            }
        }
        Box(Modifier.weight(1f)) {
            if (notes.isEmpty()) Text(
                if (state.query.isBlank()) S.NO_NOTES() else S.NO_RESULTS(),
                Modifier.align(Alignment.Center), color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 12.dp), list, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(notes, key = { it.id }) { NoteCard(it, it.id == state.selectedId) { state.select(it.id) } }
            }
            VerticalScrollbar(rememberScrollbarAdapter(list), Modifier.align(Alignment.CenterEnd).fillMaxHeight())
        }
    }
    if (confirmEmpty) ConfirmDialog(S.EMPTY_TRASH(), S.CANNOT_UNDO(), S.DELETE_FOREVER(), { confirmEmpty = false }, state::emptyTrash)
}

@Composable
private fun NoteCard(note: Note, selected: Boolean, onClick: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick)
    ) {
        Column(Modifier.padding(12.dp, 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    note.title.ifBlank { S.UNTITLED() }, Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                if (note.pinned) Icon(Icons.Filled.PushPin, S.PINNED(), Modifier.size(14.dp), FolderAmber)
            }
            val preview = remember(note.content) { plainPreview(note.content) }
            if (preview.isNotEmpty()) Text(
                preview, style = MaterialTheme.typography.bodySmall, color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            Text("${shortDate(note.updatedAt)}  ·  ${note.folder}", style = MaterialTheme.typography.labelSmall, color = muted, maxLines = 1)
        }
    }
}

private fun shortDate(millis: Long): String {
    val time = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
    val format = if (time.toLocalDate() == LocalDate.now()) DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
    else DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
    return format.withLocale(Locale.forLanguageTag(currentLanguage.code)).format(time)
}
