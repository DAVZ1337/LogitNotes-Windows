package com.logitnotes.desktop

import com.logitnotes.desktop.core.Attachment
import com.logitnotes.desktop.core.Backup
import com.logitnotes.desktop.core.MarkdownFiles
import com.logitnotes.desktop.core.Note
import com.logitnotes.desktop.core.VaultStore
import com.logitnotes.desktop.core.newId
import java.nio.charset.Charset
import java.nio.file.Files
import java.nio.file.Path
import java.security.GeneralSecurityException
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.io.path.outputStream
import kotlin.io.path.readBytes
import kotlin.io.path.writeBytes
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CoreTest {
    private val dir: Path = Files.createTempDirectory("logitnotes-test")
    private val note = Note(newId(), "Título", "contenido secreto", "Trabajo", listOf("a", "b"))

    private fun newStore() = VaultStore(dir).apply { create("password-1") }

    @Test
    fun `a note survives closing and opening the vault`() {
        newStore().saveNote(note)
        val reopened = VaultStore(dir)
        assertFalse(reopened.unlock("password-2"))
        assertTrue(reopened.unlock("password-1"))
        assertEquals(listOf(note), reopened.loadNotes().notes)
    }

    @Test
    fun `nothing readable reaches the disk`() {
        newStore().apply {
            saveNote(note)
            saveFolders(listOf("Trabajo"))
            saveAttachment(newId(), "contenido secreto".toByteArray())
        }
        Files.walk(dir).filter(Files::isRegularFile).forEach { file ->
            val text = file.readBytes().decodeToString()
            assertFalse("secreto" in text || "Trabajo" in text, "$file")
        }
    }

    @Test
    fun `changing the password keeps the notes`() {
        val store = newStore().apply { saveNote(note) }
        assertFalse(store.changePassword("wrong", "password-2"))
        assertTrue(store.changePassword("password-1", "password-2"))
        val reopened = VaultStore(dir)
        assertFalse(reopened.unlock("password-1"))
        assertTrue(reopened.unlock("password-2"))
        assertEquals(note, reopened.loadNotes().notes.single())
    }

    @Test
    fun `a damaged or swapped file is reported and does not hide the rest`() {
        val store = newStore()
        val swapped = newId()
        store.saveNote(note)
        val notes = dir.resolve("notes")
        notes.resolve("${newId()}.enc").writeText("damaged")
        notes.resolve("$swapped.enc").writeBytes(notes.resolve("${note.id}.enc").readBytes())
        val loaded = store.loadNotes()
        assertEquals(listOf(note), loaded.notes)
        assertEquals(2, loaded.unreadable)
    }

    @Test
    fun `only one instance can hold the vault`() {
        assertTrue(VaultStore(dir).acquireInstanceLock())
        // Within one JVM a second lock throws instead of returning null
        assertTrue(runCatching { VaultStore(dir).acquireInstanceLock() }.getOrDefault(false).not())
    }

    @Test
    fun `ids cannot escape the vault folder`() {
        assertFailsWith<IllegalArgumentException> { newStore().saveNote(note.copy(id = "../../evil")) }
    }

    @Test
    fun `a backup round trip needs the password and detects changes`() {
        val attachment = Attachment(newId(), "a.bin", 3)
        val file = dir.resolve("copy.logitbackup")
        Backup.write(file, "backup-pass", listOf(note.copy(attachments = listOf(attachment))), listOf("Vacía")) {
            byteArrayOf(1, 2, 3)
        }
        val content = Backup.read(file, "backup-pass")
        assertEquals(note.id, content.notes.single().id)
        assertEquals(listOf("Vacía"), content.folders)
        assertContentEquals(byteArrayOf(1, 2, 3), content.attachments.getValue(attachment.id))

        assertFailsWith<GeneralSecurityException> { Backup.read(file, "other-pass") }
        file.writeBytes(file.readBytes().also { it[it.size - 1] = (it.last() + 1).toByte() })
        assertFailsWith<GeneralSecurityException> { Backup.read(file, "backup-pass") }
        file.writeText("not a backup")
        assertFailsWith<Backup.NotABackupException> { Backup.read(file, "backup-pass") }
    }

    @Test
    fun `markdown round trip keeps the note`() {
        val original = note.copy(title = "Con \"comillas\" --- y guiones", content = "uno\n\n---\n\ndos")
        val parsed = MarkdownFiles.parse(MarkdownFiles.format(original), "x")
        assertEquals(original.title, parsed.title)
        assertEquals(original.content, parsed.content)
        assertEquals(original.folder, parsed.folder)
        assertEquals(original.tags, parsed.tags)
    }

    @Test
    fun `markdown without metadata uses its heading or the file name`() {
        assertEquals("Hola", MarkdownFiles.parse("# Hola\n\ntexto", "archivo").title)
        assertEquals("archivo", MarkdownFiles.parse("texto", "archivo").title)
        assertEquals("archivo", MarkdownFiles.parse("", "archivo").title)
    }

    @Test
    fun `reads the zip that the Android app exports`() {
        val zip = dir.resolve("android.zip")
        ZipOutputStream(zip.outputStream()).use { out ->
            out.putNextEntry(ZipEntry("Trabajo/Nota.md"))
            out.write("---\ntitle: \"Nota\"\nfolder: \"Trabajo\"\ntags: [\"x\", \"y\"]\ncreated: \"2026-01-02 03:04\"\nupdated: \"2026-01-02 03:05\"\n---\n\n# Nota\n\nhola\n".toByteArray())
            out.putNextEntry(ZipEntry("attachments/foto.jpg"))
            out.write(byteArrayOf(9))
        }
        val imported = MarkdownFiles.readZip(zip)
        val parsed = imported.notes.single()
        assertEquals(listOf("Nota", "hola", "Trabajo"), listOf(parsed.title, parsed.content, parsed.folder))
        assertEquals(listOf("x", "y"), parsed.tags)
        assertEquals(60_000, parsed.updatedAt - parsed.createdAt)
        assertEquals(listOf("foto.jpg"), imported.loose.map { it.name })
    }

    @Test
    fun `notes with the same title are exported to different files`() {
        val zip = dir.resolve("out.zip")
        MarkdownFiles.writeZip(zip, listOf(note, note.copy(id = newId(), title = "TÍTULO"))) { ByteArray(0) }
        assertEquals(2, ZipFile(zip.toFile()).use { it.size() })
    }

    private fun zipOf(vararg files: Pair<String, ByteArray>, charset: Charset = Charsets.UTF_8): Path {
        val zip = Files.createTempFile(dir, "import", ".zip")
        ZipOutputStream(zip.outputStream(), charset).use { out ->
            for ((name, bytes) in files) {
                out.putNextEntry(ZipEntry(name))
                out.write(bytes)
            }
        }
        return zip
    }

    @Test
    fun `reads every note of a zip made with other apps`() {
        val imported = MarkdownFiles.readZip(
            zipOf(
                "Boveda/Ideas/uno.md" to "uno".toByteArray(),
                "Boveda/Ideas/dos.TXT" to "dos".toByteArray(),
                "Boveda\\Casa\\tres.markdown" to "tres".toByteArray(),
                "cuatro.md" to "cuatro".toByteArray(),
                "Boveda/.obsidian/plugin.md" to "no".toByteArray(),
                "__MACOSX/Boveda/._uno.md" to "no".toByteArray()
            )
        )
        assertEquals(
            listOf("uno" to "Ideas", "dos" to "Ideas", "tres" to "Casa", "cuatro" to "General"),
            imported.notes.map { it.title to it.folder }
        )
        assertTrue(imported.loose.isEmpty())
        assertEquals(0, imported.skipped)
    }

    @Test
    fun `reads accents in old zip names and in files that are not UTF-8`() {
        val zip = zipOf(
            "Música/Canción.txt" to "año".toByteArray(charset("windows-1252")),
            "Música/Otra.txt" to byteArrayOf(-1, -2) + "señal".toByteArray(Charsets.UTF_16LE),
            charset = charset("IBM850")
        )
        val notes = MarkdownFiles.readZip(zip).notes
        assertEquals(listOf("Canción", "Otra"), notes.map { it.title })
        assertEquals(listOf("Música", "Música"), notes.map { it.folder })
        assertEquals(listOf("año", "señal"), notes.map { it.content })
    }

    @Test
    fun `files in a zip are attached to the notes that use them`() {
        val imported = MarkdownFiles.readZip(
            zipOf(
                "B/Notas/a.md" to "![x](../img/mi%20foto%20(2).png)\n![[otra.png|300]]\n[web](https://a.b/c.png)".toByteArray(),
                "B/img/mi foto (2).png" to byteArrayOf(1),
                "B/img/otra.png" to byteArrayOf(2, 2),
                "B/suelto.pdf" to byteArrayOf(3)
            )
        )
        val parsed = imported.notes.single()
        val (photo, other) = parsed.attachments
        assertEquals(listOf("mi foto (2).png", "otra.png"), listOf(photo.name, other.name))
        assertEquals(
            "![x](attachment://${photo.id})\n![otra.png](attachment://${other.id})\n[web](https://a.b/c.png)", parsed.content
        )
        assertEquals(listOf("suelto.pdf"), imported.loose.map { it.name })
    }

    @Test
    fun `reads tag lists and does not take rules for metadata`() {
        assertEquals(listOf("a", "b c"), MarkdownFiles.parse("---\ntags:\n  - a\n  - 'b c'\n---\nhola", "x").tags)
        val text = "---\nprimero\n---\nsegundo"
        assertEquals(text, MarkdownFiles.parse(text, "x").content)
    }
}
