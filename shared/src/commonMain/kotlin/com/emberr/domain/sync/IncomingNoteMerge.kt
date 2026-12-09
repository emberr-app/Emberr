package com.emberr.domain.sync

import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.blockposition.BlockPlace
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.NoteContent

data class MergedIncomingNote(
    val metadata: NoteMetadataEntity,
    val content: NoteContent,
    val places: Map<String, BlockPlace>,
    val hasChanges: Boolean
)

object IncomingNoteMerge {

    fun merge(
        localMeta: NoteMetadataEntity,
        localContent: NoteContent?,
        localPlaces: Map<String, BlockPlace>,
        remoteMeta: NoteMetadataEntity,
        remoteContent: NoteContent,
        remotePlaces: Map<String, BlockPlace>,
        remoteUpdatedAt: Long,
        bases: Map<String, NoteBlock> = emptyMap()
    ): MergedIncomingNote {
        val mergedNoteContent = NoteMergeHelper.mergeNoteContent(
            localContent = localContent,
            localPlaces = localPlaces,
            localUpdatedAt = localMeta.updatedAt,
            remoteContent = remoteContent,
            remotePlaces = remotePlaces,
            remoteUpdatedAt = remoteUpdatedAt,
            bases = bases
        )
        val contentChanged = mergedNoteContent.differsFrom(localContent, localPlaces)
        val metadataChanged = localMeta.copy(
            updatedAt = remoteMeta.updatedAt,
            filePath = remoteMeta.filePath,
            selfHostSyncedAt = remoteMeta.selfHostSyncedAt,
            cloudSyncedAt = remoteMeta.cloudSyncedAt,
            kind = remoteMeta.kind
        ) != remoteMeta

        val resolvedUpdatedAt = maxOf(localMeta.updatedAt, remoteUpdatedAt)
        val winningMeta = if (remoteUpdatedAt > localMeta.updatedAt) {
            remoteMeta.copy(
                updatedAt = resolvedUpdatedAt,
                selfHostSyncedAt = localMeta.selfHostSyncedAt,
                cloudSyncedAt = localMeta.cloudSyncedAt,
                kind = localMeta.kind
            ).withNewerDetailsFrom(localMeta)
        } else {
            localMeta.copy(updatedAt = resolvedUpdatedAt).withNewerDetailsFrom(remoteMeta)
        }

        return MergedIncomingNote(
            metadata = winningMeta,
            content = mergedNoteContent.content,
            places = mergedNoteContent.places,
            hasChanges = contentChanged || metadataChanged
        )
    }
}
