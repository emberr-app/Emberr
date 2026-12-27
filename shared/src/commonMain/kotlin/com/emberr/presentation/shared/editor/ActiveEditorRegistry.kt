// Keeps track of the open notes and canvases, so other code can save, change or index them.
package com.emberr.presentation.shared.editor

import com.emberr.domain.model.NoteBlock
import com.emberr.presentation.shared.canvas.CanvasViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Lists every open note editor and canvas. */
object ActiveEditorRegistry {

    private val activeEditors = MutableStateFlow<Set<BaseEditorViewModel>>(emptySet())
    private val activeCanvases = MutableStateFlow<Set<CanvasViewModel>>(emptySet())

    /** Adds a note editor that opened. */
    fun register(viewModel: BaseEditorViewModel) {
        activeEditors.update { it + viewModel }
    }

    /** Removes a note editor that closed. */
    fun unregister(viewModel: BaseEditorViewModel) {
        activeEditors.update { it - viewModel }
    }

    /** Adds a canvas that opened. */
    fun registerCanvas(viewModel: CanvasViewModel) {
        activeCanvases.update { it + viewModel }
    }

    /** Removes a canvas that closed. */
    fun unregisterCanvas(viewModel: CanvasViewModel) {
        activeCanvases.update { it - viewModel }
    }

    /** Applies the same change to the blocks of every open note. */
    fun rewriteBlocksInOpenEditors(rewrite: (NoteBlock, Long) -> NoteBlock) {
        activeEditors.value.forEach { editor -> editor.rewriteBlocks(rewrite) }
    }

    /** Makes every open note skip its unsaved changes. */
    fun discardAllPendingWrites() {
        activeEditors.value.forEach { editor -> editor.discardPendingWrites() }
    }

    /** Saves the waiting changes of every open note at once. */
    suspend fun flushAllPending() {
        activeEditors.value.forEach { editor ->
            try {
                editor.flushPendingSave()
            } catch (cause: Exception) {
                cause.printStackTrace()
            }
        }
    }

    /** Saves the waiting changes of every open note and canvas; call it on the main thread, where canvases keep their changes. */
    suspend fun saveOpenNotesAndCanvases() {
        flushAllPending()
        activeCanvases.value.forEach { canvas -> canvas.savePendingChanges() }
    }

    /** Updates the AI search index of every open note and canvas, so the AI doesn't answer from old content. */
    suspend fun forceSyncAndIndexAllForAi() {
        activeEditors.value.forEach { editor ->
            try {
                editor.forceSyncAndIndexForAiNow()
            } catch (cause: Exception) {
                cause.printStackTrace()
            }
        }
        activeCanvases.value.forEach { canvas ->
            try {
                canvas.indexForAiNowIfChanged()
            } catch (cause: Exception) {
                cause.printStackTrace()
            }
        }
    }
}
