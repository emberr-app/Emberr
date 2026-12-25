// Keeps track of everything an import creates, and removes it again when the import is stopped.
package com.emberr.domain.importer.notes

import com.emberr.domain.repository.NoteRepository
import com.emberr.domain.repository.PropertyRepository
import com.emberr.domain.util.media.MediaStorageHelper
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/** The ids and media file names of everything one import has created so far. */
internal class ItemsCreatedByImport {
    val noteIds = mutableListOf<String>()
    val folderIds = mutableListOf<String>()
    val customPropertyIds = mutableListOf<String>()
    val propertyTagIds = mutableListOf<String>()
    val mediaFileNames = mutableListOf<String>()
    val categoryIds = mutableListOf<String>()
}

/** Deletes what a stopped import created. */
internal class CreatedItemsRemover(
    private val repository: NoteRepository,
    private val propertyRepository: PropertyRepository,
    private val mediaStorageHelper: MediaStorageHelper
) {

    /** Deletes every created item, going on when one of them can't be deleted. */
    suspend fun delete(createdItems: ItemsCreatedByImport) {
        createdItems.noteIds.forEach { noteId ->
            tryDeleting { if (repository.getNoteById(noteId) != null) repository.deleteNote(noteId, filePath = "") }
        }
        createdItems.folderIds.forEach { folderId -> tryDeleting { repository.deleteFolder(folderId) } }
        createdItems.categoryIds.forEach { categoryId -> tryDeleting { repository.deleteCategory(categoryId) } }
        tryDeleting { propertyRepository.deleteCustomPropertiesAndTags(createdItems.customPropertyIds, createdItems.propertyTagIds) }
        createdItems.mediaFileNames.forEach { fileName -> tryDeleting { mediaStorageHelper.deleteMediaFile(fileName) } }
    }

    /** Runs one deletion and ignores its failure. */
    private inline fun tryDeleting(delete: () -> Unit) {
        try {
            delete()
        } catch (_: Exception) {
        }
    }
}

/** Runs the work to its end even when the import is stopped, so what it creates is always recorded. */
internal suspend fun <T> finishEvenIfStopped(work: suspend () -> T): T = withContext(NonCancellable) { work() }
