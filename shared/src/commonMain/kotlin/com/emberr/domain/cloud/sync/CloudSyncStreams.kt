// The change streams of one sync pass: their item records, keys, counts and readable payload versions.
package com.emberr.domain.cloud.sync

import com.emberr.data.local.room.dao.CloudItemDao
import com.emberr.data.local.room.entity.ACCOUNT_SPACE_ID
import com.emberr.data.local.room.entity.CloudItemEntity
import com.emberr.domain.cloud.api.CloudApiErrorCode
import com.emberr.domain.cloud.api.CloudApiException
import com.emberr.domain.cloud.api.CloudRemoteItem
import com.emberr.domain.cloud.api.fromBase64
import com.emberr.domain.cloud.api.toBase64
import com.emberr.domain.cloud.crypto.CloudEncryptedBytes
import com.emberr.domain.cloud.keys.CloudItemKeyManager
import com.emberr.domain.cloud.keys.CloudItemType
import com.emberr.domain.selfhost.translation.NOTE_PAYLOAD_SCHEMA_VERSION
import com.emberr.domain.util.sync.withSyncCoordinatorWaitingAtMost
import kotlin.time.Duration.Companion.seconds

internal const val SPACE_AND_FOLDER_PAYLOAD_VERSION = 1
internal const val LISTS_PAYLOAD_VERSION = 2
internal const val CHAT_PAYLOAD_VERSION = 1
internal const val EVENT_PAYLOAD_VERSION = 1
internal const val CREDENTIAL_KEYS_PAYLOAD_VERSION = 1
internal const val MAX_COMMIT_TRIES_PER_ITEM = 3

private val LOCAL_DATA_LOCK_MAX_WAIT = 10.seconds

private val highestPayloadVersionThisAppReads = mapOf(
    CloudItemType.SPACE to SPACE_AND_FOLDER_PAYLOAD_VERSION,
    CloudItemType.FOLDER to SPACE_AND_FOLDER_PAYLOAD_VERSION,
    CloudItemType.NOTE to NOTE_PAYLOAD_SCHEMA_VERSION,
    CloudItemType.DAILY to NOTE_PAYLOAD_SCHEMA_VERSION,
    CloudItemType.CHAT to CHAT_PAYLOAD_VERSION,
    CloudItemType.SPACE_LISTS to LISTS_PAYLOAD_VERSION,
    CloudItemType.ACCOUNT_LISTS to LISTS_PAYLOAD_VERSION,
    CloudItemType.EVENT to EVENT_PAYLOAD_VERSION,
    CloudItemType.CREDENTIAL_KEYS to CREDENTIAL_KEYS_PAYLOAD_VERSION
)

internal class CloudUpdateRequiredException : Exception("Emberr Cloud holds data this version of the app cannot read")

internal class CloudKeyNotFoundException : Exception("An item's key could not be opened because its parent's key is missing")

internal class CloudLocalDataBusyException : Exception("This device's notes stayed busy, so the sync stopped to try again later")

internal class CloudWaitingForAllowedNetworkException : Exception("This network is not one the user picked for sync")

private class LockedAnswer<T>(val value: T)

internal suspend fun <T> withLocalDataLock(block: suspend () -> T): T =
    (withSyncCoordinatorWaitingAtMost(LOCAL_DATA_LOCK_MAX_WAIT) { LockedAnswer(block()) } ?: throw CloudLocalDataBusyException()).value

internal class CloudStream(
    val appSpaceId: String,
    val spaceRef: Long,
    val lastRevisionSeen: Long,
    val rowsByItemId: MutableMap<String, CloudItemEntity>,
    val openKeys: MutableMap<String, ByteArray>
) {
    val isAccountStream: Boolean
        get() = appSpaceId == ACCOUNT_SPACE_ID
}

internal class SyncPassCounts {
    var receivedCount = 0
    var sentCount = 0
    var notSentCount = 0
    var spacesChanged = false
    var uploadsRefusedReason: CloudUploadsRefusedReason? = null

    suspend fun <Answer : Any> writeUnlessUploadsRefused(write: suspend () -> Answer): Answer? {
        if (uploadsRefusedReason != null) return null
        return try {
            write()
        } catch (error: CloudApiException) {
            uploadsRefusedReason = uploadsRefusedReasonOf(error) ?: throw error
            null
        }
    }

    fun passResult(): CloudSyncResult =
        uploadsRefusedReason?.let { reason -> CloudSyncResult.UploadsRefused(reason) }
            ?: CloudSyncResult.Done(receivedCount = receivedCount, sentCount = sentCount, notSentCount = notSentCount)
}

internal fun uploadsRefusedReasonOf(error: CloudApiException): CloudUploadsRefusedReason? = when (error.code) {
    CloudApiErrorCode.NO_ACTIVE_SUBSCRIPTION -> CloudUploadsRefusedReason.TRIAL_ENDED
    CloudApiErrorCode.STORAGE_LIMIT_EXCEEDED -> CloudUploadsRefusedReason.STORAGE_FULL
    else -> null
}

internal fun checkThisAppCanRead(item: CloudRemoteItem) {
    val highestPayloadVersion = item.itemType?.let(highestPayloadVersionThisAppReads::get)
    if (highestPayloadVersion == null || item.payloadVersion > highestPayloadVersion) {
        throw CloudUpdateRequiredException()
    }
}

internal class StreamItemKey(val openKey: ByteArray, val lockedKey: CloudEncryptedBytes)

internal fun rowForPulledItem(
    stream: CloudStream,
    item: CloudRemoteItem,
    itemType: CloudItemType,
    syncedUpdatedAt: Long
): CloudItemEntity {
    val previousRow = stream.rowsByItemId[item.itemId]
    return CloudItemEntity(
        spaceRef = stream.spaceRef,
        itemId = item.itemId,
        itemType = itemType.name,
        localId = item.itemId,
        parentId = item.parentId ?: previousRow?.parentId,
        encryptedKey = item.lockedKey?.cipherText?.toBase64() ?: previousRow?.encryptedKey,
        encryptedKeyNonce = item.lockedKey?.nonce?.toBase64() ?: previousRow?.encryptedKeyNonce,
        revision = item.revision,
        syncedUpdatedAt = syncedUpdatedAt,
        isDeleted = item.deleted
    )
}

/** The record of an item this device has just sent, whose key is locked by the stream's own key. */
internal fun rowForSentItem(
    stream: CloudStream,
    itemId: String,
    itemType: CloudItemType,
    lockedKey: CloudEncryptedBytes,
    revision: Long,
    syncedUpdatedAt: Long
): CloudItemEntity =
    CloudItemEntity(
        spaceRef = stream.spaceRef,
        itemId = itemId,
        itemType = itemType.name,
        localId = itemId,
        parentId = stream.appSpaceId,
        encryptedKey = lockedKey.cipherText.toBase64(),
        encryptedKeyNonce = lockedKey.nonce.toBase64(),
        revision = revision,
        syncedUpdatedAt = syncedUpdatedAt,
        isDeleted = false
    )

internal fun CloudItemEntity.lockedKeyOrNull(): CloudEncryptedBytes? {
    val cipherText = encryptedKey ?: return null
    val nonce = encryptedKeyNonce ?: return null
    return CloudEncryptedBytes(cipherText.fromBase64(), nonce.fromBase64())
}

internal class CloudStreamRecords(
    private val itemKeyManager: CloudItemKeyManager,
    private val cloudItemDao: CloudItemDao
) {

    suspend fun openKeyOf(
        stream: CloudStream,
        itemId: String,
        idsOnThisPath: MutableSet<String> = mutableSetOf()
    ): ByteArray {
        stream.openKeys[itemId]?.let { return it }
        val row = stream.rowsByItemId[itemId]
        val parentId = row?.parentId
        val lockedKey = row?.lockedKeyOrNull()
        if (parentId == null || lockedKey == null || !idsOnThisPath.add(itemId)) throw CloudKeyNotFoundException()
        val itemKey = itemKeyManager.unlockChildKey(lockedKey, itemId, openKeyOf(stream, parentId, idsOnThisPath), parentId)
        stream.openKeys[itemId] = itemKey
        return itemKey
    }

    suspend fun keyLockedByStream(stream: CloudStream, itemId: String, row: CloudItemEntity?): StreamItemKey {
        val savedLockedKey = row?.lockedKeyOrNull()
        if (row != null && savedLockedKey != null && row.parentId == stream.appSpaceId) {
            return StreamItemKey(openKey = openKeyOf(stream, itemId), lockedKey = savedLockedKey)
        }
        val newItemKey = itemKeyManager.newItemKey()
        return StreamItemKey(
            openKey = newItemKey,
            lockedKey = itemKeyManager.lockChildKey(
                childKey = newItemKey,
                childId = itemId,
                parentKey = openKeyOf(stream, stream.appSpaceId),
                parentId = stream.appSpaceId
            )
        )
    }

    suspend fun openPulledItemKey(stream: CloudStream, item: CloudRemoteItem): ByteArray {
        val lockedKey = item.lockedKey ?: throw CloudKeyNotFoundException()
        val parentId = item.parentId ?: throw CloudKeyNotFoundException()
        val itemKey = itemKeyManager.unlockChildKey(lockedKey, item.itemId, openKeyOf(stream, parentId), parentId)
        stream.openKeys[item.itemId] = itemKey
        return itemKey
    }

    suspend fun saveRow(stream: CloudStream, row: CloudItemEntity) {
        cloudItemDao.upsertItem(row)
        stream.rowsByItemId[row.itemId] = row
    }
}
