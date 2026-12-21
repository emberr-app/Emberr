// Moves rows and notes into a table, and lists the tables they can go to, without letting a failed read or save crash the caller.
package com.emberr.domain.move

import com.emberr.domain.repository.NoteRepository
import com.emberr.domain.repository.PropertyRepository
import kotlinx.coroutines.CancellationException

/** Lists the tables the notes can move into, or none when they can't be read. */
suspend fun NoteRepository.tablesToMoveNotesTo(noteIds: Collection<String>): List<TableDestination> =
    try {
        getTablesToMoveInto(noteIds)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        e.printStackTrace()
        emptyList()
    }

/** Moves each note into the table and adds the tags its values need there, printing failures instead of throwing them; returns how many moved. */
suspend fun NoteRepository.moveNotesToTable(noteIds: Collection<String>, table: TableDestination, propertyRepository: PropertyRepository): Int {
    var movedCount = 0
    for (noteId in noteIds) {
        try {
            val tagPoolCopies = moveNoteToTable(noteId, table.databaseId) ?: continue
            propertyRepository.copyTagsToPools(table.spaceId, tagPoolCopies)
            movedCount++
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
    return movedCount
}
