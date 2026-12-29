package com.logitnotes.desktop.core

import java.nio.file.Path
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.io.path.outputStream

/** Plain Markdown files, compatible with the ones LogitNotes for Android writes. */
object MarkdownFiles {
    private val DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    private const val MAX_ENTRY_BYTES = 200L * 1024 * 1024

    class Imported(val notes: List<Note>, val looseFiles: Map<String, ByteArray>)

    fun format(note: Note): String = buildString {
        fun quote(text: String) = "\"" + text.replace("\"", "\\\"") + "\""
        fun date(millis: Long) = DATE.format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))
        appendLine("---")
        appendLine("title: ${quote(note.title)}")
        appendLine("folder: ${quote(note.folder)}")
        appendLine("tags: [${note.tags.joinToString(", ", transform = ::quote)}]")
        appendLine("created: ${quote(date(note.createdAt))}")
        appendLine("updated: ${quote(date(note.updatedAt))}")
        appendLine("---")
        appendLine()
        appendLine("# ${note.title}")
        appendLine()
        append(note.content)
    }

    fun parse(text: String, fallbackTitle: String): Note {
        val lines = text.removePrefix("\uFEFF").lines()
        val end = if (lines.first().trim() == "---") lines.drop(1).indexOfFirst { it.trim() == "---" } else -1
        val fields = if (end < 0) emptyMap() else lines.subList(1, end + 1).mapNotNull { line ->
            val colon = line.indexOf(':')
            if (colon < 0) null else line.take(colon).trim() to line.drop(colon + 1).trim()
        }.toMap()
        fun unquote(value: String) = value.trim().removeSurrounding("\"").replace("\\\"", "\"")
        fun date(name: String) = fields[name]?.let {
            runCatching {
                LocalDateTime.parse(unquote(it), DATE).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            }.getOrNull()
        }

        var body = (if (end < 0) lines else lines.drop(end + 2)).joinToString("\n").trim()
        val heading = body.lineSequence().first().takeIf { it.startsWith("# ") }?.removePrefix("# ")?.trim()
        val title = fields["title"]?.let(::unquote)?.ifBlank { null } ?: heading ?: fallbackTitle
        // The exporter repeats the title as a heading
        if (heading == title) body = body.substringAfter('\n', "").trim()

        val created = date("created") ?: System.currentTimeMillis()
        return Note(
            id = newId(),
            title = title,
            content = body,
            folder = fields["folder"]?.let(::unquote)?.ifBlank { null } ?: DEFAULT_FOLDER,
            tags = fields["tags"]?.removeSurrounding("[", "]")?.split(",")
                ?.map(::unquote)?.filter { it.isNotBlank() }.orEmpty(),
            createdAt = created,
            updatedAt = date("updated") ?: created
        )
    }

    fun readZip(file: Path): Imported {
        val notes = mutableListOf<Note>()
        val loose = linkedMapOf<String, ByteArray>()
        ZipFile(file.toFile()).use { zip ->
            for (entry in zip.entries().asSequence().filterNot { it.isDirectory }) {
                val bytes = zip.getInputStream(entry).use { it.readNBytes((MAX_ENTRY_BYTES + 1).toInt()) }
                require(bytes.size <= MAX_ENTRY_BYTES) { "${entry.name} is too large" }
                val name = entry.name.substringAfterLast('/')
                if (entry.name.startsWith("attachments/")) {
                    loose[uniqueName(name, loose.keys)] = bytes
                } else if (name.endsWith(".md", ignoreCase = true)) {
                    notes += parse(bytes.decodeToString(), name.dropLast(3))
                }
            }
        }
        return Imported(notes, loose)
    }

    fun writeZip(file: Path, notes: List<Note>, loadAttachment: (String) -> ByteArray) {
        val used = mutableSetOf<String>()
        ZipOutputStream(file.outputStream()).use { zip ->
            fun add(path: String, bytes: ByteArray) {
                zip.putNextEntry(ZipEntry(path))
                zip.write(bytes)
                zip.closeEntry()
            }
            for (note in notes) {
                var content = note.content
                for (attachment in note.attachments) {
                    val path = uniqueName("attachments/${safeFileName(attachment.name)}", used).also(used::add)
                    add(path, loadAttachment(attachment.id))
                    val up = if (note.folder == DEFAULT_FOLDER) "" else "../"
                    content = content.replace("attachment://${attachment.id}", up + path.replace(" ", "%20"))
                }
                val folder = if (note.folder == DEFAULT_FOLDER) "" else safeFileName(note.folder) + "/"
                val path = uniqueName("$folder${safeFileName(note.title)}.md", used).also(used::add)
                add(path, format(note.copy(content = content)).toByteArray())
            }
        }
    }

    fun safeFileName(name: String): String =
        name.map { if (it.isISOControl() || it in "\\/:*?\"<>|") '_' else it }.joinToString("")
            .trim().trimEnd('.').take(80).trim().ifBlank { "nota" }

    /** Compared ignoring case, as Windows does. */
    private fun uniqueName(name: String, used: Collection<String>): String {
        fun taken(candidate: String) = used.any { it.equals(candidate, ignoreCase = true) }
        if (!taken(name)) return name
        val dot = name.lastIndexOf('.').takeIf { it > name.lastIndexOf('/') } ?: name.length
        return generateSequence(2) { it + 1 }
            .map { "${name.take(dot)} ($it)${name.drop(dot)}" }
            .first { !taken(it) }
    }
}
