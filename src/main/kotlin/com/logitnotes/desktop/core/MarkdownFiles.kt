package com.logitnotes.desktop.core

import java.io.IOException
import java.net.URLDecoder
import java.nio.charset.CharacterCodingException
import java.nio.file.Path
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.io.path.outputStream

/** Plain Markdown files: the ones LogitNotes for Android writes, and the ones other apps do. */
object MarkdownFiles {
    private val DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    private const val MAX_ENTRY_BYTES = 200L * 1024 * 1024

    private val NOTE_EXTENSIONS = setOf("md", "markdown", "txt")
    private val IGNORED = setOf("__macosx", ".obsidian", ".trash", ".git", ".ds_store", "thumbs.db", "desktop.ini")

    /** `[text](path)`, where the path may have one level of parentheses. */
    private val LINK = Regex("""(!?\[[^\]\n]*])\(([^()\n]*(?:\([^()\n]*\)[^()\n]*)*)\)""")

    /** `![[file]]` or `![[file|size]]`, as Obsidian writes it. */
    private val EMBED = Regex("""!\[\[([^\]|#\n]+)[^\]\n]*]]""")

    /**
     * The files of a ZIP are only listed, and [loadFiles] reads them later.
     * @param loose files that no note uses
     * @param skipped how many files were damaged or too large
     */
    class Imported(
        val notes: List<Note>,
        val loose: List<Attachment> = emptyList(),
        val skipped: Int = 0,
        internal val entryNames: Map<String, String> = emptyMap()
    )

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

    fun isNote(name: String): Boolean = name.substringAfterLast('.', "").lowercase() in NOTE_EXTENSIONS

    /** UTF-8, or what Windows programs use when it is not. */
    fun decode(bytes: ByteArray): String {
        val utf16 = bytes.size >= 2 &&
                (bytes[0].toInt() == -1 && bytes[1].toInt() == -2 || bytes[0].toInt() == -2 && bytes[1].toInt() == -1)
        if (utf16) return String(bytes, Charsets.UTF_16)
        return try {
            bytes.decodeToString(throwOnInvalidSequence = true)
        } catch (_: CharacterCodingException) {
            String(bytes, charset("windows-1252"))
        }
    }

    fun parse(
        text: String,
        fallbackTitle: String,
        fallbackFolder: String = DEFAULT_FOLDER,
        fallbackTime: Long = System.currentTimeMillis()
    ): Note {
        val lines = text.removePrefix("\uFEFF").lines()
        var end = if (lines.first().trim() == "---") lines.drop(1).indexOfFirst { it.trim() == "---" } else -1
        // A note can also start with a horizontal rule
        fun isMetadata(line: String) = line.isBlank() || line[0].isWhitespace() || line[0] in "-#" || ':' in line
        if (end >= 0 && !lines.subList(1, end + 1).all(::isMetadata)) end = -1

        val fields = mutableMapOf<String, String>()
        var lastField = ""
        for (line in if (end < 0) emptyList() else lines.subList(1, end + 1)) {
            val item = line.trim()
            val colon = line.indexOf(':')
            if (item.startsWith("- ")) {
                fields[lastField] = listOf(fields[lastField].orEmpty(), item.drop(2)).filter { it.isNotEmpty() }.joinToString(",")
            } else if (colon > 0 && !line[0].isWhitespace()) {
                lastField = line.take(colon).trim()
                fields[lastField] = line.drop(colon + 1).trim()
            }
        }
        fun unquote(value: String) = value.trim().let {
            if (it.startsWith('"')) it.removeSurrounding("\"").replace("\\\"", "\"") else it.removeSurrounding("'")
        }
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

        val created = date("created") ?: date("updated") ?: fallbackTime
        return Note(
            id = newId(),
            title = title,
            content = body,
            folder = fields["folder"]?.let(::unquote)?.ifBlank { null } ?: fallbackFolder,
            tags = fields["tags"]?.removeSurrounding("[", "]")?.split(",")
                ?.map(::unquote)?.filter { it.isNotBlank() }.orEmpty(),
            createdAt = created,
            updatedAt = date("updated") ?: created
        )
    }

    /** ZIP files made by old Windows programs do not store their names in UTF-8. */
    private fun openZip(file: Path): ZipFile = try {
        ZipFile(file.toFile())
    } catch (_: ZipException) {
        ZipFile(file.toFile(), charset("IBM850"))
    }

    /** Null if the entry is damaged or too large. */
    private fun ZipFile.readOrNull(entry: ZipEntry): ByteArray? = try {
        getInputStream(entry).use { it.readNBytes((MAX_ENTRY_BYTES + 1).toInt()) }.takeIf { it.size <= MAX_ENTRY_BYTES }
    } catch (_: IOException) {
        null
    }

    fun readZip(file: Path): Imported = openZip(file).use { zip ->
        val entries = zip.entries().asSequence()
            .map { it.name.replace('\\', '/').trimStart('/') to it }
            .filterNot { (path, _) -> path.endsWith('/') || path.lowercase().split('/').any { it in IGNORED } }
            .toList()
        // The exporters keep attachments apart, and a text file there is not a note
        val (texts, others) = entries.partition { (path, _) ->
            isNote(path) && "attachments" !in path.split('/').dropLast(1)
        }
        val (files, tooLarge) = others.partition { (_, entry) -> entry.size <= MAX_ENTRY_BYTES }
        val entryNames = mutableMapOf<String, String>()
        val byPath = linkedMapOf<String, Attachment>()
        for ((path, entry) in files) {
            val attachment = Attachment(newId(), path.substringAfterLast('/'), entry.size)
            entryNames[attachment.id] = entry.name
            byPath[path.lowercase()] = attachment
        }
        val byName = byPath.values.associateBy { it.name.lowercase() }

        var skipped = tooLarge.size
        val notes = texts.mapNotNull { (path, entry) ->
            val bytes = zip.readOrNull(entry)
            if (bytes == null) {
                skipped++
                return@mapNotNull null
            }
            val parent = path.substringBeforeLast('/', "")
            val note = parse(
                decode(bytes),
                fallbackTitle = path.substringAfterLast('/').substringBeforeLast('.'),
                fallbackFolder = parent.substringAfterLast('/').ifBlank { DEFAULT_FOLDER },
                fallbackTime = entry.time.takeIf { it > 0 } ?: System.currentTimeMillis()
            )
            attachFiles(note, parent, byPath, byName)
        }
        val used = notes.flatMap { it.attachments }.toSet()
        Imported(notes, byPath.values.filterNot { it in used }, skipped, entryNames)
    }

    /** Turns the links to files of the ZIP into attachments of the note. */
    private fun attachFiles(
        note: Note, folder: String, byPath: Map<String, Attachment>, byName: Map<String, Attachment>
    ): Note {
        val used = linkedSetOf<Attachment>()
        fun find(target: String): Attachment? {
            val clean = target.substringBefore(" \"").trim().removeSurrounding("<", ">")
            // URLDecoder is made for forms, where + is a space
            val path = runCatching { URLDecoder.decode(clean.replace("+", "%2B"), Charsets.UTF_8) }.getOrDefault(clean)
            return byPath[resolve(folder, path)] ?: byPath[resolve("", path)]
        }

        val linked = LINK.replace(note.content) { match ->
            val file = find(match.groupValues[2]) ?: return@replace match.value
            used += file
            "${match.groupValues[1]}(attachment://${file.id})"
        }
        val content = EMBED.replace(linked) { match ->
            val target = match.groupValues[1].trim()
            val file = find(target) ?: byName[target.substringAfterLast('/').lowercase()] ?: return@replace match.value
            used += file
            "![${file.name.replace(Regex("[\\[\\]]"), "_")}](attachment://${file.id})"
        }
        return note.copy(content = content, attachments = used.toList())
    }

    private fun resolve(folder: String, path: String): String {
        val parts = mutableListOf<String>()
        for (part in "$folder/$path".replace('\\', '/').lowercase().split('/')) {
            if (part == "..") parts.removeLastOrNull() else if (part.isNotEmpty() && part != ".") parts += part
        }
        return parts.joinToString("/")
    }

    /** Reads the files one at a time, as all of them may not fit in memory. Returns the ones that could not be read. */
    fun loadFiles(file: Path, imported: Imported, wanted: List<Attachment>, save: (String, ByteArray) -> Unit): Set<Attachment> {
        if (wanted.isEmpty()) return emptySet()
        return openZip(file).use { zip ->
            wanted.filterTo(mutableSetOf()) { attachment ->
                val bytes = zip.getEntry(imported.entryNames.getValue(attachment.id))?.let { zip.readOrNull(it) }
                if (bytes != null) save(attachment.id, bytes)
                bytes == null
            }
        }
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
