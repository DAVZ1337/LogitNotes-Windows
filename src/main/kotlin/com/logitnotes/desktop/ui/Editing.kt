package com.logitnotes.desktop.ui

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

/** Surrounds the selection with [mark], or removes it if it is already there. */
fun TextFieldValue.wrap(mark: String): TextFieldValue {
    val (from, to) = selection.min to selection.max
    val before = text.take(from)
    val inside = text.substring(from, to)
    val after = text.drop(to)
    return if (before.endsWith(mark) && after.startsWith(mark)) {
        TextFieldValue(before.dropLast(mark.length) + inside + after.drop(mark.length), TextRange(from - mark.length, to - mark.length))
    } else {
        TextFieldValue(before + mark + inside + mark + after, TextRange(from + mark.length, to + mark.length))
    }
}

/** Adds [prefix] to every selected line, or removes it if they all have it. */
fun TextFieldValue.prefixLines(prefix: String): TextFieldValue {
    val from = text.lastIndexOf('\n', selection.min - 1) + 1
    val to = text.indexOf('\n', selection.max).let { if (it < 0) text.length else it }
    val lines = text.substring(from, to).split("\n")
    val changed = (if (lines.all { it.startsWith(prefix) }) lines.map { it.removePrefix(prefix) } else lines.map { prefix + it })
        .joinToString("\n")
    val end = from + changed.length
    return TextFieldValue(text.replaceRange(from, to, changed), if (lines.size == 1) TextRange(end) else TextRange(from, end))
}

/** Replaces the selection with [inserted] and leaves the cursor after it. */
fun TextFieldValue.insertText(inserted: String): TextFieldValue =
    TextFieldValue(text.replaceRange(selection.min, selection.max, inserted), TextRange(selection.min + inserted.length))

/** Puts [line] on a line of its own at the cursor. */
fun TextFieldValue.insertLine(line: String): TextFieldValue {
    val before = text.take(selection.max)
    val after = text.drop(selection.max)
    val inserted = (if (before.isEmpty() || before.endsWith("\n")) "" else "\n") + line + "\n"
    return TextFieldValue(before + inserted + after.removePrefix("\n"), TextRange(before.length + inserted.length))
}
