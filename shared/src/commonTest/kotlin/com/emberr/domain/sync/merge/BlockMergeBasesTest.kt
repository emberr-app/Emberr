// Checks that merge bases stay fresh enough for a paragraph edited on two devices to never repeat its text.
package com.emberr.domain.sync.merge

import com.emberr.data.local.room.dao.BlockMergeBaseDao
import com.emberr.data.local.room.entity.BlockMergeBaseEntity
import com.emberr.domain.model.NoteContent
import com.emberr.domain.model.TextBlock
import com.emberr.domain.sync.NoteMergeHelper
import com.emberr.domain.sync.placesInListedOrder
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

private const val NOTE_ID = "note-1"
private const val BLOCK_ID = "block-1"

/** Runs syncs between two in-memory devices, using the same merge and base functions as LAN sync. */
class BlockMergeBasesTest {

    /** Keeps the bases in memory instead of in the database. */
    private class InMemoryBlockMergeBaseDao : BlockMergeBaseDao {
        private val basesByBlockId = mutableMapOf<String, BlockMergeBaseEntity>()

        /** The saved bases that belong to the note. */
        override suspend fun getBasesOfNote(noteId: String) = basesByBlockId.values.filter { it.noteId == noteId }

        /** Adds the bases, replacing the ones of the same blocks. */
        override suspend fun upsertBases(bases: List<BlockMergeBaseEntity>) {
            bases.forEach { basesByBlockId[it.blockId] = it }
        }

        /** Removes the bases of the given blocks. */
        override suspend fun deleteBasesOfBlocks(noteId: String, blockIds: List<String>) {
            blockIds.forEach { basesByBlockId.remove(it) }
        }
    }

    /** A device holding one note with one paragraph. */
    private class Device(var paragraph: TextBlock) {
        val baseDao = InMemoryBlockMergeBaseDao()

        /** Merges the other device's paragraph the way an incoming LAN note is merged. */
        suspend fun receiveFrom(sender: Device) {
            val sentBases = sender.baseDao.decodedBasesByBlockId(NOTE_ID).values.toList()
            val localContent = NoteContent(blocks = listOf(paragraph))
            val sentContent = NoteContent(blocks = listOf(sender.paragraph))
            val merged = NoteMergeHelper.mergeNoteContent(
                localContent = localContent,
                localPlaces = placesInListedOrder(localContent.blocks),
                localUpdatedAt = paragraph.updatedAt,
                remoteContent = sentContent,
                remotePlaces = placesInListedOrder(sentContent.blocks),
                remoteUpdatedAt = sender.paragraph.updatedAt,
                bases = newerBasesByBlockId(baseDao.decodedBasesByBlockId(NOTE_ID), sentBases)
            ).content
            baseDao.rememberDecodedOtherSideBlocks(NOTE_ID, sentContent.blocks, merged.blocks)
            paragraph = merged.blocks.single() as TextBlock
        }
    }

    /** The test paragraph with the given text and edit time. */
    private fun paragraph(text: String, updatedAt: Long) = TextBlock(id = BLOCK_ID, text = text, updatedAt = updatedAt)

    /** Runs one LAN sync: the phone pushes and saves what it sent as its bases, then fetches. */
    private suspend fun sync(phone: Device, desktop: Device) {
        desktop.receiveFrom(phone)
        phone.baseDao.rememberDecodedBlocksBothSidesHave(NOTE_ID, listOf(phone.paragraph))
        phone.receiveFrom(desktop)
    }

    /** A typo fixed on the phone replaces the desktop's text, and later edits on both devices are both kept. */
    @Test
    fun aTypoFixedOnTheOtherDeviceDoesNotRepeatTheTextAndRealEditsOnBothAreKept() = runTest {
        val phone = Device(paragraph("Buy milk", 1))
        val desktop = Device(paragraph("Buy milk", 1))
        sync(phone, desktop)

        desktop.paragraph = paragraph("Buy milk and egs", 2)
        sync(phone, desktop)

        phone.paragraph = paragraph("Buy milk and eggs", 3)
        sync(phone, desktop)
        assertEquals("Buy milk and eggs", phone.paragraph.text)
        assertEquals("Buy milk and eggs", desktop.paragraph.text)

        phone.paragraph = paragraph("Buy oat milk and eggs", 4)
        desktop.paragraph = paragraph("Buy milk and eggs please", 5)
        sync(phone, desktop)
        assertEquals("Buy oat milk and eggs please", phone.paragraph.text)
        assertEquals("Buy oat milk and eggs please", desktop.paragraph.text)
    }

    /** An old copy that arrives late, or an old base sent by the other device, leaves the newer base in use. */
    @Test
    fun anOlderVersionNeverReplacesANewerBase() = runTest {
        val newerBase = paragraph("Buy milk and eggs", 5)
        val olderVersion = paragraph("Buy milk", 2)
        val baseDao = InMemoryBlockMergeBaseDao()
        baseDao.rememberDecodedBlocksBothSidesHave(NOTE_ID, listOf(newerBase))

        baseDao.rememberDecodedOtherSideBlocks(NOTE_ID, otherSideBlocks = listOf(olderVersion), mergedBlocks = listOf(newerBase))

        val savedBases = baseDao.decodedBasesByBlockId(NOTE_ID)
        assertEquals(newerBase, savedBases[BLOCK_ID])
        assertEquals(newerBase, newerBasesByBlockId(savedBases, sentBases = listOf(olderVersion))[BLOCK_ID])
    }
}
