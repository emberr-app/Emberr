package com.emberr.domain.sync

import com.emberr.domain.blockposition.BlockPlace
import com.emberr.domain.blockposition.isUsablePosition
import com.emberr.domain.database.withSettingTimesStamped
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.NoteContent
import com.emberr.domain.model.PropertyType
import com.emberr.domain.model.TextBlock
import com.emberr.domain.model.ToggleBlock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LanNoteContentMergeTest {

    private fun text(id: String, body: String, updatedAt: Long, indentationLevel: Int = 0) =
        TextBlock(id = id, text = body, updatedAt = updatedAt, indentationLevel = indentationLevel)

    private fun contentOf(vararg blocks: NoteBlock) = NoteContent(blocks = blocks.toList())

    private fun textAt(content: NoteContent, index: Int) = (content.blocks[index] as TextBlock).text

    private fun place(position: String, movedAt: Long = 0L, indentationLevel: Int = 0) =
        BlockPlace(position, movedAt, indentationLevel)

    private val blocksABCD = arrayOf(
        text("block-a", "a", 100L),
        text("block-b", "b", 100L),
        text("block-c", "c", 100L),
        text("block-d", "d", 100L)
    )

    private fun mergeInListedOrder(
        local: NoteContent,
        localUpdatedAt: Long,
        remote: NoteContent,
        remoteUpdatedAt: Long,
        bases: Map<String, NoteBlock> = emptyMap()
    ): NoteContent = NoteMergeHelper.mergeNoteContent(
        localContent = local,
        localPlaces = placesInListedOrder(local.blocks),
        localUpdatedAt = localUpdatedAt,
        remoteContent = remote,
        remotePlaces = placesInListedOrder(remote.blocks),
        remoteUpdatedAt = remoteUpdatedAt,
        bases = bases
    ).content

    @Test
    fun whenNeitherSideMovedABlockTheNewerSideDecidesTheBlockOrder() {
        val local = contentOf(text("block-1", "one", 100L), text("block-2", "two", 100L))
        val remote = contentOf(text("block-2", "two", 100L), text("block-1", "one", 100L))

        val merged = mergeInListedOrder(local, 100L, remote, 200L)

        assertEquals(listOf("block-2", "block-1"), merged.blocks.map { it.id })
    }

    @Test
    fun whenNeitherSideMovedABlockAnExactTieKeepsTheLocalOrder() {
        val local = contentOf(text("block-1", "one", 100L), text("block-2", "two", 100L))
        val remote = contentOf(text("block-2", "two", 100L), text("block-1", "one", 100L))

        val merged = mergeInListedOrder(local, 100L, remote, 100L)

        assertEquals(listOf("block-1", "block-2"), merged.blocks.map { it.id })
    }

    @Test
    fun theNewerEditOfEachIndividualBlockWinsRegardlessOfWhichSideWonOverall() {
        val local = contentOf(text("block-1", "edited here last", 500L))
        val remote = contentOf(text("block-1", "edited there first", 100L))

        val merged = mergeInListedOrder(local, 100L, remote, 200L)

        assertEquals("edited here last", textAt(merged, 0))
    }

    @Test
    fun aTableEditedOnBothDevicesKeepsTheChangesFromBoth() {
        val nameColumn = DatabaseColumnTarget.Property(PropertyType.NAME)
        val tagsColumn = DatabaseColumnTarget.Property(PropertyType.TAGS)
        val synced = DatabaseBlock(id = "table", databaseId = "days", title = "Days", updatedAt = 100L)
        val localTable = synced.copy(columns = listOf(nameColumn), updatedAt = 200L).withSettingTimesStamped(before = synced, now = 200L)
        val remoteTable = synced.copy(columns = listOf(tagsColumn), updatedAt = 300L).withSettingTimesStamped(before = synced, now = 300L)

        val merged = mergeInListedOrder(contentOf(localTable), 200L, contentOf(remoteTable), 300L)

        assertEquals(listOf(tagsColumn, nameColumn), (merged.blocks.single() as DatabaseBlock).columns)
    }

    @Test
    fun blocksOnlyOneSideHasKeepTheirOwnPlace() {
        val local = contentOf(
            text("block-a", "a", 100L),
            text("block-b", "b", 100L),
            text("block-c", "c", 100L),
            text("block-d", "d", 100L)
        )
        val remote = contentOf(text("block-a", "a", 100L), text("block-c", "c", 100L))

        val merged = NoteMergeHelper.mergeNoteContent(
            localContent = local,
            localPlaces = mapOf("block-a" to place("F"), "block-b" to place("V"), "block-c" to place("k"), "block-d" to place("t")),
            localUpdatedAt = 100L,
            remoteContent = remote,
            remotePlaces = mapOf("block-a" to place("F"), "block-c" to place("k")),
            remoteUpdatedAt = 200L
        ).content

        assertEquals(listOf("block-a", "block-b", "block-c", "block-d"), merged.blocks.map { it.id })
    }

    @Test
    fun aParagraphEditedOnBothDevicesSinceTheBaseKeepsBothEdits() {
        val base = text("block-1", "Buy milk and bread", 100L)
        val local = contentOf(text("block-1", "Buy oat milk and bread", 200L))
        val remote = contentOf(text("block-1", "Buy milk and bread, and eggs", 300L))

        val merged = mergeInListedOrder(local, 200L, remote, 300L, bases = mapOf("block-1" to base))

        assertEquals("Buy oat milk and bread, and eggs", textAt(merged, 0))
    }

    @Test
    fun twoDevicesMovingDifferentBlocksKeepBothMoves() {
        val merged = NoteMergeHelper.mergeNoteContent(
            localContent = contentOf(*blocksABCD),
            localPlaces = mapOf(
                "block-a" to place("x", movedAt = 300L),
                "block-b" to place("V"),
                "block-c" to place("k"),
                "block-d" to place("t")
            ),
            localUpdatedAt = 300L,
            remoteContent = contentOf(*blocksABCD),
            remotePlaces = mapOf(
                "block-a" to place("F"),
                "block-b" to place("V"),
                "block-c" to place("k"),
                "block-d" to place("8", movedAt = 200L)
            ),
            remoteUpdatedAt = 200L
        )

        assertEquals(listOf("block-d", "block-b", "block-c", "block-a"), merged.content.blocks.map { it.id })
        assertEquals(200L, merged.places.getValue("block-d").movedAt)
    }

    @Test
    fun theSameBlockMovedOnBothDevicesTakesTheLaterMove() {
        val unmovedPlaces = mapOf("block-b" to place("V"), "block-c" to place("k"), "block-d" to place("t"))

        val merged = NoteMergeHelper.mergeNoteContent(
            localContent = contentOf(*blocksABCD),
            localPlaces = unmovedPlaces + ("block-a" to place("n", movedAt = 200L)),
            localUpdatedAt = 400L,
            remoteContent = contentOf(*blocksABCD),
            remotePlaces = unmovedPlaces + ("block-a" to place("x", movedAt = 300L)),
            remoteUpdatedAt = 300L
        )

        assertEquals(listOf("block-b", "block-c", "block-d", "block-a"), merged.content.blocks.map { it.id })
        assertEquals(place("x", movedAt = 300L), merged.places.getValue("block-a"))
    }

    @Test
    fun aBlockDroppedIntoAToggleHereKeepsATypoFixedOnTheOtherDevice() {
        val toggle = ToggleBlock(id = "toggle", text = "Trip", updatedAt = 100L)

        val merged = NoteMergeHelper.mergeNoteContent(
            localContent = contentOf(toggle, text("block-1", "pasport", 100L, indentationLevel = 1)),
            localPlaces = mapOf("toggle" to place("F"), "block-1" to place("V", movedAt = 300L, indentationLevel = 1)),
            localUpdatedAt = 300L,
            remoteContent = contentOf(toggle, text("block-1", "passport", 400L)),
            remotePlaces = mapOf("toggle" to place("F"), "block-1" to place("V")),
            remoteUpdatedAt = 400L
        )

        val mergedBlock = merged.content.blocks.single { it.id == "block-1" } as TextBlock
        assertEquals("passport", mergedBlock.text)
        assertEquals(1, mergedBlock.indentationLevel)
    }

    @Test
    fun unusablePositionsFromTheOtherDeviceDoNotCrashAndStillSort() {
        val blockA = text("block-a", "a", 100L)
        val blockB = text("block-b", "b", 100L)
        val newBlock = text("block-new", "new", 200L)

        val merged = NoteMergeHelper.mergeNoteContent(
            localContent = contentOf(blockA, blockB),
            localPlaces = mapOf("block-a" to place("F"), "block-b" to place("V")),
            localUpdatedAt = 100L,
            remoteContent = contentOf(blockA, blockB, newBlock),
            remotePlaces = mapOf("block-a" to place("", movedAt = 500L), "block-b" to place("V"), "block-new" to place("V0")),
            remoteUpdatedAt = 200L
        )

        assertEquals(listOf("block-a", "block-b", "block-new"), merged.content.blocks.map { it.id })
        assertEquals(place("F"), merged.places.getValue("block-a"))
        assertTrue(merged.places.values.all { isUsablePosition(it.position) })
    }

    @Test
    fun aChangeSavedBeforeTheUpdateMergesInItsListedOrderWithNoMoveTime() {
        val blockA = text("block-a", "a", 100L)
        val blockB = text("block-b", "b", 100L)
        val blockC = text("block-c", "c", 100L)

        val merged = NoteMergeHelper.mergeNoteContent(
            localContent = contentOf(blockA, blockB, blockC),
            localPlaces = mapOf("block-a" to place("F"), "block-b" to place("V"), "block-c" to place("k")),
            localUpdatedAt = 100L,
            remoteContent = contentOf(blockC, blockA, blockB),
            remotePlaces = placesInListedOrder(listOf(blockC, blockA, blockB)),
            remoteUpdatedAt = 200L
        )

        assertEquals(listOf("block-c", "block-a", "block-b"), merged.content.blocks.map { it.id })
        assertTrue(merged.places.values.all { it.movedAt == 0L })
    }
}
