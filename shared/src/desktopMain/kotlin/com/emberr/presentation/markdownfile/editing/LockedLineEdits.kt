// Edits right beside lines that can't be typed on: tables, dividers, fences, heading underlines and pictures without a caption.
package com.emberr.presentation.markdownfile.editing

import com.emberr.presentation.markdownfile.preview.LinePair
import com.emberr.presentation.markdownfile.preview.MarkdownPreview
import com.emberr.presentation.markdownfile.preview.SourceRange
import com.emberr.presentation.markdownfile.preview.quoteMarksOf

/** Puts typed text on its own line under locked lines, for files that end with a table or code. */
fun textTypedBesideLockedLines(
    text: String,
    edit: TextEdit,
    lockedLines: SourceRange,
    preview: MarkdownPreview
): EditedText {
    val isTable = preview.tables.any { table -> table.sourceRange == lockedLines }
    val gap = if (isTable) "\n\n" else "\n"
    val typedText = edit.inserted.removePrefix("\n")
    val newText = text.replaceRange(lockedLines.end, lockedLines.end, gap + typedText)
    return EditedText(newText, lockedLines.end + gap.length + typedText.length)
}

/** Handles deleting the line break above or below locked lines, or returns null when the break isn't beside any. */
fun textWithLineBreakDeletedBesideLockedLines(text: String, edit: TextEdit, preview: MarkdownPreview): EditedText? {
    val lineBreak = edit.start
    val pairAbove = preview.linePairs.firstOrNull { pair -> pair.opening.end == lineBreak }
    if (pairAbove != null) return if (edit.isBackspace) textWithoutPair(text, pairAbove) else unchanged(text, edit)

    val drawnLineAbove = preview.drawnLines.firstOrNull { drawnLine -> drawnLine.end == lineBreak }
    if (drawnLineAbove != null) return textWithoutLineAt(text, drawnLineAbove.start)

    val isUnderLockedLines = preview.lockedRanges.any { range -> range.end == lineBreak }
    val isAboveLockedLines = preview.lockedRanges.any { range -> range.start == lineBreak + 1 }
    if (!isUnderLockedLines && !isAboveLockedLines) return null

    val otherLineStart = if (isUnderLockedLines) lineBreak + 1 else lineStartFrom(text, lineBreak)
    val otherLineEnd = if (isUnderLockedLines) lineEndFrom(text, lineBreak + 1) else lineBreak
    if (!isEmptyLine(text.substring(otherLineStart, otherLineEnd))) return unchanged(text, edit)
    val deletedStart = minOf(otherLineStart, lineBreak)
    val deletedEnd = maxOf(otherLineEnd, lineBreak + 1)
    return EditedText(text.removeRange(deletedStart, deletedEnd), deletedStart)
}

/** Whether a line has nothing on it except the ">" marks of a quote. */
private fun isEmptyLine(lineText: String): Boolean = lineText == quoteMarksOf(lineText)

/** Deletes the whole line a position is on, with its line break. */
fun textWithoutLineAt(text: String, position: Int): EditedText {
    val lineStart = lineStartFrom(text, position)
    val nextLineStart = minOf(lineEndFrom(text, position) + 1, text.length)
    return EditedText(text.removeRange(lineStart, nextLineStart), lineStart)
}

/** Deletes both lines of a pair and keeps what was between them, and any sentence on the opening line, as normal text. */
private fun textWithoutPair(text: String, pair: LinePair): EditedText {
    val openingLineText = text.substring(pair.opening.start, pair.opening.end)
    val quoteMarks = quoteMarksOf(openingLineText)
    val words = openingLineText.removePrefix(quoteMarks).trim().trimStart('`', '~').trim()
    val isSentence = ' ' in words
    val keptText = if (isSentence) quoteMarks + words + "\n" else ""
    val closingLineEnd = minOf(pair.closing.end + 1, text.length)
    val textWithoutClosing = text.removeRange(pair.closing.start, closingLineEnd)
    val newText = textWithoutClosing.replaceRange(pair.opening.start, pair.opening.end + 1, keptText)
    return EditedText(newText, pair.opening.start + keptText.length)
}

/** Ignores an edit that would join text onto locked lines. */
private fun unchanged(text: String, edit: TextEdit): EditedText =
    EditedText(text, if (edit.isBackspace) edit.end else edit.start)
