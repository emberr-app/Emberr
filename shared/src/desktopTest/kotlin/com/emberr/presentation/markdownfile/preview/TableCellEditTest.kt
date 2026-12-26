// Checks that typing in a table cell writes to the right place in the file and keeps the cursor.
package com.emberr.presentation.markdownfile.preview

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import kotlin.test.Test
import kotlin.test.assertEquals

/** Tests typing in one cell. */
class TableCellEditTest {

    /** Types letters, one of them a "|", without the table being drawn again in between. */
    @Test
    fun lettersTypedBeforeTheTableIsDrawnAgainAreWrittenOnce() {
        var fileText = "| Tea | 4 |"
        val cellEdit = TableCellEdit(PreviewTableCell(SourceRange(2, 5), "Tea"))
        for (typedText in listOf("Teas", "Teas|", "Teas|x")) {
            cellEdit.show(TextFieldValue(typedText, TextRange(typedText.length))) { range, replacement ->
                fileText = fileText.replaceRange(range.start, range.end, replacement)
            }
        }
        assertEquals("| Teas\\|x | 4 |", fileText)
    }

    /** Changes the file from outside, as undo does. */
    @Test
    fun cursorStaysNearItsPlaceWhenTheFileChanges() {
        val cellEdit = TableCellEdit(PreviewTableCell(SourceRange(2, 5), "Tea"))
        cellEdit.show(TextFieldValue("Teas", TextRange(4))) { _, _ -> }
        cellEdit.follow(PreviewTableCell(SourceRange(2, 5), "Tea"))
        assertEquals(TextFieldValue("Tea", TextRange(3)), cellEdit.value)
    }
}
