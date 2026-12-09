package com.emberr.domain.selfhost.sync

import com.emberr.data.local.room.entity.NoteBlockEntity
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.TextBlock
import com.emberr.domain.selfhost.merge.NoteMergeHelper
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ServerAlreadyHasMergedNoteTest {

    private fun groceries(updatedAt: Long, selfHostSyncedAt: Long = 0L) = NoteMetadataEntity(
        noteId = "groceries",
        title = "Groceries",
        folderId = null,
        isDaily = false,
        dateString = null,
        createdAt = 100,
        updatedAt = updatedAt,
        filePath = "",
        selfHostSyncedAt = selfHostSyncedAt
    )

    private fun block(blockId: String, updatedAt: Long, position: String = "F") = NoteBlockEntity(
        blockId = blockId,
        noteId = "groceries",
        position = position,
        movedAt = 0,
        blockDataJson = "{}",
        updatedAt = updatedAt,
        isDeleted = false
    )

    @Test
    fun aNoteOnlyChangedOnTheServerIsNotUploadedBack() {
        val serverCopy = groceries(updatedAt = 2000)
        val serverBlocks = listOf(block("milk", updatedAt = 2000), block("eggs", updatedAt = 1500, position = "V"))

        val alreadyOnServer = serverAlreadyHasMergedNote(
            localMetadata = groceries(updatedAt = 1500, selfHostSyncedAt = 1500),
            remoteMetadata = serverCopy,
            mergedMetadata = serverCopy,
            mergedBlocks = serverBlocks,
            remoteUpserts = serverBlocks,
            remoteDeletions = emptyList()
        )

        assertTrue(alreadyOnServer)
    }

    @Test
    fun aNoteWithAnUnsentEditOnThisDeviceIsStillUploaded() {
        val serverCopy = groceries(updatedAt = 2000)
        val serverBlocks = listOf(block("milk", updatedAt = 2000))
        val mergedBlocks = serverBlocks + block("bread", updatedAt = 1800, position = "V")

        val alreadyOnServer = serverAlreadyHasMergedNote(
            localMetadata = groceries(updatedAt = 1800, selfHostSyncedAt = 1500),
            remoteMetadata = serverCopy,
            mergedMetadata = serverCopy,
            mergedBlocks = mergedBlocks,
            remoteUpserts = serverBlocks,
            remoteDeletions = emptyList()
        )

        assertFalse(alreadyOnServer)
    }

    private fun textBlock(blockId: String, position: String, movedAt: Long) = NoteBlockEntity(
        blockId = blockId,
        noteId = "groceries",
        position = position,
        movedAt = movedAt,
        blockDataJson = Json.encodeToString(NoteBlock.serializer(), TextBlock(id = blockId, text = blockId, updatedAt = 100)),
        updatedAt = 100,
        isDeleted = false
    )

    private fun updatedAtAfterLaptopMerges(
        laptopNote: NoteMetadataEntity,
        laptopBlocks: List<NoteBlockEntity>,
        serverNote: NoteMetadataEntity,
        serverBlocks: List<NoteBlockEntity>
    ): Long {
        val mergedBlocks = NoteMergeHelper.mergeBlocks(
            noteId = "groceries",
            localBlocks = laptopBlocks,
            remoteUpserts = serverBlocks,
            remoteDeletions = emptyList(),
            remoteIsNewer = true
        ).blocks
        val alreadyOnServer = serverAlreadyHasMergedNote(
            localMetadata = laptopNote,
            remoteMetadata = serverNote,
            mergedMetadata = serverNote,
            mergedBlocks = mergedBlocks,
            remoteUpserts = serverBlocks,
            remoteDeletions = emptyList()
        )
        return mergedNoteUpdatedAt(
            newerUpdatedAt = serverNote.updatedAt,
            serverUpdatedAt = serverNote.updatedAt,
            serverAlreadyHasMergedNote = alreadyOnServer
        )
    }

    @Test
    fun aMoveKeptFromTheLaptopGetsATimeThePhoneWillDownload() {
        val phoneUpload = groceries(updatedAt = 400)
        val phoneSelfHostSyncedAt = 400L

        val mergedUpdatedAt = updatedAtAfterLaptopMerges(
            laptopNote = groceries(updatedAt = 300, selfHostSyncedAt = 200),
            laptopBlocks = listOf(textBlock("a", position = "x", movedAt = 300), textBlock("d", position = "V", movedAt = 0)),
            serverNote = phoneUpload,
            serverBlocks = listOf(textBlock("a", position = "F", movedAt = 0), textBlock("d", position = "8", movedAt = 400))
        )

        assertTrue(mergedUpdatedAt > phoneSelfHostSyncedAt)
    }

    @Test
    fun aMergeThatEndsAsTheServerCopyKeepsTheServerTime() {
        val phoneUpload = groceries(updatedAt = 400)

        val mergedUpdatedAt = updatedAtAfterLaptopMerges(
            laptopNote = groceries(updatedAt = 200, selfHostSyncedAt = 200),
            laptopBlocks = listOf(textBlock("a", position = "F", movedAt = 0), textBlock("d", position = "V", movedAt = 0)),
            serverNote = phoneUpload,
            serverBlocks = listOf(textBlock("a", position = "F", movedAt = 0), textBlock("d", position = "8", movedAt = 400))
        )

        assertEquals(400L, mergedUpdatedAt)
    }
}
