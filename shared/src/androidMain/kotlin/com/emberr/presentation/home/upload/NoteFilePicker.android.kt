// Opens the Android document picker for note and canvas files.
package com.emberr.presentation.home.upload

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable

private val noteFileMimeTypes = arrayOf("text/*", "application/json", "application/octet-stream")

/** Returns a function that opens the document picker, where several files can be picked. */
@Composable
actual fun rememberNoteFilePicker(onFilesPicked: (List<String>) -> Unit): () -> Unit {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        onFilesPicked(uris.map { uri -> uri.toString() })
    }
    return { launcher.launch(noteFileMimeTypes) }
}
