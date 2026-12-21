// Watches the places notes can be moved to inside their space, or copied to in the other spaces, for a selection or one open note, and loads every space's places with the notes they can go into.
package com.emberr.domain.move

import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.data.local.room.entity.SpaceEntity
import com.emberr.domain.duplicate.canMoveIntoTableOrNote
import com.emberr.domain.repository.NoteRepository
import com.emberr.domain.space.SpaceRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

/** Builds note destinations from the saved spaces and folders, updating when either changes. */
class NoteDestinationLister(
    private val spaceRepository: SpaceRepository,
    private val noteRepository: NoteRepository
) {

    /** Watches the top level and folders of one space, the places a note can move to without leaving it. */
    fun observeDestinationsIn(spaceId: String): Flow<List<NoteDestination>> =
        combine(spaceRepository.observeSpaces(), noteRepository.observeFoldersInEverySpace()) { spaces, folders ->
            val space = spaces.firstOrNull { it.spaceId == spaceId }
            if (space == null) emptyList() else destinationsInSpace(space, folders)
        }

    /** Watches the top level and folders of every other space, in the spaces' own order, the places a note can be copied to. */
    fun observeDestinationsOutside(spaceId: String): Flow<List<NoteDestination>> =
        combine(spaceRepository.observeSpaces(), noteRepository.observeFoldersInEverySpace()) { spaces, folders ->
            spaces.filter { it.spaceId != spaceId }.flatMap { space -> destinationsInSpace(space, folders) }
        }

    /** Watches the choices of whichever note the flow holds, looking again only when its space, folder or page state changes. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeChoicesFor(note: Flow<NoteMetadataEntity?>): Flow<NoteDestinationChoices> =
        note
            .distinctUntilChanged { old, new ->
                old?.spaceId == new?.spaceId && old?.folderId == new?.folderId && old?.isSubNote == new?.isSubNote
            }
            .flatMapLatest { metadata ->
                if (metadata == null) flowOf(NO_NOTE_DESTINATION_CHOICES)
                else observeChoicesFor(metadata.spaceId, metadata.folderId, isInsideNote = metadata.isSubNote)
            }

    /** Watches where a note in spaceId and folderId can move to inside its space and be copied to in the others; a page inside a note sits in none of the folders. */
    private fun observeChoicesFor(spaceId: String, folderId: String?, isInsideNote: Boolean): Flow<NoteDestinationChoices> =
        combine(observeDestinationsIn(spaceId), observeDestinationsOutside(spaceId)) { moveDestinations, otherSpaceDestinations ->
            val currentDestination = if (isInsideNote) null else moveDestinations.firstOrNull { destination -> destination.folderId == folderId }
            NoteDestinationChoices(
                moveDestinations = moveDestinations,
                currentDestination = currentDestination,
                otherSpaceDestinations = otherSpaceDestinations
            )
        }

    /** Loads the places in the notes' own space and then in every other space, with notes added when one of the notes can become a page, and suggests recent places in the notes' own space; none when they can't be read. */
    suspend fun loadMovePlaces(noteIds: Collection<String>): NotePlaces {
        try {
            val notes = noteIds.mapNotNull { noteId -> noteRepository.getNoteById(noteId) }
            val spaceId = notes.firstOrNull()?.spaceId ?: return NO_NOTE_PLACES
            val spaces = spacesWithOwnFirst(spaceId)
            val folders = noteRepository.observeFoldersInEverySpace().first()
            val leftOutNoteIds = noteIds.toSet()
            val notesInSpaces = noteRepository.getNoteTargetsIn(spaces.map { space -> space.spaceId }).filter { target -> target.noteId !in leftOutNoteIds }
            val canBecomePages = notes.any { note -> note.canMoveIntoTableOrNote() }
            val notesToMoveInto = if (canBecomePages) notesInSpaces else emptyList()
            val destinations = spaces.flatMap { space -> destinationsInSpace(space, folders, notesToMoveInto, leftOutNoteIds) }
            val notesInOwnSpace = notesInSpaces.filter { target -> target.spaceId == spaceId }
            return NotePlaces(destinations, suggestedDestinations(destinations, notesInOwnSpace), ownSpaceId = spaceId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
            return NO_NOTE_PLACES
        }
    }

    /** Returns every space, the one with spaceId first and the others in the spaces' own order. */
    private suspend fun spacesWithOwnFirst(spaceId: String): List<SpaceEntity> {
        val allSpaces = spaceRepository.observeSpaces().first()
        val ownSpace = allSpaces.filter { space -> space.spaceId == spaceId }
        val otherSpaces = allSpaces.filter { space -> space.spaceId != spaceId }
        return ownSpace + otherSpaces
    }
}
