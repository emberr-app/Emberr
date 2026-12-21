// The places the Move to picker offers: every place in every space for searching, and a few suggested ones before searching.
package com.emberr.domain.move

private const val SUGGESTED_PLACE_COUNT = 5

/** Every place notes can go, searched as the person types, the few recent ones suggested before they type, and the space the notes are in. */
data class NotePlaces(
    val destinations: List<NoteDestination>,
    val suggestions: List<NoteDestination>,
    val ownSpaceId: String?
)

/** No places, for when the notes can't be read or the screen offers none. */
val NO_NOTE_PLACES = NotePlaces(destinations = emptyList(), suggestions = emptyList(), ownSpaceId = null)

/** Suggests the most recently edited notes and the folders they sit in, newest first, up to SUGGESTED_PLACE_COUNT; notes missing from destinations only lead to their folder. */
fun suggestedDestinations(destinations: List<NoteDestination>, recentNotes: List<NoteTarget>): List<NoteDestination> {
    val noteDestinationsById = destinations.filter { it.noteId != null }.associateBy { it.noteId }
    val folderDestinationsById = destinations.filter { it.folderId != null && it.noteId == null }.associateBy { it.folderId }
    val suggestions = LinkedHashSet<NoteDestination>()
    for (note in recentNotes.sortedByDescending { it.updatedAt }) {
        val folder = folderDestinationsById[note.folderId]
        if (folder != null) suggestions += folder
        val noteDestination = noteDestinationsById[note.noteId]
        if (noteDestination != null) suggestions += noteDestination
        if (suggestions.size >= SUGGESTED_PLACE_COUNT) break
    }
    return suggestions.take(SUGGESTED_PLACE_COUNT)
}
