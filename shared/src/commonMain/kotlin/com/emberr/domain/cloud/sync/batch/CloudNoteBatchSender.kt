// Sends notes to Emberr Cloud in batches and records on this device what the server accepted.
package com.emberr.domain.cloud.sync.batch

import com.emberr.data.local.room.dao.BlockMergeBaseDao
import com.emberr.data.local.room.dao.NoteDao
import com.emberr.domain.cloud.api.CloudRemoteItem
import com.emberr.domain.cloud.sync.CloudStream
import com.emberr.domain.cloud.sync.CloudStreamRecords
import com.emberr.domain.cloud.sync.SyncPassCounts
import com.emberr.domain.cloud.sync.rowForSentItem
import com.emberr.domain.cloud.sync.withLocalDataLock
import com.emberr.domain.selfhost.translation.NotePayloadSyncException
import com.emberr.domain.sync.merge.rememberBlocksBothSidesHave

private const val MAX_NOTE_BATCH_BYTES = 8L * 1024 * 1024

/** Runs the batches of one space's notes; the caller reads the notes and merges the conflicting ones. */
internal class CloudNoteBatchSender(
    private val noteBatchTransfer: CloudNoteBatchTransfer,
    private val streamRecords: CloudStreamRecords,
    private val noteDao: NoteDao,
    private val blockMergeBaseDao: BlockMergeBaseDao
) {

    /** Prepares and sends the notes a batch at a time, and sends conflicting ones again after they are merged. */
    suspend fun sendNotes(
        sessionToken: String,
        stream: CloudStream,
        noteIds: List<String>,
        counts: SyncPassCounts,
        prepareNote: suspend (noteId: String) -> EncryptedNoteToSend?,
        takeInConflict: suspend (sentNote: EncryptedNoteToSend, currentItem: CloudRemoteItem?) -> Unit
    ) {
        sendInBatches(
            localIds = noteIds,
            maxBatchSize = MAX_NOTE_BATCH_BYTES,
            counts = counts,
            prepare = prepareNote,
            sendBatch = { batch -> sendBatch(sessionToken, stream, batch, counts, takeInConflict) }
        )
    }

    /** Sends one batch, saves what was accepted, and returns the ids of the conflicting notes once they are merged. */
    private suspend fun sendBatch(
        sessionToken: String,
        stream: CloudStream,
        batch: List<EncryptedNoteToSend>,
        counts: SyncPassCounts,
        takeInConflict: suspend (sentNote: EncryptedNoteToSend, currentItem: CloudRemoteItem?) -> Unit
    ): List<String> {
        val outcome = noteBatchTransfer.send(sessionToken, stream.spaceRef, batch, counts)
        val conflicts = settleBatch(batch, outcome.resultsByItemId, counts) { sentNote, revision ->
            rememberSentNote(stream, sentNote, revision)
        }
        if (outcome.uploadError != null) throw outcome.uploadError

        val noteIdsToTryAgain = mutableListOf<String>()
        conflicts.forEach { conflict ->
            try {
                takeInConflict(conflict.sentItem, conflict.currentItem)
                noteIdsToTryAgain += conflict.sentItem.note.noteId
            } catch (_: NotePayloadSyncException) {
                counts.notSentCount++
            }
        }
        return noteIdsToTryAgain
    }

    /** Saves that the Cloud holds the copy that was sent, so an edit made during the upload still counts as unsent. */
    private suspend fun rememberSentNote(stream: CloudStream, sentNote: EncryptedNoteToSend, revision: Long) {
        val noteId = sentNote.note.noteId
        stream.openKeys[sentNote.itemId] = sentNote.noteKey.openKey
        streamRecords.saveRow(
            stream,
            rowForSentItem(
                stream = stream,
                itemId = sentNote.itemId,
                itemType = sentNote.itemType,
                lockedKey = sentNote.noteKey.lockedKey,
                revision = revision,
                syncedUpdatedAt = sentNote.note.updatedAt,
                localId = noteId,
                parentId = sentNote.keyParentId
            )
        )
        withLocalDataLock {
            val noteStillExists = noteDao.getNoteById(noteId) != null
            if (noteStillExists) {
                noteDao.updateCloudSyncedAt(noteId, sentNote.note.updatedAt)
                blockMergeBaseDao.rememberBlocksBothSidesHave(noteId, sentNote.blocks)
            }
        }
    }
}
