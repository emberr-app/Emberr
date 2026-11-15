package com.emberr.domain.sync.merge

import com.emberr.domain.model.TableBlock
import com.emberr.domain.model.TableCellStyle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TableBlockMergeTest {

    private val redStyle = TableCellStyle(backgroundColorHex = "#FF0000")

    private fun table(
        rows: List<List<String>>,
        updatedAt: Long,
        rowIds: List<String> = emptyList(),
        columnIds: List<String> = emptyList(),
        cellStyles: Map<String, TableCellStyle> = emptyMap()
    ) = TableBlock(
        id = "table",
        rows = rows,
        rowIds = rowIds,
        columnIds = columnIds,
        cellStyles = cellStyles,
        updatedAt = updatedAt
    )

    private fun merged(base: TableBlock, local: TableBlock, remote: TableBlock) =
        BlockTextMerge.mergeTextBlock(base, local, remote) as TableBlock?

    private fun rowsAfterSync(base: TableBlock, local: TableBlock, remote: TableBlock): List<List<String>> =
        (merged(base, local, remote) ?: if (remote.updatedAt > local.updatedAt) remote else local).rows

    @Test
    fun differentCellsEditedOnTwoDevicesBothSurvive() {
        val result = merged(
            base = table(listOf(listOf("a", "b"), listOf("c", "d")), 1),
            local = table(listOf(listOf("a1", "b"), listOf("c", "d")), 2),
            remote = table(listOf(listOf("a", "b"), listOf("c", "d2")), 3)
        )!!

        assertEquals(listOf(listOf("a1", "b"), listOf("c", "d2")), result.rows)
        assertEquals(4, result.updatedAt)
    }

    @Test
    fun sameCellEditedAtStartAndEndKeepsBothEdits() {
        val result = merged(
            base = table(listOf(listOf("Buy milk and bread")), 1),
            local = table(listOf(listOf("Buy oat milk and bread")), 2),
            remote = table(listOf(listOf("Buy milk and bread, and eggs")), 3)
        )!!

        assertEquals(listOf(listOf("Buy oat milk and bread, and eggs")), result.rows)
    }

    @Test
    fun rowAddedOnOneDeviceKeepsCellEditedOnTheOther() {
        val columnIds = listOf("c0", "c1")
        val result = merged(
            base = table(listOf(listOf("a", "b")), 1, listOf("r0"), columnIds),
            local = table(listOf(listOf("a", "b"), listOf("", "")), 2, listOf("r0", "r1"), columnIds),
            remote = table(listOf(listOf("a!", "b")), 3, listOf("r0"), columnIds)
        )!!

        assertEquals(listOf(listOf("a!", "b"), listOf("", "")), result.rows)
        assertEquals(listOf("r0", "r1"), result.rowIds)
    }

    @Test
    fun rowMovedOnOneDeviceKeepsTheEditMadeInItOnTheOther() {
        val columnIds = listOf("c0", "c1")
        val base = table(listOf(listOf("a", "b"), listOf("c", "d")), 1, listOf("r0", "r1"), columnIds)
        val local = table(listOf(listOf("c", "d"), listOf("a", "b")), 2, listOf("r1", "r0"), columnIds)
        val remote = table(listOf(listOf("a", "b"), listOf("c!", "d")), 3, listOf("r0", "r1"), columnIds)

        val result = merged(base, local, remote)!!

        assertEquals(listOf(listOf("c!", "d"), listOf("a", "b")), result.rows)
        assertEquals(listOf("r1", "r0"), result.rowIds)
        assertEquals(result, merged(base, remote, local))
    }

    @Test
    fun deletedRowIsKeptWhenEditedOnTheOtherDeviceAndDroppedWhenUntouched() {
        val columnIds = listOf("c0")
        val base = table(listOf(listOf("a"), listOf("b")), 1, listOf("r0", "r1"), columnIds)
        val deletedLocally = table(listOf(listOf("a")), 2, listOf("r0"), columnIds)

        val editedDeletedRow = table(listOf(listOf("a"), listOf("b!")), 3, listOf("r0", "r1"), columnIds)
        assertEquals(listOf(listOf("a"), listOf("b!")), rowsAfterSync(base, deletedLocally, editedDeletedRow))

        val editedOtherRow = table(listOf(listOf("a!"), listOf("b")), 3, listOf("r0", "r1"), columnIds)
        assertEquals(listOf(listOf("a!")), rowsAfterSync(base, deletedLocally, editedOtherRow))
    }

    @Test
    fun colorOnOneDeviceAndTextOnAnotherCellBothSurvive() {
        val result = merged(
            base = table(listOf(listOf("a", "b"), listOf("c", "d")), 1),
            local = table(listOf(listOf("a", "b"), listOf("c", "d")), 2, cellStyles = mapOf("0:0" to redStyle)),
            remote = table(listOf(listOf("a", "b"), listOf("c", "d2")), 3)
        )!!

        assertEquals(mapOf("0:0" to redStyle), result.cellStyles)
        assertEquals(listOf(listOf("a", "b"), listOf("c", "d2")), result.rows)
    }

    @Test
    fun tableWithoutIdsThatChangedShapeIsLeftToNewerWins() {
        val base = table(listOf(listOf("a"), listOf("b")), 1)
        val local = table(listOf(listOf("a"), listOf("b"), listOf("c")), 2)
        val remote = table(listOf(listOf("a!"), listOf("b")), 3)

        assertNull(merged(base, local, remote))
    }
}
