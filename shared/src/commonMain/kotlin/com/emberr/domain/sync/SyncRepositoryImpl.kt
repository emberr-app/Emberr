// Collects this device's changes for LAN sync and applies the changes that arrive from the other device.
package com.emberr.domain.sync

import com.emberr.core.coroutines.stopAndWait
import com.emberr.core.security.SyncEncryptionManager
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.room.dao.BlockMergeBaseDao
import com.emberr.data.local.room.dao.TaskOccurrenceChangeDao
import com.emberr.data.local.room.dao.ChatSessionDao
import com.emberr.data.local.room.dao.SelfHostDeletedApiConfigDao
import com.emberr.data.local.room.dao.SpaceDao
import com.emberr.data.local.room.dao.UnappliedSyncChangeDao
import com.emberr.data.local.room.entity.ACCOUNT_SPACE_ID
import com.emberr.data.local.room.entity.CalendarEventChangeEntity
import com.emberr.data.local.room.entity.CalendarEventEntity
import com.emberr.data.local.room.entity.TaskOccurrenceChangeEntity
import com.emberr.data.local.room.entity.CategoryEntity
import com.emberr.data.local.room.entity.InboxItemStateEntity
import com.emberr.data.local.room.entity.BirthdayReminderSettingsEntity
import com.emberr.data.local.room.entity.PluginSettingEntity
import com.emberr.domain.inbox.InboxItemStateStore
import com.emberr.domain.people.BirthdayReminderSettingsRepository
import com.emberr.domain.plugins.PluginSettingsRepository
import com.emberr.data.local.room.entity.ChatSessionEntity
import com.emberr.data.local.room.entity.FolderEntity
import com.emberr.data.local.room.entity.NoteKind
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.data.local.room.entity.PropertyTagEntity
import com.emberr.data.local.room.entity.CustomPropertyEntity
import com.emberr.data.local.room.entity.NewItemDefaultEntity
import com.emberr.data.local.room.entity.SpaceEntity
import com.emberr.data.local.room.entity.UnappliedSyncChangeEntity
import com.emberr.domain.ai.chat.ChatSessionMerge
import com.emberr.domain.ai.external.AiSettingsRepository
import com.emberr.domain.blockposition.BlockPlace
import com.emberr.domain.blockposition.SavedBlockPosition
import com.emberr.domain.canvas.CanvasContent
import com.emberr.domain.canvas.CanvasRepository
import com.emberr.domain.credentials.CredentialVault
import com.emberr.domain.dataside.SyncMethodRule
import com.emberr.domain.canvas.liveImageFileNames
import com.emberr.domain.ai.external.ExternalAiProvider
import com.emberr.domain.ai.external.ExternalAiProviderConfig
import com.emberr.domain.icons.iconImageFileNameOf
import com.emberr.domain.model.CredentialKey
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.NoteContent
import com.emberr.domain.media.MediaReferenceIndex
import com.emberr.domain.calendar.NewItemDefaultsRepository
import com.emberr.domain.calendar.TaskToEventConverter
import com.emberr.domain.repository.CalendarEventRepository
import com.emberr.domain.repository.CalendarTaskRepository
import com.emberr.domain.repository.NoteRepository
import com.emberr.domain.repository.PropertyRepository
import com.emberr.domain.space.SpaceRepository
import com.emberr.domain.model.BOOKMARK_CATEGORY_ORDER_ENTITY_ID
import com.emberr.domain.model.BookmarkCategoryOrderBySpace
import com.emberr.domain.model.FAVORITE_NOTE_ORDER_ENTITY_ID
import com.emberr.domain.model.FavoriteNoteOrderBySpace
import com.emberr.domain.repository.BookmarkCategoryOrderStore
import com.emberr.domain.repository.FavoriteNoteOrderStore
import com.emberr.domain.selfhost.media.MediaReferenceScanner
import com.emberr.domain.selfhost.sync.ApiConfigSyncEntry
import com.emberr.domain.selfhost.translation.EmbeddedBlockPayload
import com.emberr.domain.util.sync.ChatSyncEventBus
import com.emberr.domain.util.media.MediaStorageHelper
import com.emberr.domain.util.sync.SyncEventBus
import com.emberr.domain.util.sync.withSyncCoordinatorWaitingAtMost
import com.emberr.domain.util.system.appVersionName
import com.emberr.database.EmberrDatabase
import com.emberr.domain.sync.merge.decodedBasesByBlockId
import com.emberr.domain.sync.merge.newerBasesByBlockId
import com.emberr.domain.sync.merge.rememberDecodedBlocksBothSidesHave
import com.emberr.domain.sync.merge.rememberDecodedOtherSideBlocks
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** LAN sync data: builds this device's encrypted changes and saves the ones the other device sends. */
class SyncRepositoryImpl(
    private val repository: NoteRepository,
    private val mediaStorageHelper: MediaStorageHelper,
    private val settingsManager: SettingsManager,
    private val encryptionManager: SyncEncryptionManager,
    private val syncClient: SyncClient,
    private val chatSessionDao: ChatSessionDao,
    private val taskOccurrenceChangeDao: TaskOccurrenceChangeDao,
    private val spaceDao: SpaceDao,
    private val spaceRepository: SpaceRepository,
    private val selfHostDeletedApiConfigDao: SelfHostDeletedApiConfigDao,
    private val aiSettingsRepository: AiSettingsRepository,
    lazyDatabase: Lazy<EmberrDatabase>,
    private val bookmarkCategoryOrderStore: BookmarkCategoryOrderStore,
    private val favoriteNoteOrderStore: FavoriteNoteOrderStore,
    private val mediaReferenceIndex: MediaReferenceIndex,
    private val canvasRepository: CanvasRepository,
    private val unappliedSyncChangeDao: UnappliedSyncChangeDao,
    private val credentialVault: CredentialVault,
    private val blockMergeBaseDao: BlockMergeBaseDao,
    private val calendarEventRepository: CalendarEventRepository,
    private val taskToEventConverter: TaskToEventConverter,
    private val calendarTaskRepository: CalendarTaskRepository,
    private val propertyRepository: PropertyRepository,
    private val inboxItemStateStore: InboxItemStateStore,
    private val birthdayReminderSettingsRepository: BirthdayReminderSettingsRepository,
    private val pluginSettingsRepository: PluginSettingsRepository,
    private val newItemDefaultsRepository: NewItemDefaultsRepository,
    private val syncMethodRule: SyncMethodRule
) : SyncRepository {

    private val database by lazyDatabase

    private val json = Json { ignoreUnknownKeys = true }

    // Coroutine scope for background media transfers to prevent blocking text sync operations.
    private val mediaTransferScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlightMediaTransfersMutex = Mutex()
    private val inFlightMediaTransfers = mutableSetOf<String>()
    private val mediaTransferSlots = Semaphore(MAX_SIMULTANEOUS_MEDIA_TRANSFERS)

    // Executes a single file transfer on the background scope if it isn't already in flight.
    // Updates MediaTransferStatusBus so UI components stay in sync with real-time transfer states.
    private fun launchMediaTransfer(fileName: String, phase: MediaTransferPhase, block: suspend () -> MediaTransferOutcome) {
        mediaTransferScope.launch {
            val acquired = inFlightMediaTransfersMutex.withLock { inFlightMediaTransfers.add(fileName) }
            if (!acquired) {
                return@launch
            }
            MediaTransferStatusBus.markStarted(fileName, phase)
            var outcome = MediaTransferOutcome.FAILED
            try {
                outcome = mediaTransferSlots.withPermit { block() }
            } catch (e: Exception) {
                LanSyncLog.e("mediaSync: $phase of $fileName failed unexpectedly: ${e.message}", e)
            } finally {
                inFlightMediaTransfersMutex.withLock { inFlightMediaTransfers.remove(fileName) }
                when (outcome) {
                    MediaTransferOutcome.SUCCESS -> MediaTransferStatusBus.markFinished(fileName, succeeded = true)
                    MediaTransferOutcome.FAILED -> MediaTransferStatusBus.markFinished(fileName, succeeded = false)
                    MediaTransferOutcome.PEER_NOT_READY -> MediaTransferStatusBus.markDeferred(fileName)
                }
            }
        }
    }

    private fun downloadMissingMedia(fileNames: Collection<String>) {
        fileNames.forEach { fileName ->
            val file = File(mediaStorageHelper.getAbsoluteMediaPath(fileName))
            if (!file.exists()) {
                launchMediaTransfer(fileName, MediaTransferPhase.DOWNLOADING) {
                    val outcome = syncClient.downloadMedia(fileName, file)
                    if (outcome == MediaTransferOutcome.FAILED) {
                        LanSyncLog.e("downloadMissingMedia: $fileName failed, will retry on the next sync pass")
                    }
                    outcome
                }
            }
        }
    }

    private fun uploadLocalMedia(fileNames: Collection<String>, remoteFileNames: Set<String>) {
        fileNames.forEach { fileName ->
            if (fileName in remoteFileNames) return@forEach
            val file = File(mediaStorageHelper.getAbsoluteMediaPath(fileName))
            if (file.exists()) {
                launchMediaTransfer(fileName, MediaTransferPhase.UPLOADING) {
                    val outcome = syncClient.uploadMedia(fileName, file)
                    if (outcome == MediaTransferOutcome.FAILED) {
                        LanSyncLog.e(
                            "uploadLocalMedia: $fileName (${file.length()} bytes) failed to upload, " +
                                    "note metadata will still be pushed and reference a file the peer doesn't have yet - " +
                                    "it will self-heal once this upload succeeds on a later sync pass"
                        )
                    }
                    outcome
                }
            }
        }
    }

    private suspend fun collectAllReferencedMediaFileNames(): Set<String> =
        mediaReferenceIndex.loadReferencedFileNames()

    /** Sends the files the other device misses and fetches the ones this device misses. */
    override suspend fun reconcileMedia() = withContext(Dispatchers.IO) {
        if (!syncMethodRule.lanAndSelfHostMaySync()) return@withContext
        try {
            val referencedFileNames = collectAllReferencedMediaFileNames()
            val remoteFileNames = syncClient.listRemoteMedia().map { it.fileName }.toSet()
            val existingLocalFileNames = referencedFileNames.filterTo(mutableSetOf()) { fileExistsLocally(it) }

            // Uploads referenced local files missing on the peer; downloads referenced peer files missing locally.
            val toUpload = existingLocalFileNames - remoteFileNames
            val toDownload = referencedFileNames.filter { it in remoteFileNames && it !in existingLocalFileNames }

            toUpload.forEach { fileName ->
                val file = File(mediaStorageHelper.getAbsoluteMediaPath(fileName))
                launchMediaTransfer(fileName, MediaTransferPhase.UPLOADING) {
                    syncClient.uploadMedia(fileName, file)
                }
            }
            toDownload.forEach { fileName ->
                val file = File(mediaStorageHelper.getAbsoluteMediaPath(fileName))
                file.parentFile?.mkdirs()
                launchMediaTransfer(fileName, MediaTransferPhase.DOWNLOADING) {
                    syncClient.downloadMedia(fileName, file)
                }
            }
        } catch (e: Exception) {
            LanSyncLog.e("reconcileMedia: failed with ${e::class.simpleName}: ${e.message}", e)
        }
    }

    /** Downloads one missing file from the other device right away. */
    override fun retryMediaDownload(fileName: String) {
        if (!syncMethodRule.lanAndSelfHostMaySync()) return
        val file = File(mediaStorageHelper.getAbsoluteMediaPath(fileName))
        if (file.exists()) return
        file.parentFile?.mkdirs()
        launchMediaTransfer(fileName, MediaTransferPhase.DOWNLOADING) {
            syncClient.downloadMedia(fileName, file)
        }
    }

    /** Stops the running file transfers, waits until they have stopped, and lets no other one start. */
    override suspend fun stopForGood() {
        mediaTransferScope.stopAndWait()
    }

    private fun fileExistsLocally(fileName: String): Boolean {
        return try {
            File(mediaStorageHelper.getAbsoluteMediaPath(fileName)).exists()
        } catch (e: Exception) {
            LanSyncLog.e("reconcileMedia: could not check local existence for $fileName", e)
            false
        }
    }

    private suspend fun adoptRemoteEmbeddingsIfNeeded(
        noteId: String,
        spaceId: String,
        localUpdatedAt: Long?,
        remoteUpdatedAt: Long,
        embeddedBlocksJson: String,
        syncKey: String
    ) {
        if (settingsManager.isAiFeaturesDisabled()) return
        if (embeddedBlocksJson.isEmpty()) return
        val decrypted = encryptionManager.decryptPayload(embeddedBlocksJson, syncKey)
        val remoteEmbeddedBlocks = json.decodeFromString(ListSerializer(EmbeddedBlockPayload.serializer()), decrypted)
        if (remoteEmbeddedBlocks.isEmpty()) return

        val remoteWon = localUpdatedAt == null || remoteUpdatedAt > localUpdatedAt
        val hasLocalEmbeddings = database.vectorStoreQueries.getBlocksForNote(noteId).executeAsList().isNotEmpty()
        if (!remoteWon && hasLocalEmbeddings) return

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
    }

    private suspend fun applyRemoteCanvasIfPresent(envelope: SyncEnvelope, syncKey: String): Set<String> {
        if (envelope.canvasJson.isEmpty()) return emptySet()
        val localMeta = repository.getNoteById(envelope.entityId) ?: return emptySet()
        val remoteCanvas = json.decodeFromString<CanvasContent>(
            encryptionManager.decryptPayload(envelope.canvasJson, syncKey)
        )
        if (canvasRepository.applyRemoteCanvasWhileSyncLockHeld(localMeta.noteId, remoteCanvas, envelope.updatedAt)) {
            SyncEventBus.emitSyncCompleted(localMeta.noteId, localMeta.spaceId)
        }
        return remoteCanvas.liveImageFileNames()
    }

    /** Decrypts and saves the changes the other device sent; says whether anything was saved. */
    override suspend fun applyRemoteChanges(changes: List<SyncEnvelope>): Boolean =
        withContext(Dispatchers.IO) {
            if (!syncMethodRule.lanAndSelfHostMaySync()) {
                LanSyncLog.d("applyRemoteChanges: skipped, Emberr Cloud syncs this data")
                return@withContext false
            }
            repository.waitUntilDailyNotesAreInAccount()
            taskToEventConverter.convertImportedTasks()
            val syncKey = settingsManager.getSyncEncryptionKey()
            val currentAppVersion = appVersionName.orEmpty()
            var allSucceeded = true

            val changesToRetry = loadChangesReadyToRetry(currentAppVersion)
            val failedAttemptsByKey = changesToRetry.associate {
                (it.envelope.entityType to it.envelope.entityId) to it.failedAttemptsOnThisAppVersion
            }
            val changesToApply = changesToRetry.map { it.envelope to true } + changes.map { it to false }
            if (changesToApply.isEmpty()) return@withContext true

            var syncLockWaitForThisRun = SYNC_LOCK_MAX_WAIT
            suspend fun <T> withSyncLock(block: suspend () -> T): T? =
                withSyncCoordinatorWaitingAtMost(syncLockWaitForThisRun) { withContext(NonCancellable) { block() } }
                    .also { result -> if (result == null) syncLockWaitForThisRun = Duration.ZERO }

            var appliedDailyNotesOrCategories = false

            changesToApply.forEach { (envelope, wasWaitingToRetry) ->
                ensureActive()
                // Media downloads are queued after releasing the lock so large file downloads do not block editor saves.
                var pendingMediaContent: NoteContent? = null
                var pendingCoverImagePath: String? = null
                var pendingIconImageFileName: String? = null
                var pendingCanvasImageFileNames: Set<String> = emptySet()

                val applied = withSyncLock {
                    try {
                        val decryptedMetaJson =
                            encryptionManager.decryptPayload(envelope.metadataJson, syncKey)
                        val decryptedContentJson = if (envelope.contentJson.isNotEmpty()) {
                            encryptionManager.decryptPayload(envelope.contentJson, syncKey)
                        } else null

                        when (envelope.entityType) {

                            // notes
                            SyncType.NOTE -> {
                                val remoteMeta =
                                    json.decodeFromString<NoteMetadataEntity>(decryptedMetaJson)
                                val remoteContent = if (!decryptedContentJson.isNullOrEmpty()) {
                                    json.decodeFromString<NoteContent>(decryptedContentJson)
                                } else NoteContent(blocks = emptyList())
                                val remotePlaces = placesSentWith(envelope, remoteContent, syncKey)

                                spaceRepository.ensureSpaceExists(remoteMeta.spaceId)
                                val localMeta = repository.getNoteById(envelope.entityId)

                                if (localMeta == null) {
                                    // Prevents re-creating a note if a tombstone already exists.
                                    val tombstone = repository.getNoteTombstoneInSpace(
                                        remoteMeta.spaceId,
                                        envelope.entityId
                                    )
                                    if (!envelope.isDeleted && (tombstone == null || tombstone.deletedAt < envelope.updatedAt)) {
                                        val newMeta = remoteMeta.copy(selfHostSyncedAt = 0L, cloudSyncedAt = 0L)
                                        val newNote = NoteMergeHelper.newNoteFromOtherDevice(remoteContent, remotePlaces)
                                        repository.saveNoteInSpace(
                                            spaceId = remoteMeta.spaceId,
                                            metadata = newMeta,
                                            content = newNote.content,
                                            stampUpdatedAt = false,
                                            placesFromSync = newNote.places
                                        )
                                        blockMergeBaseDao.rememberDecodedBlocksBothSidesHave(newMeta.noteId, remoteContent.blocks)

                                        // EXPLICIT AI INDEXING CALL
                                        repository.indexNote(newMeta, remoteContent)
                                        adoptRemoteEmbeddingsIfNeeded(
                                            remoteMeta.noteId, remoteMeta.spaceId, null, envelope.updatedAt,
                                            envelope.embeddedBlocksJson, syncKey
                                        )

                                        SyncEventBus.emitSyncCompleted(envelope.entityId, remoteMeta.spaceId)
                                        pendingMediaContent = remoteContent
                                        pendingCoverImagePath = remoteMeta.coverImagePath
                                        pendingIconImageFileName = iconImageFileNameOf(remoteMeta.icon)
                                    }
                                } else {
                                    val localContent = repository.getNoteContent(envelope.entityId)
                                    val mergedNote = IncomingNoteMerge.merge(
                                        localMeta = localMeta,
                                        localContent = localContent,
                                        localPlaces = savedPlacesOf(localMeta.noteId, localContent),
                                        remoteMeta = remoteMeta,
                                        remoteContent = remoteContent,
                                        remotePlaces = remotePlaces,
                                        remoteUpdatedAt = envelope.updatedAt,
                                        bases = newestBasesFor(localMeta.noteId, envelope, syncKey)
                                    )
                                    pendingMediaContent = mergedNote.content
                                    pendingCoverImagePath = mergedNote.metadata.coverImagePath
                                    pendingIconImageFileName = iconImageFileNameOf(mergedNote.metadata.icon)
                                    if (mergedNote.hasChanges) {
                                        if (mergedNote.metadata.spaceId != localMeta.spaceId) {
                                            repository.applyRemoteSpaceChangeWhileSyncLockHeld(localMeta.noteId, mergedNote.metadata.spaceId)
                                        }
                                        repository.saveNote(
                                            mergedNote.metadata,
                                            mergedNote.content,
                                            stampUpdatedAt = false,
                                            placesFromSync = mergedNote.places
                                        )

                                        val savedMeta = mergedNote.metadata.copy(
                                            spaceId = repository.getNoteById(mergedNote.metadata.noteId)?.spaceId
                                                ?: mergedNote.metadata.spaceId
                                        )

                                        // EXPLICIT AI INDEXING CALL
                                        repository.indexNote(savedMeta, mergedNote.content)
                                        adoptRemoteEmbeddingsIfNeeded(
                                            savedMeta.noteId, savedMeta.spaceId, localMeta.updatedAt, envelope.updatedAt,
                                            envelope.embeddedBlocksJson, syncKey
                                        )

                                        SyncEventBus.emitSyncCompleted(envelope.entityId, savedMeta.spaceId)
                                    }
                                    blockMergeBaseDao.rememberDecodedOtherSideBlocks(localMeta.noteId, remoteContent.blocks, mergedNote.content.blocks)
                                }
                                pendingCanvasImageFileNames = applyRemoteCanvasIfPresent(envelope, syncKey)
                            }

                            // Daily notes
                            SyncType.DAILY_NOTE -> {
                                val remoteMeta = json.decodeFromString<NoteMetadataEntity>(decryptedMetaJson)
                                    .copy(spaceId = ACCOUNT_SPACE_ID)
                                val remoteContent = if (!decryptedContentJson.isNullOrEmpty()) {
                                    json.decodeFromString<NoteContent>(decryptedContentJson)
                                } else NoteContent(blocks = emptyList())
                                val remotePlaces = placesSentWith(envelope, remoteContent, syncKey)

                                val dateString = envelope.entityId
                                spaceRepository.ensureSpaceExists(remoteMeta.spaceId)
                                val localMeta = repository.getDailyNoteMetadataInSpace(
                                    remoteMeta.spaceId,
                                    dateString
                                )

                                if (localMeta == null) {
                                    val tombstone = repository.getNoteTombstoneInSpace(
                                        remoteMeta.spaceId,
                                        dateString
                                    )
                                    if (tombstone == null || tombstone.deletedAt < envelope.updatedAt) {
                                        val newDailyNote = NoteMergeHelper.newNoteFromOtherDevice(remoteContent, remotePlaces)
                                        repository.saveDailyNote(
                                            dateString,
                                            newDailyNote.content,
                                            envelope.updatedAt,
                                            remoteMeta,
                                            newDailyNote.places
                                        )

                                        // EXPLICIT AI INDEXING CALL
                                        val finalMeta = repository.getDailyNoteMetadataInSpace(
                                            remoteMeta.spaceId,
                                            dateString
                                        ) ?: remoteMeta
                                        blockMergeBaseDao.rememberDecodedBlocksBothSidesHave(finalMeta.noteId, remoteContent.blocks)
                                        repository.indexDailyNote(
                                            dateString,
                                            remoteContent,
                                            finalMeta
                                        )
                                        adoptRemoteEmbeddingsIfNeeded(
                                            finalMeta.noteId, finalMeta.spaceId, null, envelope.updatedAt,
                                            envelope.embeddedBlocksJson, syncKey
                                        )

                                        SyncEventBus.emitSyncCompleted(dateString, finalMeta.spaceId)
                                        pendingMediaContent = remoteContent
                                    }
                                } else {
                                    val localContent = repository.getDailyNoteInSpace(
                                        remoteMeta.spaceId,
                                        dateString
                                    )
                                    val localPlaces = savedPlacesOf(localMeta.noteId, localContent)
                                    val mergedNoteContent = NoteMergeHelper.mergeNoteContent(
                                        localContent = localContent,
                                        localPlaces = localPlaces,
                                        localUpdatedAt = localMeta.updatedAt,
                                        remoteContent = remoteContent,
                                        remotePlaces = remotePlaces,
                                        remoteUpdatedAt = envelope.updatedAt,
                                        bases = newestBasesFor(localMeta.noteId, envelope, syncKey)
                                    )
                                    val mergedContent = mergedNoteContent.content
                                    pendingMediaContent = mergedContent

                                    val contentChanged = mergedNoteContent.differsFrom(localContent, localPlaces)
                                    val metadataChanged =
                                        localMeta.isFavorite != remoteMeta.isFavorite ||
                                                localMeta.coverImagePath != remoteMeta.coverImagePath

                                    if (contentChanged || metadataChanged) {
                                        val resolvedUpdatedAt =
                                            maxOf(localMeta.updatedAt, envelope.updatedAt)
                                        val mergedMeta = localMeta.copy(
                                            isFavorite = localMeta.isFavorite || remoteMeta.isFavorite,
                                            coverImagePath = if (envelope.updatedAt > localMeta.updatedAt) remoteMeta.coverImagePath else localMeta.coverImagePath
                                        )
                                        repository.saveDailyNote(
                                            dateString,
                                            mergedContent,
                                            resolvedUpdatedAt,
                                            mergedMeta,
                                            mergedNoteContent.places
                                        )

                                        // EXPLICIT AI INDEXING CALL
                                        repository.indexDailyNote(
                                            dateString,
                                            mergedContent,
                                            mergedMeta
                                        )
                                        adoptRemoteEmbeddingsIfNeeded(
                                            mergedMeta.noteId, mergedMeta.spaceId, localMeta.updatedAt, envelope.updatedAt,
                                            envelope.embeddedBlocksJson, syncKey
                                        )

                                        SyncEventBus.emitSyncCompleted(dateString, mergedMeta.spaceId)
                                    }
                                    blockMergeBaseDao.rememberDecodedOtherSideBlocks(localMeta.noteId, remoteContent.blocks, mergedContent.blocks)
                                }
                            }

                            SyncType.SPACE -> {
                                val remoteSpace =
                                    json.decodeFromString<SpaceEntity>(decryptedMetaJson)
                                spaceRepository.applyRemoteSpace(remoteSpace)
                            }

                            SyncType.FOLDER -> {
                                val remoteFolder =
                                    json.decodeFromString<FolderEntity>(decryptedMetaJson)
                                spaceRepository.ensureSpaceExists(remoteFolder.spaceId)
                                repository.applyRemoteFolder(remoteFolder)
                            }

                            SyncType.CATEGORY -> {
                                val remoteCategory =
                                    json.decodeFromString<CategoryEntity>(decryptedMetaJson)
                                spaceRepository.ensureSpaceExists(remoteCategory.spaceId)
                                repository.applyRemoteCategory(remoteCategory)
                            }

                            SyncType.PROPERTY_TAG -> {
                                val remoteTag =
                                    json.decodeFromString<PropertyTagEntity>(decryptedMetaJson)
                                spaceRepository.ensureSpaceExists(remoteTag.spaceId)
                                propertyRepository.applyRemotePropertyTag(remoteTag)
                            }

                            SyncType.CUSTOM_PROPERTY -> {
                                val remoteProperty =
                                    json.decodeFromString<CustomPropertyEntity>(decryptedMetaJson)
                                spaceRepository.ensureSpaceExists(remoteProperty.spaceId)
                                propertyRepository.applyRemoteCustomProperty(remoteProperty)
                            }

                            SyncType.EVENT_EXCEPTION -> {
                                val remoteTaskOccurrenceChange =
                                    json.decodeFromString<TaskOccurrenceChangeEntity>(decryptedMetaJson)
                                calendarTaskRepository.applyRemoteTaskOccurrenceChange(remoteTaskOccurrenceChange)
                            }

                            SyncType.EVENT -> {
                                val remoteEvent = json.decodeFromString<CalendarEventEntity>(decryptedMetaJson)
                                calendarEventRepository.applyIncomingEventsWhileSyncLockHeld(listOf(remoteEvent), emptyList())
                            }

                            SyncType.EVENT_CHANGE -> {
                                val remoteChange = json.decodeFromString<CalendarEventChangeEntity>(decryptedMetaJson)
                                calendarEventRepository.applyIncomingEventsWhileSyncLockHeld(emptyList(), listOf(remoteChange))
                            }

                            SyncType.NOTE_TOMBSTONE -> {
                                val tombstone =
                                    json.decodeFromString<NoteTombstonePayload>(decryptedMetaJson)
                                repository.applyRemoteNoteTombstone(
                                    spaceId = tombstone.spaceId,
                                    noteId = tombstone.noteId,
                                    isDaily = tombstone.isDaily,
                                    dateString = tombstone.dateString,
                                    deletedAt = tombstone.deletedAt
                                )
                                SyncEventBus.emitSyncCompleted(
                                    if (tombstone.isDaily) tombstone.dateString
                                        ?: tombstone.noteId else tombstone.noteId,
                                    tombstone.spaceId
                                )
                            }

                            SyncType.CHAT_SESSION -> {
                                val remoteSession =
                                    json.decodeFromString<ChatSessionEntity>(decryptedMetaJson)
                                val localSession = chatSessionDao.getSession(remoteSession.id)
                                val localUpdatedAt = localSession?.updatedAt ?: 0L
                                if (localSession != null && !localSession.isDeleted && !envelope.isDeleted) {
                                    val mergedSession = ChatSessionMerge.merge(localSession, remoteSession)
                                    if (mergedSession != localSession) {
                                        chatSessionDao.upsertSession(mergedSession)
                                        ChatSyncEventBus.emitSessionChanged(remoteSession.id)
                                    }
                                } else if (envelope.updatedAt > localUpdatedAt) {
                                    if (envelope.isDeleted) {
                                        chatSessionDao.softDeleteSession(remoteSession.id, envelope.updatedAt)
                                    } else {
                                        spaceRepository.ensureSpaceExists(remoteSession.spaceId)
                                        chatSessionDao.upsertSession(remoteSession)
                                    }
                                    ChatSyncEventBus.emitSessionChanged(remoteSession.id)
                                }
                            }

                            SyncType.EXTERNAL_API_CONFIG -> {
                                val remoteEntry =
                                    json.decodeFromString<ApiConfigSyncEntry>(decryptedMetaJson)
                                val provider = ExternalAiProvider.entries.find { it.name == remoteEntry.provider }
                                if (provider != null) {
                                    val localConfig = aiSettingsRepository.getProviderConfig(provider)
                                    val localTombstone = selfHostDeletedApiConfigDao.getTombstoneByProvider(provider.name)
                                    val localUpdatedAt = maxOf(
                                        localConfig?.updatedAt ?: 0L,
                                        localTombstone?.deletedAt ?: 0L
                                    )
                                    if (remoteEntry.updatedAt > localUpdatedAt) {
                                        if (remoteEntry.isDeleted) {
                                            aiSettingsRepository.applyRemoteProviderConfigDeletion(
                                                provider, remoteEntry.updatedAt
                                            )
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
                                }
                            }

                            SyncType.BOOKMARK_CATEGORY_ORDER -> {
                                val remoteOrders =
                                    json.decodeFromString<BookmarkCategoryOrderBySpace>(decryptedMetaJson)
                                bookmarkCategoryOrderStore.applyRemoteOrders(remoteOrders)
                            }

                            SyncType.FAVORITE_NOTE_ORDER -> {
                                val remoteOrders =
                                    json.decodeFromString<FavoriteNoteOrderBySpace>(decryptedMetaJson)
                                favoriteNoteOrderStore.applyRemoteOrders(remoteOrders)
                            }

                            SyncType.CREDENTIAL_KEY -> {
                                val remoteKey = json.decodeFromString<CredentialKey>(decryptedMetaJson)
                                check(credentialVault.mergeKeys(listOf(remoteKey))) {
                                    "credential key ${remoteKey.id} could not be saved on this device"
                                }
                            }

                            SyncType.INBOX_ITEM_STATE -> {
                                val remoteState = json.decodeFromString<InboxItemStateEntity>(decryptedMetaJson)
                                inboxItemStateStore.saveIncomingStates(listOf(remoteState))
                            }

                            SyncType.BIRTHDAY_REMINDER_SETTINGS -> {
                                val remoteSettings = json.decodeFromString<BirthdayReminderSettingsEntity>(decryptedMetaJson)
                                birthdayReminderSettingsRepository.saveIncomingSettings(listOf(remoteSettings))
                            }

                            SyncType.PLUGIN_SETTING -> {
                                val remoteSetting = json.decodeFromString<PluginSettingEntity>(decryptedMetaJson)
                                pluginSettingsRepository.saveIncomingSettings(listOf(remoteSetting))
                            }

                            SyncType.NEW_ITEM_DEFAULT -> {
                                val remoteSetting = json.decodeFromString<NewItemDefaultEntity>(decryptedMetaJson)
                                newItemDefaultsRepository.saveIncomingSettings(listOf(remoteSetting))
                            }

                        }
                        RemoteChangeOutcome.APPLIED
                    } catch (e: SerializationException) {
                        LanSyncLog.e("applyRemoteChanges: could not read change for ${envelope.entityId}, keeping it to retry after an app update (${e::class.simpleName})")
                        RemoteChangeOutcome.CANNOT_BE_READ
                    } catch (e: Exception) {
                        LanSyncLog.e("applyRemoteChanges: failed to apply change for ${envelope.entityId}, keeping it to retry on the next sync: ${e.message}", e)
                        RemoteChangeOutcome.TRY_AGAIN
                    }
                }

                // Triggers background downloads for media referenced by newly applied notes.
                try {
                    pendingMediaContent?.let { downloadMissingMedia(MediaReferenceScanner.extractMediaFileNames(it.blocks)) }
                    downloadMissingMedia(pendingCanvasImageFileNames)
                    downloadMissingMedia(setOfNotNull(pendingIconImageFileName))
                    pendingCoverImagePath?.let { path ->
                        val file = File(mediaStorageHelper.getAbsoluteMediaPath(path))
                        if (!file.exists()) {
                            launchMediaTransfer(path, MediaTransferPhase.DOWNLOADING) {
                                val outcome = syncClient.downloadMedia(path, file)
                                if (outcome == MediaTransferOutcome.FAILED) {
                                    LanSyncLog.e("applyRemoteChanges: cover image $path failed to download for ${envelope.entityId}")
                                }
                                outcome
                            }
                        }
                    }
                } catch (e: Exception) {
                    LanSyncLog.e("applyRemoteChanges: failed to queue media download for ${envelope.entityId}: ${e.message}", e)
                }

                val outcome = applied ?: RemoteChangeOutcome.TRY_AGAIN
                val key = envelope.entityType to envelope.entityId
                val handled = when (outcome) {
                    RemoteChangeOutcome.APPLIED -> {
                        if (key in failedAttemptsByKey) forgetChangeWaitingToRetry(envelope)
                        if (envelope.entityType == SyncType.DAILY_NOTE || envelope.entityType == SyncType.CATEGORY) {
                            appliedDailyNotesOrCategories = true
                        }
                        true
                    }
                    RemoteChangeOutcome.CANNOT_BE_READ ->
                        saveChangeToRetryLater(envelope, currentAppVersion, waitsForAppUpdate = true, failedAttempts = 0)
                    RemoteChangeOutcome.TRY_AGAIN -> {
                        val previousFailedAttempts = if (wasWaitingToRetry) failedAttemptsByKey[key] ?: 0 else 0
                        val wasOnlySkippedBecauseSyncWasBusy = applied == null
                        saveChangeToRetryLater(
                            envelope,
                            currentAppVersion,
                            waitsForAppUpdate = false,
                            failedAttempts = if (wasOnlySkippedBecauseSyncWasBusy) previousFailedAttempts else previousFailedAttempts + 1
                        )
                    }
                }
                if (!handled && !wasWaitingToRetry) allSucceeded = false
            }

            if (appliedDailyNotesOrCategories) {
                try {
                    repository.mergeDailyNotesAndCategoriesIntoAccount()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    LanSyncLog.e("applyRemoteChanges: could not merge incoming daily notes and categories into the account space: ${e.message}", e)
                }
            }
            taskToEventConverter.convertImportedTasks()
            calendarTaskRepository.moveFirstDayDoneStateOntoTaskBlocks()

            // A synced-in change can tombstone a block (or a whole note) that this device didn't
            // delete itself, bypassing every editor-driven delete path that already requests a
            // cleanup - without this, a deletion arriving via sync would only ever get cleaned up
            // by the next full app restart's launch-time pass.
            com.emberr.domain.media.LocalMediaGcTrigger.requestCleanup()

            allSucceeded
        }

    private fun placesSentWith(envelope: SyncEnvelope, content: NoteContent, syncKey: String): Map<String, BlockPlace> {
        if (envelope.blockPositionsJson.isEmpty()) return placesInListedOrder(content.blocks)
        val sentPositions = json.decodeFromString<List<SavedBlockPosition>>(
            encryptionManager.decryptPayload(envelope.blockPositionsJson, syncKey)
        )
        return placesOf(content.blocks, sentPositions)
    }

    private suspend fun savedPlacesOf(noteId: String, content: NoteContent?): Map<String, BlockPlace> =
        placesOf(content?.blocks.orEmpty(), repository.getSavedBlockPositions(noteId))

    /** The bases to merge an incoming note with: the newer of the saved one and the one sent with it, for each block. */
    private suspend fun newestBasesFor(noteId: String, envelope: SyncEnvelope, syncKey: String): Map<String, NoteBlock> {
        val savedBases = blockMergeBaseDao.decodedBasesByBlockId(noteId)
        if (envelope.mergeBasesJson.isEmpty()) return savedBases
        val sentBases = json.decodeFromString<NoteContent>(encryptionManager.decryptPayload(envelope.mergeBasesJson, syncKey))
        return newerBasesByBlockId(savedBases, sentBases.blocks)
    }

    /** The note's bases, encrypted to send with it; leaves out any the other device may never have had. */
    private suspend fun encryptedMergeBasesOf(note: NoteMetadataEntity, lastSyncTime: Long, syncKey: String): String {
        val isFirstSyncWithThisDevice = lastSyncTime == 0L
        if (isFirstSyncWithThisDevice) return ""
        val basesFromLanSync = blockMergeBaseDao.decodedBasesByBlockId(note.noteId).values
            .filter { base -> base.updatedAt > note.selfHostSyncedAt }
        if (basesFromLanSync.isEmpty()) return ""
        return encryptionManager.encryptPayload(json.encodeToString(NoteContent(blocks = basesFromLanSync)), syncKey)
    }

    override suspend fun rememberChangesSentToDesktop(changes: List<SyncEnvelope>) = withContext(Dispatchers.IO) {
        val syncKey = settingsManager.getSyncEncryptionKey()
        changes
            .filter { (it.entityType == SyncType.NOTE || it.entityType == SyncType.DAILY_NOTE) && it.contentJson.isNotEmpty() }
            .forEach { envelope ->
                try {
                    val sentMeta = json.decodeFromString<NoteMetadataEntity>(encryptionManager.decryptPayload(envelope.metadataJson, syncKey))
                    val sentContent = json.decodeFromString<NoteContent>(encryptionManager.decryptPayload(envelope.contentJson, syncKey))
                    blockMergeBaseDao.rememberDecodedBlocksBothSidesHave(sentMeta.noteId, sentContent.blocks)
                } catch (cause: CancellationException) {
                    throw cause
                } catch (cause: Exception) {
                    LanSyncLog.e("rememberChangesSentToDesktop: could not save base copies for ${envelope.entityId}", cause)
                }
            }
    }

    /** Reads the saved changes that are due for another try and deletes the ones that cannot be read. */
    private suspend fun loadChangesReadyToRetry(currentAppVersion: String): List<ChangeWaitingToRetry> =
        try {
            unappliedSyncChangeDao.getChangesReadyToRetry(
                currentAppVersion,
                MAX_FAILED_ATTEMPTS_BEFORE_WAITING_FOR_APP_UPDATE
            ).mapNotNull { waitingChange ->
                try {
                    ChangeWaitingToRetry(
                        envelope = json.decodeFromString<SyncEnvelope>(waitingChange.envelopeJson),
                        failedAttemptsOnThisAppVersion =
                            if (waitingChange.failedOnAppVersion == currentAppVersion) waitingChange.failedAttempts else 0
                    )
                } catch (e: SerializationException) {
                    LanSyncLog.e("applyRemoteChanges: dropping unreadable waiting change for ${waitingChange.entityId} (${e::class.simpleName})")
                    unappliedSyncChangeDao.deleteChange(waitingChange.entityType, waitingChange.entityId)
                    null
                }
            }
        } catch (e: Exception) {
            LanSyncLog.e("applyRemoteChanges: could not load changes waiting to retry: ${e.message}", e)
            emptyList()
        }

    private suspend fun saveChangeToRetryLater(
        envelope: SyncEnvelope,
        currentAppVersion: String,
        waitsForAppUpdate: Boolean,
        failedAttempts: Int
    ): Boolean =
        try {
            if (failedAttempts == MAX_FAILED_ATTEMPTS_BEFORE_WAITING_FOR_APP_UPDATE) {
                LanSyncLog.e("applyRemoteChanges: change for ${envelope.entityId} failed $failedAttempts times, not retrying it again until the app is updated")
            }
            unappliedSyncChangeDao.saveChange(
                UnappliedSyncChangeEntity(
                    entityType = envelope.entityType.name,
                    entityId = envelope.entityId,
                    envelopeJson = json.encodeToString(envelope),
                    failedOnAppVersion = currentAppVersion,
                    failedAt = System.currentTimeMillis(),
                    waitsForAppUpdate = waitsForAppUpdate,
                    failedAttempts = failedAttempts
                )
            )
            true
        } catch (e: Exception) {
            LanSyncLog.e("applyRemoteChanges: could not keep change for ${envelope.entityId} to retry later: ${e.message}", e)
            false
        }

    private suspend fun forgetChangeWaitingToRetry(envelope: SyncEnvelope) {
        try {
            unappliedSyncChangeDao.deleteChange(envelope.entityType.name, envelope.entityId)
        } catch (e: Exception) {
            LanSyncLog.e("applyRemoteChanges: could not remove applied waiting change for ${envelope.entityId}: ${e.message}", e)
        }
    }

    override suspend fun countChangesWaitingToRetry(): Int =
        try {
            unappliedSyncChangeDao.countChangesToRetryOnNextSync()
        } catch (e: Exception) {
            LanSyncLog.e("countChangesWaitingToRetry: could not count changes waiting to retry: ${e.message}", e)
            0
        }

    override suspend fun forgetChangesWaitingToRetry() =
        try {
            unappliedSyncChangeDao.deleteAllChanges()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            LanSyncLog.e("forgetChangesWaitingToRetry: could not clear changes waiting to retry: ${e.message}", e)
        }

    /** Every change on this device since the given time, encrypted and ready to send. */
    override suspend fun collectLocalChanges(since: Long, uploadMedia: Boolean): List<SyncEnvelope> =
        withContext(Dispatchers.IO) {
            if (!syncMethodRule.lanAndSelfHostMaySync()) {
                LanSyncLog.d("collectLocalChanges: skipped, Emberr Cloud syncs this data")
                throw IllegalStateException("LAN Sync is off for data that Emberr Cloud syncs")
            }
            repository.waitUntilDailyNotesAreInAccount()
            try {
                repository.deleteDailyNotesLeftEmpty()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (cause: Exception) {
                LanSyncLog.e("collectLocalChanges: deleting daily notes left empty failed, continuing sync anyway", cause)
            }
            val lastSyncTime = since
            val syncKey = settingsManager.getSyncEncryptionKey()
            val changes = mutableListOf<SyncEnvelope>()
            val modifiedNotes = repository.getNotesModifiedSince(lastSyncTime)

            // Snapshotting the peer's file listing once per collection pass - rather than trusting
            // the "modified since" watermark alone - means a note that keeps reappearing as locally
            // modified (e.g. its watermark advance was lost to an interrupted sync) no longer forces
            // a real re-upload of a file the peer has already confirmed receiving.
            val remoteFileNames = if (uploadMedia) {
                syncClient.listRemoteMedia().map { it.fileName }.toSet()
            } else {
                emptySet()
            }

            credentialVault.allReadableKeys().forEach { key ->
                val encryptedKey = encryptionManager.encryptPayload(json.encodeToString(key), syncKey)
                changes.add(
                    SyncEnvelope(
                        entityId = key.id, entityType = SyncType.CREDENTIAL_KEY,
                        metadataJson = encryptedKey, contentJson = "",
                        updatedAt = key.createdAt, isDeleted = false
                    )
                )
            }

            val modifiedSpaces = spaceDao.getSpacesModifiedSince(lastSyncTime)
            modifiedSpaces.forEach { space ->
                val encryptedSpace =
                    encryptionManager.encryptPayload(json.encodeToString(space), syncKey)
                changes.add(
                    SyncEnvelope(
                        entityId = space.spaceId, entityType = SyncType.SPACE,
                        metadataJson = encryptedSpace, contentJson = "",
                        updatedAt = space.updatedAt, isDeleted = space.isDeleted
                    )
                )
            }

            modifiedNotes.forEach { meta ->
                val content = if (meta.isDaily && meta.dateString != null) {
                    repository.getDailyNoteInSpace(meta.spaceId, meta.dateString)
                } else {
                    repository.getNoteContent(meta.noteId)
                } ?: NoteContent(blocks = emptyList())

                val canvas = if (meta.kind == NoteKind.CANVAS) canvasRepository.loadCanvasIncludingDeleted(meta.noteId) else null

                if (uploadMedia) {
                    uploadLocalMedia(
                        MediaReferenceScanner.extractMediaFileNames(content.blocks) + canvas?.liveImageFileNames().orEmpty() +
                            setOfNotNull(iconImageFileNameOf(meta.icon)),
                        remoteFileNames
                    )

                    val coverPath = meta.coverImagePath
                    if (!meta.isDaily && coverPath != null && coverPath !in remoteFileNames) {
                        val file = File(mediaStorageHelper.getAbsoluteMediaPath(coverPath))
                        if (file.exists()) {
                            launchMediaTransfer(coverPath, MediaTransferPhase.UPLOADING) {
                                val outcome = syncClient.uploadMedia(coverPath, file)
                                if (outcome == MediaTransferOutcome.FAILED) {
                                    LanSyncLog.e("collectLocalChanges: cover image $coverPath failed to upload for ${meta.noteId}")
                                }
                                outcome
                            }
                        }
                    }
                }

                val encryptedMeta =
                    encryptionManager.encryptPayload(json.encodeToString(meta), syncKey)
                val encryptedContent =
                    encryptionManager.encryptPayload(json.encodeToString(content), syncKey)
                val type = if (meta.isDaily) SyncType.DAILY_NOTE else SyncType.NOTE
                val eId =
                    if (meta.isDaily && meta.dateString != null) meta.dateString else meta.noteId

                val embeddedBlocks = if (settingsManager.isAiFeaturesDisabled()) {
                    emptyList()
                } else {
                    database.vectorStoreQueries.getBlocksForNote(meta.noteId).executeAsList()
                        .map { EmbeddedBlockPayload(blockId = it.block_id, chunkText = it.chunk_text, embedding = it.embedding) }
                }
                val encryptedEmbeddedBlocks = if (embeddedBlocks.isEmpty()) {
                    ""
                } else {
                    encryptionManager.encryptPayload(
                        json.encodeToString(ListSerializer(EmbeddedBlockPayload.serializer()), embeddedBlocks),
                        syncKey
                    )
                }

                val encryptedCanvas = if (canvas != null) {
                    encryptionManager.encryptPayload(json.encodeToString(canvas), syncKey)
                } else {
                    ""
                }

                val encryptedBlockPositions = encryptionManager.encryptPayload(
                    json.encodeToString(repository.getSavedBlockPositions(meta.noteId)),
                    syncKey
                )

                changes.add(
                    SyncEnvelope(
                        entityId = eId,
                        entityType = type,
                        metadataJson = encryptedMeta,
                        contentJson = encryptedContent,
                        updatedAt = meta.updatedAt,
                        isDeleted = meta.trashedAt != null,
                        embeddedBlocksJson = encryptedEmbeddedBlocks,
                        canvasJson = encryptedCanvas,
                        blockPositionsJson = encryptedBlockPositions,
                        mergeBasesJson = encryptedMergeBasesOf(meta, lastSyncTime, syncKey)
                    )
                )
            }

            // Collects folders modified since lastSyncTime.
            val modifiedFolders = repository.getFoldersModifiedSince(lastSyncTime)
            modifiedFolders.forEach { folder ->
                val encryptedFolder =
                    encryptionManager.encryptPayload(json.encodeToString(folder), syncKey)
                changes.add(
                    SyncEnvelope(
                        entityId = folder.folderId, entityType = SyncType.FOLDER,
                        metadataJson = encryptedFolder, contentJson = "",
                        updatedAt = folder.updatedAt, isDeleted = folder.isDeleted
                    )
                )
            }

            val modifiedTaskOccurrenceChanges = taskOccurrenceChangeDao.getChangesModifiedSinceIncludingDeleted(lastSyncTime)
            modifiedTaskOccurrenceChanges.forEach { taskOccurrenceChange ->
                val encryptedTaskOccurrenceChange =
                    encryptionManager.encryptPayload(json.encodeToString(taskOccurrenceChange), syncKey)
                changes.add(
                    SyncEnvelope(
                        entityId = "${taskOccurrenceChange.blockId}|${taskOccurrenceChange.occurrenceDate}",
                        entityType = SyncType.EVENT_EXCEPTION,
                        metadataJson = encryptedTaskOccurrenceChange, contentJson = "",
                        updatedAt = taskOccurrenceChange.updatedAt, isDeleted = taskOccurrenceChange.isDeleted
                    )
                )
            }

            val eventsConvertedFromDeletedTasks = calendarEventRepository.getEventSyncPayloadsConvertedFromTasksDeletedSince(lastSyncTime)
            val eventsToSend = (calendarEventRepository.getEventsModifiedSinceIncludingDeleted(lastSyncTime) +
                eventsConvertedFromDeletedTasks.map { payload -> payload.event }).distinctBy { event -> event.eventId }
            eventsToSend.forEach { event ->
                val encryptedEvent = encryptionManager.encryptPayload(json.encodeToString(event), syncKey)
                changes.add(
                    SyncEnvelope(
                        entityId = event.eventId,
                        entityType = SyncType.EVENT,
                        metadataJson = encryptedEvent, contentJson = "",
                        updatedAt = event.updatedAt, isDeleted = event.isDeleted
                    )
                )
            }

            val eventChangesToSend = (calendarEventRepository.getEventChangesModifiedSinceIncludingDeleted(lastSyncTime) +
                eventsConvertedFromDeletedTasks.flatMap { payload -> payload.changes }).distinctBy { change -> change.eventId to change.occurrenceDate }
            eventChangesToSend.forEach { change ->
                val encryptedChange = encryptionManager.encryptPayload(json.encodeToString(change), syncKey)
                changes.add(
                    SyncEnvelope(
                        entityId = "${change.eventId}|${change.occurrenceDate}",
                        entityType = SyncType.EVENT_CHANGE,
                        metadataJson = encryptedChange, contentJson = "",
                        updatedAt = change.updatedAt, isDeleted = change.isDeleted
                    )
                )
            }

            // Collects permanently deleted note tombstones.
            val modifiedTombstones = repository.getNoteTombstonesModifiedSince(lastSyncTime)
            modifiedTombstones.forEach { tombstone ->
                val payload = NoteTombstonePayload(
                    noteId = tombstone.noteId,
                    spaceId = tombstone.spaceId,
                    isDaily = tombstone.isDaily,
                    dateString = tombstone.dateString,
                    deletedAt = tombstone.deletedAt
                )
                val encryptedPayload =
                    encryptionManager.encryptPayload(json.encodeToString(payload), syncKey)
                changes.add(
                    SyncEnvelope(
                        entityId = tombstone.noteId, entityType = SyncType.NOTE_TOMBSTONE,
                        metadataJson = encryptedPayload, contentJson = "",
                        updatedAt = tombstone.deletedAt, isDeleted = true
                    )
                )
            }

            inboxItemStateStore.statesChangedSince(lastSyncTime).forEach { state ->
                val encryptedState = encryptionManager.encryptPayload(json.encodeToString(state), syncKey)
                changes.add(
                    SyncEnvelope(
                        entityId = state.itemKey, entityType = SyncType.INBOX_ITEM_STATE,
                        metadataJson = encryptedState, contentJson = "",
                        updatedAt = state.updatedAt, isDeleted = false
                    )
                )
            }

            birthdayReminderSettingsRepository.savedSettingsRows()
                .filter { settings -> settings.updatedAt > lastSyncTime }
                .forEach { settings ->
                    val encryptedSettings = encryptionManager.encryptPayload(json.encodeToString(settings), syncKey)
                    changes.add(
                        SyncEnvelope(
                            entityId = settings.settingsId, entityType = SyncType.BIRTHDAY_REMINDER_SETTINGS,
                            metadataJson = encryptedSettings, contentJson = "",
                            updatedAt = settings.updatedAt, isDeleted = false
                        )
                    )
                }

            // Collects plugin switches modified since lastSyncTime.
            pluginSettingsRepository.savedSettingsRows()
                .filter { setting -> setting.updatedAt > lastSyncTime }
                .forEach { setting ->
                    val encryptedSetting = encryptionManager.encryptPayload(json.encodeToString(setting), syncKey)
                    changes.add(
                        SyncEnvelope(
                            entityId = setting.pluginId, entityType = SyncType.PLUGIN_SETTING,
                            metadataJson = encryptedSetting, contentJson = "",
                            updatedAt = setting.updatedAt, isDeleted = false
                        )
                    )
                }

            // Collects the defaults for new items modified since lastSyncTime.
            newItemDefaultsRepository.savedSettingsRows()
                .filter { setting -> setting.updatedAt > lastSyncTime }
                .forEach { setting ->
                    val encryptedSetting = encryptionManager.encryptPayload(json.encodeToString(setting), syncKey)
                    changes.add(
                        SyncEnvelope(
                            entityId = setting.settingId, entityType = SyncType.NEW_ITEM_DEFAULT,
                            metadataJson = encryptedSetting, contentJson = "",
                            updatedAt = setting.updatedAt, isDeleted = false
                        )
                    )
                }

            // Collects categories modified since lastSyncTime.
            val modifiedCategories = repository.getCategoriesModifiedSince(lastSyncTime)
            modifiedCategories.forEach { category ->
                val encryptedCategory =
                    encryptionManager.encryptPayload(json.encodeToString(category), syncKey)
                changes.add(
                    SyncEnvelope(
                        entityId = category.categoryId, entityType = SyncType.CATEGORY,
                        metadataJson = encryptedCategory, contentJson = "",
                        updatedAt = category.updatedAt, isDeleted = category.isDeleted
                    )
                )
            }

            val modifiedPropertyTags = propertyRepository.getPropertyTagsModifiedSince(lastSyncTime)
            modifiedPropertyTags.forEach { tag ->
                val encryptedTag =
                    encryptionManager.encryptPayload(json.encodeToString(tag), syncKey)
                changes.add(
                    SyncEnvelope(
                        entityId = tag.tagId, entityType = SyncType.PROPERTY_TAG,
                        metadataJson = encryptedTag, contentJson = "",
                        updatedAt = tag.updatedAt, isDeleted = tag.isDeleted
                    )
                )
            }

            val modifiedCustomProperties = propertyRepository.getCustomPropertiesModifiedSince(lastSyncTime)
            modifiedCustomProperties.forEach { property ->
                val encryptedProperty =
                    encryptionManager.encryptPayload(json.encodeToString(property), syncKey)
                changes.add(
                    SyncEnvelope(
                        entityId = property.propertyId, entityType = SyncType.CUSTOM_PROPERTY,
                        metadataJson = encryptedProperty, contentJson = "",
                        updatedAt = property.updatedAt, isDeleted = property.isDeleted
                    )
                )
            }

            // Collects chat sessions modified since lastSyncTime (so the delete itself propagates as a change).
            val modifiedSessions = chatSessionDao.getSessionsModifiedSince(lastSyncTime)
            modifiedSessions.forEach { session ->
                val encryptedSession =
                    encryptionManager.encryptPayload(json.encodeToString(session), syncKey)
                changes.add(
                    SyncEnvelope(
                        entityId = session.id, entityType = SyncType.CHAT_SESSION,
                        metadataJson = encryptedSession, contentJson = "",
                        updatedAt = session.updatedAt, isDeleted = session.isDeleted
                    )
                )
            }

            for (provider in ExternalAiProvider.entries) {
                val localConfig = aiSettingsRepository.getProviderConfig(provider)
                val localTombstone = selfHostDeletedApiConfigDao.getTombstoneByProvider(provider.name)
                val isDeleted = localConfig == null ||
                    (localTombstone != null && localTombstone.deletedAt >= localConfig.updatedAt)
                val updatedAt = maxOf(localConfig?.updatedAt ?: 0L, localTombstone?.deletedAt ?: 0L)
                if (updatedAt <= lastSyncTime) continue

                val entry = if (isDeleted) {
                    ApiConfigSyncEntry(
                        provider = provider.name, apiKey = "", model = "", baseUrl = null,
                        updatedAt = updatedAt, isDeleted = true
                    )
                } else {
                    ApiConfigSyncEntry(
                        provider = provider.name,
                        apiKey = localConfig.apiKey,
                        model = localConfig.model,
                        baseUrl = localConfig.baseUrl,
                        updatedAt = localConfig.updatedAt
                    )
                }
                val encryptedEntry = encryptionManager.encryptPayload(json.encodeToString(entry), syncKey)
                changes.add(
                    SyncEnvelope(
                        entityId = provider.name, entityType = SyncType.EXTERNAL_API_CONFIG,
                        metadataJson = encryptedEntry, contentJson = "",
                        updatedAt = updatedAt, isDeleted = isDeleted
                    )
                )
            }

            val localCategoryOrders = bookmarkCategoryOrderStore.getAllOrders()
            val newestCategoryOrderChange =
                localCategoryOrders.ordersBySpaceId.values.maxOfOrNull { it.updatedAt } ?: 0L
            if (newestCategoryOrderChange > lastSyncTime) {
                val encryptedOrder =
                    encryptionManager.encryptPayload(json.encodeToString(localCategoryOrders), syncKey)
                changes.add(
                    SyncEnvelope(
                        entityId = BOOKMARK_CATEGORY_ORDER_ENTITY_ID,
                        entityType = SyncType.BOOKMARK_CATEGORY_ORDER,
                        metadataJson = encryptedOrder, contentJson = "",
                        updatedAt = newestCategoryOrderChange, isDeleted = false
                    )
                )
            }

            val localFavoriteOrders = favoriteNoteOrderStore.getAllOrders()
            val newestFavoriteOrderChange =
                localFavoriteOrders.ordersBySpaceId.values.maxOfOrNull { it.updatedAt } ?: 0L
            if (newestFavoriteOrderChange > lastSyncTime) {
                val encryptedFavoriteOrder =
                    encryptionManager.encryptPayload(json.encodeToString(localFavoriteOrders), syncKey)
                changes.add(
                    SyncEnvelope(
                        entityId = FAVORITE_NOTE_ORDER_ENTITY_ID,
                        entityType = SyncType.FAVORITE_NOTE_ORDER,
                        metadataJson = encryptedFavoriteOrder, contentJson = "",
                        updatedAt = newestFavoriteOrderChange, isDeleted = false
                    )
                )
            }

            return@withContext changes
        }
}

private enum class RemoteChangeOutcome { APPLIED, CANNOT_BE_READ, TRY_AGAIN }

private class ChangeWaitingToRetry(val envelope: SyncEnvelope, val failedAttemptsOnThisAppVersion: Int)

private const val MAX_FAILED_ATTEMPTS_BEFORE_WAITING_FOR_APP_UPDATE = 20

private const val MAX_SIMULTANEOUS_MEDIA_TRANSFERS = 3

private val SYNC_LOCK_MAX_WAIT = 10.seconds
