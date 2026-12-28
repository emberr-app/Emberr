// Checks the state the backup import screen shows.
package com.emberr.presentation.settings.data.importer

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.emberr.core.security.AesGcmEncryptionManager
import com.emberr.data.local.room.AppDatabase
import com.emberr.data.local.room.entity.SpaceEntity
import com.emberr.domain.backup.manual.BackupMediaCopyOutcome
import com.emberr.domain.backup.manual.EmberrBackupData
import com.emberr.domain.backup.manual.EmberrBackupFile
import com.emberr.domain.backup.manual.EmberrBackupFileReader
import com.emberr.domain.backup.manual.EmberrBackupImporter
import com.emberr.domain.calendar.TaskToEventConverter
import com.emberr.domain.credentials.CredentialKeyStore
import com.emberr.domain.credentials.CredentialVault
import com.emberr.domain.model.CredentialKey
import com.emberr.domain.reminders.EventReminderScheduler
import com.emberr.domain.reminders.ReminderRescheduler
import com.emberr.domain.reminders.ReminderScheduler
import com.emberr.domain.repository.CalendarEventRepository
import com.emberr.domain.repository.CalendarTaskRepository
import com.emberr.domain.repository.NoteRepository
import com.emberr.domain.selfhost.crypto.Pbkdf2KeyDerivationManager
import com.emberr.domain.util.media.MediaStorageHelper
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import java.io.IOException
import java.lang.reflect.Proxy
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class EmberrImportViewModelTest {

    private val appDatabase = Room.inMemoryDatabaseBuilder<AppDatabase>()
        .setDriver(BundledSQLiteDriver())
        .build()
    private val backupFileReader = ControlledBackupFileReader()

    @BeforeTest
    fun useTestMainDispatcher() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun restoreMainDispatcherAndCloseDatabase() {
        Dispatchers.resetMain()
        appDatabase.close()
    }

    private class ControlledBackupFileReader : EmberrBackupFileReader {
        val pendingReads = mutableListOf<CompletableDeferred<EmberrBackupFile>>()

        override suspend fun readBackupFile(location: String): EmberrBackupFile {
            val read = CompletableDeferred<EmberrBackupFile>()
            pendingReads += read
            return read.await()
        }
    }

    private class FakeBackupFile(spaces: List<SpaceEntity>) : EmberrBackupFile {
        override val pickedName = "backup.emberr"
        override val backupData = EmberrBackupData(exportTimestamp = 1L, spaces = spaces)
        override val credentialKeys = emptyList<CredentialKey>()
        var isClosed = false

        override suspend fun copyMediaFileIfMissing(fileName: String) = BackupMediaCopyOutcome.NOT_IN_BACKUP

        override fun close() {
            isClosed = true
        }
    }

    private fun space(spaceId: String, isDeleted: Boolean = false) =
        SpaceEntity(spaceId = spaceId, displayName = spaceId, createdAt = 1L, isDeleted = isDeleted)

    private fun viewModel() = EmberrImportViewModel(
        backupFileReader = backupFileReader,
        emberrBackupImporter = EmberrBackupImporter(
            appDatabase = appDatabase,
            repository = stubOf<NoteRepository>(),
            calendarTaskRepository = stubOf<CalendarTaskRepository>(),
            calendarEventRepository = stubOf<CalendarEventRepository>(),
            mediaStorageHelper = stubOf<MediaStorageHelper>(),
            reminderRescheduler = ReminderRescheduler(
                clockFormatProvider = { true },
                calendarTaskDao = appDatabase.calendarTaskDao(),
                taskOccurrenceChangeDao = appDatabase.taskOccurrenceChangeDao(),
                noteDao = appDatabase.noteDao(),
                reminderScheduler = stubOf<ReminderScheduler>(),
                eventReminderScheduler = EventReminderScheduler(
                    clockFormatProvider = { true },
                    calendarEventDao = appDatabase.calendarEventDao(),
                    calendarEventChangeDao = appDatabase.calendarEventChangeDao(),
                    reminderScheduler = stubOf<ReminderScheduler>()
                )
            ),
            credentialVault = CredentialVault(
                keyStore = stubOf<CredentialKeyStore>(),
                syncEncryptionManager = AesGcmEncryptionManager(),
                keyDerivationManager = Pbkdf2KeyDerivationManager()
            ),
            taskToEventConverter = TaskToEventConverter(
                calendarTaskRepository = stubOf<CalendarTaskRepository>(),
                calendarEventRepository = stubOf<CalendarEventRepository>(),
                reminderScheduler = stubOf<ReminderScheduler>()
            ),
            appScope = CoroutineScope(Job())
        )
    )

    @Test
    fun aReadBackupShowsOnlyItsLiveSpaces() {
        val viewModel = viewModel()

        viewModel.readBackupFile("backup.emberr")
        backupFileReader.pendingReads[0].complete(FakeBackupFile(listOf(space("Work"), space("Old", isDeleted = true))))

        val state = assertIs<PickedBackupState.Ready>(viewModel.pickedBackupState.value)
        assertEquals(listOf("Work"), state.spaces.map { it.displayName })
    }

    @Test
    fun anOlderReadThatFinishesLateIsClosedAndIgnored() {
        val viewModel = viewModel()
        val olderBackup = FakeBackupFile(listOf(space("Older")))

        viewModel.readBackupFile("first.emberr")
        viewModel.readBackupFile("second.emberr")
        backupFileReader.pendingReads[1].complete(FakeBackupFile(listOf(space("Newer"))))
        backupFileReader.pendingReads[0].complete(olderBackup)

        val state = assertIs<PickedBackupState.Ready>(viewModel.pickedBackupState.value)
        assertEquals(listOf("Newer"), state.spaces.map { it.displayName })
        assertTrue(olderBackup.isClosed)
    }

    @Test
    fun closingTheSheetClosesThePickedBackup() {
        val viewModel = viewModel()
        val backupFile = FakeBackupFile(listOf(space("Work")))
        viewModel.readBackupFile("backup.emberr")
        backupFileReader.pendingReads[0].complete(backupFile)

        viewModel.closeEmberrImport()

        assertTrue(backupFile.isClosed)
        assertEquals(PickedBackupState.NothingPicked, viewModel.pickedBackupState.value)
    }

    @Test
    fun aReadFailureOnAnotherAttemptDoesNotHideANewerReadThatIsStillGoing() {
        val viewModel = viewModel()

        viewModel.readBackupFile("first.emberr")
        viewModel.readBackupFile("second.emberr")
        backupFileReader.pendingReads[0].completeExceptionally(IOException("provider failed"))

        assertEquals(PickedBackupState.Reading, viewModel.pickedBackupState.value)
    }

    private inline fun <reified T : Any> stubOf(): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { stub, method, arguments ->
            when (method.name) {
                "toString" -> "stub of ${T::class.simpleName}"
                "hashCode" -> System.identityHashCode(stub)
                "equals" -> stub === arguments?.firstOrNull()
                else -> error("These tests do not expect ${T::class.simpleName}.${method.name} to be called")
            }
        } as T
}
