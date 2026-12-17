// Checks that the column cleanup repairs broken rows without losing text or rows that may stay.
package com.emberr.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

private const val EditTime = 100L
private const val CleanupTime = 500L

class ColumnShapeTest {

    private fun text(id: String, indentationLevel: Int, text: String = id) =
        TextBlock(id = id, text = text, indentationLevel = indentationLevel, updatedAt = EditTime)

    private fun row(id: String, indentationLevel: Int = 0) =
        ColumnsBlock(id = id, indentationLevel = indentationLevel, updatedAt = EditTime)

    private fun column(id: String, indentationLevel: Int = 1) =
        ColumnBlock(id = id, indentationLevel = indentationLevel, updatedAt = EditTime)

    /** Makes a Callout 2 box with no icon or color. */
    private fun box(id: String, indentationLevel: Int) =
        CalloutBoxBlock(id = id, indentationLevel = indentationLevel, updatedAt = EditTime)

    private fun List<NoteBlock>.liveIdsWithIndent(): List<String> =
        filter { !it.isDeleted }.map { "${it.id}:${it.indentationLevel}" }

    private fun List<NoteBlock>.blockWithId(id: String): NoteBlock = first { it.id == id }

    @Test
    fun aColumnWithNoBlocksIsRemovedButAColumnWithOneEmptyLineStays() {
        val blocks = listOf(
            row("row"),
            column("first"),
            text("shopping", indentationLevel = 2),
            column("empty"),
            column("empty line"),
            text("blank", indentationLevel = 2, text = "")
        )

        val cleaned = withValidColumnShape(blocks, now = CleanupTime)

        assertEquals(listOf("row:0", "first:1", "shopping:2", "empty line:1", "blank:2"), cleaned.liveIdsWithIndent())
        assertTrue(cleaned.blockWithId("empty").isDeleted)
        assertEquals(CleanupTime, cleaned.blockWithId("empty").updatedAt)
    }

    @Test
    fun aRowLeftWithOneColumnTurnsBackIntoNormalBlocks() {
        val blocks = listOf(
            text("before", indentationLevel = 0),
            row("row"),
            column("only"),
            text("fruits", indentationLevel = 2),
            text("apples", indentationLevel = 3),
            text("after", indentationLevel = 0)
        )

        val cleaned = withValidColumnShape(blocks, now = CleanupTime)

        assertEquals(listOf("before:0", "fruits:0", "apples:1", "after:0"), cleaned.liveIdsWithIndent())
        listOf("row", "only", "fruits", "apples").forEach { id ->
            assertEquals(CleanupTime, cleaned.blockWithId(id).updatedAt, "$id kept its old time")
        }
        assertTrue(cleaned.blockWithId("row").isDeleted)
        assertTrue(cleaned.blockWithId("only").isDeleted)
        assertSame(blocks.blockWithId("after"), cleaned.blockWithId("after"))
    }

    @Test
    fun aBrokenShapeAfterAMergeIsRepairedWithoutLosingAnyContent() {
        val blocks = listOf(
            row("row"),
            column("first"),
            text("fruits", indentationLevel = 2),
            text("pulled out", indentationLevel = 1),
            text("its child", indentationLevel = 2),
            column("second"),
            text("vegetables", indentationLevel = 2),
            column("stray", indentationLevel = 0),
            text("inside stray", indentationLevel = 1),
            text("end", indentationLevel = 0)
        )

        val cleaned = withValidColumnShape(blocks, now = CleanupTime)

        assertEquals(
            listOf(
                "row:0", "first:1", "fruits:2", "pulled out:2", "its child:3",
                "second:1", "vegetables:2", "inside stray:0", "end:0"
            ),
            cleaned.liveIdsWithIndent()
        )
        assertTrue(cleaned.blockWithId("stray").isDeleted)
        val contentIds = blocks.filter { it is TextBlock }.map { it.id }
        assertEquals(contentIds, cleaned.filter { it is TextBlock && !it.isDeleted }.map { it.id })
    }

    @Test
    fun aBlockUnderARowWithNoColumnAboveItMovesOutToJustBeforeTheRow() {
        val blocks = listOf(
            text("intro", indentationLevel = 0),
            row("row"),
            text("pulled out", indentationLevel = 1),
            column("first"),
            text("fruits", indentationLevel = 2),
            column("second"),
            text("vegetables", indentationLevel = 2)
        )

        val cleaned = withValidColumnShape(blocks, now = CleanupTime)

        assertEquals(
            listOf("intro:0", "pulled out:0", "row:0", "first:1", "fruits:2", "second:1", "vegetables:2"),
            cleaned.liveIdsWithIndent()
        )
        assertEquals(CleanupTime, cleaned.blockWithId("pulled out").updatedAt)
    }

    @Test
    fun aRowWithNineColumnsKeepsEightAndTheNinthColumnsBlocksEndUpInTheEighth() {
        val columnsWithOneLineEach = (1..9).flatMap { number ->
            listOf(column("column $number"), text("line $number", indentationLevel = 2))
        }
        val blocks = listOf(row("row")) + columnsWithOneLineEach

        val cleaned = withValidColumnShape(blocks, now = CleanupTime)

        assertTrue(cleaned.blockWithId("column 9").isDeleted)
        assertEquals(8, cleaned.count { it is ColumnBlock && !it.isDeleted })
        assertEquals(
            listOf("column 8:1", "line 8:2", "line 9:2"),
            cleaned.liveIdsWithIndent().takeLast(3)
        )
        assertSame(blocks.blockWithId("line 9"), cleaned.blockWithId("line 9"))
    }

    @Test
    fun aRowInsideAColumnTurnsIntoPlainBlocksAtThatColumnsIndent() {
        val blocks = listOf(
            row("outer row"),
            column("outer left"),
            row("nested row", indentationLevel = 2),
            column("nested first", indentationLevel = 3),
            text("fruits", indentationLevel = 4),
            column("nested second", indentationLevel = 3),
            text("vegetables", indentationLevel = 4),
            column("outer right"),
            text("drinks", indentationLevel = 2)
        )

        val cleaned = withValidColumnShape(blocks, now = CleanupTime)

        assertEquals(
            listOf("outer row:0", "outer left:1", "fruits:2", "vegetables:2", "outer right:1", "drinks:2"),
            cleaned.liveIdsWithIndent()
        )
        listOf("nested row", "nested first", "nested second").forEach { id ->
            assertTrue(cleaned.blockWithId(id).isDeleted, "$id is still live")
        }
        assertEquals(blocks.size, cleaned.size)
    }

    /** A row in a Callout 2 box in a column is the one nesting allowed, so the cleanup must leave the note untouched. */
    @Test
    fun aRowInsideACalloutBoxInAColumnStaysAsItIs() {
        val blocks = listOf(
            row("outer row"),
            column("outer left"),
            box("box", indentationLevel = 2),
            row("inner row", indentationLevel = 3),
            column("inner first", indentationLevel = 4),
            text("fruits", indentationLevel = 5),
            column("inner second", indentationLevel = 4),
            text("vegetables", indentationLevel = 5),
            column("outer right"),
            text("drinks", indentationLevel = 2)
        )

        val cleaned = withValidColumnShape(blocks, now = CleanupTime)

        assertSame(blocks, cleaned)
    }

    /** Only one extra level is allowed, so a row in a box inside an inner row turns into plain blocks and keeps its text. */
    @Test
    fun aRowInsideACalloutBoxInAnInnerRowTurnsIntoPlainBlocks() {
        val blocks = listOf(
            row("outer row"),
            column("outer left"),
            box("outer box", indentationLevel = 2),
            row("inner row", indentationLevel = 3),
            column("inner first", indentationLevel = 4),
            box("inner box", indentationLevel = 5),
            row("third row", indentationLevel = 6),
            column("third first", indentationLevel = 7),
            text("fruits", indentationLevel = 8),
            column("third second", indentationLevel = 7),
            text("vegetables", indentationLevel = 8),
            column("inner second", indentationLevel = 4),
            text("notes", indentationLevel = 5),
            column("outer right"),
            text("drinks", indentationLevel = 2)
        )

        val cleaned = withValidColumnShape(blocks, now = CleanupTime)

        assertEquals(
            listOf(
                "outer row:0", "outer left:1", "outer box:2", "inner row:3", "inner first:4", "inner box:5",
                "fruits:6", "vegetables:6", "inner second:4", "notes:5", "outer right:1", "drinks:2"
            ),
            cleaned.liveIdsWithIndent()
        )
        listOf("third row", "third first", "third second").forEach { id ->
            assertTrue(cleaned.blockWithId(id).isDeleted, "$id is still live")
        }
    }
}
