package com.logitnotes.desktop.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.logitnotes.desktop.core.NOTE_LINK
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface Block {
    data class Heading(val level: Int, val text: String) : Block
    data class Paragraph(val text: String) : Block
    data class Quote(val text: String) : Block
    data class Code(val text: String) : Block
    data class Item(val marker: String, val indent: Int, val text: String) : Block

    /** [line] is the position in the note, so ticking the box can edit it. */
    data class Task(val line: Int, val indent: Int, val done: Boolean, val text: String) : Block
    data class Picture(val attachmentId: String, val alt: String) : Block
    data class Table(val rows: List<List<String>>) : Block
    data object Rule : Block
}

private val HEADING = Regex("""(#{1,6})\s+(.*)""")
private val TASK = Regex("""(\s*)[-*+] \[([ xX])] ?(.*)""")
private val BULLET = Regex("""(\s*)[-*+]\s+(.*)""")
private val NUMBERED = Regex("""(\s*)(\d+[.)])\s+(.*)""")
private val RULE = Regex("""\s*(-{3,}|\*{3,}|_{3,})\s*""")
private val PICTURE = Regex("""\s*!\[([^\]]*)]\(attachment://([0-9a-fA-F-]+)\)\s*""")
private val TABLE_DIVIDER = Regex("""\s*\|?\s*:?-+:?\s*(\|\s*:?-+:?\s*)*\|?\s*""")

fun parseBlocks(text: String): List<Block> {
    val lines = text.lines()
    val blocks = mutableListOf<Block>()
    val paragraph = mutableListOf<String>()
    fun endParagraph() {
        if (paragraph.isNotEmpty()) blocks += Block.Paragraph(paragraph.joinToString("\n"))
        paragraph.clear()
    }
    fun cells(line: String) = line.trim().removePrefix("|").removeSuffix("|").split("|").map { it.trim() }

    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        val start = i++
        if (line.trimStart().startsWith("```")) {
            endParagraph()
            val end = (i until lines.size).firstOrNull { lines[it].trim() == "```" } ?: lines.size
            blocks += Block.Code(lines.subList(i, end).joinToString("\n"))
            i = end + 1
            continue
        }
        if ('|' in line && i < lines.size && '|' in lines[i] && TABLE_DIVIDER.matches(lines[i])) {
            endParagraph()
            val end = (i + 1 until lines.size).firstOrNull { '|' !in lines[it] } ?: lines.size
            blocks += Block.Table(listOf(cells(line)) + lines.subList(i + 1, end).map(::cells))
            i = end
            continue
        }
        val indent = line.takeWhile { it.isWhitespace() }.sumOf { if (it == '\t') 4 else 1 } / 2
        val block = PICTURE.matchEntire(line)?.let { Block.Picture(it.groupValues[2], it.groupValues[1]) }
            ?: HEADING.matchEntire(line)?.let { Block.Heading(it.groupValues[1].length, it.groupValues[2]) }
            ?: (if (RULE.matches(line)) Block.Rule else null)
            ?: TASK.matchEntire(line)?.let { Block.Task(start, indent, it.groupValues[2] != " ", it.groupValues[3]) }
            ?: BULLET.matchEntire(line)?.let { Block.Item("•", indent, it.groupValues[2]) }
            ?: NUMBERED.matchEntire(line)?.let { Block.Item(it.groupValues[2], indent, it.groupValues[3]) }
            ?: (if (line.startsWith(">")) Block.Quote(line.drop(1).trim()) else null)
        when {
            block != null -> {
                endParagraph()
                val previous = blocks.lastOrNull()
                if (block is Block.Quote && previous is Block.Quote && lines[start - 1].startsWith(">")) {
                    blocks[blocks.lastIndex] = Block.Quote(previous.text + "\n" + block.text)
                } else {
                    blocks += block
                }
            }
            line.isBlank() -> endParagraph()
            else -> paragraph += line
        }
    }
    endParagraph()
    return blocks
}

/** The first words of a note without the Markdown marks, for the list. */
fun plainPreview(text: String): String =
    text.take(400).lineSequence()
        .filterNot { PICTURE.matches(it) || RULE.matches(it) || TABLE_DIVIDER.matches(it) || it.startsWith("```") }
        .map {
            it.replace(Regex("""^\s*(#{1,6}\s+|>\s*|[-*+]\s+(\[[ xX]]\s*)?)"""), "")
                .replace(Regex("""\[([^\]]*)]\([^)]*\)"""), "$1")
                .replace(NOTE_LINK) { link -> link.groupValues[3].ifBlank { link.groupValues[1] } }
                .replace(Regex("""\*\*|~~|==|`|\|"""), "").trim()
        }
        .filter { it.isNotEmpty() }.joinToString(" ").take(140)

fun toggleTask(text: String, line: Int): String {
    val lines = text.split("\n").toMutableList()
    val match = lines.getOrNull(line)?.let { Regex("""\s*[-*+] \[([ xX])]""").find(it) } ?: return text
    val mark = match.groups[1]!!
    lines[line] = lines[line].replaceRange(mark.range, if (mark.value == " ") "x" else " ")
    return lines.joinToString("\n")
}

/** What the links between notes do. */
class NoteLinks(val exists: (String) -> Boolean, val open: (String) -> Unit)

/** **bold**, *italic*, `code`, ~~strikethrough~~, ==highlight==, #tag, [[note]] and [link](url). */
fun inlineMarkdown(text: String, colors: ColorScheme, notes: NoteLinks? = null): AnnotatedString = buildAnnotatedString {
    val link = SpanStyle(color = colors.tertiary, textDecoration = TextDecoration.Underline)
    val wrappers = listOf(
        "**" to SpanStyle(fontWeight = FontWeight.Bold),
        "~~" to SpanStyle(textDecoration = TextDecoration.LineThrough),
        "==" to SpanStyle(background = Color(0xFFFEF08A), color = Color(0xFF1E1E1E)),
        "*" to SpanStyle(fontStyle = FontStyle.Italic)
    )
    var i = 0
    while (i < text.length) {
        if (text[i] == '`') {
            val end = text.indexOf('`', i + 1)
            if (end > i + 1) {
                withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = colors.surfaceVariant)) {
                    append(text.substring(i + 1, end))
                }
                i = end + 1
                continue
            }
        }
        val wrapper = wrappers.firstOrNull { text.startsWith(it.first, i) }
        if (wrapper != null) {
            val (mark, style) = wrapper
            val from = i + mark.length
            val end = text.indexOf(mark, from)
            if (end > from && !text[from].isWhitespace()) {
                withStyle(style) { append(inlineMarkdown(text.substring(from, end), colors, notes)) }
                i = end + mark.length
            } else {
                append(mark)
                i = from
            }
            continue
        }
        val noteLink = if (text.startsWith("[[", i)) NOTE_LINK.matchAt(text, i) else null
        if (noteLink != null) {
            val title = noteLink.groupValues[1].trim()
            val shown = noteLink.groupValues[3].ifBlank { title + noteLink.groupValues[2] }
            if (notes == null) {
                append(shown)
            } else {
                val style = if (notes.exists(title)) link.copy(color = colors.secondary)
                else SpanStyle(color = colors.error, textDecoration = TextDecoration.Underline)
                withLink(LinkAnnotation.Clickable(title, TextLinkStyles(style)) { notes.open(title) }) { append(shown) }
            }
            i = noteLink.range.last + 1
            continue
        }
        if (text[i] == '[') {
            val close = text.indexOf("](", i + 1)
            val end = if (close < 0) -1 else text.indexOf(')', close + 2)
            if (end > 0) {
                val label = text.substring(i + 1, close)
                val url = text.substring(close + 2, end).trim()
                // Anything else, such as file:, could run a program on this computer
                if (Regex("(https?://|mailto:).+", RegexOption.IGNORE_CASE).matches(url)) {
                    withLink(LinkAnnotation.Url(url, TextLinkStyles(link))) { append(label) }
                } else {
                    append(label)
                }
                i = end + 1
                continue
            }
        }
        if (text[i] == '#' && (i == 0 || text[i - 1].isWhitespace())) {
            val end = (i + 1 until text.length).firstOrNull { !text[it].isLetterOrDigit() && text[it] !in "_-/" } ?: text.length
            if (end > i + 1) {
                withStyle(SpanStyle(color = colors.tertiary, fontWeight = FontWeight.SemiBold)) {
                    append(text.substring(i, end))
                }
                i = end
                continue
            }
        }
        append(text[i++])
    }
}

@Composable
fun MarkdownView(
    text: String,
    modifier: Modifier = Modifier,
    loadAttachment: suspend (String) -> ByteArray?,
    notes: NoteLinks? = null,
    onToggleTask: ((Int) -> Unit)?
) {
    val blocks = remember(text) { parseBlocks(text) }
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    SelectionContainer(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (block in blocks) when (block) {
                is Block.Heading -> Text(
                    inlineMarkdown(block.text, colors, notes),
                    Modifier.padding(top = 6.dp),
                    style = when (block.level) {
                        1 -> type.headlineMedium
                        2 -> type.headlineSmall
                        3 -> type.titleLarge
                        else -> type.titleMedium
                    }
                )
                is Block.Paragraph -> Text(inlineMarkdown(block.text, colors, notes), style = type.bodyLarge)
                is Block.Quote -> Row(Modifier.height(IntrinsicSize.Min)) {
                    Spacer(Modifier.width(3.dp).fillMaxHeight().background(FolderAmber))
                    Text(
                        inlineMarkdown(block.text, colors, notes), Modifier.padding(start = 12.dp, top = 2.dp, bottom = 2.dp),
                        color = colors.onSurfaceVariant, style = type.bodyLarge, fontStyle = FontStyle.Italic
                    )
                }
                is Block.Code -> Text(
                    block.text,
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(colors.surfaceVariant)
                        .horizontalScroll(rememberScrollState()).padding(12.dp),
                    style = type.bodyMedium, fontFamily = FontFamily.Monospace, softWrap = false
                )
                is Block.Item -> Row(Modifier.padding(start = (block.indent * 16).dp)) {
                    Text(block.marker, Modifier.padding(end = 8.dp), color = colors.onSurfaceVariant, style = type.bodyLarge)
                    Text(inlineMarkdown(block.text, colors, notes), style = type.bodyLarge)
                }
                is Block.Task -> Row(
                    Modifier.padding(start = (block.indent * 16).dp), verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        block.done, onCheckedChange = onToggleTask?.let { toggle -> { _ -> toggle(block.line) } },
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        inlineMarkdown(block.text, colors, notes), Modifier.padding(start = 6.dp), style = type.bodyLarge,
                        color = if (block.done) colors.onSurfaceVariant else colors.onSurface,
                        textDecoration = if (block.done) TextDecoration.LineThrough else null
                    )
                }
                is Block.Picture -> AttachmentImage(block, loadAttachment)
                is Block.Table -> Column {
                    val columns = block.rows.maxOf { it.size }
                    block.rows.forEachIndexed { index, row ->
                        Row(Modifier.fillMaxWidth()) {
                            repeat(columns) { column ->
                                Text(
                                    inlineMarkdown(row.getOrElse(column) { "" }, colors, notes),
                                    Modifier.weight(1f).padding(8.dp), style = type.bodyMedium,
                                    fontWeight = if (index == 0) FontWeight.Bold else null
                                )
                            }
                        }
                        HorizontalDivider()
                    }
                }
                Block.Rule -> HorizontalDivider(Modifier.padding(vertical = 8.dp))
            }
        }
    }
}

@Composable
private fun AttachmentImage(picture: Block.Picture, load: suspend (String) -> ByteArray?) {
    val image by produceState<ImageBitmap?>(null, picture.attachmentId) {
        value = load(picture.attachmentId)?.let { bytes ->
            withContext(Dispatchers.Default) {
                runCatching { org.jetbrains.skia.Image.makeFromEncoded(bytes).toComposeImageBitmap() }.getOrNull()
            }
        }
    }
    val loaded = image
    if (loaded == null) {
        Text(picture.alt, color = MaterialTheme.colorScheme.onSurfaceVariant, fontStyle = FontStyle.Italic)
    } else {
        Image(
            loaded, picture.alt, Modifier.heightIn(max = 480.dp).clip(RoundedCornerShape(8.dp)),
            contentScale = ContentScale.Inside, alignment = Alignment.CenterStart
        )
    }
}
