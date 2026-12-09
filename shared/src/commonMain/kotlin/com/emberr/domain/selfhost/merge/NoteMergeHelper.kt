package com.emberr.domain.selfhost.merge

import com.emberr.data.local.room.entity.BlockMergeBaseEntity
import com.emberr.data.local.room.entity.NoteBlockEntity
import com.emberr.domain.blockposition.BlockPlace
import com.emberr.domain.blockposition.byPositionThenBlockId
import com.emberr.domain.blockposition.positionBetween
import com.emberr.domain.database.DatabaseRowCleanup
import com.emberr.domain.database.mergeDatabaseBlocks
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.NoteBlockSerializer
import com.emberr.domain.model.TextBlock
import com.emberr.domain.model.markDeleted
import com.emberr.domain.model.withIndentationLevel
import com.emberr.domain.selfhost.sync.SelfHostSyncLog
import com.emberr.domain.selfhost.translation.BlockTombstone
import com.emberr.domain.sync.merge.BlockMerge
import com.emberr.domain.sync.merge.newerUsablePlaceOf
import com.emberr.domain.sync.merge.positionsForBlocksWithoutPosition
import kotlinx.serialization.json.Json
import kotlin.collections.forEach

object NoteMergeHelper {

    private val blockJson = Json { ignoreUnknownKeys = true }
    private val databaseBlockJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun mergeBlocks(
        noteId: String,
        localBlocks: List<NoteBlockEntity>,
        remoteUpserts: List<NoteBlockEntity>,
        remoteDeletions: List<BlockTombstone>,
        remoteIsNewer: Boolean,
        bases: Map<String, BlockMergeBaseEntity> = emptyMap()
    ): List<NoteBlockEntity> {
        val safeLocalBlocks = localBlocks.filterOwnedBy(noteId, "local")
        val safeRemoteUpserts = remoteUpserts.filterOwnedBy(noteId, "remote")

        val merged = LinkedHashMap<String, NoteBlockEntity>()
        safeLocalBlocks.forEach { merged[it.blockId] = it }

        safeRemoteUpserts.forEach { remoteBlock ->
            val localBlock = merged[remoteBlock.blockId]
            val decodedLocalBlock = localBlock?.let { decodeAnyBlockOrNull(it.blockDataJson) }
            val decodedRemoteBlock = localBlock?.let { decodeAnyBlockOrNull(remoteBlock.blockDataJson) }
            val mergedDatabaseBlock = localBlock?.let { mergedDatabaseBlockOrNull(it, remoteBlock) }
            val mergedTextBlock = if (mergedDatabaseBlock == null) {
                localBlock?.let {
                    mergedTextBlockOrNull(bases[remoteBlock.blockId], it, remoteBlock, decodedLocalBlock, decodedRemoteBlock)
                }
            } else {
                null
            }
            // Strictly greater, not >= - on an exact-millisecond tie (two devices editing the same
            // block within the same debounce/merge window), the remote side otherwise always won
            // regardless of which edit actually landed second, silently discarding a local edit that
            // was just as valid.
            if (mergedDatabaseBlock != null) {
                merged[remoteBlock.blockId] = mergedDatabaseBlock
            } else if (mergedTextBlock != null) {
                merged[remoteBlock.blockId] = mergedTextBlock
            } else if (localBlock == null || remoteBlock.updatedAt > localBlock.updatedAt) {
                merged[remoteBlock.blockId] = remoteBlock
            }
            if (localBlock != null) {
                merged[remoteBlock.blockId] = withNewerPlace(
                    contentBlock = merged.getValue(remoteBlock.blockId),
                    localBlock = localBlock,
                    decodedLocalBlock = decodedLocalBlock,
                    remoteBlock = remoteBlock,
                    decodedRemoteBlock = decodedRemoteBlock,
                    localNoteIsNewer = !remoteIsNewer
                )
            }
        }

        val remoteOrder = safeRemoteUpserts.map { it.blockId }
        positionsForBlocksWithoutPosition(remoteOrder, merged.mapValues { (_, block) -> block.position })
            .forEach { (blockId, position) -> merged[blockId] = merged.getValue(blockId).copy(position = position) }

        remoteDeletions.forEach { tombstone ->
            val localBlock = merged[tombstone.blockId]
            if (localBlock == null || tombstone.deletedAt >= localBlock.updatedAt) {
                merged[tombstone.blockId] = NoteBlockEntity(
                    blockId = tombstone.blockId,
                    noteId = noteId,
                    position = localBlock?.position ?: positionBetween(null, null),
                    movedAt = localBlock?.movedAt ?: 0,
                    blockDataJson = tombstonedBlockJson(tombstone.blockId, localBlock),
                    updatedAt = tombstone.deletedAt,
                    isDeleted = true
                )
            }
        }

        val (deletedBlocks, liveBlocks) = merged.values.partition { it.isDeleted }
        return liveBlocks.sortedWith(byPositionThenBlockId) + deletedBlocks
    }

    private fun withNewerPlace(
        contentBlock: NoteBlockEntity,
        localBlock: NoteBlockEntity,
        decodedLocalBlock: NoteBlock?,
        remoteBlock: NoteBlockEntity,
        decodedRemoteBlock: NoteBlock?,
        localNoteIsNewer: Boolean
    ): NoteBlockEntity {
        val localPlace = placeOf(localBlock, decodedLocalBlock ?: return contentBlock)
        val remotePlace = placeOf(remoteBlock, decodedRemoteBlock ?: return contentBlock)
        val newerPlace = newerUsablePlaceOf(localPlace, remotePlace, localNoteIsNewer) ?: localPlace
        val decodedContentBlock = when {
            contentBlock === localBlock -> decodedLocalBlock
            contentBlock === remoteBlock -> decodedRemoteBlock
            else -> decodeAnyBlockOrNull(contentBlock.blockDataJson)
        }
        return contentBlock.copy(
            position = newerPlace.position,
            movedAt = newerPlace.movedAt,
            blockDataJson = jsonWithIndentationLevel(contentBlock.blockDataJson, decodedContentBlock, newerPlace.indentationLevel)
        )
    }

    private fun placeOf(block: NoteBlockEntity, decodedBlock: NoteBlock): BlockPlace =
        BlockPlace(block.position, block.movedAt, decodedBlock.indentationLevel)

    private fun jsonWithIndentationLevel(blockDataJson: String, block: NoteBlock?, indentationLevel: Int): String {
        if (block == null || block.indentationLevel == indentationLevel) return blockDataJson
        val placedBlock = block.withIndentationLevel(indentationLevel)
        val json = if (placedBlock is DatabaseBlock) databaseBlockJson else blockJson
        return json.encodeToString(NoteBlockSerializer, placedBlock)
    }

    private fun mergedTextBlockOrNull(
        base: BlockMergeBaseEntity?,
        localBlock: NoteBlockEntity,
        remoteBlock: NoteBlockEntity,
        decodedLocalBlock: NoteBlock?,
        decodedRemoteBlock: NoteBlock?
    ): NoteBlockEntity? {
        if (base == null || localBlock.isDeleted || remoteBlock.isDeleted) return null
        if (localBlock.blockDataJson == remoteBlock.blockDataJson) return null
        val mergedBlock = BlockMerge.mergeBlock(
            base = decodeAnyBlockOrNull(base.blockDataJson) ?: return null,
            local = decodedLocalBlock ?: return null,
            remote = decodedRemoteBlock ?: return null
        ) ?: return null
        val newerBlock = if (remoteBlock.updatedAt > localBlock.updatedAt) remoteBlock else localBlock
        return newerBlock.copy(
            blockDataJson = blockJson.encodeToString(NoteBlockSerializer, mergedBlock),
            updatedAt = mergedBlock.updatedAt
        )
    }

    private fun decodeAnyBlockOrNull(blockDataJson: String): NoteBlock? =
        try {
            blockJson.decodeFromString(NoteBlockSerializer, blockDataJson)
        } catch (cause: Exception) {
            SelfHostSyncLog.e("NoteMergeHelper: could not decode a block, keeping it as it is", cause)
            null
        }

    private fun mergedDatabaseBlockOrNull(localBlock: NoteBlockEntity, remoteBlock: NoteBlockEntity): NoteBlockEntity? {
        val localDatabase = decodeDatabaseBlockOrNull(localBlock.blockDataJson) ?: return null
        val remoteDatabase = decodeDatabaseBlockOrNull(remoteBlock.blockDataJson) ?: return null
        val mergedDatabase = mergeDatabaseBlocks(localDatabase, remoteDatabase)
        val newerBlock = if (remoteBlock.updatedAt > localBlock.updatedAt) remoteBlock else localBlock
        return newerBlock.copy(
            blockDataJson = databaseBlockJson.encodeToString(NoteBlock.serializer(), mergedDatabase),
            updatedAt = mergedDatabase.updatedAt,
            isDeleted = mergedDatabase.isDeleted
        )
    }

    private fun decodeDatabaseBlockOrNull(blockDataJson: String): DatabaseBlock? {
        if (DatabaseRowCleanup.DATABASE_BLOCK_JSON_MARKER !in blockDataJson) return null
        return try {
            blockJson.decodeFromString(NoteBlock.serializer(), blockDataJson) as? DatabaseBlock
        } catch (cause: Exception) {
            SelfHostSyncLog.e("NoteMergeHelper: could not decode a database block, keeping the newer copy whole", cause)
            null
        }
    }

    // An empty string is never valid JSON - returning it as a "we don't have real content" placeholder
    // means every future decode of this row (refreshing the UI cache on every subsequent reconcile)
    // fails permanently, forever, for a tombstone that's otherwise perfectly legitimate. Falling back
    // to an empty, already-deleted TextBlock keeps it decodable; downstream code only cares that
    // isDeleted is true, never the tombstone's original content or type.
    private fun tombstonedBlockJson(blockId: String, localBlock: NoteBlockEntity?): String {
        val fallback = {
            blockJson.encodeToString(
                NoteBlock.serializer(),
                TextBlock(id = blockId, text = "", updatedAt = System.currentTimeMillis()).markDeleted()
            )
        }
        if (localBlock == null) return fallback()
        return try {
            val decoded = blockJson.decodeFromString(NoteBlock.serializer(), localBlock.blockDataJson)
            blockJson.encodeToString(NoteBlock.serializer(), decoded.markDeleted())
        } catch (cause: Exception) {
            SelfHostSyncLog.e(
                "NoteMergeHelper: could not decode local block ${localBlock.blockId} to apply tombstone, using an empty deleted placeholder instead",
                cause
            )
            fallback()
        }
    }

    private fun List<NoteBlockEntity>.filterOwnedBy(noteId: String, source: String): List<NoteBlockEntity> {
        return filter { block ->
            val ownedByNote = block.noteId == noteId
            if (!ownedByNote) {
                SelfHostSyncLog.e(
                    "NoteMergeHelper: dropped $source block ${block.blockId} belonging to note " +
                        "${block.noteId} while merging note $noteId"
                )
            }
            ownedByNote
        }
    }
}