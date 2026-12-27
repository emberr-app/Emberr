// Fits edits to the text and code inside a quote or callout, so every line keeps its hidden ">" marks.
package com.emberr.presentation.markdownfile.editing

import com.emberr.presentation.markdownfile.preview.LinePair
import com.emberr.presentation.markdownfile.preview.MarkdownPreview
import com.emberr.presentation.markdownfile.preview.quoteDepthOf

/** Fits an edit to the quoted text or code it is in, and leaves edits outside of quotes as they are. */
internal fun TextEdit.fittedToQuote(text: String, preview: MarkdownPreview): TextEdit {
    val fences = quotedCodeFencesAround(this, text, preview)
    return if (fences == null) withPastedLinesQuoted(text, preview) else fittedToQuotedCode(fences, text, preview)
}

/** Keeps pasted lines in the quote that the edit is in; Enter alone has its own rules. */
private fun TextEdit.withPastedLinesQuoted(text: String, preview: MarkdownPreview): TextEdit {
    if ('\n' !in inserted || inserted == "\n") return this
    val quoteDepth = quoteDepthOf(markedLineAt(text, start, preview).quote)
    return copy(inserted = linesWithQuoteMarks(inserted, quoteDepth, isRightBehindQuoteMarks(start, text, preview)))
}

/** Puts ">" marks in front of every line but the first, unless the lines were copied from a quote and have them already. */
private fun linesWithQuoteMarks(insertedText: String, quoteDepth: Int, isRightBehindMarks: Boolean): String {
    val lines = insertedText.split('\n')
    val firstLine = lines.first()
    val newLines = lines.drop(1)
    if (newLines.isEmpty()) return insertedText

    val quoteMarks = QUOTE_MARKER.repeat(quoteDepth)
    val areCopiedFromQuote = newLines.all { line -> hasQuoteMarks(line, quoteMarks) }
    if (!areCopiedFromQuote) return insertedText.replace("\n", "\n" + quoteMarks)
    val repeatsMarks = isRightBehindMarks && hasQuoteMarks(firstLine, quoteMarks)
    return if (repeatsMarks) insertedText.drop(minOf(quoteMarks.length, firstLine.length)) else insertedText
}

/** Whether a line starts with the marks, or is an empty quoted line without the last space; ">>>" is code and doesn't count. */
private fun hasQuoteMarks(line: String, quoteMarks: String): Boolean =
    line.startsWith(quoteMarks) || line.trimEnd() == quoteMarks.trimEnd()

/** Whether a position is right behind the ">" marks at the start of a line. */
private fun isRightBehindQuoteMarks(position: Int, text: String, preview: MarkdownPreview): Boolean =
    preview.linePrefixes.any { prefix -> prefix.end == position && text.startsWith(QUOTE_START, prefix.start) }

/** Gives new lines in quoted code their ">" marks, and takes the marks of a line along when it is joined to the one above. */
private fun TextEdit.fittedToQuotedCode(fences: LinePair, text: String, preview: MarkdownPreview): TextEdit {
    val edit = if (start < end) withWholeQuoteMarks(preview) else this
    val isJoiningCodeToFence = edit.start == fences.opening.end
    if (isJoiningCodeToFence) return edit.copy(end = edit.start + 1)

    val openingLine = text.substring(fences.opening.start, fences.opening.end)
    val isRightBehindMarks = isRightBehindQuoteMarks(edit.start, text, preview)
    val quotedText = linesWithQuoteMarks(edit.inserted, quoteDepthOf(openingLine), isRightBehindMarks)
    val isBehindBareMark = isRightBehindMarks && text.startsWith(QUOTE_START, edit.start - 1)
    return edit.copy(inserted = if (isBehindBareMark) withSpaceKeptVisible(quotedText) else quotedText)
}

/** Finds the two fences of the quoted code that a whole edit is in, or returns null when it isn't in any. */
private fun quotedCodeFencesAround(edit: TextEdit, text: String, preview: MarkdownPreview): LinePair? =
    preview.linePairs.firstOrNull { pair ->
        text.startsWith(QUOTE_START, pair.opening.start) && edit.start > pair.opening.end && edit.end < pair.closing.start
    }

/** Moves the ends of a deletion out of hidden ">" marks; Backspace right behind them joins the line to the one above. */
private fun TextEdit.withWholeQuoteMarks(preview: MarkdownPreview): TextEdit {
    val marksAtStart = preview.linePrefixes.firstOrNull { marks -> marks.containsCharacter(start) }
    val marksAtEnd = preview.linePrefixes.firstOrNull { marks -> marks.containsCharacter(end) }
    val newStart = when {
        marksAtStart == null -> start
        end <= marksAtStart.end -> marksAtStart.start - 1
        else -> marksAtStart.end
    }
    return copy(start = newStart, end = marksAtEnd?.end ?: end)
}

/** Adds a space in front of text that starts with one, because the first space behind a bare ">" is hidden. */
private fun withSpaceKeptVisible(insertedText: String): String {
    val startsWithSpace = insertedText.startsWith(' ') || insertedText.startsWith('\t')
    return if (startsWithSpace) " $insertedText" else insertedText
}
