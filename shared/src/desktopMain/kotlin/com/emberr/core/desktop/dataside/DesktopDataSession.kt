// One open set of data on desktop, from its start until its databases are closed.
package com.emberr.core.desktop.dataside

import androidx.room.useReaderConnection
import app.cash.sqldelight.db.SqlDriver
import com.emberr.core.coroutines.awaitWorkWithAnEnd
import com.emberr.core.coroutines.stopAndWait
import com.emberr.core.coroutines.stopEndlessWork
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.room.AppDatabase
import com.emberr.data.local.room.closeOnceIdle
import com.emberr.domain.ai.DisableAiFeaturesUseCase
import com.emberr.domain.ai.LocalAiEngine
import com.emberr.domain.backup.manual.EmberrBackupImporter
import com.emberr.domain.backup.manual.EmberrImportProgress
import com.emberr.domain.cloud.account.CloudAccountRepository
import com.emberr.domain.cloud.account.CloudSignInState
import com.emberr.domain.importer.MarkdownNotesImporter
import com.emberr.domain.importer.ics.IcsCalendarImporter
import com.emberr.domain.people.ContactImportProgress
import com.emberr.domain.people.ContactImporter
import com.emberr.domain.plugins.PluginSettingsRepository
import com.emberr.domain.util.export.DesktopExportThreads
import com.emberr.domain.util.voice.AudioRecorder
import com.emberr.domain.util.voice.DesktopAudioRecorder
import kotlinx.coroutines.CoroutineScope
import org.koin.core.Koin
import org.koin.core.qualifier.named

/** Gives the windows what they need from the open side, and closes that side step by step. */
class DesktopDataSession(
    val storage: DesktopSideStorage,
    private val koin: Koin,
    private val deviceServices: DesktopDeviceServices,
    appDataFolderStartsEmpty: Boolean
) {

    val settingsManager: SettingsManager by lazy { koin.get() }

    val pluginSettingsRepository: PluginSettingsRepository by lazy { koin.get() }

    val backgroundWork = DesktopSideBackgroundWork(koin, deviceServices, appDataFolderStartsEmpty)

    val isSignedInToCloud: Boolean
        get() = koin.get<CloudAccountRepository>().signInState.value is CloudSignInState.SignedIn

    /** Whether an export, an import or a recording is running that closing this side would cut off. */
    val isDoingLongWork: Boolean
        get() {
            val backupImport = koin.get<EmberrBackupImporter>().progress.value
            val isImportingBackup = backupImport is EmberrImportProgress.CopyingMedia ||
                backupImport == EmberrImportProgress.Saving ||
                backupImport == EmberrImportProgress.Stopping
            return isImportingBackup ||
                koin.get<MarkdownNotesImporter>().progress.value.isRunning ||
                koin.get<IcsCalendarImporter>().isImporting ||
                koin.get<ContactImporter>().progress.value is ContactImportProgress.Importing ||
                koin.get<DesktopAudioRecorder>().isRecording ||
                DesktopExportThreads.isExporting
        }

    /** Opens the database, which also updates an older one, and throws when that is not possible. */
    suspend fun openDatabase() {
        koin.get<AppDatabase>().useReaderConnection { }
    }

    /** Deletes this side's AI data when AI was turned off while the side was closed and is still off. */
    suspend fun cleanAiDataWhenDue() {
        val turnedOffAt = deviceServices.sharedPreferences.aiCleanupDueSince(storage.side) ?: return
        if (settingsManager.isAiFeaturesDisabled()) {
            koin.get<DisableAiFeaturesUseCase>().cleanDataOfOpenedSide(turnedOffAt)
        }
        deviceServices.sharedPreferences.forgetAiCleanup(storage.side)
    }

    /** Lets saves that were started finish, then stops everything else that runs beside the screens. */
    suspend fun finishStartedWork() {
        koin.get<AudioRecorder>().stopPlaying()
        val appScope = koin.get<CoroutineScope>(named("AppScope"))
        appScope.awaitWorkWithAnEnd()
        appScope.stopEndlessWork()
        appScope.stopAndWait()
        koin.get<LocalAiEngine>().stopForGood()
    }

    /** Closes the app database and the AI index; nothing of this side can write after that. */
    suspend fun closeDatabases() {
        koin.get<AppDatabase>().closeOnceIdle()
        koin.get<SqlDriver>().close()
    }
}
