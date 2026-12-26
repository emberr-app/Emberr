// Describes one change to a file's text, worked out from what the text field asks for.
package com.emberr.presentation.markdownfile.editing

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.emberr.presentation.markdownfile.preview.SourceRange

/** Replaces the text from start up to end with the inserted text. */
data class TextEdit(val start: Int, val end: Int, val inserted: String, val isBackspace: Boolean = false) {
    /** Whether this deletes a single line break and nothing else. */
    fun deletesOneLineBreakIn(text: String): Boolean = end == start + 1 && inserted.isEmpty() && text[start] == '\n'
}

/** Text with the cursor's place in it. */
data class EditedText(val text: String, val cursor: Int) {
    /** Turns this into what a text field shows. */
    fun toTextFieldValue(): TextFieldValue = TextFieldValue(text, TextRange(cursor))
}

/** Works out what changed, using that the cursor always ends up right after the change, or returns null when it didn't. */
fun textEditBetween(oldValue: TextFieldValue, newValue: TextFieldValue): TextEdit? {
    val oldText = oldValue.text
    val newText = newValue.text
    val newCursor = newValue.selection.end
    val end = oldText.length - (newText.length - newCursor)
    if (!newValue.selection.collapsed || end < 0) return null
    if (!oldText.regionMatches(end, newText, newCursor, newText.length - newCursor)) return null

    val longestSameStart = minOf(end, newCursor)
    var start = 0
    while (start < longestSameStart && oldText[start] == newText[start]) start++
    return TextEdit(
        start = start,
        end = end,
        inserted = newText.substring(start, newCursor),
        isBackspace = oldValue.selection.collapsed && oldValue.selection.start == end && start < end
    )
}

/** Makes the change exactly as asked. */
fun textWithPlainEdit(text: String, edit: TextEdit): EditedText =
    EditedText(text.replaceRange(edit.start, edit.end, edit.inserted), edit.start + edit.inserted.length)

/** Deletes the selected text and leaves the cursor where it was. */
fun valueWithoutSelection(value: TextFieldValue): TextFieldValue {
    val selection = value.selection
    return TextFieldValue(value.text.removeRange(selection.min, selection.max), TextRange(selection.min))
}

/** Replaces part of the text from outside the text field, keeping the cursor on the same characters. */
fun withReplacedText(value: TextFieldValue, range: SourceRange, replacement: String): TextFieldValue {
    val newText = value.text.replaceRange(range.start, range.end, replacement)
    val lengthChange = replacement.length - (range.end - range.start)
    /** Shifts a position that comes after the replaced text. */
    fun shifted(position: Int): Int =
        if (position >= range.end) position + lengthChange else position.coerceAtMost(newText.length)
    return TextFieldValue(newText, TextRange(shifted(value.selection.start), shifted(value.selection.end)))
}
