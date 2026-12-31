// Remembers which credential keys Emberr Cloud has, so a key it lacks is always noticed.
package com.emberr.domain.cloud.sync

import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.room.entity.CloudItemEntity
import com.emberr.domain.credentials.CredentialVault
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** The key ids found in one revision of the Cloud keyring; it holds no key values. */
@Serializable
private class CloudKeyIdsRecord(val spaceRef: Long, val revision: Long, val keyIds: Set<String>)

/** Compares this device's credential keys with the ids recorded from the last Cloud keyring it saw. */
class CloudCredentialKeyRecords(
    private val settingsManager: SettingsManager,
    private val credentialVault: CredentialVault
) {

    /** The key ids Cloud holds at this row's revision, or null when the record is about another revision. */
    internal fun findKeyIdsInCloud(keyringRow: CloudItemEntity): Set<String>? {
        val savedRecord = settingsManager.getCloudCredentialKeyIdsRecord() ?: return null
        val record = try {
            Json.decodeFromString(CloudKeyIdsRecord.serializer(), savedRecord)
        } catch (_: SerializationException) {
            return null
        }
        val isAboutThisRevision = record.spaceRef == keyringRow.spaceRef && record.revision == keyringRow.revision
        return if (isAboutThisRevision) record.keyIds else null
    }

    /** Records which key ids Cloud holds at this row's revision. */
    internal fun rememberKeyIdsInCloud(keyringRow: CloudItemEntity, keyIds: Set<String>) {
        val record = CloudKeyIdsRecord(keyringRow.spaceRef, keyringRow.revision, keyIds)
        settingsManager.saveCloudCredentialKeyIdsRecord(Json.encodeToString(CloudKeyIdsRecord.serializer(), record))
    }

    /** Whether this device can read a key that Cloud lacks, or cannot tell if Cloud has it. */
    internal suspend fun hasUnsentKeys(keyringRow: CloudItemEntity?): Boolean {
        val readableKeys = credentialVault.allReadableKeys()
        if (readableKeys.isEmpty()) return false
        if (keyringRow == null) return true
        val keyIdsInCloud = findKeyIdsInCloud(keyringRow) ?: return true
        return readableKeys.any { key -> key.id !in keyIdsInCloud }
    }
}
