package com.emberr.domain.sync.merge

import com.emberr.domain.blockposition.BlockPlace
import com.emberr.domain.blockposition.isUsablePosition
import com.emberr.domain.blockposition.positionBetween

fun newerPlaceOf(local: BlockPlace, remote: BlockPlace, localNoteIsNewer: Boolean): BlockPlace =
    when {
        remote.movedAt > local.movedAt -> remote
        local.movedAt > remote.movedAt -> local
        localNoteIsNewer -> local
        else -> remote
    }

fun newerUsablePlaceOf(local: BlockPlace?, remote: BlockPlace?, localNoteIsNewer: Boolean): BlockPlace? {
    val usableLocal = local?.takeIf { isUsablePosition(it.position) }
    val usableRemote = remote?.takeIf { isUsablePosition(it.position) }
    return when {
        usableLocal == null -> usableRemote
        usableRemote == null -> usableLocal
        else -> newerPlaceOf(usableLocal, usableRemote, localNoteIsNewer)
    }
}

fun positionsForBlocksWithoutPosition(
    blockIdsInOrder: List<String>,
    knownPositions: Map<String, String>,
): Map<String, String> {
    val usablePositions = knownPositions.filterValues(::isUsablePosition).toMutableMap()
    val newPositions = mutableMapOf<String, String>()
    var previousPosition: String? = null
    for (blockId in blockIdsInOrder) {
        val knownPosition = usablePositions[blockId]
        if (knownPosition != null) {
            previousPosition = knownPosition
            continue
        }
        val nextPosition = firstPositionAfter(previousPosition, usablePositions.values)
        val newPosition = positionBetween(previousPosition, nextPosition)
        usablePositions[blockId] = newPosition
        newPositions[blockId] = newPosition
        previousPosition = newPosition
    }
    return newPositions
}

private fun firstPositionAfter(position: String?, positions: Collection<String>): String? =
    positions.filter { position == null || it > position }.minOrNull()
