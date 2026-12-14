package com.emberr.domain.cloud.sync

import com.emberr.data.local.room.dao.CloudItemDao
import com.emberr.data.local.room.entity.CloudItemEntity
import com.emberr.domain.calendar.CalendarEventSyncPayload
import com.emberr.domain.calendar.serverPayloadHasEveryLocalRow
import com.emberr.domain.cloud.api.CloudApiClient
import com.emberr.domain.cloud.api.CloudApiErrorCode
import com.emberr.domain.cloud.api.CloudApiException
import com.emberr.domain.cloud.api.CloudRemoteItem
import com.emberr.domain.cloud.api.CloudWriteResult
import com.emberr.domain.cloud.api.toBase64
import com.emberr.domain.cloud.crypto.CloudDecryptionException
import com.emberr.domain.cloud.keys.CloudItemKeyManager
import com.emberr.domain.cloud.keys.CloudItemType
import com.emberr.domain.repository.CalendarEventRepository
import kotlinx.serialization.json.Json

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

    internal suspend fun pushEvents(sessionToken: String, streams: List<CloudStream>, counts: SyncPassCounts) {
        val accountStream = streams.firstOrNull { it.isAccountStream } ?: return
        calendarEventRepository.getEventSyncPayloadsIncludingDeleted()
            .filterNot { payload -> cloudAlreadyHas(payload, accountStream.rowsByItemId[payload.event.eventId]) }
            .forEach { payload -> pushEvent(sessionToken, accountStream, payload.event.eventId, counts) }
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

    private suspend fun pushEvent(sessionToken: String, stream: CloudStream, eventId: String, counts: SyncPassCounts) {
        if (counts.uploadsRefusedReason != null) return
        repeat(MAX_COMMIT_TRIES_PER_ITEM) {
            val payload = calendarEventRepository.getEventSyncPayloadIncludingDeleted(eventId) ?: return
            val row = stream.rowsByItemId[eventId]
            if (cloudAlreadyHas(payload, row)) return

            val eventKey = streamRecords.keyLockedByStream(stream, eventId, row)
            val encryptedPayload = itemKeyManager.encryptContent(
                content = payloadJson.encodeToString(CalendarEventSyncPayload.serializer(), payload).encodeToByteArray(),
                itemKey = eventKey.openKey,
                itemType = CloudItemType.EVENT,
                itemId = eventId
            )
            val result = try {
                counts.writeUnlessUploadsRefused {
                    apiClient.commitInlineItem(
                        sessionToken = sessionToken,
                        spaceRef = stream.spaceRef,
                        itemId = eventId,
                        baseRevision = row?.revision ?: 0L,
                        itemType = CloudItemType.EVENT,
                        payloadVersion = EVENT_PAYLOAD_VERSION,
                        parentId = stream.appSpaceId,
                        lockedKey = eventKey.lockedKey,
                        encryptedPayload = encryptedPayload
                    )
                } ?: return
            } catch (error: CloudApiException) {
                if (error.code != CloudApiErrorCode.REQUEST_TOO_LARGE) throw error
                counts.notSentCount++
                return
            }
            when (result) {
                is CloudWriteResult.Saved -> {
                    stream.openKeys[eventId] = eventKey.openKey
                    streamRecords.saveRow(
                        stream,
                        CloudItemEntity(
                            spaceRef = stream.spaceRef,
                            itemId = eventId,
                            itemType = CloudItemType.EVENT.name,
                            localId = eventId,
                            parentId = stream.appSpaceId,
                            encryptedKey = eventKey.lockedKey.cipherText.toBase64(),
                            encryptedKeyNonce = eventKey.lockedKey.nonce.toBase64(),
                            revision = result.revision,
                            syncedUpdatedAt = payload.newestUpdatedAt(),
                            isDeleted = false
                        )
                    )
                    counts.sentCount++
                    return
                }
                is CloudWriteResult.Conflict -> takeInConflictingEvent(stream, eventId, result.currentItem, counts)
            }
        }
    }

    private fun cloudAlreadyHas(payload: CalendarEventSyncPayload, row: CloudItemEntity?): Boolean =
        row != null && payload.newestUpdatedAt() <= row.syncedUpdatedAt

    private suspend fun takeInConflictingEvent(
        stream: CloudStream,
        eventId: String,
        currentItem: CloudRemoteItem?,
        counts: SyncPassCounts
    ) {
        if (currentItem == null) {
            stream.rowsByItemId[eventId]?.let { row -> stream.rowsByItemId[eventId] = row.copy(revision = 0L) }
            return
        }
        checkThisAppCanRead(currentItem)
        check(currentItem.itemType == CloudItemType.EVENT) { "An item changed its type on the server" }
        applyPulledEvent(stream, currentItem, counts)
    }
}
