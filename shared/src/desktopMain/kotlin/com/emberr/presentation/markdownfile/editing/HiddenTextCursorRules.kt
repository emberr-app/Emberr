// Keeps the cursor out of Markdown that is hidden on screen, such as markers and table lines.
package com.emberr.presentation.markdownfile.editing

import com.emberr.presentation.markdownfile.preview.MarkdownPreview
import com.emberr.presentation.markdownfile.preview.SourceRange

/** Moves the cursor out of hidden text to the nearest visible place in the direction it was moving. */
fun cursorOutsideHiddenText(oldCursor: Int, requestedCursor: Int, preview: MarkdownPreview, textLength: Int): Int {
    val isMovingForward = requestedCursor >= oldCursor
    val cursorPastCaption = cursorLeavingCaption(oldCursor, requestedCursor, preview, textLength)
    val cursorPastMarkers = cursorOutsideMarkers(cursorPastCaption, oldCursor, preview)
    val cursorOutsideLockedLines = if (isMovingForward) {
        cursorAfterLockedLines(cursorPastMarkers, preview.lockedRanges, textLength)
    } else {
        cursorBeforeLockedLines(cursorPastMarkers, preview.lockedRanges)
            ?: cursorAfterLockedLines(cursorPastMarkers, preview.lockedRanges, textLength)
    }
    val visibleCursor = cursorInsideCaption(cursorOutsideMarkers(cursorOutsideLockedLines, oldCursor, preview), preview)
    return cursorBeforeLastUnderline(visibleCursor, preview)
}

/** Moves the cursor to the end of a heading's title when it is still on the line under it, which happens at the end of the file. */
private fun cursorBeforeLastUnderline(cursor: Int, preview: MarkdownPreview): Int {
    val heading = preview.underlinedHeadings.lastOrNull() ?: return cursor
    val isOnUnderline = cursor in heading.underline.start..heading.underline.end
    return if (isOnUnderline) heading.title.end else cursor
}

/** Returns the first cursor position below any locked lines the cursor is on, or the end of the file when it ends with them. */
private fun cursorAfterLockedLines(cursor: Int, lockedRanges: List<SourceRange>, textLength: Int): Int {
    var allowedCursor = cursor
    for (range in lockedRanges) {
        if (allowedCursor in range.start..range.end) allowedCursor = range.end + 1
    }
    return minOf(allowedCursor, textLength)
}

/** Returns the last cursor position above any locked lines the cursor is on, or null when the file starts with them. */
private fun cursorBeforeLockedLines(cursor: Int, lockedRanges: List<SourceRange>): Int? {
    var allowedCursor = cursor
    for (range in lockedRanges.asReversed()) {
        if (allowedCursor in range.start..range.end) allowedCursor = range.start - 1
    }
    return if (allowedCursor >= 0) allowedCursor else null
}

/** Moves the cursor past the markers that start a line, or to the edge of a marker around words. */
private fun cursorOutsideMarkers(cursor: Int, oldCursor: Int, preview: MarkdownPreview): Int {
    val isMovingForward = cursor >= oldCursor
    val lineTextStart = endOfLinePrefixesAt(cursor, preview.linePrefixes)
    if (lineTextStart != cursor) {
        val lineStart = startOfLinePrefixesAt(cursor, preview.linePrefixes)
        val isLeavingLineBackwards = oldCursor == lineTextStart && !isMovingForward && lineStart > 0
        return if (isLeavingLineBackwards) lineStart - 1 else lineTextStart
    }
    val inlineMarker = preview.inlineMarkers.firstOrNull { cursor > it.start && cursor < it.end } ?: return cursor
    return if (isMovingForward) inlineMarker.end else inlineMarker.start
}

/** Finds where a line's text starts after all its markers, such as the "> " and "- [ ] " of a to-do in a callout. */
private fun endOfLinePrefixesAt(cursor: Int, linePrefixes: List<SourceRange>): Int {
    var position = cursor
    for (prefix in linePrefixes) {
        if (prefix.containsCharacter(position)) position = prefix.end
    }
    return position
}

/** Finds where the first of a line's markers starts. */
internal fun startOfLinePrefixesAt(cursor: Int, linePrefixes: List<SourceRange>): Int {
    var position = cursor
    for (prefix in linePrefixes.asReversed()) {
        if (position > prefix.start && position <= prefix.end) position = prefix.start
    }
    return position
}
