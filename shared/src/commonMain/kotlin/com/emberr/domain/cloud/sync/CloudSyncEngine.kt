// Runs a full Emberr Cloud sync: pulls and applies what changed, then sends this device's changes.
package com.emberr.domain.cloud.sync

import com.emberr.core.coroutines.stopAndWait
import com.emberr.data.local.room.dao.CloudItemDao
import com.emberr.data.local.room.dao.CloudMediaLockDao
import com.emberr.data.local.room.dao.CloudSpaceDao
import com.emberr.data.local.room.dao.FolderDao
import com.emberr.data.local.room.dao.SpaceDao
import com.emberr.data.local.room.entity.ACCOUNT_SPACE_ID
import com.emberr.data.local.room.entity.CloudItemEntity
import com.emberr.data.local.room.entity.CloudMediaLockEntity
import com.emberr.data.local.room.entity.CloudSpaceEntity
import com.emberr.data.local.room.entity.FolderEntity
import com.emberr.data.local.room.entity.PLACEHOLDER_SPACE_UPDATED_AT
import com.emberr.data.local.room.entity.SpaceEntity
import com.emberr.domain.calendar.TaskToEventConverter
import com.emberr.domain.cloud.account.CloudAccountRepository
import com.emberr.domain.cloud.account.CloudAccountStorage
import com.emberr.domain.cloud.api.CloudApiClient
import com.emberr.domain.cloud.api.CloudApiErrorCode
import com.emberr.domain.cloud.api.CloudApiException
import com.emberr.domain.cloud.api.CloudBlobTransferException
import com.emberr.domain.cloud.api.CloudChanges
import com.emberr.domain.cloud.api.CloudRemoteItem
import com.emberr.domain.cloud.api.CloudRemoteMediaLock
import com.emberr.domain.cloud.api.CloudServerUnreachableException
import com.emberr.domain.cloud.api.CloudSpaceKind
import com.emberr.domain.cloud.api.CloudWriteResult
import com.emberr.domain.cloud.api.fromBase64
import com.emberr.domain.cloud.api.toBase64
import com.emberr.domain.cloud.crypto.CloudDecryptionException
import com.emberr.domain.cloud.crypto.CloudEncryptedBytes
import com.emberr.domain.cloud.keys.CloudItemKeyManager
import com.emberr.domain.cloud.keys.CloudItemType
import com.emberr.domain.dataside.SyncMethodRule
import com.emberr.domain.repository.AccountMergeResult
import com.emberr.domain.repository.CalendarTaskRepository
import com.emberr.domain.repository.NoteRepository
import com.emberr.domain.selfhost.merge.mergeFolders
import com.emberr.domain.selfhost.merge.mergeSpaces
import com.emberr.domain.selfhost.sync.SelfHostSyncProgress
import com.emberr.domain.selfhost.translation.NotePayloadSyncException
import com.emberr.domain.space.SpaceRepository
import com.emberr.domain.sync.SyncNetworkRule
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlin.concurrent.Volatile
import kotlin.time.Clock

private class PulledChanges(
    val items: List<CloudRemoteItem>,
    val mediaLocks: List<CloudRemoteMediaLock>,
    val latestRevision: Long,
    val isFullList: Boolean
)

private data class MediaLockPlace(val mediaId: String, val noteId: String)

private class FolderKeyToSend(val openKey: ByteArray, val lockedKey: CloudEncryptedBytes)

/** Decides when a sync pass may run, runs it one at a time, and reports how it went. */
class CloudSyncEngine(
    private val apiClient: CloudApiClient,
    private val accountStorage: CloudAccountStorage,
    private val accountRepository: CloudAccountRepository,
    private val itemKeyManager: CloudItemKeyManager,
    private val cloudSpaceDao: CloudSpaceDao,
    private val cloudItemDao: CloudItemDao,
    private val cloudMediaLockDao: CloudMediaLockDao,
    private val spaceDao: SpaceDao,
    private val folderDao: FolderDao,
    private val spaceRepository: SpaceRepository,
    private val noteRepository: NoteRepository,
    private val calendarTaskRepository: CalendarTaskRepository,
    private val taskToEventConverter: TaskToEventConverter,
    private val noteSync: CloudNoteSync,
    private val listSync: CloudListSync,
    private val chatSync: CloudChatSync,
    private val eventSync: CloudCalendarEventSync,
    private val credentialKeySync: CloudCredentialKeySync,
    private val mediaSync: CloudMediaSync,
    private val localChanges: CloudLocalChanges,
    private val syncMethodRule: SyncMethodRule,
    private val syncNetworkRule: SyncNetworkRule,
    forgetCloudSyncRecords: suspend () -> Unit
) {

    private val payloadJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val streamRecords = CloudStreamRecords(itemKeyManager, cloudItemDao)
    private val cloudCopyRemoval = CloudCopyRemovalCheck(
        latestSubscription = { accountRepository.accountDetails.value?.subscription },
        forgetCloudSyncRecords = forgetCloudSyncRecords
    )
    private val missingSpacesRecovery = CloudMissingSpacesRecovery(
        cloudSpaceDao = cloudSpaceDao,
        refreshAndFindRemovedCloudCopy = ::refreshAndFindRemovedCloudCopy,
        forgetCloudSyncRecords = forgetCloudSyncRecords
    )

    private val mutableStatus = MutableStateFlow(CloudSyncStatus())
    val status: StateFlow<CloudSyncStatus> = mutableStatus.asStateFlow()

    val mediaSyncProgress: StateFlow<SelfHostSyncProgress?> = mediaSync.progress

    val mediaPassDetails: StateFlow<CloudMediaPassDetails?> = mediaSync.details

    private val mediaPassScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mediaPassStartLock = Mutex()

    @Volatile
    private var mediaPassLauncher: CloudMediaPassLauncher? = null

    @Volatile
    var isPausedUntilAppRestart = false
        private set

    fun useMediaPassLauncher(launcher: CloudMediaPassLauncher) {
        mediaPassLauncher = launcher
    }

    suspend fun syncNow(): CloudSyncResult = runPass(waitForRunningPass = false)

    /** Runs a pass when sync is allowed, recovers once from missing spaces, and starts the media pass after it. */
    private suspend fun runPass(waitForRunningPass: Boolean): CloudSyncResult = withContext(Dispatchers.IO) {
        if (!syncMethodRule.cloudMaySync()) return@withContext rememberResult(syncMethodRule.resultWhenCloudMayNotSync)
        cloudCopyRemovedResultOrNull()?.let { removed -> return@withContext rememberResult(removed) }
        if (!syncNetworkRule.isOnAllowedNetwork()) return@withContext rememberResult(CloudSyncResult.WaitingForAllowedNetwork)
        val result = when (val outcome = missingSpacesRecovery.runPassAndRecoverOnce { runPassWithLock(waitForRunningPass) }) {
            is CloudPassOutcome.AnotherPassIsRunning -> return@withContext CloudSyncResult.Busy
            is CloudPassOutcome.Finished -> resultAfterCheckingTheSubscription(outcome.result, passError = null)
            is CloudPassOutcome.Stopped -> resultAfterCheckingTheSubscription(resultForFailedPass(outcome.error), outcome.error)
        }
        rememberResult(result)
        startMediaPassUnlessRunning()
        result
    }

    /** Runs one pass while holding the pass lock, which is free again when this returns. */
    private suspend fun runPassWithLock(waitForRunningPass: Boolean): CloudPassOutcome {
        if (waitForRunningPass) {
            CloudSyncPassLock.mutex.lock()
        } else if (!CloudSyncPassLock.mutex.tryLock()) {
            return CloudPassOutcome.AnotherPassIsRunning
        }
        return try {
            mutableStatus.update { it.copy(isSyncing = true) }
            noteRepository.waitUntilDailyNotesAreInAccount()
            CloudPassOutcome.Finished(syncWhilePassLockHeld())
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            CloudPassOutcome.Stopped(error)
        } finally {
            CloudSyncPassLock.mutex.unlock()
            mutableStatus.update { it.copy(isSyncing = false) }
        }
    }

    private suspend fun cloudCopyRemovedResultOrNull(): CloudSyncResult.CloudCopyRemoved? {
        if (cloudCopyRemoval.isCloudCopyRemoved()) accountRepository.refreshAccountDetails()
        return cloudCopyRemoval.forgetRecordsIfCloudCopyRemoved()
    }

    /** Swaps the result for CloudCopyRemoved when a refusal or a space not found came from an ended trial. */
    private suspend fun resultAfterCheckingTheSubscription(passResult: CloudSyncResult, passError: Throwable?): CloudSyncResult {
        val spaceWasNotFound = passError is CloudApiException && passError.code == CloudApiErrorCode.NOT_FOUND
        if (passResult !is CloudSyncResult.UploadsRefused && !spaceWasNotFound) return passResult
        return refreshAndFindRemovedCloudCopy() ?: passResult
    }

    /** Asks the server for the subscription; when the cloud copy is gone, forgets the sync records and says since when. */
    private suspend fun refreshAndFindRemovedCloudCopy(): CloudSyncResult.CloudCopyRemoved? {
        accountRepository.refreshAccountDetails()
        return cloudCopyRemoval.forgetRecordsIfCloudCopyRemoved()
    }

    suspend fun waitForRunningMediaPass() {
        mediaPassScope.coroutineContext.job.children.forEach { pass -> pass.join() }
    }

    internal suspend fun startMediaPassUnlessRunning() {
        mediaPassStartLock.withLock {
            if (CloudMediaPassLock.runningPass?.isActive == true) return@withLock
            if (mediaPassLauncher?.tryToLaunchInItsOwnJob() == true) return@withLock
            CloudMediaPassLock.runningPass = mediaPassScope.launch { runMediaPass(beforeTransferringFiles = {}) }
        }
    }

    suspend fun runMediaPassInThisJob(beforeTransferringFiles: suspend () -> Unit) {
        coroutineScope {
            mediaPassStartLock.withLock {
                if (CloudMediaPassLock.runningPass?.isActive == true) return@withLock
                CloudMediaPassLock.runningPass = launch { runMediaPass(beforeTransferringFiles) }
            }
        }
    }

    /** Sends and fetches media files when sync is allowed and no other media pass runs. */
    private suspend fun runMediaPass(beforeTransferringFiles: suspend () -> Unit) {
        if (isPausedUntilAppRestart || !syncMethodRule.cloudMaySync() || cloudCopyRemoval.isCloudCopyRemoved()) return
        if (!CloudMediaPassLock.mutex.tryLock()) return
        try {
            val sessionToken = accountStorage.getSessionToken() ?: return
            val masterKey = accountStorage.getMasterKey() ?: return
            val streams = cloudSpaceDao.getAllSpaces().map { savedSpace -> openStream(savedSpace, masterKey) }
            val passResult = mediaSync.syncMedia(sessionToken, streams, beforeTransferringFiles)
            mutableStatus.update { it.copy(lastMediaPass = passResult) }
            if (passResult.uploadsRefusedReason != null) accountRepository.refreshAccountDetails()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (caughtError: Exception) {
            val error = if (syncNetworkRule.isOnAllowedNetwork()) caughtError else CloudWaitingForAllowedNetworkException()
            val passResult = CloudMediaPassResult(
                finishedAtMillis = Clock.System.now().toEpochMilliseconds(),
                filesTooLargeCount = 0,
                filesNotSentCount = 0,
                filesNotReceivedCount = 0,
                filesWaitingForUploadCount = 0,
                stoppedBeforeTheEnd = true,
                lastProblem = CloudMediaProblem.StepFailed(CloudMediaStep.WHOLE_PASS, mediaFailureOf(error))
            )
            mutableStatus.update { it.copy(lastMediaPass = passResult) }
            if (error is CloudWaitingForAllowedNetworkException) rememberResult(CloudSyncResult.WaitingForAllowedNetwork)
            if (error is CloudUpdateRequiredException || (error is CloudApiException && error.code == CloudApiErrorCode.UPGRADE_REQUIRED)) {
                rememberResult(CloudSyncResult.UpdateRequired)
            }
        } finally {
            CloudMediaPassLock.mutex.unlock()
        }
    }

    suspend fun syncAutomatically(): CloudSyncResult? =
        if (isPausedUntilAppRestart) null else syncNow()

    /** Runs a pass only when sync is allowed and something changed here or on the server; null when there was nothing to do. */
    suspend fun syncAutomaticallyIfThereIsWork(
        waitForRunningPass: Boolean = false,
        beforeSyncing: suspend () -> Unit = {}
    ): CloudSyncResult? =
        withContext(Dispatchers.IO) {
            if (isPausedUntilAppRestart) return@withContext null
            if (!syncMethodRule.cloudMaySync()) return@withContext rememberResult(syncMethodRule.resultWhenCloudMayNotSync)
            cloudCopyRemovedResultOrNull()?.let { removed -> return@withContext rememberResult(removed) }
            if (!syncNetworkRule.isOnAllowedNetwork()) return@withContext rememberResult(CloudSyncResult.WaitingForAllowedNetwork)
            val hasWork = try {
                thereIsWorkToSync()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                return@withContext rememberResult(resultForFailedPass(error))
            }
            if (!hasWork) return@withContext null
            beforeSyncing()
            runPass(waitForRunningPass)
        }

    fun forgetStatus() {
        mutableStatus.value = CloudSyncStatus()
    }

    /** Stops the running media pass, waits until it has stopped, and lets no other one start. */
    suspend fun stopForGood() {
        mediaPassScope.stopAndWait()
    }

    /** Whether the server or this device has changes, or the server lost a space this device still has saved. */
    private suspend fun thereIsWorkToSync(): Boolean {
        val sessionToken = accountStorage.getSessionToken() ?: return false
        val spacesOnServer = apiClient.fetchSyncState(sessionToken)
        val savedSpaces = cloudSpaceDao.getAllSpaces()
        if (spaceRefsMissingOnServer(savedSpaces, spacesOnServer).isNotEmpty()) return true
        return cloudSyncHasWork(
            latestRevisionsBySpaceId = spacesOnServer.associate { it.clientSpaceId to it.latestRevision },
            lastRevisionsSeenBySpaceId = savedSpaces.associate { it.appSpaceId to it.lastRevisionSeen },
            localChangesAreWaiting = localChanges.areWaiting(savedSpaces)
        )
    }

    private fun rememberResult(result: CloudSyncResult): CloudSyncResult {
        if (result == CloudSyncResult.UpdateRequired) isPausedUntilAppRestart = true
        mutableStatus.update { status ->
            when (result) {
                is CloudSyncResult.Done -> status.copy(
                    lastSyncedAtMillis = Clock.System.now().toEpochMilliseconds(),
                    lastProblem = result.takeIf { it.notSentCount > 0 }
                )
                is CloudSyncResult.UploadsRefused -> status.copy(
                    lastSyncedAtMillis = Clock.System.now().toEpochMilliseconds(),
                    lastProblem = result
                )
                else -> status.copy(lastProblem = result)
            }
        }
        return result
    }

    /** Turns the error that stopped a pass into the result shown to the user, without the error's own text. */
    private suspend fun resultForFailedPass(error: Throwable): CloudSyncResult = when (error) {
        is CloudApiException -> when (error.code) {
            CloudApiErrorCode.INVALID_TOKEN -> try {
                accountRepository.clearLocalAccount()
                CloudSyncResult.NotSignedIn
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                CloudSyncResult.Failed(CloudSyncProblem.SignedOutButRecordsNotCleared)
            }
            CloudApiErrorCode.UPGRADE_REQUIRED -> CloudSyncResult.UpdateRequired
            else -> CloudSyncResult.Failed(CloudSyncProblem.CloudRefusedSync(error.code.toString()))
        }
        is CloudSpacesMissingException ->
            CloudSyncResult.Failed(CloudSyncProblem.CloudRefusedSync(CloudApiErrorCode.NOT_FOUND.toString()))
        is CloudServerUnreachableException -> CloudSyncResult.Failed(CloudSyncProblem.ServerUnreachable)
        is CloudBlobTransferException ->
            CloudSyncResult.Failed(CloudSyncProblem.StorageLinkRefused(error.httpStatus))
        is CloudUpdateRequiredException -> CloudSyncResult.UpdateRequired
        is CloudDecryptionException, is CloudKeyNotFoundException ->
            CloudSyncResult.Failed(CloudSyncProblem.CouldNotDecrypt)
        is NotePayloadSyncException -> CloudSyncResult.Failed(CloudSyncProblem.NoteUnreadable)
        is CloudLocalDataBusyException -> CloudSyncResult.Busy
        else -> CloudSyncResult.Failed(CloudSyncProblem.SomethingWentWrong)
    }

    /** One whole pass: pulls every stream, applies it, then sends; credential keys go before any note. */
    private suspend fun syncWhilePassLockHeld(): CloudSyncResult {
        val sessionToken = accountStorage.getSessionToken() ?: return CloudSyncResult.NotSignedIn
        val masterKey = accountStorage.getMasterKey() ?: return CloudSyncResult.NotSignedIn
        val counts = SyncPassCounts()

        val streams = registerAndOpenStreams(sessionToken, masterKey, counts)
        if (streams.none { it.isAccountStream }) return counts.passResult()
        val pulledChangesByStream = streams.map { stream -> stream to fetchEveryChangedItem(sessionToken, stream) }
        val pulledItemsByStream = pulledChangesByStream.map { (stream, pulledChanges) ->
            val prunedTombstones = if (pulledChanges.isFullList) {
                tombstonesPrunedFromFullList(stream.rowsByItemId.values, pulledChanges.items)
            } else {
                emptyList()
            }
            stream to (pulledChanges.items + prunedTombstones)
        }
        pulledItemsByStream.forEach { (_, items) -> items.forEach(::checkThisAppCanRead) }
        val itemsNotYetAppliedByStream = pulledItemsByStream.map { (stream, items) ->
            stream to items.filter { item -> item.revision != stream.rowsByItemId[item.itemId]?.revision }
        }
        itemsNotYetAppliedByStream.forEach { (stream, items) -> applyPulledSpaceAndFolders(stream, items, counts) }
        moveActiveSpaceIfSpacesChanged(counts)
        credentialKeySync.syncKeys(sessionToken, itemsNotYetAppliedByStream, counts)
        noteSync.applyPulledNotes(sessionToken, streams, itemsNotYetAppliedByStream, counts)
        val listPass = listSync.applyPulledLists(itemsNotYetAppliedByStream, counts)
        chatSync.applyPulledChats(itemsNotYetAppliedByStream, counts)
        eventSync.applyPulledEvents(itemsNotYetAppliedByStream, counts)
        pulledChangesByStream.forEach { (stream, pulledChanges) ->
            savePulledMediaLocks(stream, pulledChanges.mediaLocks)
            cloudSpaceDao.updateLastRevisionSeen(stream.appSpaceId, pulledChanges.latestRevision)
        }

        val accountMerge = mergeDailyNotesIntoAccount()
        taskToEventConverter.convertImportedTasks()
        calendarTaskRepository.moveFirstDayDoneStateOntoTaskBlocks()
        deleteDailyNotesLeftEmpty()
        streams.filterNot { it.isAccountStream }.forEach { stream -> pushStream(sessionToken, stream, counts) }
        noteSync.pushNotes(sessionToken, streams, counts)
        listSync.pushLists(
            sessionToken = sessionToken,
            streams = streams,
            pass = listPass,
            categoriesChangedByAccountMerge = accountMerge?.categoriesChanged == true,
            counts = counts
        )
        chatSync.pushChats(sessionToken, streams, counts)
        eventSync.pushEvents(sessionToken, streams, counts)
        moveActiveSpaceIfSpacesChanged(counts)

        return counts.passResult()
    }

    private suspend fun mergeDailyNotesIntoAccount(): AccountMergeResult? =
        try {
            withLocalDataLock { noteRepository.mergeDailyNotesAndCategoriesIntoAccountWhileSyncLockHeld() }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            null
        }

    private suspend fun deleteDailyNotesLeftEmpty() {
        try {
            noteRepository.deleteDailyNotesLeftEmpty()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
        }
    }

    private suspend fun moveActiveSpaceIfSpacesChanged(counts: SyncPassCounts) {
        if (!counts.spacesChanged) return
        withLocalDataLock { spaceRepository.moveActiveSpaceIfItNoLongerExists() }
        counts.spacesChanged = false
    }

    /** Registers spaces Cloud lacks and saves ones new to this device; stops when a saved space is gone from the server. */
    private suspend fun registerAndOpenStreams(sessionToken: String, masterKey: ByteArray, counts: SyncPassCounts): List<CloudStream> {
        val registeredSpaceIds = cloudSpaceDao.getAllSpaces().map { it.appSpaceId }.toMutableSet()
        val spaceIdsToRegister = spaceDao.getAllSpacesOnce().map { it.spaceId }.filter { it != ACCOUNT_SPACE_ID } + ACCOUNT_SPACE_ID
        spaceIdsToRegister.filterNot { it in registeredSpaceIds }.forEach { appSpaceId ->
            counts.writeUnlessUploadsRefused { registerSpace(sessionToken, masterKey, appSpaceId) } ?: return@forEach
            registeredSpaceIds += appSpaceId
        }

        val spacesOnServer = apiClient.fetchSyncState(sessionToken)
        val missingSpaceRefs = spaceRefsMissingOnServer(cloudSpaceDao.getAllSpaces(), spacesOnServer)
        if (missingSpaceRefs.isNotEmpty()) throw CloudSpacesMissingException(missingSpaceRefs)
        spacesOnServer.forEach { remoteSpace ->
            if (remoteSpace.kind == null) throw CloudUpdateRequiredException()
            if (remoteSpace.clientSpaceId !in registeredSpaceIds) {
                cloudSpaceDao.upsertSpace(
                    CloudSpaceEntity(
                        appSpaceId = remoteSpace.clientSpaceId,
                        spaceRef = remoteSpace.spaceRef,
                        encryptedKey = remoteSpace.lockedSpaceKey.cipherText.toBase64(),
                        encryptedKeyNonce = remoteSpace.lockedSpaceKey.nonce.toBase64()
                    )
                )
                registeredSpaceIds += remoteSpace.clientSpaceId
            }
        }

        return cloudSpaceDao.getAllSpaces().map { savedSpace -> openStream(savedSpace, masterKey) }
    }

    private suspend fun registerSpace(sessionToken: String, masterKey: ByteArray, appSpaceId: String) {
        val newSpaceKey = itemKeyManager.newItemKey()
        val lockedSpaceKey = itemKeyManager.lockChildKey(
            childKey = newSpaceKey,
            childId = appSpaceId,
            parentKey = masterKey,
            parentId = CloudItemKeyManager.MASTER_KEY_PARENT_ID
        )
        val kind = if (appSpaceId == ACCOUNT_SPACE_ID) CloudSpaceKind.ACCOUNT else CloudSpaceKind.SPACE
        val registeredSpace = apiClient.registerSpace(sessionToken, appSpaceId, kind, lockedSpaceKey)
        cloudSpaceDao.upsertSpace(
            CloudSpaceEntity(
                appSpaceId = appSpaceId,
                spaceRef = registeredSpace.spaceRef,
                encryptedKey = registeredSpace.lockedSpaceKey.cipherText.toBase64(),
                encryptedKeyNonce = registeredSpace.lockedSpaceKey.nonce.toBase64()
            )
        )
    }

    private suspend fun openStream(savedSpace: CloudSpaceEntity, masterKey: ByteArray): CloudStream {
        val spaceKey = itemKeyManager.unlockChildKey(
            lockedChildKey = CloudEncryptedBytes(
                savedSpace.encryptedKey.fromBase64(),
                savedSpace.encryptedKeyNonce.fromBase64()
            ),
            childId = savedSpace.appSpaceId,
            parentKey = masterKey,
            parentId = CloudItemKeyManager.MASTER_KEY_PARENT_ID
        )
        return CloudStream(
            appSpaceId = savedSpace.appSpaceId,
            spaceRef = savedSpace.spaceRef,
            lastRevisionSeen = savedSpace.lastRevisionSeen,
            rowsByItemId = cloudItemDao.getItemsInSpace(savedSpace.spaceRef).associateBy { it.itemId }.toMutableMap(),
            openKeys = mutableMapOf(savedSpace.appSpaceId to spaceKey)
        )
    }

    private suspend fun applyPulledSpaceAndFolders(stream: CloudStream, itemsNotYetApplied: List<CloudRemoteItem>, counts: SyncPassCounts) {
        if (stream.isAccountStream) return
        itemsNotYetApplied
            .filter { it.itemType == CloudItemType.SPACE && it.itemId == stream.appSpaceId }
            .forEach { item -> applyPulledSpace(stream, item, counts) }
        parentsBeforeChildren(
            items = itemsNotYetApplied.filter { it.itemType == CloudItemType.FOLDER },
            idOf = { it.itemId },
            parentIdOf = { it.parentId }
        ).forEach { item -> applyPulledFolder(stream, item, counts) }
    }

    private suspend fun fetchEveryChangedItem(sessionToken: String, stream: CloudStream): PulledChanges {
        val newestItemsById = LinkedHashMap<String, CloudRemoteItem>()
        val newestMediaLocksByPlace = LinkedHashMap<MediaLockPlace, CloudRemoteMediaLock>()
        var since = stream.lastRevisionSeen
        var isFullList = false
        while (true) {
            when (val changes = apiClient.fetchChanges(sessionToken, stream.spaceRef, since)) {
                is CloudChanges.ResyncRequired -> {
                    newestItemsById.clear()
                    newestMediaLocksByPlace.clear()
                    since = 0L
                    isFullList = true
                }
                is CloudChanges.Page -> {
                    changes.items.forEach { item ->
                        val alreadyPulled = newestItemsById[item.itemId]
                        if (alreadyPulled == null || item.revision > alreadyPulled.revision) {
                            newestItemsById[item.itemId] = item
                        }
                    }
                    changes.mediaLocks.forEach { mediaLock ->
                        val place = MediaLockPlace(mediaLock.mediaId, mediaLock.noteId)
                        val alreadyPulled = newestMediaLocksByPlace[place]
                        if (alreadyPulled == null || mediaLock.revision > alreadyPulled.revision) {
                            newestMediaLocksByPlace[place] = mediaLock
                        }
                    }
                    if (!changes.hasMore) {
                        return PulledChanges(
                            items = newestItemsById.values.toList(),
                            mediaLocks = newestMediaLocksByPlace.values.toList(),
                            latestRevision = changes.latest,
                            isFullList = isFullList
                        )
                    }
                    since = changes.latest
                }
            }
        }
    }

    private suspend fun savePulledMediaLocks(stream: CloudStream, mediaLocks: List<CloudRemoteMediaLock>) {
        if (mediaLocks.isEmpty()) return
        withLocalDataLock {
            cloudMediaLockDao.upsertLocks(
                mediaLocks.map { mediaLock ->
                    CloudMediaLockEntity(
                        spaceRef = stream.spaceRef,
                        mediaId = mediaLock.mediaId,
                        noteId = mediaLock.noteId,
                        encryptedKey = mediaLock.lockedKey?.cipherText?.toBase64(),
                        encryptedKeyNonce = mediaLock.lockedKey?.nonce?.toBase64(),
                        revision = mediaLock.revision,
                        isDeleted = mediaLock.deleted
                    )
                }
            )
        }
    }

    private suspend fun applyPulledSpace(stream: CloudStream, item: CloudRemoteItem, counts: SyncPassCounts) = withLocalDataLock {
        val localSpace = spaceDao.getSpaceById(stream.appSpaceId)
        val syncedUpdatedAt = if (item.deleted) {
            applySpaceTombstone(localSpace, item, counts)
        } else {
            val payload = decryptPayload(item, CloudItemType.SPACE, streamRecords.openKeyOf(stream, stream.appSpaceId))
            val remoteSpace = payloadJson.decodeFromString(SpaceEntity.serializer(), payload).copy(spaceId = stream.appSpaceId)
            val mergedSpace = mergeSpaces(listOfNotNull(localSpace), listOf(remoteSpace)).single()
            if (mergedSpace != localSpace) {
                spaceDao.insertOrUpdateSpace(mergedSpace)
                counts.receivedCount++
                counts.spacesChanged = true
            }
            remoteSpace.updatedAt
        }
        streamRecords.saveRow(stream, rowFromRemoteItem(stream, item, CloudItemType.SPACE, syncedUpdatedAt))
    }

    private suspend fun applySpaceTombstone(localSpace: SpaceEntity?, item: CloudRemoteItem, counts: SyncPassCounts): Long {
        val tombstoneMillis = tombstoneTimeInMillis(item.updatedAtMicroseconds)
        if (localSpace != null && !localSpace.isDeleted &&
            !localEditIsNewerThanTombstone(localSpace.updatedAt, item.updatedAtMicroseconds)
        ) {
            spaceDao.markSpaceDeleted(localSpace.spaceId, tombstoneMillis)
            counts.receivedCount++
            counts.spacesChanged = true
        }
        return tombstoneMillis
    }

    private suspend fun applyPulledFolder(stream: CloudStream, item: CloudRemoteItem, counts: SyncPassCounts) = withLocalDataLock {
        val localFolder = folderDao.getFolderById(item.itemId)
        val syncedUpdatedAt = if (item.deleted) {
            applyFolderTombstone(localFolder, item, counts)
        } else {
            val payload = decryptPayload(item, CloudItemType.FOLDER, streamRecords.openPulledItemKey(stream, item))
            val remoteFolder = payloadJson.decodeFromString(FolderEntity.serializer(), payload)
                .copy(folderId = item.itemId, spaceId = stream.appSpaceId)
            val mergedFolder = mergeFolders(listOfNotNull(localFolder), listOf(remoteFolder)).single()
            if (mergedFolder != localFolder) {
                spaceRepository.ensureSpaceExists(mergedFolder.spaceId)
                folderDao.insertFolder(mergedFolder)
                counts.receivedCount++
            }
            remoteFolder.updatedAt
        }
        streamRecords.saveRow(stream, rowFromRemoteItem(stream, item, CloudItemType.FOLDER, syncedUpdatedAt))
    }

    private suspend fun applyFolderTombstone(localFolder: FolderEntity?, item: CloudRemoteItem, counts: SyncPassCounts): Long {
        val tombstoneMillis = tombstoneTimeInMillis(item.updatedAtMicroseconds)
        if (localFolder != null && !localFolder.isDeleted &&
            !localEditIsNewerThanTombstone(localFolder.updatedAt, item.updatedAtMicroseconds)
        ) {
            folderDao.markFolderDeleted(localFolder.folderId, tombstoneMillis)
            counts.receivedCount++
        }
        return tombstoneMillis
    }

    private suspend fun decryptPayload(item: CloudRemoteItem, itemType: CloudItemType, itemKey: ByteArray): String {
        val encryptedPayload = item.inlinePayload ?: throw CloudDecryptionException()
        return itemKeyManager.decryptContent(encryptedPayload, itemKey, itemType, item.itemId).decodeToString()
    }

    private fun rowFromRemoteItem(
        stream: CloudStream,
        item: CloudRemoteItem,
        itemType: CloudItemType,
        syncedUpdatedAt: Long
    ): CloudItemEntity {
        val previousRow = stream.rowsByItemId[item.itemId]
        val lockedKey = item.lockedKey
        return CloudItemEntity(
            spaceRef = stream.spaceRef,
            itemId = item.itemId,
            itemType = itemType.name,
            localId = item.itemId,
            parentId = item.parentId ?: previousRow?.parentId,
            encryptedKey = lockedKey?.cipherText?.toBase64() ?: previousRow?.encryptedKey,
            encryptedKeyNonce = lockedKey?.nonce?.toBase64() ?: previousRow?.encryptedKeyNonce,
            revision = item.revision,
            syncedUpdatedAt = syncedUpdatedAt,
            isDeleted = item.deleted
        )
    }

    private suspend fun pushStream(sessionToken: String, stream: CloudStream, counts: SyncPassCounts) {
        pushSpace(sessionToken, stream, counts)
        val changedFolders = folderDao.getFoldersModifiedSince(0L).filter { folder ->
            folder.spaceId == stream.appSpaceId && needsPush(folder.updatedAt, stream.rowsByItemId[folder.folderId])
        }
        parentsBeforeChildren(changedFolders, idOf = { it.folderId }, parentIdOf = { it.parentFolderId })
            .forEach { folder -> pushFolder(sessionToken, stream, folder.folderId, counts) }
    }

    private fun needsPush(localUpdatedAt: Long, row: CloudItemEntity?): Boolean =
        row == null || localUpdatedAt > row.syncedUpdatedAt

    private suspend fun pushSpace(sessionToken: String, stream: CloudStream, counts: SyncPassCounts) {
        repeat(MAX_COMMIT_TRIES_PER_ITEM) {
            val space = spaceDao.getSpaceById(stream.appSpaceId) ?: return
            val row = stream.rowsByItemId[stream.appSpaceId]
            if (space.updatedAt == PLACEHOLDER_SPACE_UPDATED_AT || !needsPush(space.updatedAt, row)) return

            val encryptedPayload = itemKeyManager.encryptContent(
                content = payloadJson.encodeToString(SpaceEntity.serializer(), space).encodeToByteArray(),
                itemKey = streamRecords.openKeyOf(stream, stream.appSpaceId),
                itemType = CloudItemType.SPACE,
                itemId = stream.appSpaceId
            )
            val result = counts.writeUnlessUploadsRefused {
                apiClient.commitInlineItem(
                    sessionToken = sessionToken,
                    spaceRef = stream.spaceRef,
                    itemId = stream.appSpaceId,
                    baseRevision = row?.revision ?: 0L,
                    itemType = CloudItemType.SPACE,
                    payloadVersion = SPACE_AND_FOLDER_PAYLOAD_VERSION,
                    parentId = null,
                    lockedKey = null,
                    encryptedPayload = encryptedPayload
                )
            } ?: return
            when (result) {
                is CloudWriteResult.Saved -> {
                    streamRecords.saveRow(
                        stream,
                        CloudItemEntity(
                            spaceRef = stream.spaceRef,
                            itemId = stream.appSpaceId,
                            itemType = CloudItemType.SPACE.name,
                            localId = stream.appSpaceId,
                            parentId = null,
                            encryptedKey = null,
                            encryptedKeyNonce = null,
                            revision = result.revision,
                            syncedUpdatedAt = space.updatedAt,
                            isDeleted = false
                        )
                    )
                    counts.sentCount++
                    return
                }
                is CloudWriteResult.Conflict ->
                    takeInConflictingItem(stream, stream.appSpaceId, CloudItemType.SPACE, result.currentItem, counts)
            }
        }
    }

    private suspend fun pushFolder(sessionToken: String, stream: CloudStream, folderId: String, counts: SyncPassCounts) {
        repeat(MAX_COMMIT_TRIES_PER_ITEM) {
            val folder = folderDao.getFolderById(folderId) ?: return
            val row = stream.rowsByItemId[folderId]
            if (!needsPush(folder.updatedAt, row)) return
            val keyParentId = keyParentIdFor(stream, folder) ?: return

            val folderKey = folderKeyToSend(stream, folderId, row, keyParentId)
            val encryptedPayload = itemKeyManager.encryptContent(
                content = payloadJson.encodeToString(FolderEntity.serializer(), folder).encodeToByteArray(),
                itemKey = folderKey.openKey,
                itemType = CloudItemType.FOLDER,
                itemId = folderId
            )
            val result = counts.writeUnlessUploadsRefused {
                apiClient.commitInlineItem(
                    sessionToken = sessionToken,
                    spaceRef = stream.spaceRef,
                    itemId = folderId,
                    baseRevision = row?.revision ?: 0L,
                    itemType = CloudItemType.FOLDER,
                    payloadVersion = SPACE_AND_FOLDER_PAYLOAD_VERSION,
                    parentId = keyParentId,
                    lockedKey = folderKey.lockedKey,
                    encryptedPayload = encryptedPayload
                )
            } ?: return
            when (result) {
                is CloudWriteResult.Saved -> {
                    stream.openKeys[folderId] = folderKey.openKey
                    streamRecords.saveRow(
                        stream,
                        CloudItemEntity(
                            spaceRef = stream.spaceRef,
                            itemId = folderId,
                            itemType = CloudItemType.FOLDER.name,
                            localId = folderId,
                            parentId = keyParentId,
                            encryptedKey = folderKey.lockedKey.cipherText.toBase64(),
                            encryptedKeyNonce = folderKey.lockedKey.nonce.toBase64(),
                            revision = result.revision,
                            syncedUpdatedAt = folder.updatedAt,
                            isDeleted = false
                        )
                    )
                    counts.sentCount++
                    return
                }
                is CloudWriteResult.Conflict ->
                    takeInConflictingItem(stream, folderId, CloudItemType.FOLDER, result.currentItem, counts)
            }
        }
    }

    private suspend fun keyParentIdFor(stream: CloudStream, folder: FolderEntity): String? {
        val parentFolderId = folder.parentFolderId ?: return stream.appSpaceId
        val parentFolder = folderDao.getFolderById(parentFolderId)
        if (parentFolder == null || parentFolder.spaceId != stream.appSpaceId) return stream.appSpaceId
        val parentRow = stream.rowsByItemId[parentFolderId]
        return when {
            parentRow?.isDeleted == true -> stream.appSpaceId
            parentRow?.encryptedKey == null -> null
            else -> parentFolderId
        }
    }

    private suspend fun folderKeyToSend(
        stream: CloudStream,
        folderId: String,
        row: CloudItemEntity?,
        keyParentId: String
    ): FolderKeyToSend {
        val keyParentKey = streamRecords.openKeyOf(stream, keyParentId)
        val savedLockedKey = row?.lockedKeyOrNull()
        val savedParentId = row?.parentId
        if (savedLockedKey == null || savedParentId == null) {
            val newFolderKey = itemKeyManager.newItemKey()
            return FolderKeyToSend(
                openKey = newFolderKey,
                lockedKey = itemKeyManager.lockChildKey(newFolderKey, folderId, keyParentKey, keyParentId)
            )
        }
        val lockedKey = if (savedParentId == keyParentId) {
            savedLockedKey
        } else {
            itemKeyManager.relockChildKeyForMove(
                lockedChildKey = savedLockedKey,
                childId = folderId,
                oldParentKey = streamRecords.openKeyOf(stream, savedParentId),
                oldParentId = savedParentId,
                newParentKey = keyParentKey,
                newParentId = keyParentId
            )
        }
        return FolderKeyToSend(openKey = streamRecords.openKeyOf(stream, folderId), lockedKey = lockedKey)
    }

    /** Merges the Cloud's current space or folder into the local one; with no Cloud copy, the next try sends it as a new item. */
    private suspend fun takeInConflictingItem(
        stream: CloudStream,
        itemId: String,
        itemType: CloudItemType,
        currentItem: CloudRemoteItem?,
        counts: SyncPassCounts
    ) {
        if (currentItem == null) {
            stream.forgetRevisionOf(itemId)
            return
        }
        checkThisAppCanRead(currentItem)
        check(currentItem.itemType == itemType) { "An item changed its type on the server" }
        when (itemType) {
            CloudItemType.SPACE -> applyPulledSpace(stream, currentItem, counts)
            else -> applyPulledFolder(stream, currentItem, counts)
        }
    }
}
