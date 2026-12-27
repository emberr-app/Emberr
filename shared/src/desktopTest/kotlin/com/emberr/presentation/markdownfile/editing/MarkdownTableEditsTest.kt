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

    /** A table in a quote stays in it, whatever is added or removed. */
    @Test
    fun quotedTablesKeepTheirQuoteMarks() {
        val table = markdownPreviewOf("> a\n> | b | c |\n> |---|---|\n>| d | e |\n> f", testPreviewColors).tables.single()
        assertEquals("> | b | c |\n> |---|---|\n>| d | e |\n> |   |   |", tableWithRowBelow(table, rowIndex = 1))
        assertEquals("> | b | c |\n> |---|---|", tableWithoutRow(table, rowIndex = 1))
        assertEquals("> |   | b | c |\n> | --- |---|---|\n>|   | d | e |", tableWithColumnAt(table, columnIndex = 0))
        assertEquals("> | c |\n> |---|\n>| e |", tableWithoutColumn(table, columnIndex = 0))
        assertEquals("> ", textWithoutTable(table))
    }

    /** Aligns the second column, checks that it is read back that way and returns the table's text. */
    private fun afterAligning(file: String, alignment: TextAlignment): String {
        val table = markdownPreviewOf(file, testPreviewColors).tables.single()
        val newText = tableWithColumnAligned(table, columnIndex = 1, alignment = alignment)
        assertEquals(alignment, markdownPreviewOf(newText, testPreviewColors).tables.single().alignmentOf(1))
        return newText
    }
}
