package com.logitnotes.desktop.mcp

import com.logitnotes.desktop.core.Note
import com.logitnotes.desktop.core.Titles
import com.logitnotes.desktop.core.json
import com.logitnotes.desktop.core.linkedTitles
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.text.Normalizer
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** [log] says in a few words what was read, for the person to see. */
class ToolResult(val text: String, val isError: Boolean = false, val log: String = "")

/** What an AI can do with the notes. Everything here only reads. */
object NoteTools {
    private const val MAX_RESULTS = 50
    private const val PAGE = 40_000
    private val ACCENTS = Regex("\\p{Mn}+")

    private class BadArguments(message: String) : Exception(message)

    val definitions: JsonArray = kotlinx.serialization.json.buildJsonArray {
        fun tool(name: String, title: String, description: String, required: List<String>, properties: JsonObjectBuilder.() -> Unit) =
            addJsonObject {
                put("name", name)
                put("title", title)
                put("description", description)
                putJsonObject("inputSchema") {
                    put("type", "object")
                    putJsonObject("properties", properties)
                    if (required.isNotEmpty()) putJsonArray("required") { required.forEach { add(JsonPrimitive(it)) } }
                    put("additionalProperties", false)
                }
                putJsonObject("annotations") {
                    put("title", title)
                    put("readOnlyHint", true)
                    put("destructiveHint", false)
                    put("idempotentHint", true)
                    put("openWorldHint", false)
                }
            }

        fun JsonObjectBuilder.property(name: String, type: String, description: String) =
            putJsonObject(name) { put("type", type); put("description", description) }

        tool("list_folders", "List folders", "Lists the folders and tags of LogitNotes that the user shares.", emptyList()) {}
        tool("list_notes", "List notes", "Lists notes, the most recently edited first, without their text.", emptyList()) {
            property("folder", "string", "Only notes in this folder")
            property("tag", "string", "Only notes with this tag")
            property("offset", "integer", "How many notes to skip, to see more than $MAX_RESULTS")
        }
        tool(
            "search_notes", "Search notes",
            "Finds notes that contain every word of the query in their title, tags or text, ignoring case and accents. " +
                    "Returns an excerpt; use read_note for the whole text.", listOf("query")
        ) {
            property("query", "string", "Words to look for")
            property("folder", "string", "Only notes in this folder")
        }
        tool("read_note", "Read a note", "Returns the Markdown text of one note.", listOf("id")) {
            property("id", "string", "The id of the note, or its exact title")
            property("offset", "integer", "Where to go on reading a long note")
        }
        tool(
            "related_notes", "Related notes",
            "Returns the notes that a note links to with [[Title]] and the ones that link to it.", listOf("id")
        ) {
            property("id", "string", "The id of the note, or its exact title")
        }
    }

    val names: Set<String> = definitions.map { ((it as JsonObject)["name"] as JsonPrimitive).content }.toSet()

    /**
     * @param notes all of them, because a link has to lead to the same note as in the app
     * @param isShared whether the AI may know that a note exists
     */
    fun run(tool: String, arguments: JsonObject, notes: List<Note>, isShared: (Note) -> Boolean): ToolResult {
        val active = notes.filterNot { it.trashed }
        val shared = active.filter(isShared).sortedByDescending { it.updatedAt }
        if (shared.isEmpty()) return ToolResult(
            "The user is not sharing any notes. They can choose folders in LogitNotes, under Settings > Connect an AI.", true
        )
        return try {
            when (tool) {
                "list_folders" -> listFolders(shared)
                "list_notes" -> listNotes(shared, arguments)
                "search_notes" -> search(shared, arguments)
                "read_note" -> read(shared, arguments)
                "related_notes" -> related(active, shared, arguments)
                else -> ToolResult("Unknown tool", true)
            }
        } catch (e: BadArguments) {
            ToolResult(e.message!!, true)
        }
    }

    private fun JsonObject.text(name: String): String? =
        (this[name] as? JsonPrimitive)?.contentOrNull?.trim()?.ifEmpty { null }

    private fun JsonObject.required(name: String) = text(name) ?: throw BadArguments("\"$name\" is missing")
    private fun JsonObject.offset() = ((this["offset"] as? JsonPrimitive)?.intOrNull ?: 0).coerceAtLeast(0)

    private fun answer(build: JsonObjectBuilder.() -> Unit) = json.encodeToString(JsonObject.serializer(), buildJsonObject(build))

    private fun JsonObjectBuilder.describe(note: Note) {
        put("id", note.id)
        put("title", note.title)
        put("folder", note.folder)
        if (note.tags.isNotEmpty()) putJsonArray("tags") { note.tags.forEach { add(JsonPrimitive(it)) } }
        put("updated", Instant.ofEpochMilli(note.updatedAt).atZone(ZoneId.systemDefault()).toOffsetDateTime().truncatedTo(ChronoUnit.SECONDS).toString())
    }

    private fun listFolders(shared: List<Note>) = ToolResult(answer {
        putJsonArray("folders") {
            shared.groupBy { it.folder.lowercase() }.values.forEach { addJsonObject { put("name", it.first().folder); put("notes", it.size) } }
        }
        putJsonArray("tags") { shared.flatMap { it.tags }.distinct().sorted().forEach { add(JsonPrimitive(it)) } }
    })

    private fun listNotes(shared: List<Note>, arguments: JsonObject): ToolResult {
        val folder = arguments.text("folder")
        val tag = arguments.text("tag")
        val offset = arguments.offset()
        val found = shared.filter { note ->
            (folder == null || note.folder.equals(folder, true)) && (tag == null || note.tags.any { it.equals(tag, true) })
        }
        return ToolResult(answer {
            put("total", found.size)
            putJsonArray("notes") { found.drop(offset).take(MAX_RESULTS).forEach { addJsonObject { describe(it) } } }
            if (offset + MAX_RESULTS < found.size) put("next_offset", offset + MAX_RESULTS)
        })
    }

    private fun plain(text: String) = Normalizer.normalize(text, Normalizer.Form.NFD).replace(ACCENTS, "").lowercase()

    private fun search(shared: List<Note>, arguments: JsonObject): ToolResult {
        val query = arguments.required("query").take(200)
        val folder = arguments.text("folder")
        val words = plain(query).split(Regex("\\s+")).filter { it.isNotEmpty() }
        val found = shared.filter { folder == null || it.folder.equals(folder, true) }.mapNotNull { note ->
            val title = plain(note.title)
            val all = title + "\n" + plain(note.tags.joinToString(" ")) + "\n" + plain(note.content)
            if (words.all { it in all }) note to words.count { it in title } else null
        }.sortedByDescending { it.second }.map { it.first }
        return ToolResult(answer {
            put("total", found.size)
            putJsonArray("notes") {
                found.take(MAX_RESULTS).forEach { addJsonObject { describe(it); put("excerpt", excerpt(it.content, words)) } }
            }
        }, log = "\"$query\"")
    }

    private fun excerpt(content: String, words: List<String>): String {
        // Line by line, because taking out accents can move the positions
        val lines = content.lines().filter { it.isNotBlank() }
        val start = lines.indexOfFirst { line -> plain(line).let { text -> words.any { it in text } } }.coerceAtLeast(0)
        val first = lines.getOrNull(start) ?: return ""
        val at = words.map { plain(first).indexOf(it) }.filter { it >= 0 }.minOrNull() ?: 0
        return (first.drop((at - 80).coerceAtLeast(0)) + "\n" + lines.drop(start + 1).take(3).joinToString("\n")).take(300).trim()
    }

    /** A note that exists but is not shared gets the same answer as one that does not exist. */
    private fun find(shared: List<Note>, arguments: JsonObject): Note {
        val id = arguments.required("id")
        return shared.firstOrNull { it.id == id } ?: shared.firstOrNull { it.title.trim().equals(id, true) }
        ?: throw BadArguments("There is no shared note with that id or title. Use search_notes to find it.")
    }

    private fun read(shared: List<Note>, arguments: JsonObject): ToolResult {
        val note = find(shared, arguments)
        val offset = arguments.offset()
        val text = note.content.drop(offset).take(PAGE)
        return ToolResult(answer {
            describe(note)
            if (note.attachments.isNotEmpty()) putJsonArray("attachments_not_shared") {
                note.attachments.forEach { add(JsonPrimitive(it.name)) }
            }
            put("content", text)
            if (offset + text.length < note.content.length) put("next_offset", offset + text.length)
        }, log = note.title)
    }

    private fun related(active: List<Note>, shared: List<Note>, arguments: JsonObject): ToolResult {
        val note = find(shared, arguments)
        val titles = Titles(active)
        val sharedIds = shared.map { it.id }.toSet()
        val targets = linkedTitles(note.content).map { it to titles.find(it, note.folder)?.takeIf { target -> target.id in sharedIds } }
        val backlinks = shared.filter { from ->
            from.id != note.id && linkedTitles(from.content).any { titles.find(it, from.folder)?.id == note.id }
        }
        return ToolResult(answer {
            putJsonArray("links_to") { targets.mapNotNull { it.second }.distinct().forEach { addJsonObject { describe(it) } } }
            putJsonArray("linked_from") { backlinks.forEach { addJsonObject { describe(it) } } }
            putJsonArray("missing_or_not_shared") { targets.filter { it.second == null }.forEach { add(JsonPrimitive(it.first)) } }
        }, log = note.title)
    }
}
