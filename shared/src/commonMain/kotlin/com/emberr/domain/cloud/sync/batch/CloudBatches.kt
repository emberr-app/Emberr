// Splits items into batches the Emberr Cloud server accepts, sends them, and settles what the server answered for each item.
package com.emberr.domain.cloud.sync.batch

import com.emberr.domain.cloud.api.CloudApiException
import com.emberr.domain.cloud.api.CloudBatchCommitResult
import com.emberr.domain.cloud.api.CloudRemoteItem
import com.emberr.domain.cloud.sync.MAX_COMMIT_TRIES_PER_ITEM
import com.emberr.domain.cloud.sync.SyncPassCounts

internal const val MAX_ITEMS_PER_BATCH = 100

/** An encrypted item that is ready to go into a batch. */
internal interface CloudBatchItem {
    val itemId: String

    /** How much of the batch's size limit this item takes. */
    val sizeInBatch: Long
}

/** An item the server refused because its Cloud copy changed; without a current item the Cloud holds no copy. */
internal class CloudBatchConflict<Prepared>(val sentItem: Prepared, val currentItem: CloudRemoteItem?)

/** Sends items in batches, trying each up to three times while sendBatch returns its id; a refusal of all uploads ends it. */
internal suspend fun <Prepared : CloudBatchItem> sendInBatches(
    localIds: List<String>,
    maxBatchSize: Long,
    counts: SyncPassCounts,
    prepare: suspend (localId: String) -> Prepared?,
    sendBatch: suspend (List<Prepared>) -> List<String>
) {
    var idsToSend = localIds
    repeat(MAX_COMMIT_TRIES_PER_ITEM) {
        val idsLeft = ArrayDeque(idsToSend)
        val idsToTryAgain = mutableListOf<String>()
        while (idsLeft.isNotEmpty() && counts.uploadsRefusedReason == null) {
            val batch = takeNextBatch(idsLeft, maxBatchSize, prepare)
            if (batch.isNotEmpty()) idsToTryAgain += sendBatch(batch)
        }
        idsToSend = idsToTryAgain
    }
}

/** Prepares items from the front of the list until the batch is full, leaving a repeated item id for the next batch. */
internal suspend fun <Prepared : CloudBatchItem> takeNextBatch(
    idsLeft: ArrayDeque<String>,
    maxBatchSize: Long,
    prepare: suspend (localId: String) -> Prepared?
): List<Prepared> {
    val batch = mutableListOf<Prepared>()
    val itemIdsInBatch = HashSet<String>()
    var batchSize = 0L
    while (idsLeft.isNotEmpty() && batch.size < MAX_ITEMS_PER_BATCH && batchSize < maxBatchSize) {
        val localId = idsLeft.removeFirst()
        val preparedItem = prepare(localId) ?: continue
        if (!itemIdsInBatch.add(preparedItem.itemId)) {
            idsLeft.addFirst(localId)
            break
        }
        batch += preparedItem
        batchSize += preparedItem.sizeInBatch
    }
    return batch
}

/** Records every saved item first, then the refused ones, and returns the conflicts; an unexpected refusal ends the pass. */
internal suspend fun <Prepared : CloudBatchItem> settleBatch(
    batch: List<Prepared>,
    resultsByItemId: Map<String, CloudBatchCommitResult>,
    counts: SyncPassCounts,
    rememberSentItem: suspend (sentItem: Prepared, revision: Long) -> Unit
): List<CloudBatchConflict<Prepared>> {
    rememberSavedItems(batch, resultsByItemId, counts, rememberSentItem)
    recordRefusals(resultsByItemId.values, counts)
    return conflictsIn(batch, resultsByItemId)
}

/** Records and counts the items the server saved. */
private suspend fun <Prepared : CloudBatchItem> rememberSavedItems(
    batch: List<Prepared>,
    resultsByItemId: Map<String, CloudBatchCommitResult>,
    counts: SyncPassCounts,
    rememberSentItem: suspend (sentItem: Prepared, revision: Long) -> Unit
) {
    for (item in batch) {
        val result = resultsByItemId[item.itemId]
        if (result is CloudBatchCommitResult.Saved) {
            rememberSentItem(item, result.revision)
            counts.sentCount++
        }
    }
}

/** Records every expected refusal, then throws the first unexpected one if there is any. */
private fun recordRefusals(results: Collection<CloudBatchCommitResult>, counts: SyncPassCounts) {
    var firstUnexpectedError: CloudApiException? = null
    for (result in results) {
        if (result !is CloudBatchCommitResult.Refused) continue
        val wasExpected = counts.recordExpectedRefusal(result.error)
        if (!wasExpected && firstUnexpectedError == null) firstUnexpectedError = result.error
    }
    if (firstUnexpectedError != null) throw firstUnexpectedError
}

/** The items whose Cloud copy changed, each with that copy. */
private fun <Prepared : CloudBatchItem> conflictsIn(
    batch: List<Prepared>,
    resultsByItemId: Map<String, CloudBatchCommitResult>
): List<CloudBatchConflict<Prepared>> {
    val conflicts = mutableListOf<CloudBatchConflict<Prepared>>()
    for (item in batch) {
        val result = resultsByItemId[item.itemId]
        if (result is CloudBatchCommitResult.Conflict) conflicts += CloudBatchConflict(item, result.currentItem)
    }
    return conflicts
}
