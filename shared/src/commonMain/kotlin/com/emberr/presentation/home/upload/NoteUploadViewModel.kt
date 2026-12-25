// The view model behind the new note menu's Upload row: reads the picked files, imports them with the files they link to, and reports the result.
package com.emberr.presentation.home.upload

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emberr.domain.importer.ImportFileReader
import com.emberr.domain.importer.ImportProgress
import com.emberr.domain.importer.MarkdownNotesImporter
import com.emberr.domain.importer.PickedImportFiles
import com.emberr.domain.importer.linked.FilesToImport
import com.emberr.domain.importer.linked.LinkedFilesAnswer
import com.emberr.domain.importer.linked.LinkedFilesGatherer
import com.emberr.domain.importer.linked.LinkedFilesQuestion
import com.emberr.domain.space.ActiveSpaceStore
import com.emberr.domain.util.system.showNativeToast
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.home_upload_could_not_read
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.jetbrains.compose.resources.getString

/** Uploads picked files one batch at a time through the importer that Settings also uses. */
class NoteUploadViewModel(
    private val activeSpaceStore: ActiveSpaceStore,
    private val importFileReader: ImportFileReader,
    private val linkedFilesGatherer: LinkedFilesGatherer,
    private val markdownNotesImporter: MarkdownNotesImporter
) : ViewModel() {

    private val oneUploadAtATime = Mutex()

    private val openQuestion = MutableStateFlow<OpenQuestion?>(null)
    val question: StateFlow<LinkedFilesQuestion?> = openQuestion
        .map { shownQuestion -> shownQuestion?.question }
        .stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = null)

    /** Continues the waiting upload with the answer, or with only the picked files for null. */
    fun answerQuestion(answer: LinkedFilesAnswer?) {
        openQuestion.value?.answer?.complete(answer)
    }

    /** Saves the picked files as notes in the open space's folder, then hands over the note's id when exactly one of them was added. */
    fun uploadFiles(pickedPaths: List<String>, folderId: String?, onSingleNoteUploaded: (noteId: String) -> Unit) {
        val spaceId = activeSpaceStore.currentActiveSpaceId()
        // Waits for its turn, imports the files, then shows the result
        viewModelScope.launch {
            oneUploadAtATime.withLock { importPickedFiles(pickedPaths, spaceId, folderId, onSingleNoteUploaded) }
        }
    }

    /** Runs the steps of one upload: read the files, gather the files they link to, import them all and show the result. */
    private suspend fun importPickedFiles(
        pickedPaths: List<String>,
        spaceId: String,
        folderId: String?,
        onSingleNoteUploaded: (noteId: String) -> Unit
    ) {
        val pickedFiles = readPickedFiles(pickedPaths)?.withoutZipContents() ?: return
        val filesToImport = gatherFilesToImport(pickedPaths, pickedFiles)
        val finishedImport = runImport(pickedFiles, filesToImport, spaceId, folderId) ?: return

        val message = uploadResultMessage(finishedImport.result, pickedFiles.skippedNames + filesToImport.missingNames)
        if (message != null) showNativeToast(message, staysLonger = true)
        val pickedNoteIds = filesToImport.pickedFiles.mapNotNull { file -> finishedImport.noteIdsByPath[file.relativePath] }
        val singleNoteId = pickedNoteIds.singleOrNull()
        if (singleNoteId != null) onSingleNoteUploaded(singleNoteId)
    }

    /** Opens the picked files, or shows a message and returns null when that fails. */
    private suspend fun readPickedFiles(pickedPaths: List<String>): PickedImportFiles? =
        try {
            importFileReader.readPickedFiles(pickedPaths)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            error.printStackTrace()
            showNativeToast(getString(Res.string.home_upload_could_not_read))
            null
        }

    /** Adds the linked files and waits for any import started from Settings, closing the picked files if that is cut short. */
    private suspend fun gatherFilesToImport(pickedPaths: List<String>, pickedFiles: PickedImportFiles): FilesToImport =
        try {
            val filesToImport = linkedFilesGatherer.gather(pickedPaths, pickedFiles.files) { question -> ask(question) }
            waitForImportToEnd()
            filesToImport
        } catch (error: Throwable) {
            pickedFiles.close()
            throw error
        }

    /** Imports the files into the folder and returns the outcome, or null when the import was stopped. */
    private suspend fun runImport(
        pickedFiles: PickedImportFiles,
        filesToImport: FilesToImport,
        spaceId: String,
        folderId: String?
    ): ImportProgress.Finished? {
        markdownNotesImporter.startImport(
            pickedFiles = pickedFiles.withFilesInOneFolder(filesToImport.pickedFiles + filesToImport.linkedFiles),
            spaceId = spaceId,
            targetFolderId = folderId
        )
        val endedImport = waitForImportToEnd()
        markdownNotesImporter.clearFinishedImport()
        return endedImport as? ImportProgress.Finished
    }

    /** Waits until no import is running and returns how the last one ended. */
    private suspend fun waitForImportToEnd(): ImportProgress =
        markdownNotesImporter.progress.first { progress -> !progress.isRunning }

    /** Shows the question and waits for its answer, or null when the person skips it. */
    private suspend fun ask(question: LinkedFilesQuestion): LinkedFilesAnswer? {
        val shownQuestion = OpenQuestion(question)
        openQuestion.value = shownQuestion
        return try {
            shownQuestion.answer.await()
        } finally {
            openQuestion.value = null
        }
    }

    /** A question on screen, together with the answer the upload is waiting for. */
    private class OpenQuestion(val question: LinkedFilesQuestion) {
        val answer = CompletableDeferred<LinkedFilesAnswer?>()
    }
}
