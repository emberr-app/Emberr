// Checks where dragged and keyboard-moved blocks land, and that rows of columns keep a valid shape.
package com.emberr.presentation.shared.editor.move

import com.emberr.domain.model.CalloutBoxBlock
import com.emberr.domain.model.ColumnBlock
import com.emberr.domain.model.ColumnsBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.TextBlock
import com.emberr.domain.model.ToggleBlock
import com.emberr.domain.model.withIndentationLevel
import com.emberr.domain.model.withValidColumnShape
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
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

    private fun newIds(): () -> String {
        var count = 0
        return { "new ${++count}" }
    }

    private fun List<NoteBlock>.widthShares(): List<Float?> = filterIsInstance<ColumnBlock>().map { it.widthShare }

    @Test
    fun droppingBesideABlockOutsideARowMakesATwoColumnRowAndTheTargetKeepsItsChildren() {
        val blocks = listOf(text("above"), ToggleBlock(id = "target"), text("child", indentationLevel = 1), text("moved"))

        val onTheLeft = blocksAfterDrop(blocks, setOf("moved"), BlockDropTarget.BesideBlock("target", BlockSide.Left), DropTime, newIds())
        assertEquals(
            listOf("above:0", "new 1:0", "new 2:1", "moved:2", "new 3:1", "target:2", "child:3"),
            onTheLeft.idsWithIndent()
        )
        assertIs<ColumnsBlock>(onTheLeft[1])
        assertIs<ColumnBlock>(onTheLeft[2])
        assertIs<ColumnBlock>(onTheLeft[4])
        assertEquals(onTheLeft, withValidColumnShape(onTheLeft, now = DropTime))

        val onTheRight = blocksAfterDrop(blocks, setOf("moved"), BlockDropTarget.BesideBlock("target", BlockSide.Right), DropTime, newIds())
        assertEquals(
            listOf("above:0", "new 1:0", "new 2:1", "target:2", "child:3", "new 3:1", "moved:2"),
            onTheRight.idsWithIndent()
        )
    }

    private fun noteWithThreeColumns(widthShares: List<Float?>) = listOf(
        ColumnsBlock(id = "row"),
        ColumnBlock(id = "first column", widthShare = widthShares[0], indentationLevel = 1, updatedAt = EditTime),
        text("first", indentationLevel = 2),
        ColumnBlock(id = "second column", widthShare = widthShares[1], indentationLevel = 1, updatedAt = EditTime),
        text("second", indentationLevel = 2),
        ColumnBlock(id = "third column", widthShare = widthShares[2], indentationLevel = 1, updatedAt = EditTime),
        text("third", indentationLevel = 2),
        text("moved")
    )

    @Test
    fun droppingBesideABlockInARowAddsAColumnThereAndShrinksCustomWidthsEvenly() {
        val besideSecond = BlockDropTarget.BesideBlock("second", BlockSide.Right)

        val equalRow = blocksAfterDrop(noteWithThreeColumns(listOf(null, null, null)), setOf("moved"), besideSecond, DropTime, newIds())
        assertEquals(
            listOf("row:0", "first column:1", "first:2", "second column:1", "second:2", "new 1:1", "moved:2", "third column:1", "third:2"),
            equalRow.idsWithIndent()
        )
        assertEquals(listOf(null, null, null, null), equalRow.widthShares())

        val resizedRow = blocksAfterDrop(noteWithThreeColumns(listOf(0.5f, 0.25f, 0.25f)), setOf("moved"), besideSecond, DropTime, newIds())
        assertEquals(listOf(0.375f, 0.1875f, 0.25f, 0.1875f), resizedRow.widthShares())
        assertEquals(listOf(DropTime, DropTime, DropTime, DropTime), resizedRow.filterIsInstance<ColumnBlock>().map { it.updatedAt })
    }

    @Test
    fun besideIsNotOfferedInAFullRowOrWhenTheDraggedBlocksHoldARow() {
        val fullRow = listOf(ColumnsBlock(id = "row")) +
            (1..8).flatMap { listOf(ColumnBlock(id = "column $it", indentationLevel = 1), text("in column $it", indentationLevel = 2)) } +
            text("moved")
        assertNull(indentationLevelForDrop(fullRow, setOf("moved"), BlockDropTarget.BesideBlock("in column 1", BlockSide.Left)))

        val toggleHoldingARow = listOf(ToggleBlock(id = "dragged toggle")) +
            noteWithThreeColumns(listOf(null, null, null)).dropLast(1).map { it.withIndentationLevel(it.indentationLevel + 1) } +
            text("target")
        assertNull(indentationLevelForDrop(toggleHoldingARow, setOf("dragged toggle"), BlockDropTarget.BesideBlock("target", BlockSide.Right)))
    }

    @Test
    fun aDropAtTheTopOfTheSecondColumnLandsThereAtItsBaseIndent() {
        val moved = blocksAfterDrop(noteWithARowOfColumns(), setOf("moved"), BlockDropTarget.IntoColumn("right column", afterBlockId = null), now = DropTime)

        assertEquals(
            listOf("above:0", "row:0", "left column:1", "left:2", "right column:1", "moved:2", "right:2"),
            moved.idsWithIndent()
        )
    }

    /** Makes a Callout 2 box with no icon or color. */
    private fun box(id: String, indentationLevel: Int) =
        CalloutBoxBlock(id = id, indentationLevel = indentationLevel, updatedAt = EditTime)

    @Test
    fun droppingBesideABlockInACalloutBoxInAColumnMakesAnInnerRowInsideTheBox() {
        val blocks = listOf(
            ColumnsBlock(id = "row"),
            ColumnBlock(id = "left column", indentationLevel = 1),
            box("box", indentationLevel = 2),
            text("target", indentationLevel = 3),
            ColumnBlock(id = "right column", indentationLevel = 1),
            text("right", indentationLevel = 2),
            text("moved")
        )

        val moved = blocksAfterDrop(blocks, setOf("moved"), BlockDropTarget.BesideBlock("target", BlockSide.Right), DropTime, newIds())

        assertEquals(
            listOf("row:0", "left column:1", "box:2", "new 1:3", "new 2:4", "target:5", "new 3:4", "moved:5", "right column:1", "right:2"),
            moved.idsWithIndent()
        )
        assertEquals(moved, withValidColumnShape(moved, now = DropTime))
    }

    @Test
    fun aRowMayBeDroppedIntoACalloutBoxInAColumnButNotStraightIntoTheColumn() {
        val blocks = listOf(
            ColumnsBlock(id = "outer row"),
            ColumnBlock(id = "outer left", indentationLevel = 1),
            box("box", indentationLevel = 2),
            text("in box", indentationLevel = 3),
            ColumnBlock(id = "outer right", indentationLevel = 1),
            text("right", indentationLevel = 2),
            ColumnsBlock(id = "moved row"),
            ColumnBlock(id = "moved left", indentationLevel = 1),
            text("a", indentationLevel = 2),
            ColumnBlock(id = "moved right", indentationLevel = 1),
            text("b", indentationLevel = 2)
        )

        val intoTheBox = blocksAfterDrop(blocks, setOf("moved row"), BlockDropTarget.BetweenBlocks(afterBlockId = "box"), now = DropTime)
        assertEquals(
            listOf(
                "outer row:0", "outer left:1", "box:2", "moved row:3", "moved left:4", "a:5", "moved right:4", "b:5",
                "in box:3", "outer right:1", "right:2"
            ),
            intoTheBox.idsWithIndent()
        )
        assertEquals(intoTheBox, withValidColumnShape(intoTheBox, now = DropTime))

        assertNull(indentationLevelForDrop(blocks, setOf("moved row"), BlockDropTarget.BetweenBlocks(afterBlockId = "in box")))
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

    @Test
    fun aBlockMovedOneStepAcrossAColumnEdgeLandsAtThatEdgeAndTheRowStaysInPlace() {
        val blocks = listOf(
            ColumnsBlock(id = "row"),
            ColumnBlock(id = "left column", indentationLevel = 1),
            text("left 1", indentationLevel = 2),
            text("left 2", indentationLevel = 2),
            ColumnBlock(id = "right column", indentationLevel = 1),
            text("right 1", indentationLevel = 2),
            text("right 2", indentationLevel = 2)
        )

        assertEquals(
            listOf("row:0", "left column:1", "left 1:2", "right column:1", "left 2:2", "right 1:2", "right 2:2"),
            movedOneStep(blocks, "left 2", BlockMoveDirection.Down)?.idsWithIndent()
        )
        assertEquals(
            listOf("row:0", "left column:1", "left 2:2", "left 1:2", "right column:1", "right 1:2", "right 2:2"),
            movedOneStep(blocks, "left 2", BlockMoveDirection.Up)?.idsWithIndent()
        )
    }

    @Test
    fun aRowMovedUpOneStepGoesAboveTheWholeRowAboveAndBothStayRows() {
        val blocks = listOf(
            ColumnsBlock(id = "upper row"),
            ColumnBlock(id = "upper left column", indentationLevel = 1),
            text("upper left", indentationLevel = 2),
            ColumnBlock(id = "upper right column", indentationLevel = 1),
            text("upper right", indentationLevel = 2),
            ColumnsBlock(id = "lower row"),
            ColumnBlock(id = "lower left column", indentationLevel = 1),
            text("lower left", indentationLevel = 2),
            ColumnBlock(id = "lower right column", indentationLevel = 1),
            text("lower right", indentationLevel = 2)
        )

        val moved = movedOneStep(blocks, "lower row", BlockMoveDirection.Up)

        assertEquals(
            listOf(
                "lower row:0", "lower left column:1", "lower left:2", "lower right column:1", "lower right:2",
                "upper row:0", "upper left column:1", "upper left:2", "upper right column:1", "upper right:2"
            ),
            moved?.idsWithIndent()
        )
        assertEquals(moved, moved?.let { withValidColumnShape(it, now = DropTime) })
    }
}
