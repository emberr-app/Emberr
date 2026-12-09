package com.emberr.domain.sync

import com.emberr.domain.blockposition.BlockPlace
import com.emberr.domain.database.mergeDatabaseBlocks
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.NoteContent
import com.emberr.domain.model.withIndentationLevel
import com.emberr.domain.sync.merge.BlockMerge
import com.emberr.domain.sync.merge.newerUsablePlaceOf
import com.emberr.domain.sync.merge.positionsForBlocksWithoutPosition

data class MergedNoteContent(
    val content: NoteContent,
    val places: Map<String, BlockPlace>
) {
    fun differsFrom(otherContent: NoteContent?, otherPlaces: Map<String, BlockPlace>): Boolean =
        places != otherPlaces || content.blocks.associateBy { it.id } != otherContent?.blocks?.associateBy { it.id }
}

object NoteMergeHelper {

    fun mergeNoteContent(
        localContent: NoteContent?,
        localPlaces: Map<String, BlockPlace>,
        localUpdatedAt: Long,
        remoteContent: NoteContent,
        remotePlaces: Map<String, BlockPlace>,
        remoteUpdatedAt: Long,
        bases: Map<String, NoteBlock> = emptyMap()
    ): MergedNoteContent {
        val localBlocks = localContent?.blocks.orEmpty()

        // Determines base content using last-write-wins (strictly greater timestamp).
        // On exact timestamp ties, local content is preserved.
        val remoteWins = remoteUpdatedAt > localUpdatedAt
        val baseBlocks  = if (remoteWins) remoteContent.blocks else localBlocks
        val otherBlocks = if (remoteWins) localBlocks else remoteContent.blocks
        val baseIds = baseBlocks.mapTo(HashSet()) { it.id }
        val otherById = otherBlocks.associateBy { it.id }
        val mergedBlocks = (rebuildTree(baseBlocks, otherById, bases) + otherBlocks.filter { it.id !in baseIds })
            .distinctBy { it.id }

        val places = mergedPlaces(
            mergedBlocks = mergedBlocks,
            localOrder = localBlocks.map { it.id },
            localPlaces = localPlaces,
            remoteOrder = remoteContent.blocks.map { it.id },
            remotePlaces = remotePlaces,
            localNoteIsNewer = !remoteWins
        )
        val placedBlocks = mergedBlocks
            .map { block -> block.withIndentationLevelOf(places.getValue(block.id)) }
            .sortedWith(compareBy<NoteBlock> { places.getValue(it.id).position }.thenBy { it.id })
        return MergedNoteContent(NoteContent(blocks = placedBlocks), places)
    }

    fun newNoteFromOtherDevice(remoteContent: NoteContent, remotePlaces: Map<String, BlockPlace>): MergedNoteContent =
        mergeNoteContent(
            localContent = null,
            localPlaces = emptyMap(),
            localUpdatedAt = 0L,
            remoteContent = remoteContent,
            remotePlaces = remotePlaces,
            remoteUpdatedAt = 1L
        )

    private fun mergedPlaces(
        mergedBlocks: List<NoteBlock>,
        localOrder: List<String>,
        localPlaces: Map<String, BlockPlace>,
        remoteOrder: List<String>,
        remotePlaces: Map<String, BlockPlace>,
        localNoteIsNewer: Boolean
    ): Map<String, BlockPlace> {
        val knownPlaces = mergedBlocks.mapNotNull { block ->
            val place = newerUsablePlaceOf(localPlaces[block.id], remotePlaces[block.id], localNoteIsNewer)
            place?.let { block.id to it }
        }.toMap()
        val knownPositions = knownPlaces.mapValues { (_, place) -> place.position }
        val positionsInRemoteOrder = positionsForBlocksWithoutPosition(remoteOrder, knownPositions)
        val positionsInLocalOrder = positionsForBlocksWithoutPosition(localOrder, knownPositions + positionsInRemoteOrder)
        val newPositions = positionsInRemoteOrder + positionsInLocalOrder
        return mergedBlocks.associate { block ->
            val place = knownPlaces[block.id] ?: BlockPlace(
                position = newPositions.getValue(block.id),
                movedAt = (remotePlaces[block.id] ?: localPlaces[block.id])?.movedAt ?: 0L,
                indentationLevel = block.indentationLevel
            )
            block.id to place
        }
    }

    private fun NoteBlock.withIndentationLevelOf(place: BlockPlace): NoteBlock =
        if (indentationLevel == place.indentationLevel) this else withIndentationLevel(place.indentationLevel)

    /**
     * Rebuilds the block tree, applying pure last-write-wins based on updatedAt timestamps.
     */
    private fun rebuildTree(
        baseBlocks: List<NoteBlock>,
        otherById: Map<String, NoteBlock>,
        bases: Map<String, NoteBlock>
    ): List<NoteBlock> = baseBlocks.map { baseBlock ->
        val other = otherById[baseBlock.id]
        when {
            other == null -> baseBlock
            baseBlock is DatabaseBlock && other is DatabaseBlock -> mergeDatabaseBlocks(baseBlock, other)
            else -> BlockMerge.mergeBlock(bases[baseBlock.id], baseBlock, other)
                ?: if (other.updatedAt > baseBlock.updatedAt) other else baseBlock
        }
    }
}
