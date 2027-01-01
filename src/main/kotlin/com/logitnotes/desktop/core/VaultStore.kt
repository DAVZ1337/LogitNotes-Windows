package com.logitnotes.desktop.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.FileOutputStream
import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.channels.FileLock
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.WRITE
import java.security.GeneralSecurityException
import java.util.Base64
import javax.crypto.SecretKey
import kotlin.io.path.deleteIfExists
import kotlin.io.path.exists
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readBytes
import kotlin.io.path.readText

val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

/** Encrypted vault on disk. Everything except the key header is AES-256-GCM. */
class VaultStore(private val dir: Path) {

    @Serializable
    private data class Header(val version: Int, val iterations: Int, val salt: String, val wrappedKey: String)

    class LoadedNotes(val notes: List<Note>, val unreadable: Int)

    private val headerFile = dir.resolve("vault.json")
    private val notesDir = dir.resolve("notes")
    private val attachmentsDir = dir.resolve("attachments")
    private val foldersFile = dir.resolve("folders.enc")
    private val aiFile = dir.resolve("ai.enc")

    @Volatile
    private var dataKey: SecretKey? = null
    private var instanceLock: FileLock? = null

    val exists: Boolean get() = headerFile.exists()

    /** Two running copies would overwrite each other. Returns false if another one is open. */
    fun acquireInstanceLock(): Boolean {
        Files.createDirectories(dir)
        val channel = FileChannel.open(dir.resolve(".lock"), CREATE, WRITE)
        instanceLock = channel.tryLock()
        if (instanceLock == null) channel.close()
        return instanceLock != null
    }

    fun create(password: String) {
        check(!exists) { "The vault already exists" }
        val key = Crypto.aesKey(Crypto.randomBytes(32))
        writeHeader(key, password)
        dataKey = key
    }

    fun unlock(password: String): Boolean {
        dataKey = unwrapKey(password) ?: return false
        return true
    }

    fun lock() {
        dataKey = null
    }

    /**
     * Deletes the vault, for when its password is lost. The header goes last, so that if a file
     * cannot be deleted the vault is still there and this can be tried again.
     */
    fun erase() {
        lock()
        for (folder in listOf(notesDir, attachmentsDir)) {
            if (folder.exists()) folder.listDirectoryEntries("*.{enc,enc.tmp}").forEach { it.deleteIfExists() }
        }
        foldersFile.deleteIfExists()
        aiFile.deleteIfExists()
        headerFile.deleteIfExists()
    }

    /** The data key does not change, so a single atomic write replaces the password. */
    fun changePassword(current: String, new: String): Boolean {
        writeHeader(unwrapKey(current) ?: return false, new)
        return true
    }

    private fun writeHeader(key: SecretKey, password: String) {
        val salt = Crypto.randomBytes(Crypto.SALT_BYTES)
        val passwordKey = Crypto.deriveKey(password, salt, Crypto.ITERATIONS)
        val base64 = Base64.getEncoder()
        val header = Header(
            version = 1,
            iterations = Crypto.ITERATIONS,
            salt = base64.encodeToString(salt),
            wrappedKey = base64.encodeToString(Crypto.encrypt(passwordKey, key.encoded, "key"))
        )
        writeAtomically(headerFile, json.encodeToString(header).toByteArray())
    }

    private fun unwrapKey(password: String): SecretKey? {
        val header = json.decodeFromString<Header>(headerFile.readText())
        val base64 = Base64.getDecoder()
        val passwordKey = Crypto.deriveKey(password, base64.decode(header.salt), header.iterations)
        return try {
            Crypto.aesKey(Crypto.decrypt(passwordKey, base64.decode(header.wrappedKey), "key"))
        } catch (_: GeneralSecurityException) {
            null
        }
    }

    private fun key() = dataKey ?: error("The vault is locked")

    fun loadNotes(): LoadedNotes {
        if (!notesDir.exists()) return LoadedNotes(emptyList(), 0)
        val files = notesDir.listDirectoryEntries("*.enc")
        val notes = files.mapNotNull { file ->
            // One damaged file must not hide the rest. It is left untouched on disk.
            runCatching {
                val id = file.name.removeSuffix(".enc")
                json.decodeFromString<Note>(Crypto.decrypt(key(), file.readBytes(), "note:$id").decodeToString())
            }.getOrNull()
        }
        return LoadedNotes(notes, files.size - notes.size)
    }

    fun saveNote(note: Note) {
        val plain = json.encodeToString(note).toByteArray()
        writeAtomically(noteFile(note.id), Crypto.encrypt(key(), plain, "note:${note.id}"))
    }

    fun deleteNote(id: String) {
        noteFile(id).deleteIfExists()
    }

    fun loadFolders(): List<String> =
        if (!foldersFile.exists()) emptyList()
        else runCatching {
            json.decodeFromString<List<String>>(
                Crypto.decrypt(key(), foldersFile.readBytes(), "folders").decodeToString()
            )
        }.getOrDefault(emptyList())

    fun saveFolders(folders: List<String>) =
        writeAtomically(foldersFile, Crypto.encrypt(key(), json.encodeToString(folders).toByteArray(), "folders"))

    /** If it cannot be read, nothing is shared. */
    fun loadAiAccess(): AiAccess =
        if (!aiFile.exists()) AiAccess()
        else runCatching {
            json.decodeFromString<AiAccess>(Crypto.decrypt(key(), aiFile.readBytes(), "ai").decodeToString())
        }.getOrDefault(AiAccess())

    fun saveAiAccess(access: AiAccess) =
        writeAtomically(aiFile, Crypto.encrypt(key(), json.encodeToString(access).toByteArray(), "ai"))

    fun saveAttachment(id: String, bytes: ByteArray) =
        writeAtomically(attachmentFile(id), Crypto.encrypt(key(), bytes, "attachment:$id"))

    fun loadAttachment(id: String): ByteArray =
        Crypto.decrypt(key(), attachmentFile(id).readBytes(), "attachment:$id")

    fun hasAttachment(id: String): Boolean = attachmentFile(id).exists()

    fun deleteAttachment(id: String) {
        attachmentFile(id).deleteIfExists()
    }

    private fun noteFile(id: String): Path = notesDir.resolve("${id.also(::requireValidId)}.enc")
    private fun attachmentFile(id: String): Path = attachmentsDir.resolve("${id.also(::requireValidId)}.enc")
}

/** Replaces [file] in one step, so a crash leaves either the old content or the new one. */
fun writeAtomically(file: Path, bytes: ByteArray) {
    Files.createDirectories(file.parent)
    val tmp = file.resolveSibling("${file.name}.tmp")
    try {
        FileOutputStream(tmp.toFile()).use {
            it.write(bytes)
            it.fd.sync()
        }
        // Antivirus and indexers can hold a file open for a moment on Windows
        for (attempt in 1..5) {
            try {
                Files.move(tmp, file, ATOMIC_MOVE, REPLACE_EXISTING)
                return
            } catch (e: IOException) {
                if (attempt == 5) throw e
                Thread.sleep(40L * attempt)
            }
        }
    } finally {
        tmp.deleteIfExists()
    }
}
