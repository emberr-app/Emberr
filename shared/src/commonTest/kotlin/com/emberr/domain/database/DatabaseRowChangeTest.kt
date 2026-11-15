package com.emberr.domain.database

import com.emberr.domain.model.PropertyBlock
import com.emberr.domain.model.PropertyType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DatabaseRowChangeTest {

    private fun nameCell(text: String, isDeleted: Boolean = false, updatedAt: Long = 100L) = PropertyBlock(
        id = "name-row-1",
        propertyType = PropertyType.NAME,
        text = text,
        isDeleted = isDeleted,
        updatedAt = updatedAt
    )

    @Test
    fun undoingACellThatDidNotExistBeforeTombstonesIt() {
        val change = DatabaseRowChange.Cell("row-1", before = null, after = nameCell(""))

        val written = change.cellToWrite(HistoryDirection.UNDO, currentCell = nameCell(""), now = 900L)

        assertEquals(nameCell("", isDeleted = true, updatedAt = 900L), written)
    }

    @Test
    fun undoSkipsACellThatWasChangedSince() {
        val change = DatabaseRowChange.Cell("row-1", before = nameCell("Ada"), after = nameCell("Ada Lovelace"))

        assertNull(change.cellToWrite(HistoryDirection.UNDO, currentCell = nameCell("Grace Hopper"), now = 900L))
        assertNull(change.cellToWrite(HistoryDirection.UNDO, currentCell = nameCell("Ada Lovelace", isDeleted = true), now = 900L))
    }

    @Test
    fun oneTypingSessionInACellMergesIntoOneStep() {
        val firstSave = DatabaseRowChange.Cell("row-1", before = nameCell("Ada"), after = nameCell("Ada L", updatedAt = 200L))
        val secondSave = DatabaseRowChange.Cell("row-1", before = nameCell("Ada L", updatedAt = 200L), after = nameCell("Ada Lovelace", updatedAt = 300L))

        val merged = listOf<DatabaseRowChange>(firstSave).mergedWith(listOf(secondSave))

        assertEquals(
            listOf<DatabaseRowChange>(DatabaseRowChange.Cell("row-1", before = nameCell("Ada"), after = nameCell("Ada Lovelace", updatedAt = 300L))),
            merged
        )
    }

    @Test
    fun mergingKeepsChangesToDifferentThingsSeparate() {
        val nameChange = DatabaseRowChange.Cell("row-1", before = null, after = nameCell("Ada"))
        val titleChange = DatabaseRowChange.Title("row-1", before = "", after = "Dune")
        val otherRowTitle = DatabaseRowChange.Title("row-2", before = "", after = "Emma")
        val laterTitle = DatabaseRowChange.Title("row-1", before = "Dune", after = "Dune Messiah")

        val merged = listOf(nameChange, titleChange).mergedWith(listOf(otherRowTitle, laterTitle))

        assertEquals(
            listOf(nameChange, DatabaseRowChange.Title("row-1", before = "", after = "Dune Messiah"), otherRowTitle),
            merged
        )
    }
}
