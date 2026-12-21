// Checks that merging two copies of a note's details takes each detail from the copy that changed it last.
package com.emberr.domain.sync

import com.emberr.data.local.room.entity.NoteMetadataEntity
import kotlin.test.Test
import kotlin.test.assertEquals

/** Merges two copies of one note that each changed a different detail. */
class NoteDetailsMergeTest {

    /** Builds note-1 with only the given details changed from the defaults. */
    private fun note(
        title: String = "Groceries",
        titleUpdatedAt: Long = 0L,
        folderId: String? = "home",
        folderUpdatedAt: Long = 0L,
        isFavorite: Boolean = false,
        favoriteUpdatedAt: Long = 0L,
        icon: String? = null,
        iconUpdatedAt: Long = 0L,
        coverImagePath: String? = null,
        coverImageUpdatedAt: Long = 0L,
        showWordCount: Boolean = false,
        wordCountUpdatedAt: Long = 0L,
        databaseId: String? = null,
        isSubNote: Boolean = false
    ) = NoteMetadataEntity(
        noteId = "note-1",
        title = title,
        folderId = folderId,
        isDaily = false,
        dateString = null,
        createdAt = 1L,
        updatedAt = 1L,
        filePath = "",
        isFavorite = isFavorite,
        icon = icon,
        titleUpdatedAt = titleUpdatedAt,
        folderUpdatedAt = folderUpdatedAt,
        iconUpdatedAt = iconUpdatedAt,
        favoriteUpdatedAt = favoriteUpdatedAt,
        coverImagePath = coverImagePath,
        coverImageUpdatedAt = coverImageUpdatedAt,
        showWordCount = showWordCount,
        wordCountUpdatedAt = wordCountUpdatedAt,
        databaseId = databaseId,
        isSubNote = isSubNote
    )

    /** A rename on one device and a move on another both survive. */
    @Test
    fun theNewerTitleAndTheNewerFolderAreTakenSeparately() {
        val renamed = note(title = "Grocery list", titleUpdatedAt = 100L)
        val moved = note(folderId = "errands", folderUpdatedAt = 105L)

        val merged = moved.withNewerDetailsFrom(renamed)

        assertEquals("Grocery list", merged.title)
        assertEquals(100L, merged.titleUpdatedAt)
        assertEquals("errands", merged.folderId)
        assertEquals(105L, merged.folderUpdatedAt)
    }

    /** An icon change and a later unfavorite both survive, even though the icon copy was a favorite. */
    @Test
    fun theNewerIconAndTheNewerFavoriteAreTakenSeparately() {
        val iconChanged = note(icon = "🛒", iconUpdatedAt = 100L)
        val unfavorited = note(isFavorite = false, favoriteUpdatedAt = 105L)
        val favoritedEarlier = iconChanged.copy(isFavorite = true, favoriteUpdatedAt = 50L)

        val merged = unfavorited.withNewerDetailsFrom(favoritedEarlier)

        assertEquals("🛒", merged.icon)
        assertEquals(false, merged.isFavorite)
    }

    /** A cover change and a word count switch both survive. */
    @Test
    fun theNewerCoverImageAndTheNewerWordCountSettingAreTakenSeparately() {
        val coverChanged = note(coverImagePath = "beach.jpg", coverImageUpdatedAt = 100L)
        val wordCountTurnedOn = note(showWordCount = true, wordCountUpdatedAt = 105L)

        val merged = wordCountTurnedOn.withNewerDetailsFrom(coverChanged)

        assertEquals("beach.jpg", merged.coverImagePath)
        assertEquals(true, merged.showWordCount)
    }

    /** A row renamed on another device after it became a page keeps the new title but stays a page. */
    @Test
    fun aRowTurnedIntoAPageStaysAPageWhenAnOlderRowCopyWasEditedLater() {
        val turnedIntoPage = note(folderId = "errands", folderUpdatedAt = 100L).copy(updatedAt = 100L)
        val rowEditedLater = note(folderId = null, databaseId = "tasks", isSubNote = true, title = "Groceries!", titleUpdatedAt = 120L)
            .copy(updatedAt = 120L)

        val merged = rowEditedLater.withNewerDetailsFrom(turnedIntoPage)

        assertEquals("errands", merged.folderId)
        assertEquals(null, merged.databaseId)
        assertEquals(false, merged.isSubNote)
        assertEquals("Groceries!", merged.title)
    }
}
