package com.emberr.presentation.shared.editor.columns

import com.emberr.domain.model.ColumnBlock
import com.emberr.domain.model.ColumnsBlock
import com.emberr.domain.model.TextBlock
import com.emberr.domain.model.ToggleBlock
import kotlin.test.Test
import kotlin.test.assertEquals

class NoteColumnLayoutTest {

    @Test
    fun aBlockInARowInsideAToggleIsDrawnOneStepRightOfTheToggle() {
        val blocks = listOf(
            ToggleBlock(id = "toggle", text = "Trip"),
            ColumnsBlock(id = "row", indentationLevel = 1),
            ColumnBlock(id = "left column", indentationLevel = 2),
            TextBlock(id = "left", text = "Left", indentationLevel = 3),
            TextBlock(id = "left child", text = "Left child", indentationLevel = 4),
            ColumnBlock(id = "right column", indentationLevel = 2),
            TextBlock(id = "right", text = "Right", indentationLevel = 3),
            TextBlock(id = "after", text = "After")
        )
        val shownBlocks = blocks.filter { it !is ColumnsBlock && it !is ColumnBlock }

        val onScreen = shownBlocks.withColumnIndentsHidden(noteColumnLayoutOf(blocks, drawsRowsSideBySide = false))

        assertEquals(
            listOf("toggle:0", "left:1", "left child:2", "right:1", "after:0"),
            onScreen.map { "${it.id}:${it.indentationLevel}" }
        )
    }
}
