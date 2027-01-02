// Koin setup for the code shared by Android and Desktop.
package com.emberr.di

import com.emberr.core.coroutines.createAppScope
import com.emberr.core.coroutines.forEndlessWork
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.room.dao.CloudItemDao
import com.emberr.data.local.room.dao.CloudMediaLockDao
import com.emberr.data.local.room.dao.CloudSpaceDao
import com.emberr.data.local.room.dao.NoteDao
import com.emberr.domain.cloud.CloudAvailability
import com.emberr.domain.cloud.account.CloudAccountRepository
import com.emberr.domain.cloud.account.cloudDeviceName
import com.emberr.domain.cloud.api.CloudApiClient
import com.emberr.domain.cloud.api.CloudBlobTransfer
import com.emberr.domain.cloud.api.cloudServerAddressToUse
import com.emberr.domain.cloud.api.configureForCloudBlobTransfer
import com.emberr.domain.cloud.api.configureForEmberrCloud
import com.emberr.domain.cloud.crypto.CloudCrypto
import com.emberr.domain.cloud.keys.CloudAccountKeyManager
import com.emberr.domain.cloud.keys.CloudDailyNoteIds
import com.emberr.domain.cloud.keys.CloudItemKeyManager
import com.emberr.domain.cloud.keys.CloudMediaCrypto
import com.emberr.domain.cloud.keys.CloudRecoveryWords
import com.emberr.domain.cloud.sync.CloudCalendarEventSync
import com.emberr.domain.cloud.sync.CloudChatSync
import com.emberr.domain.cloud.sync.CloudCredentialKeyRecords
import com.emberr.domain.cloud.sync.CloudCredentialKeySync
import com.emberr.domain.cloud.sync.CloudListSync
import com.emberr.domain.cloud.sync.CloudLocalChanges
import com.emberr.domain.cloud.sync.CloudMediaFileTransfer
import com.emberr.domain.cloud.sync.CloudMediaSync
import com.emberr.domain.cloud.sync.CloudNoteSync
import com.emberr.domain.cloud.sync.CloudSyncEngine
import com.emberr.domain.cloud.sync.CloudSyncPoller
import com.emberr.domain.cloud.sync.eraseCloudDataAndThisDevice
import com.emberr.domain.cloud.sync.forgetCloudSyncRecords
import com.emberr.domain.util.system.appVersionName
import com.emberr.domain.util.system.isDebugBuild
import com.emberr.presentation.account.summary.AccountSummarySource
import io.ktor.client.HttpClient
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module
import com.emberr.domain.calendar.CalendarItemsSource
import com.emberr.domain.calendar.TaskToEventConverter
import com.emberr.domain.repository.CalendarEventRepository
import com.emberr.domain.repository.CalendarEventRepositoryImpl
import com.emberr.domain.repository.CalendarTaskRepository
import com.emberr.domain.repository.CalendarTaskRepositoryImpl
import com.emberr.domain.repository.NoteRepository
import com.emberr.domain.repository.NoteRepositoryImpl
import com.emberr.domain.repository.NoteSearchRepository
import com.emberr.domain.repository.NoteSearchRepositoryImpl
import com.emberr.domain.repository.PropertyRepository
import com.emberr.domain.repository.PropertyRepositoryImpl
import com.emberr.domain.people.PeopleRepository
import com.emberr.domain.people.PeopleRepositoryImpl
import com.emberr.domain.ai.NoteIndexer
import com.emberr.domain.reminders.EventReminderScheduler
import com.emberr.domain.reminders.ReminderButtonActions
import com.emberr.domain.reminders.ReminderRescheduler
import com.emberr.domain.reminders.ReminderTargetResolver
import com.emberr.domain.reminders.SnoozedReminderChecker
import com.emberr.domain.reminders.TaskReminderScheduler
import com.emberr.domain.selfhost.crypto.VaultKeyLock
import com.emberr.domain.credentials.CredentialUnlockSession
import com.emberr.domain.credentials.PasswordGeneratorOptionsStore
import com.emberr.domain.credentials.CredentialVault
import com.emberr.domain.credentials.SecureCredentialKeyStorage
import com.emberr.domain.selfhost.sync.ForegroundSyncPoller
import com.emberr.domain.selfhost.sync.SelfHostDisconnector
import com.emberr.domain.selfhost.sync.SelfHostSyncEngine
import com.emberr.domain.sync.SyncNetworkRule
import com.emberr.domain.selfhost.webdav.WebDavSyncClient
import com.emberr.domain.tasks.HeuristicTaskExtractor
import com.emberr.domain.tasks.TaskExtractor
import com.emberr.presentation.account.CloudAccountViewModel
import com.emberr.presentation.settings.sync.selfhost.SelfHostSetupViewModel
import com.emberr.presentation.daily.DailyEditorViewModel
import com.emberr.presentation.search.SearchViewModel
import com.emberr.presentation.trash.TrashViewModel
import com.emberr.presentation.voice.VoiceTaskViewModel
import kotlinx.coroutines.CoroutineScope

/** Lists the classes both platforms build the same way; each call gives a fresh module, so nothing is shared between two app starts. */
fun sharedModule(): Module = module {

    single<CoroutineScope>(named("AppScope")) { createAppScope() }
    single<CoroutineScope>(named("EndlessWorkScope")) { get<CoroutineScope>(named("AppScope")).forEndlessWork() }
    single { com.emberr.presentation.shared.editor.blockViews.property.PropertyTagColorStore(repository = get(), appScope = get(named("EndlessWorkScope"))) }

    single { com.emberr.domain.space.ActiveSpaceStore(settingsManager = get()) }

    single {
        com.emberr.domain.space.SpaceRepository(
            spaceDao = get(),
            activeSpaceStore = get(),
            noteRepository = get(),
            chatSessionRepository = get(),
            dataSide = get()
        )
    }

    single {
        com.emberr.domain.util.export.MarkdownVaultExporter(
            repository = get(),
            canvasRepository = get(),
            spaceRepository = get()
        )
    }

    single {
        NoteIndexer(
            lazyDatabase = inject(),
            aiEngine = get(),
            settingsManager = get()
        )
    }

    single {
        com.emberr.domain.ai.DisableAiFeaturesUseCase(
            lazyDatabase = inject(),
            settingsManager = get(),
            aiSettingsRepository = get(),
            secureAiKeyStorage = get(),
            localAiEngine = get(),
            modelDownloadScheduler = get(),
            otherSideAiCleanup = getOrNull()
        )
    }

    single { com.emberr.domain.ai.models.ModelDownloadManager() }

    single {
        com.emberr.domain.repository.BookmarkCategoryOrderStore(
            settingsManager = get(),
            activeSpaceStore = get()
        )
    }
    single { com.emberr.domain.canvas.CanvasViewPositionStore(settingsManager = get()) }
    single { com.emberr.domain.canvas.CanvasToolSettingsStore(settingsManager = get()) }
    single { com.emberr.domain.table.DeviceTableLayoutStore(settingsManager = get()) }
    single { com.emberr.domain.cover.DeviceCoverPositionStore(settingsManager = get()) }
    single {
        com.emberr.domain.repository.FavoriteNoteOrderStore(
            settingsManager = get(),
            activeSpaceStore = get()
        )
    }

    single {
        com.emberr.domain.ai.ReindexAllNotesUseCase(
            noteRepository = get()
        )
    }

    single<NoteRepository> {
        NoteRepositoryImpl(
            activeSpaceStore = get(),
            noteDao = get(),
            folderDao = get(),
            blockDao = get(),
            noteIndexer = get(),
            calendarTaskDao = get(),
            taskOccurrenceChangeDao = get(),
            calendarEventRepository = get(),
            imageBlockDao = get(),
            documentBlockDao = get(),
            bookmarkBlockDao = get(),
            categoryDao = get(),
            selfHostDeletedNoteDao = get(),
            mediaReferenceDao = get(),
            canvasDao = get(),
            movieBlockDao = get(),
            templatePlaceholderValuesProvider = get()
        )
    }

    single {
        TaskReminderScheduler(
            calendarTaskDao = get(),
            taskOccurrenceChangeDao = get(),
            noteDao = get(),
            reminderScheduler = get(),
            clockFormatProvider = get()
        )
    }

    single<CalendarTaskRepository> {
        CalendarTaskRepositoryImpl(
            noteRepository = get(),
            activeSpaceStore = get(),
            calendarTaskDao = get(),
            taskOccurrenceChangeDao = get(),
            categoryDao = get(),
            taskReminderScheduler = get()
        )
    }

    single<PropertyRepository> {
        PropertyRepositoryImpl(
            noteRepository = get(),
            activeSpaceStore = get(),
            noteDao = get(),
            blockDao = get(),
            propertyTagDao = get(),
            customPropertyDao = get()
        )
    }

    single<NoteSearchRepository> {
        NoteSearchRepositoryImpl(
            activeSpaceStore = get(),
            noteDao = get(),
            blockDao = get(),
            canvasDao = get()
        )
    }

    single {
        EventReminderScheduler(
            calendarEventDao = get(),
            calendarEventChangeDao = get(),
            reminderScheduler = get(),
            clockFormatProvider = get()
        )
    }

    single<CalendarEventRepository> {
        CalendarEventRepositoryImpl(
            calendarEventDao = get(),
            calendarEventChangeDao = get(),
            categoryDao = get(),
            eventReminderScheduler = get()
        )
    }

    single {
        TaskToEventConverter(
            calendarTaskRepository = get(),
            calendarEventRepository = get(),
            reminderScheduler = get()
        )
    }

    single {
        CalendarItemsSource(
            noteRepository = get(),
            calendarTaskRepository = get(),
            calendarEventRepository = get(),
            peopleRepository = get(),
            settingsManager = get(),
            appScope = get(named("EndlessWorkScope"))
        )
    }

    single<PeopleRepository> {
        PeopleRepositoryImpl(
            noteDao = get(),
            blockDao = get(),
            noteRepository = get()
        )
    }

    single {
        com.emberr.domain.people.ContactImporter(
            peopleRepository = get(),
            mediaStorageHelper = get(),
            appScope = get(named("AppScope"))
        )
    }

    single {
        com.emberr.domain.people.BirthdaysCategoryKeeper(
            peopleRepository = get(),
            categoryDao = get(),
            appScope = get(named("EndlessWorkScope"))
        )
    }

    single {
        com.emberr.domain.people.BirthdayReminderSettingsRepository(
            birthdayReminderSettingsDao = get(),
            settingsManager = get(),
            appScope = get(named("EndlessWorkScope"))
        )
    }

    single {
        com.emberr.domain.plugins.PluginSettingsRepository(
            pluginSettingDao = get(),
            appScope = get(named("EndlessWorkScope"))
        )
    }

    single {
        com.emberr.domain.calendar.NewItemDefaultsRepository(
            newItemDefaultDao = get(),
            appScope = get(named("EndlessWorkScope"))
        )
    }
    single { com.emberr.domain.notewidth.OwnNoteWidthCleaner(noteRepository = get(), settingsManager = get()) }
    single { com.emberr.domain.notewidth.NoteWidthSaver(settingsManager = get()) }
    single { com.emberr.domain.plugins.PluginDataReset(noteRepository = get(), settingsManager = get()) }

    single {
        com.emberr.domain.inbox.InboxRepository(
            calendarItemsSource = get(),
            peopleRepository = get(),
            birthdayReminderSettingsRepository = get(),
            inboxItemStateStore = get(),
            appScope = get(named("EndlessWorkScope"))
        )
    }

    single {
        com.emberr.domain.inbox.InboxItemStateStore(
            inboxItemStateDao = get()
        )
    }

    single {
        com.emberr.domain.inbox.InboxSyncStatuses(
            lanSyncRunner = get(),
            syncPairingState = get(),
            selfHostSyncEngine = get(),
            selfHostConnectionState = get(),
            appScope = get(named("EndlessWorkScope"))
        )
    }

    single {
        com.emberr.domain.people.BirthdayReminderScheduler(
            peopleRepository = get(),
            settingsManager = get(),
            birthdayReminderSettingsRepository = get(),
            reminderScheduler = get(),
            appScope = get(named("EndlessWorkScope"))
        )
    }

    single {
        com.emberr.domain.canvas.CanvasRepository(
            canvasDao = get(),
            noteDao = get()
        )
    }

    single {
        com.emberr.presentation.shared.canvas.CanvasBlockPlacer(
            canvasRepository = get(),
            noteRepository = get(),
            viewPositionStore = get(),
            mediaStorageHelper = get()
        )
    }

    single {
        com.emberr.domain.template.DefaultTemplateSeeder(
            repository = get(),
            activeSpaceStore = get(),
            settingsManager = get(),
            dataSide = get()
        )
    }

    single {
        com.emberr.domain.sample.SampleNotesSeeder(
            repository = get(),
            propertyRepository = get(),
            settingsManager = get(),
            canvasRepository = get(),
            canvasViewPositionStore = get(),
            favoriteNoteOrderStore = get(),
            dataSide = get()
        )
    }

    single {
        ReminderRescheduler(
            calendarTaskDao = get(),
            taskOccurrenceChangeDao = get(),
            noteDao = get(),
            reminderScheduler = get(),
            clockFormatProvider = get(),
            eventReminderScheduler = get()
        )
    }

    single {
        com.emberr.domain.duplicate.NoteDuplicator(
            noteRepository = get(),
            propertyRepository = get(),
            reminderRescheduler = get()
        )
    }

    single {
        com.emberr.domain.move.NoteDestinationLister(
            spaceRepository = get(),
            noteRepository = get()
        )
    }

    single {
        com.emberr.domain.media.MediaReferenceIndex(
            noteRepository = get(),
            noteDao = get(),
            canvasDao = get(),
            mediaReferenceDao = get(),
            settingsManager = get()
        )
    }

    single {
        com.emberr.domain.media.LocalMediaGarbageCollector(
            mediaReferenceIndex = get(),
            mediaStorageHelper = get(),
            unusedMediaFileDao = get()
        )
    }

    single {
        com.emberr.domain.canvas.EmbeddedCanvasCleaner(
            noteDao = get(),
            blockDao = get(),
            canvasRepository = get(),
            noteRepository = get(),
            viewPositionStore = get()
        )
    }
    single {
        com.emberr.domain.movie.HiddenListCleaner(
            noteDao = get(),
            blockDao = get(),
            noteRepository = get()
        )
    }

    single {
        com.emberr.domain.database.DatabaseRowCleaner(
            noteDao = get(),
            blockDao = get(),
            noteRepository = get()
        )
    }

    single {
        com.emberr.domain.database.RepeatingTemplateRowCreator(
            noteDao = get(),
            blockDao = get(),
            noteRepository = get()
        )
    }

    single<com.emberr.domain.ai.external.AiSettingsRepository> {
        com.emberr.domain.ai.external.AiSettingsRepositoryImpl(
            settingsManager = get(),
            secureAiKeyStorage = get(),
            selfHostDeletedApiConfigDao = get()
        )
    }

    single { com.emberr.domain.ai.tools.NoteToolCallEvents() }
    single {
        com.emberr.domain.ai.tools.NoteToolExecutor(
            noteRepository = get(),
            noteSearchRepository = get(),
            activeSpaceStore = get(),
            toolCallEvents = get()
        )
    }

    single {
        com.emberr.domain.ai.external.ExternalAiEngine(
            aiSettingsRepository = get(),
            noteToolExecutor = get()
        )
    }

    single<com.emberr.domain.ai.chat.ChatSessionRepository> {
        com.emberr.domain.ai.chat.ChatSessionRepositoryImpl(
            chatSessionDao = get(),
            activeSpaceStore = get()
        )
    }

    viewModel {
        com.emberr.presentation.settings.SettingsViewModel(
            settingsManager = get(),
            backupRescheduler = get(),
            disableAiFeaturesUseCase = get(),
            appScope = get(named("AppScope")),
            spaceRepository = get(),
            cloudEraser = { password -> eraseCloudDataAndThisDevice(get(), password) },
            syncNetworkRule = get(),
            selfHostConnectionState = get(),
            selfHostSyncScheduler = get(),
            cloudSyncScheduler = inject(),
            cloudAvailability = get(),
            pluginSettingsRepository = get(),
            pluginDataReset = get()
        )
    }

    viewModel {
        com.emberr.presentation.properties.PropertiesViewModel(
            repository = get(),
            appScope = get(named("AppScope"))
        )
    }

    viewModel {
        com.emberr.presentation.onboarding.OnboardingViewModel(
            settingsManager = get()
        )
    }

    viewModel {
        com.emberr.presentation.home.HomeViewModel(
            repository = get(),
            calendarTaskRepository = get(),
            settingsManager = get(),
            templateSeeder = get(),
            sampleNotesSeeder = get(),
            localMediaGarbageCollector = get(),
            embeddedCanvasCleaner = get(),
            ownNoteWidthCleaner = get(),
            hiddenListCleaner = get(),
            databaseRowCleaner = get(),
            repeatingTemplateRowCreator = get(),
            favoriteNoteOrderStore = get(),
            activeSpaceStore = get(),
            templatePlaceholderValuesProvider = get(),
            noteDuplicator = get(),
            noteDestinationLister = get(),
            propertyRepository = get()
        )
    }
    viewModel {
        VoiceTaskViewModel(
            repository = get(),
            calendarTaskRepository = get(),
            newItemDefaultsRepository = get(),
            voiceRecognizer = get(),
            taskExtractor = get()
        )
    }
    viewModel {
        com.emberr.presentation.home.overview.tasks.TasksViewModel(
            repository = get(),
            calendarTaskRepository = get(),
            reminderScheduler = get(),
            spaceRepository = get(),
            activeSpaceStore = get(),
            settingsManager = get(),
            newItemDefaultsRepository = get(),
            appScope = get(named("AppScope"))
        )
    }
    viewModel {
        com.emberr.presentation.home.overview.images.ImagesViewModel(
            repository = get(),
            mediaStorageHelper = get(),
            activeSpaceStore = get()
        )
    }
    viewModel {
        com.emberr.presentation.home.overview.documents.DocumentsViewModel(
            repository = get(),
            mediaStorageHelper = get(),
            activeSpaceStore = get()
        )
    }
    viewModel {
        com.emberr.presentation.home.overview.bookmarks.BookmarksViewModel(
            repository = get(),
            bookmarkCategoryOrderStore = get(),
            activeSpaceStore = get()
        )
    }
    viewModel {
        com.emberr.presentation.share.ShareViewModel(
            repository = get(),
            mediaStorageHelper = get(),
            canvasBlockPlacer = get(),
            appScope = get(named("AppScope"))
        )
    }
    viewModel { parameters ->
        com.emberr.presentation.home.note.NoteEditorViewModel(
            repository = get(),
            calendarTaskRepository = get(),
            propertyRepository = get(),
            mediaStorageHelper = get(),
            webImageFetcher = get(),
            reminderScheduler = get(),
            audioRecorder = get(),
            appScope = get(named("AppScope")),
            deviceTableLayoutStore = get(),
            movieTitleSource = get(),
            bookTitleSource = get(),
            peopleRepository = get(),
            newItemDefaultsRepository = get(),
            canvasRepository = get(),
            noteDuplicator = get(),
            noteDestinationLister = get(),
            preloadedNote = parameters.getOrNull()
        )
    }
    viewModel {
        DailyEditorViewModel(
            repository = get(),
            calendarTaskRepository = get(),
            propertyRepository = get(),
            mediaStorageHelper = get(),
            webImageFetcher = get(),
            reminderScheduler = get(),
            audioRecorder = get(),
            appScope = get(named("AppScope")),
            deviceTableLayoutStore = get(),
            movieTitleSource = get(),
            bookTitleSource = get(),
            peopleRepository = get(),
            newItemDefaultsRepository = get()
        )
    }
    single {
        ReminderTargetResolver(
            calendarTaskDao = get(),
            noteDao = get(),
            calendarEventDao = get(),
            calendarEventChangeDao = get()
        )
    }
    single {
        ReminderButtonActions(
            calendarTaskRepository = get(),
            reminderScheduler = get(),
            clockFormatProvider = get()
        )
    }
    single {
        SnoozedReminderChecker(
            reminderTargetResolver = get(),
            calendarTaskDao = get(),
            taskOccurrenceChangeDao = get(),
            calendarEventDao = get(),
            calendarEventChangeDao = get()
        )
    }

    viewModel {
        com.emberr.presentation.shared.canvas.CanvasViewModel(
            canvasRepository = get(),
            noteRepository = get(),
            viewPositionStore = get(),
            toolSettingsStore = get(),
            settingsManager = get(),
            mediaStorageHelper = get(),
            canvasBlockPlacer = get(),
            noteDuplicator = get(),
            noteDestinationLister = get(),
            appScope = get(named("AppScope"))
        )
    }

    viewModel { TrashViewModel(repository = get(), noteSearchRepository = get()) }
    viewModel {
        com.emberr.presentation.inbox.InboxViewModel(
            inboxRepository = get(),
            inboxSyncStatuses = get(),
            inboxItemStateStore = get(),
            lanSyncRunner = get(),
            selfHostSyncScheduler = get()
        )
    }
    viewModel { SearchViewModel(repository = get(), noteSearchRepository = get(), peopleRepository = get(), calendarItemsSource = get(), activeSpaceStore = get(), settingsManager = get()) }
    viewModel {
        com.emberr.presentation.space.SpaceViewModel(
            spaceRepository = get(),
            activeSpaceStore = get()
        )
    }
    single<com.emberr.domain.util.media.WebImageFetcher> {
        com.emberr.domain.util.media.KtorWebImageFetcher(mediaStorageHelper = get())
    }
    single { com.emberr.domain.location.PhotonPlaceSearch() }
    single {
        com.emberr.domain.location.CalendarLocationSuggestions(
            calendarItemsSource = get(),
            settingsManager = get(),
            placeSearch = get()
        )
    }
    single<com.emberr.domain.movie.MovieTitleSource> {
        com.emberr.domain.movie.TmdbMovieTitleSource()
    }
    single<com.emberr.domain.book.BookTitleSource> {
        com.emberr.domain.book.OpenLibraryBookTitleSource()
    }
    single {
        com.emberr.domain.backup.manual.EmberrBackupImporter(
            appDatabase = get(),
            repository = get(),
            calendarTaskRepository = get(),
            calendarEventRepository = get(),
            mediaStorageHelper = get(),
            reminderRescheduler = get(),
            credentialVault = get(),
            taskToEventConverter = get(),
            appScope = get(named("AppScope"))
        )
    }
    single {
        com.emberr.domain.importer.MarkdownNotesImporter(
            repository = get(),
            propertyRepository = get(),
            canvasRepository = get(),
            mediaStorageHelper = get(),
            webImageFetcher = get(),
            reminderRescheduler = get(),
            appScope = get(named("AppScope"))
        )
    }
    single {
        com.emberr.domain.importer.linked.LinkedFilesGatherer(
            nearbyFileReader = getOrNull(),
            importFolderReader = getOrNull()
        )
    }
    single { com.emberr.domain.importer.ics.CalendarLinkDownloader() }
    single {
        com.emberr.domain.importer.ics.IcsCalendarImporter(
            repository = get(),
            calendarEventRepository = get(),
            taskToEventConverter = get()
        )
    }
    viewModel {
        com.emberr.presentation.settings.data.importer.CalendarImportViewModel(
            calendarFileReader = get(),
            calendarLinkDownloader = get(),
            calendarImporter = get(),
            appScope = get(named("AppScope"))
        )
    }
    viewModel {
        com.emberr.presentation.settings.data.importer.EmberrImportViewModel(
            backupFileReader = get(),
            emberrBackupImporter = get()
        )
    }
    viewModel {
        com.emberr.presentation.home.upload.NoteUploadViewModel(
            activeSpaceStore = get(),
            importFileReader = get(),
            linkedFilesGatherer = get(),
            markdownNotesImporter = get()
        )
    }
    viewModel {
        com.emberr.presentation.settings.data.importer.ImportViewModel(
            spaceRepository = get(),
            activeSpaceStore = get(),
            importFileReader = get(),
            importFolderReader = getOrNull(),
            markdownNotesImporter = get()
        )
    }
    viewModel {
        com.emberr.presentation.calendar.CalendarViewModel(
            repository = get(),
            calendarTaskRepository = get(),
            calendarEventRepository = get(),
            calendarItemsSource = get(),
            taskToEventConverter = get(),
            settingsManager = get(),
            spaceRepository = get(),
            peopleRepository = get(),
            birthdayReminderSettingsRepository = get(),
            newItemDefaultsRepository = get()
        )
    }
    viewModel {
        com.emberr.presentation.people.PeopleViewModel(
            peopleRepository = get(),
            calendarItemsSource = get(),
            contactImporter = get(),
            appScope = get(named("AppScope"))
        )
    }
    viewModel { parameters ->
        com.emberr.presentation.people.PersonViewModel(
            personNoteId = parameters.get(),
            peopleRepository = get(),
            calendarItemsSource = get(),
            noteRepository = get(),
            appScope = get(named("AppScope"))
        )
    }
    single<TaskExtractor> { HeuristicTaskExtractor() }

    single { com.emberr.domain.sync.SyncPairingState(settingsManager = get()) }
    single { com.emberr.domain.sync.LanLastSyncState(settingsManager = get()) }
    single { com.emberr.domain.selfhost.sync.SelfHostConnectionState(secureSyncKeyStorage = get()) }

    single {
        WebDavSyncClient(
            secureSyncKeyStorage = get(),
            syncEncryptionManager = get()
        )
    }

    single {
        SelfHostSyncEngine(
            webDavSyncClient = get(),
            noteDao = get(),
            blockDao = get(),
            blockMergeBaseDao = get(),
            folderDao = get(),
            categoryDao = get(),
            propertyTagDao = get(),
            customPropertyDao = get(),
            taskOccurrenceChangeDao = get(),
            spaceDao = get(),
            spaceRepository = get(),
            settingsManager = get(),
            mediaStorageHelper = get(),
            noteRepository = get(),
            calendarTaskRepository = get(),
            selfHostDeletedNoteDao = get(),
            chatSessionDao = get(),
            selfHostDeletedApiConfigDao = get(),
            aiSettingsRepository = get(),
            lazyDatabase = inject(),
            bookmarkCategoryOrderStore = get(),
            favoriteNoteOrderStore = get(),
            mediaReferenceIndex = get(),
            canvasRepository = get(),
            syncNetworkRule = get(),
            credentialVault = get(),
            calendarEventRepository = get(),
            taskToEventConverter = get(),
            inboxItemStateStore = get(),
            birthdayReminderSettingsRepository = get(),
            pluginSettingsRepository = get(),
            newItemDefaultsRepository = get(),
            syncMethodRule = get()
        )
    }
    single {
        com.emberr.domain.sync.MediaRetryCoordinator(
            syncRepository = get(),
            selfHostSyncEngine = get()
        )
    }

    single {
        ForegroundSyncPoller(
            webDavSyncClient = get(),
            selfHostSyncEngine = get(),
            settingsManager = get(),
            syncNetworkRule = get()
        )
    }
    single { SyncNetworkRule(settingsManager = get(), meteredNetworkChecker = get()) }
    single {
        SelfHostDisconnector(
            foregroundSyncPoller = get(),
            selfHostSyncScheduler = get(),
            secureSyncKeyStorage = get(),
            selfHostConnectionState = get()
        )
    }

    single { VaultKeyLock(keyDerivationManager = get(), syncEncryptionManager = get()) }
    single {
        CredentialVault(
            keyStore = get<SecureCredentialKeyStorage>(),
            syncEncryptionManager = get(),
            keyDerivationManager = get()
        )
    }
    single { CredentialUnlockSession() }
    single { PasswordGeneratorOptionsStore(settingsManager = get()) }

    single { CloudAvailability(settingsManager = get(), isDebugBuild = isDebugBuild) }
    single { CloudCrypto() }
    single { CloudAccountKeyManager(cloudCrypto = get()) }
    single { CloudItemKeyManager(cloudCrypto = get()) }
    single { CloudDailyNoteIds(cloudCrypto = get()) }
    single { CloudMediaCrypto(cloudCrypto = get()) }
    single { CloudRecoveryWords(cloudCrypto = get()) }
    single {
        val settingsManager = get<SettingsManager>()
        CloudApiClient(
            httpClient = HttpClient { configureForEmberrCloud() },
            serverAddress = { cloudServerAddressToUse(isDebugBuild, settingsManager.getCloudServerAddress()) },
            appVersion = appVersionName.orEmpty()
        )
    }
    single { CloudBlobTransfer(httpClient = HttpClient { configureForCloudBlobTransfer() }) }
    single {
        val cloudSpaceDao = get<CloudSpaceDao>()
        val cloudItemDao = get<CloudItemDao>()
        val cloudMediaLockDao = get<CloudMediaLockDao>()
        val noteDao = get<NoteDao>()
        val settingsManager = get<SettingsManager>()
        CloudAccountRepository(
            apiClient = get(),
            accountKeyManager = get(),
            recoveryWords = get(),
            cloudCrypto = get(),
            accountStorage = get(),
            deviceName = cloudDeviceName(),
            forgetCloudSyncRecords = { forgetCloudSyncRecords(cloudSpaceDao, cloudItemDao, cloudMediaLockDao, noteDao) },
            emailShownAtLastRun = settingsManager.getCloudShownEmail(),
            saveShownEmail = settingsManager::saveCloudShownEmail
        )
    }
    single {
        CloudNoteSync(
            apiClient = get(),
            blobTransfer = get(),
            itemKeyManager = get(),
            dailyNoteIds = get(),
            cloudItemDao = get(),
            noteDao = get(),
            blockDao = get(),
            blockMergeBaseDao = get(),
            folderDao = get(),
            selfHostDeletedNoteDao = get(),
            noteRepository = get(),
            spaceRepository = get(),
            canvasRepository = get()
        )
    }
    single {
        CloudListSync(
            apiClient = get(),
            itemKeyManager = get(),
            cloudItemDao = get(),
            noteDao = get(),
            blockDao = get(),
            categoryDao = get(),
            propertyTagDao = get(),
            customPropertyDao = get(),
            taskOccurrenceChangeDao = get(),
            selfHostDeletedApiConfigDao = get(),
            aiSettingsRepository = get(),
            bookmarkCategoryOrderStore = get(),
            favoriteNoteOrderStore = get(),
            spaceRepository = get(),
            inboxItemStateStore = get(),
            birthdayReminderSettingsRepository = get(),
            pluginSettingsRepository = get(),
            newItemDefaultsRepository = get()
        )
    }
    single {
        CloudChatSync(
            apiClient = get(),
            blobTransfer = get(),
            itemKeyManager = get(),
            cloudItemDao = get(),
            chatSessionDao = get(),
            spaceRepository = get()
        )
    }
    single {
        CloudCalendarEventSync(
            apiClient = get(),
            itemKeyManager = get(),
            cloudItemDao = get(),
            calendarEventRepository = get()
        )
    }
    single { CloudCredentialKeyRecords(settingsManager = get(), credentialVault = get()) }
    single {
        CloudCredentialKeySync(
            apiClient = get(),
            itemKeyManager = get(),
            cloudItemDao = get(),
            credentialVault = get(),
            keyRecords = get()
        )
    }
    single { CloudMediaFileTransfer(apiClient = get(), blobTransfer = get(), mediaCrypto = get()) }
    single {
        CloudMediaSync(
            apiClient = get(),
            fileTransfer = get(),
            mediaCrypto = get(),
            itemKeyManager = get(),
            cloudItemDao = get(),
            cloudMediaLockDao = get(),
            noteDao = get(),
            mediaReferenceIndex = get(),
            mediaStorageHelper = get(),
            syncNetworkRule = get()
        )
    }
    single {
        CloudLocalChanges(
            cloudItemDao = get(),
            noteDao = get(),
            spaceDao = get(),
            folderDao = get(),
            chatSessionDao = get(),
            selfHostDeletedNoteDao = get(),
            categoryDao = get(),
            propertyTagDao = get(),
            customPropertyDao = get(),
            taskOccurrenceChangeDao = get(),
            blockDao = get(),
            calendarEventRepository = get(),
            inboxItemStateStore = get(),
            birthdayReminderSettingsRepository = get(),
            pluginSettingsRepository = get(),
            newItemDefaultsRepository = get(),
            credentialKeyRecords = get()
        )
    }
    single {
        val cloudSpaceDao = get<CloudSpaceDao>()
        val cloudItemDao = get<CloudItemDao>()
        val cloudMediaLockDao = get<CloudMediaLockDao>()
        val noteDao = get<NoteDao>()
        CloudSyncEngine(
            apiClient = get(),
            accountStorage = get(),
            accountRepository = get(),
            itemKeyManager = get(),
            cloudSpaceDao = cloudSpaceDao,
            cloudItemDao = cloudItemDao,
            cloudMediaLockDao = cloudMediaLockDao,
            spaceDao = get(),
            folderDao = get(),
            spaceRepository = get(),
            noteRepository = get(),
            calendarTaskRepository = get(),
            taskToEventConverter = get(),
            noteSync = get(),
            listSync = get(),
            chatSync = get(),
            eventSync = get(),
            credentialKeySync = get(),
            mediaSync = get(),
            localChanges = get(),
            syncMethodRule = get(),
            syncNetworkRule = get(),
            forgetCloudSyncRecords = { forgetCloudSyncRecords(cloudSpaceDao, cloudItemDao, cloudMediaLockDao, noteDao) }
        )
    }
    single { CloudSyncPoller(cloudSyncEngine = get()) }
    single {
        AccountSummarySource(
            cloudAvailability = get(),
            cloudAccountRepository = inject(),
            cloudSyncEngine = inject(),
            emailShownAtLastRun = get<SettingsManager>().getCloudShownEmail(),
            appScope = get(named("EndlessWorkScope"))
        )
    }
    viewModel {
        CloudAccountViewModel(
            cloudAccountRepository = get(),
            cloudSyncEngine = get(),
            cloudSyncScheduler = get(),
            selfHostConnectionState = get(),
            syncPairingState = get(),
            settingsManager = get(),
            syncNetworkRule = get()
        )
    }

    viewModel {
        SelfHostSetupViewModel(
            webDavSyncClient = get(),
            secureSyncKeyStorage = get(),
            keyDerivationManager = get(),
            vaultKeyLock = get(),
            selfHostSyncEngine = get(),
            selfHostSyncScheduler = get(),
            settingsManager = get(),
            foregroundSyncPoller = get(),
            selfHostConnectionState = get(),
            selfHostDisconnector = get(),
            syncNetworkRule = get()
        )
    }
}