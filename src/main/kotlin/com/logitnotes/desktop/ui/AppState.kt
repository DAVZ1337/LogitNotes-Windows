package com.logitnotes.desktop.ui

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.logitnotes.desktop.core.AiAccess
import com.logitnotes.desktop.core.AiRead
import com.logitnotes.desktop.core.Attachment
import com.logitnotes.desktop.core.Backup
import com.logitnotes.desktop.core.DEFAULT_FOLDER
import com.logitnotes.desktop.core.LinkIndex
import com.logitnotes.desktop.core.MarkdownFiles
import com.logitnotes.desktop.core.Note
import com.logitnotes.desktop.core.Titles
import com.logitnotes.desktop.core.VaultStore
import com.logitnotes.desktop.core.canBeLinked
import com.logitnotes.desktop.core.json
import com.logitnotes.desktop.core.linkedTitles
import com.logitnotes.desktop.core.newId
import com.logitnotes.desktop.core.renameLinks
import com.logitnotes.desktop.core.titleKey
import com.logitnotes.desktop.core.writeAtomically
import com.logitnotes.desktop.mcp.Answer
import com.logitnotes.desktop.mcp.LocalHost
import com.logitnotes.desktop.mcp.McpServer
import com.logitnotes.desktop.mcp.NoteTools
import com.logitnotes.desktop.mcp.Question
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.nio.file.Path
import java.security.GeneralSecurityException
import kotlin.io.path.exists
import kotlin.io.path.fileSize
import kotlin.io.path.name
import kotlin.io.path.nameWithoutExtension
import kotlin.io.path.readBytes
import kotlin.io.path.readText
import kotlin.io.path.writeBytes

enum class Phase { SETUP, LOCKED, OPEN }

sealed interface Filter {
    data object All : Filter
    data object Pinned : Filter
    data object Trash : Filter
    data class Folder(val name: String) : Filter
    data class Tag(val name: String) : Filter
}

sealed interface GraphScope {
    data object All : GraphScope

    /** One note and the ones near it. */
    data class Around(val id: String) : GraphScope
}

@Serializable
data class Settings(val dark: Boolean = false, val language: String = "", val autoLockMinutes: Int = 5, val ai: Boolean = false)

class Merge(val changed: List<Note>, val added: Int, val updated: Int)

/** The newest version of each note wins. A replaced version that differs is kept in the trash. */
fun mergeNotes(existing: List<Note>, incoming: List<Note>, replacedSuffix: String): Merge {
    val current = existing.associateBy { it.id }
    val changed = mutableListOf<Note>()
    var added = 0
    var updated = 0
    for (note in incoming) {
        val old = current[note.id]
        if (old == null) {
            changed += note
            added++
        } else if (note.updatedAt > old.updatedAt) {
            changed += note
            updated++
            if (old.title != note.title || old.content != note.content || old.attachments != note.attachments) {
                changed += old.copy(id = newId(), title = "${old.title} $replacedSuffix", trashed = true, pinned = false)
            }
        }
    }
    return Merge(changed, added, updated)
}

/**
 * Everything the screens show. The notes in memory are the truth: edits apply at once and are
 * queued in [flush], so a slow disk can delay a write but never drop or reorder it.
 */
class AppState(
    private val store: VaultStore, private val settingsFile: Path,
    /** Runs something on the thread of the interface, and waits for it. */
    private val onInterface: (() -> Unit) -> Unit = { it() },
    aiSocket: Path? = null
) {
    var phase by mutableStateOf(if (store.exists) Phase.LOCKED else Phase.SETUP)
        private set
    var notes by mutableStateOf(emptyList<Note>())
        private set
    private var emptyFolders by mutableStateOf(emptyList<String>())
    private var aiAccess by mutableStateOf(AiAccess())
    val aiReads: List<AiRead> get() = aiAccess.reads
    var selectedId by mutableStateOf<String?>(null)
        private set
    var filter by mutableStateOf<Filter>(Filter.All)
        private set
    var graphScope by mutableStateOf<GraphScope?>(null)
        private set
    var query by mutableStateOf("")
    var busy by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
    var saveFailed by mutableStateOf(false)
        private set
    var settings by mutableStateOf(loadSettings())
        private set

    private val queueLock = Any()
    private val writeLock = Any()
    private val pendingNotes = LinkedHashMap<String, Note?>() // null means delete
    private val pendingAttachmentDeletes = LinkedHashSet<String>()
    private var pendingFolders: List<String>? = null
    private var pendingAiAccess: AiAccess? = null
    private val aiHost = aiSocket?.let { LocalHost(it, ::answerAi) }

    /** The note whose title is being typed, with the title that other notes still link to. */
    private var renaming: Pair<String, String>? = null
    private val linkIndex = LinkIndex()

    val titles by derivedStateOf { Titles(notes) }
    val graph by derivedStateOf { linkIndex.build(notes) }
    val selected by derivedStateOf { notes.firstOrNull { it.id == selectedId } }
    val folders by derivedStateOf {
        (listOf(DEFAULT_FOLDER) + (emptyFolders + notes.filterNot { it.trashed }.map { it.folder })
            .distinctBy { it.lowercase() }.filterNot { it == DEFAULT_FOLDER }.sortedBy { it.lowercase() })
    }
    val tags by derivedStateOf {
        notes.filterNot { it.trashed }.flatMap { it.tags }.distinct().sortedBy { it.lowercase() }
    }
    val visibleNotes by derivedStateOf {
        val text = query.trim()
        notes.filter { note ->
            val inFilter = when (val f = filter) {
                Filter.Trash -> note.trashed
                Filter.All -> !note.trashed
                Filter.Pinned -> !note.trashed && note.pinned
                is Filter.Folder -> !note.trashed && note.folder.equals(f.name, ignoreCase = true)
                is Filter.Tag -> !note.trashed && f.name in note.tags
            }
            inFilter && (text.isEmpty() || note.title.contains(text, true) ||
                    note.content.contains(text, true) || note.tags.any { it.contains(text, true) })
        }.sortedWith(compareByDescending<Note> { it.pinned }.thenByDescending { it.updatedAt })
    }

    // ---- Session

    suspend fun setup(password: String) = working {
        withContext(Dispatchers.Default) { store.create(password) }
        open()
    }

    suspend fun unlock(password: String): Boolean {
        var ok = false
        working {
            ok = withContext(Dispatchers.Default) { store.unlock(password) }
            if (ok) open()
        }
        return ok
    }

    private suspend fun open() {
        val (loaded, savedFolders) = withContext(Dispatchers.IO) { store.loadNotes() to store.loadFolders() }
        aiAccess = withContext(Dispatchers.IO) { store.loadAiAccess() }
        notes = loaded.notes
        emptyFolders = savedFolders
        phase = Phase.OPEN
        if (loaded.unreadable > 0) message = S.UNREADABLE_NOTES(loaded.unreadable)
    }

    /** Stays open if something could not be saved, because locking would discard it. */
    fun lock(): Boolean {
        if (phase != Phase.OPEN) return true
        if (busy) return false // an import or export is still using the notes
        finishRename()
        dropSelectedIfBlank()
        if (!flush()) return false
        store.lock()
        notes = emptyList()
        emptyFolders = emptyList()
        aiAccess = AiAccess()
        selectedId = null
        graphScope = null
        linkIndex.clear()
        filter = Filter.All
        query = ""
        message = null
        phase = Phase.LOCKED
        return true
    }

    /** Deletes a vault that nobody can open any more, to start with a new one. */
    suspend fun eraseVault() {
        if (phase != Phase.LOCKED || busy) return
        message = null
        working {
            withContext(Dispatchers.IO) { store.erase() }
            phase = Phase.SETUP
        }
    }

    suspend fun changePassword(current: String, new: String): Boolean {
        var ok = false
        working { ok = withContext(Dispatchers.Default) { store.changePassword(current, new) } }
        return ok
    }

    // ---- Navigation

    fun select(id: String?) {
        graphScope = null
        if (id == selectedId) return
        finishRename()
        dropSelectedIfBlank()
        selectedId = id
    }

    fun show(newFilter: Filter) {
        graphScope = null
        filter = newFilter
        if (visibleNotes.none { it.id == selectedId }) select(null)
    }

    fun showGraph(scope: GraphScope?) {
        finishRename()
        graphScope = scope
    }

    /** Opens the note that a link names, or creates it if there is none. */
    fun openLink(title: String, from: Note?) {
        val folder = from?.folder ?: DEFAULT_FOLDER
        val target = titles.find(title, folder)
        if (target == null) {
            newNote()
            edit(selectedId!!) { it.copy(title = title.trim(), folder = folder) }
            return
        }
        openNote(target.id)
    }

    /** Selects a note, leaving the filter or the search if they hide it. */
    fun openNote(id: String) {
        if (visibleNotes.none { it.id == id }) {
            filter = Filter.All
            query = ""
        }
        select(id)
    }

    private fun dropSelectedIfBlank() {
        val note = selected ?: return
        if (note.isBlank) purge(note.id)
    }

    // ---- Notes

    fun newNote() {
        graphScope = null
        finishRename()
        dropSelectedIfBlank()
        if (filter == Filter.Trash || filter == Filter.Pinned) filter = Filter.All
        query = ""
        val current = filter
        val note = Note(
            id = newId(),
            folder = (current as? Filter.Folder)?.name ?: DEFAULT_FOLDER,
            tags = listOfNotNull((current as? Filter.Tag)?.name)
        )
        put(note)
        selectedId = note.id
    }

    fun edit(id: String, change: (Note) -> Note) {
        val old = notes.firstOrNull { it.id == id } ?: return
        val new = change(old)
        if (new != old) put(new.copy(updatedAt = System.currentTimeMillis()))
    }

    /** The links are updated in [finishRename], because half a title could be the title of another note. */
    fun editTitle(id: String, title: String) {
        val note = notes.firstOrNull { it.id == id } ?: return
        if (renaming?.first != id) {
            finishRename()
            renaming = id to note.title
        }
        edit(id) { it.copy(title = title) }
    }

    /** Points the links that led to the renamed note at its new title. */
    fun finishRename() {
        val (id, old) = renaming ?: return
        renaming = null
        val note = notes.firstOrNull { it.id == id } ?: return
        if (note.trashed || old.isBlank() || !canBeLinked(note.title) || old == note.title) return
        val before = Titles(notes.map { if (it.id == id) it.copy(title = old) else it })
        val now = System.currentTimeMillis()
        val changed = notes.filter { from ->
            linkedTitles(from.content).any { titleKey(it) == titleKey(old) } && before.find(old, from.folder)?.id == id
        }.map { it.copy(content = renameLinks(it.content, old, note.title), updatedAt = now) }
        if (changed.isNotEmpty()) put(*changed.toTypedArray())
    }

    private fun put(vararg changed: Note) {
        val byId = changed.associateBy { it.id }
        notes = notes.map { byId[it.id] ?: it } + changed.filter { new -> notes.none { it.id == new.id } }
        synchronized(queueLock) { pendingNotes.putAll(byId) }
    }

    fun setTrashed(id: String, trashed: Boolean) {
        finishRename()
        edit(id) { it.copy(trashed = trashed, pinned = it.pinned && !trashed) }
        if (id == selectedId) selectedId = null
    }

    fun purge(id: String) {
        val note = notes.firstOrNull { it.id == id } ?: return
        notes = notes - note
        if (selectedId == id) selectedId = null
        synchronized(queueLock) { pendingNotes[id] = null }
        deleteUnused(note.attachments)
    }

    fun emptyTrash() = notes.filter { it.trashed }.forEach { purge(it.id) }

    // ---- Folders

    fun addFolder(name: String) {
        val clean = name.trim()
        if (clean.isEmpty() || folders.any { it.equals(clean, ignoreCase = true) }) return
        saveFolders(emptyFolders + clean)
    }

    /** Renaming to [DEFAULT_FOLDER] is how a folder is deleted while keeping its notes. */
    fun renameFolder(old: String, new: String) {
        val clean = new.trim()
        if (clean.isEmpty() || old == DEFAULT_FOLDER || clean == old) return
        val target = folders.firstOrNull { it.equals(clean, true) && !it.equals(old, true) } ?: clean
        // Joining a folder that is not shared stops sharing these notes
        val share = isSharedWithAi(old) && folders.none { it.equals(clean, true) && !it.equals(old, true) }
        if (isSharedWithAi(old)) shareWithAi(old, false)
        if (share) shareWithAi(target, true)
        saveFolders((emptyFolders.filterNot { it.equals(old, true) } + target).filterNot { it == DEFAULT_FOLDER }.distinct())
        val now = System.currentTimeMillis()
        put(*notes.filter { it.folder.equals(old, true) }.map { it.copy(folder = target, updatedAt = now) }.toTypedArray())
        if (filter == Filter.Folder(old)) filter = if (target == DEFAULT_FOLDER) Filter.All else Filter.Folder(target)
    }

    private fun saveFolders(value: List<String>) {
        emptyFolders = value
        synchronized(queueLock) { pendingFolders = value }
    }

    // ---- Attachments

    suspend fun addAttachment(noteId: String, file: Path): Attachment? {
        var result: Attachment? = null
        workingOpen {
            if (withContext(Dispatchers.IO) { file.fileSize() } > MAX_ATTACHMENT_BYTES) {
                message = S.ATTACHMENT_TOO_LARGE()
                return@workingOpen
            }
            val attachment = withContext(Dispatchers.IO) {
                val bytes = file.readBytes()
                Attachment(newId(), file.name, bytes.size.toLong()).also { store.saveAttachment(it.id, bytes) }
            }
            edit(noteId) { it.copy(attachments = it.attachments + attachment) }
            result = attachment
        }
        return result
    }

    fun removeAttachment(noteId: String, attachment: Attachment) {
        edit(noteId) { note ->
            note.copy(
                attachments = note.attachments - attachment,
                content = note.content.replace(Regex("""!?\[[^\]]*]\(attachment://${attachment.id}\)\n?"""), "")
            )
        }
        deleteUnused(listOf(attachment))
    }

    private fun deleteUnused(attachments: List<Attachment>) {
        val used = notes.flatMap { it.attachments }.map { it.id }.toSet()
        synchronized(queueLock) { pendingAttachmentDeletes += attachments.map { it.id }.filterNot { it in used } }
    }

    suspend fun loadAttachment(id: String): ByteArray? =
        withContext(Dispatchers.IO) { runCatching { store.loadAttachment(id) }.getOrNull() }

    suspend fun saveAttachmentAs(attachment: Attachment, target: Path) = workingOpen {
        withContext(Dispatchers.IO) { target.writeBytes(store.loadAttachment(attachment.id)) }
        message = S.EXPORT_DONE()
    }

    // ---- Import and export

    suspend fun exportBackup(target: Path, password: String) = workingOpen {
        val (allNotes, allFolders) = notes to emptyFolders
        withContext(Dispatchers.IO) { Backup.write(target, password, allNotes, allFolders, store::loadAttachment) }
        message = S.EXPORT_DONE()
    }

    suspend fun exportMarkdown(target: Path) = workingOpen {
        val exported = notes.filterNot { it.trashed }
        withContext(Dispatchers.IO) { MarkdownFiles.writeZip(target, exported, store::loadAttachment) }
        message = S.EXPORT_DONE()
    }

    /** Returns false only when the password is wrong. */
    suspend fun importBackup(source: Path, password: String): Boolean {
        var passwordOk = true
        workingOpen {
            val content = try {
                withContext(Dispatchers.IO) { Backup.read(source, password) }
            } catch (_: GeneralSecurityException) {
                passwordOk = false
                return@workingOpen
            } catch (_: Backup.NotABackupException) {
                message = S.NOT_A_BACKUP()
                return@workingOpen
            }
            withContext(Dispatchers.IO) {
                for ((id, bytes) in content.attachments) if (!store.hasAttachment(id)) store.saveAttachment(id, bytes)
            }
            val merge = mergeNotes(notes, content.notes, S.REPLACED_SUFFIX())
            put(*merge.changed.toTypedArray())
            content.folders.forEach(::addFolder)
            message = S.IMPORT_DONE(merge.added, merge.updated)
        }
        return passwordOk
    }

    /** A single text file, or a ZIP with any number of them. */
    suspend fun importMarkdown(source: Path) = workingOpen {
        val imported = withContext(Dispatchers.IO) {
            if (source.name.endsWith(".zip", ignoreCase = true)) MarkdownFiles.readZip(source)
            else MarkdownFiles.Imported(
                listOf(MarkdownFiles.parse(MarkdownFiles.decode(source.readBytes()), source.nameWithoutExtension))
            )
        }
        // Importing the same file twice must not duplicate everything. Attachments get a new id each time.
        fun identity(note: Note) = Triple(note.title, note.folder, note.attachments.fold(note.content.trim()) { text, file ->
            text.replace("attachment://${file.id}", "attachment://${file.name}")
        })
        val present = notes.filterNot { it.trashed }.map(::identity).toSet()
        val fresh = imported.notes.filter { identity(it) !in present }.toMutableList()
        val alreadyThere = notes.any { note ->
            !note.trashed && note.title == S.IMPORTED_ATTACHMENTS() &&
                    note.attachments.map { it.name to it.size } == imported.loose.map { it.name to it.size }
        }
        if (imported.loose.isNotEmpty() && !alreadyThere) {
            // The Android ZIP does not say which note each attachment belongs to
            fresh += Note(id = newId(), title = S.IMPORTED_ATTACHMENTS(), attachments = imported.loose)
        }
        val unread = withContext(Dispatchers.IO) {
            MarkdownFiles.loadFiles(source, imported, fresh.flatMap { it.attachments }.distinct(), store::saveAttachment)
        }
        put(*fresh.map { it.copy(attachments = it.attachments - unread) }.toTypedArray())
        val skipped = imported.skipped + unread.size
        message = S.IMPORT_DONE(fresh.size, 0) + if (skipped > 0) ". " + S.IMPORT_SKIPPED(skipped) else ""
    }

    // ---- Reading by an AI

    /** Opens or closes the door. Without it the app does not listen to anyone. */
    fun allowAi(allowed: Boolean) {
        message = null
        try {
            if (allowed) aiHost?.start() else aiHost?.stop()
            changeSettings(settings.copy(ai = allowed))
        } catch (e: Exception) {
            message = S.OPERATION_FAILED(e.message ?: e.javaClass.simpleName)
        }
    }

    fun isSharedWithAi(folder: String): Boolean = folder.trim().lowercase() in aiAccess.folders

    fun shareWithAi(folder: String, shared: Boolean) {
        val key = folder.trim().lowercase()
        saveAiAccess(aiAccess.copy(folders = if (shared) aiAccess.folders + key else aiAccess.folders - key))
    }

    private fun saveAiAccess(value: AiAccess) {
        aiAccess = value
        synchronized(queueLock) { pendingAiAccess = value }
    }

    /** Called from another thread. Only the search itself runs there, so that it does not freeze the window. */
    fun answerAi(question: Question): Answer {
        var open = false
        var allNotes = emptyList<Note>()
        var shared = emptySet<String>()
        onInterface {
            open = phase == Phase.OPEN && settings.ai
            allNotes = notes
            shared = aiAccess.folders
        }
        if (!open) return Answer(McpServer.LOCKED, isError = true)
        val result = NoteTools.run(question.tool, question.arguments, allNotes) { it.folder.trim().lowercase() in shared }

        var allowed = false
        onInterface {
            // It may have been locked, or the folder unticked, while searching
            allowed = phase == Phase.OPEN && settings.ai && aiAccess.folders.containsAll(shared)
            if (allowed && !result.isError) {
                val client = question.client.filterNot { it.isISOControl() }.take(40)
                val read = AiRead(System.currentTimeMillis(), client, question.tool, result.log.take(120))
                saveAiAccess(aiAccess.copy(reads = (aiAccess.reads + read).takeLast(MAX_AI_READS)))
            }
        }
        return if (allowed) Answer(result.text, result.isError) else Answer(McpServer.LOCKED, isError = true)
    }

    // ---- Saving

    /** Writes the queued changes. Returns false, keeping them queued, if any could not be written. */
    fun flush(): Boolean = synchronized(writeLock) {
        val batch: Map<String, Note?>
        val folderList: List<String>?
        val access: AiAccess?
        val attachments: Set<String>
        synchronized(queueLock) {
            batch = LinkedHashMap(pendingNotes).also { pendingNotes.clear() }
            folderList = pendingFolders.also { pendingFolders = null }
            access = pendingAiAccess.also { pendingAiAccess = null }
            attachments = LinkedHashSet(pendingAttachmentDeletes).also { pendingAttachmentDeletes.clear() }
        }
        val failed = batch.filter { (id, note) ->
            runCatching { if (note == null) store.deleteNote(id) else store.saveNote(note) }.isFailure
        }
        val foldersFailed = folderList != null && runCatching { store.saveFolders(folderList) }.isFailure
        val accessFailed = access != null && runCatching { store.saveAiAccess(access) }.isFailure
        // Attachments go last, once no saved note refers to them
        val attachmentsLeft = if (failed.isEmpty()) {
            attachments.filter { runCatching { store.deleteAttachment(it) }.isFailure }
        } else {
            attachments
        }
        synchronized(queueLock) {
            failed.forEach { (id, note) -> if (id !in pendingNotes) pendingNotes[id] = note }
            if (foldersFailed && pendingFolders == null) pendingFolders = folderList
            if (accessFailed && pendingAiAccess == null) pendingAiAccess = access
            pendingAttachmentDeletes += attachmentsLeft
        }
        saveFailed = failed.isNotEmpty() || foldersFailed || accessFailed
        !saveFailed
    }

    // ---- Settings

    fun changeSettings(new: Settings) {
        settings = new
        currentLanguage = Language.from(new.language)
        runCatching { writeAtomically(settingsFile, json.encodeToString(new).toByteArray()) }
    }

    private fun loadSettings(): Settings {
        val saved = runCatching {
            if (settingsFile.exists()) json.decodeFromString<Settings>(settingsFile.readText()) else null
        }.getOrNull() ?: Settings()
        currentLanguage = Language.from(saved.language)
        return saved
    }

    /** The vault may lock itself while a file dialog is open. Then there is nothing to work with. */
    private suspend fun workingOpen(block: suspend () -> Unit) {
        if (phase == Phase.OPEN) working(block)
    }

    private suspend fun working(block: suspend () -> Unit) {
        busy = true
        try {
            block()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            message = S.OPERATION_FAILED(e.message ?: e.javaClass.simpleName)
        } finally {
            busy = false
        }
    }

    private companion object {
        const val MAX_AI_READS = 100
        const val MAX_ATTACHMENT_BYTES = 100L * 1024 * 1024
    }
}
