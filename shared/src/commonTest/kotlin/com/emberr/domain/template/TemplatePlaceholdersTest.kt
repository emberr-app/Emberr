package com.emberr.domain.template

import com.emberr.domain.model.CodeBlock
import com.emberr.domain.model.InlineSpan
import com.emberr.domain.model.TableBlock
import com.emberr.domain.model.TextBlock
import kotlin.test.Test
import kotlin.test.assertEquals

class TemplatePlaceholdersTest {

    private val values = TemplatePlaceholderValues(date = "Nov 16, 2026", weekday = "Monday", timeIfKnown = "9:30 AM")
    private val valuesWithoutTime = values.copy(timeIfKnown = null)

    @Test
    fun fillsTitleTextAndTableCellsKeepsStylesAlignedAndLeavesCodeAndUnknownBracesAlone() {
        val text = TextBlock(
            id = "text",
            text = "Dinner {date} tonight {other}",
            inlineSpans = listOf(
                InlineSpan(start = 0, end = 6, bold = true),
                InlineSpan(start = 7, end = 13, italic = true),
                InlineSpan(start = 14, end = 21, underline = true)
            )
        )
        val table = TableBlock(
            id = "table",
            rows = listOf(listOf("{weekday}", "plain")),
            cellSpans = mapOf("0:0" to listOf(InlineSpan(start = 0, end = 9, bold = true)))
        )
        val code = CodeBlock(id = "code", code = "val day = \"{date}\"")

        val filled = listOf(text, table, code).withTemplatePlaceholdersFilled(values)

        assertEquals("Dinner Nov 16, 2026 at 9:30 AM", "Dinner {date} at {time}".withTemplatePlaceholdersFilled(values))
        val filledText = filled[0] as TextBlock
        assertEquals("Dinner Nov 16, 2026 tonight {other}", filledText.text)
        assertEquals(
            listOf(
                InlineSpan(start = 0, end = 6, bold = true),
                InlineSpan(start = 7, end = 19, italic = true),
                InlineSpan(start = 20, end = 27, underline = true)
            ),
            filledText.inlineSpans
        )
        val filledTable = filled[1] as TableBlock
        assertEquals(listOf(listOf("Monday", "plain")), filledTable.rows)
        assertEquals(listOf(InlineSpan(start = 0, end = 6, bold = true)), filledTable.cellSpans["0:0"])
        assertEquals(code, filled[2])
    }

    @Test
    fun leavesTimeAsTextWhenThereIsNoTimeToFill() {
        assertEquals("Monday Nov 16, 2026 {time}", "{weekday} {date} {time}".withTemplatePlaceholdersFilled(valuesWithoutTime))
    }
}
