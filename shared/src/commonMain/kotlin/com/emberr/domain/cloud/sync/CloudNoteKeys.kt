// Finds, makes and locks the keys that notes are encrypted with in Emberr Cloud.
package com.emberr.domain.cloud.sync

import com.emberr.domain.cloud.crypto.CloudEncryptedBytes
import com.emberr.domain.cloud.keys.CloudItemKeyManager

/** A note's key as saved in one stream, locked by the key of its parent there. */
private class SavedNoteKey(val stream: CloudStream, val lockedKey: CloudEncryptedBytes, val parentId: String)

/** Prepares note keys from the records of the pass's streams. */
internal class CloudNoteKeys(
    private val itemKeyManager: CloudItemKeyManager,
    private val streamRecords: CloudStreamRecords
) {

    /** Whether the parent's own key is saved, so that it can lock a note's key. */
    fun keyParentHasKey(stream: CloudStream, keyParentId: String): Boolean {
        if (keyParentId == stream.appSpaceId) return true
        val parentRow = stream.rowsByItemId[keyParentId] ?: return false
        return !parentRow.isDeleted && parentRow.encryptedKey != null
    }

    /** The note's saved key locked for its current parent, or a new key when it has none. */
    suspend fun noteKeyToSend(
        streams: List<CloudStream>,
        stream: CloudStream,
        itemId: String,
        keyParentId: String
    ): StreamItemKey {
        val keyParentKey = streamRecords.openKeyOf(stream, keyParentId)
        val savedKey = savedNoteKeyOf(stream, itemId) ?: streams.firstNotNullOfOrNull { savedNoteKeyOf(it, itemId) }
        if (savedKey == null) {
            val newNoteKey = itemKeyManager.newItemKey()
            return StreamItemKey(
                openKey = newNoteKey,
                lockedKey = itemKeyManager.lockChildKey(newNoteKey, itemId, keyParentKey, keyParentId)
            )
        }
        val lockedKey = if (savedKey.stream === stream && savedKey.parentId == keyParentId) {
            savedKey.lockedKey
        } else {
            itemKeyManager.relockChildKeyForMove(
                lockedChildKey = savedKey.lockedKey,
                childId = itemId,
                oldParentKey = streamRecords.openKeyOf(savedKey.stream, savedKey.parentId),
                oldParentId = savedKey.parentId,
                newParentKey = keyParentKey,
                newParentId = keyParentId
            )
        }
        return StreamItemKey(openKey = streamRecords.openKeyOf(savedKey.stream, itemId), lockedKey = lockedKey)
    }

    /** The note's key saved in this stream, or null when it has none there. */
    private fun savedNoteKeyOf(stream: CloudStream, itemId: String): SavedNoteKey? {
        val row = stream.rowsByItemId[itemId] ?: return null
        val lockedKey = row.lockedKeyOrNull() ?: return null
        val parentId = row.parentId ?: return null
        return SavedNoteKey(stream, lockedKey, parentId)
    }
}
