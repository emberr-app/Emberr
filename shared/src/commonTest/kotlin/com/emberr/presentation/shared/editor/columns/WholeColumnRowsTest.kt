package com.emberr.presentation.shared.editor.columns

import com.emberr.domain.model.ColumnBlock
import com.emberr.domain.model.ColumnsBlock
import com.emberr.domain.model.TextBlock
import com.emberr.domain.model.ToggleBlock
import kotlin.test.Test
import kotlin.test.assertEquals

class WholeColumnRowsTest {

    private val blocks = listOf(
        TextBlock(id = "before", text = "before"),
        ColumnsBlock(id = "row"),
        ColumnBlock(id = "first column", indentationLevel = 1),
        TextBlock(id = "fruits", text = "fruits", indentationLevel = 2),
        TextBlock(id = "apples", text = "apples", indentationLevel = 3),
        ColumnBlock(id = "second column", indentationLevel = 1),
        TextBlock(id = "removed", text = "removed", indentationLevel = 2, isDeleted = true),
        TextBlock(id = "carrots", text = "carrots", indentationLevel = 2),
        TextBlock(id = "after", text = "after")
    )

    private fun idsWithIndentCopiedFrom(vararg copiedIds: String): List<String> =
        blocks.copiedWithWholeColumnRowsKept(blocks.filter { it.id in copiedIds })
            .map { "${it.id}:${it.indentationLevel}" }

    @Test
    fun aCopyHoldingEveryBlockOfARowKeepsItsMarkersInSavedOrder() {
        assertEquals(
            listOf("before:0", "row:0", "first column:1", "fruits:2", "apples:3", "second column:1", "carrots:2"),
            idsWithIndentCopiedFrom("before", "fruits", "apples", "carrots")
        )
    }

    @Test
    fun aCopyOfPartOfARowGivesPlainBlocksAtTheIndentTheyWouldHaveWithoutTheRow() {
        assertEquals(
            listOf("before:0", "fruits:0", "apples:1"),
            idsWithIndentCopiedFrom("before", "fruits", "apples")
        )
    }

    @Test
    fun aMoveOfEveryShownBlockOfARowMovesTheRowAndAMoveOfPartOfItDoesNot() {
        val blocksWithCollapsedToggle = listOf(
            ColumnsBlock(id = "row"),
            ColumnBlock(id = "first column", indentationLevel = 1),
            ToggleBlock(id = "toggle", isExpanded = false, indentationLevel = 2),
            TextBlock(id = "hidden", text = "hidden", indentationLevel = 3),
            ColumnBlock(id = "second column", indentationLevel = 1),
            TextBlock(id = "carrots", text = "carrots", indentationLevel = 2),
            TextBlock(id = "after", text = "after")
        )

        assertEquals(
            setOf("row", "after"),
            blocksWithCollapsedToggle.idsWithFullyChosenRowsReplacedByTheirRow(setOf("toggle", "carrots", "after"))
        )
        assertEquals(setOf("toggle"), blocksWithCollapsedToggle.idsWithFullyChosenRowsReplacedByTheirRow(setOf("toggle")))
    }
}
