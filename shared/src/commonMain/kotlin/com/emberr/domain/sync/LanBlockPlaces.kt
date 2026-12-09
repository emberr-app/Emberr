package com.emberr.domain.sync

import com.emberr.domain.blockposition.BlockPlace
import com.emberr.domain.blockposition.SavedBlockPosition
import com.emberr.domain.blockposition.positionsForBlocksInOrder
import com.emberr.domain.model.NoteBlock

fun placesOf(blocks: List<NoteBlock>, savedPositions: List<SavedBlockPosition>): Map<String, BlockPlace> {
    val savedPositionsById = savedPositions.associateBy { it.blockId }
    return blocks.mapNotNull { block ->
        val savedPosition = savedPositionsById[block.id] ?: return@mapNotNull null
        block.id to BlockPlace(savedPosition.position, savedPosition.movedAt, block.indentationLevel)
    }.toMap()
}

fun placesInListedOrder(blocks: List<NoteBlock>): Map<String, BlockPlace> {
    val positions = positionsForBlocksInOrder(blocks.map { it.id })
    return blocks.associate { block ->
        block.id to BlockPlace(positions.getValue(block.id), movedAt = 0L, indentationLevel = block.indentationLevel)
    }
}
