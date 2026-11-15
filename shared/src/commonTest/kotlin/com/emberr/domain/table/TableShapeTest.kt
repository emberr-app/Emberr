package com.emberr.domain.table

import com.emberr.domain.model.NoteBlockSerializer
import com.emberr.domain.model.TableBlock
import com.emberr.domain.model.TableCellStyle
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class TableShapeTest {

    private val redStyle = TableCellStyle(backgroundColorHex = "#FF0000")

    private fun twoByTwoTable() = TableBlock(
        id = "table",
        rows = listOf(listOf("a", "b"), listOf("c", "d")),
        cellStyles = mapOf("1:0" to redStyle),
        rowStyles = mapOf("1" to redStyle),
        columnStyles = mapOf("0" to redStyle)
    )

    @Test
    fun tableSavedBeforeIdsExistGetsPositionIds() {
        val oldJson = """{"type":"table","id":"table","rows":[["a","b"],["c","d"]],"updatedAt":1}"""
        val table = Json { ignoreUnknownKeys = true }.decodeFromString(NoteBlockSerializer, oldJson) as TableBlock

        assertEquals(listOf("row-0", "row-1"), table.effectiveRowIds())
        assertEquals(listOf("column-0", "column-1"), table.effectiveColumnIds())
    }

    @Test
    fun insertingARowAboveKeepsColorsOnTheirOwnRowAndColumn() {
        val table = twoByTwoTable()
        val newRowId = "new-row"

        val changed = table.withShape(
            newRows = listOf(listOf("", ""), listOf("a", "b"), listOf("c", "d")),
            newRowIds = listOf(newRowId) + table.effectiveRowIds(),
            newColumnIds = table.effectiveColumnIds()
        )

        assertEquals(mapOf("2:0" to redStyle), changed.cellStyles)
        assertEquals(mapOf("2" to redStyle), changed.rowStyles)
        assertEquals(mapOf("0" to redStyle), changed.columnStyles)
    }

    @Test
    fun movingAndDeletingKeepOrDropColorsWithTheirRowAndColumn() {
        val table = twoByTwoTable()

        val moved = table.withShape(
            newRows = listOf(listOf("c", "d"), listOf("a", "b")),
            newRowIds = table.effectiveRowIds().withSwapped(0, 1),
            newColumnIds = table.effectiveColumnIds()
        )
        assertEquals(mapOf("0:0" to redStyle), moved.cellStyles)
        assertEquals(mapOf("0" to redStyle), moved.rowStyles)

        val withoutColoredRow = table.withShape(
            newRows = listOf(listOf("a", "b")),
            newRowIds = listOf("row-0"),
            newColumnIds = table.effectiveColumnIds()
        )
        assertEquals(emptyMap(), withoutColoredRow.cellStyles)
        assertEquals(emptyMap(), withoutColoredRow.rowStyles)
    }
}
