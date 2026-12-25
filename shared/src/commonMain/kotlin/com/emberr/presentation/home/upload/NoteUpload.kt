// Connects the new note menu's Upload row to the file picker and the upload view model.
package com.emberr.presentation.home.upload

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import org.koin.compose.viewmodel.koinViewModel

/** Returns a function that lets the person pick files and saves them as notes in the given folder, or at the top level for null. */
@Composable
fun rememberNoteUpload(
    onUploadStart: (folderId: String?) -> Unit,
    onSingleNoteUploaded: (noteId: String) -> Unit,
    viewModel: NoteUploadViewModel = koinViewModel()
): (folderId: String?) -> Unit {
    var targetFolderId by rememberSaveable { mutableStateOf<String?>(null) }
    val openFilePicker = rememberNoteFilePicker { pickedPaths ->
        if (pickedPaths.isNotEmpty()) {
            onUploadStart(targetFolderId)
            viewModel.uploadFiles(pickedPaths, targetFolderId, onSingleNoteUploaded)
        }
    }
    return { folderId ->
        targetFolderId = folderId
        openFilePicker()
    }
}
