// Checks moving notes into other notes as pages: the link added at the end, taking a page back out, refusing a move into a page inside itself or into another space, and copying a reading list with its books.
package com.emberr.domain.repository

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.room.AppDatabase
import com.emberr.data.local.room.entity.DEFAULT_SPACE_ID
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.database.EmberrDatabase
import com.emberr.domain.ai.LocalAiEngine
import com.emberr.domain.ai.NoteIndexer
import com.emberr.domain.ai.external.AiSettingsRepository
import com.emberr.domain.model.BookBlock
import com.emberr.domain.model.BookDetails
import com.emberr.domain.model.LinkedNoteBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.NoteContent
import com.emberr.domain.model.ReadingListBlock
import com.emberr.domain.model.TextBlock
import com.emberr.domain.move.NoteDestination
import com.emberr.domain.move.moveNotesTo
import com.emberr.domain.space.ActiveSpaceStore
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import java.lang.reflect.Proxy
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Checks moveNoteIntoNote, moving a page back to a folder, moveNotesTo refusing another space, and copyListsIn. */
class NoteRepositoryPagesInsideNotesTest {

    private val appDatabase = Room.inMemoryDatabaseBuilder<AppDatabase>()
        .setDriver(BundledSQLiteDriver())
        .build()
    private val aiIndexDriver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { EmberrDatabase.Schema.create(it) }

    private val settings: SettingsManager = stubOf { methodName ->
        when (methodName) {
            "getActiveSpaceId" -> DEFAULT_SPACE_ID
            "getActiveSpaceIdFlow" -> flowOf(DEFAULT_SPACE_ID)
            "isAiFeaturesDisabled" -> true
            else -> error("These tests do not expect SettingsManager.$methodName to be called")
        }
    }
    private val aiSettingsThatAreNeverRead: AiSettingsRepository = stubOf { methodName ->
        error("These tests do not expect AiSettingsRepository.$methodName to be called")
    }

    private val repository = NoteRepositoryImpl(
        activeSpaceStore = ActiveSpaceStore(settings),
        noteDao = appDatabase.noteDao(),
        folderDao = appDatabase.folderDao(),
        blockDao = appDatabase.blockDao(),
        noteIndexer = NoteIndexer(lazyOf(EmberrDatabase(aiIndexDriver)), LocalAiEngine(aiSettingsThatAreNeverRead), settings),
        calendarTaskDao = appDatabase.calendarTaskDao(),
        taskOccurrenceChangeDao = appDatabase.taskOccurrenceChangeDao(),
        calendarEventRepository = calendarEventRepositoryWithoutReminders(appDatabase),
        imageBlockDao = appDatabase.imageBlockDao(),
        documentBlockDao = appDatabase.documentBlockDao(),
        bookmarkBlockDao = appDatabase.bookmarkBlockDao(),
        categoryDao = appDatabase.categoryDao(),
        selfHostDeletedNoteDao = appDatabase.selfHostDeletedNoteDao(),
        mediaReferenceDao = appDatabase.mediaReferenceDao(),
        canvasDao = appDatabase.canvasDao(),
        movieBlockDao = appDatabase.movieBlockDao()
    )

    @AfterTest
    fun closeDatabases() {
        appDatabase.close()
        aiIndexDriver.close()
    }

    private inline fun <reified T : Any> stubOf(crossinline answer: (methodName: String) -> Any?): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { stub, method, arguments ->
            when (method.name) {
                "toString" -> "stub of ${T::class.simpleName}"
                "hashCode" -> System.identityHashCode(stub)
                "equals" -> stub === arguments?.firstOrNull()
                else -> answer(method.name)
            }
        } as T

    /** Builds a plain note in folderId. */
    private fun note(noteId: String, folderId: String?) = NoteMetadataEntity(
        noteId = noteId,
        title = noteId,
        folderId = folderId,
        isDaily = false,
        dateString = null,
        createdAt = 1L,
        updatedAt = 1L,
        filePath = ""
    )

    /** Saves the note with the blocks. */
    private suspend fun save(metadata: NoteMetadataEntity, vararg blocks: NoteBlock) {
        repository.saveNote(metadata, NoteContent(blocks = blocks.toList()))
    }

    /** Lists the ids of the notes the live link blocks of noteId point at, in order. */
    private suspend fun liveLinksIn(noteId: String): List<String> =
        repository.getNoteContent(noteId)?.blocks.orEmpty()
            .filterIsInstance<LinkedNoteBlock>()
            .filter { link -> !link.isDeleted }
            .map { link -> link.linkedNoteId }

    @Test
    fun aNoteMovedIntoANoteBecomesAPageLinkedAsItsLastBlock() = runTest {
        save(note("trip", folderId = "travel"), TextBlock(id = "pack", text = "Pack", updatedAt = 1L))
        save(note("packing", folderId = "home"))

        val isMoved = repository.moveNoteIntoNote("packing", "trip")
        val page = repository.getNoteById("packing")

        assertTrue(isMoved)
        assertEquals(true, page?.isSubNote)
        assertNull(page?.folderId)
        assertEquals("packing", (repository.getNoteContent("trip")?.blocks?.last() as? LinkedNoteBlock)?.linkedNoteId)
    }

    @Test
    fun aPageMovedToAFolderLeavesTheNoteItWasInside() = runTest {
        save(note("trip", folderId = "travel"))
        save(note("packing", folderId = "home"))
        repository.moveNoteIntoNote("packing", "trip")

        repository.moveNoteToFolder("packing", "home")
        val note = repository.getNoteById("packing")

        assertEquals(false, note?.isSubNote)
        assertEquals("home", note?.folderId)
        assertEquals(emptyList(), liveLinksIn("trip"))
    }

    @Test
    fun aNoteIsNotMovedIntoAPageInsideItself() = runTest {
        save(note("trip", folderId = "travel"))
        save(note("packing", folderId = "home"))
        repository.moveNoteIntoNote("packing", "trip")

        val isMoved = repository.moveNoteIntoNote("trip", "packing")

        assertFalse(isMoved)
        assertEquals(false, repository.getNoteById("trip")?.isSubNote)
        assertEquals(emptyList(), liveLinksIn("packing"))
    }

    @Test
    fun aNoteIsNotMovedToAFolderOfAnotherSpace() = runTest {
        save(note("packing", folderId = "home"))
        val folderInAnotherSpace = NoteDestination(spaceId = "work", spaceName = "Work", folderId = "projects", folderName = "Projects")

        val isMoved = repository.moveNotesTo(listOf("packing"), folderInAnotherSpace)

        assertFalse(isMoved)
        assertEquals("home", repository.getNoteById("packing")?.folderId)
    }

    /** A copied reading list gets its own hidden note with the same books, so editing the copy leaves the original alone. */
    @Test
    fun aCopiedReadingListKeepsItsBooksInANoteOfItsOwn() = runTest {
        val piranesi = BookDetails(openLibraryId = "OL20893680W", title = "Piranesi")
        save(note("books", folderId = null).copy(isSubNote = true), BookBlock(id = "book-1", details = piranesi, updatedAt = 1L))
        val original = NoteContent(blocks = listOf(ReadingListBlock(id = "list-1", readingListNoteId = "books")))

        val copiedList = repository.copyListsIn(original).blocks.single() as ReadingListBlock
        val copiedBooks = repository.getNoteContent(copiedList.readingListNoteId)?.blocks.orEmpty()

        assertNotEquals("books", copiedList.readingListNoteId)
        assertEquals(listOf(piranesi), copiedBooks.map { (it as? BookBlock)?.details })
    }
}
