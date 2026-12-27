// Fits edits to code inside a quote or callout, so every line of it keeps its hidden ">" marks.
package com.emberr.presentation.markdownfile.editing

import com.emberr.presentation.markdownfile.preview.LinePair
import com.emberr.presentation.markdownfile.preview.MarkdownPreview
import com.emberr.presentation.markdownfile.preview.quoteDepthOf

/** Gives new lines in quoted code their ">" marks, and takes the marks of a line along when it is joined to the one above. */
internal fun TextEdit.fittedToQuotedCode(text: String, preview: MarkdownPreview): TextEdit {
    val fences = quotedCodeFencesAround(this, text, preview) ?: return this
    val edit = if (start < end) withWholeQuoteMarks(preview) else this
    val isJoiningCodeToFence = edit.start == fences.opening.end
    if (isJoiningCodeToFence) return edit.copy(end = edit.start + 1)

    val openingLine = text.substring(fences.opening.start, fences.opening.end)
    val lineStart = "\n" + QUOTE_MARKER.repeat(quoteDepthOf(openingLine))
    val inserted = spaceNeededBefore(edit, text, preview) + edit.inserted.replace("\n", lineStart)
    return edit.copy(inserted = inserted)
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

/** Returns a space when typed spaces would come right behind a bare ">", which hides the first one. */
private fun spaceNeededBefore(edit: TextEdit, text: String, preview: MarkdownPreview): String {
    val startsWithSpace = edit.inserted.startsWith(' ') || edit.inserted.startsWith('\t')
    val isBehindBareMark = text.startsWith(QUOTE_START, edit.start - 1) &&
        preview.linePrefixes.any { marks -> marks.end == edit.start }
    return if (startsWithSpace && isBehindBareMark) " " else ""
}
