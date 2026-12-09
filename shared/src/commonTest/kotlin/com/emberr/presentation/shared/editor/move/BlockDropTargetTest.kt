package com.emberr.presentation.shared.editor.move

import com.emberr.domain.model.ColumnBlock
import com.emberr.domain.model.ColumnsBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.TextBlock
import com.emberr.domain.model.ToggleBlock
import com.emberr.presentation.shared.editor.columns.withValidColumnShape
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val EditTime = 100L
private const val DropTime = 500L

class BlockDropTargetTest {

    private fun text(id: String, indentationLevel: Int = 0) =
        TextBlock(id = id, indentationLevel = indentationLevel, updatedAt = EditTime)

    private fun List<NoteBlock>.idsWithIndent(): List<String> = map { "${it.id}:${it.indentationLevel}" }

    @Test
    fun movingAToggleMovesItsChildrenWithIt() {
        val blocks = listOf(
            text("a"),
            ToggleBlock(id = "toggle"),
            text("child one", indentationLevel = 1),
            text("grandchild", indentationLevel = 2),
            text("b")
        )

        val moved = blocksAfterDrop(blocks, setOf("toggle"), BlockDropTarget.BetweenBlocks(afterBlockId = "b"), now = DropTime)

        assertEquals(listOf("a:0", "b:0", "toggle:0", "child one:1", "grandchild:2"), moved.idsWithIndent())
    }

    @Test
    fun droppingOntoACollapsedToggleMakesTheBlocksItsLastChildren() {
        val blocks = listOf(
            text("x"),
            ToggleBlock(id = "toggle", isExpanded = false),
            text("hidden child", indentationLevel = 1),
            text("y")
        )

        val moved = blocksAfterDrop(blocks, setOf("x"), BlockDropTarget.IntoCollapsedBlock(blockId = "toggle"), now = DropTime)

        assertEquals(listOf("toggle:0", "hidden child:1", "x:1", "y:0"), moved.idsWithIndent())
    }

    @Test
    fun selectedBlocksThatWereApartEndUpTogetherInTheirOriginalOrder() {
        val blocks = listOf(text("a"), text("b"), text("c"), text("d"), text("e"))

        val moved = blocksAfterDrop(blocks, setOf("d", "b"), BlockDropTarget.BetweenBlocks(afterBlockId = "e"), now = DropTime)

        assertEquals(listOf("a", "c", "e", "b", "d"), moved.map { it.id })
    }

    @Test
    fun aDropBetweenBlocksTakesTheIndentOfTheBlockBelowAndADropUnderAnOpenToggleGoesInside() {
        val nestedList = listOf(text("parent"), text("first child", indentationLevel = 1), text("second child", indentationLevel = 1), text("moved"))
        val betweenChildren = blocksAfterDrop(nestedList, setOf("moved"), BlockDropTarget.BetweenBlocks(afterBlockId = "first child"), now = DropTime)
        assertEquals(listOf("parent:0", "first child:1", "moved:1", "second child:1"), betweenChildren.idsWithIndent())

        val withEmptyToggle = listOf(ToggleBlock(id = "toggle"), text("other"), text("moved"))
        val underToggleTitle = blocksAfterDrop(withEmptyToggle, setOf("moved"), BlockDropTarget.BetweenBlocks(afterBlockId = "toggle"), now = DropTime)
        assertEquals(listOf("toggle:0", "moved:1", "other:0"), underToggleTitle.idsWithIndent())
    }

    @Test
    fun aDropAtTheVeryEndOfTheNoteIsTopLevel() {
        val blocks = listOf(ToggleBlock(id = "toggle"), text("moved", indentationLevel = 1), text("last child", indentationLevel = 1))

        val moved = blocksAfterDrop(blocks, setOf("moved"), BlockDropTarget.BetweenBlocks(afterBlockId = "last child"), now = DropTime)

        assertEquals(listOf("toggle:0", "last child:1", "moved:0"), moved.idsWithIndent())
    }

    @Test
    fun aDropThatOnlyChangesIndentGivesOnlyTheReIndentedBlocksTheDropTime() {
        val blocks = listOf(
            ToggleBlock(id = "toggle", updatedAt = EditTime),
            text("moved"),
            text("child of moved", indentationLevel = 1),
            text("after")
        )

        val moved = blocksAfterDrop(blocks, setOf("moved"), BlockDropTarget.BetweenBlocks(afterBlockId = "toggle"), now = DropTime)

        assertEquals(listOf("toggle:0", "moved:1", "child of moved:2", "after:0"), moved.idsWithIndent())
        assertEquals(listOf(EditTime, DropTime, DropTime, EditTime), moved.map { it.updatedAt })
    }

    private fun noteWithARowOfColumns() = listOf(
        text("above"),
        ColumnsBlock(id = "row"),
        ColumnBlock(id = "left column", indentationLevel = 1),
        text("left", indentationLevel = 2),
        ColumnBlock(id = "right column", indentationLevel = 1),
        text("right", indentationLevel = 2),
        text("moved")
    )

    @Test
    fun aDropRightAboveARowOfColumnsLandsAboveTheRowAtTheRowsIndent() {
        val moved = blocksAfterDrop(noteWithARowOfColumns(), setOf("moved"), BlockDropTarget.BetweenBlocks(afterBlockId = "above"), now = DropTime)

        assertEquals(
            listOf("above:0", "moved:0", "row:0", "left column:1", "left:2", "right column:1", "right:2"),
            moved.idsWithIndent()
        )
        assertEquals(moved, withValidColumnShape(moved, now = DropTime))
    }

    @Test
    fun aDropAfterAColumnsLastBlockStaysInThatColumn() {
        val moved = blocksAfterDrop(noteWithARowOfColumns(), setOf("moved"), BlockDropTarget.BetweenBlocks(afterBlockId = "left"), now = DropTime)

        assertEquals(
            listOf("above:0", "row:0", "left column:1", "left:2", "moved:2", "right column:1", "right:2"),
            moved.idsWithIndent()
        )
        assertEquals(moved, withValidColumnShape(moved, now = DropTime))
    }

    private fun movedOneStep(blocks: List<NoteBlock>, blockId: String, direction: BlockMoveDirection): List<NoteBlock>? =
        dropTargetForMovingOneStep(blocks, setOf(blockId), direction)
            ?.let { target -> blocksAfterDrop(blocks, setOf(blockId), target, now = DropTime) }

    @Test
    fun movingDownJumpsOverACollapsedToggleWithItsHiddenChildren() {
        val blocks = listOf(
            text("moved"),
            ToggleBlock(id = "toggle", isExpanded = false),
            text("hidden child", indentationLevel = 1),
            TextBlock(id = "after", text = "after", updatedAt = EditTime)
        )

        val moved = movedOneStep(blocks, "moved", BlockMoveDirection.Down)

        assertEquals(listOf("toggle:0", "hidden child:1", "moved:0", "after:0"), moved?.idsWithIndent())
    }

    @Test
    fun movingUpFromAToggleFirstChildLeavesTheToggleAndMovingDownStopsAtTheEmptyLastLine() {
        val blocks = listOf(text("a"), ToggleBlock(id = "toggle"), text("moved", indentationLevel = 1), text("other child", indentationLevel = 1))

        val movedUp = movedOneStep(blocks, "moved", BlockMoveDirection.Up)
        assertEquals(listOf("a:0", "moved:0", "toggle:0", "other child:1"), movedUp?.idsWithIndent())

        val withEmptyLastLine = listOf(TextBlock(id = "moved", text = "moved", updatedAt = EditTime), text("empty last line"))
        assertNull(dropTargetForMovingOneStep(withEmptyLastLine, setOf("moved"), BlockMoveDirection.Down))
    }
}
