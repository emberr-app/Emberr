package com.emberr.domain.selfhost.merge

import com.emberr.data.local.room.entity.BlockMergeBaseEntity
import com.emberr.data.local.room.entity.NoteBlockEntity
import com.emberr.domain.blockposition.isUsablePosition
import com.emberr.domain.database.withSettingTimesStamped
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.PropertyType
import com.emberr.domain.model.TextBlock
import com.emberr.domain.selfhost.translation.BlockTombstone
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SelfHostNoteMergeHelperTest {

    private val noteId = "note-1"
    private val blockJson = Json { ignoreUnknownKeys = true }

    private fun blockEntity(
        blockId: String,
        text: String,
        updatedAt: Long,
        position: String = "V",
        noteId: String = this.noteId,
        isDeleted: Boolean = false,
        movedAt: Long = 0,
        indentationLevel: Int = 0
    ) = NoteBlockEntity(
        blockId = blockId,
        noteId = noteId,
        position = position,
        movedAt = movedAt,
        blockDataJson = blockJson.encodeToString(
            NoteBlock.serializer(),
            TextBlock(id = blockId, text = text, updatedAt = updatedAt, indentationLevel = indentationLevel)
        ),
        updatedAt = updatedAt,
        isDeleted = isDeleted
    )

    private fun decodedText(entity: NoteBlockEntity): String =
        (blockJson.decodeFromString(NoteBlock.serializer(), entity.blockDataJson) as TextBlock).text

    private fun decoded(entity: NoteBlockEntity): NoteBlock =
        blockJson.decodeFromString(NoteBlock.serializer(), entity.blockDataJson)

    private fun tableEntity(table: DatabaseBlock) = NoteBlockEntity(
        blockId = table.id,
        noteId = noteId,
        position = "V",
        movedAt = 0,
        blockDataJson = blockJson.encodeToString(NoteBlock.serializer(), table),
        updatedAt = table.updatedAt,
        isDeleted = false
    )

    @Test
    fun aTableEditedOnBothDevicesKeepsTheChangesFromBoth() {
        val nameColumn = DatabaseColumnTarget.Property(PropertyType.NAME)
        val tagsColumn = DatabaseColumnTarget.Property(PropertyType.TAGS)
        val synced = DatabaseBlock(id = "table", databaseId = "days", title = "Days", updatedAt = 100L)
        val localTable = synced.copy(columns = listOf(nameColumn), updatedAt = 200L).withSettingTimesStamped(before = synced, now = 200L)
        val remoteTable = synced.copy(columns = listOf(tagsColumn), updatedAt = 300L).withSettingTimesStamped(before = synced, now = 300L)

        val merged = NoteMergeHelper.mergeBlocks(
            noteId = noteId,
            localBlocks = listOf(tableEntity(localTable)),
            remoteUpserts = listOf(tableEntity(remoteTable)),
            remoteDeletions = emptyList(),
            remoteIsNewer = false
        ).blocks

        val mergedTable = decoded(merged.single()) as DatabaseBlock
        assertEquals(listOf(tagsColumn, nameColumn), mergedTable.columns)
        assertEquals(300L, merged.single().updatedAt)
    }

    @Test
    fun aBlockOnlyThisDeviceHasIsKept() {
        val merged = NoteMergeHelper.mergeBlocks(
            noteId = noteId,
            localBlocks = listOf(blockEntity("block-1", "mine only", 100L)),
            remoteUpserts = emptyList(),
            remoteDeletions = emptyList(),
            remoteIsNewer = false
        ).blocks

        assertEquals("mine only", decodedText(merged.single()))
    }

    @Test
    fun theNewerEditWinsWhenTheOtherDeviceEditedLast() {
        val merged = NoteMergeHelper.mergeBlocks(
            noteId = noteId,
            localBlocks = listOf(blockEntity("block-1", "mine", 100L)),
            remoteUpserts = listOf(blockEntity("block-1", "theirs", 200L)),
            remoteDeletions = emptyList(),
            remoteIsNewer = false
        ).blocks

        assertEquals("theirs", decodedText(merged.single()))
    }

    @Test
    fun theNewerEditWinsWhenThisDeviceEditedLast() {
        val merged = NoteMergeHelper.mergeBlocks(
            noteId = noteId,
            localBlocks = listOf(blockEntity("block-1", "mine", 200L)),
            remoteUpserts = listOf(blockEntity("block-1", "theirs", 100L)),
            remoteDeletions = emptyList(),
            remoteIsNewer = false
        ).blocks

        assertEquals("mine", decodedText(merged.single()))
    }

    @Test
    fun onAnExactTieTheLocalEditIsKeptSoTypingIsNeverSilentlyThrownAway() {
        val merged = NoteMergeHelper.mergeBlocks(
            noteId = noteId,
            localBlocks = listOf(blockEntity("block-1", "mine", 100L)),
            remoteUpserts = listOf(blockEntity("block-1", "theirs", 100L)),
            remoteDeletions = emptyList(),
            remoteIsNewer = false
        ).blocks

        assertEquals("mine", decodedText(merged.single()))
    }

    @Test
    fun aRemoteDeletionAtTheSameMomentAsALocalEditStillDeletes() {
        val merged = NoteMergeHelper.mergeBlocks(
            noteId = noteId,
            localBlocks = listOf(blockEntity("block-1", "mine", 100L)),
            remoteUpserts = emptyList(),
            remoteDeletions = listOf(BlockTombstone("block-1", deletedAt = 100L)),
            remoteIsNewer = false
        ).blocks

        assertTrue(merged.single().isDeleted)
    }

    @Test
    fun aRemoteDeletionOlderThanALocalEditIsIgnored() {
        val merged = NoteMergeHelper.mergeBlocks(
            noteId = noteId,
            localBlocks = listOf(blockEntity("block-1", "edited after the delete", 200L)),
            remoteUpserts = emptyList(),
            remoteDeletions = listOf(BlockTombstone("block-1", deletedAt = 100L)),
            remoteIsNewer = false
        ).blocks

        assertTrue(!merged.single().isDeleted)
        assertEquals("edited after the delete", decodedText(merged.single()))
    }

    @Test
    fun aDeletedBlockStaysReadableJsonSoLaterReadsNeverBreak() {
        val merged = NoteMergeHelper.mergeBlocks(
            noteId = noteId,
            localBlocks = listOf(blockEntity("block-1", "goodbye", 100L)),
            remoteUpserts = emptyList(),
            remoteDeletions = listOf(BlockTombstone("block-1", deletedAt = 200L)),
            remoteIsNewer = false
        ).blocks

        val tombstoned = decoded(merged.single())

        assertTrue(tombstoned.isDeleted)
        assertEquals("block-1", tombstoned.id)
    }

    @Test
    fun aDeletionOfABlockWeNeverHadIsStillRecordedAsReadableJson() {
        val merged = NoteMergeHelper.mergeBlocks(
            noteId = noteId,
            localBlocks = emptyList(),
            remoteUpserts = emptyList(),
            remoteDeletions = listOf(BlockTombstone("block-unknown", deletedAt = 200L)),
            remoteIsNewer = false
        ).blocks

        val tombstoned = decoded(merged.single())

        assertTrue(tombstoned.isDeleted)
        assertEquals("block-unknown", tombstoned.id)
        assertTrue(isUsablePosition(merged.single().position))
    }

    @Test
    fun aDeletionOfABlockWhoseStoredJsonIsCorruptStillProducesReadableJson() {
        val corruptLocalBlock = NoteBlockEntity(
            blockId = "block-1",
            noteId = noteId,
            position = "k",
            movedAt = 0,
            blockDataJson = "this is not json at all",
            updatedAt = 100L,
            isDeleted = false
        )

        val merged = NoteMergeHelper.mergeBlocks(
            noteId = noteId,
            localBlocks = listOf(corruptLocalBlock),
            remoteUpserts = emptyList(),
            remoteDeletions = listOf(BlockTombstone("block-1", deletedAt = 200L)),
            remoteIsNewer = false
        ).blocks

        val tombstoned = decoded(merged.single())

        assertTrue(tombstoned.isDeleted)
        assertEquals("block-1", tombstoned.id)
        assertEquals("k", merged.single().position)
    }

    @Test
    fun blocksBelongingToAnotherNoteAreNeverMergedIn() {
        val merged = NoteMergeHelper.mergeBlocks(
            noteId = noteId,
            localBlocks = listOf(
                blockEntity("block-mine", "mine", 100L),
                blockEntity("block-stray-local", "stray", 100L, noteId = "another-note")
            ),
            remoteUpserts = listOf(
                blockEntity("block-stray-remote", "stray", 100L, noteId = "another-note")
            ),
            remoteDeletions = emptyList(),
            remoteIsNewer = false
        ).blocks

        assertEquals(listOf("block-mine"), merged.map { it.blockId })
    }

    @Test
    fun aRemoteEditAndARemoteDeletionOfTheSameBlockEndUpDeleted() {
        val merged = NoteMergeHelper.mergeBlocks(
            noteId = noteId,
            localBlocks = listOf(blockEntity("block-1", "mine", 100L)),
            remoteUpserts = listOf(blockEntity("block-1", "theirs", 200L)),
            remoteDeletions = listOf(BlockTombstone("block-1", deletedAt = 300L)),
            remoteIsNewer = false
        ).blocks

        assertTrue(merged.single().isDeleted)
        assertEquals(300L, merged.single().updatedAt)
    }

    @Test
    fun blocksInsertedInTheMiddleOnTheOtherDeviceKeepTheirPlace() {
        val merged = NoteMergeHelper.mergeBlocks(
            noteId = noteId,
            localBlocks = listOf(
                blockEntity("block-a", "a", 100L, position = "F"),
                blockEntity("block-b", "b", 100L, position = "V"),
                blockEntity("block-c", "c", 100L, position = "k")
            ),
            remoteUpserts = listOf(
                blockEntity("block-a", "a", 100L, position = "F"),
                blockEntity("block-x", "x", 200L, position = "M"),
                blockEntity("block-y", "y", 200L, position = "Q"),
                blockEntity("block-b", "b", 100L, position = "V"),
                blockEntity("block-c", "c", 100L, position = "k")
            ),
            remoteDeletions = emptyList(),
            remoteIsNewer = true
        ).blocks

        assertEquals(listOf("block-a", "block-x", "block-y", "block-b", "block-c"), merged.map { it.blockId })
        assertEquals(listOf("F", "M", "Q", "V", "k"), merged.map { it.position })
    }

    @Test
    fun aParagraphEditedOnBothDevicesSinceTheBaseKeepsBothEdits() {
        val base = blockEntity("block-a", "Buy milk and bread", updatedAt = 100L)
        val local = blockEntity("block-a", "Buy oat milk and bread", updatedAt = 200L)
        val remote = blockEntity("block-a", "Buy milk and bread, and eggs", updatedAt = 300L)

        val mergeResult = NoteMergeHelper.mergeBlocks(
            noteId = noteId,
            localBlocks = listOf(local),
            remoteUpserts = listOf(remote),
            remoteDeletions = emptyList(),
            remoteIsNewer = true,
            bases = mapOf("block-a" to BlockMergeBaseEntity(noteId, "block-a", base.blockDataJson, base.updatedAt))
        )

        assertEquals("Buy oat milk and bread, and eggs", decodedText(mergeResult.blocks.single()))
        assertEquals(301L, mergeResult.blocks.single().updatedAt)
        assertEquals(setOf("block-a"), mergeResult.textMergedBlockIds)
    }

    private fun blocksABCD(movedBlock: NoteBlockEntity) = listOf(
        blockEntity("block-a", "a", 100L, position = "F"),
        blockEntity("block-b", "b", 100L, position = "V"),
        blockEntity("block-c", "c", 100L, position = "k"),
        blockEntity("block-d", "d", 100L, position = "t")
    ).map { block -> if (block.blockId == movedBlock.blockId) movedBlock else block }

    @Test
    fun twoDevicesMovingDifferentBlocksKeepBothMoves() {
        val merged = NoteMergeHelper.mergeBlocks(
            noteId = noteId,
            localBlocks = blocksABCD(movedBlock = blockEntity("block-a", "a", 100L, position = "x", movedAt = 300L)),
            remoteUpserts = blocksABCD(movedBlock = blockEntity("block-d", "d", 100L, position = "8", movedAt = 200L)),
            remoteDeletions = emptyList(),
            remoteIsNewer = false
        ).blocks

        assertEquals(listOf("block-d", "block-b", "block-c", "block-a"), merged.map { it.blockId })
        assertEquals(200L, merged.first().movedAt)
    }

    @Test
    fun theSameBlockMovedOnBothDevicesTakesTheLaterMove() {
        val merged = NoteMergeHelper.mergeBlocks(
            noteId = noteId,
            localBlocks = blocksABCD(movedBlock = blockEntity("block-a", "a", 100L, position = "n", movedAt = 200L)),
            remoteUpserts = blocksABCD(movedBlock = blockEntity("block-a", "a", 100L, position = "x", movedAt = 300L)),
            remoteDeletions = emptyList(),
            remoteIsNewer = false
        ).blocks

        assertEquals(listOf("block-b", "block-c", "block-d", "block-a"), merged.map { it.blockId })
        assertEquals(300L, merged.last().movedAt)
    }

    @Test
    fun aBlockDroppedIntoAToggleHereKeepsATypoFixedOnTheOtherDevice() {
        val merged = NoteMergeHelper.mergeBlocks(
            noteId = noteId,
            localBlocks = listOf(blockEntity("block-1", "pasport", 100L, movedAt = 300L, indentationLevel = 1)),
            remoteUpserts = listOf(blockEntity("block-1", "passport", 400L)),
            remoteDeletions = emptyList(),
            remoteIsNewer = true
        ).blocks

        val mergedBlock = decoded(merged.single()) as TextBlock
        assertEquals("passport", mergedBlock.text)
        assertEquals(1, mergedBlock.indentationLevel)
        assertEquals(300L, merged.single().movedAt)
    }

    @Test
    fun withEqualMoveTimesTheNewerNotesPlaceWins() {
        val merged = NoteMergeHelper.mergeBlocks(
            noteId = noteId,
            localBlocks = listOf(blockEntity("block-1", "milk", 100L, position = "F")),
            remoteUpserts = listOf(blockEntity("block-1", "milk", 100L, position = "x")),
            remoteDeletions = emptyList(),
            remoteIsNewer = true
        ).blocks

        assertEquals("x", merged.single().position)
    }

    @Test
    fun unusablePositionsFromTheOtherDeviceDoNotCrashAndStillSort() {
        val merged = NoteMergeHelper.mergeBlocks(
            noteId = noteId,
            localBlocks = listOf(
                blockEntity("block-a", "a", 100L, position = "F"),
                blockEntity("block-b", "b", 100L, position = "V")
            ),
            remoteUpserts = listOf(
                blockEntity("block-a", "a", 100L, position = "", movedAt = 500L),
                blockEntity("block-b", "b", 100L, position = "V"),
                blockEntity("block-new", "new", 200L, position = "V0")
            ),
            remoteDeletions = emptyList(),
            remoteIsNewer = true
        ).blocks

        assertEquals(listOf("block-a", "block-b", "block-new"), merged.map { it.blockId })
        assertEquals("F", merged.first().position)
        assertTrue(merged.all { isUsablePosition(it.position) })
    }
}
