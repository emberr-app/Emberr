package com.emberr.data.local.room

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.emberr.data.local.room.entity.DEFAULT_SPACE_ID
import com.emberr.data.local.room.entity.NoteKind
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.util.search.searchGlobPattern
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class DatabaseRowQueriesTest {

    private val database = Room.inMemoryDatabaseBuilder<AppDatabase>()
        .setDriver(BundledSQLiteDriver())
        .build()
    private val noteDao = database.noteDao()

    @AfterTest
    fun closeDatabase() {
        database.close()
    }

    private fun note(
        noteId: String,
        databaseId: String? = null,
        isSubNote: Boolean = databaseId != null,
        trashedAt: Long? = null
    ) = NoteMetadataEntity(
        noteId = noteId,
        title = noteId,
        folderId = null,
        isDaily = false,
        dateString = null,
        createdAt = 1L,
        updatedAt = 1L,
        filePath = "",
        trashedAt = trashedAt,
        isSubNote = isSubNote,
        databaseId = databaseId
    )

    @Test
    fun searchFindsRowsAndSubNotesButNotEmbeddedCanvases() = runTest {
        val notes = listOf(
            note("plain-note"),
            note("linked-sub-note", isSubNote = true),
            note("row", databaseId = "books"),
            note("embedded-canvas", isSubNote = true).copy(kind = NoteKind.CANVAS),
            note("person").copy(kind = NoteKind.PERSON),
            note("trashed-row", databaseId = "books", trashedAt = 5L)
        )
        notes.forEach { noteDao.insertOrUpdateMetadata(it.copy(title = "Monday")) }
        val expectedIds = setOf("plain-note", "linked-sub-note", "row")

        val titleMatchIds = noteDao.searchNotesByTitleOrSnippet(listOf(DEFAULT_SPACE_ID), searchGlobPattern("Monday")).map { it.noteId }.toSet()
        val searchableIds = noteDao.getSearchableNotesByIds(notes.map { it.noteId }).map { it.noteId }.toSet()

        assertEquals(expectedIds, titleMatchIds)
        assertEquals(expectedIds, searchableIds)
    }
}
