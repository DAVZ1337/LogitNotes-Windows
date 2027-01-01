package com.logitnotes.desktop.mcp

import com.logitnotes.desktop.core.writeAtomically
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.io.IOException
import java.nio.file.Path
import kotlin.io.path.Path
import kotlin.io.path.exists
import kotlin.io.path.isDirectory
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.readText

/** Tells an AI app how to start LogitNotes. */
object ClaudeSetup {
    private val pretty = Json { prettyPrint = true; prettyPrintIndent = "  " }
    private const val FILE = "claude_desktop_config.json"

    /** The program to start, or null when the app runs from the source code. */
    fun program(): String? {
        val path = System.getProperty("jpackage.app-path") ?: return null
        // The folder of a Store app changes with each version, and its alias does not
        return if ("\\WindowsApps\\" !in path) path
        else Path(System.getenv("LOCALAPPDATA"), "Microsoft", "WindowsApps", "LogitNotes.exe").toString()
    }

    private fun entry(program: String) = buildJsonObject {
        put("command", program)
        putJsonArray("args") { add(JsonPrimitive("--mcp")) }
        System.getenv("LOGITNOTES_HOME")?.let { putJsonObject("env") { put("LOGITNOTES_HOME", it) } }
    }

    /** The format that most apps read. */
    fun configuration(program: String): String = pretty.encodeToString(JsonObject.serializer(), merged(null, program))

    private fun merged(current: JsonObject?, program: String): JsonObject {
        val servers = current?.get("mcpServers").let { if (it == null) JsonObject(emptyMap()) else it as? JsonObject }
            ?: throw IOException("mcpServers")
        return JsonObject(current.orEmpty() + ("mcpServers" to JsonObject(servers + ("logitnotes" to entry(program)))))
    }

    /** Where Claude for Windows keeps its settings, which depends on its version and on how it was installed. */
    fun claudeFolders(
        local: Path = Path(System.getenv("LOCALAPPDATA").orEmpty()), roaming: Path = Path(System.getenv("APPDATA").orEmpty())
    ): List<Path> {
        fun inside(folder: Path, pattern: String) =
            if (folder.isDirectory()) folder.listDirectoryEntries(pattern).filter { it.isDirectory() } else emptyList()
        // Recent versions leave the older folders behind without using them
        return inside(local.resolve("Claude-Data"), "*").ifEmpty {
            (inside(local.resolve("Packages"), "Claude_*").map { it.resolve("LocalCache/Roaming/Claude") } + listOf(roaming.resolve("Claude")))
                .filter { it.isDirectory() }
        }
    }

    /** Adds LogitNotes and keeps everything else. Throws, changing nothing, if a file is not what it should be. */
    fun connect(folders: List<Path>, program: String) {
        val changes = folders.map { folder ->
            val file = folder.resolve(FILE)
            val text = if (file.exists()) file.readText().removePrefix("\uFEFF") else ""
            val current = if (text.isBlank()) null else try {
                Json.parseToJsonElement(text) as JsonObject
            } catch (_: Exception) {
                throw IOException(file.toString())
            }
            file to pretty.encodeToString(JsonObject.serializer(), merged(current, program))
        }
        changes.forEach { (file, text) -> writeAtomically(file, text.toByteArray()) }
    }
}
