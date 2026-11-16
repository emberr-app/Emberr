package com.emberr.domain.repository

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.room.AppDatabase
import com.emberr.data.local.room.entity.DEFAULT_SPACE_ID
import com.emberr.database.EmberrDatabase
import com.emberr.domain.ai.LocalAiEngine
import com.emberr.domain.ai.NoteIndexer
import com.emberr.domain.ai.external.AiSettingsRepository
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.NoteContent
import com.emberr.domain.model.TextBlock
import com.emberr.domain.model.markDeleted
import com.emberr.domain.space.ActiveSpaceStore
import com.emberr.domain.util.sync.DailyDaysOpenInEditor
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import java.lang.reflect.Proxy
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class NoteRepositoryEmptyDailyNoteCleanupTest {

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
        calendarEventExceptionDao = appDatabase.calendarEventExceptionDao(),
        imageBlockDao = appDatabase.imageBlockDao(),
        documentBlockDao = appDatabase.documentBlockDao(),
        bookmarkBlockDao = appDatabase.bookmarkBlockDao(),
        categoryDao = appDatabase.categoryDao(),
        propertyTagDao = appDatabase.propertyTagDao(),
        customPropertyDao = appDatabase.customPropertyDao(),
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

    @Test
    fun aDayLeftWithOnlyEmptyLinesIsDeletedAndDatedByItsLastChangeSoNewerWritingElsewhereWins() = runTest {
        val blocksAfterTheEventWasCleared = listOf(
            CheckboxBlock(id = "busy", text = "Busy").markDeleted(),
            TextBlock(id = "first", text = ""),
            TextBlock(id = "second", text = "  ")
        )
        repository.saveDailyNote("2026-11-20", NoteContent(blocks = blocksAfterTheEventWasCleared), updatedAt = 2_000L)
        val noteId = repository.getDailyNoteMetadata("2026-11-20")!!.noteId

        assertEquals(1, repository.deleteDailyNotesLeftEmpty())

        assertNull(repository.getDailyNoteMetadata("2026-11-20"))
        val deletionRecord = appDatabase.selfHostDeletedNoteDao().getTombstoneByNoteId(noteId)
        assertEquals(2_000L, deletionRecord?.deletedAt)
        assertEquals("2026-11-20", deletionRecord?.dateString)
    }

    @Test
    fun aDayWithTextOrAnyOtherBlockLeftIsKept() = runTest {
        repository.saveDailyNote("2026-11-21", NoteContent(blocks = listOf(TextBlock(id = "text", text = "Groceries"))))
        repository.saveDailyNote("2026-11-22", NoteContent(blocks = listOf(CheckboxBlock(id = "checkbox", text = ""))))

        assertEquals(0, repository.deleteDailyNotesLeftEmpty())

        assertNotNull(repository.getDailyNoteMetadata("2026-11-21"))
        assertNotNull(repository.getDailyNoteMetadata("2026-11-22"))
    }

    @Test
    fun thePinnedListAndTheDayOpenInDailyAreNeverDeleted() = runTest {
        repository.saveDailyNote("global_pinned", NoteContent(blocks = emptyList()))
        repository.saveDailyNote("2026-11-23", NoteContent(blocks = listOf(TextBlock(id = "tail", text = ""))))
        val dailyEditor = Any()
        DailyDaysOpenInEditor.showDay(editor = dailyEditor, dateString = "2026-11-23")

        try {
            assertEquals(0, repository.deleteDailyNotesLeftEmpty())
        } finally {
            DailyDaysOpenInEditor.closeEditor(editor = dailyEditor)
        }

        assertNotNull(repository.getDailyNoteMetadata("global_pinned"))
        assertNotNull(repository.getDailyNoteMetadata("2026-11-23"))
    }
}
