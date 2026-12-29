// Koin setup for the desktop app: databases, platform services and desktop-only classes.
package com.emberr.di

import com.emberr.core.desktop.DesktopAppStorage
import com.emberr.core.security.AesGcmEncryptionManager
import com.emberr.core.security.secrets.DesktopSecretStore
import com.emberr.core.security.secrets.PlaintextSecretBackend
import com.emberr.core.security.secrets.SecretBackendProbe
import com.emberr.core.security.secrets.SecretBackendSelector
import com.emberr.core.security.SyncEncryptionManager
import com.emberr.data.local.prefs.DesktopSettingsManager
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.domain.template.TemplatePlaceholderValuesProvider
import com.emberr.domain.template.templatePlaceholderValuesNow
import com.emberr.domain.util.time.desktopSystemUsesTwentyFourHourClock
import com.emberr.domain.util.time.timeFormatPreferenceNamed
import com.emberr.data.local.room.AppDatabase
import com.emberr.data.local.room.backUpDatabaseWhenAppVersionChanges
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
import com.emberr.domain.sync.SyncRepositoryImpl
import com.emberr.domain.backup.automatic.DesktopBackupRescheduler
import com.emberr.domain.backup.automatic.BackupRescheduler
import com.emberr.domain.backup.manual.DesktopManualBackupExporter
import com.emberr.database.DatabaseDriverFactory
import com.emberr.domain.ai.LocalAiEngine
import com.emberr.domain.ai.RagRepository
import com.emberr.domain.selfhost.crypto.KeyDerivationManager
import com.emberr.domain.selfhost.crypto.Pbkdf2KeyDerivationManager
import com.emberr.domain.selfhost.crypto.SecureSyncKeyStorage
import com.emberr.domain.cloud.account.CloudAccountStorage
import com.emberr.domain.cloud.account.DesktopCloudAccountStorage
import com.emberr.domain.cloud.sync.CloudSyncScheduler
import com.emberr.domain.selfhost.sync.DesktopMeteredNetworkChecker
import com.emberr.domain.selfhost.sync.MeteredNetworkChecker
import com.emberr.domain.selfhost.sync.SelfHostSyncScheduler
import com.emberr.domain.sync.SyncRepository
import com.emberr.domain.update.AppUpdateController
import com.emberr.domain.update.AppUpdateDownloader
import com.emberr.domain.update.detectUpdatableInstallation
import com.emberr.domain.util.system.appVersionName
import com.emberr.domain.util.voice.AudioRecorder
import com.emberr.domain.util.voice.DesktopAudioRecorder
import com.emberr.domain.util.media.DesktopImageDownloader
import com.emberr.domain.importer.DesktopImportFileReader
import com.emberr.domain.importer.ImportFileReader
import com.emberr.domain.importer.ics.CalendarFileReader
import com.emberr.domain.importer.ics.DesktopCalendarFileReader
import com.emberr.domain.importer.linked.DesktopNearbyFileReader
import com.emberr.domain.importer.linked.NearbyFileReader
import com.emberr.domain.util.media.DesktopMediaStorageHelper
import com.emberr.domain.util.voice.DesktopVoiceRecognizer
import com.emberr.domain.util.media.ImageDownloader
import com.emberr.domain.util.media.MediaStorageHelper
import com.emberr.domain.util.voice.VoiceRecognizer
import com.emberr.presentation.ai.RagViewModel
import com.emberr.domain.reminders.DesktopReminderNotifications
import com.emberr.domain.reminders.DesktopReminderScheduler
import com.emberr.domain.reminders.ReminderScheduler
import com.emberr.presentation.sync.SyncViewModel
import com.emberr.domain.sync.discovery.DesktopDiscoveryManager
import com.emberr.domain.sync.discovery.SyncDiscoveryManager
import com.emberr.domain.util.time.ClockFormatProvider
import com.emberr.database.EmberrDatabase
import org.koin.dsl.module

// Everything Emberr keeps on disk lives under this one folder.
private val emberrDirectory = DesktopAppStorage.emberrDirectory

val desktopModule = module {

    // Room
    single<AppDatabase> {
        backUpDatabaseWhenAppVersionChanges(
            databaseFile = java.io.File(emberrDirectory, "emberr_database.db"),
            backupsDirectory = java.io.File(emberrDirectory, "database-backups"),
            installedVersion = appVersionName
        )
        val builder = com.emberr.data.local.room.getDatabaseBuilder()
        com.emberr.data.local.room.getRoomDatabase(builder)
    }
    single<com.emberr.data.local.room.dao.SpaceDao> { get<AppDatabase>().spaceDao() }
    single<NoteDao> { get<AppDatabase>().noteDao() }
    single<FolderDao> { get<AppDatabase>().folderDao() }
    single<BlockDao> { get<AppDatabase>().blockDao() }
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
    single<VoiceRecognizer> { DesktopVoiceRecognizer() }

    // SQLDelight
    single { DatabaseDriverFactory().createDriver() }
    single { EmberrDatabase(get()) }

    // AI
    single { LocalAiEngine(aiSettingsRepository = get()) }
    single { RagRepository(inject(), get(), get(), get(), get()) }
    single<com.emberr.domain.ai.external.SecureAiKeyStorage> {
        com.emberr.domain.ai.external.SecureAiKeyStorage(get())
    }
    single { com.emberr.domain.ai.models.LocalModelUploadManager() }
    single { com.emberr.domain.ai.models.ModelDownloadScheduler(modelDownloadManager = get()) }
    factory { RagViewModel(get(), get(), get(), get(), get(), get(), get(), get()) }

    // Secret storage
    single { SecretBackendProbe() }
    single { PlaintextSecretBackend(DesktopAppStorage.emberrDirectory) }
    single { SecretBackendSelector(probe = get(), plaintextBackend = get()) }
    single { DesktopSecretStore(backendSelector = get(), plaintextBackend = get()) }
    single<com.emberr.domain.credentials.SecureCredentialKeyStorage> {
        com.emberr.domain.credentials.SecureCredentialKeyStorage(get(), DesktopAppStorage.emberrDirectory)
    }

    // Platform implementations
    single<SettingsManager> { DesktopSettingsManager(get()) }
    single { DesktopReminderNotifications(lazyReminderButtonActions = lazy { get() }) }
    single<ReminderScheduler> { DesktopReminderScheduler(desktopReminderNotifications = get(), snoozedReminderChecker = get()) }
    single<MediaStorageHelper> { DesktopMediaStorageHelper() }
    single<ImageDownloader> { DesktopImageDownloader() }
    single<AudioRecorder> { DesktopAudioRecorder() }
    single<ImportFileReader> { DesktopImportFileReader() }
    single<NearbyFileReader> { DesktopNearbyFileReader() }
    single<CalendarFileReader> { DesktopCalendarFileReader() }
    single<ClockFormatProvider> {
        val settingsManager = get<SettingsManager>()
        ClockFormatProvider {
            timeFormatPreferenceNamed(settingsManager.getTimeFormatPreference())
                .usesTwentyFourHourClock(desktopSystemUsesTwentyFourHourClock())
        }
    }
    single<TemplatePlaceholderValuesProvider> {
        val clockFormatProvider = get<ClockFormatProvider>()
        TemplatePlaceholderValuesProvider {
            templatePlaceholderValuesNow(usesTwentyFourHourClock = clockFormatProvider.usesTwentyFourHourClock())
        }
    }
    single<com.emberr.domain.backup.manual.EmberrBackupFileReader> { com.emberr.domain.backup.manual.DesktopEmberrBackupFileReader() }

    // Self-hosted WebDAV sync
    single<KeyDerivationManager> { Pbkdf2KeyDerivationManager() }
    single<SecureSyncKeyStorage> { SecureSyncKeyStorage(get()) }
    single<MeteredNetworkChecker> { DesktopMeteredNetworkChecker() }
    single { SelfHostSyncScheduler(selfHostSyncEngine = get()) }

    // Emberr Cloud
    single<CloudAccountStorage> { DesktopCloudAccountStorage(get()) }
    single { CloudSyncScheduler(cloudSyncEngine = get(), cloudAccountRepository = get(), cloudSyncPoller = get()) }

    // Sync
    single<SyncEncryptionManager> { AesGcmEncryptionManager() }
    single<com.emberr.core.security.SyncHmacSigner> { com.emberr.core.security.HmacSha256Signer() }
    single<SyncDiscoveryManager> { DesktopDiscoveryManager() }
    single { com.emberr.domain.sync.SyncServerAvailability() }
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
            newItemDefaultsRepository = get()
        )
    }
    single<com.emberr.domain.sync.LanSyncServerController> {
        com.emberr.domain.sync.DesktopLanSyncServerController(
            settingsManager = get(),
            syncRepository = get(),
            hmacSigner = get(),
            syncEncryptionManager = get(),
            pairingState = get(),
            serverAvailability = get(),
            discoveryManager = get(),
            lastSyncState = get()
        )
    }
    single { com.emberr.domain.sync.LanSyncRunner(get(), get(), get(), get(), get()) }
    factory { SyncViewModel(get(), get(), get(), get(), get(), get(), lazy { get() }, lazy { get() }, get<com.emberr.domain.sync.SyncServerAvailability>().status) }

    // Automatic Backup
    single<BackupRescheduler> { DesktopBackupRescheduler() }

    single {
        AppUpdateController(
            settingsManager = get(),
            updateDownloader = AppUpdateDownloader(),
            installation = detectUpdatableInstallation(),
            installedVersion = appVersionName
        )
    }

    // Manual export/import
    single { DesktopManualBackupExporter(appDatabase = get(), credentialVault = get()) }
}