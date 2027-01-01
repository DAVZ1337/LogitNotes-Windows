package com.logitnotes.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.test.withKeyDown
import com.logitnotes.desktop.core.VaultStore
import com.logitnotes.desktop.ui.App
import com.logitnotes.desktop.ui.AppState
import com.logitnotes.desktop.ui.GraphScope
import com.logitnotes.desktop.ui.Phase
import com.logitnotes.desktop.ui.Shell
import com.logitnotes.desktop.ui.ViewMode
import com.logitnotes.desktop.ui.appIcon
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Uses the real screens with a real vault, as a person would. */
@OptIn(ExperimentalTestApi::class)
class ScreenTest {
    private val dir = Files.createTempDirectory("logitnotes-screen")

    private fun ComposeUiTest.picture(name: String) {
        waitForIdle()
        val bitmap = onAllNodes(isRoot()).onFirst().captureToImage().asSkiaBitmap()
        File(System.getProperty("screenshots")).apply { mkdirs() }.resolve("$name.png")
            .writeBytes(Image.makeFromBitmap(bitmap).encodeToData(EncodedImageFormat.PNG)!!.bytes)
    }

    private fun ComposeUiTest.field(text: String) = onNode(hasSetTextAction() and androidx.compose.ui.test.hasText(text))

    private fun ComposeUiTest.shortcut(key: Key) {
        onAllNodes(isRoot()).onFirst().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(key) } }
        waitForIdle()
    }

    @Test
    fun `link notes and walk the graph`() = runDesktopComposeUiTest(1600, 900) {
        val state = AppState(VaultStore(dir), dir.resolve("settings.json"))
        state.changeSettings(state.settings.copy(language = "es"))
        val shell = Shell(state)
        kotlinx.coroutines.runBlocking { state.setup("password-1") }
        fun add(title: String, folder: String, content: String): String {
            state.newNote()
            val id = state.selectedId!!
            state.edit(id) { it.copy(title = title, folder = folder, content = content) }
            return id
        }
        val trip = add("Viaje a Lisboa", "Viajes", "Ver [[Presupuesto]], [[Lugares que visitar]] y [[Maleta]]. Falta [[Seguro]].")
        add("Presupuesto", "Viajes", "Sale de [[Ahorros]]")
        add("Lugares que visitar", "Viajes", "[[Alfama]] y [[Belém]]")
        add("Maleta", "Viajes", "")
        add("Alfama", "Viajes", "[[Belém]]")
        add("Belém", "Viajes", "")
        add("Ahorros", "Casa", "")
        add("Matemáticas", "Estudios", "Repasar [[Física]]")
        add("Física", "Estudios", "Fórmulas en [[Matemáticas]] y [[Química]]")
        add("Química", "Estudios", "")
        val loose = add("Lista de la compra", "Casa", "- [ ] Pan")
        state.select(trip)
        setContent { Box(Modifier.onPreviewKeyEvent(shell::onKey)) { App(state, shell, appIcon()) } }
        picture("6-enlaces")

        onNodeWithContentDescription("Enlazar otra nota").performClick()
        picture("7-elegir-enlace")
        // Only the latest notes are offered, and notes made in the same millisecond have no fixed order
        field("Buscar una nota").performTextInput("ahorr")
        onAllNodesWithText("Ahorros").onLast().performClick()
        assertTrue("[[Ahorros]]" in state.selected!!.content)

        shortcut(Key.G)
        assertEquals(GraphScope.All, state.graphScope)
        waitUntil(timeoutMillis = 10_000) { onAllNodesWithContentDescription("Grafo con 12 notas y 11 conexiones").fetchSemanticsNodes().isNotEmpty() }
        picture("8-grafo")
        onNodeWithText("Sin conexiones: 1").performClick()
        picture("9-grafo-sueltas")
        field("Buscar una nota").performTextInput("lisb")
        onNodeWithText("Viaje a Lisboa").performClick()
        state.changeSettings(state.settings.copy(dark = true))
        picture("10-grafo-buscar-oscuro")

        // A note without links is alone in the middle of its own graph
        state.showGraph(GraphScope.Around(loose))
        waitUntil(timeoutMillis = 10_000) { onAllNodesWithContentDescription("Grafo con 1 notas y 0 conexiones").fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        onNodeWithContentDescription("Grafo con 1 notas y 0 conexiones").performMouseInput { click(center) }
        waitUntil { state.graphScope == null }
        assertEquals(loose, state.selectedId)
        state.showGraph(GraphScope.Around(trip))
        waitUntil(timeoutMillis = 10_000) { onAllNodesWithText("Conexiones de Viaje a Lisboa").fetchSemanticsNodes().isNotEmpty() }
        mainClock.advanceTimeBy(500)
        Thread.sleep(500)
        picture("11-grafo-local")
    }

    @Test
    fun `create a vault, write, search, lock and come back`() = runDesktopComposeUiTest(1600, 900) {
        val state = AppState(VaultStore(dir), dir.resolve("settings.json"))
        state.changeSettings(state.settings.copy(language = "es"))
        val shell = Shell(state)
        setContent { Box(Modifier.onPreviewKeyEvent(shell::onKey)) { App(state, shell, appIcon()) } }

        field("Contraseña").performTextInput("corta")
        onNodeWithText("Crear").performClick()
        onNodeWithText("Usa al menos 8 caracteres").assertIsDisplayed()
        field("Contraseña").performTextInput("-pero-ya-no")
        field("Repite la contraseña").performTextInput("corta-pero-ya-no")
        picture("1-crear")
        onNodeWithText("Crear").performClick()
        waitUntil(timeoutMillis = 20_000) { state.phase == Phase.OPEN }

        onNodeWithContentDescription("Nueva nota (Ctrl+N)").performClick()
        onNodeWithText("Escribe en Markdown…").assertIsDisplayed()
        onAllNodes(hasSetTextAction())[1].performTextInput("Viaje a Lisboa")
        onAllNodes(hasSetTextAction())[2].performTextInput("viajes,")
        onAllNodes(hasSetTextAction())[3].performTextInput(
            "## Pendiente\n- [ ] Reservar **hotel**\n- [x] Comprar billetes\n\n> Llevar ==calzado cómodo==\n\n" +
                    "| Día | Plan |\n|---|---|\n| 1 | Alfama |\n| 2 | Belém |\n\n```\nRef: AB12\n```\nMás en [la web](https://example.com) #viaje"
        )
        assertEquals(listOf("viajes"), state.selected!!.tags)
        onNodeWithText("Alfama").assertIsDisplayed()
        picture("2-editor")

        shortcut(Key.N)
        assertEquals("", state.selected!!.title)
        onAllNodes(hasSetTextAction())[1].performTextInput("Ideas")
        shortcut(Key.E)
        assertEquals(ViewMode.PREVIEW, shell.mode)
        shortcut(Key.N)
        assertEquals(ViewMode.SPLIT, shell.mode)
        shortcut(Key.F)
        onAllNodes(hasSetTextAction())[0].performTextInput("alfama")
        assertEquals("Viaje a Lisboa", state.visibleNotes.single().title)
        onAllNodesWithText("Viaje a Lisboa").onFirst().performClick()
        state.changeSettings(state.settings.copy(dark = true))
        picture("3-busqueda-oscuro")
        onNodeWithContentDescription("Ajustes").performClick()
        picture("4-ajustes")
        System.setProperty("jpackage.app-path", "C:\\LogitNotes.exe")
        onNodeWithText("Conectar una IA").performClick()
        onNodeWithText("Permitir que una IA lea mis notas").assertIsDisplayed()
        onNode(androidx.compose.ui.test.isToggleable() and androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.isDialog())
                and androidx.compose.ui.test.hasAnySibling(androidx.compose.ui.test.hasText("Permitir que una IA lea mis notas"))).performClick()
        onAllNodesWithText("General").onLast().performClick()
        assertTrue(state.isSharedWithAi("General"))
        state.answerAi(com.logitnotes.desktop.mcp.Question("Claude", "read_note",
            kotlinx.serialization.json.JsonObject(mapOf("id" to kotlinx.serialization.json.JsonPrimitive("Viaje a Lisboa")))))
        picture("13-ia")
        onAllNodesWithText("Cerrar").onLast().performClick()
        onNodeWithText("Cerrar").performClick()

        shortcut(Key.L)
        assertEquals(Phase.LOCKED, state.phase)
        field("Contraseña").performTextInput("equivocada")
        onNodeWithText("Desbloquear").performClick()
        waitUntil(timeoutMillis = 20_000) { onAllNodesWithText("Contraseña incorrecta").fetchSemanticsNodes().isNotEmpty() }
        picture("5-bloqueo")
        assertTrue(state.notes.isEmpty())

        onNodeWithText("He olvidado mi contraseña").performClick()
        onNodeWithText("Borrar y empezar de cero").assertIsNotEnabled()
        onNodeWithText("Entiendo que perderé todas las notas de esta bóveda").performClick()
        picture("12-olvidada")
        onNodeWithText("Borrar y empezar de cero").performClick()
        waitUntil(timeoutMillis = 20_000) { state.phase == Phase.SETUP }
        onNodeWithText("Repite la contraseña").assertIsDisplayed()
    }
}
