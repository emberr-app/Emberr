// Checks that aligning a table column leaves the rest of the table as written.
package com.emberr.presentation.markdownfile.editing

import com.emberr.domain.model.TextAlignment
import com.emberr.presentation.markdownfile.preview.markdownPreviewOf
import com.emberr.presentation.markdownfile.preview.testPreviewColors
import kotlin.test.Test
import kotlin.test.assertEquals

/** Tests the changes to a table's "---" line. */
class MarkdownTableEditsTest {

    /** Only the column's own part of the "---" line changes, also in a table without outer marks or with a short "---" line. */
    @Test
    fun aligningChangesOnlyItsColumn() {
        assertEquals("| a | b |\n| :--- | ---: |\n| c | d |", afterAligning("| a | b |\n| :--- | --- |\n| c | d |", TextAlignment.RIGHT))
        assertEquals("a|b\n-----|:--:\nc|d", afterAligning("a|b\n-----|--:\nc|d", TextAlignment.CENTER))
        assertEquals("| a | b |\n| --- | --- |", afterAligning("| a | b |\n| --- | :---: |", TextAlignment.LEFT))
        assertEquals("| a | b |\n| --- | :---: |", afterAligning("| a | b |\n| --- |", TextAlignment.CENTER))
    }

    /** Aligns the second column, checks that it is read back that way and returns the table's text. */
    private fun afterAligning(file: String, alignment: TextAlignment): String {
        val table = markdownPreviewOf(file, testPreviewColors).tables.single()
        val newText = tableWithColumnAligned(table, columnIndex = 1, alignment = alignment)
        assertEquals(alignment, markdownPreviewOf(newText, testPreviewColors).tables.single().alignmentOf(1))
        return newText
    }
}
