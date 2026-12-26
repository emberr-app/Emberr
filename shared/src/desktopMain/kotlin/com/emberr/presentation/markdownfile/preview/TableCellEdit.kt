// Keeps the text, the cursor and the place in the file of a table cell while someone types in it.
package com.emberr.presentation.markdownfile.preview

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

/** What one cell shows; it knows its place in the file after each letter, even before the table is drawn again. */
@Stable
class TableCellEdit(private var cell: PreviewTableCell) {
    var value by mutableStateOf(TextFieldValue(cell.text))
        private set

    /** Takes over the cell read from the file, and keeps the cursor near its place when the text there is different. */
    fun follow(cellInFile: PreviewTableCell) {
        if (cellInFile == cell) return
        cell = cellInFile
        if (value.text.trim() == cellInFile.text) return
        val cursor = value.selection.end.coerceAtMost(cellInFile.text.length)
        value = TextFieldValue(cellInFile.text, TextRange(cursor))
    }

    /** Shows a value and writes changed text to the file; spaces at its ends stay on screen only, because the file can't tell them from padding. */
    fun show(newValue: TextFieldValue, onReplaceSourceText: (SourceRange, String) -> Unit) {
        value = newValue
        val newCellText = newValue.text.trim()
        if (newCellText == cell.text) return
        val oldRange = cell.sourceRange
        val textInFile = newCellText.replace("|", "\\|")
        cell = PreviewTableCell(SourceRange(oldRange.start, oldRange.start + textInFile.length), newCellText)
        onReplaceSourceText(oldRange, textInFile)
    }
}
