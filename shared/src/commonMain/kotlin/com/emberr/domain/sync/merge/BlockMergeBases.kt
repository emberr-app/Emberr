// Saves and reads the merge base of each block: the last copy this device and the other sync side both had.
package com.emberr.domain.sync.merge

import com.emberr.data.local.room.dao.BlockMergeBaseDao
import com.emberr.data.local.room.entity.BlockMergeBaseEntity
import com.emberr.data.local.room.entity.NoteBlockEntity
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.NoteBlockSerializer
import com.emberr.domain.model.TableBlock
import com.emberr.domain.model.mergeableTextOrNull
import kotlinx.serialization.json.Json

private val baseBlockJson = Json { ignoreUnknownKeys = true }

private const val MAX_BLOCK_IDS_PER_DELETE = 500

/** The note's saved bases, keyed by block id. */
suspend fun BlockMergeBaseDao.basesByBlockId(noteId: String): Map<String, BlockMergeBaseEntity> =
    getBasesOfNote(noteId).associateBy { it.blockId }

/** Saves blocks both sides hold as bases, keeps any base that is newer, and removes the bases of deleted blocks. */
suspend fun BlockMergeBaseDao.rememberBlocksBothSidesHave(noteId: String, blocks: List<NoteBlockEntity>) {
    val (deletedBlocks, liveBlocks) = blocks.filter { it.noteId == noteId }.partition { it.isDeleted }
    val savedBasesByBlockId = basesByBlockId(noteId)
    val blocksToSave = liveBlocks.filter { block ->
        shouldReplaceBase(savedBasesByBlockId[block.blockId], block) && holdsMergeableContent(block.blockDataJson)
    }
    if (blocksToSave.isNotEmpty()) {
        upsertBases(blocksToSave.map { BlockMergeBaseEntity(noteId, it.blockId, it.blockDataJson, it.updatedAt) })
    }
    deletedBlocks.map { it.blockId }
        .filter { it in savedBasesByBlockId }
        .chunked(MAX_BLOCK_IDS_PER_DELETE)
        .forEach { blockIds -> deleteBasesOfBlocks(noteId, blockIds) }
}

/** After a merge, saves the other side's copy of each block as its base, except for blocks the merge left deleted. */
suspend fun BlockMergeBaseDao.rememberOtherSideBlocks(
    noteId: String,
    otherSideBlocks: List<NoteBlockEntity>,
    mergedBlocks: List<NoteBlockEntity>
) {
    val deletedBlocks = mergedBlocks.filter { it.isDeleted }
    val deletedBlockIds = deletedBlocks.map { it.blockId }.toSet()
    val liveOtherSideBlocks = otherSideBlocks.filter { !it.isDeleted && it.blockId !in deletedBlockIds }
    rememberBlocksBothSidesHave(noteId, liveOtherSideBlocks + deletedBlocks)
}

/** The note's saved bases as readable blocks, keyed by block id, without the ones that can't be read. */
suspend fun BlockMergeBaseDao.decodedBasesByBlockId(noteId: String): Map<String, NoteBlock> =
    getBasesOfNote(noteId)
        .mapNotNull { base ->
            try {
                base.blockId to baseBlockJson.decodeFromString(NoteBlockSerializer, base.blockDataJson)
            } catch (_: Exception) {
                null
            }
        }
        .toMap()

/** Same as [rememberBlocksBothSidesHave], for blocks that are already decoded. */
suspend fun BlockMergeBaseDao.rememberDecodedBlocksBothSidesHave(noteId: String, blocks: List<NoteBlock>) {
    rememberBlocksBothSidesHave(noteId, blocks.map { it.toBlockEntity(noteId) })
}

/** Same as [rememberOtherSideBlocks], for blocks that are already decoded. */
suspend fun BlockMergeBaseDao.rememberDecodedOtherSideBlocks(
    noteId: String,
    otherSideBlocks: List<NoteBlock>,
    mergedBlocks: List<NoteBlock>
) {
    rememberOtherSideBlocks(
        noteId = noteId,
        otherSideBlocks = otherSideBlocks.map { it.toBlockEntity(noteId) },
        mergedBlocks = mergedBlocks.map { it.toBlockEntity(noteId) }
    )
}

/** Picks the newer base of each block from the ones saved here and the ones the other device sent. */
fun newerBasesByBlockId(savedBases: Map<String, NoteBlock>, sentBases: List<NoteBlock>): Map<String, NoteBlock> {
    val newerSentBases = sentBases.filter { sentBase ->
        val savedBase = savedBases[sentBase.id]
        savedBase == null || sentBase.updatedAt > savedBase.updatedAt
    }
    return savedBases + newerSentBases.associateBy { it.id }
}

/** Says whether a block differs from the saved base and is not older than it. */
private fun shouldReplaceBase(savedBase: BlockMergeBaseEntity?, block: NoteBlockEntity): Boolean {
    if (savedBase == null) return true
    return block.updatedAt >= savedBase.updatedAt && block.blockDataJson != savedBase.blockDataJson
}

/** Wraps a block as a table row; its place is left empty because bases don't keep one. */
private fun NoteBlock.toBlockEntity(noteId: String) = NoteBlockEntity(
    blockId = id,
    noteId = noteId,
    position = "",
    movedAt = 0,
    blockDataJson = baseBlockJson.encodeToString(NoteBlockSerializer, this),
    updatedAt = updatedAt,
    isDeleted = isDeleted
)

/** Says whether a block can be merged word by word or cell by cell, so it needs a base. */
private fun holdsMergeableContent(blockDataJson: String): Boolean =
    try {
        val block = baseBlockJson.decodeFromString(NoteBlockSerializer, blockDataJson)
        block.mergeableTextOrNull() != null || block is TableBlock
    } catch (_: Exception) {
        false
    }
