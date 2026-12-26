// A part of the file that is read and edited on its own, so an edit doesn't have to look at the whole file.
package com.emberr.presentation.markdownfile.sections

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

/** The file's text from start up to end; positions in the window count from its own start. */
class EditWindow(private val fileText: String, val start: Int, private val end: Int) {

    val text: String = fileText.substring(start, end)
    val isStartOfFile: Boolean get() = start == 0

    /** Turns a position in the file into one in the window; positions outside of it end up at its nearest edge. */
    fun positionInWindow(filePosition: Int): Int = (filePosition - start).coerceIn(0, text.length)

    /** Returns the window's text with the file's selection. */
    fun valueWith(fileSelection: TextRange): TextFieldValue =
        TextFieldValue(text, TextRange(positionInWindow(fileSelection.start), positionInWindow(fileSelection.end)))

    /** Cuts the window out of the file's value after an edit that only changed text inside the window. */
    fun valueAfterEdit(newFileValue: TextFieldValue): TextFieldValue {
        val textBelowLength = fileText.length - end
        val newText = newFileValue.text.substring(start, newFileValue.text.length - textBelowLength)
        val newSelection = TextRange(
            (newFileValue.selection.start - start).coerceIn(0, newText.length),
            (newFileValue.selection.end - start).coerceIn(0, newText.length)
        )
        return TextFieldValue(newText, newSelection)
    }

    /** Puts an edited window back into the file. */
    fun fileValueWith(windowValue: TextFieldValue): TextFieldValue =
        TextFieldValue(
            text = fileText.replaceRange(start, end, windowValue.text),
            selection = TextRange(start + windowValue.selection.start, start + windowValue.selection.end)
        )
}
