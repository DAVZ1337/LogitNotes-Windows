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
}
