// Sends and receives calendar events for Emberr Cloud.
package com.emberr.domain.cloud.sync

import com.emberr.data.local.room.dao.CloudItemDao
import com.emberr.data.local.room.entity.CloudItemEntity
import com.emberr.domain.calendar.CalendarEventSyncPayload
import com.emberr.domain.calendar.serverPayloadHasEveryLocalRow
import com.emberr.domain.cloud.api.CloudApiClient
import com.emberr.domain.cloud.api.CloudCommitContent
import com.emberr.domain.cloud.api.CloudItemToCommit
import com.emberr.domain.cloud.api.CloudRemoteItem
import com.emberr.domain.cloud.crypto.CloudDecryptionException
import com.emberr.domain.cloud.crypto.CloudEncryptedBytes
import com.emberr.domain.cloud.keys.CloudItemKeyManager
import com.emberr.domain.cloud.keys.CloudItemType
import com.emberr.domain.cloud.sync.batch.CloudBatchItem
import com.emberr.domain.cloud.sync.batch.sendInBatches
import com.emberr.domain.cloud.sync.batch.settleBatch
import com.emberr.domain.repository.CalendarEventRepository
import kotlinx.serialization.json.Json

private const val MAX_EVENT_SIZE_BYTES = 1024 * 1024
private const val MAX_EVENT_BATCH_BASE64_CHARACTERS = 1024L * 1024
private const val BASE64_CHARACTERS_PER_GROUP = 4L
private const val BYTES_PER_BASE64_GROUP = 3L

/** An event encrypted for sending, with the time of the copy that was encrypted. */
private class EncryptedEventToSend(
    override val itemId: String,
    val newestUpdatedAt: Long,
    val eventKey: StreamItemKey,
    val baseRevision: Long,
    val encryptedPayload: CloudEncryptedBytes
) : CloudBatchItem {
    override val sizeInBatch: Long
        get() = encryptedPayload.cipherText.size * BASE64_CHARACTERS_PER_GROUP / BYTES_PER_BASE64_GROUP
}

/** Pulls events into the calendar and pushes the ones that changed on this device. */
class CloudCalendarEventSync(
    private val apiClient: CloudApiClient,
    private val itemKeyManager: CloudItemKeyManager,
    cloudItemDao: CloudItemDao,
    private val calendarEventRepository: CalendarEventRepository
) {

    private val payloadJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val streamRecords = CloudStreamRecords(itemKeyManager, cloudItemDao)

    internal suspend fun applyPulledEvents(
        itemsNotYetAppliedByStream: List<Pair<CloudStream, List<CloudRemoteItem>>>,
        counts: SyncPassCounts
    ) {
        itemsNotYetAppliedByStream
            .filter { (stream, _) -> stream.isAccountStream }
            .forEach { (stream, items) ->
                items.filter { it.itemType == CloudItemType.EVENT }.forEach { item -> applyPulledEvent(stream, item, counts) }
            }
    }

    /** Sends every event the Cloud lacks, in batches. */
    internal suspend fun pushEvents(sessionToken: String, streams: List<CloudStream>, counts: SyncPassCounts) {
        val accountStream = streams.firstOrNull { it.isAccountStream } ?: return
        val eventIdsToSend = calendarEventRepository.getEventSyncPayloadsIncludingDeleted()
            .filterNot { payload -> cloudAlreadyHas(payload, accountStream.rowsByItemId[payload.event.eventId]) }
            .map { payload -> payload.event.eventId }
        sendInBatches(
            localIds = eventIdsToSend,
            maxBatchSize = MAX_EVENT_BATCH_BASE64_CHARACTERS,
            counts = counts,
            prepare = { eventId -> prepareEvent(accountStream, eventId, counts) },
            sendBatch = { batch -> sendEventBatch(sessionToken, accountStream, batch, counts) }
        )
    }

    private suspend fun applyPulledEvent(stream: CloudStream, item: CloudRemoteItem, counts: SyncPassCounts) {
        if (item.deleted) {
            withLocalDataLock { applyEventTombstone(stream, item, counts) }
            return
        }
        val pulledPayload = openPulledEvent(stream, item).withEventId(item.itemId)
        withLocalDataLock {
            val writtenEventIds = calendarEventRepository.applyIncomingEventsWhileSyncLockHeld(
                listOf(pulledPayload.event),
                pulledPayload.changes
            )
            if (writtenEventIds.isNotEmpty()) counts.receivedCount++
            streamRecords.saveRow(stream, rowForPulledItem(stream, item, CloudItemType.EVENT, syncedUpdatedAtAfterPull(pulledPayload)))
        }
    }

    private suspend fun syncedUpdatedAtAfterPull(pulledPayload: CalendarEventSyncPayload): Long {
        val localPayload = calendarEventRepository.getEventSyncPayloadIncludingDeleted(pulledPayload.event.eventId)
        val cloudHasEveryLocalRow = localPayload == null || serverPayloadHasEveryLocalRow(pulledPayload, localPayload)
        return if (cloudHasEveryLocalRow) pulledPayload.newestUpdatedAt() else 0L
    }

    private suspend fun applyEventTombstone(stream: CloudStream, item: CloudRemoteItem, counts: SyncPassCounts) {
        var syncedUpdatedAt = tombstoneTimeInMillis(item.updatedAtMicroseconds)
        val localEvent = calendarEventRepository.getEventSyncPayloadIncludingDeleted(item.itemId)?.event
        if (localEvent != null && !localEvent.isDeleted &&
            !localEditIsNewerThanTombstone(localEvent.updatedAt, item.updatedAtMicroseconds)
        ) {
            syncedUpdatedAt = maxOf(syncedUpdatedAt, localEvent.updatedAt + 1)
            val deletedEvent = localEvent.copy(isDeleted = true, updatedAt = syncedUpdatedAt)
            val writtenEventIds = calendarEventRepository.applyIncomingEventsWhileSyncLockHeld(listOf(deletedEvent), emptyList())
            if (writtenEventIds.isNotEmpty()) counts.receivedCount++
        }
        streamRecords.saveRow(stream, rowForPulledItem(stream, item, CloudItemType.EVENT, syncedUpdatedAt))
    }

    private suspend fun openPulledEvent(stream: CloudStream, item: CloudRemoteItem): CalendarEventSyncPayload {
        val encryptedPayload = item.inlinePayload ?: throw CloudDecryptionException()
        val eventKey = streamRecords.openPulledItemKey(stream, item)
        val eventJson = itemKeyManager.decryptContent(encryptedPayload, eventKey, CloudItemType.EVENT, item.itemId).decodeToString()
        return payloadJson.decodeFromString(CalendarEventSyncPayload.serializer(), eventJson)
    }

    /** Encrypts an event the Cloud lacks; an event over the server's size limit is counted and left out. */
    private suspend fun prepareEvent(stream: CloudStream, eventId: String, counts: SyncPassCounts): EncryptedEventToSend? {
        val payload = calendarEventRepository.getEventSyncPayloadIncludingDeleted(eventId) ?: return null
        val row = stream.rowsByItemId[eventId]
        if (cloudAlreadyHas(payload, row)) return null

        val eventKey = streamRecords.keyLockedByStream(stream, eventId, row)
        val encryptedPayload = itemKeyManager.encryptContent(
            content = payloadJson.encodeToString(CalendarEventSyncPayload.serializer(), payload).encodeToByteArray(),
            itemKey = eventKey.openKey,
            itemType = CloudItemType.EVENT,
            itemId = eventId
        )
        if (encryptedPayload.cipherText.size > MAX_EVENT_SIZE_BYTES) {
            counts.notSentCount++
            return null
        }
        return EncryptedEventToSend(
            itemId = eventId,
            newestUpdatedAt = payload.newestUpdatedAt(),
            eventKey = eventKey,
            baseRevision = row?.revision ?: 0L,
            encryptedPayload = encryptedPayload
        )
    }

    /** Commits one batch, merges the events that changed on the server, and returns their ids to send again. */
    private suspend fun sendEventBatch(
        sessionToken: String,
        stream: CloudStream,
        batch: List<EncryptedEventToSend>,
        counts: SyncPassCounts
    ): List<String> {
        val resultsByItemId = counts.writeUnlessUploadsRefused {
            apiClient.commitItems(sessionToken, stream.spaceRef, batch.map { event -> itemToCommit(stream, event) })
        } ?: return emptyList()
        val conflicts = settleBatch(batch, resultsByItemId, counts) { event, revision ->
            rememberSentEvent(stream, event, revision)
        }
        return conflicts.map { conflict ->
            takeInConflictingEvent(stream, conflict.sentItem.itemId, conflict.currentItem, counts)
            conflict.sentItem.itemId
        }
    }

    /** Describes an encrypted event for the commit request. */
    private fun itemToCommit(stream: CloudStream, event: EncryptedEventToSend) = CloudItemToCommit(
        itemId = event.itemId,
        baseRevision = event.baseRevision,
        itemType = CloudItemType.EVENT,
        payloadVersion = EVENT_PAYLOAD_VERSION,
        parentId = stream.appSpaceId,
        lockedKey = event.eventKey.lockedKey,
        content = CloudCommitContent.Inline(event.encryptedPayload)
    )

    /** Saves that the Cloud holds the copy that was sent, so an edit made after it still counts as unsent. */
    private suspend fun rememberSentEvent(stream: CloudStream, event: EncryptedEventToSend, revision: Long) {
        stream.openKeys[event.itemId] = event.eventKey.openKey
        streamRecords.saveRow(
            stream,
            rowForSentItem(
                stream = stream,
                itemId = event.itemId,
                itemType = CloudItemType.EVENT,
                lockedKey = event.eventKey.lockedKey,
                revision = revision,
                syncedUpdatedAt = event.newestUpdatedAt
            )
        )
    }

    /** Whether the Cloud copy is at least as new as the event and all its day changes. */
    private fun cloudAlreadyHas(payload: CalendarEventSyncPayload, row: CloudItemEntity?): Boolean =
        row != null && payload.newestUpdatedAt() <= row.syncedUpdatedAt

    /** Merges the Cloud's current event into the local one; with no Cloud copy, the next try sends it as a new item. */
    private suspend fun takeInConflictingEvent(
        stream: CloudStream,
        eventId: String,
        currentItem: CloudRemoteItem?,
        counts: SyncPassCounts
    ) {
        if (currentItem == null) {
            stream.forgetRevisionOf(eventId)
            return
        }
        checkThisAppCanRead(currentItem)
        check(currentItem.itemType == CloudItemType.EVENT) { "An item changed its type on the server" }
        applyPulledEvent(stream, currentItem, counts)
    }
}
