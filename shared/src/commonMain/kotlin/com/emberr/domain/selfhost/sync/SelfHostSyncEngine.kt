// Syncs notes, lists and media with the user's own WebDAV server.
package com.emberr.domain.selfhost.sync

import com.emberr.core.coroutines.stopAndWait
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.room.dao.BlockDao
import com.emberr.data.local.room.dao.BlockMergeBaseDao
import com.emberr.data.local.room.dao.TaskOccurrenceChangeDao
import com.emberr.data.local.room.dao.CategoryDao
import com.emberr.data.local.room.dao.ChatSessionDao
import com.emberr.data.local.room.dao.FolderDao
import com.emberr.data.local.room.dao.NoteDao
import com.emberr.data.local.room.dao.PropertyTagDao
import com.emberr.data.local.room.dao.CustomPropertyDao
import com.emberr.data.local.room.dao.SelfHostDeletedApiConfigDao
import com.emberr.data.local.room.dao.SelfHostDeletedNoteDao
import com.emberr.data.local.room.dao.SpaceDao
import com.emberr.data.local.room.entity.ACCOUNT_SPACE_ID
import com.emberr.data.local.room.entity.TaskOccurrenceChangeEntity
import com.emberr.data.local.room.entity.BirthdayReminderSettingsEntity
import com.emberr.data.local.room.entity.CategoryEntity
import com.emberr.data.local.room.entity.InboxItemStateEntity
import com.emberr.data.local.room.entity.PluginSettingEntity
import com.emberr.domain.inbox.InboxItemStateStore
import com.emberr.domain.people.BirthdayReminderSettingsRepository
import com.emberr.domain.plugins.PluginSettingsRepository
import com.emberr.data.local.room.entity.PropertyTagEntity
import com.emberr.data.local.room.entity.CustomPropertyEntity
import com.emberr.data.local.room.entity.ChatSessionEntity
import com.emberr.data.local.room.entity.FolderEntity
import com.emberr.data.local.room.entity.NewItemDefaultEntity
import com.emberr.data.local.room.entity.NoteBlockEntity
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.data.local.room.entity.PLACEHOLDER_SPACE_UPDATED_AT
import com.emberr.data.local.room.entity.SpaceEntity
import com.emberr.domain.ai.chat.ChatSessionMerge
import com.emberr.domain.ai.external.AiSettingsRepository
import com.emberr.domain.ai.external.ExternalAiProvider
import com.emberr.domain.ai.external.ExternalAiProviderConfig
import com.emberr.domain.blockposition.byPositionThenBlockId
import com.emberr.domain.calendar.CalendarEventSyncPayload
import com.emberr.domain.calendar.NewItemDefaultsRepository
import com.emberr.domain.calendar.TaskToEventConverter
import com.emberr.domain.calendar.mergeCalendarEventSyncPayloads
import com.emberr.domain.canvas.CanvasRepository
import com.emberr.domain.credentials.CredentialVault
import com.emberr.domain.dataside.SyncMethodRule
import com.emberr.domain.model.BookmarkCategoryOrderBySpace
import com.emberr.domain.model.CredentialKey
import com.emberr.domain.model.FavoriteNoteOrderBySpace
import com.emberr.domain.repository.BookmarkCategoryOrderStore
import com.emberr.domain.repository.CalendarEventRepository
import com.emberr.domain.repository.CalendarTaskRepository
import com.emberr.domain.repository.FavoriteNoteOrderStore
import com.emberr.domain.model.NoteBlockSerializer
import com.emberr.domain.model.NoteContent
import com.emberr.domain.media.MediaReferenceIndex
import com.emberr.domain.repository.NoteRepository
import com.emberr.domain.selfhost.merge.NoteMergeHelper
import com.emberr.domain.sync.merge.basesByBlockId
import com.emberr.domain.sync.merge.rememberBlocksBothSidesHave
import com.emberr.domain.sync.merge.rememberOtherSideBlocks
import com.emberr.domain.selfhost.merge.mergeApiConfig
import com.emberr.domain.selfhost.merge.mergeCategories
import com.emberr.domain.selfhost.merge.mergeCustomProperties
import com.emberr.domain.selfhost.merge.mergeTaskOccurrenceChanges
import com.emberr.domain.selfhost.merge.mergeFolders
import com.emberr.domain.selfhost.merge.mergePropertyTags
import com.emberr.domain.selfhost.merge.mergeSpaces
import com.emberr.domain.space.SpaceRepository
import com.emberr.domain.selfhost.translation.EmbeddedBlockPayload
import com.emberr.domain.selfhost.translation.NoteJsonCompiler
import com.emberr.domain.selfhost.translation.NoteJsonParser
import com.emberr.domain.selfhost.translation.NotePayloadSyncException
import com.emberr.domain.selfhost.webdav.JsonDownloadIfChanged
import com.emberr.domain.selfhost.webdav.WEBDAV_REQUESTS_ALLOWED_AT_ONCE_PER_SERVER
import com.emberr.domain.selfhost.webdav.WebDavConfigurationException
import com.emberr.domain.selfhost.webdav.WebDavConflictException
import com.emberr.domain.selfhost.webdav.WebDavDecryptionException
import com.emberr.domain.selfhost.webdav.WebDavSyncClient
import com.emberr.domain.selfhost.webdav.WebDavSyncPaths
import com.emberr.domain.selfhost.webdav.isWeakETag
import com.emberr.domain.sync.MediaTransferPhase
import com.emberr.domain.sync.MediaTransferStatusBus
import com.emberr.domain.sync.SyncNetworkRule
import com.emberr.domain.sync.withNewerDetailsFrom
import com.emberr.domain.util.media.MediaStorageHelper
import com.emberr.domain.util.sync.withSyncCoordinatorWaitingAtMost
import com.emberr.database.EmberrDatabase
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlin.concurrent.Volatile
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import okio.ByteString.Companion.encodeUtf8

sealed class SelfHostSyncResult {
    data class Success(val notesSynced: Int, val conflicts: Int, val notesNotSynced: Int = 0) : SelfHostSyncResult()
    data class Failure(val cause: Throwable) : SelfHostSyncResult()
    data object AlreadyInProgress : SelfHostSyncResult()
    data object NotConfigured : SelfHostSyncResult()
    data object WaitingForAllowedNetwork : SelfHostSyncResult()
    data object Cancelled : SelfHostSyncResult()
}

private typealias RunEventMergeUnderSyncLock =
    suspend (mergeAndApply: suspend () -> CalendarEventSyncPayload) -> CalendarEventSyncPayload?

internal enum class ReconcileOutcome { SYNCED, CONFLICT_SKIPPED, LOCK_BUSY, UNCHANGED, BROKEN_NOTE }

internal suspend fun reconcileOrSkipBrokenNote(
    noteId: String,
    reconcile: suspend () -> ReconcileOutcome
): ReconcileOutcome =
    try {
        reconcile()
    } catch (cause: NotePayloadSyncException) {
        SelfHostSyncLog.e("TextSync: note=$noteId has broken content, skipping it this cycle", cause)
        ReconcileOutcome.BROKEN_NOTE
    } catch (cause: WebDavDecryptionException) {
        SelfHostSyncLog.e("TextSync: note=$noteId could not be decrypted, skipping it this cycle", cause)
        ReconcileOutcome.BROKEN_NOTE
    }

/** Syncs this device with the user's WebDAV server: notes, lists, settings and media. */
class SelfHostSyncEngine(
    private val webDavSyncClient: WebDavSyncClient,
    private val noteDao: NoteDao,
    private val blockDao: BlockDao,
    private val blockMergeBaseDao: BlockMergeBaseDao,
    private val folderDao: FolderDao,
    private val categoryDao: CategoryDao,
    private val propertyTagDao: PropertyTagDao,
    private val customPropertyDao: CustomPropertyDao,
    private val taskOccurrenceChangeDao: TaskOccurrenceChangeDao,
    private val spaceDao: SpaceDao,
    private val spaceRepository: SpaceRepository,
    private val settingsManager: SettingsManager,
    private val mediaStorageHelper: MediaStorageHelper,
    private val noteRepository: NoteRepository,
    private val calendarTaskRepository: CalendarTaskRepository,
    private val selfHostDeletedNoteDao: SelfHostDeletedNoteDao,
    private val chatSessionDao: ChatSessionDao,
    private val selfHostDeletedApiConfigDao: SelfHostDeletedApiConfigDao,
    private val aiSettingsRepository: AiSettingsRepository,
    lazyDatabase: Lazy<EmberrDatabase>,
    private val bookmarkCategoryOrderStore: BookmarkCategoryOrderStore,
    private val favoriteNoteOrderStore: FavoriteNoteOrderStore,
    private val mediaReferenceIndex: MediaReferenceIndex,
    private val canvasRepository: CanvasRepository,
    private val syncNetworkRule: SyncNetworkRule,
    private val credentialVault: CredentialVault,
    private val calendarEventRepository: CalendarEventRepository,
    private val taskToEventConverter: TaskToEventConverter,
    private val inboxItemStateStore: InboxItemStateStore,
    private val birthdayReminderSettingsRepository: BirthdayReminderSettingsRepository,
    private val pluginSettingsRepository: PluginSettingsRepository,
    private val newItemDefaultsRepository: NewItemDefaultsRepository,
    private val syncMethodRule: SyncMethodRule
) {

    private val database by lazyDatabase

    private val textSyncMutex = Mutex()
    private val mediaSyncMutex = Mutex()
    private val manifestWriteMutex = Mutex()
    private val listFileSyncMemory = ListFileSyncMemory()

    private class LastSeenManifest(val manifest: SelfHostManifest, val etag: String)

    @Volatile
    private var lastSeenManifest: LastSeenManifest? = null
    private val manifestJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val blockJson = Json { ignoreUnknownKeys = true }
    private val collectionJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val mediaRetryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncPassScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _noteSyncProgress = MutableStateFlow<SelfHostSyncProgress?>(null)
    val noteSyncProgress: StateFlow<SelfHostSyncProgress?> = _noteSyncProgress.asStateFlow()

    private val _imageSyncProgress = MutableStateFlow<SelfHostSyncProgress?>(null)
    val imageSyncProgress: StateFlow<SelfHostSyncProgress?> = _imageSyncProgress.asStateFlow()

    private val _lastSyncedAtMillis = MutableStateFlow(settingsManager.getSelfHostLastSyncTimestamp())
    val lastSyncedAtMillis: StateFlow<Long> = _lastSyncedAtMillis.asStateFlow()

    private val lastTextSyncProblem = MutableStateFlow<SelfHostSyncResult?>(null)
    private val lastMediaSyncProblem = MutableStateFlow<SelfHostSyncResult?>(null)
    val lastSyncProblem: Flow<SelfHostSyncResult?> =
        combine(lastTextSyncProblem, lastMediaSyncProblem) { textProblem, mediaProblem -> textProblem ?: mediaProblem }

    @Volatile
    var isPausedUntilAppRestart = false
        private set

    private companion object {
        const val MAX_MANIFEST_UPLOAD_RETRIES = 3
        const val MAX_NOTE_UPLOAD_RETRIES = 2
        const val PROGRESS_REPORT_STEP_BYTES = 256L * 1024
        const val MAX_EVENT_FILES_IN_FLIGHT = WEBDAV_REQUESTS_ALLOWED_AT_ONCE_PER_SERVER
        val SYNC_LOCK_MAX_WAIT = 10.seconds
        val LIST_FILE_PATHS = listOf(
            WebDavSyncPaths.SPACES_FILE,
            WebDavSyncPaths.FOLDERS_FILE,
            WebDavSyncPaths.CATEGORIES_FILE,
            WebDavSyncPaths.PROPERTY_TAGS_FILE,
            WebDavSyncPaths.CUSTOM_PROPERTIES_FILE,
            WebDavSyncPaths.TASK_OCCURRENCE_CHANGES_FILE,
            WebDavSyncPaths.API_CONFIGS_FILE,
            WebDavSyncPaths.BOOKMARK_CATEGORY_ORDER_FILE,
            WebDavSyncPaths.FAVORITE_NOTE_ORDER_FILE,
            WebDavSyncPaths.CREDENTIAL_KEYS_FILE,
            WebDavSyncPaths.INBOX_ITEM_STATES_FILE,
            WebDavSyncPaths.BIRTHDAY_REMINDER_SETTINGS_FILE,
            WebDavSyncPaths.PLUGIN_SETTINGS_FILE,
            WebDavSyncPaths.NEW_ITEM_DEFAULTS_FILE
        )
    }

    // wire this up in the app ui so let users know if any self host sync is pending
    suspend fun hasPendingLocalChanges(): Boolean =
        noteDao.getNotesNeedingSelfHostSync().isNotEmpty()

    val notesWaitingToSyncCount: Flow<Int> = noteDao.observeNotesNeedingSelfHostSyncCount()

    // textSyncMutex prevents two text syncs from overlapping, but doesn't block local editor saves.
    // To prevent saves from reading incomplete data mid-sync, we use `SyncCoordinator.mutex`
    // to lock each note individually inside `runSyncLocked`.
    suspend fun runSync(): SelfHostSyncResult {
        SelfHostSyncLog.d("runSync() called")
        if (!syncNetworkRule.isOnAllowedNetwork()) {
            SelfHostSyncLog.d("runSync() skipped, this network is not one the user picked for sync")
            return SelfHostSyncResult.WaitingForAllowedNetwork
        }
        return runAsCancellablePass {
            if (!textSyncMutex.tryLock()) {
                SelfHostSyncLog.d("runSync() skipped, a sync is already in progress")
                return@runAsCancellablePass SelfHostSyncResult.AlreadyInProgress
            }
            try {
                runSyncLocked()
            } finally {
                textSyncMutex.unlock()
            }
        }.also { result -> rememberProblemOf(result, lastTextSyncProblem) }
    }

    suspend fun runSyncAfterAnyRunningOne(): SelfHostSyncResult {
        SelfHostSyncLog.d("runSyncAfterAnyRunningOne() called")
        if (!syncNetworkRule.isOnAllowedNetwork()) {
            SelfHostSyncLog.d("runSyncAfterAnyRunningOne() skipped, this network is not one the user picked for sync")
            return SelfHostSyncResult.WaitingForAllowedNetwork
        }
        return runAsCancellablePass { textSyncMutex.withLock { runSyncLocked() } }
            .also { result -> rememberProblemOf(result, lastTextSyncProblem) }
    }

    suspend fun forgetServerSyncProgress() = textSyncMutex.withLock {
        listFileSyncMemory.forgetAll()
        lastSeenManifest = null
        noteDao.forgetSelfHostSyncProgressForAllNotes()
        settingsManager.saveSelfHostLastSyncTimestamp(0L)
        _lastSyncedAtMillis.value = 0L
        settingsManager.saveSelfHostSupportsETags(null)
        settingsManager.saveSelfHostManifestEtag(null)
    }

    suspend fun syncMedia(): SelfHostSyncResult {
        SelfHostSyncLog.d("syncMedia() called")
        if (!syncNetworkRule.isOnAllowedNetwork()) {
            SelfHostSyncLog.d("syncMedia() skipped, this network is not one the user picked for sync")
            return SelfHostSyncResult.WaitingForAllowedNetwork
        }
        return runAsCancellablePass {
            if (!mediaSyncMutex.tryLock()) {
                SelfHostSyncLog.d("syncMedia() skipped, a sync is already in progress")
                return@runAsCancellablePass SelfHostSyncResult.AlreadyInProgress
            }
            try {
                // Media sync only touches files on disk and the remote manifest, never note data, so it
                // doesn't need SyncCoordinator.mutex - mediaSyncMutex already prevents two media
                // passes from overlapping. Holding SyncCoordinator.mutex here would instead
                // freeze every local editor save for as long as a large attachment takes to transfer.
                syncMediaLocked()
            } finally {
                mediaSyncMutex.unlock()
            }
        }.also { result -> rememberProblemOf(result, lastMediaSyncProblem) }
    }

    suspend fun syncMediaAfterAnyRunningOne(): SelfHostSyncResult {
        SelfHostSyncLog.d("syncMediaAfterAnyRunningOne() called")
        if (!syncNetworkRule.isOnAllowedNetwork()) {
            SelfHostSyncLog.d("syncMediaAfterAnyRunningOne() skipped, this network is not one the user picked for sync")
            return SelfHostSyncResult.WaitingForAllowedNetwork
        }
        return runAsCancellablePass { mediaSyncMutex.withLock { syncMediaLocked() } }
            .also { result -> rememberProblemOf(result, lastMediaSyncProblem) }
    }

    fun pauseUntilAppRestart() {
        SelfHostSyncLog.d("Sync paused until the app restarts or the user taps Sync Now")
        isPausedUntilAppRestart = true
    }

    fun resumeAfterPause() {
        isPausedUntilAppRestart = false
    }

    /** Stops the running sync passes without waiting for them. */
    fun stopRunningSync() {
        SelfHostSyncLog.d("Stopping every running sync pass")
        syncPassScope.coroutineContext.cancelChildren()
    }

    /** Stops the sync passes and single file downloads, waits until they have stopped, and lets no other one start. */
    suspend fun stopForGood() {
        syncPassScope.stopAndWait()
        mediaRetryScope.stopAndWait()
    }

    private fun rememberProblemOf(result: SelfHostSyncResult, lastProblem: MutableStateFlow<SelfHostSyncResult?>) {
        when (result) {
            is SelfHostSyncResult.Failure -> lastProblem.value = result
            is SelfHostSyncResult.Success -> lastProblem.value = result.takeIf { it.notesNotSynced > 0 }
            else -> Unit
        }
    }

    /** Runs the pass in a job the user can stop, unless this data may not sync with the user's server. */
    private suspend fun runAsCancellablePass(pass: suspend () -> SelfHostSyncResult): SelfHostSyncResult {
        if (!syncMethodRule.lanAndSelfHostMaySync()) {
            SelfHostSyncLog.d("Sync pass skipped, Emberr Cloud syncs this data")
            return SelfHostSyncResult.NotConfigured
        }
        if (isPausedUntilAppRestart) {
            SelfHostSyncLog.d("Sync pass skipped, sync is paused after the user cancelled it")
            return SelfHostSyncResult.Cancelled
        }
        val passJob = syncPassScope.async { pass() }
        return try {
            passJob.await()
        } catch (cause: CancellationException) {
            currentCoroutineContext().ensureActive()
            SelfHostSyncLog.d("Sync pass was stopped")
            SelfHostSyncResult.Cancelled
        }
    }

    /** Downloads one missing file right away, independent of the sync locks so a tap never waits for a whole pass. */
    fun retryMediaDownload(fileName: String) {
        if (!syncMethodRule.lanAndSelfHostMaySync()) return
        val file = File(mediaStorageHelper.getAbsoluteMediaPath(fileName))
        if (file.exists()) return
        file.parentFile?.mkdirs()
        // Finds the file on the server and downloads it, showing its progress.
        mediaRetryScope.launch {
            MediaTransferStatusBus.markStarted(fileName, MediaTransferPhase.DOWNLOADING)
            var succeeded = false
            try {
                val entry = downloadManifest().entries.firstOrNull {
                    it.entryType == SelfHostEntryType.MEDIA && it.entryId == fileName && it.trashedAt == null
                }
                val sizeBytes = entry?.mediaSizeBytes
                if (sizeBytes != null) {
                    succeeded = webDavSyncClient.downloadMediaInPieces(fileName, sizeBytes, file)
                }
            } catch (cause: WebDavConfigurationException) {
                // Not configured - a normal, expected outcome when self-host isn't set up, not an error.
            } catch (cause: Exception) {
                SelfHostSyncLog.e("retryMediaDownload: $fileName failed: ${cause.message}", cause)
            } finally {
                MediaTransferStatusBus.markFinished(fileName, succeeded)
            }
        }
    }

    suspend fun runBaselineSync(): SelfHostSyncResult {
        SelfHostSyncLog.d("runBaselineSync() called")
        val textResult = runSync()

        if (textResult is SelfHostSyncResult.Success) {
            try {
                // Media sync only touches files on disk and the remote manifest, never note data,
                // so it doesn't need SyncCoordinator.mutex - holding it here would otherwise freeze
                // every local editor save for as long as a large attachment takes to transfer.
                when (val mediaResult = syncMedia()) {
                    is SelfHostSyncResult.Failure -> SelfHostSyncLog.e(
                        "runBaselineSync(): baseline media sync failed, will retry via background worker: ${mediaResult.cause.message}",
                        mediaResult.cause
                    )
                    else -> SelfHostSyncLog.d("runBaselineSync(): baseline media sync finished with $mediaResult")
                }
            } catch (cause: CancellationException) {
                throw cause
            } catch (cause: Exception) {
                SelfHostSyncLog.e(
                    "runBaselineSync(): baseline media sync threw unexpectedly, will retry via background worker",
                    cause
                )
            }
        } else {
            SelfHostSyncLog.d("runBaselineSync(): skipping baseline media sync, text sync did not succeed ($textResult)")
        }

        return textResult
    }

    private suspend fun syncMediaLocked(): SelfHostSyncResult {
        _imageSyncProgress.value = SelfHostSyncProgress()
        return try {
            webDavSyncClient.ensureRemoteLayoutExistsOnce()

            val manifest = downloadManifest()
            val manifestMediaEntries = manifest.entries.filter { it.entryType == SelfHostEntryType.MEDIA }
            val remoteMediaFileNames = manifestMediaEntries.map { it.entryId }.toSet()

            val referencedFileNames = collectReferencedMediaFileNames()
            // Check disk presence for all files tracked in the manifest.
            // This prevents re-downloading files that are already on disk but aren't
            // referenced by local note blocks yet.
            val existingLocalFileNames = (referencedFileNames + remoteMediaFileNames)
                .filterTo(mutableSetOf()) { fileExistsLocally(it) }

            SelfHostSyncLog.d(
                "MediaSync: ${referencedFileNames.size} media file(s) referenced locally, " +
                        "${existingLocalFileNames.size} actually present on disk, " +
                        "${remoteMediaFileNames.size} tracked on server"
            )

            val toUpload = existingLocalFileNames - remoteMediaFileNames
            val toDownload = mediaFilesToDownload(manifestMediaEntries, referencedFileNames, existingLocalFileNames)
            SelfHostSyncLog.d("MediaSync: ${toUpload.size} to upload, ${toDownload.size} to download")

            val mediaSizesByFileName = manifestMediaEntries.associate { it.entryId to it.mediaSizeBytes }
            val uploadSizesByFileName = toUpload.associateWith { File(mediaStorageHelper.getAbsoluteMediaPath(it)).length() }
            _imageSyncProgress.value = SelfHostSyncProgress(
                stage = SelfHostSyncStage.TRANSFERRING,
                toSend = uploadSizesByFileName.values.sum(),
                toReceive = toDownload.sumOf { mediaSizesByFileName[it] ?: 0L }
            )

            var uploadedCount = 0
            var failedCount = 0
            val successfullyUploaded = mutableMapOf<String, Long>()
            var bytesOfFinishedUploads = 0L

            for (fileName in toUpload) {
                val file = File(mediaStorageHelper.getAbsoluteMediaPath(fileName))
                if (!file.exists()) {
                    failedCount++
                    SelfHostSyncLog.e("MediaSync Error: local file missing for $fileName at path=${file.path}")
                    continue
                }
                // Publishes to the same MediaTransferStatusBus the LAN sync path uses, so a note's
                // Image/Document/Audio block shows a real "downloading"/"failed" state regardless of
                // which sync mechanism (LAN or self-host) is actually fetching its attachment.
                MediaTransferStatusBus.markStarted(fileName, MediaTransferPhase.UPLOADING)
                var uploadSucceeded = false
                try {
                    successfullyUploaded[fileName] = webDavSyncClient.uploadMediaInPieces(fileName, file) { bytesDoneForFile ->
                        reportImageBytesSent(bytesOfFinishedUploads + bytesDoneForFile)
                    }
                    uploadSucceeded = true
                    uploadedCount++
                    SelfHostSyncLog.d("MediaSync: uploaded $fileName (${file.length()} bytes)")
                } catch (cause: CancellationException) {
                    MediaTransferStatusBus.markDeferred(fileName)
                    throw cause
                } catch (cause: Exception) {
                    failedCount++
                    SelfHostSyncLog.e("MediaSync Error: failed to upload $fileName: ${cause.message}", cause)
                }
                MediaTransferStatusBus.markFinished(fileName, uploadSucceeded)
                bytesOfFinishedUploads += uploadSizesByFileName.getValue(fileName)
                reportImageBytesSent(bytesOfFinishedUploads)
            }

            var downloadedCount = 0
            val missingOnServer = mutableSetOf<String>()
            var bytesOfFinishedDownloads = 0L
            for (fileName in toDownload) {
                val sizeBytes = mediaSizesByFileName[fileName]
                if (sizeBytes == null) {
                    failedCount++
                    SelfHostSyncLog.e("MediaSync Error: $fileName has no size in the manifest, skipping")
                    continue
                }
                SelfHostSyncLog.d("MediaSync: Downloading missing local file $fileName")
                val file = File(mediaStorageHelper.getAbsoluteMediaPath(fileName))
                file.parentFile?.mkdirs()
                MediaTransferStatusBus.markStarted(fileName, MediaTransferPhase.DOWNLOADING)
                var downloadSucceeded = false
                try {
                    val downloaded = webDavSyncClient.downloadMediaInPieces(fileName, sizeBytes, file) { bytesDoneForFile ->
                        reportImageBytesReceived(bytesOfFinishedDownloads + bytesDoneForFile)
                    }
                    if (!downloaded) {
                        missingOnServer += fileName
                        SelfHostSyncLog.e(
                            "MediaSync: $fileName is listed in the manifest but missing on the server, " +
                                    "removing it from the list so a device with a copy uploads it again"
                        )
                    } else {
                        downloadSucceeded = true
                        downloadedCount++
                        SelfHostSyncLog.d("MediaSync: downloaded $fileName (${file.length()} bytes)")
                    }
                } catch (cause: CancellationException) {
                    MediaTransferStatusBus.markDeferred(fileName)
                    throw cause
                } catch (cause: Exception) {
                    failedCount++
                    SelfHostSyncLog.e("MediaSync Error: failed to download $fileName: ${cause.message}", cause)
                }
                MediaTransferStatusBus.markFinished(fileName, downloadSucceeded)
                bytesOfFinishedDownloads += sizeBytes
                reportImageBytesReceived(bytesOfFinishedDownloads)
            }

            _imageSyncProgress.update { it?.copy(stage = SelfHostSyncStage.FINISHING) }
            val nowMs = Clock.System.now().toEpochMilliseconds()
            val decisions = decideMediaCleanup(
                mediaEntries = manifestMediaEntries,
                claimedFileNames = mediaClaimedByLiveNotes(manifest.entries) + referencedFileNames,
                nowMs = nowMs
            )
            val changes = carryOutMediaCleanup(decisions).copy(
                newlyUploaded = successfullyUploaded,
                missingOnServer = missingOnServer
            )
            val abandonedUploadsDeleted = deleteAbandonedUploads(
                finishedFileNames = remoteMediaFileNames,
                fileNamesUploadedThisRun = toUpload,
                nowMs = nowMs
            )

            manifestWriteMutex.withLock {
                val (latestManifest, latestManifestEtag) = downloadManifestWithEtag()
                uploadMediaManifestEntries(latestManifest, changes, referencedFileNames, latestManifestEtag)
            }

            SelfHostSyncLog.d(
                "MediaSync: complete, uploaded=$uploadedCount downloaded=$downloadedCount " +
                        "movedToTrash=${changes.movedToTrash.size} restoredFromTrash=${changes.restoredFromTrash.size} " +
                        "goneFromServer=${changes.goneFromServer.size} missingOnServer=${missingOnServer.size} " +
                        "abandonedUploadsDeleted=$abandonedUploadsDeleted " +
                        "failed=$failedCount"
            )
            SelfHostSyncResult.Success(notesSynced = uploadedCount + downloadedCount, conflicts = failedCount)
        } catch (cause: WebDavConfigurationException) {
            SelfHostSyncLog.d("MediaSync: not configured (${cause.message})")
            SelfHostSyncResult.NotConfigured
        } catch (cause: CancellationException) {
            throw cause
        } catch (cause: Exception) {
            SelfHostSyncLog.e("MediaSync: sync failed with ${cause::class.simpleName}", cause)
            SelfHostSyncResult.Failure(cause)
        } finally {
            _imageSyncProgress.value = null
        }
    }

    private fun reportImageBytesSent(bytesSent: Long) {
        _imageSyncProgress.update { progress ->
            if (progress == null || !isWorthReporting(progress.sent, bytesSent, progress.toSend)) progress
            else progress.copy(sent = bytesSent)
        }
    }

    private fun reportImageBytesReceived(bytesReceived: Long) {
        _imageSyncProgress.update { progress ->
            if (progress == null || !isWorthReporting(progress.received, bytesReceived, progress.toReceive)) progress
            else progress.copy(received = bytesReceived)
        }
    }

    private fun isWorthReporting(reportedBytes: Long, newBytes: Long, totalBytes: Long): Boolean =
        newBytes > reportedBytes &&
            (newBytes - reportedBytes >= PROGRESS_REPORT_STEP_BYTES || newBytes >= totalBytes)

    private fun fileExistsLocally(fileName: String): Boolean {
        return try {
            File(mediaStorageHelper.getAbsoluteMediaPath(fileName)).exists()
        } catch (cause: Exception) {
            SelfHostSyncLog.e("MediaSync: could not check local existence for $fileName", cause)
            false
        }
    }

    private suspend fun collectReferencedMediaFileNames(): Set<String> {
        val fileNames = mediaReferenceIndex.loadReferencedFileNames()
        SelfHostSyncLog.d("MediaSync: ${fileNames.size} distinct media file(s) referenced")
        return fileNames
    }

    private suspend fun carryOutMediaCleanup(decisions: MediaCleanupDecisions): MediaChangesThisRun {
        val movedToTrash = mutableSetOf<String>()
        val restoredFromTrash = mutableSetOf<String>()
        val goneFromServer = mutableSetOf<String>()

        for (fileName in decisions.filesToMoveToTrash) {
            try {
                webDavSyncClient.moveFile(WebDavSyncPaths.mediaFolderPath(fileName), WebDavSyncPaths.trashedMediaFolderPath(fileName))
                movedToTrash += fileName
                SelfHostSyncLog.d("MediaSync: moved $fileName to the server trash, no note has used it for a day")
            } catch (cause: CancellationException) {
                throw cause
            } catch (cause: Exception) {
                SelfHostSyncLog.e("MediaSync Error: failed to move $fileName to the server trash: ${cause.message}", cause)
            }
        }

        for (fileName in decisions.filesToRestoreFromTrash) {
            try {
                val movedBack = webDavSyncClient.moveFile(
                    WebDavSyncPaths.trashedMediaFolderPath(fileName),
                    WebDavSyncPaths.mediaFolderPath(fileName)
                )
                if (movedBack || webDavSyncClient.fileExists(WebDavSyncPaths.mediaFolderPath(fileName))) {
                    restoredFromTrash += fileName
                    SelfHostSyncLog.d("MediaSync: restored $fileName from the server trash, a note uses it again")
                } else {
                    goneFromServer += fileName
                    SelfHostSyncLog.e("MediaSync: $fileName is used again but is no longer on the server, a device with a copy will upload it")
                }
            } catch (cause: CancellationException) {
                throw cause
            } catch (cause: Exception) {
                SelfHostSyncLog.e("MediaSync Error: failed to restore $fileName from the server trash: ${cause.message}", cause)
            }
        }

        for (fileName in decisions.filesToEmptyFromTrash) {
            try {
                webDavSyncClient.deleteFile(WebDavSyncPaths.trashedMediaFolderPath(fileName))
                goneFromServer += fileName
                SelfHostSyncLog.d("MediaSync: emptied $fileName from the server trash after 7 days")
            } catch (cause: CancellationException) {
                throw cause
            } catch (cause: Exception) {
                SelfHostSyncLog.e("MediaSync Error: failed to empty $fileName from the server trash: ${cause.message}", cause)
            }
        }

        return MediaChangesThisRun(
            movedToTrash = movedToTrash,
            restoredFromTrash = restoredFromTrash,
            goneFromServer = goneFromServer
        )
    }

    private suspend fun deleteAbandonedUploads(
        finishedFileNames: Set<String>,
        fileNamesUploadedThisRun: Set<String>,
        nowMs: Long
    ): Int {
        var deletedCount = 0
        val unfinishedUploadFileNames = try {
            webDavSyncClient.listDirectory(WebDavSyncPaths.MEDIA_DIR)
                .filter { it.isCollection }
                .mapNotNull { WebDavSyncPaths.mediaIdFromFolderName(WebDavSyncPaths.lastPathSegment(it.href)) }
                .filter { it !in finishedFileNames && it !in fileNamesUploadedThisRun }
        } catch (cause: CancellationException) {
            throw cause
        } catch (cause: Exception) {
            SelfHostSyncLog.e("MediaSync Error: failed to list the media folder to find unfinished uploads: ${cause.message}", cause)
            return 0
        }

        for (fileName in unfinishedUploadFileNames) {
            try {
                val folderPath = WebDavSyncPaths.mediaFolderPath(fileName)
                val lastProgressAtMs = lastUploadProgressAt(webDavSyncClient.listDirectory(folderPath))
                if (isAbandonedUpload(lastProgressAtMs, nowMs)) {
                    webDavSyncClient.deleteFile(folderPath)
                    deletedCount++
                    SelfHostSyncLog.d("MediaSync: deleted the unfinished upload of $fileName, no new piece arrived for 7 days")
                }
            } catch (cause: CancellationException) {
                throw cause
            } catch (cause: Exception) {
                SelfHostSyncLog.e("MediaSync Error: failed to check the unfinished upload of $fileName: ${cause.message}", cause)
            }
        }
        return deletedCount
    }

    private suspend fun uploadMediaManifestEntries(
        previousManifest: SelfHostManifest,
        changes: MediaChangesThisRun,
        referencedFileNames: Set<String>,
        previousManifestEtag: String? = null,
        attempt: Int = 0
    ) {
        val nonMediaEntries = previousManifest.entries.filter { it.entryType != SelfHostEntryType.MEDIA }
        val mediaEntries = updatedMediaEntries(
            mediaEntries = previousManifest.entries.filter { it.entryType == SelfHostEntryType.MEDIA },
            claimedFileNames = mediaClaimedByLiveNotes(previousManifest.entries) + referencedFileNames,
            changes = changes,
            nowMs = Clock.System.now().toEpochMilliseconds()
        )
        val newManifest = SelfHostManifest(entries = nonMediaEntries + mediaEntries)
        if (newManifest.isAlreadySavedAs(previousManifest)) {
            SelfHostSyncLog.d("MediaSync: manifest unchanged, not uploading it")
            return
        }

        try {
            val uploadedEtag = webDavSyncClient.uploadEncryptedJson(
                WebDavSyncPaths.MANIFEST_FILE,
                manifestJson.encodeToString(SelfHostManifest.serializer(), newManifest),
                previousManifestEtag
            )
            rememberManifest(newManifest, uploadedEtag)
        } catch (cause: WebDavConflictException) {
            if (attempt >= MAX_MANIFEST_UPLOAD_RETRIES) throw cause
            val (freshManifest, freshEtag) = downloadManifestWithEtag()
            uploadMediaManifestEntries(freshManifest, changes, referencedFileNames, freshEtag, attempt + 1)
        }
    }

    /** Runs one text sync with the server: spaces and notes, each list and settings file, then chats and calendar events. */
    private suspend fun runSyncLocked(): SelfHostSyncResult {
        noteRepository.waitUntilDailyNotesAreInAccount()
        _noteSyncProgress.value = SelfHostSyncProgress()
        return try {
            webDavSyncClient.ensureRemoteLayoutExistsOnce()

            try {
                val dedupedCount = noteRepository.dedupeDuplicateDailyNotes()
                if (dedupedCount > 0) {
                    SelfHostSyncLog.d("TextSync: deduped $dedupedCount duplicate daily note row(s) left over from earlier syncs")
                }
            } catch (cause: CancellationException) {
                throw cause
            } catch (cause: Exception) {
                SelfHostSyncLog.e("TextSync: dedupeDuplicateDailyNotes failed, continuing sync anyway", cause)
            }

            try {
                val deletedCount = noteRepository.deleteDailyNotesLeftEmpty()
                if (deletedCount > 0) {
                    SelfHostSyncLog.d("TextSync: deleted $deletedCount daily note(s) left empty")
                }
            } catch (cause: CancellationException) {
                throw cause
            } catch (cause: Exception) {
                SelfHostSyncLog.e("TextSync: deleteDailyNotesLeftEmpty failed, continuing sync anyway", cause)
            }

            val syncStartTimestamp = Clock.System.now().toEpochMilliseconds()
            val fileStatesOnServer = readListFileStatesOnServer()
            listFileSyncMemory.startPass(fileStatesOnServer)
            val manifest = downloadManifestUnlessListedUnchanged(fileStatesOnServer[WebDavSyncPaths.MANIFEST_FILE])

            // Sync candidacy is determined per note using its `selfHostSyncedAt` value.
            // If a local row doesn't exist (e.g., a new note or wiped data), it defaults to 0
            // and safely syncs as a new entry.
            val remoteTextEntries = manifest.entries.filter {
                it.entryType == SelfHostEntryType.NOTE || it.entryType == SelfHostEntryType.DAILY
            }
            val localRowsByNoteId = noteDao
                .getNotesByIdsIncludingTemplates(
                    remoteTextEntries.filterNot { it.entryType == SelfHostEntryType.DAILY }.map { it.entryId }
                )
                .associateBy { it.noteId }
            val localDailyRowsByEntryId = noteDao.getAllDailyNoteMetadataAcrossSpaces()
                .filter { it.dateString != null }
                .associateBy { dailyManifestEntryId(it.spaceId, it.dateString.orEmpty()) }

            fun localRowForEntry(entry: SelfHostManifestEntry): NoteMetadataEntity? =
                if (entry.entryType == SelfHostEntryType.DAILY) {
                    localDailyRowsByEntryId[entry.entryId]
                } else {
                    localRowsByNoteId[entry.entryId]
                }

            val localDeletedAtByEntryId = selfHostDeletedNoteDao.getAllTombstones()
                .associate { tombstone -> manifestEntryForTombstone(tombstone).entryId to tombstone.deletedAt }

            val remoteChangedEntries = serverEntriesToPull(remoteTextEntries, ::localRowForEntry, localDeletedAtByEntryId)

            val candidates = LinkedHashMap<String, SelfHostManifestEntry?>()
            remoteChangedEntries.forEach { entry ->
                candidates[localRowForEntry(entry)?.noteId ?: entry.entryId] = entry
            }
            val localChangedNotes = noteDao.getNotesNeedingSelfHostSync()
            localChangedNotes.forEach { note ->
                if (!candidates.containsKey(note.noteId)) candidates[note.noteId] = null
            }

            SelfHostSyncLog.d(
                "TextSync: remoteChanged=${remoteChangedEntries.size}, localChanged=${localChangedNotes.size}, " +
                        "candidates=${candidates.size}"
            )
            _noteSyncProgress.value = SelfHostSyncProgress(
                stage = SelfHostSyncStage.TRANSFERRING,
                toSend = candidates.values.count { it == null }.toLong(),
                toReceive = candidates.values.count { it != null }.toLong()
            )

            var syncLockWaitForThisRun = SYNC_LOCK_MAX_WAIT
            suspend fun <T> withSyncLock(block: suspend () -> T): T? =
                withSyncCoordinatorWaitingAtMost(syncLockWaitForThisRun, block)
                    .also { result -> if (result == null) syncLockWaitForThisRun = Duration.ZERO }

            reconcileCredentialKeys()
            if (withSyncLock { reconcileSpaces() } == null) {
                SelfHostSyncLog.d("TextSync: spaces skipped this cycle, SyncCoordinator.mutex busy - will retry next trigger")
            }

            var syncedCount = 0
            var conflictCount = 0
            var skippedBusyCount = 0
            var brokenNoteCount = 0
            val noteIdsStillWaitingToUpload = mutableSetOf<String>()
            val noteIdsSyncedThisPass = mutableSetOf<String>()
            val oldSpaceDailyEntryIdsNotPulled = mutableSetOf<String>()

            suspend fun reconcileCandidate(
                noteId: String,
                remoteEntry: SelfHostManifestEntry?
            ) {
                // Lock each note individually for reconciliation.
                val outcome = reconcileOrSkipBrokenNote(noteId) {
                    withSyncLock {
                        reconcileNoteRetryingUploadConflicts(noteId, remoteEntry)
                    } ?: run {
                        SelfHostSyncLog.d("TextSync: note=$noteId skipped this cycle, SyncCoordinator.mutex busy - will retry next trigger")
                        ReconcileOutcome.LOCK_BUSY
                    }
                }
                SelfHostSyncLog.d("TextSync: note=$noteId outcome=$outcome")
                when (outcome) {
                    ReconcileOutcome.SYNCED -> {
                        syncedCount++
                        noteIdsSyncedThisPass += noteId
                        noteIdsStillWaitingToUpload -= noteId
                    }
                    ReconcileOutcome.CONFLICT_SKIPPED -> { conflictCount++; noteIdsStillWaitingToUpload += noteId }
                    ReconcileOutcome.LOCK_BUSY -> { skippedBusyCount++; noteIdsStillWaitingToUpload += noteId }
                    ReconcileOutcome.UNCHANGED -> Unit
                    ReconcileOutcome.BROKEN_NOTE -> { brokenNoteCount++; noteIdsStillWaitingToUpload += noteId }
                }
                val wasPulled = outcome == ReconcileOutcome.SYNCED || outcome == ReconcileOutcome.UNCHANGED
                if (remoteEntry != null && isLiveOldSpaceDailyEntry(remoteEntry) && !wasPulled) {
                    oldSpaceDailyEntryIdsNotPulled += remoteEntry.entryId
                }
                _noteSyncProgress.update { progress ->
                    when {
                        progress == null -> null
                        remoteEntry == null -> progress.copy(sent = progress.sent + 1)
                        else -> progress.copy(received = progress.received + 1)
                    }
                }
            }

            for ((noteId, remoteEntry) in candidates) {
                reconcileCandidate(noteId, remoteEntry)
            }
            _noteSyncProgress.update { it?.copy(stage = SelfHostSyncStage.FINISHING) }

            if (withSyncLock { reconcileFolders() } == null) {
                SelfHostSyncLog.d("TextSync: folders skipped this cycle, SyncCoordinator.mutex busy - will retry next trigger")
            }
            if (withSyncLock { reconcileCategories() } == null) {
                SelfHostSyncLog.d("TextSync: categories skipped this cycle, SyncCoordinator.mutex busy - will retry next trigger")
            }
            if (withSyncLock { reconcilePropertyTags() } == null) {
                SelfHostSyncLog.d("TextSync: property tags skipped this cycle, SyncCoordinator.mutex busy - will retry next trigger")
            }
            if (withSyncLock { reconcileCustomProperties() } == null) {
                SelfHostSyncLog.d("TextSync: custom properties skipped this cycle, SyncCoordinator.mutex busy - will retry next trigger")
            }
            if (withSyncLock { reconcileTaskOccurrenceChanges() } == null) {
                SelfHostSyncLog.d("TextSync: task occurrence changes skipped this cycle, SyncCoordinator.mutex busy - will retry next trigger")
            }
            if (withSyncLock { reconcileApiConfigs() } == null) {
                SelfHostSyncLog.d("TextSync: api configs skipped this cycle, SyncCoordinator.mutex busy - will retry next trigger")
            }
            if (withSyncLock { reconcileBookmarkCategoryOrder() } == null) {
                SelfHostSyncLog.d("TextSync: bookmark category order skipped this cycle, SyncCoordinator.mutex busy - will retry next trigger")
            }
            if (withSyncLock { reconcileFavoriteNoteOrder() } == null) {
                SelfHostSyncLog.d("TextSync: favorite note order skipped this cycle, SyncCoordinator.mutex busy - will retry next trigger")
            }
            if (withSyncLock { reconcileInboxItemStates() } == null) {
                SelfHostSyncLog.d("TextSync: inbox item states skipped this cycle, SyncCoordinator.mutex busy - will retry next trigger")
            }
            if (withSyncLock { reconcileBirthdayReminderSettings() } == null) {
                SelfHostSyncLog.d("TextSync: birthday reminder settings skipped this cycle, SyncCoordinator.mutex busy - will retry next trigger")
            }
            if (withSyncLock { reconcilePluginSettings() } == null) {
                SelfHostSyncLog.d("TextSync: plugin settings skipped this cycle, SyncCoordinator.mutex busy - will retry next trigger")
            }
            if (withSyncLock { reconcileNewItemDefaults() } == null) {
                SelfHostSyncLog.d("TextSync: defaults for new items skipped this cycle, SyncCoordinator.mutex busy - will retry next trigger")
            }
            val chatSessionEntries = withSyncLock { reconcileChatSessions(manifest) } ?: run {
                SelfHostSyncLog.d("TextSync: chat sessions skipped this cycle, SyncCoordinator.mutex busy - will retry next trigger")
                manifest.entries.filter { it.entryType == SelfHostEntryType.CHAT_SESSION }
            }
            val accountMerge = try {
                withSyncLock { noteRepository.mergeDailyNotesAndCategoriesIntoAccountWhileSyncLockHeld() }.also { merge ->
                    if (merge == null) SelfHostSyncLog.d("TextSync: account merge skipped this cycle, SyncCoordinator.mutex busy - will retry next trigger")
                }
            } catch (cause: CancellationException) {
                throw cause
            } catch (cause: Exception) {
                SelfHostSyncLog.e("TextSync: merging daily notes and categories into the account space failed, will retry next cycle", cause)
                null
            }
            taskToEventConverter.convertImportedTasks()
            calendarTaskRepository.moveFirstDayDoneStateOntoTaskBlocks()
            val calendarEventEntries = reconcileCalendarEvents(manifest) { mergeAndApply -> withSyncLock(mergeAndApply) }
            if (accountMerge?.categoriesChanged == true && withSyncLock { reconcileCategories() } == null) {
                SelfHostSyncLog.d("TextSync: merged categories skipped this cycle, SyncCoordinator.mutex busy - will retry next trigger")
            }

            val dailyEntriesOnServerById = remoteTextEntries
                .filter { it.entryType == SelfHostEntryType.DAILY }
                .associateBy { it.entryId }
            val datesMergedFromOldSpaceDailyFiles = remoteChangedEntries
                .filter { isLiveOldSpaceDailyEntry(it) && it.entryId !in oldSpaceDailyEntryIdsNotPulled }
                .mapNotNullTo(HashSet()) { it.dateString }
            val serverEntryByAccountDailyNoteIdToUpload = noteDao.getAllDailyNoteMetadata(ACCOUNT_SPACE_ID)
                .filter { note ->
                    val isMissingOnServer = manifestEntryIdFor(note) !in dailyEntriesOnServerById
                    note.dateString in accountMerge?.changedDailyNoteDates.orEmpty() ||
                        note.dateString in datesMergedFromOldSpaceDailyFiles ||
                        (isMissingOnServer && note.noteId !in noteIdsSyncedThisPass)
                }
                .associate { note -> note.noteId to dailyEntriesOnServerById[manifestEntryIdFor(note)]?.takeUnless { it.isDeleted } }
            val noteEntriesOnServerById = remoteTextEntries
                .filter { it.entryType == SelfHostEntryType.NOTE }
                .associateBy { it.entryId }
            val serverEntryBySubNoteIdMovedToAccount = accountMerge?.movedSubNoteIds.orEmpty()
                .associateWith { noteId -> noteEntriesOnServerById[noteId]?.takeUnless { it.isDeleted } }
            val serverEntryByNoteIdToUploadAfterMerge = serverEntryByAccountDailyNoteIdToUpload + serverEntryBySubNoteIdMovedToAccount
            if (serverEntryByNoteIdToUploadAfterMerge.isNotEmpty()) {
                _noteSyncProgress.update { progress ->
                    progress?.copy(
                        stage = SelfHostSyncStage.TRANSFERRING,
                        toSend = progress.toSend + serverEntryByNoteIdToUploadAfterMerge.values.count { it == null },
                        toReceive = progress.toReceive + serverEntryByNoteIdToUploadAfterMerge.values.count { it != null }
                    )
                }
                for ((noteId, serverEntry) in serverEntryByNoteIdToUploadAfterMerge) {
                    reconcileCandidate(noteId, serverEntry)
                }
                _noteSyncProgress.update { it?.copy(stage = SelfHostSyncStage.FINISHING) }
            }

            val oldSpaceDailyVersionsMergedHere = deleteOldSpaceDailyFilesMergedHere(
                oldSpaceDailyEntries = remoteTextEntries.filter { isLiveOldSpaceDailyEntry(it) },
                entryIdsNotMergedHere = oldSpaceDailyEntryIdsNotPulled +
                    noteDao.getAllDailyNoteMetadataAcrossSpaces()
                        .filter { it.spaceId != ACCOUNT_SPACE_ID }
                        .map { manifestEntryIdFor(it) },
                datesStillWaitingToUpload = noteDao.getAllDailyNoteMetadata(ACCOUNT_SPACE_ID)
                    .filter { it.noteId in noteIdsStillWaitingToUpload }
                    .mapNotNullTo(HashSet()) { it.dateString }
            )

            // Always publish the manifest, even if some individual notes had conflicts.
            // Conflicted notes retain their downloaded state until locally resolved and pushed.
            // This runs without locks to read a fresh, unlocked database snapshot.
            manifestWriteMutex.withLock {
                val (latestManifest, latestManifestEtag) = downloadManifestWithEtag()
                uploadManifest(
                    previousManifest = latestManifest,
                    noteIdsStillWaitingToUpload = noteIdsStillWaitingToUpload,
                    chatSessionEntries = chatSessionEntries,
                    calendarEventEntries = calendarEventEntries,
                    oldSpaceDailyVersionsMergedHere = oldSpaceDailyVersionsMergedHere,
                    previousManifestEtag = latestManifestEtag
                )
            }

            // Update the global last sync timestamp purely for UI and polling checks.
            // It's safe to advance this even if some notes had conflicts.
            settingsManager.saveSelfHostLastSyncTimestamp(syncStartTimestamp)
            _lastSyncedAtMillis.value = syncStartTimestamp

            SelfHostSyncLog.d(
                "TextSync: complete, synced=$syncedCount conflicts=$conflictCount skippedBusy=$skippedBusyCount " +
                        "broken=$brokenNoteCount"
            )
            SelfHostSyncResult.Success(
                notesSynced = syncedCount,
                conflicts = conflictCount,
                notesNotSynced = brokenNoteCount + conflictCount
            )
        } catch (cause: WebDavConfigurationException) {
            SelfHostSyncLog.d("TextSync: not configured (${cause.message})")
            SelfHostSyncResult.NotConfigured
        } catch (cause: CancellationException) {
            throw cause
        } catch (cause: Exception) {
            SelfHostSyncLog.e("TextSync: sync failed with ${cause::class.simpleName}", cause)
            SelfHostSyncResult.Failure(cause)
        } finally {
            _noteSyncProgress.value = null
        }
    }

    private suspend fun deleteOldSpaceDailyFilesMergedHere(
        oldSpaceDailyEntries: List<SelfHostManifestEntry>,
        entryIdsNotMergedHere: Set<String>,
        datesStillWaitingToUpload: Set<String>
    ): Map<String, Long> {
        val deletedVersionsByEntryId = mutableMapOf<String, Long>()
        for (entry in oldSpaceDailyEntries) {
            val dateString = entry.dateString ?: continue
            if (entry.entryId in entryIdsNotMergedHere || dateString in datesStillWaitingToUpload) continue
            try {
                webDavSyncClient.deleteFile(WebDavSyncPaths.dailyPath(entry.spaceId, dateString))
                deletedVersionsByEntryId[entry.entryId] = entry.updatedAt
                SelfHostSyncLog.d("TextSync: ${entry.entryId} is merged into the account daily note, deleted its old file")
            } catch (cause: CancellationException) {
                throw cause
            } catch (cause: Exception) {
                SelfHostSyncLog.e("TextSync: failed to delete the old daily file ${entry.entryId}, will retry next cycle", cause)
            }
        }
        return deletedVersionsByEntryId
    }

    private suspend fun readListFileStatesOnServer(): Map<String, String> =
        try {
            listFileStatesOnServer(
                webDavSyncClient.listDirectory(WebDavSyncPaths.ROOT),
                LIST_FILE_PATHS + WebDavSyncPaths.MANIFEST_FILE
            )
        } catch (cause: CancellationException) {
            throw cause
        } catch (cause: Exception) {
            SelfHostSyncLog.e("TextSync: could not list the sync folder, checking every list file this pass", cause)
            emptyMap()
        }

    private suspend fun reconcileSpaces() {
        try {
            val localSpaces = spaceDao.getSpacesModifiedSince(PLACEHOLDER_SPACE_UPDATED_AT)
            if (listFileSyncMemory.isAlreadyInSync(WebDavSyncPaths.SPACES_FILE, localSpaces.toSet())) {
                SelfHostSyncLog.d("SpaceSync: unchanged on this device and the server, skipped")
                return
            }
            val remoteJsonWithEtag = webDavSyncClient.downloadAndDecryptJsonWithEtag(WebDavSyncPaths.SPACES_FILE)
            val remoteJson = remoteJsonWithEtag?.first
            val remoteSpaces = remoteJson
                ?.let { collectionJson.decodeFromString(ListSerializer(SpaceEntity.serializer()), it) }
                .orEmpty()

            val mergedList = mergeSpaces(localSpaces, remoteSpaces)
            mergedList.forEach { spaceDao.insertOrUpdateSpace(it) }
            spaceRepository.moveActiveSpaceIfItNoLongerExists()

            val needsUpload = mergedList.toSet() != remoteSpaces.toSet()
            if (needsUpload) {
                webDavSyncClient.uploadEncryptedJson(
                    WebDavSyncPaths.SPACES_FILE,
                    collectionJson.encodeToString(ListSerializer(SpaceEntity.serializer()), mergedList),
                    remoteJsonWithEtag?.second
                )
            }
            listFileSyncMemory.rememberIfNothingChanged(
                path = WebDavSyncPaths.SPACES_FILE,
                downloaded = remoteJsonWithEtag,
                localState = localSpaces.toSet(),
                changedNothing = !needsUpload && mergedList.toSet() == localSpaces.toSet()
            )
            SelfHostSyncLog.d("SpaceSync: complete, ${mergedList.size} space(s) reconciled")
        } catch (cause: WebDavConflictException) {
            SelfHostSyncLog.d("SpaceSync: remote spaces.json changed concurrently, will retry next cycle")
        } catch (cause: CancellationException) {
            throw cause
        } catch (cause: Exception) {
            SelfHostSyncLog.e("SpaceSync: failed to sync spaces: ${cause.message}", cause)
        }
    }

    // Folders and categories sync as single encrypted JSON files since they are small.
    // We merge them entity-by-entity using a "last-write-wins" approach based on updatedAt.
    private suspend fun reconcileFolders() {
        try {
            val localFolders = folderDao.getFoldersModifiedSince(0L)
            if (listFileSyncMemory.isAlreadyInSync(WebDavSyncPaths.FOLDERS_FILE, localFolders.toSet())) {
                SelfHostSyncLog.d("FolderSync: unchanged on this device and the server, skipped")
                return
            }
            val remoteJsonWithEtag = webDavSyncClient.downloadAndDecryptJsonWithEtag(WebDavSyncPaths.FOLDERS_FILE)
            val remoteJson = remoteJsonWithEtag?.first
            val remoteFolders = remoteJson
                ?.let { collectionJson.decodeFromString(ListSerializer(FolderEntity.serializer()), it) }
                .orEmpty()

            val mergedList = mergeFolders(localFolders, remoteFolders)
            mergedList.forEach { spaceRepository.ensureSpaceExists(it.spaceId) }
            mergedList.forEach { folderDao.insertFolder(it) }

            val needsUpload = mergedList.toSet() != remoteFolders.toSet()
            if (needsUpload) {
                webDavSyncClient.uploadEncryptedJson(
                    WebDavSyncPaths.FOLDERS_FILE,
                    collectionJson.encodeToString(ListSerializer(FolderEntity.serializer()), mergedList),
                    remoteJsonWithEtag?.second
                )
            }
            listFileSyncMemory.rememberIfNothingChanged(
                path = WebDavSyncPaths.FOLDERS_FILE,
                downloaded = remoteJsonWithEtag,
                localState = localFolders.toSet(),
                changedNothing = !needsUpload && mergedList.toSet() == localFolders.toSet()
            )
            SelfHostSyncLog.d("FolderSync: complete, ${mergedList.size} folder(s) reconciled")
        } catch (cause: WebDavConflictException) {
            SelfHostSyncLog.d("FolderSync: remote folders.json changed concurrently, will retry next cycle")
        } catch (cause: CancellationException) {
            throw cause
        } catch (cause: Exception) {
            SelfHostSyncLog.e("FolderSync: failed to sync folders: ${cause.message}", cause)
        }
    }

    private suspend fun reconcileTaskOccurrenceChanges() {
        try {
            val localTaskOccurrenceChanges = taskOccurrenceChangeDao.getChangesModifiedSinceIncludingDeleted(0L)
            if (listFileSyncMemory.isAlreadyInSync(WebDavSyncPaths.TASK_OCCURRENCE_CHANGES_FILE, localTaskOccurrenceChanges.toSet())) {
                SelfHostSyncLog.d("TaskOccurrenceChangeSync: unchanged on this device and the server, skipped")
                return
            }
            val remoteJsonWithEtag =
                webDavSyncClient.downloadAndDecryptJsonWithEtag(WebDavSyncPaths.TASK_OCCURRENCE_CHANGES_FILE)
            val remoteJson = remoteJsonWithEtag?.first
            val remoteTaskOccurrenceChanges = remoteJson
                ?.let { collectionJson.decodeFromString(ListSerializer(TaskOccurrenceChangeEntity.serializer()), it) }
                .orEmpty()

            val mergedList = mergeTaskOccurrenceChanges(localTaskOccurrenceChanges, remoteTaskOccurrenceChanges)
            mergedList.forEach { taskOccurrenceChangeDao.upsert(it) }

            val needsUpload = mergedList.toSet() != remoteTaskOccurrenceChanges.toSet()
            if (needsUpload) {
                webDavSyncClient.uploadEncryptedJson(
                    WebDavSyncPaths.TASK_OCCURRENCE_CHANGES_FILE,
                    collectionJson.encodeToString(
                        ListSerializer(TaskOccurrenceChangeEntity.serializer()),
                        mergedList
                    ),
                    remoteJsonWithEtag?.second
                )
            }
            listFileSyncMemory.rememberIfNothingChanged(
                path = WebDavSyncPaths.TASK_OCCURRENCE_CHANGES_FILE,
                downloaded = remoteJsonWithEtag,
                localState = localTaskOccurrenceChanges.toSet(),
                changedNothing = !needsUpload && mergedList.toSet() == localTaskOccurrenceChanges.toSet()
            )
            SelfHostSyncLog.d("TaskOccurrenceChangeSync: complete, ${mergedList.size} task occurrence change(s) reconciled")
        } catch (cause: WebDavConflictException) {
            SelfHostSyncLog.d("TaskOccurrenceChangeSync: remote event_exceptions.json changed concurrently, will retry next cycle")
        } catch (cause: CancellationException) {
            throw cause
        } catch (cause: Exception) {
            SelfHostSyncLog.e("TaskOccurrenceChangeSync: failed to sync task occurrence changes: ${cause.message}", cause)
        }
    }

    private suspend fun reconcileCategories() {
        try {
            val localCategories = categoryDao.getCategoriesModifiedSince(0L)
            if (listFileSyncMemory.isAlreadyInSync(WebDavSyncPaths.CATEGORIES_FILE, localCategories.toSet())) {
                SelfHostSyncLog.d("CategorySync: unchanged on this device and the server, skipped")
                return
            }
            val remoteJsonWithEtag = webDavSyncClient.downloadAndDecryptJsonWithEtag(WebDavSyncPaths.CATEGORIES_FILE)
            val remoteJson = remoteJsonWithEtag?.first
            val remoteCategories = remoteJson
                ?.let { collectionJson.decodeFromString(ListSerializer(CategoryEntity.serializer()), it) }
                .orEmpty()

            val mergedList = mergeCategories(localCategories, remoteCategories)
            mergedList.forEach { spaceRepository.ensureSpaceExists(it.spaceId) }
            mergedList.forEach { categoryDao.insertOrUpdateCategory(it) }

            val needsUpload = mergedList.toSet() != remoteCategories.toSet()
            if (needsUpload) {
                webDavSyncClient.uploadEncryptedJson(
                    WebDavSyncPaths.CATEGORIES_FILE,
                    collectionJson.encodeToString(ListSerializer(CategoryEntity.serializer()), mergedList),
                    remoteJsonWithEtag?.second
                )
            }
            listFileSyncMemory.rememberIfNothingChanged(
                path = WebDavSyncPaths.CATEGORIES_FILE,
                downloaded = remoteJsonWithEtag,
                localState = localCategories.toSet(),
                changedNothing = !needsUpload && mergedList.toSet() == localCategories.toSet()
            )
            SelfHostSyncLog.d("CategorySync: complete, ${mergedList.size} categor(y/ies) reconciled")
        } catch (cause: WebDavConflictException) {
            SelfHostSyncLog.d("CategorySync: remote categories.json changed concurrently, will retry next cycle")
        } catch (cause: CancellationException) {
            throw cause
        } catch (cause: Exception) {
            SelfHostSyncLog.e("CategorySync: failed to sync categories: ${cause.message}", cause)
        }
    }

    private suspend fun reconcileInboxItemStates() = reconcileListFile(
        path = WebDavSyncPaths.INBOX_ITEM_STATES_FILE,
        rowSerializer = InboxItemStateEntity.serializer(),
        readLocalRows = { inboxItemStateStore.allKeptStates() },
        mergeServerRowsIntoThisDevice = { serverRows -> inboxItemStateStore.saveIncomingStates(serverRows) }
    )

    private suspend fun reconcileBirthdayReminderSettings() = reconcileListFile(
        path = WebDavSyncPaths.BIRTHDAY_REMINDER_SETTINGS_FILE,
        rowSerializer = BirthdayReminderSettingsEntity.serializer(),
        readLocalRows = { birthdayReminderSettingsRepository.savedSettingsRows() },
        mergeServerRowsIntoThisDevice = { serverRows -> birthdayReminderSettingsRepository.saveIncomingSettings(serverRows) }
    )

    /** Merges the plugin switches with plugin_settings.json on the server. */
    private suspend fun reconcilePluginSettings() = reconcileListFile(
        path = WebDavSyncPaths.PLUGIN_SETTINGS_FILE,
        rowSerializer = PluginSettingEntity.serializer(),
        readLocalRows = { pluginSettingsRepository.savedSettingsRows() },
        mergeServerRowsIntoThisDevice = { serverRows -> pluginSettingsRepository.saveIncomingSettings(serverRows) }
    )

    /** Merges the defaults for new items with new_item_defaults.json on the server. */
    private suspend fun reconcileNewItemDefaults() = reconcileListFile(
        path = WebDavSyncPaths.NEW_ITEM_DEFAULTS_FILE,
        rowSerializer = NewItemDefaultEntity.serializer(),
        readLocalRows = { newItemDefaultsRepository.savedSettingsRows() },
        mergeServerRowsIntoThisDevice = { serverRows -> newItemDefaultsRepository.saveIncomingSettings(serverRows) }
    )

    private suspend fun <Row> reconcileListFile(
        path: String,
        rowSerializer: KSerializer<Row>,
        readLocalRows: suspend () -> List<Row>,
        mergeServerRowsIntoThisDevice: suspend (List<Row>) -> Unit
    ) {
        try {
            val localRowsBefore = readLocalRows()
            if (listFileSyncMemory.isAlreadyInSync(path, localRowsBefore.toSet())) {
                SelfHostSyncLog.d("ListSync: $path unchanged on this device and the server, skipped")
                return
            }
            val remoteJsonWithEtag = webDavSyncClient.downloadAndDecryptJsonWithEtag(path)
            val serverRows = remoteJsonWithEtag?.first
                ?.let { collectionJson.decodeFromString(ListSerializer(rowSerializer), it) }
                .orEmpty()

            mergeServerRowsIntoThisDevice(serverRows)
            val mergedRows = readLocalRows()

            val needsUpload = mergedRows.toSet() != serverRows.toSet()
            if (needsUpload) {
                webDavSyncClient.uploadEncryptedJson(
                    path,
                    collectionJson.encodeToString(ListSerializer(rowSerializer), mergedRows),
                    remoteJsonWithEtag?.second
                )
            }
            listFileSyncMemory.rememberIfNothingChanged(
                path = path,
                downloaded = remoteJsonWithEtag,
                localState = localRowsBefore.toSet(),
                changedNothing = !needsUpload && mergedRows.toSet() == localRowsBefore.toSet()
            )
            SelfHostSyncLog.d("ListSync: $path complete, ${mergedRows.size} row(s) reconciled")
        } catch (cause: WebDavConflictException) {
            SelfHostSyncLog.d("ListSync: $path changed on the server at the same time, will retry next cycle")
        } catch (cause: CancellationException) {
            throw cause
        } catch (cause: Exception) {
            SelfHostSyncLog.e("ListSync: failed to sync $path: ${cause.message}", cause)
        }
    }

    private suspend fun reconcilePropertyTags() {
        try {
            val localTags = propertyTagDao.getTagsModifiedSince(0L)
            if (listFileSyncMemory.isAlreadyInSync(WebDavSyncPaths.PROPERTY_TAGS_FILE, localTags.toSet())) {
                SelfHostSyncLog.d("PropertyTagSync: unchanged on this device and the server, skipped")
                return
            }
            val remoteJsonWithEtag = webDavSyncClient.downloadAndDecryptJsonWithEtag(WebDavSyncPaths.PROPERTY_TAGS_FILE)
            val remoteJson = remoteJsonWithEtag?.first
            val remoteTags = remoteJson
                ?.let { collectionJson.decodeFromString(ListSerializer(PropertyTagEntity.serializer()), it) }
                .orEmpty()

            val mergedList = mergePropertyTags(localTags, remoteTags)
            mergedList.forEach { spaceRepository.ensureSpaceExists(it.spaceId) }
            mergedList.forEach { propertyTagDao.insertOrUpdateTag(it) }

            val needsUpload = mergedList.toSet() != remoteTags.toSet()
            if (needsUpload) {
                webDavSyncClient.uploadEncryptedJson(
                    WebDavSyncPaths.PROPERTY_TAGS_FILE,
                    collectionJson.encodeToString(ListSerializer(PropertyTagEntity.serializer()), mergedList),
                    remoteJsonWithEtag?.second
                )
            }
            listFileSyncMemory.rememberIfNothingChanged(
                path = WebDavSyncPaths.PROPERTY_TAGS_FILE,
                downloaded = remoteJsonWithEtag,
                localState = localTags.toSet(),
                changedNothing = !needsUpload && mergedList.toSet() == localTags.toSet()
            )
            SelfHostSyncLog.d("PropertyTagSync: complete, ${mergedList.size} tag(s) reconciled")
        } catch (cause: WebDavConflictException) {
            SelfHostSyncLog.d("PropertyTagSync: remote property_tags.json changed concurrently, will retry next cycle")
        } catch (cause: CancellationException) {
            throw cause
        } catch (cause: Exception) {
            SelfHostSyncLog.e("PropertyTagSync: failed to sync property tags: ${cause.message}", cause)
        }
    }

    private suspend fun reconcileCustomProperties() {
        try {
            val localProperties = customPropertyDao.getPropertiesModifiedSince(0L)
            if (listFileSyncMemory.isAlreadyInSync(WebDavSyncPaths.CUSTOM_PROPERTIES_FILE, localProperties.toSet())) {
                SelfHostSyncLog.d("CustomPropertySync: unchanged on this device and the server, skipped")
                return
            }
            val remoteJsonWithEtag = webDavSyncClient.downloadAndDecryptJsonWithEtag(WebDavSyncPaths.CUSTOM_PROPERTIES_FILE)
            val remoteJson = remoteJsonWithEtag?.first
            val remoteProperties = remoteJson
                ?.let { collectionJson.decodeFromString(ListSerializer(CustomPropertyEntity.serializer()), it) }
                .orEmpty()

            val mergedList = mergeCustomProperties(localProperties, remoteProperties)
            mergedList.forEach { spaceRepository.ensureSpaceExists(it.spaceId) }
            mergedList.forEach { customPropertyDao.insertOrUpdateProperty(it) }

            val needsUpload = mergedList.toSet() != remoteProperties.toSet()
            if (needsUpload) {
                webDavSyncClient.uploadEncryptedJson(
                    WebDavSyncPaths.CUSTOM_PROPERTIES_FILE,
                    collectionJson.encodeToString(ListSerializer(CustomPropertyEntity.serializer()), mergedList),
                    remoteJsonWithEtag?.second
                )
            }
            listFileSyncMemory.rememberIfNothingChanged(
                path = WebDavSyncPaths.CUSTOM_PROPERTIES_FILE,
                downloaded = remoteJsonWithEtag,
                localState = localProperties.toSet(),
                changedNothing = !needsUpload && mergedList.toSet() == localProperties.toSet()
            )
            SelfHostSyncLog.d("CustomPropertySync: complete, ${mergedList.size} propert(y/ies) reconciled")
        } catch (cause: WebDavConflictException) {
            SelfHostSyncLog.d("CustomPropertySync: remote custom_properties.json changed concurrently, will retry next cycle")
        } catch (cause: CancellationException) {
            throw cause
        } catch (cause: Exception) {
            SelfHostSyncLog.e("CustomPropertySync: failed to sync custom properties: ${cause.message}", cause)
        }
    }

    /** Merges AI provider configs and their deletions with the single file on the server; the newest change per provider wins. */
    private suspend fun reconcileApiConfigs() {
        try {
            val localConfigsByProvider = ExternalAiProvider.entries.associateWith { aiSettingsRepository.getProviderConfig(it) }
            val localTombstones = selfHostDeletedApiConfigDao.getAllTombstones()
            val localState = localConfigsByProvider to localTombstones.toSet()
            if (listFileSyncMemory.isAlreadyInSync(WebDavSyncPaths.API_CONFIGS_FILE, localState)) {
                SelfHostSyncLog.d("ApiConfigSync: unchanged on this device and the server, skipped")
                return
            }
            val remoteJsonWithEtag = webDavSyncClient.downloadAndDecryptJsonWithEtag(WebDavSyncPaths.API_CONFIGS_FILE)
            val remoteEntriesByProvider = remoteJsonWithEtag?.first
                ?.let { collectionJson.decodeFromString(ListSerializer(ApiConfigSyncEntry.serializer()), it) }
                .orEmpty()
                .associateBy { it.provider }
            val localTombstonesByProvider = localTombstones.associateBy { it.provider }

            val mergedEntries = mutableListOf<ApiConfigSyncEntry>()
            var appliedRemoteChange = false

            for (provider in ExternalAiProvider.entries) {
                val merge = mergeApiConfig(
                    provider = provider,
                    localConfig = localConfigsByProvider[provider],
                    localTombstone = localTombstonesByProvider[provider.name],
                    remoteEntry = remoteEntriesByProvider[provider.name]
                )
                val remoteEntry = merge.remoteEntryToApply
                if (remoteEntry != null) {
                    appliedRemoteChange = true
                    if (remoteEntry.isDeleted) {
                        aiSettingsRepository.applyRemoteProviderConfigDeletion(provider, remoteEntry.updatedAt)
                    } else {
                        aiSettingsRepository.saveProviderConfig(
                            provider,
                            ExternalAiProviderConfig(
                                apiKey = remoteEntry.apiKey,
                                model = remoteEntry.model,
                                baseUrl = remoteEntry.baseUrl,
                                updatedAt = remoteEntry.updatedAt
                            )
                        )
                    }
                }
                merge.mergedEntry?.let { mergedEntries += it }
            }

            val needsUpload = mergedEntries.toSet() != remoteEntriesByProvider.values.toSet()
            if (needsUpload) {
                webDavSyncClient.uploadEncryptedJson(
                    WebDavSyncPaths.API_CONFIGS_FILE,
                    collectionJson.encodeToString(ListSerializer(ApiConfigSyncEntry.serializer()), mergedEntries),
                    remoteJsonWithEtag?.second
                )
            }
            listFileSyncMemory.rememberIfNothingChanged(
                path = WebDavSyncPaths.API_CONFIGS_FILE,
                downloaded = remoteJsonWithEtag,
                localState = localState,
                changedNothing = !needsUpload && !appliedRemoteChange
            )
            SelfHostSyncLog.d("ApiConfigSync: complete, ${mergedEntries.size} provider config(s) reconciled")
        } catch (cause: WebDavConflictException) {
            SelfHostSyncLog.d("ApiConfigSync: remote api_configs.json changed concurrently, will retry next cycle")
        } catch (cause: CancellationException) {
            throw cause
        } catch (cause: SerializationException) {
            SelfHostSyncLog.e("ApiConfigSync: failed to sync api configs, the JSON could not be read (${cause::class.simpleName})")
        } catch (cause: Exception) {
            SelfHostSyncLog.e("ApiConfigSync: failed to sync api configs: ${cause.message}", cause)
        }
    }

    /** Saves credential keys missing on this device and uploads the ones missing on the server. */
    private suspend fun reconcileCredentialKeys() {
        try {
            val localKeys = credentialVault.allReadableKeys()
            if (listFileSyncMemory.isAlreadyInSync(WebDavSyncPaths.CREDENTIAL_KEYS_FILE, localKeys.toSet())) {
                SelfHostSyncLog.d("CredentialKeySync: unchanged on this device and the server, skipped")
                return
            }
            val remoteJsonWithEtag = webDavSyncClient.downloadAndDecryptJsonWithEtag(WebDavSyncPaths.CREDENTIAL_KEYS_FILE)
            val remoteKeys = remoteJsonWithEtag?.first
                ?.let { collectionJson.decodeFromString(ListSerializer(CredentialKey.serializer()), it) }
                .orEmpty()
                .distinctBy { it.id }
            val localKeyIds = localKeys.mapTo(HashSet()) { it.id }
            val remoteKeyIds = remoteKeys.mapTo(HashSet()) { it.id }

            val keysNewToThisDevice = remoteKeys.filter { it.id !in localKeyIds }
            val savedNewKeys = keysNewToThisDevice.isEmpty() || credentialVault.mergeKeys(keysNewToThisDevice)
            if (!savedNewKeys) {
                SelfHostSyncLog.e("CredentialKeySync: some keys from the server could not be saved on this device, will retry next cycle")
            }

            val keysMissingOnServer = localKeys.filter { it.id !in remoteKeyIds }
            if (keysMissingOnServer.isNotEmpty()) {
                webDavSyncClient.uploadEncryptedJson(
                    WebDavSyncPaths.CREDENTIAL_KEYS_FILE,
                    collectionJson.encodeToString(ListSerializer(CredentialKey.serializer()), remoteKeys + keysMissingOnServer),
                    remoteJsonWithEtag?.second
                )
            }
            listFileSyncMemory.rememberIfNothingChanged(
                path = WebDavSyncPaths.CREDENTIAL_KEYS_FILE,
                downloaded = remoteJsonWithEtag,
                localState = localKeys.toSet(),
                changedNothing = keysMissingOnServer.isEmpty() && keysNewToThisDevice.isEmpty()
            )
            SelfHostSyncLog.d("CredentialKeySync: complete, ${keysNewToThisDevice.size} key(s) received, ${keysMissingOnServer.size} key(s) sent")
        } catch (cause: WebDavConflictException) {
            SelfHostSyncLog.d("CredentialKeySync: remote credential_keys.json changed concurrently, will retry next cycle")
        } catch (cause: CancellationException) {
            throw cause
        } catch (cause: SerializationException) {
            SelfHostSyncLog.e("CredentialKeySync: failed to sync credential keys, the JSON could not be read (${cause::class.simpleName})")
        } catch (cause: Exception) {
            SelfHostSyncLog.e("CredentialKeySync: failed to sync credential keys: ${cause.message}", cause)
        }
    }

    // The bookmark category pill order is a single small list shared by every device, so it syncs as
    // one whole-file JSON blob resolved purely by "last-write-wins" on updatedAt. There is nothing to
    // merge element-by-element here: a half-merged ordering of two different drags would be an order
    // neither device asked for, so the newer drag simply wins outright.
    private suspend fun reconcileBookmarkCategoryOrder() {
        try {
            val localOrders = bookmarkCategoryOrderStore.getAllOrders()
            if (listFileSyncMemory.isAlreadyInSync(WebDavSyncPaths.BOOKMARK_CATEGORY_ORDER_FILE, localOrders)) {
                SelfHostSyncLog.d("BookmarkCategoryOrderSync: unchanged on this device and the server, skipped")
                return
            }
            val remoteJsonWithEtag =
                webDavSyncClient.downloadAndDecryptJsonWithEtag(WebDavSyncPaths.BOOKMARK_CATEGORY_ORDER_FILE)
            val remoteOrders = remoteJsonWithEtag?.first
                ?.let { collectionJson.decodeFromString(BookmarkCategoryOrderBySpace.serializer(), it) }

            if (remoteOrders != null) bookmarkCategoryOrderStore.applyRemoteOrders(remoteOrders)

            val mergedOrders = bookmarkCategoryOrderStore.getAllOrders()
            val needsUpload = mergedOrders.ordersBySpaceId.isNotEmpty() && mergedOrders != remoteOrders
            if (needsUpload) {
                webDavSyncClient.uploadEncryptedJson(
                    WebDavSyncPaths.BOOKMARK_CATEGORY_ORDER_FILE,
                    collectionJson.encodeToString(BookmarkCategoryOrderBySpace.serializer(), mergedOrders),
                    remoteJsonWithEtag?.second
                )
            }
            listFileSyncMemory.rememberIfNothingChanged(
                path = WebDavSyncPaths.BOOKMARK_CATEGORY_ORDER_FILE,
                downloaded = remoteJsonWithEtag,
                localState = localOrders,
                changedNothing = !needsUpload && mergedOrders == localOrders
            )
            SelfHostSyncLog.d("BookmarkCategoryOrderSync: complete, ${mergedOrders.ordersBySpaceId.size} space(s) ordered")
        } catch (cause: WebDavConflictException) {
            SelfHostSyncLog.d("BookmarkCategoryOrderSync: remote bookmark_category_order.json changed concurrently, will retry next cycle")
        } catch (cause: CancellationException) {
            throw cause
        } catch (cause: Exception) {
            SelfHostSyncLog.e("BookmarkCategoryOrderSync: failed to sync bookmark category order: ${cause.message}", cause)
        }
    }

    // The favorites sidebar order is the same shape of problem as the bookmark pill order above: one
    // small list every device shares, so it travels as a whole-file JSON blob and the newer drag wins
    // outright. Note ids that no longer exist locally are harmless - they are simply never matched
    // when the sidebar sorts, and the next local drag rewrites the list without them.
    private suspend fun reconcileFavoriteNoteOrder() {
        try {
            val localOrders = favoriteNoteOrderStore.getAllOrders()
            if (listFileSyncMemory.isAlreadyInSync(WebDavSyncPaths.FAVORITE_NOTE_ORDER_FILE, localOrders)) {
                SelfHostSyncLog.d("FavoriteNoteOrderSync: unchanged on this device and the server, skipped")
                return
            }
            val remoteJsonWithEtag =
                webDavSyncClient.downloadAndDecryptJsonWithEtag(WebDavSyncPaths.FAVORITE_NOTE_ORDER_FILE)
            val remoteOrders = remoteJsonWithEtag?.first
                ?.let { collectionJson.decodeFromString(FavoriteNoteOrderBySpace.serializer(), it) }

            if (remoteOrders != null) favoriteNoteOrderStore.applyRemoteOrders(remoteOrders)

            val mergedOrders = favoriteNoteOrderStore.getAllOrders()
            val needsUpload = mergedOrders.ordersBySpaceId.isNotEmpty() && mergedOrders != remoteOrders
            if (needsUpload) {
                webDavSyncClient.uploadEncryptedJson(
                    WebDavSyncPaths.FAVORITE_NOTE_ORDER_FILE,
                    collectionJson.encodeToString(FavoriteNoteOrderBySpace.serializer(), mergedOrders),
                    remoteJsonWithEtag?.second
                )
            }
            listFileSyncMemory.rememberIfNothingChanged(
                path = WebDavSyncPaths.FAVORITE_NOTE_ORDER_FILE,
                downloaded = remoteJsonWithEtag,
                localState = localOrders,
                changedNothing = !needsUpload && mergedOrders == localOrders
            )
            SelfHostSyncLog.d("FavoriteNoteOrderSync: complete, ${mergedOrders.ordersBySpaceId.size} space(s) ordered")
        } catch (cause: WebDavConflictException) {
            SelfHostSyncLog.d("FavoriteNoteOrderSync: remote favorite_note_order.json changed concurrently, will retry next cycle")
        } catch (cause: CancellationException) {
            throw cause
        } catch (cause: Exception) {
            SelfHostSyncLog.e("FavoriteNoteOrderSync: failed to sync favorite note order: ${cause.message}", cause)
        }
    }

    private suspend fun reconcileChatSessions(manifest: SelfHostManifest): List<SelfHostManifestEntry> {
        val remoteEntriesById = manifest.entries
            .filter { it.entryType == SelfHostEntryType.CHAT_SESSION }
            .associateBy { it.entryId }
        val localSessionsById = chatSessionDao.getAllSessionsIncludingDeleted().associateBy { it.id }
        val candidateIds = remoteEntriesById.keys + localSessionsById.keys

        val entries = mutableListOf<SelfHostManifestEntry>()
        for (sessionId in candidateIds) {
            try {
                val entry = reconcileChatSession(sessionId, localSessionsById[sessionId], remoteEntriesById[sessionId])
                if (entry != null) entries += entry
            } catch (cause: CancellationException) {
                throw cause
            } catch (cause: Exception) {
                SelfHostSyncLog.e("ChatSessionSync: failed to reconcile $sessionId: ${cause.message}", cause)
                remoteEntriesById[sessionId]?.let { entries += it }
            }
        }
        SelfHostSyncLog.d("ChatSessionSync: complete, ${entries.size} session(s) reconciled")
        return entries
    }

    private suspend fun reconcileChatSession(
        sessionId: String,
        localSession: ChatSessionEntity?,
        remoteEntry: SelfHostManifestEntry?
    ): SelfHostManifestEntry? {
        val localUpdatedAt = localSession?.updatedAt ?: 0L

        if (remoteEntry == null) {
            return localSession?.let { uploadChatSession(it, ifMatchEtag = null) }
        }

        if (localUpdatedAt == remoteEntry.updatedAt) {
            return remoteEntry
        }

        if (localSession != null && !localSession.isDeleted && !remoteEntry.isDeleted) {
            return mergeChatSessionWithServerCopy(localSession)
        }

        if (localSession != null && localUpdatedAt > remoteEntry.updatedAt) {
            return uploadChatSession(localSession, ifMatchEtag = null)
        }

        // Remote is newer than what we have locally.
        if (remoteEntry.isDeleted) {
            chatSessionDao.softDeleteSession(sessionId, remoteEntry.updatedAt)
        } else {
            val remoteJson = webDavSyncClient.downloadAndDecryptJsonWithEtag(WebDavSyncPaths.chatSessionPath(sessionId))?.first
            val remoteSession = remoteJson?.let { collectionJson.decodeFromString(ChatSessionEntity.serializer(), it) }
            if (remoteSession != null) {
                spaceRepository.ensureSpaceExists(remoteSession.spaceId)
                chatSessionDao.upsertSession(remoteSession)
            }
        }
        com.emberr.domain.util.sync.ChatSyncEventBus.emitSessionChanged(sessionId)
        return remoteEntry
    }

    private suspend fun mergeChatSessionWithServerCopy(localSession: ChatSessionEntity): SelfHostManifestEntry {
        val (remoteJson, remoteEtag) = webDavSyncClient.downloadAndDecryptJsonWithEtag(
            WebDavSyncPaths.chatSessionPath(localSession.id)
        ) ?: return uploadChatSession(localSession, ifMatchEtag = null)
        val remoteSession = collectionJson.decodeFromString(ChatSessionEntity.serializer(), remoteJson)
        val sessionToKeep = ChatSessionMerge.mergeWithServerCopy(localSession, remoteSession)

        if (sessionToKeep != remoteSession) {
            uploadChatSession(sessionToKeep, remoteEtag)
        }

        val localSessionUnchangedDuringSync = chatSessionDao.getSession(localSession.id) == localSession
        if (sessionToKeep != localSession && localSessionUnchangedDuringSync) {
            spaceRepository.ensureSpaceExists(sessionToKeep.spaceId)
            chatSessionDao.upsertSession(sessionToKeep)
            com.emberr.domain.util.sync.ChatSyncEventBus.emitSessionChanged(sessionToKeep.id)
        }
        return chatSessionManifestEntry(sessionToKeep)
    }

    private suspend fun uploadChatSession(session: ChatSessionEntity, ifMatchEtag: String?): SelfHostManifestEntry {
        webDavSyncClient.uploadEncryptedJson(
            WebDavSyncPaths.chatSessionPath(session.id),
            collectionJson.encodeToString(ChatSessionEntity.serializer(), session),
            ifMatchEtag
        )
        return chatSessionManifestEntry(session)
    }

    private fun chatSessionManifestEntry(session: ChatSessionEntity) = SelfHostManifestEntry(
        entryId = session.id,
        entryType = SelfHostEntryType.CHAT_SESSION,
        spaceId = session.spaceId,
        updatedAt = session.updatedAt,
        isDeleted = session.isDeleted
    )

    private suspend fun reconcileCalendarEvents(
        manifest: SelfHostManifest,
        withSyncLock: RunEventMergeUnderSyncLock
    ): List<SelfHostManifestEntry> {
        val remoteEntriesById = manifest.entries
            .filter { it.entryType == SelfHostEntryType.EVENT }
            .associateBy { it.entryId }
        val localPayloadsById = calendarEventRepository.getEventSyncPayloadsIncludingDeleted().associateBy { it.event.eventId }
        val candidateIds = remoteEntriesById.keys + localPayloadsById.keys

        val eventFileSlots = Semaphore(MAX_EVENT_FILES_IN_FLIGHT)
        val eventMergeTurn = Mutex()
        val entries = coroutineScope {
            candidateIds.map { eventId ->
                async {
                    eventFileSlots.withPermit {
                        reconcileCalendarEventOrKeepServerEntry(
                            eventId,
                            localPayloadsById[eventId],
                            remoteEntriesById[eventId]
                        ) { mergeAndApply -> eventMergeTurn.withLock { withSyncLock(mergeAndApply) } }
                    }
                }
            }.awaitAll()
        }.filterNotNull()
        SelfHostSyncLog.d("CalendarEventSync: complete, ${entries.size} event(s) reconciled")
        return entries
    }

    private suspend fun reconcileCalendarEventOrKeepServerEntry(
        eventId: String,
        localPayload: CalendarEventSyncPayload?,
        remoteEntry: SelfHostManifestEntry?,
        withSyncLock: RunEventMergeUnderSyncLock
    ): SelfHostManifestEntry? =
        try {
            reconcileCalendarEvent(eventId, localPayload, remoteEntry, withSyncLock)
        } catch (cause: CancellationException) {
            throw cause
        } catch (cause: Exception) {
            SelfHostSyncLog.e("CalendarEventSync: failed to reconcile $eventId: ${cause.message}", cause)
            remoteEntry
        }

    private suspend fun reconcileCalendarEvent(
        eventId: String,
        localPayload: CalendarEventSyncPayload?,
        remoteEntry: SelfHostManifestEntry?,
        withSyncLock: RunEventMergeUnderSyncLock
    ): SelfHostManifestEntry? {
        if (remoteEntry == null) {
            return localPayload?.let { uploadCalendarEvent(it, ifMatchEtag = null) }
        }
        if (localPayload != null && remoteEntry.contentFingerprint == contentFingerprintOf(localPayload)) {
            return remoteEntry
        }

        val remoteFile = webDavSyncClient.downloadAndDecryptJsonWithEtag(WebDavSyncPaths.calendarEventPath(eventId))
        if (remoteFile == null) {
            return if (localPayload != null) uploadCalendarEvent(localPayload, ifMatchEtag = null) else remoteEntry
        }
        val (remoteJson, remoteEtag) = remoteFile
        val remotePayload = collectionJson.decodeFromString(CalendarEventSyncPayload.serializer(), remoteJson).withEventId(eventId)
        val mergedPayload = withSyncLock {
            val currentLocalPayload = calendarEventRepository.getEventSyncPayloadIncludingDeleted(eventId)
            val merged = if (currentLocalPayload == null) remotePayload else mergeCalendarEventSyncPayloads(currentLocalPayload, remotePayload)
            calendarEventRepository.applyIncomingEventsWhileSyncLockHeld(listOf(merged.event), merged.changes)
            merged
        } ?: run {
            SelfHostSyncLog.d("CalendarEventSync: $eventId skipped this cycle, SyncCoordinator.mutex busy - will retry next trigger")
            return remoteEntry
        }
        if (mergedPayload != remotePayload) {
            uploadCalendarEvent(mergedPayload, remoteEtag)
        }
        return calendarEventManifestEntry(mergedPayload)
    }

    private suspend fun uploadCalendarEvent(payload: CalendarEventSyncPayload, ifMatchEtag: String?): SelfHostManifestEntry {
        webDavSyncClient.uploadEncryptedJson(
            WebDavSyncPaths.calendarEventPath(payload.event.eventId),
            collectionJson.encodeToString(CalendarEventSyncPayload.serializer(), payload),
            ifMatchEtag
        )
        return calendarEventManifestEntry(payload)
    }

    private fun calendarEventManifestEntry(payload: CalendarEventSyncPayload) = SelfHostManifestEntry(
        entryId = payload.event.eventId,
        entryType = SelfHostEntryType.EVENT,
        spaceId = ACCOUNT_SPACE_ID,
        updatedAt = payload.newestUpdatedAt(),
        isDeleted = payload.event.isDeleted,
        contentFingerprint = contentFingerprintOf(payload)
    )

    private fun contentFingerprintOf(payload: CalendarEventSyncPayload): String =
        collectionJson.encodeToString(CalendarEventSyncPayload.serializer(), payload).encodeUtf8().sha256().hex()

    private suspend fun reconcileNoteRetryingUploadConflicts(
        candidateId: String,
        remoteEntry: SelfHostManifestEntry?
    ): ReconcileOutcome {
        repeat(MAX_NOTE_UPLOAD_RETRIES) {
            val outcome = reconcileNote(candidateId, remoteEntry)
            if (outcome != ReconcileOutcome.CONFLICT_SKIPPED) return outcome
            SelfHostSyncLog.d("TextSync: note=$candidateId changed on the server during upload, merging and uploading again")
        }
        return reconcileNote(candidateId, remoteEntry)
    }

    /** Merges one note with its copy on the server, saves the result here and uploads it if the server lacks it. */
    private suspend fun reconcileNote(
        candidateId: String,
        remoteEntry: SelfHostManifestEntry?
    ): ReconcileOutcome {
        if (remoteEntry?.isDeleted == true) {
            return applyRemoteTombstone(candidateId, remoteEntry)
        }

        return try {
            val isDaily = remoteEntry?.entryType == SelfHostEntryType.DAILY
            val remoteDateString = remoteEntry?.dateString
            val remoteSpaceId = remoteEntry?.spaceId
            val isOldSpaceDailyEntry = remoteEntry != null && isLiveOldSpaceDailyEntry(remoteEntry)

            val localMetadata = if (isDaily && remoteDateString != null && remoteSpaceId != null) {
                noteDao.getDailyNoteMetadata(if (isOldSpaceDailyEntry) ACCOUNT_SPACE_ID else remoteSpaceId, remoteDateString)
            } else {
                noteDao.getNoteById(candidateId)
            }

            val remoteJsonWithEtag = when {
                remoteEntry == null -> {
                    val dailyDateString = localMetadata?.dateString
                    when {
                        localMetadata == null -> null
                        !localMetadata.isDaily -> webDavSyncClient.downloadNoteWithEtag(localMetadata.noteId)
                        dailyDateString != null -> webDavSyncClient.downloadDailyWithEtag(localMetadata.spaceId, dailyDateString)
                        else -> null
                    }
                }
                isDaily -> {
                    val dateString = remoteDateString ?: localMetadata?.dateString
                    val spaceId = remoteSpaceId ?: localMetadata?.spaceId
                    if (dateString != null && spaceId != null) {
                        webDavSyncClient.downloadDailyWithEtag(spaceId, dateString)
                    } else {
                        null
                    }
                }
                else -> webDavSyncClient.downloadNoteWithEtag(localMetadata?.noteId ?: candidateId)
            }
            val remoteJson = remoteJsonWithEtag?.first
            // Capture the ETag from the download. The final push must condition on this exact ETag
            // to detect concurrent writes from other devices and prevent silent overwrites.
            val downloadTimeEtag = remoteJsonWithEtag?.second
            val remoteOps = remoteJson?.let { NoteJsonParser.parseJsonToDatabaseOperations(it) }

            val newerMetadata = pickNewerMetadata(localMetadata, remoteOps?.metadataUpsert)
                ?: return ReconcileOutcome.UNCHANGED

            val targetSpaceId = when {
                isOldSpaceDailyEntry -> ACCOUNT_SPACE_ID
                newerMetadata.isDaily -> localMetadata?.spaceId ?: newerMetadata.spaceId
                else -> newerMetadata.spaceId
            }
            val noteId = localMetadata?.noteId
                ?: adoptableNoteIdInSpace(remoteOps?.metadataUpsert?.noteId, targetSpaceId)
                ?: candidateId.takeUnless { isDaily }
                ?: UUID.randomUUID().toString()

            val localBlocks = blockDao.getAllBlocksForNoteIncludingDeleted(noteId).filter { block ->
                val belongsToNote = block.noteId == noteId
                if (!belongsToNote) {
                    SelfHostSyncLog.e(
                        "SelfHostSyncEngine: query for note $noteId returned block ${block.blockId} " +
                                "belonging to note ${block.noteId}, discarding it"
                    )
                }
                belongsToNote
            }
            val remoteUpserts = remoteOps?.blockUpserts.orEmpty().map { it.copy(noteId = noteId) }
            val remoteDeletions = remoteOps?.blockDeletions.orEmpty()
            val mergedBlocks = NoteMergeHelper.mergeBlocks(
                noteId = noteId,
                localBlocks = localBlocks,
                remoteUpserts = remoteUpserts,
                remoteDeletions = remoteDeletions,
                remoteIsNewer = remoteOps?.metadataUpsert?.let { remoteMetadata ->
                    localMetadata == null || remoteMetadata.updatedAt > localMetadata.updatedAt
                } ?: false,
                bases = blockMergeBaseDao.basesByBlockId(noteId)
            )
            val oldSpaceDailyFileChangedThisNote = isOldSpaceDailyEntry &&
                mergedBlocks.associate { it.blockId to it.updatedAt } != localBlocks.associate { it.blockId to it.updatedAt }

            val mergedMetadataAtNewerTime = newerMetadata.copy(
                noteId = noteId,
                spaceId = targetSpaceId,
                kind = localMetadata?.kind ?: newerMetadata.kind,
                cloudSyncedAt = localMetadata?.cloudSyncedAt ?: 0L
            )
            val serverAlreadyHasThisNote = serverAlreadyHasMergedNote(
                localMetadata = localMetadata,
                remoteMetadata = remoteOps?.metadataUpsert,
                mergedMetadata = mergedMetadataAtNewerTime,
                mergedBlocks = mergedBlocks,
                remoteUpserts = remoteUpserts,
                remoteDeletions = remoteDeletions
            )
            val mergedMetadata = mergedMetadataAtNewerTime.copy(
                updatedAt = when {
                    oldSpaceDailyFileChangedThisNote -> System.currentTimeMillis()
                    isOldSpaceDailyEntry -> newerMetadata.updatedAt
                    else -> mergedNoteUpdatedAt(
                        newerUpdatedAt = newerMetadata.updatedAt,
                        serverUpdatedAt = remoteOps?.metadataUpsert?.updatedAt,
                        serverAlreadyHasMergedNote = serverAlreadyHasThisNote
                    )
                }
            )

            spaceRepository.ensureSpaceExists(mergedMetadata.spaceId)
            if (localMetadata != null && localMetadata.spaceId != mergedMetadata.spaceId) {
                noteRepository.applyRemoteSpaceChangeWhileSyncLockHeld(noteId, mergedMetadata.spaceId)
            }
            noteDao.insertOrUpdateMetadata(mergedMetadata.copy(filePath = ""))
            blockDao.insertOrUpdateBlocks(mergedBlocks)
            if (!isOldSpaceDailyEntry) {
                blockMergeBaseDao.rememberOtherSideBlocks(noteId, otherSideBlocks = remoteUpserts, mergedBlocks = mergedBlocks)
            }
            remoteOps?.canvas?.let { remoteCanvas ->
                canvasRepository.applyRemoteCanvasWhileSyncLockHeld(noteId, remoteCanvas)
            }

            // Explicitly sort blocks by position, then blockId.
            // This ensures live UI caches reflect the correct order immediately,
            // without waiting for a fresh database read.
            val refreshedContent = NoteContent(
                blocks = mergedBlocks.sortedWith(byPositionThenBlockId).mapNotNull { entity ->
                    try {
                        blockJson.decodeFromString(NoteBlockSerializer, entity.blockDataJson)
                    } catch (cause: Exception) {
                        SelfHostSyncLog.e(
                            "SelfHostSyncEngine: could not decode block ${entity.blockId} while refreshing note cache",
                            cause
                        )
                        null
                    }
                }
            )

            if (mergedMetadata.isDaily) {
                mergedMetadata.dateString?.let { dateString ->
                    noteRepository.refreshDailyNoteCache(
                        mergedMetadata.spaceId,
                        dateString,
                        refreshedContent
                    )
                }
            }
            noteRepository.refreshNoteContentCache(noteId, refreshedContent)
            noteRepository.refreshProjectionsForNote(mergedMetadata, refreshedContent.blocks)

            // Emit an event so open editors immediately refresh title, cover, and pinned states.
            // This happens before pushing, since local database/cache merges are already committed.
            com.emberr.domain.util.sync.SyncEventBus.emitSyncCompleted(
                if (mergedMetadata.isDaily) mergedMetadata.dateString ?: noteId else noteId,
                mergedMetadata.spaceId
            )

            if (!isOldSpaceDailyEntry) {
                adoptRemoteEmbeddingsIfWinning(
                    noteId = noteId,
                    spaceId = mergedMetadata.spaceId,
                    localMetadata = localMetadata,
                    remoteMetadata = remoteOps?.metadataUpsert,
                    remoteEmbeddedBlocks = remoteOps?.embeddedBlocks.orEmpty()
                )
            }

            if (isOldSpaceDailyEntry) {
                SelfHostSyncLog.d("TextSync: ${remoteEntry?.entryId} merged into the account daily note $noteId, uploading it after the account merge")
                return ReconcileOutcome.SYNCED
            }

            if (serverAlreadyHasThisNote) {
                SelfHostSyncLog.d("TextSync: note=$noteId came from the server unchanged, not uploading it back")
            } else {
                pushMergedNote(mergedMetadata, mergedBlocks, downloadTimeEtag)
            }

            // Only update `selfHostSyncedAt` if the push succeeds.
            // If the push fails, the note remains a sync candidate for the next cycle.
            noteDao.updateSelfHostSyncedAt(noteId, mergedMetadata.updatedAt)
            blockMergeBaseDao.rememberBlocksBothSidesHave(noteId, mergedBlocks)
            ReconcileOutcome.SYNCED
        } catch (cause: WebDavConflictException) {
            ReconcileOutcome.CONFLICT_SKIPPED
        }
    }

    // `isDeleted=true` means another device permanently deleted this note.
    // We use tombstones to ensure devices with a local copy delete it instead of re-uploading it.
    // No content download is needed since the note is being removed.
    private suspend fun applyRemoteTombstone(candidateId: String, remoteEntry: SelfHostManifestEntry): ReconcileOutcome {
        val isDaily = remoteEntry.entryType == SelfHostEntryType.DAILY
        val localMetadata = if (isDaily && remoteEntry.dateString != null) {
            noteDao.getDailyNoteMetadata(remoteEntry.spaceId, remoteEntry.dateString)
                ?: findLocalNoteInSpace(candidateId, remoteEntry.spaceId)
        } else {
            noteDao.getNoteById(candidateId)
        }

        if (localMetadata == null) {
            return ReconcileOutcome.UNCHANGED
        }

        if (localMetadata.updatedAt > remoteEntry.updatedAt) {
            return reconcileNote(localMetadata.noteId, remoteEntry = null)
        }

        val noteId = localMetadata.noteId
        noteRepository.hardDeleteLocalNote(noteId)
        SelfHostSyncLog.d("TextSync: applied remote tombstone for $noteId, hard-deleted local copy")
        com.emberr.domain.util.sync.SyncEventBus.emitSyncCompleted(
            if (isDaily) remoteEntry.dateString ?: noteId else noteId,
            localMetadata.spaceId
        )
        return ReconcileOutcome.SYNCED
    }

    // A note's embeddings are only meaningful on a device that has actually run them locally, so a
    // device that never opened this note (and thus never indexed it) has nothing of its own to lose
    // by adopting whatever another device already computed. If the remote note content just won this
    // merge, its embeddings describe that exact winning content, so we adopt those too rather than
    // leaving this device's block_metadata rows out of date until it happens to re-index locally.
    private suspend fun adoptRemoteEmbeddingsIfWinning(
        noteId: String,
        spaceId: String,
        localMetadata: NoteMetadataEntity?,
        remoteMetadata: NoteMetadataEntity?,
        remoteEmbeddedBlocks: List<EmbeddedBlockPayload>
    ) {
        if (remoteEmbeddedBlocks.isEmpty()) return
        if (settingsManager.isAiFeaturesDisabled()) return

        val remoteMetadataWon = remoteMetadata != null &&
            (localMetadata == null || remoteMetadata.updatedAt > localMetadata.updatedAt)
        val hasLocalEmbeddings = database.vectorStoreQueries.getBlocksForNote(noteId).executeAsList().isNotEmpty()

        if (!remoteMetadataWon && hasLocalEmbeddings) return

        database.transaction {
            database.vectorStoreQueries.deleteBlocksForNote(noteId)
            remoteEmbeddedBlocks.forEach { block ->
                database.vectorStoreQueries.insertMetadata(
                    block_id = block.blockId,
                    note_id = noteId,
                    space_id = spaceId,
                    chunk_text = block.chunkText,
                    embedding = block.embedding
                )
            }
        }
        SelfHostSyncLog.d("TextSync: adopted ${remoteEmbeddedBlocks.size} synced embedding(s) for note $noteId")
    }

    private suspend fun pushMergedNote(
        metadata: NoteMetadataEntity,
        blocks: List<NoteBlockEntity>,
        ifMatchEtag: String?
    ) {
        val embeddedBlocks = if (settingsManager.isAiFeaturesDisabled()) {
            emptyList()
        } else {
            database.vectorStoreQueries.getBlocksForNote(metadata.noteId).executeAsList()
                .map { EmbeddedBlockPayload(blockId = it.block_id, chunkText = it.chunk_text, embedding = it.embedding) }
        }
        val canvas = canvasRepository.loadCanvasIncludingDeleted(metadata.noteId)
        val json = NoteJsonCompiler.compileNoteToJson(metadata, blocks, embeddedBlocks, canvas)

        if (metadata.isDaily) {
            webDavSyncClient.uploadDaily(
                metadata.spaceId,
                metadata.dateString ?: metadata.noteId,
                json,
                ifMatchEtag
            )
        } else {
            webDavSyncClient.uploadNote(metadata.noteId, json, ifMatchEtag)
        }
    }

    private suspend fun findLocalNoteInSpace(noteId: String, spaceId: String): NoteMetadataEntity? =
        noteDao.getNoteById(noteId)?.takeIf { it.spaceId == spaceId }

    private suspend fun adoptableNoteIdInSpace(noteId: String?, spaceId: String): String? {
        if (noteId == null) return null
        val spaceHoldingThatId = noteDao.getNoteById(noteId)?.spaceId

        return if (spaceHoldingThatId == null || spaceHoldingThatId == spaceId) noteId else null
    }

    private fun pickNewerMetadata(local: NoteMetadataEntity?, remote: NoteMetadataEntity?): NoteMetadataEntity? {
        return when {
            remote == null -> local
            local == null -> remote
            remote.updatedAt > local.updatedAt -> remote.withNewerDetailsFrom(local)
            else -> local.withNewerDetailsFrom(remote)
        }
    }

    // Treat a missing manifest as completely empty.
    // If a manifest exists but fails to decode, allow the error to propagate.
    // This forces a retry instead of treating corrupted data as empty and orphaning notes.
    private suspend fun downloadManifest(): SelfHostManifest = downloadManifestWithEtag().first

    private suspend fun downloadManifestUnlessListedUnchanged(listedEtag: String?): SelfHostManifest {
        val lastSeen = lastSeenManifest
        if (lastSeen != null && lastSeen.etag == listedEtag) {
            SelfHostSyncLog.d("TextSync: manifest unchanged on the server, reusing the copy from the last sync")
            return lastSeen.manifest
        }
        return downloadManifest()
    }

    private suspend fun downloadManifestWithEtag(): Pair<SelfHostManifest, String?> {
        val lastSeen = lastSeenManifest
        val result = if (lastSeen == null) {
            webDavSyncClient.downloadAndDecryptJsonWithEtag(WebDavSyncPaths.MANIFEST_FILE)
        } else {
            when (val download = webDavSyncClient.downloadAndDecryptJsonIfChanged(WebDavSyncPaths.MANIFEST_FILE, lastSeen.etag)) {
                JsonDownloadIfChanged.Unchanged -> return lastSeen.manifest to lastSeen.etag
                is JsonDownloadIfChanged.Changed -> download.jsonWithEtag
            }
        }
        if (result == null) {
            lastSeenManifest = null
            return SelfHostManifest() to null
        }
        val (raw, etag) = result
        val manifest = try {
            decodeSelfHostManifest(raw)
        } catch (cause: SelfHostManifestTooNewException) {
            SelfHostSyncLog.e("Manifest schema version ${cause.serverSchemaVersion} is newer than this app understands, pausing sync")
            SelfHostUpdateRequiredSignal.markUpdateRequired()
            throw cause
        }
        rememberManifest(manifest, etag)
        return manifest to etag
    }

    private fun rememberManifest(manifest: SelfHostManifest, etag: String?) {
        lastSeenManifest = if (etag != null && !isWeakETag(etag)) LastSeenManifest(manifest, etag) else null
    }

    private suspend fun uploadManifest(
        previousManifest: SelfHostManifest,
        noteIdsStillWaitingToUpload: Set<String> = emptySet(),
        chatSessionEntries: List<SelfHostManifestEntry> = emptyList(),
        calendarEventEntries: List<SelfHostManifestEntry> = emptyList(),
        oldSpaceDailyVersionsMergedHere: Map<String, Long> = emptyMap(),
        previousManifestEtag: String? = null,
        attempt: Int = 0
    ) {
        // Preserve existing tombstones in the manifest.
        // This ensures offline or lagging devices eventually see the deletion and don't
        // accidentally resurrect deleted notes.
        val noteManifestEntries = buildNoteManifestEntries(
            serverEntries = previousManifest.entries,
            localNotes = noteDao.getAllNotesForBackup(),
            localTombstones = selfHostDeletedNoteDao.getAllTombstones(),
            mediaFileNamesByNoteId = mediaReferenceIndex.loadReferencedFileNamesByNoteId(),
            noteIdsStillWaitingToUpload = noteIdsStillWaitingToUpload,
            oldSpaceDailyVersionsMergedHere = oldSpaceDailyVersionsMergedHere
        )
        for (tombstone in noteManifestEntries.replacedLocalTombstones) {
            selfHostDeletedNoteDao.deleteTombstone(tombstone.noteId)
            SelfHostSyncLog.d("TextSync: note ${tombstone.noteId} was edited after it was deleted, keeping the edit")
        }

        // Perform a one-time remote file cleanup for notes deleted by this device.
        // This prevents orphaned files from wasting server storage.
        // Success is tracked to avoid repeating, and failures are retried next cycle.
        val noteIdsWithAFileOnServer =
            noteIdsWhoseFileTheServerStillLists(noteManifestEntries.activeLocalTombstones, previousManifest.entries)
        for (tombstone in noteManifestEntries.activeLocalTombstones) {
            if (tombstone.remoteFileDeleted) continue
            try {
                if (tombstone.noteId in noteIdsWithAFileOnServer) {
                    val remotePath = if (tombstone.isDaily) {
                        WebDavSyncPaths.dailyPath(tombstone.spaceId, tombstone.dateString ?: tombstone.noteId)
                    } else {
                        WebDavSyncPaths.notePath(tombstone.noteId)
                    }
                    webDavSyncClient.deleteFile(remotePath)
                }
                selfHostDeletedNoteDao.markRemoteFileDeleted(tombstone.noteId)
            } catch (cause: CancellationException) {
                throw cause
            } catch (cause: Exception) {
                SelfHostSyncLog.e(
                    "TextSync: failed to delete remote file for permanently-deleted note ${tombstone.noteId}, will retry next cycle",
                    cause
                )
            }
        }

        val preservedMediaEntries = previousManifest.entries.filter { it.entryType == SelfHostEntryType.MEDIA }
        val newManifest = SelfHostManifest(
            entries = noteManifestEntries.entries + preservedMediaEntries + chatSessionEntries + calendarEventEntries
        )
        if (newManifest.isAlreadySavedAs(previousManifest)) {
            SelfHostSyncLog.d("TextSync: manifest unchanged, not uploading it")
            return
        }

        // The If-Match ETag check prevents concurrent manifest uploads from overwriting each other.
        // On a conflict (412 status), we abort and retry with a fresh download.
        try {
            val uploadedEtag = webDavSyncClient.uploadEncryptedJson(
                WebDavSyncPaths.MANIFEST_FILE,
                manifestJson.encodeToString(SelfHostManifest.serializer(), newManifest),
                previousManifestEtag
            )
            rememberManifest(newManifest, uploadedEtag)
        } catch (cause: WebDavConflictException) {
            if (attempt >= MAX_MANIFEST_UPLOAD_RETRIES) throw cause
            val (freshManifest, freshEtag) = downloadManifestWithEtag()
            uploadManifest(
                freshManifest,
                noteIdsStillWaitingToUpload,
                chatSessionEntries,
                calendarEventEntries,
                oldSpaceDailyVersionsMergedHere,
                freshEtag,
                attempt + 1
            )
        }
    }
}