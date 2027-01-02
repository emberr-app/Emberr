// Koin setup for the Android app: databases, platform services and Android-only classes.
package com.emberr.di

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import android.text.format.DateFormat
import app.cash.sqldelight.db.SqlDriver
import com.emberr.core.security.AesGcmEncryptionManager
import com.emberr.core.security.AndroidSecretCipher
import com.emberr.core.security.EncryptionManager
import com.emberr.core.security.SqlCipherRuntime
import com.emberr.core.security.TinkSecretStore
import com.emberr.core.security.SyncEncryptionManager
import com.emberr.data.local.prefs.AndroidSettingsManager
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.domain.template.TemplatePlaceholderValuesProvider
import com.emberr.domain.template.templatePlaceholderValuesNow
import com.emberr.domain.util.time.timeFormatPreferenceNamed
import com.emberr.data.local.room.AppDatabase
import com.emberr.domain.dataside.DataSide
import com.emberr.domain.dataside.SyncMethodRule
import com.emberr.domain.dataside.SyncMethodRuleForSharedData
import com.emberr.data.local.room.dao.BlockDao
import com.emberr.data.local.room.dao.BookmarkBlockDao
import com.emberr.data.local.room.dao.MovieBlockDao
import com.emberr.data.local.room.dao.CalendarTaskDao
import com.emberr.data.local.room.dao.CategoryDao
import com.emberr.data.local.room.dao.DocumentBlockDao
import com.emberr.data.local.room.dao.FolderDao
import com.emberr.data.local.room.dao.ImageBlockDao
import com.emberr.data.local.room.dao.NoteDao
import com.emberr.data.local.room.dao.SelfHostDeletedNoteDao
import com.emberr.domain.applock.AppLockManager
import com.emberr.domain.sync.SyncRepositoryImpl
import com.emberr.domain.backup.automatic.AndroidBackupRescheduler
import com.emberr.domain.backup.automatic.BackupNotifier
import com.emberr.domain.backup.automatic.BackupScheduler
import com.emberr.domain.backup.automatic.BackupWorker
import com.emberr.domain.backup.automatic.BackupRescheduler
import com.emberr.domain.backup.manual.AndroidManualBackupExporter
import com.emberr.database.DatabaseDriverFactory
import com.emberr.domain.ai.RagRepository
import com.emberr.domain.selfhost.crypto.KeyDerivationManager
import com.emberr.domain.selfhost.crypto.Pbkdf2KeyDerivationManager
import com.emberr.domain.selfhost.crypto.SecureSyncKeyStorage
import com.emberr.domain.cloud.account.AndroidCloudAccountStorage
import com.emberr.domain.cloud.account.CloudAccountStorage
import com.emberr.domain.cloud.sync.CloudMediaWorker
import com.emberr.domain.cloud.sync.CloudSyncScheduler
import com.emberr.domain.cloud.sync.CloudSyncWorker
import com.emberr.domain.selfhost.sync.AndroidMeteredNetworkChecker
import com.emberr.domain.selfhost.sync.MeteredNetworkChecker
import com.emberr.domain.selfhost.sync.SelfHostSyncScheduler
import com.emberr.domain.selfhost.sync.SelfHostSyncWorker
import com.emberr.domain.sync.SyncRepository
import com.emberr.domain.update.AndroidUpdateChecker
import com.emberr.domain.util.system.appVersionName
import com.emberr.domain.util.voice.AndroidAudioRecorder
import com.emberr.domain.util.media.AndroidImageDownloader
import com.emberr.domain.importer.AndroidImportFileReader
import com.emberr.domain.importer.AndroidImportFolderReader
import com.emberr.domain.importer.ImportFileReader
import com.emberr.domain.importer.ics.AndroidCalendarFileReader
import com.emberr.domain.importer.ics.CalendarFileReader
import com.emberr.domain.importer.ImportFolderReader
import com.emberr.domain.util.media.AndroidMediaStorageHelper
import com.emberr.domain.util.voice.AudioRecorder
import com.emberr.domain.util.media.ImageDownloader
import com.emberr.domain.util.media.MediaStorageHelper
import com.emberr.domain.util.voice.NativeVoiceRecognizer
import com.emberr.domain.util.voice.VoiceRecognizer
import com.emberr.presentation.ai.RagViewModel
import com.emberr.domain.pinnednotes.AndroidPinnedNoteNotifications
import com.emberr.domain.pinnednotes.PinnedNoteNotifications
import com.emberr.domain.reminders.AndroidReminderScheduler
import com.emberr.domain.reminders.ReminderScheduler
import com.emberr.presentation.sync.SyncViewModel
import com.emberr.domain.sync.discovery.AndroidDiscoveryManager
import com.emberr.domain.sync.discovery.SyncDiscoveryManager
import com.emberr.domain.util.time.ClockFormatProvider
import com.emberr.database.EmberrDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.workmanager.dsl.worker
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import kotlin.time.Duration.Companion.milliseconds

val androidModule = module {

    // The set of data that is open
    single { DataSide.ON_THIS_DEVICE }
    single<SyncMethodRule> { SyncMethodRuleForSharedData(selfHostConnectionState = get(), syncPairingState = get()) }

    // Platform implementations
    single<MediaStorageHelper> { AndroidMediaStorageHelper(androidContext()) }
    single<ImageDownloader> { AndroidImageDownloader(androidContext()) }
    single<VoiceRecognizer> { NativeVoiceRecognizer(androidContext()) }
    single<ReminderScheduler> { AndroidReminderScheduler(androidContext()) }
    single<AudioRecorder> { AndroidAudioRecorder(androidContext()) }
    single<ImportFileReader> { AndroidImportFileReader(androidContext()) }
    single<CalendarFileReader> { AndroidCalendarFileReader(androidContext()) }
    single<ClockFormatProvider> {
        val context = androidContext()
        val settingsManager = get<SettingsManager>()
        ClockFormatProvider {
            timeFormatPreferenceNamed(settingsManager.getTimeFormatPreference())
                .usesTwentyFourHourClock(DateFormat.is24HourFormat(context))
        }
    }
    single<TemplatePlaceholderValuesProvider> {
        val clockFormatProvider = get<ClockFormatProvider>()
        TemplatePlaceholderValuesProvider {
            templatePlaceholderValuesNow(usesTwentyFourHourClock = clockFormatProvider.usesTwentyFourHourClock())
        }
    }
    single<com.emberr.domain.backup.manual.EmberrBackupFileReader> {
        com.emberr.domain.backup.manual.AndroidEmberrBackupFileReader(androidContext())
    }
    single<ImportFolderReader> { AndroidImportFolderReader(androidContext()) }

    single { AndroidSecretCipher(androidContext()) }

    single<SharedPreferences> {
        androidContext().getSharedPreferences(SETTINGS_STORE_FILE_NAME, Context.MODE_PRIVATE)
    }

    single<TinkSecretStore> {
        TinkSecretStore(
            applicationContext = androidContext(),
            storeFileName = SETTINGS_SECRET_STORE_FILE_NAME,
            secretCipher = get()
        )
    }

    single<SettingsManager> {
        AndroidSettingsManager(sharedPreferences = get(), secretStore = get())
    }

    single {
        AppLockManager(
            settingsManager = get(),
            timeSinceDeviceStarted = { SystemClock.elapsedRealtime().milliseconds }
        )
    }

    // Room
    single<ByteArray> { EncryptionManager.getDatabasePassphrase(androidContext()) }

    single<AppDatabase> {
        val passphrase = get<ByteArray>()
        SqlCipherRuntime.loadNativeLibraryAndLimitConnections()
        val supportFactory = SupportOpenHelperFactory(SqlCipherRuntime.asRawKey(passphrase))

        val builder = com.emberr.data.local.room.getDatabaseBuilder(androidContext())
        builder.openHelperFactory(supportFactory)

        com.emberr.data.local.room.getRoomDatabase(builder)
    }

    single<com.emberr.data.local.room.dao.SpaceDao> { get<AppDatabase>().spaceDao() }
    single<NoteDao> { get<AppDatabase>().noteDao() }
    single<FolderDao> { get<AppDatabase>().folderDao() }
    single<BlockDao> { get<AppDatabase>().blockDao() }

    single {
        com.emberr.presentation.widget.note.WidgetContentReader(
            noteDao = get(),
            blockDao = get(),
            noteRepository = get(),
            pluginSettingsRepository = get()
        )
    }

    single { com.emberr.presentation.widget.WidgetNoteSource(noteDao = get(), spaceDao = get()) }

    single { com.emberr.presentation.widget.WidgetClockFormat(clockFormatProvider = get()) }

    single { com.emberr.presentation.widget.WidgetFirstDayOfWeek(settingsManager = get()) }

    single {
        com.emberr.presentation.widget.WidgetBirthdays(
            peopleRepository = get(),
            categoryDao = get(),
            settingsManager = get()
        )
    }

    single {
        com.emberr.presentation.widget.calendaragenda.CalendarAgendaWidgetContentReader(
            calendarItemsSource = get(),
            categoryDao = get(),
            clockFormat = get(),
            firstDayOfWeek = get()
        )
    }

    single {
        com.emberr.presentation.widget.calendaragenda.CalendarAgendaWidgetCoordinator(
            context = androidContext(),
            calendarTaskDao = get(),
            calendarEventRepository = get(),
            widgetBirthdays = get(),
            settingsManager = get()
        )
    }

    single {
        com.emberr.presentation.widget.calendar.CalendarWidgetContentReader(
            calendarItemsSource = get(),
            categoryDao = get(),
            firstDayOfWeek = get()
        )
    }

    single {
        com.emberr.presentation.widget.calendar.CalendarWidgetCoordinator(
            context = androidContext(),
            calendarTaskDao = get(),
            calendarEventRepository = get(),
            widgetBirthdays = get(),
            settingsManager = get()
        )
    }

    single {
        com.emberr.presentation.widget.todaytasks.TodayTasksWidgetContentReader(
            calendarTaskRepository = get(),
            pluginSettingsRepository = get(),
            clockFormat = get()
        )
    }

    single {
        com.emberr.presentation.widget.todaytasks.TodayTasksWidgetCoordinator(
            context = androidContext(),
            calendarTaskDao = get()
        )
    }

    single {
        com.emberr.presentation.widget.upcomingevents.UpcomingEventsWidgetContentReader(
            calendarItemsSource = get(),
            categoryDao = get(),
            clockFormat = get()
        )
    }

    single {
        com.emberr.presentation.widget.upcomingevents.UpcomingEventsWidgetCoordinator(
            context = androidContext(),
            calendarTaskDao = get(),
            calendarEventRepository = get(),
            widgetBirthdays = get(),
            settingsManager = get()
        )
    }

    single { com.emberr.presentation.widget.WidgetNoteIconFiles(context = androidContext(), mediaStorageHelper = get()) }

    single { com.emberr.presentation.widget.notelist.NoteListWidgetContentReader(noteDao = get(), widgetNoteIconFiles = get()) }

    single { com.emberr.presentation.widget.noteshortcut.NoteShortcutWidgetContentReader(noteDao = get(), widgetNoteIconFiles = get()) }

    single {
        com.emberr.presentation.widget.noteshortcut.NoteShortcutWidgetCoordinator(
            context = androidContext(),
            noteSource = get()
        )
    }

    single {
        com.emberr.presentation.widget.notecard.NoteCardWidgetContentReader(
            noteDao = get(),
            mediaStorageHelper = get(),
            widgetNoteIconFiles = get()
        )
    }

    single {
        com.emberr.presentation.widget.notecard.NoteCardWidgetCoordinator(
            context = androidContext(),
            noteSource = get()
        )
    }

    single {
        com.emberr.presentation.widget.notelist.NoteListWidgetCoordinator(
            context = androidContext(),
            contentReader = get()
        )
    }

    single {
        com.emberr.presentation.widget.tasks.TasksWidgetContentReader(
            calendarTaskRepository = get(),
            pluginSettingsRepository = get(),
            noteDao = get(),
            spaceDao = get(),
            clockFormat = get()
        )
    }

    single {
        com.emberr.presentation.widget.tasks.TasksWidgetCoordinator(
            context = androidContext(),
            contentReader = get()
        )
    }

    single {
        com.emberr.presentation.widget.plugins.PluginSwitchWidgetCoordinator(
            context = androidContext(),
            pluginSettingsRepository = get()
        )
    }

    single {
        com.emberr.presentation.widget.note.NoteWidgetCoordinator(
            context = androidContext(),
            noteRepository = get(),
            contentReader = get(),
            noteSource = get()
        )
    }
    single<CalendarTaskDao> { get<AppDatabase>().calendarTaskDao() }
    single<com.emberr.data.local.room.dao.TaskOccurrenceChangeDao> { get<AppDatabase>().taskOccurrenceChangeDao() }
    single<com.emberr.data.local.room.dao.CalendarEventDao> { get<AppDatabase>().calendarEventDao() }
    single<com.emberr.data.local.room.dao.CalendarEventChangeDao> { get<AppDatabase>().calendarEventChangeDao() }
    single<com.emberr.data.local.room.dao.InboxItemStateDao> { get<AppDatabase>().inboxItemStateDao() }
    single<com.emberr.data.local.room.dao.BirthdayReminderSettingsDao> { get<AppDatabase>().birthdayReminderSettingsDao() }
    single<com.emberr.data.local.room.dao.PluginSettingDao> { get<AppDatabase>().pluginSettingDao() }
    single<com.emberr.data.local.room.dao.NewItemDefaultDao> { get<AppDatabase>().newItemDefaultDao() }
    single<ImageBlockDao> { get<AppDatabase>().imageBlockDao() }
    single<DocumentBlockDao> { get<AppDatabase>().documentBlockDao() }
    single<BookmarkBlockDao> { get<AppDatabase>().bookmarkBlockDao() }
    single<MovieBlockDao> { get<AppDatabase>().movieBlockDao() }
    single<CategoryDao> { get<AppDatabase>().categoryDao() }
    single<com.emberr.data.local.room.dao.PropertyTagDao> { get<AppDatabase>().propertyTagDao() }
    single<com.emberr.data.local.room.dao.CustomPropertyDao> { get<AppDatabase>().customPropertyDao() }
    single<SelfHostDeletedNoteDao> { get<AppDatabase>().selfHostDeletedNoteDao() }
    single<com.emberr.data.local.room.dao.ChatSessionDao> { get<AppDatabase>().chatSessionDao() }
    single<com.emberr.data.local.room.dao.SelfHostDeletedApiConfigDao> { get<AppDatabase>().selfHostDeletedApiConfigDao() }
    single<com.emberr.data.local.room.dao.MediaReferenceDao> { get<AppDatabase>().mediaReferenceDao() }
    single<com.emberr.data.local.room.dao.CanvasDao> { get<AppDatabase>().canvasDao() }
    single<com.emberr.data.local.room.dao.UnappliedSyncChangeDao> { get<AppDatabase>().unappliedSyncChangeDao() }
    single<com.emberr.data.local.room.dao.UnusedMediaFileDao> { get<AppDatabase>().unusedMediaFileDao() }
    single<com.emberr.data.local.room.dao.CloudSpaceDao> { get<AppDatabase>().cloudSpaceDao() }
    single<com.emberr.data.local.room.dao.CloudItemDao> { get<AppDatabase>().cloudItemDao() }
    single<com.emberr.data.local.room.dao.CloudMediaLockDao> { get<AppDatabase>().cloudMediaLockDao() }
    single<com.emberr.data.local.room.dao.BlockMergeBaseDao> { get<AppDatabase>().blockMergeBaseDao() }

    // SQLDelight
    single<SqlDriver> { DatabaseDriverFactory(androidContext(), get<ByteArray>()).createDriver() }
    single { EmberrDatabase(get()) }

    // AI
    single { com.emberr.domain.ai.LocalAiEngine(aiSettingsRepository = get()) }
    single {
        RagRepository(
            lazyDatabase = inject(),
            localAiEngine = get(),
            externalAiEngine = get(),
            aiSettingsRepository = get(),
            activeSpaceStore = get()
        )
    }
    single<com.emberr.domain.ai.external.SecureAiKeyStorage> {
        com.emberr.domain.ai.external.SecureAiKeyStorage(androidContext(), get())
    }
    single<com.emberr.domain.credentials.SecureCredentialKeyStorage> {
        com.emberr.domain.credentials.SecureCredentialKeyStorage(androidContext(), get())
    }
    single { com.emberr.domain.ai.models.LocalModelUploadManager(androidContext()) }
    single { com.emberr.domain.ai.models.ModelDownloadScheduler(androidContext()) }
    worker {
        com.emberr.domain.ai.models.ModelDownloadWorker(
            appContext = get(),
            workerParams = get(),
            modelDownloadManager = get()
        )
    }
    viewModel {
        RagViewModel(
            ragRepository = get(),
            aiSettingsRepository = get(),
            chatSessionRepository = get(),
            modelDownloadScheduler = get(),
            reindexAllNotesUseCase = get(),
            localModelUploadManager = get(),
            noteToolCallEvents = get(),
            activeSpaceStore = get()
        )
    }

    // Self-hosted WebDAV sync
    single<KeyDerivationManager> { Pbkdf2KeyDerivationManager() }
    single<SecureSyncKeyStorage> { SecureSyncKeyStorage(androidContext(), get()) }
    single<MeteredNetworkChecker> { AndroidMeteredNetworkChecker(androidContext()) }
    single { SelfHostSyncScheduler(androidContext(), get(), get(), get(), get()) }
    worker {
        SelfHostSyncWorker(
            appContext = get(),
            workerParams = get(),
            selfHostSyncEngine = get(),
            foregroundSyncPoller = get()
        )
    }

    // Emberr Cloud
    single<CloudAccountStorage> { AndroidCloudAccountStorage(androidContext(), get()) }
    single { CloudSyncScheduler(androidContext(), get(), get(), get(), get()) }
    worker {
        CloudSyncWorker(
            appContext = get(),
            workerParams = get(),
            cloudSyncEngine = get()
        )
    }
    worker {
        CloudMediaWorker(
            appContext = get(),
            workerParams = get(),
            cloudSyncEngine = get()
        )
    }

    // Sync
    single<SyncEncryptionManager> { AesGcmEncryptionManager() }
    single<com.emberr.core.security.SyncHmacSigner> { com.emberr.core.security.HmacSha256Signer() }
    single<SyncDiscoveryManager> { AndroidDiscoveryManager(androidContext()) }
    single<com.emberr.domain.sync.SyncClient> { com.emberr.domain.sync.SyncClient(get(), get(), get()) }
    single<SyncRepository> {
        SyncRepositoryImpl(
            repository = get(),
            mediaStorageHelper = get(),
            settingsManager = get(),
            encryptionManager = get(),
            syncClient = get(),
            chatSessionDao = get(),
            taskOccurrenceChangeDao = get(),
            spaceDao = get(),
            spaceRepository = get(),
            selfHostDeletedApiConfigDao = get(),
            aiSettingsRepository = get(),
            lazyDatabase = inject(),
            bookmarkCategoryOrderStore = get(),
            favoriteNoteOrderStore = get(),
            mediaReferenceIndex = get(),
            canvasRepository = get(),
            unappliedSyncChangeDao = get(),
            credentialVault = get(),
            blockMergeBaseDao = get(),
            calendarEventRepository = get(),
            taskToEventConverter = get(),
            calendarTaskRepository = get(),
            propertyRepository = get(),
            inboxItemStateStore = get(),
            birthdayReminderSettingsRepository = get(),
            pluginSettingsRepository = get(),
            newItemDefaultsRepository = get(),
            syncMethodRule = get()
        )
    }
    single<com.emberr.domain.sync.LanSyncServerController> {
        com.emberr.domain.sync.AndroidLanSyncServerController()
    }
    single { com.emberr.domain.sync.LanSyncRunner(get(), get(), get(), get(), get()) }
    viewModel { SyncViewModel(get(), get(), get(), get(), get(), get(), lazy { get() }, lazy { get() }) }

    single {
        AndroidManualBackupExporter(
            context = androidContext(),
            appDatabase = get(),
            databasePassphrase = get(),
            credentialVault = get()
        )
    }

    // Automatic backups
    worker {
        BackupWorker(
            appContext = get(),
            workerParams = get(),
            settingsManager = get(),
            backupNotifier = get(),
            backupExporter = get(),
            backupScheduler = get()
        )
    }
    single { BackupScheduler(context = get(), settingsManager = get()) }
    single { BackupNotifier(context = get()) }
    single { AndroidPinnedNoteNotifications(context = androidContext(), noteDao = get()) }
    single<PinnedNoteNotifications> { get<AndroidPinnedNoteNotifications>() }
    single {
        AndroidUpdateChecker(
            context = get(),
            settingsManager = get(),
            installedVersion = appVersionName
        )
    }
    single<BackupRescheduler> { AndroidBackupRescheduler(backupScheduler = get()) }
}

internal const val SETTINGS_STORE_FILE_NAME = "emberr_settings"
private const val SETTINGS_SECRET_STORE_FILE_NAME = "emberr_settings_secrets"
