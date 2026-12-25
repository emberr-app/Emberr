// Handles a format shortcut when no text is selected: the format waits for the next word, or the cursor steps out of it.
package com.emberr.presentation.markdownfile.format

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.emberr.presentation.markdownfile.preview.MarkdownPreview
import com.emberr.presentation.markdownfile.slash.WaitingFormat

/** Where the cursor goes, and the format that waits for the next word there. */
class CursorFormatChange(val value: TextFieldValue, val waitingFormat: WaitingFormat?)

/** Turns a format on or off at the cursor; inside words that have it already, nothing happens. */
fun formatChangeAtCursor(
    value: TextFieldValue,
    menuFormat: String,
    preview: MarkdownPreview,
    waitingFormat: WaitingFormat?
): CursorFormatChange {
    val cursor = value.selection.start
    val format = lineFormatFor(menuFormat)
    val markers = format?.markerChoices?.firstOrNull()
    val isUnformattable = preview.unformattableRanges.any { range -> cursor in range.start..range.end }
    if (format == null || markers == null || isUnformattable) return CursorFormatChange(value, waitingFormat)

    val formatAtCursor = preview.inlineFormats.firstOrNull { range ->
        val opening = value.text.substring(range.opening.start, range.opening.end)
        val isSameFormat = format.replaces(opening) || (format.isBoldOrItalic && opening == BOLD_ITALIC_MARKER)
        isSameFormat && cursor in range.opening.end..range.closing.end
    }
    if (formatAtCursor != null) {
        val newCursor = when (cursor) {
            formatAtCursor.closing.start -> formatAtCursor.closing.end
            formatAtCursor.closing.end -> formatAtCursor.closing.start
            else -> cursor
        }
        return CursorFormatChange(value.copy(selection = TextRange(newCursor)), waitingFormat = null)
    }
    val isWaitingAlready = waitingFormat?.markers == markers
    return CursorFormatChange(value, if (isWaitingAlready) null else WaitingFormat(cursor, markers))
}
