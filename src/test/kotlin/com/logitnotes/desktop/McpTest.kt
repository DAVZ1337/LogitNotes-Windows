package com.logitnotes.desktop

import com.logitnotes.desktop.core.Note
import com.logitnotes.desktop.core.VaultStore
import com.logitnotes.desktop.core.json
import com.logitnotes.desktop.core.newId
import com.logitnotes.desktop.mcp.Answer
import com.logitnotes.desktop.mcp.ClaudeSetup
import com.logitnotes.desktop.mcp.McpServer
import com.logitnotes.desktop.mcp.NoteTools
import com.logitnotes.desktop.mcp.Question
import com.logitnotes.desktop.mcp.askApp
import com.logitnotes.desktop.ui.AppState
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.IOException
import java.nio.file.Files
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class McpTest {
    private val dir = Files.createTempDirectory("ln-mcp")
    private val trip = Note(newId(), "Viaje", "Coger el avión a Japón.\nVer [[Diario]] y [[Hotel]] y [[Nada]]", "Viajes", listOf("plan"))
    private val hotel = Note(newId(), "Hotel", "x".repeat(50_000), "Viajes")
    private val diary = Note(newId(), "Diario", "Secreto de Japón, ver [[Viaje]]", "Privado")
    private val binned = Note(newId(), "Viejo", "Japón", "Viajes", trashed = true)

    private fun run(tool: String, vararg arguments: Pair<String, Any>) = NoteTools.run(
        tool, JsonObject(arguments.associate { (k, v) -> k to if (v is Int) JsonPrimitive(v) else JsonPrimitive(v.toString()) }),
        listOf(trip, hotel, diary, binned)
    ) { it.folder == "Viajes" }

    private fun parse(text: String) = json.parseToJsonElement(text).jsonObject
    private fun JsonObject.titles(name: String) = this[name]!!.jsonArray.map { it.jsonObject["title"]!!.jsonPrimitive.content }

    @Test
    fun `only notes in shared folders can be seen`() {
        assertEquals(listOf("Viaje"), parse(run("search_notes", "query" to "JAPON avion").text).titles("notes"))
        assertEquals(setOf("Viaje", "Hotel"), parse(run("list_notes").text).titles("notes").toSet())
        assertFalse("Privado" in run("list_folders").text)
        val hidden = run("read_note", "id" to diary.id)
        assertTrue(hidden.isError)
        assertEquals(run("read_note", "id" to newId()).text, hidden.text)
        assertTrue(run("read_note", "id" to binned.id).isError)
        assertTrue(run("read_note").isError)
    }

    @Test
    fun `a link to a note that is not shared looks like a broken one`() {
        val related = parse(run("related_notes", "id" to "viaje").text)
        assertEquals(listOf("Hotel"), related.titles("links_to"))
        assertEquals(emptyList(), related.titles("linked_from"))
        assertEquals(listOf("Diario", "Nada"), related["missing_or_not_shared"]!!.jsonArray.map { it.jsonPrimitive.content })
        assertEquals(listOf("Viaje"), parse(run("related_notes", "id" to "Hotel").text).titles("linked_from"))
    }

    @Test
    fun `long notes are read in parts`() {
        val first = parse(run("read_note", "id" to "Hotel").text)
        val next = first["next_offset"]!!.jsonPrimitive.int
        val second = parse(run("read_note", "id" to "Hotel", "offset" to next).text)
        assertEquals(hotel.content, first["content"]!!.jsonPrimitive.content + second["content"]!!.jsonPrimitive.content)
        assertNull(second["next_offset"])
    }

    @Test
    fun `speaks with old and new clients`() {
        val asked = mutableListOf<Question>()
        val server = McpServer("1") { asked += it; Answer("línea\notra") }
        fun send(text: String) = parse(server.handle(text)!!.also { assertFalse('\n' in it) })

        val hello = send("""{"jsonrpc":"2.0","id":0,"method":"initialize","params":{"protocolVersion":"2025-06-18","capabilities":{},"clientInfo":{"name":"old","version":"1"}}}""")
        assertEquals("2025-06-18", hello["result"]!!.jsonObject["protocolVersion"]!!.jsonPrimitive.content)
        assertNull(server.handle("""{"jsonrpc":"2.0","method":"notifications/initialized"}"""))
        val tools = send("""{"jsonrpc":"2.0","id":"a","method":"tools/list"}""")
        assertEquals("a", tools["id"]!!.jsonPrimitive.content)
        val list = tools["result"]!!.jsonObject["tools"]!!.jsonArray
        assertEquals(5, list.size)
        assertTrue(list.all { it.jsonObject["annotations"]!!.jsonObject["readOnlyHint"]!!.jsonPrimitive.boolean })
        assertNull(tools["result"]!!.jsonObject["resultType"])
        send("""{"jsonrpc":"2.0","id":2,"method":"tools/call","params":{"name":"list_notes"}}""")

        fun meta(version: String) = """"_meta":{"io.modelcontextprotocol/protocolVersion":"$version","io.modelcontextprotocol/clientInfo":{"name":"new","version":"1"},"io.modelcontextprotocol/clientCapabilities":{}}"""
        val found = send("""{"jsonrpc":"2.0","id":3,"method":"server/discover","params":{${meta("2026-07-28")}}}""")
        assertEquals("complete", found["result"]!!.jsonObject["resultType"]!!.jsonPrimitive.content)
        send("""{"jsonrpc":"2.0","id":4,"method":"tools/call","params":{"name":"list_notes",${meta("2026-07-28")}}}""")
        assertEquals(listOf("old", "new"), asked.map { it.client })

        fun code(text: String) = send(text)["error"]!!.jsonObject["code"]!!.jsonPrimitive.int
        assertEquals(-32022, code("""{"jsonrpc":"2.0","id":5,"method":"tools/list","params":{${meta("1900-01-01")}}}"""))
        assertEquals(-32602, code("""{"jsonrpc":"2.0","id":6,"method":"tools/call","params":{"name":"delete_note"}}"""))
        assertEquals(-32601, code("""{"jsonrpc":"2.0","id":7,"method":"nope"}"""))
        assertEquals(-32700, code("{"))
        assertEquals(-32600, code("[]"))
    }

    @Test
    fun `the app answers only while it is open, allowed and unlocked`() {
        val socket = dir.resolve("s/mcp.sock")
        val state = AppState(VaultStore(dir), dir.resolve("settings.json"), aiSocket = socket)
        fun ask() = askApp(socket, Question("Claude", "read_note", JsonObject(mapOf("id" to JsonPrimitive("Viaje")))))
        runBlocking { state.setup("password-1") }
        state.newNote()
        state.edit(state.selectedId!!) { it.copy(title = "Viaje", content = "Japón", folder = "Viajes") }
        assertFailsWith<IOException> { ask() }

        state.allowAi(true)
        assertTrue(ask().isError, "nothing is shared at first")
        state.shareWithAi("Viajes", true)
        assertTrue("Japón" in ask().text)
        assertEquals(listOf("Claude" to "Viaje"), state.aiReads.map { it.client to it.detail })

        state.renameFolder("Viajes", "Mundo")
        assertFalse(ask().isError)
        assertFalse(state.isSharedWithAi("Viajes"))
        state.addFolder("Otra")
        state.renameFolder("Mundo", "Otra")
        assertTrue(ask().isError, "joining a folder that is not shared")
        state.shareWithAi("Otra", true)

        assertTrue(state.lock())
        assertEquals(McpServer.LOCKED, ask().text)
        assertTrue(state.aiReads.isEmpty())
        runBlocking { state.unlock("password-1") }
        assertFalse(ask().isError)
        assertEquals(3, state.aiReads.size)
        assertFalse("Otra" in dir.resolve("settings.json").readText())

        state.allowAi(false)
        assertFalse(socket.exists())
        assertFailsWith<IOException> { ask() }
    }

    @Test
    fun `connecting Claude keeps its other settings`() {
        val local = dir.resolve("local")
        val roaming = dir.resolve("roaming")
        assertTrue(ClaudeSetup.claudeFolders(local, roaming).isEmpty())
        roaming.resolve("Claude").createDirectories()
        assertEquals(listOf(roaming.resolve("Claude")), ClaudeSetup.claudeFolders(local, roaming))
        val folder = local.resolve("Claude-Data/claude_x").createDirectories()
        assertEquals(listOf(folder), ClaudeSetup.claudeFolders(local, roaming))

        val file = folder.resolve("claude_desktop_config.json")
        file.writeText("""{"preferences":{"a":1.5,"b":9007199254740993},"mcpServers":{"otro":{"command":"x"}}}""")
        repeat(2) { ClaudeSetup.connect(listOf(folder), "C:\\Año\\LogitNotes.exe") }
        val saved = parse(file.readText())
        assertEquals(listOf("1.5", "9007199254740993"), saved["preferences"]!!.jsonObject.values.map { it.jsonPrimitive.content })
        assertEquals(setOf("otro", "logitnotes"), saved["mcpServers"]!!.jsonObject.keys)
        assertEquals("C:\\Año\\LogitNotes.exe", saved["mcpServers"]!!.jsonObject["logitnotes"]!!.jsonObject["command"]!!.jsonPrimitive.content)

        file.writeText("{ roto")
        assertFailsWith<IOException> { ClaudeSetup.connect(listOf(folder), "x") }
        assertEquals("{ roto", file.readText())
    }
}
