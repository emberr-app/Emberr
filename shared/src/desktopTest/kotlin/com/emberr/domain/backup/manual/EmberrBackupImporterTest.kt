// Checks that restoring a backup brings back everything it holds.
package com.emberr.domain.backup.manual

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.emberr.core.security.AesGcmEncryptionManager
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.room.AppDatabase
import com.emberr.data.local.room.entity.ACCOUNT_SPACE_ID
import com.emberr.data.local.room.entity.CalendarEventChangeEntity
import com.emberr.data.local.room.entity.CalendarEventEntity
import com.emberr.data.local.room.entity.CategoryEntity
import com.emberr.data.local.room.entity.DEFAULT_SPACE_ID
import com.emberr.data.local.room.entity.NoteBlockEntity
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.data.local.room.entity.SpaceEntity
import com.emberr.database.EmberrDatabase
import com.emberr.domain.ai.LocalAiEngine
import com.emberr.domain.ai.NoteIndexer
import com.emberr.domain.ai.external.AiSettingsRepository
import com.emberr.domain.blockposition.evenlySpreadPositions
import com.emberr.domain.calendar.TaskToEventConverter
import com.emberr.domain.credentials.CredentialKeyStore
import com.emberr.domain.credentials.CredentialVault
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.CredentialKey
import com.emberr.domain.model.ImageBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.NoteBlockSerializer
import com.emberr.domain.model.TextBlock
import com.emberr.domain.reminders.EventReminderScheduler
import com.emberr.domain.reminders.ReminderRescheduler
import com.emberr.domain.reminders.ReminderScheduler
import com.emberr.domain.repository.CalendarEventRepositoryImpl
import com.emberr.domain.repository.CalendarTaskRepositoryImpl
import com.emberr.domain.repository.NoteRepositoryImpl
import com.emberr.domain.repository.calendarEventRepositoryWithoutReminders
import com.emberr.domain.repository.taskReminderSchedulerWithoutReminders
import com.emberr.domain.selfhost.crypto.Pbkdf2KeyDerivationManager
import com.emberr.domain.space.ActiveSpaceStore
import com.emberr.domain.util.media.MediaInfo
import com.emberr.domain.util.media.MediaStorageHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okio.Source
import java.io.IOException
import java.lang.reflect.Proxy
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class EmberrBackupImporterTest {

    private val sharedNoteId = "11111111-2222-4333-8444-555555555555"

    private val appDatabase = Room.inMemoryDatabaseBuilder<AppDatabase>()
        .setDriver(BundledSQLiteDriver())
        .build()
    private val aiIndexDriver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { EmberrDatabase.Schema.create(it) }

    private val settings: SettingsManager = stubOf { methodName, _ ->
        when (methodName) {
            "getActiveSpaceId" -> DEFAULT_SPACE_ID
            "getActiveSpaceIdFlow" -> flowOf(DEFAULT_SPACE_ID)
            "isAiFeaturesDisabled" -> true
            else -> error("These tests do not expect SettingsManager.$methodName to be called")
        }
    }
    private val aiSettingsThatAreNeverRead: AiSettingsRepository = stubOf { methodName, _ ->
        error("These tests do not expect AiSettingsRepository.$methodName to be called")
    }
    private val reminderScheduler: ReminderScheduler = stubOf { _, _ -> Unit }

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

    private val calendarTaskRepository = CalendarTaskRepositoryImpl(
        noteRepository = repository,
        activeSpaceStore = ActiveSpaceStore(settings),
        calendarTaskDao = appDatabase.calendarTaskDao(),
        taskOccurrenceChangeDao = appDatabase.taskOccurrenceChangeDao(),
        categoryDao = appDatabase.categoryDao(),
        taskReminderScheduler = taskReminderSchedulerWithoutReminders(appDatabase)
    )

    private val eventReminderScheduler = EventReminderScheduler(
        clockFormatProvider = { true },
        calendarEventDao = appDatabase.calendarEventDao(),
        calendarEventChangeDao = appDatabase.calendarEventChangeDao(),
        reminderScheduler = reminderScheduler
    )

    private val calendarEventRepository = CalendarEventRepositoryImpl(
        calendarEventDao = appDatabase.calendarEventDao(),
        calendarEventChangeDao = appDatabase.calendarEventChangeDao(),
        categoryDao = appDatabase.categoryDao(),
        eventReminderScheduler = eventReminderScheduler
    )

    private val mediaOnDevice = mutableSetOf<String>()
    private val deletedMediaFileNames = mutableListOf<String>()

    private val mediaStorage = object : MediaStorageHelper {
        override suspend fun copyUriToInternalStorage(uriString: String): MediaInfo? = error("Not expected")
        override suspend fun saveBytesToInternalStorage(bytes: ByteArray, extension: String, mimeType: String): MediaInfo? =
            error("Not expected")
        override suspend fun saveStreamToInternalStorage(
            openSource: () -> Source,
            extension: String,
            mimeType: String,
            onBytesCopied: (copiedBytes: Long) -> Unit
        ): MediaInfo? = error("Not expected")
        override fun getAbsoluteMediaPath(fileName: String): String = fileName
        override fun listAllMediaFileNames(): List<String> = mediaOnDevice.toList()
        override suspend fun deleteMediaFile(fileName: String) {
            mediaOnDevice -= fileName
            deletedMediaFileNames += fileName
        }
    }

    private val blockJson = Json { encodeDefaults = true }

    @AfterTest
    fun closeDatabases() {
        appDatabase.close()
        aiIndexDriver.close()
    }

    private inner class FakeBackupFile(
        override val backupData: EmberrBackupData,
        private val mediaInBackup: Set<String> = emptySet(),
        private val mediaThatFailsToCopy: String? = null
    ) : EmberrBackupFile {
        override val pickedName = "backup.emberr"
        override val credentialKeys = emptyList<CredentialKey>()
        var isClosed = false

        override suspend fun copyMediaFileIfMissing(fileName: String): BackupMediaCopyOutcome = when {
            fileName == mediaThatFailsToCopy -> throw IOException("The disk is full")
            fileName in mediaOnDevice -> BackupMediaCopyOutcome.ALREADY_ON_DEVICE
            fileName in mediaInBackup -> {
                mediaOnDevice += fileName
                BackupMediaCopyOutcome.COPIED
            }
            else -> BackupMediaCopyOutcome.NOT_IN_BACKUP
        }

        override fun close() {
            isClosed = true
        }
    }

    private fun importer(appScope: CoroutineScope) = EmberrBackupImporter(
        appDatabase = appDatabase,
        repository = repository,
        calendarTaskRepository = calendarTaskRepository,
        calendarEventRepository = calendarEventRepository,
        mediaStorageHelper = mediaStorage,
        reminderRescheduler = ReminderRescheduler(
            clockFormatProvider = { true },
            calendarTaskDao = appDatabase.calendarTaskDao(),
            taskOccurrenceChangeDao = appDatabase.taskOccurrenceChangeDao(),
            noteDao = appDatabase.noteDao(),
            reminderScheduler = reminderScheduler,
            eventReminderScheduler = eventReminderScheduler
        ),
        credentialVault = CredentialVault(
            keyStore = stubOf<CredentialKeyStore> { methodName, _ ->
                error("These tests do not expect CredentialKeyStore.$methodName to be called")
            },
            syncEncryptionManager = AesGcmEncryptionManager(),
            keyDerivationManager = Pbkdf2KeyDerivationManager()
        ),
        taskToEventConverter = TaskToEventConverter(calendarTaskRepository, calendarEventRepository, reminderScheduler),
        appScope = appScope
    )

    private val onlyThePersonalSpace = BackupContentChoice(setOf(DEFAULT_SPACE_ID), includesDailyNotes = false, includesCalendar = false)

    private fun personalSpace() = SpaceEntity(spaceId = DEFAULT_SPACE_ID, displayName = "Personal", createdAt = 1L, updatedAt = 1L)

    private fun note(noteId: String, title: String) = NoteMetadataEntity(
        noteId = noteId,
        title = title,
        folderId = null,
        isDaily = false,
        dateString = null,
        createdAt = 1L,
        updatedAt = 1L,
        filePath = ""
    )

    private fun stored(noteId: String, block: NoteBlock, position: String = "V") = NoteBlockEntity(
        blockId = block.id,
        noteId = noteId,
        position = position,
        movedAt = 0,
        blockDataJson = blockJson.encodeToString(NoteBlockSerializer, block),
        updatedAt = 1L,
        isDeleted = false
    )

    private fun backupWithImages(vararg imageFileNames: String) = EmberrBackupData(
        exportTimestamp = 1L,
        spaces = listOf(personalSpace()),
        notes = listOf(note(sharedNoteId, "Trip")),
        blocks = imageFileNames.zip(evenlySpreadPositions(imageFileNames.size)).mapIndexed { index, (fileName, position) ->
            stored(sharedNoteId, ImageBlock(id = "image-$index", localFilePath = "/media/$fileName"), position = position)
        }
    )

    private suspend fun putLocalNoteWithTheSameIdOnThisDevice() {
        appDatabase.backupDao().insertSpaces(listOf(personalSpace()))
        appDatabase.backupDao().insertNotes(listOf(note(sharedNoteId, "Local note")))
        appDatabase.backupDao().insertBlocks(listOf(stored(sharedNoteId, TextBlock(id = "local-text", text = "mine"))))
    }

    @Test
    fun importedSpacesAreAddedNextToTheExistingOnesWithoutTouchingThem() = runTest {
        putLocalNoteWithTheSameIdOnThisDevice()

        val result = importer(backgroundScope).importSpaces(
            FakeBackupFile(backupWithImages("photo.jpg"), mediaInBackup = setOf("photo.jpg")),
            onlyThePersonalSpace
        )

        val spaces = appDatabase.spaceDao().getAllSpacesOnce()
        assertEquals(listOf("Personal", "Personal (Imported)"), spaces.map { it.displayName }.sorted())
        val importedSpaceId = spaces.single { it.displayName == "Personal (Imported)" }.spaceId
        val notes = appDatabase.noteDao().getAllNotesForBackup()
        assertEquals("Local note", notes.single { it.noteId == sharedNoteId }.title)
        assertEquals(DEFAULT_SPACE_ID, notes.single { it.noteId == sharedNoteId }.spaceId)
        val importedNote = notes.single { it.title == "Trip" }
        assertEquals(importedSpaceId, importedNote.spaceId)
        assertEquals(listOf("local-text"), appDatabase.blockDao().getAllBlocksForNoteIncludingDeleted(sharedNoteId).map { it.blockId })
        assertEquals(1, appDatabase.blockDao().getAllBlocksForNoteIncludingDeleted(importedNote.noteId).size)
        assertEquals(
            listOf(importedNote.noteId),
            appDatabase.imageBlockDao().getAllImagesAcrossSpacesFlow().first().map { it.noteId }
        )
        assertEquals(EmberrImportResult(listOf("Personal (Imported)"), missingMediaCount = 0), result)
    }

    @Test
    fun onlyMediaThatIsMissingOnThisDeviceIsCopied() = runTest {
        mediaOnDevice += "already-here.jpg"

        val result = importer(backgroundScope).importSpaces(
            FakeBackupFile(backupWithImages("already-here.jpg", "new.jpg", "lost.jpg"), mediaInBackup = setOf("already-here.jpg", "new.jpg")),
            onlyThePersonalSpace
        )

        assertEquals(setOf("already-here.jpg", "new.jpg"), mediaOnDevice)
        assertEquals(1, result.missingMediaCount)
    }

    @Test
    fun whenCopyingFailsNothingIsSavedAndOnlyNewlyCopiedMediaIsRemoved() = runTest {
        mediaOnDevice += "already-here.jpg"

        assertFailsWith<IOException> {
            importer(backgroundScope).importSpaces(
                FakeBackupFile(
                    backupWithImages("already-here.jpg", "1-copied.jpg", "2-broken.jpg"),
                    mediaInBackup = setOf("1-copied.jpg", "2-broken.jpg"),
                    mediaThatFailsToCopy = "2-broken.jpg"
                ),
                onlyThePersonalSpace
            )
        }

        assertEquals(emptyList(), appDatabase.spaceDao().getAllSpacesOnce())
        assertEquals(emptyList(), appDatabase.noteDao().getAllNotesForBackup())
        assertEquals(listOf("1-copied.jpg"), deletedMediaFileNames)
        assertEquals(setOf("already-here.jpg"), mediaOnDevice)
    }

    @Test
    fun startImportReportsAFailureAndStillClosesTheBackupFile() = runTest {
        val importer = importer(backgroundScope)
        val backupFile = FakeBackupFile(backupWithImages("broken.jpg"), mediaInBackup = setOf("broken.jpg"), mediaThatFailsToCopy = "broken.jpg")

        importer.startImport(backupFile, onlyThePersonalSpace)
        val finished = importer.progress.first { it is EmberrImportProgress.Finished || it is EmberrImportProgress.Failed }

        assertEquals(EmberrImportProgress.Failed(BackupProblem.Unexpected("The disk is full")), finished)
        assertTrue(backupFile.isClosed)
    }

    private fun dailyNote(noteId: String, dateString: String) =
        note(noteId, title = dateString).copy(isDaily = true, dateString = dateString, spaceId = ACCOUNT_SPACE_ID)

    @Test
    fun importedDailyBlocksAreAddedAsNewCopiesSoAnEventDeletedHereComesBack() = runTest {
        val dateString = "2026-10-20"
        val dao = appDatabase.backupDao()
        dao.insertCategories(
            listOf(CategoryEntity(categoryId = "local-work", name = "Work", colorHex = "#111111", createdAt = 1L, spaceId = ACCOUNT_SPACE_ID))
        )
        dao.insertNotes(listOf(dailyNote("local-day", dateString)))
        dao.insertBlocks(
            listOf(
                stored("local-day", TextBlock(id = "journal", text = "edited here", updatedAt = 5L), position = "F").copy(updatedAt = 5L),
                stored("local-day", CheckboxBlock(id = "dentist", text = "Dentist", isDeleted = true, updatedAt = 9L), position = "V")
                    .copy(updatedAt = 9L, isDeleted = true)
            )
        )
        val backup = EmberrBackupData(
            exportTimestamp = 1L,
            notes = listOf(dailyNote("backup-day", dateString)),
            categories = listOf(
                CategoryEntity(categoryId = "backup-work", name = " work ", colorHex = "#222222", createdAt = 1L, spaceId = ACCOUNT_SPACE_ID)
            ),
            blocks = listOf(
                stored("backup-day", TextBlock(id = "journal", text = "older text", updatedAt = 2L), position = "F").copy(updatedAt = 2L),
                stored("backup-day", CheckboxBlock(id = "dentist", text = "Dentist", categoryId = "backup-work", updatedAt = 2L), position = "V")
                    .copy(updatedAt = 2L)
            )
        )
        val dailyNotesAndCalendar = BackupContentChoice(emptySet(), includesDailyNotes = true, includesCalendar = true)
        val importer = importer(backgroundScope)

        importer.importSpaces(FakeBackupFile(backup), dailyNotesAndCalendar)
        val liveBlocksAfterFirstImport = appDatabase.blockDao().getAllBlocksForNoteIncludingDeleted("local-day")
            .filter { !it.isDeleted }
            .map { blockJson.decodeFromString(NoteBlockSerializer, it.blockDataJson) }
        importer.importSpaces(FakeBackupFile(backup), dailyNotesAndCalendar)

        assertEquals(listOf("edited here", "older text", "Dentist"), liveBlocksAfterFirstImport.map { it.textOrNull() })
        assertTrue(liveBlocksAfterFirstImport.drop(1).none { it.id == "journal" || it.id == "dentist" })
        assertEquals("local-work", (liveBlocksAfterFirstImport.last() as CheckboxBlock).categoryId)
        assertEquals(listOf("local-day"), appDatabase.noteDao().getAllNotesForBackup().map { it.noteId })
        assertEquals(listOf("local-work"), dao.getAllCategoriesIncludingDeleted().map { it.categoryId })
        assertEquals(2, appDatabase.calendarTaskDao().getTasksOutsideTrashAndTemplatesAcrossSpaces().count { it.text == "Dentist" })
    }

    @Test
    fun importedEventsGetNewIdsKeepTheirDayChangesAndUseTheLocalCategory() = runTest {
        appDatabase.backupDao().insertCategories(
            listOf(CategoryEntity(categoryId = "local-work", name = "Work", colorHex = "#111111", createdAt = 1L, spaceId = ACCOUNT_SPACE_ID))
        )
        fun pastEvent(eventId: String, isDeleted: Boolean = false) = CalendarEventEntity(
            eventId = eventId,
            title = eventId,
            startDate = "2020-03-02",
            startTimestamp = 1_583_139_600_000L,
            categoryId = "backup-work",
            createdAt = 1L,
            updatedAt = 2L,
            isDeleted = isDeleted
        )
        val backup = EmberrBackupData(
            exportTimestamp = 1L,
            categories = listOf(
                CategoryEntity(categoryId = "backup-work", name = "work", colorHex = "#222222", createdAt = 1L, spaceId = ACCOUNT_SPACE_ID)
            ),
            calendarEvents = listOf(pastEvent("dentist"), pastEvent("cancelled-trip", isDeleted = true)),
            calendarEventChanges = listOf(
                CalendarEventChangeEntity(eventId = "dentist", occurrenceDate = "2020-03-09", overrideTitle = "Dentist, later", updatedAt = 2L)
            )
        )

        importer(backgroundScope).importSpaces(FakeBackupFile(backup), BackupContentChoice(emptySet(), includesDailyNotes = false, includesCalendar = true))

        val importedEvent = appDatabase.calendarEventDao().getAllEventsIncludingDeleted().single()
        assertEquals("dentist", importedEvent.title)
        assertTrue(importedEvent.eventId != "dentist")
        assertEquals("local-work", importedEvent.categoryId)
        val importedChange = appDatabase.calendarEventChangeDao().getAllChangesIncludingDeleted().single()
        assertEquals(importedEvent.eventId to "Dentist, later", importedChange.eventId to importedChange.overrideTitle)
    }

    @Test
    fun aCalendarFileEventAlreadyOnTheDeviceIsNotCopiedAgainOnRestore() = runTest {
        val calendarFileEvent = CalendarEventEntity(
            eventId = "ics-0123456789abcdef0123456789abcdef",
            title = "Team offsite",
            startDate = "2020-03-02",
            startTimestamp = 1_583_139_600_000L,
            createdAt = 1L,
            updatedAt = 5L
        )
        appDatabase.calendarEventDao().upsert(calendarFileEvent)
        val backup = EmberrBackupData(exportTimestamp = 1L, calendarEvents = listOf(calendarFileEvent.copy(title = "Offsite", updatedAt = 2L)))

        importer(backgroundScope).importSpaces(FakeBackupFile(backup), BackupContentChoice(emptySet(), includesDailyNotes = false, includesCalendar = true))

        assertEquals(listOf(calendarFileEvent), appDatabase.calendarEventDao().getAllEventsIncludingDeleted())
    }

    @Test
    fun aCalendarFileCheckboxFromAnOldBackupBecomesAnEventAfterRestore() = runTest {
        val backupBlockId = "ics-0123456789abcdef0123456789abcdef"
        val backup = EmberrBackupData(
            exportTimestamp = 1L,
            notes = listOf(dailyNote("backup-day", "2026-10-20")),
            blocks = listOf(
                stored("backup-day", CheckboxBlock(id = backupBlockId, text = "Team offsite", reminderTimestamp = 1_792_000_000_000L, updatedAt = 2L))
                    .copy(updatedAt = 2L)
            )
        )

        importer(backgroundScope).importSpaces(FakeBackupFile(backup), BackupContentChoice(emptySet(), includesDailyNotes = true, includesCalendar = true))

        val restoredEvent = appDatabase.calendarEventDao().getAllEvents().single()
        assertEquals("Team offsite", restoredEvent.title)
        assertTrue(restoredEvent.eventId.startsWith("ics-") && restoredEvent.eventId != backupBlockId)
        assertTrue(appDatabase.calendarTaskDao().getAllTasksAcrossSpaces().isEmpty())
    }

    private fun NoteBlock.textOrNull(): String? = (this as? TextBlock)?.text ?: (this as? CheckboxBlock)?.text

    private inline fun <reified T : Any> stubOf(
        crossinline answer: (methodName: String, arguments: Array<out Any?>) -> Any?
    ): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { stub, method, arguments ->
            when (method.name) {
                "toString" -> "stub of ${T::class.simpleName}"
                "hashCode" -> System.identityHashCode(stub)
                "equals" -> stub === arguments?.firstOrNull()
                else -> answer(method.name, arguments ?: emptyArray())
            }
        } as T
}
