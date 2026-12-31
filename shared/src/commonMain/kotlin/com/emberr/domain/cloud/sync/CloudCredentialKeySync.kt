// Syncs the keys that unlock credentials cards through Emberr Cloud, only ever adding keys on both sides.
package com.emberr.domain.cloud.sync

import com.emberr.data.local.room.dao.CloudItemDao
import com.emberr.data.local.room.entity.CloudItemEntity
import com.emberr.domain.cloud.api.CloudApiClient
import com.emberr.domain.cloud.api.CloudChanges
import com.emberr.domain.cloud.api.CloudRemoteItem
import com.emberr.domain.cloud.api.CloudWriteResult
import com.emberr.domain.cloud.crypto.CloudDecryptionException
import com.emberr.domain.cloud.keys.CloudItemKeyManager
import com.emberr.domain.cloud.keys.CloudItemType
import com.emberr.domain.credentials.CredentialVault
import com.emberr.domain.model.CredentialKey
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

internal const val CREDENTIAL_KEYS_ITEM_ID = "credential_keys"

/** Keeps this device's credential keys and the Cloud keyring item holding the same keys. */
class CloudCredentialKeySync(
    private val apiClient: CloudApiClient,
    private val itemKeyManager: CloudItemKeyManager,
    cloudItemDao: CloudItemDao,
    private val credentialVault: CredentialVault,
    private val keyRecords: CloudCredentialKeyRecords
) {

    private val payloadJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val keyListSerializer = ListSerializer(CredentialKey.serializer())
    private val streamRecords = CloudStreamRecords(itemKeyManager, cloudItemDao)

    /** Saves the keys Cloud has, then sends the ones it lacks; it must run before any note is applied or sent. */
    internal suspend fun syncKeys(
        sessionToken: String,
        itemsNotYetAppliedByStream: List<Pair<CloudStream, List<CloudRemoteItem>>>,
        counts: SyncPassCounts
    ) {
        val (accountStream, pulledItems) = itemsNotYetAppliedByStream.firstOrNull { (stream, _) -> stream.isAccountStream } ?: return
        val pulledKeyring = pulledItems.firstOrNull(::isKeyring)
        val keysInCloud = readKeysInCloudIfSyncIsNeeded(sessionToken, accountStream, pulledKeyring, counts) ?: return
        sendKeysMissingInCloud(sessionToken, accountStream, keysInCloud, counts)
    }

    /** The keys Cloud holds, or null when both sides already match or the keyring could not be downloaded again. */
    private suspend fun readKeysInCloudIfSyncIsNeeded(
        sessionToken: String,
        stream: CloudStream,
        pulledKeyring: CloudRemoteItem?,
        counts: SyncPassCounts
    ): List<CredentialKey>? {
        if (pulledKeyring != null) return takeInKeyring(stream, pulledKeyring, counts)
        val savedRow = stream.rowsByItemId[CREDENTIAL_KEYS_ITEM_ID]
        if (cloudAndDeviceHaveTheSameKeys(savedRow)) return null
        if (savedRow == null || savedRow.isDeleted) return emptyList()
        val currentKeyring = downloadKeyringAgain(sessionToken, stream, savedRow) ?: return null
        return takeInKeyring(stream, currentKeyring, counts)
    }

    /** The keyring has a fixed id, so both the type and the id must match. */
    private fun isKeyring(item: CloudRemoteItem): Boolean =
        item.itemType == CloudItemType.CREDENTIAL_KEYS && item.itemId == CREDENTIAL_KEYS_ITEM_ID

    /** False also when a key from Cloud could not be saved here earlier, so saving it is tried again. */
    private suspend fun cloudAndDeviceHaveTheSameKeys(savedRow: CloudItemEntity?): Boolean {
        if (keyRecords.hasUnsentKeys(savedRow)) return false
        if (savedRow == null) return true
        val keyIdsInCloud = keyRecords.findKeyIdsInCloud(savedRow) ?: return false
        return keyIdsInCloud.all { keyId -> credentialVault.hasReadableKey(keyId) }
    }

    /** Asks for the one change at the keyring's saved revision; null when the answer is anything but the keyring. */
    private suspend fun downloadKeyringAgain(sessionToken: String, stream: CloudStream, savedRow: CloudItemEntity): CloudRemoteItem? {
        val changes = apiClient.fetchChanges(
            sessionToken = sessionToken,
            spaceRef = stream.spaceRef,
            since = savedRow.revision - 1,
            limit = 1
        )
        if (changes !is CloudChanges.Page) return null
        val firstChangedItem = changes.items.firstOrNull() ?: return null
        return if (isKeyring(firstChangedItem)) firstChangedItem else null
    }

    /** Adds a keyring's keys to this device and returns them; a deleted keyring removes nothing here. */
    private suspend fun takeInKeyring(stream: CloudStream, item: CloudRemoteItem, counts: SyncPassCounts): List<CredentialKey> {
        checkThisAppCanRead(item)
        val keysInCloud = if (item.deleted) emptyList() else openKeyring(stream, item)
        val keysNewToThisDevice = keysInCloud.filterNot { key -> credentialVault.hasReadableKey(key.id) }
        if (keysNewToThisDevice.isNotEmpty() && credentialVault.mergeKeys(keysNewToThisDevice)) counts.receivedCount++

        val row = rowForPulledItem(stream, item, CloudItemType.CREDENTIAL_KEYS, newestCreationTime(keysInCloud))
        saveRowAndKeyIds(stream, row, keysInCloud)
        return keysInCloud
    }

    /** Decrypts a keyring; a JSON error can quote key values, so it is replaced by an error without details. */
    private suspend fun openKeyring(stream: CloudStream, item: CloudRemoteItem): List<CredentialKey> {
        val encryptedPayload = item.inlinePayload ?: throw CloudDecryptionException()
        val keyringKey = streamRecords.openPulledItemKey(stream, item)
        val keysJson = itemKeyManager
            .decryptContent(encryptedPayload, keyringKey, CloudItemType.CREDENTIAL_KEYS, item.itemId)
            .decodeToString()
        return try {
            payloadJson.decodeFromString(keyListSerializer, keysJson).distinctBy { key -> key.id }
        } catch (_: SerializationException) {
            throw CloudDecryptionException()
        }
    }

    /** Sends the Cloud's own keys plus this device's extra ones, so a key this device cannot read is never dropped. */
    private suspend fun sendKeysMissingInCloud(
        sessionToken: String,
        stream: CloudStream,
        keysInCloudAtStart: List<CredentialKey>,
        counts: SyncPassCounts
    ) {
        var keysInCloud = keysInCloudAtStart
        repeat(MAX_COMMIT_TRIES_PER_ITEM) {
            val keyIdsInCloud = keysInCloud.mapTo(HashSet()) { key -> key.id }
            val keysMissingInCloud = credentialVault.allReadableKeys().filter { key -> key.id !in keyIdsInCloud }
            if (keysMissingInCloud.isEmpty()) return

            val keysToSend = keysInCloud + keysMissingInCloud
            val result = commitKeyring(sessionToken, stream, keysToSend, counts) ?: return
            when (result) {
                is CloudWriteResult.Saved -> {
                    counts.sentCount++
                    return
                }
                is CloudWriteResult.Conflict -> keysInCloud = takeInConflictingKeyring(stream, result.currentItem, counts)
            }
        }
    }

    /** Writes the keyring over the revision this device last saw; null when Cloud refuses uploads. */
    private suspend fun commitKeyring(
        sessionToken: String,
        stream: CloudStream,
        keysToSend: List<CredentialKey>,
        counts: SyncPassCounts
    ): CloudWriteResult? {
        val savedRow = stream.rowsByItemId[CREDENTIAL_KEYS_ITEM_ID]
        val keyringKey = streamRecords.keyLockedByStream(stream, CREDENTIAL_KEYS_ITEM_ID, savedRow)
        val encryptedPayload = itemKeyManager.encryptContent(
            content = payloadJson.encodeToString(keyListSerializer, keysToSend).encodeToByteArray(),
            itemKey = keyringKey.openKey,
            itemType = CloudItemType.CREDENTIAL_KEYS,
            itemId = CREDENTIAL_KEYS_ITEM_ID
        )
        val result = counts.writeUnlessUploadsRefused {
            apiClient.commitInlineItem(
                sessionToken = sessionToken,
                spaceRef = stream.spaceRef,
                itemId = CREDENTIAL_KEYS_ITEM_ID,
                baseRevision = savedRow?.revision ?: 0L,
                itemType = CloudItemType.CREDENTIAL_KEYS,
                payloadVersion = CREDENTIAL_KEYS_PAYLOAD_VERSION,
                parentId = stream.appSpaceId,
                lockedKey = keyringKey.lockedKey,
                encryptedPayload = encryptedPayload
            )
        }
        if (result is CloudWriteResult.Saved) saveSentKeyring(stream, keyringKey, result.revision, keysToSend)
        return result
    }

    /** Records the keyring this device has just sent, so the next sync knows Cloud has these keys. */
    private suspend fun saveSentKeyring(stream: CloudStream, keyringKey: StreamItemKey, revision: Long, sentKeys: List<CredentialKey>) {
        stream.openKeys[CREDENTIAL_KEYS_ITEM_ID] = keyringKey.openKey
        val sentRow = rowForSentItem(
            stream = stream,
            itemId = CREDENTIAL_KEYS_ITEM_ID,
            itemType = CloudItemType.CREDENTIAL_KEYS,
            lockedKey = keyringKey.lockedKey,
            revision = revision,
            syncedUpdatedAt = newestCreationTime(sentKeys)
        )
        saveRowAndKeyIds(stream, sentRow, sentKeys)
    }

    /** Takes in the keyring another device wrote first and returns its keys, to be added to on the next try. */
    private suspend fun takeInConflictingKeyring(
        stream: CloudStream,
        currentItem: CloudRemoteItem?,
        counts: SyncPassCounts
    ): List<CredentialKey> {
        if (currentItem == null) {
            val savedRow = stream.rowsByItemId[CREDENTIAL_KEYS_ITEM_ID]
            if (savedRow != null) stream.rowsByItemId[CREDENTIAL_KEYS_ITEM_ID] = savedRow.copy(revision = 0L)
            return emptyList()
        }
        check(isKeyring(currentItem)) { "An item changed its type on the server" }
        return takeInKeyring(stream, currentItem, counts)
    }

    /** Saves the item record together with the ids it holds, so both describe the same revision. */
    private suspend fun saveRowAndKeyIds(stream: CloudStream, row: CloudItemEntity, keysInCloud: List<CredentialKey>) {
        keyRecords.rememberKeyIdsInCloud(row, keysInCloud.mapTo(HashSet()) { key -> key.id })
        streamRecords.saveRow(stream, row)
    }

    /** The creation time of the newest key, or 0 for an empty list. */
    private fun newestCreationTime(keys: List<CredentialKey>): Long = keys.maxOfOrNull { key -> key.createdAt } ?: 0L
}
