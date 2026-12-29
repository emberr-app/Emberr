// Checks that a movie's or book's status reaches its other copies in the space, and never another space.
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
import com.emberr.domain.model.MovieBlock
import com.emberr.domain.model.MovieDetails
import com.emberr.domain.model.MovieKind
import com.emberr.domain.model.NoteContent
import com.emberr.domain.model.ReadingState
import com.emberr.domain.model.ReadingStatus
import com.emberr.domain.model.WatchState
import com.emberr.domain.model.WatchStatus
import com.emberr.domain.model.readingState
import com.emberr.domain.model.titleKey
import com.emberr.domain.space.ActiveSpaceStore
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import java.lang.reflect.Proxy
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Uses the real repository on a database kept in memory. */
class NoteRepositoryLinkedWatchStateTest {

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

    private val interstellar = MovieDetails(tmdbId = 157336, kind = MovieKind.MOVIE, title = "Interstellar")

    private fun note(noteId: String) = NoteMetadataEntity(
        noteId = noteId,
        title = noteId,
        folderId = null,
        isDaily = false,
        dateString = null,
        createdAt = 1L,
        updatedAt = 1L,
        filePath = ""
    )

    private suspend fun saveNoteWithInterstellar(
        spaceId: String,
        noteId: String,
        status: WatchStatus,
        ratingHalfStars: Int?,
        changedAt: Long
    ) {
        val block = MovieBlock(
            id = "$noteId-movie",
            details = interstellar,
            watchStatus = status,
            ratingHalfStars = ratingHalfStars,
            watchStateChangedAt = changedAt,
            updatedAt = changedAt
        )
        repository.saveNoteInSpace(spaceId, note(noteId), NoteContent(blocks = listOf(block)))
    }

    private suspend fun interstellarIn(noteId: String): MovieBlock =
        repository.getNoteContent(noteId)!!.blocks.filterIsInstance<MovieBlock>().single()

    @Test
    fun aSharedStatusReachesTheSameTitleInItsSpaceButNotInAnotherSpace() = runTest {
        saveNoteWithInterstellar("space-one", "older-note", WatchStatus.NOT_WATCHED, ratingHalfStars = null, changedAt = 100L)
        saveNoteWithInterstellar("space-two", "other-space-note", WatchStatus.NOT_WATCHED, ratingHalfStars = null, changedAt = 100L)

        repository.shareWatchStateWithOtherNotes(
            spaceId = "space-one",
            titleKey = interstellar.titleKey(),
            state = WatchState(WatchStatus.WATCHED, ratingHalfStars = 9, changedAt = 200L),
            blockIdsAlreadyChanged = emptySet()
        )

        val linked = interstellarIn("older-note")
        assertEquals(WatchStatus.WATCHED, linked.watchStatus)
        assertEquals(9, linked.ratingHalfStars)
        assertEquals(200L, linked.watchStateChangedAt)
        assertEquals(WatchStatus.NOT_WATCHED, interstellarIn("other-space-note").watchStatus)
    }

    @Test
    fun savingANoteLikeSyncDoesNotRewriteOtherNotes() = runTest {
        saveNoteWithInterstellar("space-one", "older-note", WatchStatus.NOT_WATCHED, ratingHalfStars = null, changedAt = 100L)

        saveNoteWithInterstellar("space-one", "newer-note", WatchStatus.WATCHED, ratingHalfStars = 9, changedAt = 200L)

        assertEquals(WatchStatus.NOT_WATCHED, interstellarIn("older-note").watchStatus)
        assertEquals(WatchStatus.WATCHED, interstellarIn("newer-note").watchStatus)
    }

    /** A book's new status reaches an older copy in the same space, but not a copy that changed later or one in another space. */
    @Test
    fun aSharedReadingStatusReachesOlderCopiesInItsSpaceOnly() = runTest {
        saveNoteWithPiranesi("space-one", "older-note", changedAt = 100L)
        saveNoteWithPiranesi("space-one", "changed-later-note", changedAt = 300L)
        saveNoteWithPiranesi("space-two", "other-space-note", changedAt = 100L)

        repository.shareReadingStateWithOtherNotes(
            spaceId = "space-one",
            openLibraryId = "OL20893680W",
            state = ReadingState(ReadingStatus.FINISHED, ratingHalfStars = 9, changedAt = 200L),
            blockIdsAlreadyChanged = emptySet()
        )

        assertEquals(ReadingState(ReadingStatus.FINISHED, ratingHalfStars = 9, changedAt = 200L), piranesiStateIn("older-note"))
        assertEquals(ReadingStatus.READING, piranesiStateIn("changed-later-note").status)
        assertEquals(ReadingStatus.READING, piranesiStateIn("other-space-note").status)
        assertEquals(300L, repository.findNewestReadingState("space-one", "OL20893680W")?.changedAt)
    }

    /** Saves a note holding the book Piranesi with the status Reading. */
    private suspend fun saveNoteWithPiranesi(spaceId: String, noteId: String, changedAt: Long) {
        val block = BookBlock(
            id = "$noteId-book",
            details = BookDetails(openLibraryId = "OL20893680W", title = "Piranesi"),
            readingStatus = ReadingStatus.READING,
            readingStateChangedAt = changedAt,
            updatedAt = changedAt
        )
        repository.saveNoteInSpace(spaceId, note(noteId), NoteContent(blocks = listOf(block)))
    }

    /** Reads the saved status of the book in a note. */
    private suspend fun piranesiStateIn(noteId: String): ReadingState =
        repository.getNoteContent(noteId)!!.blocks.filterIsInstance<BookBlock>().single().readingState()
}
