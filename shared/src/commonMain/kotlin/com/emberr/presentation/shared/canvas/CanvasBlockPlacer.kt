package com.emberr.presentation.shared.canvas

import com.emberr.domain.canvas.CanvasContent
import com.emberr.domain.canvas.CanvasRepository
import com.emberr.domain.canvas.CanvasViewPositionStore
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.NoteContent
import com.emberr.domain.repository.NoteRepository
import com.emberr.domain.util.media.MediaStorageHelper
import com.emberr.domain.util.media.readImagePixelSize
import com.emberr.domain.util.sync.SyncCoordinator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class CanvasBlockPlacer(
    private val canvasRepository: CanvasRepository,
    private val noteRepository: NoteRepository,
    private val viewPositionStore: CanvasViewPositionStore,
    private val mediaStorageHelper: MediaStorageHelper
) {

    /** Turns shared note blocks into new canvas cards, saves them to the canvas and returns how many were added. */
    suspend fun placeSharedBlocks(canvasNoteId: String, blocks: List<NoteBlock>): Int = withContext(Dispatchers.IO) {
        val existingContent = canvasRepository.loadCanvasIncludingDeleted(canvasNoteId)
        val newNodes = nodesFor(canvasNoteId, blocks, existingContent)
        canvasRepository.saveChanges(canvasNoteId, CanvasContent(nodes = newNodes))
        newNodes.size
    }

    /** Moves any regular note blocks still stored in a canvas note onto the canvas as cards, then removes them from the note. */
    suspend fun moveLeftoverBlocksOntoCanvas(canvasNoteId: String) = withContext(Dispatchers.IO) {
        try {
            val leftoverBlocks = noteRepository.getNoteContent(canvasNoteId)?.blocks.orEmpty().filter { !it.isDeleted }
            if (leftoverBlocks.isEmpty()) return@withContext
            val existingContent = canvasRepository.loadCanvasIncludingDeleted(canvasNoteId)
            val existingNodeIds = existingContent.nodes.mapTo(HashSet()) { it.nodeId }
            val (alreadyMovedBlocks, blocksToMove) = leftoverBlocks.partition { it.id in existingNodeIds }
            val newNodes = nodesFor(canvasNoteId, blocksToMove, existingContent)
            canvasRepository.saveChanges(canvasNoteId, CanvasContent(nodes = newNodes))
            val movedBlockIds = alreadyMovedBlocks.mapTo(HashSet()) { it.id } + newNodes.map { it.nodeId }
            if (movedBlockIds.isEmpty()) return@withContext
            SyncCoordinator.mutex.withLock {
                val metadata = noteRepository.getNoteById(canvasNoteId) ?: return@withLock
                val content = noteRepository.getNoteContent(canvasNoteId) ?: return@withLock
                noteRepository.saveNote(metadata, NoteContent(blocks = content.blocks.filter { it.id !in movedBlockIds }))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /** Builds canvas cards for the given blocks, placed near the saved view or beside the existing content. */
    private fun nodesFor(canvasNoteId: String, blocks: List<NoteBlock>, existingContent: CanvasContent) =
        canvasNodesFromBlocks(
            blocks = blocks,
            canvasNoteId = canvasNoteId,
            savedViewPosition = viewPositionStore.load(canvasNoteId),
            existingContent = existingContent,
            now = System.currentTimeMillis()
        ) { fileName -> readImagePixelSize(mediaStorageHelper.getAbsoluteMediaPath(fileName)) }
}
