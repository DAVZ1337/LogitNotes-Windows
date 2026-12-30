package com.logitnotes.desktop.ui

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.AddLink
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.VerticalSplit
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.logitnotes.desktop.core.Attachment
import com.logitnotes.desktop.core.Note
import com.logitnotes.desktop.core.canBeLinked
import kotlinx.coroutines.launch

enum class ViewMode { EDIT, SPLIT, PREVIEW }

@Composable
fun Editor(state: AppState, note: Note, mode: ViewMode, onChangeMode: () -> Unit) {
    var field by remember(note.id) { mutableStateOf(TextFieldValue(note.content)) }
    var confirmDelete by remember { mutableStateOf(false) }
    val titleFocus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()

    // An import, a ticked task or a removed attachment changes the text outside the text field
    fun current(): TextFieldValue {
        val text = state.notes.firstOrNull { it.id == note.id }?.content ?: field.text
        return if (field.text == text) field else TextFieldValue(text)
    }
    fun change(new: TextFieldValue) {
        field = new
        state.edit(note.id) { it.copy(content = new.text) }
    }

    LaunchedEffect(note.id) { if (note.isBlank) titleFocus.requestFocus() }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            PlainField(
                note.title, { new -> state.editTitle(note.id, new.replace("\n", " ")) }, S.TITLE(),
                MaterialTheme.typography.headlineSmall, Modifier.weight(1f).focusRequester(titleFocus)
                    .onFocusChanged { if (!it.isFocused) state.finishRename() },
                singleLine = true, readOnly = note.trashed
            )
            val modeIcon = when (mode) {
                ViewMode.EDIT -> Icons.Outlined.Edit
                ViewMode.SPLIT -> Icons.Outlined.VerticalSplit
                ViewMode.PREVIEW -> Icons.Outlined.Visibility
            }
            if (!note.trashed) Tool(Icons.Outlined.Hub, S.CONNECTIONS()) { state.showGraph(GraphScope.Around(note.id)) }
            Tool(modeIcon, S.CHANGE_VIEW(), onClick = onChangeMode)
            if (note.trashed) {
                Tool(Icons.Outlined.RestoreFromTrash, S.RESTORE()) { state.setTrashed(note.id, false) }
                Tool(Icons.Outlined.DeleteForever, S.DELETE_FOREVER(), MaterialTheme.colorScheme.error) { confirmDelete = true }
            } else {
                Tool(
                    if (note.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                    if (note.pinned) S.UNPIN() else S.PIN(),
                    if (note.pinned) FolderAmber else MaterialTheme.colorScheme.onSurfaceVariant
                ) { state.edit(note.id) { it.copy(pinned = !it.pinned) } }
                Tool(Icons.Outlined.Delete, S.MOVE_TO_TRASH()) { state.setTrashed(note.id, true) }
            }
        }
        FolderAndTags(state, note)
        if (!note.trashed) {
            Row(Modifier.padding(horizontal = 16.dp)) {
                if (mode != ViewMode.PREVIEW) {
                    Tool(Icons.Outlined.FormatBold, S.BOLD()) { change(current().wrap("**")) }
                    Tool(Icons.Outlined.FormatItalic, S.ITALIC()) { change(current().wrap("*")) }
                    Tool(Icons.Outlined.Title, S.HEADING()) { change(current().prefixLines("## ")) }
                    Tool(Icons.AutoMirrored.Outlined.FormatListBulleted, S.LIST()) { change(current().prefixLines("- ")) }
                    Tool(Icons.Outlined.Checklist, S.CHECKLIST()) { change(current().prefixLines("- [ ] ")) }
                    Tool(Icons.Outlined.FormatQuote, S.QUOTE()) { change(current().prefixLines("> ")) }
                    Tool(Icons.Outlined.Code, S.CODE()) { change(current().wrap("`")) }
                    LinkTool(state, note) { change(current().insertText("[[$it]]")) }
                }
                Tool(Icons.Outlined.AttachFile, S.ATTACH()) {
                    chooseFileToOpen(S.ATTACH())?.let { file ->
                        scope.launch {
                            val added = state.addAttachment(note.id, file)
                            if (added?.isImage == true) {
                                val label = added.name.replace('[', '(').replace(']', ')')
                                change(current().insertLine("![$label](attachment://${added.id})"))
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider(Modifier.padding(top = 6.dp))
        Row(Modifier.weight(1f)) {
            if (mode != ViewMode.PREVIEW) Scrolling(Modifier.weight(1f), note.id) {
                PlainField(
                    current(), ::change, S.WRITE_HERE(), MaterialTheme.typography.bodyLarge,
                    Modifier.fillMaxWidth().onPreviewKeyEvent {
                        when {
                            note.trashed -> false
                            it.isShortcut(Key.B) -> true.also { change(current().wrap("**")) }
                            it.isShortcut(Key.I) -> true.also { change(current().wrap("*")) }
                            else -> false
                        }
                    }, readOnly = note.trashed
                )
            }
            if (mode == ViewMode.SPLIT) VerticalDivider()
            if (mode != ViewMode.EDIT) Scrolling(Modifier.weight(1f), note.id) {
                MarkdownView(
                    note.content, Modifier.fillMaxWidth(), state::loadAttachment,
                    NoteLinks({ state.titles.find(it, note.folder) != null }, { state.openLink(it, note) }),
                    onToggleTask = if (note.trashed) null else { line ->
                        state.edit(note.id) { it.copy(content = toggleTask(it.content, line)) }
                    }
                )
            }
        }
        if (note.attachments.isNotEmpty()) Attachments(state, note)
    }
    if (confirmDelete) ConfirmDialog(S.DELETE_FOREVER(), S.CANNOT_UNDO(), S.DELETE_FOREVER(), { confirmDelete = false }) {
        state.purge(note.id)
    }
}

/** Picks another note and writes the link to it. */
@Composable
private fun LinkTool(state: AppState, note: Note, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    Box {
        Tool(Icons.Outlined.AddLink, S.LINK_NOTE()) { query = ""; open = true }
        DropdownMenu(open, { open = false }) {
            val focus = remember { FocusRequester() }
            LaunchedEffect(Unit) { focus.requestFocus() }
            PlainField(
                query, { query = it }, S.FIND_NOTE(), MaterialTheme.typography.bodyMedium,
                Modifier.width(260.dp).padding(12.dp, 8.dp).focusRequester(focus), singleLine = true
            )
            val matches = state.notes.filter {
                it.id != note.id && !it.trashed && canBeLinked(it.title) && it.title.contains(query.trim(), true)
            }.sortedByDescending { it.updatedAt }.map { it.title.trim() }.distinct().take(8)
            if (matches.isEmpty()) Text(S.NO_RESULTS(), Modifier.padding(12.dp, 8.dp), style = MaterialTheme.typography.bodyMedium)
            matches.forEach { title ->
                DropdownMenuItem({ Text(title, maxLines = 1) }, { open = false; onPick(title) })
            }
        }
    }
}

@Composable
private fun Scrolling(modifier: Modifier, noteId: String, content: @Composable () -> Unit) {
    val scroll = remember(noteId) { androidx.compose.foundation.ScrollState(0) }
    Box(modifier.fillMaxHeight()) {
        Box(Modifier.fillMaxSize().verticalScroll(scroll).padding(24.dp, 16.dp)) { content() }
        VerticalScrollbar(rememberScrollbarAdapter(scroll), Modifier.align(Alignment.CenterEnd).fillMaxHeight())
    }
}

@Composable
private fun PlainField(
    value: TextFieldValue, onChange: (TextFieldValue) -> Unit, hint: String, style: TextStyle,
    modifier: Modifier, readOnly: Boolean
) = BasicTextField(
    value, onChange, modifier, readOnly = readOnly,
    textStyle = style.copy(color = MaterialTheme.colorScheme.onSurface),
    cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
    decorationBox = { inner -> Hinted(value.text.isEmpty(), hint, style, inner) }
)

@Composable
fun PlainField(
    value: String, onChange: (String) -> Unit, hint: String, style: TextStyle,
    modifier: Modifier, singleLine: Boolean, readOnly: Boolean = false
) = BasicTextField(
    value, onChange, modifier, readOnly = readOnly, singleLine = singleLine,
    textStyle = style.copy(color = MaterialTheme.colorScheme.onSurface),
    cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
    decorationBox = { inner -> Hinted(value.isEmpty(), hint, style, inner) }
)

@Composable
private fun Hinted(empty: Boolean, hint: String, style: TextStyle, field: @Composable () -> Unit) = Box {
    if (empty) Text(hint, style = style, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    field()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FolderAndTags(state: AppState, note: Note) {
    var menu by remember { mutableStateOf(false) }
    var newTag by remember(note.id) { mutableStateOf("") }
    fun addTag() {
        val tag = newTag.trim().trimStart('#').trim(',').trim()
        if (tag.isNotEmpty()) state.edit(note.id) { if (tag in it.tags) it else it.copy(tags = it.tags + tag) }
        newTag = ""
    }
    FlowRow(
        Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        Box {
            Chip(note.folder, { Icon(Icons.Outlined.Folder, S.FOLDERS(), Modifier.size(16.dp), FolderAmber) }) {
                if (!note.trashed) menu = true
            }
            DropdownMenu(menu, { menu = false }) {
                state.folders.forEach { folder ->
                    DropdownMenuItem({ Text(folder) }, {
                        menu = false
                        state.edit(note.id) { it.copy(folder = folder) }
                    })
                }
            }
        }
        note.tags.forEach { tag ->
            Chip("#$tag", trailing = {
                if (!note.trashed) Icon(
                    Icons.Outlined.Close, S.REMOVE(),
                    Modifier.size(14.dp).clickable { state.edit(note.id) { it.copy(tags = it.tags - tag) } }
                )
            })
        }
        if (!note.trashed) PlainField(
            newTag, { new -> newTag = new; if (new.endsWith(",")) addTag() }, S.ADD_TAG(), MaterialTheme.typography.bodyMedium,
            Modifier.width(140.dp).onPreviewKeyEvent {
                val enter = it.key == Key.Enter || it.key == Key.NumPadEnter
                if (enter && it.type == KeyEventType.KeyDown) addTag()
                enter
            }, singleLine = true
        )
    }
}

@Composable
private fun Chip(
    text: String, leading: @Composable () -> Unit = {}, trailing: @Composable () -> Unit = {}, onClick: (() -> Unit)? = null
) = Surface(
    color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(8.dp),
    modifier = if (onClick == null) Modifier else Modifier.clickable(onClick = onClick)
) {
    Row(
        Modifier.padding(10.dp, 5.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        leading()
        Text(text, Modifier.widthIn(max = 220.dp), style = MaterialTheme.typography.bodyMedium, maxLines = 1)
        trailing()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Attachments(state: AppState, note: Note) {
    val scope = rememberCoroutineScope()
    var removing by remember { mutableStateOf<Attachment?>(null) }
    HorizontalDivider()
    FlowRow(
        Modifier.padding(24.dp, 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        note.attachments.forEach { attachment ->
            var menu by remember(attachment.id) { mutableStateOf(false) }
            Box {
                Chip(attachment.name, { Icon(Icons.Outlined.AttachFile, null, Modifier.size(16.dp)) }) { menu = true }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem({ Text(S.SAVE_AS()) }, {
                        menu = false
                        chooseFileToSave(S.SAVE_AS(), attachment.name)?.let { target ->
                            scope.launch { state.saveAttachmentAs(attachment, target) }
                        }
                    })
                    if (!note.trashed) DropdownMenuItem({ Text(S.REMOVE()) }, { menu = false; removing = attachment })
                }
            }
        }
    }
    removing?.let { attachment ->
        ConfirmDialog(attachment.name, S.CANNOT_UNDO(), S.REMOVE(), { removing = null }) {
            state.removeAttachment(note.id, attachment)
        }
    }
}
