// Sends and receives notes and daily notes for Emberr Cloud.
package com.emberr.domain.cloud.sync

import com.emberr.data.local.room.dao.BlockDao
import com.emberr.data.local.room.dao.BlockMergeBaseDao
import com.emberr.data.local.room.dao.CloudItemDao
import com.emberr.data.local.room.dao.FolderDao
import com.emberr.data.local.room.dao.NoteDao
import com.emberr.data.local.room.dao.SelfHostDeletedNoteDao
import com.emberr.data.local.room.entity.ACCOUNT_SPACE_ID
import com.emberr.data.local.room.entity.CloudItemEntity
import com.emberr.data.local.room.entity.FolderEntity
import com.emberr.data.local.room.entity.NoteBlockEntity
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.data.local.room.entity.SelfHostDeletedNoteEntity
import com.emberr.domain.blockposition.byPositionThenBlockId
import com.emberr.domain.canvas.CanvasRepository
import com.emberr.domain.cloud.api.CloudApiClient
import com.emberr.domain.cloud.api.CloudBlobTransfer
import com.emberr.domain.cloud.api.CloudRemoteItem
import com.emberr.domain.cloud.api.CloudWriteResult
import com.emberr.domain.cloud.api.toBase64
import com.emberr.domain.cloud.crypto.CloudDecryptionException
import com.emberr.domain.cloud.crypto.CloudEncryptedBytes
import com.emberr.domain.cloud.keys.CloudDailyNoteIds
import com.emberr.domain.cloud.keys.CloudItemKeyManager
import com.emberr.domain.cloud.keys.CloudItemType
import com.emberr.domain.cloud.sync.batch.CloudNoteBatchSender
import com.emberr.domain.cloud.sync.batch.CloudNoteBatchTransfer
import com.emberr.domain.cloud.sync.batch.EncryptedNoteToSend
import com.emberr.domain.database.databaseNoteId
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.NoteBlockSerializer
import com.emberr.domain.model.NoteContent
import com.emberr.domain.repository.NoteRepository
import com.emberr.domain.selfhost.merge.NoteMergeHelper
import com.emberr.domain.selfhost.sync.PreparedSyncOperations
import com.emberr.domain.selfhost.translation.NoteJsonCompiler
import com.emberr.domain.selfhost.translation.NoteJsonParser
import com.emberr.domain.selfhost.translation.NotePayloadSyncException
import com.emberr.domain.space.SpaceRepository
import com.emberr.domain.sync.merge.basesByBlockId
import com.emberr.domain.sync.merge.rememberOtherSideBlocks
import com.emberr.domain.sync.withNewerDetailsFrom
import com.emberr.domain.util.sync.SyncEventBus
import kotlinx.serialization.json.Json
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** What one pass over the notes shares between its steps. */
private class NotePass(
    val sessionToken: String,
    val streams: List<CloudStream>,
    val counts: SyncPassCounts
) {
    val streamsBySpaceId = streams.associateBy { it.appSpaceId }
    val accountStream = streams.first { it.isAccountStream }
    val foldersById = HashMap<String, FolderEntity?>()
    val noteIdsCountedAsLeftOut = HashSet<String>()
    var localDailyNotesByItemId: Map<String, NoteMetadataEntity>? = null
}

private class NoteToIndex(val metadata: NoteMetadataEntity, val content: NoteContent)

/** A note's own text and details as they were when it was read, ready to encrypt. */
private class NoteToSend(
    val note: NoteMetadataEntity,
    val itemType: CloudItemType,
    val itemId: String,
    val keyParentId: String,
    val blocks: List<NoteBlockEntity>,
    val noteJson: String
)

/** Merges pulled notes into this device and sends the ones that changed here. */
class CloudNoteSync(
    private val apiClient: CloudApiClient,
    private val blobTransfer: CloudBlobTransfer,
    private val itemKeyManager: CloudItemKeyManager,
    private val dailyNoteIds: CloudDailyNoteIds,
    cloudItemDao: CloudItemDao,
    private val noteDao: NoteDao,
    private val blockDao: BlockDao,
    private val blockMergeBaseDao: BlockMergeBaseDao,
    private val folderDao: FolderDao,
    private val selfHostDeletedNoteDao: SelfHostDeletedNoteDao,
    private val noteRepository: NoteRepository,
    private val spaceRepository: SpaceRepository,
    private val canvasRepository: CanvasRepository
) {

    private val blockJson = Json { ignoreUnknownKeys = true }
    private val streamRecords = CloudStreamRecords(itemKeyManager, cloudItemDao)
    private val noteKeys = CloudNoteKeys(itemKeyManager, streamRecords)
    private val noteBatchSender = CloudNoteBatchSender(
        noteBatchTransfer = CloudNoteBatchTransfer(apiClient, blobTransfer),
        streamRecords = streamRecords,
        noteDao = noteDao,
        blockMergeBaseDao = blockMergeBaseDao
    )

    internal suspend fun applyPulledNotes(
        sessionToken: String,
        streams: List<CloudStream>,
        itemsNotYetAppliedByStream: List<Pair<CloudStream, List<CloudRemoteItem>>>,
        counts: SyncPassCounts
    ) {
        val pass = NotePass(sessionToken, streams, counts)
        val noteItemsByStream = itemsNotYetAppliedByStream.map { (stream, items) ->
            stream to items.filter { item -> isNoteItemOf(stream, item) }
        }
        noteItemsByStream.forEach { (stream, items) ->
            parentsBeforeChildren(items.filterNot { it.deleted }, idOf = { it.itemId }, parentIdOf = { it.parentId })
                .forEach { item -> applyPulledLiveNote(pass, stream, item, openPulledNote(stream, item)) }
        }
        noteItemsByStream.forEach { (stream, items) ->
            items.filter { it.deleted }.forEach { item -> applyPulledNoteTombstone(pass, stream, item) }
        }
    }

    /** Sends every changed or moved note in batches, parents before their children, then the deletions. */
    internal suspend fun pushNotes(sessionToken: String, streams: List<CloudStream>, counts: SyncPassCounts) {
        val pass = NotePass(sessionToken, streams, counts)
        val localNotesById = noteDao.getAllNotesForBackup().associateBy { it.noteId }
        val noteIdsToPush = noteDao.getNotesNeedingCloudSync().mapTo(LinkedHashSet()) { it.noteId }
        streams.forEach { stream ->
            stream.rowsByItemId.values.filter { it.isNoteRow() }.forEach { row ->
                val note = localNotesById[row.localId]
                if (note != null && rowNoLongerMatchesNote(pass, stream, row, note)) noteIdsToPush += note.noteId
            }
        }
        groupByParentLevel(
            items = noteIdsToPush.mapNotNull(localNotesById::get),
            idOf = { it.noteId },
            parentIdOf = ::noteKeyParentCandidateOf
        ).forEach { notesOfLevel -> pushLevel(pass, notesOfLevel) }
        pushLocalDeletions(pass)
    }

    private fun isNoteItemOf(stream: CloudStream, item: CloudRemoteItem): Boolean =
        item.itemType == CloudItemType.NOTE || (item.itemType == CloudItemType.DAILY && stream.isAccountStream)

    private suspend fun openPulledNote(stream: CloudStream, item: CloudRemoteItem): PreparedSyncOperations {
        val downloadUrl = item.downloadUrl ?: throw CloudDecryptionException()
        val blobNonce = item.blobNonce ?: throw CloudDecryptionException()
        val noteKey = streamRecords.openPulledItemKey(stream, item)
        val encryptedNote = CloudEncryptedBytes(blobTransfer.download(downloadUrl), blobNonce)
        val noteJson = itemKeyManager.decryptContent(encryptedNote, noteKey, item.noteItemType(), item.itemId).decodeToString()
        return NoteJsonParser.parseJsonToDatabaseOperations(noteJson)
    }

    private suspend fun applyPulledLiveNote(
        pass: NotePass,
        stream: CloudStream,
        item: CloudRemoteItem,
        remoteOperations: PreparedSyncOperations
    ) {
        val noteToIndex = withLocalDataLock { writePulledLiveNote(pass, stream, item, remoteOperations) } ?: return
        val dateString = noteToIndex.metadata.dateString
        if (noteToIndex.metadata.isDaily && dateString != null) {
            noteRepository.indexDailyNote(dateString, noteToIndex.content, noteToIndex.metadata)
        } else {
            noteRepository.indexNote(noteToIndex.metadata, noteToIndex.content)
        }
    }

    /** Merges a note pulled from the cloud into the local copy and saves it; returns the note to index if it changed here. */
    private suspend fun writePulledLiveNote(
        pass: NotePass,
        stream: CloudStream,
        item: CloudRemoteItem,
        remoteOperations: PreparedSyncOperations
    ): NoteToIndex? {
        val isDailyItem = item.noteItemType() == CloudItemType.DAILY
        val remoteMetadata = remoteOperations.metadataUpsert.copy(
            spaceId = if (isDailyItem) ACCOUNT_SPACE_ID else stream.appSpaceId
        )
        val remoteDateString = remoteMetadata.dateString
        if (isDailyItem && (!remoteMetadata.isDaily || remoteDateString == null)) {
            throw NotePayloadSyncException("Daily note item ${item.itemId} holds no date")
        }
        val localMetadata = if (isDailyItem && remoteDateString != null) {
            noteDao.getDailyNoteMetadata(ACCOUNT_SPACE_ID, remoteDateString)
        } else {
            noteDao.getNoteById(item.itemId)
        }

        if (localMetadata == null) {
            val localDeletion = if (isDailyItem && remoteDateString != null) {
                selfHostDeletedNoteDao.getTombstoneByDateString(ACCOUNT_SPACE_ID, remoteDateString)
            } else {
                selfHostDeletedNoteDao.getTombstoneByNoteId(item.itemId)
            }
            if (localDeletion != null && remoteMetadata.updatedAt <= localDeletion.deletedAt) {
                streamRecords.saveRow(stream, rowForLiveItem(stream, item, localDeletion.noteId, remoteMetadata.updatedAt))
                return null
            }
        }

        val noteId = localMetadata?.noteId ?: if (isDailyItem) unusedNoteIdOrNew(remoteMetadata.noteId) else item.itemId
        val localBlocks = blockDao.getAllBlocksForNoteIncludingDeleted(noteId).filter { it.noteId == noteId }
        val remoteUpserts = remoteOperations.blockUpserts.map { it.copy(noteId = noteId) }
        val remoteDeletions = remoteOperations.blockDeletions
        val mergedBlocks = NoteMergeHelper.mergeBlocks(
            noteId = noteId,
            localBlocks = localBlocks,
            remoteUpserts = remoteUpserts,
            remoteDeletions = remoteDeletions,
            remoteIsNewer = localMetadata == null || remoteMetadata.updatedAt > localMetadata.updatedAt,
            bases = blockMergeBaseDao.basesByBlockId(noteId)
        )
        val newerMetadata = pickNewerMetadata(localMetadata, remoteMetadata)
        val mergedMetadata = newerMetadata.copy(
            noteId = noteId,
            kind = localMetadata?.kind ?: newerMetadata.kind,
            filePath = "",
            selfHostSyncedAt = localMetadata?.selfHostSyncedAt ?: 0L,
            cloudSyncedAt = localMetadata?.cloudSyncedAt ?: 0L
        )

        spaceRepository.ensureSpaceExists(mergedMetadata.spaceId)
        if (localMetadata != null && localMetadata.spaceId != mergedMetadata.spaceId) {
            noteRepository.applyRemoteSpaceChangeWhileSyncLockHeld(noteId, mergedMetadata.spaceId)
        }
        noteDao.insertOrUpdateMetadata(mergedMetadata)
        blockDao.insertOrUpdateBlocks(mergedBlocks)
        val canvasChanged = canvasRepository.applyRemoteCanvasWhileSyncLockHeld(noteId, remoteOperations.canvas)

        val refreshedContent = NoteContent(
            blocks = mergedBlocks.sortedWith(byPositionThenBlockId).mapNotNull { decodeBlockOrNull(it) }
        )
        val mergedDateString = mergedMetadata.dateString
        if (mergedMetadata.isDaily && mergedDateString != null) {
            noteRepository.refreshDailyNoteCache(mergedMetadata.spaceId, mergedDateString, refreshedContent)
        }
        noteRepository.refreshNoteContentCache(noteId, refreshedContent)
        noteRepository.refreshProjectionsForNote(mergedMetadata, refreshedContent.blocks)
        SyncEventBus.emitSyncCompleted(
            if (mergedMetadata.isDaily) mergedDateString ?: noteId else noteId,
            mergedMetadata.spaceId
        )

        val noteChangedHere = canvasChanged ||
            localMetadata?.copy(filePath = "") != mergedMetadata ||
            localBlocks.toSet() != mergedBlocks.toSet()
        if (noteChangedHere) pass.counts.receivedCount++

        val cloudSyncedAt = cloudSyncedAtAfterPull(
            localMetadata = localMetadata,
            remoteMetadata = remoteMetadata,
            mergedMetadata = mergedMetadata,
            mergedBlocks = mergedBlocks,
            remoteUpserts = remoteUpserts,
            remoteDeletions = remoteDeletions
        )
        if (cloudSyncedAt != mergedMetadata.cloudSyncedAt) noteDao.updateCloudSyncedAt(noteId, cloudSyncedAt)
        blockMergeBaseDao.rememberOtherSideBlocks(noteId, otherSideBlocks = remoteUpserts, mergedBlocks = mergedBlocks)

        streamRecords.saveRow(stream, rowForLiveItem(stream, item, noteId, remoteMetadata.updatedAt))
        return if (noteChangedHere) NoteToIndex(mergedMetadata, refreshedContent) else null
    }

    private suspend fun applyPulledNoteTombstone(pass: NotePass, stream: CloudStream, item: CloudRemoteItem) = withLocalDataLock {
        val row = stream.rowsByItemId[item.itemId]
        val localNote = localNoteOfItem(pass, stream, item, row)
        if (localNote != null && !localEditIsNewerThanTombstone(localNote.updatedAt, item.updatedAtMicroseconds)) {
            noteRepository.hardDeleteLocalNote(localNote.noteId)
            SyncEventBus.emitSyncCompleted(
                if (localNote.isDaily) localNote.dateString ?: localNote.noteId else localNote.noteId,
                localNote.spaceId
            )
            pass.counts.receivedCount++
        }
        streamRecords.saveRow(
            stream,
            CloudItemEntity(
                spaceRef = stream.spaceRef,
                itemId = item.itemId,
                itemType = item.noteItemType().name,
                localId = localNote?.noteId ?: row?.localId ?: item.itemId,
                parentId = row?.parentId,
                encryptedKey = row?.encryptedKey,
                encryptedKeyNonce = row?.encryptedKeyNonce,
                revision = item.revision,
                syncedUpdatedAt = tombstoneTimeInMillis(item.updatedAtMicroseconds),
                isDeleted = true
            )
        )
    }

    private suspend fun localNoteOfItem(
        pass: NotePass,
        stream: CloudStream,
        item: CloudRemoteItem,
        row: CloudItemEntity?
    ): NoteMetadataEntity? =
        if (item.noteItemType() == CloudItemType.DAILY) {
            row?.localId?.let { noteDao.getNoteById(it) }?.takeIf { it.isDaily && it.spaceId == ACCOUNT_SPACE_ID }
                ?: localDailyNotesByItemId(pass)[item.itemId]
        } else {
            noteDao.getNoteById(item.itemId)?.takeIf { !it.isDaily && it.spaceId == stream.appSpaceId }
        }

    private suspend fun localDailyNotesByItemId(pass: NotePass): Map<String, NoteMetadataEntity> =
        pass.localDailyNotesByItemId ?: noteDao.getAllDailyNoteMetadata(ACCOUNT_SPACE_ID)
            .mapNotNull { note -> note.dateString?.let { dateString -> dailyItemIdOf(pass, dateString) to note } }
            .toMap()
            .also { pass.localDailyNotesByItemId = it }

    private suspend fun dailyItemIdOf(pass: NotePass, dateString: String): String =
        dailyNoteIds.dailyNoteId(streamRecords.openKeyOf(pass.accountStream, ACCOUNT_SPACE_ID), dateString)

    private suspend fun rowNoLongerMatchesNote(
        pass: NotePass,
        stream: CloudStream,
        row: CloudItemEntity,
        note: NoteMetadataEntity
    ): Boolean {
        val noteBelongsInThisRow = streamSpaceIdOf(note) == stream.appSpaceId &&
            note.isDaily == (row.itemType == CloudItemType.DAILY.name)
        return when {
            row.isDeleted -> noteBelongsInThisRow
            !noteBelongsInThisRow -> true
            else -> row.parentId != keyParentIdOf(pass, stream, note)
        }
    }

    private suspend fun keyParentIdOf(pass: NotePass, stream: CloudStream, note: NoteMetadataEntity): String =
        noteKeyParentId(note) { parentId -> parentCanHoldKey(pass, stream, note, parentId) }

    private suspend fun parentCanHoldKey(
        pass: NotePass,
        stream: CloudStream,
        note: NoteMetadataEntity,
        parentId: String
    ): Boolean {
        if (parentId == note.databaseId?.let(::databaseNoteId)) {
            return noteDao.getNoteById(parentId)?.spaceId == note.spaceId
        }
        val folder = if (parentId in pass.foldersById) {
            pass.foldersById[parentId]
        } else {
            folderDao.getFolderById(parentId).also { pass.foldersById[parentId] = it }
        }
        val folderRow = stream.rowsByItemId[parentId]
        return folder != null && folder.spaceId == note.spaceId && folderRow?.isDeleted != true &&
            (folderRow != null || folder.updatedAt > 0L)
    }

    /** Sends one level of notes: first those staying in their space, then those moving spaces, one at a time. */
    private suspend fun pushLevel(pass: NotePass, notes: List<NoteMetadataEntity>) {
        val (movingNotes, stayingNotes) = notes.partition { note -> liveRowsInOtherStreams(pass, note).isNotEmpty() }
        stayingNotes.groupBy { note -> note.spaceId }.forEach { (spaceId, notesInSpace) ->
            val stream = pass.streamsBySpaceId[spaceId]
            if (stream != null) sendNotes(pass, stream, notesInSpace.map { note -> note.noteId })
        }
        movingNotes.forEach { note -> moveAndSendNote(pass, note.noteId) }
    }

    /** Removes a note from its old space's Cloud copy and sends it alone, so full storage can leave at most one note missing there. */
    private suspend fun moveAndSendNote(pass: NotePass, noteId: String) {
        if (pass.counts.uploadsRefusedReason != null) return
        try {
            if (!moveNoteOutOfOtherStreams(pass, noteId)) return
        } catch (_: NotePayloadSyncException) {
            pass.counts.notSentCount++
            return
        }
        val note = noteDao.getNoteById(noteId) ?: return
        val stream = pass.streamsBySpaceId[note.spaceId] ?: return
        sendNotes(pass, stream, listOf(noteId))
    }

    /** Deletes the note's Cloud copies in spaces it left, and says whether none is left there. */
    private suspend fun moveNoteOutOfOtherStreams(pass: NotePass, noteId: String): Boolean {
        repeat(MAX_COMMIT_TRIES_PER_ITEM) {
            val note = noteDao.getNoteById(noteId) ?: return false
            if (note.spaceId !in pass.streamsBySpaceId) return false
            val (oldStream, oldRow) = liveRowsInOtherStreams(pass, note).firstOrNull() ?: return true
            when (val result = apiClient.deleteItem(pass.sessionToken, oldStream.spaceRef, oldRow.itemId, oldRow.revision)) {
                is CloudWriteResult.Saved -> {
                    streamRecords.saveRow(
                        oldStream,
                        oldRow.copy(revision = result.revision, syncedUpdatedAt = note.updatedAt, isDeleted = true)
                    )
                    pass.counts.sentCount++
                }
                is CloudWriteResult.Conflict ->
                    takeInConflictingNote(pass, oldStream, oldRow.itemId, CloudItemType.NOTE, result.currentItem)
            }
        }
        val note = noteDao.getNoteById(noteId) ?: return false
        return liveRowsInOtherStreams(pass, note).isEmpty()
    }

    /** The note's undeleted Cloud copies in spaces other than its own. */
    private fun liveRowsInOtherStreams(pass: NotePass, note: NoteMetadataEntity): List<Pair<CloudStream, CloudItemEntity>> {
        if (note.isDaily) return emptyList()
        return pass.streams.filter { it.appSpaceId != note.spaceId }.mapNotNull { stream ->
            stream.rowsByItemId[note.noteId]
                ?.takeIf { it.itemType == CloudItemType.NOTE.name && !it.isDeleted }
                ?.let { row -> stream to row }
        }
    }

    /** Reads a note that needs sending to this stream; one whose key parent has no saved key is counted as not sent. */
    private suspend fun compileNoteToSend(pass: NotePass, stream: CloudStream, noteId: String): NoteToSend? {
        val note = noteDao.getNoteById(noteId) ?: return null
        if (note.spaceId != stream.appSpaceId) return null
        if (note.isDaily && !stream.isAccountStream) return null
        val itemType = if (note.isDaily) CloudItemType.DAILY else CloudItemType.NOTE
        val itemId = itemIdOf(pass, note) ?: return null
        val row = stream.rowsByItemId[itemId]
        val keyParentId = keyParentIdOf(pass, stream, note)
        if (!noteNeedsSending(note, row, keyParentId)) return null
        if (!noteKeys.keyParentHasKey(stream, keyParentId)) {
            countAsLeftOutOnce(pass, noteId)
            return null
        }

        val blocks = blockDao.getAllBlocksForNoteIncludingDeleted(noteId)
        val noteJson = NoteJsonCompiler.compileNoteToJson(
            metadata = note,
            blocks = blocks,
            canvas = canvasRepository.loadCanvasIncludingDeleted(noteId)
        )
        return NoteToSend(note, itemType, itemId, keyParentId, blocks, noteJson)
    }

    /** The note's id in the Cloud, or null for a daily note without a date. */
    private suspend fun itemIdOf(pass: NotePass, note: NoteMetadataEntity): String? {
        if (!note.isDaily) return note.noteId
        val dateString = note.dateString ?: return null
        return dailyItemIdOf(pass, dateString)
    }

    /** Whether the Cloud lacks the note, holds an older copy, or has it under another parent or local note. */
    private fun noteNeedsSending(note: NoteMetadataEntity, row: CloudItemEntity?, keyParentId: String): Boolean =
        row == null || row.isDeleted || row.localId != note.noteId ||
            row.parentId != keyParentId || note.updatedAt > note.cloudSyncedAt

    /** Counts a note as not sent, but only the first time it is left out in this pass. */
    private fun countAsLeftOutOnce(pass: NotePass, noteId: String) {
        val isFirstTime = pass.noteIdsCountedAsLeftOut.add(noteId)
        if (isFirstTime) pass.counts.notSentCount++
    }

    /** Reads a note under the local data lock; one that can't be turned into JSON is counted and left out. */
    private suspend fun readNoteOrCountAsNotSent(pass: NotePass, stream: CloudStream, noteId: String): NoteToSend? =
        try {
            withLocalDataLock { compileNoteToSend(pass, stream, noteId) }
        } catch (_: NotePayloadSyncException) {
            pass.counts.notSentCount++
            null
        }

    /** Reads a note and encrypts it after the local data lock is released; returns null when there is nothing to send. */
    private suspend fun prepareNote(pass: NotePass, stream: CloudStream, noteId: String): EncryptedNoteToSend? {
        val noteToSend = readNoteOrCountAsNotSent(pass, stream, noteId) ?: return null
        val noteKey = noteKeys.noteKeyToSend(pass.streams, stream, noteToSend.itemId, noteToSend.keyParentId)
        return EncryptedNoteToSend(
            itemId = noteToSend.itemId,
            itemType = noteToSend.itemType,
            note = noteToSend.note,
            blocks = noteToSend.blocks,
            keyParentId = noteToSend.keyParentId,
            noteKey = noteKey,
            baseRevision = stream.rowsByItemId[noteToSend.itemId]?.revision ?: 0L,
            encryptedNote = itemKeyManager.encryptContent(
                content = noteToSend.noteJson.encodeToByteArray(),
                itemKey = noteKey.openKey,
                itemType = noteToSend.itemType,
                itemId = noteToSend.itemId
            )
        )
    }

    /** Sends notes of one space in batches; their key parents must already be saved. */
    private suspend fun sendNotes(pass: NotePass, stream: CloudStream, noteIds: List<String>) {
        noteBatchSender.sendNotes(
            sessionToken = pass.sessionToken,
            stream = stream,
            noteIds = noteIds,
            counts = pass.counts,
            prepareNote = { noteId -> prepareNote(pass, stream, noteId) },
            takeInConflict = { sentNote, currentItem ->
                takeInConflictingNote(pass, stream, sentNote.itemId, sentNote.itemType, currentItem)
            }
        )
    }

    private suspend fun pushLocalDeletions(pass: NotePass) {
        val liveNoteRowsByLocalId = pass.streams
            .flatMap { stream -> stream.rowsByItemId.values.filter { it.isNoteRow() && !it.isDeleted }.map { row -> stream to row } }
            .groupBy { (_, row) -> row.localId }
        if (liveNoteRowsByLocalId.isEmpty()) return
        selfHostDeletedNoteDao.getAllTombstones().forEach { tombstone ->
            val liveRows = liveNoteRowsByLocalId[tombstone.noteId] ?: return@forEach
            if (noteWasMadeAgain(tombstone)) return@forEach
            liveRows.forEach { (stream, row) -> deleteRemovedNote(pass, stream, row, tombstone) }
        }
    }

    private suspend fun noteWasMadeAgain(tombstone: SelfHostDeletedNoteEntity): Boolean {
        if (noteDao.getNoteById(tombstone.noteId) != null) return true
        val dateString = tombstone.dateString
        return tombstone.isDaily && dateString != null && noteDao.getDailyNoteMetadata(ACCOUNT_SPACE_ID, dateString) != null
    }

    private suspend fun deleteRemovedNote(
        pass: NotePass,
        stream: CloudStream,
        row: CloudItemEntity,
        tombstone: SelfHostDeletedNoteEntity
    ) {
        var rowToDelete = row
        repeat(MAX_COMMIT_TRIES_PER_ITEM) {
            when (val result = apiClient.deleteItem(pass.sessionToken, stream.spaceRef, rowToDelete.itemId, rowToDelete.revision)) {
                is CloudWriteResult.Saved -> {
                    streamRecords.saveRow(
                        stream,
                        rowToDelete.copy(revision = result.revision, syncedUpdatedAt = tombstone.deletedAt, isDeleted = true)
                    )
                    pass.counts.sentCount++
                    return
                }
                is CloudWriteResult.Conflict -> {
                    val currentItem = result.currentItem
                    if (currentItem == null) {
                        streamRecords.saveRow(stream, rowToDelete.copy(isDeleted = true))
                        return
                    }
                    checkThisAppCanRead(currentItem)
                    check(currentItem.itemType?.name == rowToDelete.itemType) { "An item changed its type on the server" }
                    if (currentItem.deleted) {
                        applyPulledNoteTombstone(pass, stream, currentItem)
                        return
                    }
                    val remoteOperations = openPulledNote(stream, currentItem)
                    val remoteUpdatedAt = remoteOperations.metadataUpsert.updatedAt
                    if (remoteUpdatedAt > tombstone.deletedAt) {
                        applyPulledLiveNote(pass, stream, currentItem, remoteOperations)
                        selfHostDeletedNoteDao.deleteTombstone(tombstone.noteId)
                        return
                    }
                    rowToDelete = rowForLiveItem(stream, currentItem, rowToDelete.localId, remoteUpdatedAt)
                    streamRecords.saveRow(stream, rowToDelete)
                }
            }
        }
    }

    /** Merges the Cloud's current note into the local one; with no Cloud copy, the next try sends it as a new item. */
    private suspend fun takeInConflictingNote(
        pass: NotePass,
        stream: CloudStream,
        itemId: String,
        itemType: CloudItemType,
        currentItem: CloudRemoteItem?
    ) {
        if (currentItem == null) {
            stream.forgetRevisionOf(itemId)
            return
        }
        checkThisAppCanRead(currentItem)
        check(currentItem.itemType == itemType) { "An item changed its type on the server" }
        if (currentItem.deleted) {
            applyPulledNoteTombstone(pass, stream, currentItem)
        } else {
            applyPulledLiveNote(pass, stream, currentItem, openPulledNote(stream, currentItem))
        }
    }

    private fun rowForLiveItem(stream: CloudStream, item: CloudRemoteItem, localId: String, syncedUpdatedAt: Long) =
        CloudItemEntity(
            spaceRef = stream.spaceRef,
            itemId = item.itemId,
            itemType = item.noteItemType().name,
            localId = localId,
            parentId = item.parentId,
            encryptedKey = item.lockedKey?.cipherText?.toBase64(),
            encryptedKeyNonce = item.lockedKey?.nonce?.toBase64(),
            revision = item.revision,
            syncedUpdatedAt = syncedUpdatedAt,
            isDeleted = false
        )

    @OptIn(ExperimentalUuidApi::class)
    private suspend fun unusedNoteIdOrNew(noteId: String): String =
        if (noteDao.getNoteById(noteId) == null) noteId else Uuid.random().toString()

    private fun pickNewerMetadata(local: NoteMetadataEntity?, remote: NoteMetadataEntity): NoteMetadataEntity =
        when {
            local == null -> remote
            remote.updatedAt > local.updatedAt -> remote.withNewerDetailsFrom(local)
            else -> local.withNewerDetailsFrom(remote)
        }

    private fun decodeBlockOrNull(block: NoteBlockEntity): NoteBlock? =
        try {
            blockJson.decodeFromString(NoteBlockSerializer, block.blockDataJson)
        } catch (_: Exception) {
            null
        }

    private fun CloudRemoteItem.noteItemType(): CloudItemType =
        if (itemType == CloudItemType.DAILY) CloudItemType.DAILY else CloudItemType.NOTE

    private fun CloudItemEntity.isNoteRow(): Boolean =
        itemType == CloudItemType.NOTE.name || itemType == CloudItemType.DAILY.name
}
