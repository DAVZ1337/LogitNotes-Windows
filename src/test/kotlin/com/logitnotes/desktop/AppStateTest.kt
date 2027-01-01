package com.logitnotes.desktop

import com.logitnotes.desktop.core.DEFAULT_FOLDER
import com.logitnotes.desktop.core.Note
import com.logitnotes.desktop.core.VaultStore
import com.logitnotes.desktop.core.newId
import com.logitnotes.desktop.ui.AppState
import com.logitnotes.desktop.ui.Filter
import com.logitnotes.desktop.ui.Phase
import com.logitnotes.desktop.ui.mergeNotes
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.deleteExisting
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppStateTest {
    private val dir: Path = Files.createTempDirectory("logitnotes-state")
    private fun state() = AppState(VaultStore(dir), dir.resolve("settings.json"))
    private fun openState() = state().also { runBlocking { it.setup("password-1") } }
    private fun reopened() = state().also { assertTrue(runBlocking { it.unlock("password-1") }) }

    private fun AppState.write(title: String, content: String): String {
        newNote()
        val id = selectedId!!
        edit(id) { it.copy(title = title, content = content) }
        return id
    }

    @Test
    fun `text typed just before locking is saved`() {
        val state = openState()
        state.write("A", "último cambio")
        assertTrue(state.lock())
        assertEquals(Phase.LOCKED, state.phase)
        assertTrue(state.notes.isEmpty())
        assertEquals("último cambio", reopened().notes.single().content)
    }

    @Test
    fun `a vault with a forgotten password can be replaced by a new one`() {
        val old = openState()
        old.write("A", "vieja")
        old.addFolder("Trabajo")
        val backup = dir.resolve("copia.zip").also { it.writeText("not ours to delete") }
        runBlocking { old.eraseVault() }
        assertEquals(Phase.OPEN, old.phase, "an open vault is never erased")
        old.lock()

        runBlocking { old.eraseVault() }
        assertEquals(Phase.SETUP, old.phase)
        assertEquals(Phase.SETUP, state().phase)
        assertEquals("not ours to delete", backup.readText())

        runBlocking { old.setup("password-2") }
        assertTrue(old.notes.isEmpty())
        assertNull(old.message)
        assertFalse("Trabajo" in old.folders)
        old.write("B", "nueva")
        old.lock()
        assertFalse(runBlocking { old.unlock("password-1") })
        assertTrue(runBlocking { old.unlock("password-2") })
        assertEquals("nueva", old.notes.single().content)
    }

    @Test
    fun `a vault that could not be erased is still there`() {
        val state = openState()
        state.lock()
        // A folder with something inside cannot be deleted as if it were a file
        Files.createDirectories(dir.resolve("folders.enc/busy"))
        runBlocking { state.eraseVault() }
        assertEquals(Phase.LOCKED, state.phase)
        assertNotNull(state.message)
        assertTrue(runBlocking { state.unlock("password-1") })
    }

    @Test
    fun `an empty new note is discarded`() {
        val state = openState()
        state.newNote()
        state.newNote()
        state.lock()
        assertTrue(reopened().notes.isEmpty())
    }

    @Test
    fun `a failed save keeps the vault open and retries later`() {
        val state = openState()
        state.write("A", "texto")
        val blocker = dir.resolve("notes").also { it.writeText("a file where the folder should be") }
        assertFalse(state.lock())
        assertEquals(Phase.OPEN, state.phase)
        assertTrue(state.saveFailed)
        blocker.deleteExisting()
        assertTrue(state.lock())
        assertEquals("texto", reopened().notes.single().content)
    }

    @Test
    fun `deleting a folder keeps its notes`() {
        val state = openState()
        state.addFolder("Trabajo")
        state.show(Filter.Folder("Trabajo"))
        state.write("A", "a")
        state.renameFolder("Trabajo", DEFAULT_FOLDER)
        assertEquals(listOf(DEFAULT_FOLDER), state.folders)
        assertEquals("A", state.visibleNotes.single().title)
    }

    @Test
    fun `an attachment is deleted only when no note uses it`() = runBlocking {
        val state = openState()
        val file = dir.resolve("a.txt").also { it.writeText("hola") }
        val first = state.write("A", "a")
        val attachment = assertNotNull(state.addAttachment(first, file))
        val second = state.write("B", "b")
        state.edit(second) { it.copy(attachments = listOf(attachment)) }

        state.purge(first)
        state.flush()
        assertContentEquals("hola".toByteArray(), state.loadAttachment(attachment.id))
        state.purge(second)
        state.flush()
        assertNull(state.loadAttachment(attachment.id))
    }

    @Test
    fun `renaming a note updates the links once the title is finished`() {
        val state = openState()
        val physics = state.write("Física", "Volver a [[física]]")
        val maths = state.write("Mates", "[[Física]], [[ física |ver]] y `[[Física]]`")
        val exact = state.write("Fís", "otra")
        state.select(physics)
        for (typed in listOf("Fís", "", "Q", "Química")) state.editTitle(physics, typed)
        assertTrue(state.notes.first { it.id == maths }.content.startsWith("[[Física]]"))
        state.select(exact)

        assertEquals("[[Química]], [[Química|ver]] y `[[Física]]`", state.notes.first { it.id == maths }.content)
        assertEquals("Volver a [[Química]]", state.notes.first { it.id == physics }.content)
        state.lock()
        assertEquals(1, reopened().graph.edges.size)
    }

    @Test
    fun `renaming leaves alone the links to another note with the same title`() {
        val state = openState()
        state.addFolder("Trabajo")
        val work = state.write("Plan", "a").also { id -> state.edit(id) { it.copy(folder = "Trabajo") } }
        val home = state.write("Plan", "b")
        val fromWork = state.write("X", "[[Plan]]").also { id -> state.edit(id) { it.copy(folder = "Trabajo") } }
        val fromHome = state.write("Y", "[[Plan]]")
        state.editTitle(home, "Casa")
        state.finishRename()
        assertEquals("[[Plan]]", state.notes.first { it.id == fromWork }.content)
        assertEquals("[[Casa]]", state.notes.first { it.id == fromHome }.content)
        assertEquals(work, state.titles.find("plan", "Trabajo")?.id)
    }

    @Test
    fun `a link opens its note or creates it`() {
        val state = openState()
        val target = state.write("Destino", "x")
        val from = state.write("Origen", "[[Destino]] [[Nueva]]")
        state.query = "Origen"
        state.openLink("destino", state.notes.first { it.id == from })
        assertEquals(target, state.selectedId)
        assertEquals("", state.query)
        state.openLink("Nueva", state.notes.first { it.id == from })
        assertEquals("Nueva", state.selected!!.title)
        assertTrue(state.graph.nodes.none { it.missing })
    }

    @Test
    fun `the newest version wins and the replaced one goes to the trash`() {
        val old = Note(newId(), "N", "pc", updatedAt = 10)
        val newer = mergeNotes(listOf(old), listOf(old.copy(content = "móvil", updatedAt = 20)), "(anterior)")
        assertEquals(1, newer.updated)
        assertEquals(listOf("móvil" to false, "pc" to true), newer.changed.map { it.content to it.trashed })
        assertTrue(mergeNotes(listOf(old), listOf(old.copy(content = "viejo", updatedAt = 5)), "").changed.isEmpty())
    }

    @Test
    fun `a backup moves notes to another vault and can be opened twice`() = runBlocking {
        val state = openState()
        state.write("A", "a")
        val copy = dir.resolve("c.logitbackup")
        state.exportBackup(copy, "backup-pass")

        val other = Files.createTempDirectory("logitnotes-other")
        val target = AppState(VaultStore(other), other.resolve("s.json")).also { it.setup("password-2") }
        assertFalse(target.importBackup(copy, "wrong"))
        assertTrue(target.importBackup(copy, "backup-pass"))
        assertTrue(target.importBackup(copy, "backup-pass"))
        assertEquals("a", target.notes.single().content)
    }

    @Test
    fun `an exported zip brings back notes, folders and images, only once`() {
        val picture = dir.resolve("mi foto.png").also { it.writeText("imagen") }
        val zip = dir.resolve("export.zip")
        val source = AppState(VaultStore(dir.resolve("otra")), dir.resolve("otra.json"))
        runBlocking {
            source.setup("password-1")
            val id = source.write("Con foto", "")
            val attachment = source.addAttachment(id, picture)!!
            source.edit(id) { it.copy(folder = "Viajes", content = "![x](attachment://${attachment.id})") }
            source.write("Otra", "texto")
            source.exportMarkdown(zip)
        }

        val state = openState()
        runBlocking { state.importMarkdown(zip) }
        assertTrue(state.lock())
        val opened = reopened()
        assertEquals(setOf("Con foto", "Otra"), opened.notes.map { it.title }.toSet())
        val note = opened.notes.first { it.title == "Con foto" }
        val attachment = note.attachments.single()
        assertEquals("Viajes", note.folder)
        assertEquals("![x](attachment://${attachment.id})", note.content)
        assertEquals("imagen", runBlocking { opened.loadAttachment(attachment.id) }!!.decodeToString())

        runBlocking { opened.importMarkdown(zip) }
        assertEquals(2, opened.notes.size)
    }
}
