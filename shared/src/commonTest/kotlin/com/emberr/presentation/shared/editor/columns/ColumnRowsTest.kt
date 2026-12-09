package com.emberr.presentation.shared.editor.columns

import com.emberr.domain.model.ColumnBlock
import com.emberr.domain.model.ColumnsBlock
import com.emberr.domain.model.TextBlock
import com.emberr.domain.model.ToggleBlock
import kotlin.test.Test
import kotlin.test.assertEquals

class ColumnRowsTest {

    @Test
    fun aRowInsideAToggleWithAToggleInOneColumnIsGroupedIntoItsColumns() {
        val blocks = listOf(
            ToggleBlock(id = "trip", text = "Trip"),
            ColumnsBlock(id = "row", indentationLevel = 1),
            ColumnBlock(id = "left column", widthShare = 0.25f, indentationLevel = 2),
            ToggleBlock(id = "packing", text = "Packing", indentationLevel = 3),
            TextBlock(id = "passport", text = "Passport", indentationLevel = 4),
            ColumnBlock(id = "right column", widthShare = null, indentationLevel = 2),
            TextBlock(id = "hotel", text = "Hotel", indentationLevel = 3),
            TextBlock(id = "after", text = "After")
        )
        val shownBlocks = blocks.filter { it !is ColumnsBlock && it !is ColumnBlock }
        val columnRows = columnRowsOnScreenOf(blocks)

        val listItems = editorListItemsOf(shownBlocks, shownBlocks.atTheirIndentOnScreen(columnRows), columnRows.rows)

        assertEquals(listOf("trip", "row", "after"), listItems.items.map { it.key })
        val row = listItems.items[1] as ColumnRowItem
        assertEquals(1, row.look.displayedIndentationLevel)
        assertEquals(listOf("left column", "right column"), row.columns.map { it.id })
        assertEquals(1f / 3, row.columns[0].weight, absoluteTolerance = 0.0001f)
        assertEquals(2f / 3, row.columns[1].weight, absoluteTolerance = 0.0001f)
        assertEquals(
            listOf(listOf("packing:0", "passport:1"), listOf("hotel:0")),
            row.columns.map { column -> column.shownBlocks.map { "${it.block.id}:${it.look.displayedIndentationLevel}" } }
        )
    }
}
