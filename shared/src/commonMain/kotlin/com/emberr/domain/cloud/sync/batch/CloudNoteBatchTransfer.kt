// Sends one batch of encrypted notes to Emberr Cloud: asks for upload links, uploads the files, then commits them together.
package com.emberr.domain.cloud.sync.batch

import com.emberr.data.local.room.entity.NoteBlockEntity
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.cloud.api.CloudApiClient
import com.emberr.domain.cloud.api.CloudBatchCommitResult
import com.emberr.domain.cloud.api.CloudBatchUploadUrlResult
import com.emberr.domain.cloud.api.CloudBlobTransfer
import com.emberr.domain.cloud.api.CloudCommitContent
import com.emberr.domain.cloud.api.CloudItemToCommit
import com.emberr.domain.cloud.api.CloudUploadToRequest
import com.emberr.domain.cloud.api.CloudUploadUrl
import com.emberr.domain.cloud.crypto.CloudEncryptedBytes
import com.emberr.domain.cloud.keys.CloudItemType
import com.emberr.domain.cloud.sync.StreamItemKey
import com.emberr.domain.cloud.sync.SyncPassCounts
import com.emberr.domain.selfhost.translation.NOTE_PAYLOAD_SCHEMA_VERSION
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

private const val MAX_NOTE_UPLOADS_AT_ONCE = 4

/** A note encrypted for sending, with the copy of its details and blocks that was encrypted. */
internal class EncryptedNoteToSend(
    override val itemId: String,
    val itemType: CloudItemType,
    val note: NoteMetadataEntity,
    val blocks: List<NoteBlockEntity>,
    val keyParentId: String,
    val noteKey: StreamItemKey,
    val baseRevision: Long,
    val encryptedNote: CloudEncryptedBytes
) : CloudBatchItem {
    val fileSizeBytes: Long
        get() = encryptedNote.cipherText.size.toLong()

    override val sizeInBatch: Long
        get() = fileSizeBytes
}

/** What happened to a batch; notes whose file was not uploaded have no result, and the upload error says why. */
internal class NoteBatchOutcome(
    val resultsByItemId: Map<String, CloudBatchCommitResult>,
    val uploadError: Exception?
)

/** An encrypted note and the link its file goes to. */
private class NoteWithUploadUrl(val note: EncryptedNoteToSend, val uploadUrl: CloudUploadUrl)

/** The notes whose files arrived, and the first upload error if there was one. */
private class NoteUploads(val uploadedNotes: List<NoteWithUploadUrl>, val firstError: Exception?)

/** Runs the three network steps of a note batch without touching the local database. */
internal class CloudNoteBatchTransfer(
    private val apiClient: CloudApiClient,
    private val blobTransfer: CloudBlobTransfer
) {

    /** Sends the notes that get an upload link; a link refused for one note becomes that note's result. */
    suspend fun send(
        sessionToken: String,
        spaceRef: Long,
        notes: List<EncryptedNoteToSend>,
        counts: SyncPassCounts
    ): NoteBatchOutcome {
        val urlResultsByItemId = counts.writeUnlessUploadsRefused {
            apiClient.requestUploadUrls(
                sessionToken = sessionToken,
                spaceRef = spaceRef,
                uploads = notes.map { note -> CloudUploadToRequest(note.itemId, note.fileSizeBytes) }
            )
        } ?: return NoteBatchOutcome(emptyMap(), uploadError = null)

        val uploads = uploadFiles(notesWithUploadUrls(notes, urlResultsByItemId))
        val commitResultsByItemId = commitUploadedNotes(sessionToken, spaceRef, uploads.uploadedNotes, counts)
        return NoteBatchOutcome(
            resultsByItemId = refusedUploadUrlResults(urlResultsByItemId) + commitResultsByItemId,
            uploadError = uploads.firstError
        )
    }

    /** The notes that got an upload link, each with its link. */
    private fun notesWithUploadUrls(
        notes: List<EncryptedNoteToSend>,
        urlResultsByItemId: Map<String, CloudBatchUploadUrlResult>
    ): List<NoteWithUploadUrl> {
        val notesWithUrls = mutableListOf<NoteWithUploadUrl>()
        for (note in notes) {
            val urlResult = urlResultsByItemId[note.itemId]
            if (urlResult is CloudBatchUploadUrlResult.HandedOut) notesWithUrls += NoteWithUploadUrl(note, urlResult.uploadUrl)
        }
        return notesWithUrls
    }

    /** The notes that got no upload link, as refused commits. */
    private fun refusedUploadUrlResults(
        urlResultsByItemId: Map<String, CloudBatchUploadUrlResult>
    ): Map<String, CloudBatchCommitResult> {
        val refusedResults = mutableMapOf<String, CloudBatchCommitResult>()
        for ((itemId, urlResult) in urlResultsByItemId) {
            if (urlResult is CloudBatchUploadUrlResult.Refused) {
                refusedResults[itemId] = CloudBatchCommitResult.Refused(urlResult.error)
            }
        }
        return refusedResults
    }

    /** Uploads a few files at once; after the first failure it starts no more and lets the running ones finish. */
    private suspend fun uploadFiles(notesWithUrls: List<NoteWithUploadUrl>): NoteUploads = coroutineScope {
        val uploadSlots = Semaphore(MAX_NOTE_UPLOADS_AT_ONCE)
        val firstError = CompletableDeferred<Exception>()
        val uploadedNotes = notesWithUrls.map { noteWithUrl ->
            async {
                uploadSlots.withPermit {
                    if (firstError.isCompleted) null else uploadOrRecordError(noteWithUrl, firstError)
                }
            }
        }.awaitAll().filterNotNull()
        NoteUploads(uploadedNotes, if (firstError.isCompleted) firstError.await() else null)
    }

    /** Uploads one file and returns its note, or null when it failed; only the batch's first error is kept. */
    private suspend fun uploadOrRecordError(
        noteWithUrl: NoteWithUploadUrl,
        firstError: CompletableDeferred<Exception>
    ): NoteWithUploadUrl? =
        try {
            blobTransfer.upload(noteWithUrl.uploadUrl.uploadUrl, noteWithUrl.note.encryptedNote.cipherText)
            noteWithUrl
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            firstError.complete(error)
            null
        }

    /** Saves the notes whose files arrived; the result is empty when there are none or uploads are refused. */
    private suspend fun commitUploadedNotes(
        sessionToken: String,
        spaceRef: Long,
        uploadedNotes: List<NoteWithUploadUrl>,
        counts: SyncPassCounts
    ): Map<String, CloudBatchCommitResult> {
        if (uploadedNotes.isEmpty()) return emptyMap()
        val commitResults = counts.writeUnlessUploadsRefused {
            apiClient.commitItems(sessionToken, spaceRef, uploadedNotes.map(::itemToCommit))
        }
        return commitResults.orEmpty()
    }

    /** Describes an uploaded note for the commit request. */
    private fun itemToCommit(uploadedNote: NoteWithUploadUrl): CloudItemToCommit {
        val note = uploadedNote.note
        return CloudItemToCommit(
            itemId = note.itemId,
            baseRevision = note.baseRevision,
            itemType = note.itemType,
            payloadVersion = NOTE_PAYLOAD_SCHEMA_VERSION,
            parentId = note.keyParentId,
            lockedKey = note.noteKey.lockedKey,
            content = CloudCommitContent.Blob(
                objectKey = uploadedNote.uploadUrl.objectKey,
                nonce = note.encryptedNote.nonce,
                sizeBytes = note.fileSizeBytes
            )
        )
    }
}
