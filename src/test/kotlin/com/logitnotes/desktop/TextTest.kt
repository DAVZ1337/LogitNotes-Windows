package com.logitnotes.desktop

import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.logitnotes.desktop.ui.Block
import com.logitnotes.desktop.ui.Language
import com.logitnotes.desktop.ui.S
import com.logitnotes.desktop.ui.currentLanguage
import com.logitnotes.desktop.ui.inlineMarkdown
import com.logitnotes.desktop.ui.insertLine
import com.logitnotes.desktop.ui.parseBlocks
import com.logitnotes.desktop.ui.plainPreview
import com.logitnotes.desktop.ui.prefixLines
import com.logitnotes.desktop.ui.toggleTask
import com.logitnotes.desktop.ui.wrap
import kotlin.test.Test
import kotlin.test.assertEquals

class TextTest {
    @Test
    fun `recognises every kind of block`() {
        val text = "# T\nuno\ndos\n\n- a\n  - b\n1. c\n- [X] d\n> q1\n> q2\n```\n# x\n```\n---\n| a | b |\n|---|---|\n| 1 | 2 |"
        assertEquals(
            listOf(
                Block.Heading(1, "T"), Block.Paragraph("uno\ndos"), Block.Item("•", 0, "a"), Block.Item("•", 1, "b"),
                Block.Item("1.", 0, "c"), Block.Task(7, 0, true, "d"), Block.Quote("q1\nq2"), Block.Code("# x"),
                Block.Rule, Block.Table(listOf(listOf("a", "b"), listOf("1", "2")))
            ), parseBlocks(text)
        )
        assertEquals(listOf(Block.Code("sin cerrar")), parseBlocks("```\nsin cerrar"))
    }

    @Test
    fun `ticking a task changes only its line`() {
        assertEquals("- [ ] a\n- [x] b", toggleTask("- [ ] a\n- [ ] b", 1))
        assertEquals("- [ ] a", toggleTask("- [X] a", 0))
        assertEquals("a", toggleTask("a", 5))
    }

    @Test
    fun `unfinished marks are kept as text and only web links are active`() {
        val colors = lightColorScheme()
        assertEquals("a ** b * c ` d [e", inlineMarkdown("a ** b * c ` d [e", colors).text)
        assertEquals("negrita y cursiva", inlineMarkdown("**negrita** y *cursiva*", colors).text)
        val links = inlineMarkdown("[a](https://a.com) [b](file:///c:/x.exe)", colors)
        assertEquals("a b", links.text)
        assertEquals(listOf("https://a.com"), links.getLinkAnnotations(0, 3).map { (it.item as LinkAnnotation.Url).url })
    }

    @Test
    fun `toolbar edits can be undone by pressing again`() {
        val value = TextFieldValue("hola mundo", TextRange(0, 4))
        assertEquals("**hola** mundo", value.wrap("**").text)
        assertEquals(value, value.wrap("**").wrap("**"))
        val lines = TextFieldValue("a\nb\nc", TextRange(0, 3))
        assertEquals("- a\n- b\nc", lines.prefixLines("- ").text)
        assertEquals("a\nb\nc", lines.prefixLines("- ").prefixLines("- ").text)
        assertEquals("ab\nX\n", TextFieldValue("ab", TextRange(2)).insertLine("X").text)
        assertEquals("- ", TextFieldValue("").prefixLines("- ").text)
    }

    @Test
    fun `the list shows plain words`() {
        assertEquals("Uno dos tres web a*b", plainPreview("## Uno\n- [x] **dos**\n---\n> ==tres==\n[web](https://a.com)\na*b"))
    }

    @Test
    fun `every text exists in the six languages`() {
        val before = currentLanguage
        for (language in Language.entries) {
            currentLanguage = language
            S.entries.forEach { check(it().isNotBlank()) }
            S.IMPORT_DONE(1, 2)
        }
        currentLanguage = before
    }
}
