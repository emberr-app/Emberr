package com.emberr.domain.sync

import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.blockposition.BlockPlace
import com.emberr.domain.model.NoteContent
import com.emberr.domain.model.TextBlock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class IncomingNoteMergeTest {

    private fun note(
        updatedAt: Long,
        trashedAt: Long? = null,
        title: String = "Groceries",
        titleUpdatedAt: Long = 0L,
        folderId: String? = "home",
        folderUpdatedAt: Long = 0L,
        icon: String? = null,
        iconUpdatedAt: Long = 0L,
        isFavorite: Boolean = false,
        favoriteUpdatedAt: Long = 0L,
        coverImagePath: String? = null,
        coverImageUpdatedAt: Long = 0L,
        showWordCount: Boolean = false,
        wordCountUpdatedAt: Long = 0L,
        cloudSyncedAt: Long = 0L
    ) = NoteMetadataEntity(
        noteId = "note-1",
        title = title,
        folderId = folderId,
        isDaily = false,
        dateString = null,
        createdAt = 1L,
        updatedAt = updatedAt,
        filePath = "",
        trashedAt = trashedAt,
        icon = icon,
        isFavorite = isFavorite,
        titleUpdatedAt = titleUpdatedAt,
        folderUpdatedAt = folderUpdatedAt,
        iconUpdatedAt = iconUpdatedAt,
        favoriteUpdatedAt = favoriteUpdatedAt,
        coverImagePath = coverImagePath,
        coverImageUpdatedAt = coverImageUpdatedAt,
        showWordCount = showWordCount,
        wordCountUpdatedAt = wordCountUpdatedAt,
        cloudSyncedAt = cloudSyncedAt
    )

    private fun text(id: String, body: String, updatedAt: Long) =
        TextBlock(id = id, text = body, updatedAt = updatedAt)

    private fun contentOf(vararg blocks: TextBlock) = NoteContent(blocks = blocks.toList())

    private fun textOf(content: NoteContent, blockId: String) =
        (content.blocks.single { it.id == blockId } as TextBlock).text

    private fun mergeInListedOrder(
        localMeta: NoteMetadataEntity,
        localContent: NoteContent,
        remoteMeta: NoteMetadataEntity,
        remoteContent: NoteContent,
        remoteUpdatedAt: Long
    ) = IncomingNoteMerge.merge(
        localMeta = localMeta,
        localContent = localContent,
        localPlaces = placesInListedOrder(localContent.blocks),
        remoteMeta = remoteMeta,
        remoteContent = remoteContent,
        remotePlaces = placesInListedOrder(remoteContent.blocks),
        remoteUpdatedAt = remoteUpdatedAt
    )

    @Test
    fun aNoteTrashedOnTheOtherDeviceKeepsTheNewerBlockEditedHere() {
        val merged = mergeInListedOrder(
            localMeta = note(updatedAt = 150L),
            localContent = contentOf(text("block-1", "edited here", 150L)),
            remoteMeta = note(updatedAt = 200L, trashedAt = 200L),
            remoteContent = contentOf(text("block-1", "old version", 100L)),
            remoteUpdatedAt = 200L
        )

        assertEquals("edited here", textOf(merged.content, "block-1"))
        assertTrue(merged.hasChanges)
    }

    @Test
    fun aNoteTrashedOnTheOtherDeviceKeepsItsOriginalTrashTime() {
        val merged = mergeInListedOrder(
            localMeta = note(updatedAt = 150L),
            localContent = contentOf(text("block-1", "body", 100L)),
            remoteMeta = note(updatedAt = 200L, trashedAt = 200L),
            remoteContent = contentOf(text("block-1", "body", 100L)),
            remoteUpdatedAt = 200L
        )

        assertEquals(200L, merged.metadata.trashedAt)
    }

    @Test
    fun anOlderTrashFromTheOtherDeviceDoesNotTrashANoteEditedHereLater() {
        val merged = mergeInListedOrder(
            localMeta = note(updatedAt = 300L),
            localContent = contentOf(text("block-1", "edited here", 300L)),
            remoteMeta = note(updatedAt = 200L, trashedAt = 200L),
            remoteContent = contentOf(text("block-1", "old version", 100L)),
            remoteUpdatedAt = 200L
        )

        assertNull(merged.metadata.trashedAt)
        assertEquals("edited here", textOf(merged.content, "block-1"))
    }

    @Test
    fun aNoteRestoredFromTrashOnTheOtherDeviceComesBackHereWithAllItsBlocks() {
        val merged = mergeInListedOrder(
            localMeta = note(updatedAt = 200L, trashedAt = 200L),
            localContent = contentOf(text("block-1", "shared", 100L), text("block-2", "only here", 150L)),
            remoteMeta = note(updatedAt = 300L),
            remoteContent = contentOf(text("block-1", "shared", 100L)),
            remoteUpdatedAt = 300L
        )

        assertNull(merged.metadata.trashedAt)
        assertEquals(listOf("block-1", "block-2"), merged.content.blocks.map { it.id })
    }

    @Test
    fun aRenameHereSurvivesAMoveAndTypingOnTheOtherDevice() {
        val merged = mergeInListedOrder(
            localMeta = note(updatedAt = 100L, title = "Grocery list", titleUpdatedAt = 100L),
            localContent = contentOf(text("block-1", "milk", 1L)),
            remoteMeta = note(updatedAt = 107L, folderId = "errands", folderUpdatedAt = 105L),
            remoteContent = contentOf(text("block-1", "milk", 1L), text("block-2", "eggs", 107L)),
            remoteUpdatedAt = 107L
        )

        assertEquals("Grocery list", merged.metadata.title)
        assertEquals("errands", merged.metadata.folderId)
        assertEquals("eggs", textOf(merged.content, "block-2"))
    }

    @Test
    fun aRenameOnTheOtherDeviceSurvivesTypingHere() {
        val merged = mergeInListedOrder(
            localMeta = note(updatedAt = 200L),
            localContent = contentOf(text("block-1", "typed here", 200L)),
            remoteMeta = note(updatedAt = 100L, title = "Grocery list", titleUpdatedAt = 100L),
            remoteContent = contentOf(text("block-1", "milk", 1L)),
            remoteUpdatedAt = 100L
        )

        assertEquals("Grocery list", merged.metadata.title)
        assertEquals("typed here", textOf(merged.content, "block-1"))
        assertTrue(merged.hasChanges)
    }

    @Test
    fun aNewerNoteFromTheOtherDeviceKeepsThisDevicesCloudSyncTime() {
        val merged = mergeInListedOrder(
            localMeta = note(updatedAt = 100L, cloudSyncedAt = 100L),
            localContent = contentOf(text("block-1", "milk", 1L)),
            remoteMeta = note(updatedAt = 200L, cloudSyncedAt = 999L),
            remoteContent = contentOf(text("block-1", "milk and eggs", 200L)),
            remoteUpdatedAt = 200L
        )

        assertEquals(100L, merged.metadata.cloudSyncedAt)
    }

    @Test
    fun aBlockMovedOnTheOtherDeviceCountsAsAChangeEvenWithTheSameText() {
        val content = contentOf(text("block-1", "milk", 1L), text("block-2", "eggs", 1L))

        val merged = IncomingNoteMerge.merge(
            localMeta = note(updatedAt = 100L),
            localContent = content,
            localPlaces = mapOf("block-1" to BlockPlace("F", 0L, 0), "block-2" to BlockPlace("V", 0L, 0)),
            remoteMeta = note(updatedAt = 200L),
            remoteContent = content,
            remotePlaces = mapOf("block-1" to BlockPlace("x", 200L, 0), "block-2" to BlockPlace("V", 0L, 0)),
            remoteUpdatedAt = 200L
        )

        assertTrue(merged.hasChanges)
        assertEquals(listOf("block-2", "block-1"), merged.content.blocks.map { it.id })
    }
}
