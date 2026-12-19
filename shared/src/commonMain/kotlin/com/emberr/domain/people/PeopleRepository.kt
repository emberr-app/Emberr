// Reading and changing people: their notes, details, contact imports and trash.
package com.emberr.domain.people

import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.model.PersonDetailBlock
import com.emberr.domain.model.PersonDetailKind
import kotlinx.coroutines.flow.Flow

data class PersonWithDetails(
    val person: NoteMetadataEntity,
    val details: List<PersonDetailBlock>
)

interface PeopleRepository {
    fun observePeople(): Flow<List<NoteMetadataEntity>>
    fun observePerson(personNoteId: String): Flow<PersonWithDetails?>
    fun observePeopleWithDetails(): Flow<List<PersonWithDetails>>
    suspend fun createPerson(name: String): String
    suspend fun createPeopleFromContacts(
        contacts: List<ContactToImport>,
        savePhoto: suspend (ByteArray) -> String?,
        onContactHandled: (handledCount: Int) -> Unit
    ): ContactImportResult
    suspend fun renamePerson(personNoteId: String, newName: String)
    /** Adds a detail under detailId after the person's last detail, returning it, or null when the person is gone. */
    suspend fun addDetail(personNoteId: String, kind: PersonDetailKind, label: String?, value: String, detailId: String): PersonDetailBlock?
    suspend fun updateDetail(personNoteId: String, detail: PersonDetailBlock)
    suspend fun removeDetail(personNoteId: String, detailId: String)
    suspend fun moveToTrash(personNoteId: String)
    suspend fun deletePersonIfLeftEmpty(personNoteId: String): Boolean
}
