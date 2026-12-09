package com.emberr.domain.blockposition

import com.emberr.domain.model.NoteBlock

data class BlockPlace(
    val position: String,
    val movedAt: Long,
    val indentationLevel: Int,
)

private fun findMovedBlockIds(savedOrder: Map<String, String>, newOrder: List<String>): Set<String> {
    val blockIdsThatCanStay = blockIdsWithUsableSavedPosition(savedOrder, newOrder)
    val unmovedBlockIds = largestGroupStillInSavedOrder(blockIdsThatCanStay, savedOrder)
    return newOrder.toSet() - unmovedBlockIds
}

fun withUpdatedPositions(
    savedBlocks: Map<String, BlockPlace>,
    newBlocks: List<NoteBlock>,
    now: Long,
): Map<String, BlockPlace> {
    val savedPositions = savedBlocks
        .filterValues { place -> isUsablePosition(place.position) }
        .mapValues { (_, place) -> place.position }
    val newOrder = newBlocks.map { it.id }
    val movedBlockIds = findMovedBlockIds(savedPositions, newOrder)
    val newPositions = positionsInNewOrder(newOrder, movedBlockIds, savedPositions)
    return newBlocks.zip(newPositions).associate { (block, position) ->
        val unchangedSavedPlace = savedBlocks[block.id]?.takeIf { savedPlace ->
            block.id !in movedBlockIds && savedPlace.indentationLevel == block.indentationLevel
        }
        val movedAt = unchangedSavedPlace?.movedAt ?: maxOf(now, (savedBlocks[block.id]?.movedAt ?: 0L) + 1)
        block.id to BlockPlace(position, movedAt, block.indentationLevel)
    }
}

private fun blockIdsWithUsableSavedPosition(savedOrder: Map<String, String>, newOrder: List<String>): List<String> =
    newOrder.filterIndexed { index, blockId ->
        val savedPosition = savedOrder[blockId]
        val previousSavedPosition = newOrder.getOrNull(index - 1)?.let { savedOrder[it] }
        savedPosition != null && savedPosition != previousSavedPosition
    }

private fun largestGroupStillInSavedOrder(blockIds: List<String>, savedOrder: Map<String, String>): Set<String> {
    val positions = blockIds.map { savedOrder.getValue(it) }
    val lastIndexOfBestGroupByLength = mutableListOf<Int>()
    val previousIndexInGroup = IntArray(positions.size) { -1 }
    positions.forEachIndexed { index, position ->
        val searchResult = lastIndexOfBestGroupByLength.binarySearch { lastIndex ->
            positions[lastIndex].compareTo(position)
        }
        val earlierBlocksInGroup = if (searchResult >= 0) searchResult else -searchResult - 1
        if (earlierBlocksInGroup > 0) {
            previousIndexInGroup[index] = lastIndexOfBestGroupByLength[earlierBlocksInGroup - 1]
        }
        if (earlierBlocksInGroup == lastIndexOfBestGroupByLength.size) {
            lastIndexOfBestGroupByLength += index
        } else {
            lastIndexOfBestGroupByLength[earlierBlocksInGroup] = index
        }
    }
    val groupBlockIds = mutableSetOf<String>()
    var index = lastIndexOfBestGroupByLength.lastOrNull() ?: -1
    while (index >= 0) {
        groupBlockIds += blockIds[index]
        index = previousIndexInGroup[index]
    }
    return groupBlockIds
}

private fun positionsInNewOrder(
    newOrder: List<String>,
    movedBlockIds: Set<String>,
    savedPositions: Map<String, String>,
): List<String> {
    val positions = mutableListOf<String>()
    var movedBlocksWaiting = 0
    for (blockId in newOrder) {
        if (blockId in movedBlockIds) {
            movedBlocksWaiting++
            continue
        }
        val keptPosition = savedPositions.getValue(blockId)
        positions += positionsBetween(positions.lastOrNull(), keptPosition, movedBlocksWaiting)
        positions += keptPosition
        movedBlocksWaiting = 0
    }
    positions += positionsBetween(positions.lastOrNull(), null, movedBlocksWaiting)
    return positions
}

private fun positionsBetween(before: String?, after: String?, count: Int): List<String> {
    if (count == 0) return emptyList()
    val middle = positionBetween(before, after)
    val countBeforeMiddle = count / 2
    val countAfterMiddle = count - countBeforeMiddle - 1
    return positionsBetween(before, middle, countBeforeMiddle) + middle + positionsBetween(middle, after, countAfterMiddle)
}
