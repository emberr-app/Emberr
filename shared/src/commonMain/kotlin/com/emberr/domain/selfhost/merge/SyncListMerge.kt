// Merges lists of synced rows from two devices, keeping the newest copy of each row.
package com.emberr.domain.selfhost.merge

import com.emberr.data.local.room.entity.TaskOccurrenceChangeEntity
import com.emberr.data.local.room.entity.BirthdayReminderSettingsEntity
import com.emberr.data.local.room.entity.CategoryEntity
import com.emberr.data.local.room.entity.InboxItemStateEntity
import com.emberr.data.local.room.entity.PluginSettingEntity
import com.emberr.data.local.room.entity.CustomPropertyEntity
import com.emberr.data.local.room.entity.FolderEntity
import com.emberr.data.local.room.entity.NewItemDefaultEntity
import com.emberr.data.local.room.entity.PropertyTagEntity
import com.emberr.data.local.room.entity.SelfHostDeletedApiConfigEntity
import com.emberr.data.local.room.entity.SpaceEntity
import com.emberr.domain.ai.external.ExternalAiProvider
import com.emberr.domain.ai.external.ExternalAiProviderConfig
import com.emberr.domain.selfhost.sync.ApiConfigSyncEntry

/** Spaces from both devices, keeping the newest copy of each. */
fun mergeSpaces(localSpaces: List<SpaceEntity>, remoteSpaces: List<SpaceEntity>): List<SpaceEntity> =
    mergeRowsNewestWinsTieGoesToRemote(localSpaces, remoteSpaces, keyOf = { it.spaceId }, updatedAtOf = { it.updatedAt })

/** Folders from both devices, keeping the newest copy of each. */
fun mergeFolders(localFolders: List<FolderEntity>, remoteFolders: List<FolderEntity>): List<FolderEntity> =
    mergeRowsNewestWinsTieGoesToRemote(localFolders, remoteFolders, keyOf = { it.folderId }, updatedAtOf = { it.updatedAt })

/** Calendar categories from both devices, keeping the newest copy of each. */
fun mergeCategories(localCategories: List<CategoryEntity>, remoteCategories: List<CategoryEntity>): List<CategoryEntity> =
    mergeRowsNewestWinsTieGoesToRemote(localCategories, remoteCategories, keyOf = { it.categoryId }, updatedAtOf = { it.updatedAt })

/** Property tags from both devices, keeping the newest copy of each. */
fun mergePropertyTags(localTags: List<PropertyTagEntity>, remoteTags: List<PropertyTagEntity>): List<PropertyTagEntity> =
    mergeRowsNewestWinsTieGoesToRemote(localTags, remoteTags, keyOf = { it.tagId }, updatedAtOf = { it.updatedAt })

/** Custom properties from both devices, keeping the newest copy of each. */
fun mergeCustomProperties(
    localProperties: List<CustomPropertyEntity>,
    remoteProperties: List<CustomPropertyEntity>
): List<CustomPropertyEntity> =
    mergeRowsNewestWinsTieGoesToRemote(localProperties, remoteProperties, keyOf = { it.propertyId }, updatedAtOf = { it.updatedAt })

/** Changes to single days of repeating to-dos from both devices, keeping the newest copy of each day. */
fun mergeTaskOccurrenceChanges(
    localOccurrenceChanges: List<TaskOccurrenceChangeEntity>,
    remoteOccurrenceChanges: List<TaskOccurrenceChangeEntity>
): List<TaskOccurrenceChangeEntity> {
    val localByKey = localOccurrenceChanges.associateBy(::occurrenceKeyOf)
    val remoteWithReminders = remoteOccurrenceChanges.map { remote -> withRemindersAnOlderAppDropped(remote, localByKey[occurrenceKeyOf(remote)]) }
    return mergeRowsNewestWinsTieGoesToRemote(localOccurrenceChanges, remoteWithReminders, keyOf = ::occurrenceKeyOf, updatedAtOf = { it.updatedAt })
}

/** The local copy when the remote one is the same row without its reminder list, which older app versions leave out; else the remote copy. */
private fun withRemindersAnOlderAppDropped(remote: TaskOccurrenceChangeEntity, local: TaskOccurrenceChangeEntity?): TaskOccurrenceChangeEntity {
    if (local == null || remote.overrideReminderMinutesBefore != null) return remote
    val remoteWithLocalReminders = remote.copy(overrideReminderMinutesBefore = local.overrideReminderMinutesBefore)
    return if (remoteWithLocalReminders == local) local else remote
}

/** Inbox read and archived marks from both devices, keeping the newest copy of each. */
fun mergeInboxItemStates(
    localStates: List<InboxItemStateEntity>,
    remoteStates: List<InboxItemStateEntity>
): List<InboxItemStateEntity> =
    mergeRowsNewestWinsTieGoesToRemote(localStates, remoteStates, keyOf = { it.itemKey }, updatedAtOf = { it.updatedAt })

/** The birthday reminder settings from whichever device changed them last. */
fun mergeBirthdayReminderSettings(
    localSettings: List<BirthdayReminderSettingsEntity>,
    remoteSettings: List<BirthdayReminderSettingsEntity>
): List<BirthdayReminderSettingsEntity> =
    mergeRowsNewestWinsTieGoesToRemote(localSettings, remoteSettings, keyOf = { it.settingsId }, updatedAtOf = { it.updatedAt })

/** Each plugin's switch from whichever device changed it last; a tie goes to the remote copy. */
fun mergePluginSettings(
    localSettings: List<PluginSettingEntity>,
    remoteSettings: List<PluginSettingEntity>
): List<PluginSettingEntity> =
    mergeRowsNewestWinsTieGoesToRemote(localSettings, remoteSettings, keyOf = { it.pluginId }, updatedAtOf = { it.updatedAt })

/** Each default for new items from whichever device changed them last; a tie goes to the remote copy. */
fun mergeNewItemDefaults(
    localSettings: List<NewItemDefaultEntity>,
    remoteSettings: List<NewItemDefaultEntity>
): List<NewItemDefaultEntity> =
    mergeRowsNewestWinsTieGoesToRemote(localSettings, remoteSettings, keyOf = { it.settingId }, updatedAtOf = { it.updatedAt })

/** The key that names one day of one repeating to-do. */
private fun occurrenceKeyOf(occurrenceChange: TaskOccurrenceChangeEntity): String =
    "${occurrenceChange.blockId}|${occurrenceChange.occurrenceDate}"

/** Rows from both devices by key, keeping the copy with the newer updatedAt; a tie goes to the remote copy. */
private fun <Row> mergeRowsNewestWinsTieGoesToRemote(
    localRows: List<Row>,
    remoteRows: List<Row>,
    keyOf: (Row) -> String,
    updatedAtOf: (Row) -> Long
): List<Row> {
    val merged = LinkedHashMap<String, Row>()
    localRows.forEach { merged[keyOf(it)] = it }
    remoteRows.forEach { remote ->
        val local = merged[keyOf(remote)]
        if (local == null || updatedAtOf(remote) >= updatedAtOf(local)) {
            merged[keyOf(remote)] = remote
        }
    }
    return merged.values.toList()
}

data class ApiConfigMergeResult(
    val mergedEntry: ApiConfigSyncEntry?,
    val remoteEntryToApply: ApiConfigSyncEntry?
)

fun mergeApiConfig(
    provider: ExternalAiProvider,
    localConfig: ExternalAiProviderConfig?,
    localTombstone: SelfHostDeletedApiConfigEntity?,
    remoteEntry: ApiConfigSyncEntry?
): ApiConfigMergeResult {
    val localIsDeleted = localConfig == null ||
        (localTombstone != null && localTombstone.deletedAt >= localConfig.updatedAt)
    val localUpdatedAt = maxOf(localConfig?.updatedAt ?: 0L, localTombstone?.deletedAt ?: 0L)

    return when {
        remoteEntry != null && remoteEntry.updatedAt > localUpdatedAt ->
            ApiConfigMergeResult(mergedEntry = remoteEntry, remoteEntryToApply = remoteEntry)
        !localIsDeleted -> ApiConfigMergeResult(
            mergedEntry = ApiConfigSyncEntry(
                provider = provider.name,
                apiKey = localConfig.apiKey,
                model = localConfig.model,
                baseUrl = localConfig.baseUrl,
                updatedAt = localConfig.updatedAt
            ),
            remoteEntryToApply = null
        )
        localTombstone != null -> ApiConfigMergeResult(
            mergedEntry = ApiConfigSyncEntry(
                provider = provider.name,
                apiKey = "",
                model = "",
                baseUrl = null,
                updatedAt = localTombstone.deletedAt,
                isDeleted = true
            ),
            remoteEntryToApply = null
        )
        else -> ApiConfigMergeResult(mergedEntry = null, remoteEntryToApply = null)
    }
}
