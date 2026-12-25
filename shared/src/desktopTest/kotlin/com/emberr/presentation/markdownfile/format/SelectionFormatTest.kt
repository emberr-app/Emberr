// Checks that formatting a selection writes Markdown that keeps every word and the formatting around it.
package com.emberr.presentation.markdownfile.format

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.emberr.presentation.markdownfile.preview.markdownPreviewOf
import com.emberr.presentation.markdownfile.preview.tableCellPreviewOf
import com.emberr.presentation.markdownfile.preview.testPreviewColors
import kotlin.test.Test
import kotlin.test.assertEquals

/** Tests formatting of selected text; "[" and "]" mark the selection. */
class SelectionFormatTest {

    /** Only the selected words change, and formatting that is cut through is written again on both sides. */
    @Test
    fun onlySelectedWordsChange() {
        assertEquals("a **[b** ]c", afterFormat("a [b ]c", "bold"))
        assertEquals("**a** [b] **c**", afterFormat("**a [b] c**", "bold"))
        assertEquals("**a [b]**", afterFormat("**a** [b]", "bold"))
        assertEquals("x **[y** ==**z]** w==", afterFormat("x [y ==z] w==", "bold"))
        assertEquals("**[a] *b***", afterFormat("***[a] b***", "italic"))
    }

    /** Every line gets its own markers behind its list marker, and code stays as it is. */
    @Test
    fun eachLineIsFormattedOnItsOwn() {
        assertEquals("- **[one**\n> **two]**", afterFormat("- [one\n> two]", "bold"))
        assertEquals("**[a**\n```\nb\n```\n**c]**", afterFormat("[a\n```\nb\n```\nc]", "bold"))
    }

    /** Formats the text between the brackets and returns the result with the new selection in brackets. */
    private fun afterFormat(textWithSelection: String, menuFormat: String): String {
        val start = textWithSelection.indexOf('[')
        val end = textWithSelection.indexOf(']') - 1
        val text = textWithSelection.replace("[", "").replace("]", "")
        val value = TextFieldValue(text, TextRange(start, end))
        val preview = markdownPreviewOf(text, testPreviewColors)
        val result = valueWithSelectionFormat(value, menuFormat, preview) { line -> tableCellPreviewOf(line, testPreviewColors) }
        return result.text
            .replaceRange(result.selection.end, result.selection.end, "]")
            .replaceRange(result.selection.start, result.selection.start, "[")
    }
}
