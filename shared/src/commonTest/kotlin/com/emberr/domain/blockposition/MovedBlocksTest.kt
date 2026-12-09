package com.emberr.domain.blockposition

import com.emberr.domain.model.TextBlock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MovedBlocksTest {

    private val savedTime = 100L
    private val now = 500L

    @Test
    fun draggingTheLastBlockToTheTopChangesOnlyThatBlock() {
        val savedBlocks = savedPlaces("A" to "F", "B" to "V", "C" to "k", "D" to "t")
        val newBlocks = listOf(TextBlock("D"), TextBlock("A"), TextBlock("B"), TextBlock("C"))

        val newPlaces = withUpdatedPositions(savedBlocks, newBlocks, now)

        assertEquals(listOf("D", "A", "B", "C"), newPlaces.keys.toList())
        assertEquals(savedBlocks.getValue("A"), newPlaces.getValue("A"))
        assertEquals(savedBlocks.getValue("B"), newPlaces.getValue("B"))
        assertEquals(savedBlocks.getValue("C"), newPlaces.getValue("C"))
        assertTrue(newPlaces.getValue("D").position < "F")
        assertEquals(now, newPlaces.getValue("D").movedAt)
    }

    @Test
    fun changingOneBlocksIndentStampsMovedAtForThatBlockOnly() {
        val savedBlocks = savedPlaces("A" to "F", "B" to "V", "C" to "k")
        val newBlocks = listOf(TextBlock("A"), TextBlock("B", indentationLevel = 1), TextBlock("C"))

        val newPlaces = withUpdatedPositions(savedBlocks, newBlocks, now)

        assertEquals(savedBlocks.getValue("A"), newPlaces.getValue("A"))
        assertEquals(BlockPlace(position = "V", movedAt = now, indentationLevel = 1), newPlaces.getValue("B"))
        assertEquals(savedBlocks.getValue("C"), newPlaces.getValue("C"))
    }

    @Test
    fun neighboursSharingAPositionGiveTheLaterOneAFreshPosition() {
        val savedBlocks = savedPlaces("A" to "V", "B" to "V", "C" to "k")
        val newBlocks = listOf(TextBlock("A"), TextBlock("B"), TextBlock("C"))

        val newPlaces = withUpdatedPositions(savedBlocks, newBlocks, now)

        assertEquals(savedBlocks.getValue("A"), newPlaces.getValue("A"))
        assertEquals(savedBlocks.getValue("C"), newPlaces.getValue("C"))
        val freshPosition = newPlaces.getValue("B").position
        assertTrue("V" < freshPosition && freshPosition < "k")
        assertEquals(now, newPlaces.getValue("B").movedAt)
    }

    @Test
    fun aBlockWhoseSavedPositionIsNotUsableCountsAsMoved() {
        val savedBlocks = savedPlaces("A" to "F", "B" to "", "C" to "k")
        val newBlocks = listOf(TextBlock("A"), TextBlock("B"), TextBlock("C"))

        val newPlaces = withUpdatedPositions(savedBlocks, newBlocks, now)

        assertEquals(savedBlocks.getValue("A"), newPlaces.getValue("A"))
        assertEquals(savedBlocks.getValue("C"), newPlaces.getValue("C"))
        val freshPosition = newPlaces.getValue("B").position
        assertTrue("F" < freshPosition && freshPosition < "k")
        assertEquals(now, newPlaces.getValue("B").movedAt)
    }

    private fun savedPlaces(vararg positionsByBlockId: Pair<String, String>): Map<String, BlockPlace> =
        positionsByBlockId.associate { (blockId, position) ->
            blockId to BlockPlace(position = position, movedAt = savedTime, indentationLevel = 0)
        }
}
