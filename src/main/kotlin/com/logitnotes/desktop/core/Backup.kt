package com.logitnotes.desktop.core

import kotlinx.serialization.Serializable
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.io.path.readBytes

/** Password protected copy of the whole vault. The format is described in the design document. */
object Backup {
    private val MAGIC = "LOGITBK1".toByteArray()
    private const val CONTEXT = "logitnotes-backup-1"
    private const val HEADER_BYTES = 8 + 4 + Crypto.SALT_BYTES

    class NotABackupException : IOException("Not a LogitNotes backup")

    @Serializable
    private data class Index(val notes: List<Note>, val folders: List<String>)

    class Content(val notes: List<Note>, val folders: List<String>, val attachments: Map<String, ByteArray>)

    fun write(file: Path, password: String, notes: List<Note>, folders: List<String>, loadAttachment: (String) -> ByteArray) {
        val zip = ByteArrayOutputStream()
        ZipOutputStream(zip).use { out ->
            out.putNextEntry(ZipEntry("backup.json"))
            out.write(json.encodeToString(Index(notes, folders)).toByteArray())
            out.closeEntry()
            for (id in notes.flatMap { it.attachments }.map { it.id }.distinct()) {
                out.putNextEntry(ZipEntry("attachments/$id"))
                out.write(loadAttachment(id))
                out.closeEntry()
            }
        }
        val salt = Crypto.randomBytes(Crypto.SALT_BYTES)
        val key = Crypto.deriveKey(password, salt, Crypto.ITERATIONS)
        val header = ByteBuffer.allocate(HEADER_BYTES).put(MAGIC).putInt(Crypto.ITERATIONS).put(salt).array()
        writeAtomically(file, header + Crypto.encrypt(key, zip.toByteArray(), CONTEXT))
    }

    /** Throws GeneralSecurityException when the password is wrong or the file was altered. */
    fun read(file: Path, password: String): Content {
        val data = file.readBytes()
        if (data.size < HEADER_BYTES || !data.copyOf(MAGIC.size).contentEquals(MAGIC)) throw NotABackupException()
        val iterations = ByteBuffer.wrap(data).getInt(MAGIC.size)
        if (iterations !in 100_000..10_000_000) throw NotABackupException()
        val salt = data.copyOfRange(MAGIC.size + 4, HEADER_BYTES)
        val key = Crypto.deriveKey(password, salt, iterations)
        val plain = Crypto.decrypt(key, data.copyOfRange(HEADER_BYTES, data.size), CONTEXT)

        var index: Index? = null
        val attachments = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(plain)).use { zip ->
            generateSequence { zip.nextEntry }.forEach { entry ->
                when {
                    entry.name == "backup.json" -> index = json.decodeFromString(zip.readBytes().decodeToString())
                    entry.name.startsWith("attachments/") ->
                        attachments[entry.name.removePrefix("attachments/")] = zip.readBytes()
                }
            }
        }
        val found = index ?: throw NotABackupException()
        found.notes.forEach { note ->
            requireValidId(note.id)
            note.attachments.forEach { requireValidId(it.id) }
        }
        return Content(found.notes, found.folders, attachments)
    }
}
