package com.emberr.domain.repository

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.room.AppDatabase
import com.emberr.data.local.room.entity.DEFAULT_SPACE_ID
import com.emberr.data.local.room.entity.NoteBlockEntity
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.database.EmberrDatabase
import com.emberr.domain.ai.LocalAiEngine
import com.emberr.domain.ai.NoteIndexer
import com.emberr.domain.ai.external.AiSettingsRepository
import com.emberr.domain.blockposition.BlockPlace
import com.emberr.domain.model.NoteBlockSerializer
import com.emberr.domain.model.NoteContent
import com.emberr.domain.model.TextBlock
import com.emberr.domain.space.ActiveSpaceStore
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import java.lang.reflect.Proxy
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class NoteRepositoryBlockPositionsTest {

    private val appDatabase = Room.inMemoryDatabaseBuilder<AppDatabase>()
        .setDriver(BundledSQLiteDriver())
        .build()
    private val aiIndexDriver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { EmberrDatabase.Schema.create(it) }
    private val blockJson = Json { ignoreUnknownKeys = true }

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

    private val groceries = NoteMetadataEntity(
        noteId = "groceries",
        title = "Groceries",
        folderId = null,
        isDaily = false,
        dateString = null,
        createdAt = 1L,
        updatedAt = 1L,
        filePath = ""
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

    private fun savedRow(block: TextBlock, position: String) = NoteBlockEntity(
        blockId = block.id,
        noteId = groceries.noteId,
        position = position,
        movedAt = 0L,
        blockDataJson = blockJson.encodeToString(NoteBlockSerializer, block),
        updatedAt = block.updatedAt,
        isDeleted = false
    )

    @Test
    fun savingAfterDraggingTheLastBlockToTheTopRewritesOnlyThatBlocksPlace() = runTest {
        val milk = TextBlock(id = "milk", text = "Milk", updatedAt = 1L)
        val eggs = TextBlock(id = "eggs", text = "Eggs", updatedAt = 1L)
        val bread = TextBlock(id = "bread", text = "Bread", updatedAt = 1L)
        val coffee = TextBlock(id = "coffee", text = "Coffee", updatedAt = 1L)
        appDatabase.noteDao().insertOrUpdateMetadata(groceries)
        appDatabase.blockDao().insertOrUpdateBlocks(
            listOf(savedRow(milk, "F"), savedRow(eggs, "V"), savedRow(bread, "k"), savedRow(coffee, "t"))
        )
        val rowsBefore = appDatabase.blockDao().getAllBlocksForNoteIncludingDeleted(groceries.noteId).associateBy { it.blockId }

        repository.saveNote(groceries, NoteContent(blocks = listOf(coffee, milk, eggs, bread)))

        val rowsAfter = appDatabase.blockDao().getAllBlocksForNoteIncludingDeleted(groceries.noteId)
        assertEquals(listOf("coffee", "milk", "eggs", "bread"), rowsAfter.map { it.blockId })
        val rowsAfterById = rowsAfter.associateBy { it.blockId }
        listOf("milk", "eggs", "bread").forEach { blockId ->
            assertEquals(rowsBefore.getValue(blockId), rowsAfterById.getValue(blockId))
        }
        val draggedRow = rowsAfterById.getValue("coffee")
        assertTrue(draggedRow.position < "F")
        assertNotEquals(0L, draggedRow.movedAt)
    }

    @Test
    fun savingANoteMergedBySyncKeepsTheMergedMoveTimes() = runTest {
        val milk = TextBlock(id = "milk", text = "Milk", updatedAt = 1L)
        val eggs = TextBlock(id = "eggs", text = "Eggs", updatedAt = 1L)
        appDatabase.noteDao().insertOrUpdateMetadata(groceries)
        appDatabase.blockDao().insertOrUpdateBlocks(listOf(savedRow(milk, "F"), savedRow(eggs, "V")))
        val mergedPlaces = mapOf("eggs" to BlockPlace("8", 500L, 0), "milk" to BlockPlace("F", 0L, 0))

        repository.saveNote(groceries, NoteContent(blocks = listOf(eggs, milk)), stampUpdatedAt = false, placesFromSync = mergedPlaces)

        val rowsAfter = appDatabase.blockDao().getAllBlocksForNoteIncludingDeleted(groceries.noteId)
        assertEquals(mergedPlaces, rowsAfter.associate { it.blockId to BlockPlace(it.position, it.movedAt, 0) })
    }

    @Test
    fun savingANoteMergedBySyncKeepsAnIndentThatChangedWithoutATextEdit() = runTest {
        val milk = TextBlock(id = "milk", text = "Milk", updatedAt = 1L)
        appDatabase.noteDao().insertOrUpdateMetadata(groceries)
        appDatabase.blockDao().insertOrUpdateBlocks(listOf(savedRow(milk, "F")))

        repository.saveNote(
            groceries,
            NoteContent(blocks = listOf(milk.copy(indentationLevel = 1))),
            stampUpdatedAt = false,
            placesFromSync = mapOf("milk" to BlockPlace("F", 0L, 1))
        )

        val rowAfter = appDatabase.blockDao().getAllBlocksForNoteIncludingDeleted(groceries.noteId).single()
        assertEquals(1, blockJson.decodeFromString(NoteBlockSerializer, rowAfter.blockDataJson).indentationLevel)
    }
}
