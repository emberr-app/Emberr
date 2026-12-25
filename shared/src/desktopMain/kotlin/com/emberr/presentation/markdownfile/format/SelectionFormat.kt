// Formats the selected text, line by line, because Markdown formatting can't reach across lines.
package com.emberr.presentation.markdownfile.format

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.emberr.presentation.markdownfile.editing.markedLineAt
import com.emberr.presentation.markdownfile.preview.MarkdownPreview

/** The words of one line, and how the selected ones get their format. */
private class SelectedLine(val start: Int, val end: Int, val selectionFormat: LineSelectionFormat)

/** Adds a format to the selection, or removes it when all of it has that format; choosing a color always sets it. */
fun valueWithSelectionFormat(
    value: TextFieldValue,
    menuFormat: String,
    preview: MarkdownPreview,
    inlinePreviewOf: (String) -> MarkdownPreview
): TextFieldValue {
    val format = lineFormatFor(menuFormat) ?: return value
    val lines = selectedLinesOf(value, format, preview, inlinePreviewOf)
    if (lines.isEmpty()) return value
    val isColorChoice = ':' in menuFormat
    val isRemoving = !isColorChoice && lines.all { line -> line.selectionFormat.hasFormatOnSelectedWords() }

    val text = value.text
    val newText = StringBuilder()
    var copiedUntil = 0
    var newSelectionStart = value.selection.min
    var newSelectionEnd: Int? = null
    for (line in lines) {
        val formattedLine = line.selectionFormat.formattedLine(isRemoving) ?: continue
        newText.append(text, copiedUntil, line.start)
        val newLineStart = newText.length
        newText.append(formattedLine.text)
        copiedUntil = line.end
        if (value.selection.min in line.start..line.end) newSelectionStart = newLineStart + formattedLine.selectionStart
        if (value.selection.max <= line.end) newSelectionEnd = newLineStart + formattedLine.selectionEnd
    }
    newText.append(text, copiedUntil, text.length)
    val selectionEnd = newSelectionEnd ?: (value.selection.max + newText.length - text.length)
    return TextFieldValue(newText.toString(), TextRange(newSelectionStart, selectionEnd))
}

/** Finds the selected lines with words that can be formatted, which leaves out code, tables, dividers and captions. */
private fun selectedLinesOf(
    value: TextFieldValue,
    format: LineFormat,
    preview: MarkdownPreview,
    inlinePreviewOf: (String) -> MarkdownPreview
): List<SelectedLine> {
    val lines = mutableListOf<SelectedLine>()
    var position = value.selection.min
    while (position < value.selection.max) {
        val line = markedLineAt(value.text, position, preview)
        val isUnformattable = preview.unformattableRanges.any { range -> line.start in range.start..range.end }
        val selectionStart = maxOf(value.selection.min, line.textStart)
        val selectionEnd = minOf(value.selection.max, line.end)
        if (!isUnformattable && selectionStart < selectionEnd) {
            val selectionFormat = LineSelectionFormat(
                writtenLine = value.text.substring(line.textStart, line.end),
                selectionStart = selectionStart - line.textStart,
                selectionEnd = selectionEnd - line.textStart,
                format = format,
                inlinePreviewOf = inlinePreviewOf
            )
            if (selectionFormat.hasSelectedWords) lines += SelectedLine(line.textStart, line.end, selectionFormat)
        }
        position = line.end + 1
    }
    return lines
}
