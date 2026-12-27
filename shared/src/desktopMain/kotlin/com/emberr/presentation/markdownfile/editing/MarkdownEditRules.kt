// Turns what the text field asks for into the change the user means, given the Markdown hidden on screen.
package com.emberr.presentation.markdownfile.editing

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.emberr.presentation.markdownfile.preview.LinePair
import com.emberr.presentation.markdownfile.preview.MarkdownPreview
import com.emberr.presentation.markdownfile.preview.SourceRange

private const val UNFINISHED_MARKER_CHARACTERS = "*_"

/** Edits text through its preview; holdsBlocks is off for table cells and plain text, where lines have no special meaning. */
class MarkdownEditRules(private val holdsBlocks: Boolean, private val previewOf: (String) -> MarkdownPreview) {

    /** Returns the value to show after the text field asks for a new one. */
    fun valueAfter(oldValue: TextFieldValue, newValue: TextFieldValue): TextFieldValue {
        if (newValue.text == oldValue.text) return withVisibleCursor(oldValue, newValue)
        val edit = textEditBetween(oldValue, newValue) ?: return newValue
        val result = textAfter(oldValue.text, edit)
        val isPlainResult = result.text == newValue.text && result.cursor == newValue.selection.start
        return if (isPlainResult) newValue else result.toTextFieldValue()
    }

    /** Returns the text after an edit, with the cursor in a visible place. */
    fun textAfter(text: String, edit: TextEdit): EditedText {
        val result = if (holdsBlocks) textAfterCheckedBlockEdit(text, edit) else textWithInlineEdit(text, edit, previewOf(text))
        val newPreview = previewOf(result.text)
        if (isOnUnfinishedMarker(result, newPreview)) return result
        val oldCursor = if (edit.isBackspace) edit.end else edit.start
        val cursor = cursorOutsideHiddenText(oldCursor, result.cursor, newPreview, result.text.length)
        return result.copy(cursor = cursor)
    }

    /** Moves a cursor that landed in hidden text; selections stay as asked. */
    private fun withVisibleCursor(oldValue: TextFieldValue, newValue: TextFieldValue): TextFieldValue {
        if (!newValue.selection.collapsed) return newValue
        val requestedCursor = newValue.selection.start
        val cursor = cursorOutsideHiddenText(
            oldValue.selection.start,
            requestedCursor,
            previewOf(newValue.text),
            newValue.text.length
        )
        return if (cursor == requestedCursor) newValue else newValue.copy(selection = TextRange(cursor))
    }

    /** Applies an edit and then keeps "---" lines what they were, because their meaning depends on the line above. */
    private fun textAfterCheckedBlockEdit(text: String, edit: TextEdit): EditedText {
        val preview = previewOf(text)
        val result = textAfterBlockEdit(text, edit)
        val withoutUnderline = withoutLeftOverUnderline(text, preview, edit, result, previewOf(result.text))
        return withDividerKeptApart(text, preview, edit, withoutUnderline, previewOf(withoutUnderline.text))
    }

    /** Applies the first rule about whole lines that fits, or else the rules about formatting inside a line. */
    private fun textAfterBlockEdit(text: String, requestedEdit: TextEdit): EditedText {
        val preview = previewOf(text)
        textWithCaptionEdit(text, requestedEdit, preview)?.let { return it }
        val edit = requestedEdit.fittedToQuotedCode(text, preview)
        val isInLiteralText = preview.literalRanges.any { edit.start >= it.start && edit.end <= it.end }

        if (edit.start == edit.end) {
            val lockedLines = preview.lockedRanges.firstOrNull { edit.start in it.start..it.end }
            if (lockedLines != null && !isTypingOnUnfinishedMarker(text, lockedLines, preview)) {
                return textTypedBesideLockedLines(text, edit, lockedLines, preview)
            }
            if (isInLiteralText) return textWithPlainEdit(text, edit)
            if (edit.inserted == "\n") return textWithNewLine(text, edit.start, preview)
            return withTypedShortcut(textWithInlineEdit(text, edit, preview), edit.inserted)
        }

        if (edit.inserted == "\n") {
            val textWithoutSelection = textAfterBlockEdit(text, edit.copy(inserted = ""))
            return textAfterBlockEdit(
                textWithoutSelection.text,
                TextEdit(textWithoutSelection.cursor, textWithoutSelection.cursor, "\n")
            )
        }
        textWithLineBreakDeletedBesideHeading(text, edit, preview)?.let { return it }
        val wholeEdit = edit.withWholePictures(preview)
        textWithLockedLinesDeleted(text, wholeEdit, preview)?.let { return it }
        if (isInLiteralText) return textWithPlainEdit(text, wholeEdit)
        return textWithInlineEdit(text, wholeEdit.withWholeLinePrefixes(text, preview), preview)
    }

    /** Handles deleting next to or across tables, dividers, pictures and fences, or returns null when none is involved. */
    private fun textWithLockedLinesDeleted(text: String, edit: TextEdit, preview: MarkdownPreview): EditedText? {
        if (isBackspaceAtLockedEndOfFile(text, edit, preview)) return EditedText(text, edit.end)
        if (edit.deletesOneLineBreakIn(text)) {
            return textWithLineBreakDeletedBesidePicture(text, edit, preview)
                ?: textWithLineBreakDeletedBesideLockedLines(text, edit, preview)
        }

        var start = edit.start
        var end = edit.end
        for (range in preview.lockedRanges) {
            val isTouched = start < range.end && end > range.start
            if (!isTouched) continue
            start = minOf(start, range.start)
            end = maxOf(end, range.end)
        }
        val leftOverLines = preview.linePairs.mapNotNull { pair -> leftOverLineOf(pair, start..end) }
        if (leftOverLines.isEmpty() && start == edit.start && end == edit.end) return null
        val result = textWithInlineEdit(text, edit.copy(start = start, end = end), preview)
        return withoutLeftOverLines(text, result, leftOverLines, editEnd = end)
    }
}

/** Whether Backspace is pressed at the very end of a file that ends with a table or code, where there is no text to delete. */
private fun isBackspaceAtLockedEndOfFile(text: String, edit: TextEdit, preview: MarkdownPreview): Boolean {
    if (!edit.isBackspace || edit.end != text.length) return false
    return preview.lockedRanges.any { range -> range.end == text.length && range.start < range.end && range !in preview.drawnLines }
}

/** Returns the line of a pair that stays behind when only the other one is deleted, or null when both or neither are. */
private fun leftOverLineOf(pair: LinePair, deletedPositions: IntRange): SourceRange? {
    val isOpeningDeleted = pair.opening isInside deletedPositions
    val isClosingDeleted = pair.closing isInside deletedPositions
    if (isOpeningDeleted == isClosingDeleted) return null
    return if (isOpeningDeleted) pair.closing else pair.opening
}

/** Also deletes the lines whose other half is gone, so a lone fence can't turn the rest of the file into code. */
private fun withoutLeftOverLines(
    oldText: String,
    result: EditedText,
    leftOverLines: List<SourceRange>,
    editEnd: Int
): EditedText {
    val lengthChange = result.text.length - oldText.length
    var newText = result.text
    var newCursor = result.cursor
    for (line in leftOverLines.sortedByDescending { it.start }) {
        val isBelowEdit = line.start >= editEnd
        val lineStart = if (isBelowEdit) line.start + lengthChange else line.start
        val lineEnd = minOf(lineStart + (line.end - line.start) + 1, newText.length)
        newText = newText.removeRange(lineStart, lineEnd)
        if (!isBelowEdit) newCursor -= lineEnd - lineStart
    }
    return EditedText(newText, newCursor)
}

/** Whether a line lies completely within the positions. */
private infix fun SourceRange.isInside(positions: IntRange): Boolean = start >= positions.first && end <= positions.last

/** Whether the cursor is on "***" or "___", which looks like a divider but may be the start of bold italic words. */
private fun isOnUnfinishedMarker(result: EditedText, preview: MarkdownPreview): Boolean =
    preview.drawnLines.any { line -> result.cursor == line.end && isTypingOnUnfinishedMarker(result.text, line, preview) }

/** Whether the locked line is a "***" or "___" that can still be typed on. */
private fun isTypingOnUnfinishedMarker(text: String, lockedLines: SourceRange, preview: MarkdownPreview): Boolean =
    lockedLines in preview.drawnLines && text[lockedLines.start] in UNFINISHED_MARKER_CHARACTERS
