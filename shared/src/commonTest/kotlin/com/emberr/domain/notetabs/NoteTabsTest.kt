// Checks the order, the limit, reopening closed tabs, the saved text and the picture age rule of the phone's tabs.
package com.emberr.domain.notetabs

import com.emberr.data.local.room.entity.NoteMetadataEntity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Covers the rules that decide which tabs are kept and which pictures still match their note. */
class NoteTabsTest {

    /** Builds a note with only the fields the tabs look at. */
    private fun note(noteId: String, spaceId: String = "home", trashedAt: Long? = null) = NoteMetadataEntity(
        noteId = noteId,
        title = noteId,
        folderId = null,
        isDaily = false,
        dateString = null,
        createdAt = 0L,
        updatedAt = 0L,
        filePath = "",
        trashedAt = trashedAt,
        spaceId = spaceId
    )

    /** Opening a note again moves its tab instead of adding a second one. */
    @Test
    fun reopenedNoteMovesToTheFront() {
        assertEquals(listOf("b", "a", "c"), listOf("a", "b", "c").withLastUsedNote("b"))
    }

    /** The note used longest ago loses its tab when there are too many. */
    @Test
    fun oldestTabIsDroppedPastTheLimit() {
        val fullTabs = List(MAX_NOTE_TABS) { index -> "note$index" }

        assertEquals(listOf("new") + fullTabs.dropLast(1), fullTabs.withLastUsedNote("new"))
    }

    /** Tabs closed together come back one by one, each in its old place. */
    @Test
    fun closedTabsComeBackInTheirOldPlaces() {
        val tabs = listOf("a", "b", "c", "d")
        val closedTabs = tabs.placesOfTabsToClose("c", NoteTabsToClose.OTHERS)

        val afterFirstReopen = listOf("c").withReopenedTab(closedTabs.first())
        assertEquals(listOf("a", "c"), afterFirstReopen)
        assertEquals(tabs, closedTabs.drop(1).fold(afterFirstReopen) { noteIds, tab -> noteIds.withReopenedTab(tab) })
    }

    /** Deleted, trashed and moved notes are left out, and the rest keep the tab order. */
    @Test
    fun onlyNotesStillInTheSpaceAreShown() {
        val notes = listOf(note("a"), note("b"), note("trashed", trashedAt = 1L), note("moved", spaceId = "work"))

        val shownNotes = showableTabNotes(listOf("b", "deleted", "trashed", "moved", "a"), notes, spaceId = "home")

        assertEquals(listOf("b", "a"), shownNotes.map { note -> note.noteId })
    }

    /** Saved tabs are read back, and damaged text gives no tabs instead of a crash. */
    @Test
    fun savedTabsAreReadBack() {
        assertEquals(listOf("a", "b"), decodeNoteTabs("""["a","b"]"""))
        assertEquals("""["a","b"]""", encodeNoteTabs(listOf("a", "b")))
        assertEquals(emptyList(), decodeNoteTabs("not json"))
    }

    /** A picture is dropped as soon as the note is saved after it, even a moment later. */
    @Test
    fun pictureIsOutdatedOnceTheNoteIsSavedAfterIt() {
        assertFalse(isPictureOutdated(noteSavedAt = 1_000L, pictureTakenAt = 1_000L))
        assertTrue(isPictureOutdated(noteSavedAt = 1_001L, pictureTakenAt = 1_000L))
    }
}
