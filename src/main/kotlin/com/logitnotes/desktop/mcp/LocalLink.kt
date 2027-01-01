package com.logitnotes.desktop.mcp

import com.logitnotes.desktop.core.json
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.StandardProtocolFamily
import java.net.UnixDomainSocketAddress
import java.nio.channels.Channels
import java.nio.channels.ServerSocketChannel
import java.nio.channels.SocketChannel
import java.nio.file.Files
import java.nio.file.Path
import kotlin.concurrent.thread
import kotlin.io.path.Path
import kotlin.io.path.deleteIfExists

/** What the process that talks to the AI asks the open app. One line of JSON each way. */
@Serializable
data class Question(val client: String, val tool: String, val arguments: JsonObject)

@Serializable
data class Answer(val text: String, val isError: Boolean = false)

/**
 * A socket file in the user's folder, which other Windows accounts cannot open. It is not under
 * %APPDATA% because Store apps, and the programs they start, can get their own copy of that folder.
 */
fun socketFile(): Path =
    (System.getenv("LOGITNOTES_HOME")?.let { Path(it) } ?: Path(System.getProperty("user.home"), ".logitnotes")).resolve("mcp.sock")

private const val MAX_QUESTION_BYTES = 256 * 1024
private const val MAX_ANSWER_BYTES = 8 * 1024 * 1024

private fun InputStream.readLine(limit: Int): String {
    val line = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val count = read(buffer)
        if (count < 0) throw IOException("The connection was closed")
        val end = (0 until count).firstOrNull { buffer[it] == '\n'.code.toByte() }
        line.write(buffer, 0, end ?: count)
        if (line.size() > limit) throw IOException("The message is too long")
        if (end != null) return line.toString(Charsets.UTF_8)
    }
}

private fun SocketChannel.send(text: String) {
    Channels.newOutputStream(this).run { write((text + "\n").toByteArray()); flush() }
}

/** The side of the app. It exists only while the person lets an AI read notes. */
class LocalHost(private val file: Path, private val answer: (Question) -> Answer) {
    private var server: ServerSocketChannel? = null

    @Synchronized
    fun start() {
        if (server != null) return
        Files.createDirectories(file.parent)
        // Left behind if the app was killed. The vault lock makes sure that no other copy is using it.
        file.deleteIfExists()
        val channel = ServerSocketChannel.open(StandardProtocolFamily.UNIX)
        try {
            channel.bind(UnixDomainSocketAddress.of(file))
        } catch (e: Exception) {
            channel.close()
            throw e
        }
        server = channel
        thread(isDaemon = true, name = "mcp") {
            while (channel.isOpen) {
                val client = try { channel.accept() } catch (_: IOException) { break }
                thread(isDaemon = true, name = "mcp-question") { client.use(::attend) }
            }
        }
    }

    private fun attend(client: SocketChannel) {
        try {
            val question = json.decodeFromString<Question>(Channels.newInputStream(client).readLine(MAX_QUESTION_BYTES))
            client.send(json.encodeToString(answer(question)))
        } catch (_: Exception) {
            // The other side went away or did not speak our language
        }
    }

    @Synchronized
    fun stop() {
        val channel = server ?: return
        server = null
        channel.close()
        runCatching { file.deleteIfExists() }
    }
}

/** Throws IOException when the app is closed or does not let an AI in. */
fun askApp(file: Path, question: Question): Answer =
    SocketChannel.open(UnixDomainSocketAddress.of(file)).use { channel ->
        channel.send(json.encodeToString(question))
        json.decodeFromString(Channels.newInputStream(channel).readLine(MAX_ANSWER_BYTES))
    }
