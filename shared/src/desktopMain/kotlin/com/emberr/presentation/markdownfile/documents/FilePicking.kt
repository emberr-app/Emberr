// Opens the system's file picker for the "/" menu of a text file.
package com.emberr.presentation.markdownfile.documents

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import com.emberr.presentation.settings.data.importer.showOnlyImages
import com.emberr.presentation.shared.files.fileDialogAboveActiveWindow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

/** Returns what opens the file picker, where several files can be picked; cancelling it does nothing. */
@Composable
fun rememberFilePicker(title: String, showsOnlyImages: Boolean, onFilesPicked: (List<File>) -> Unit): () -> Unit {
    val scope = rememberCoroutineScope()
    val latestTitle by rememberUpdatedState(title)
    val latestOnFilesPicked by rememberUpdatedState(onFilesPicked)
    return remember(scope, showsOnlyImages) {
        {
            // Opens the picker after the key or click that asked for it is done, because the open picker holds up everything behind it.
            scope.launch(Dispatchers.Main) {
                val files = pickedFiles(latestTitle, showsOnlyImages)
                if (files.isNotEmpty()) latestOnFilesPicked(files)
            }
        }
    }
}

/** Shows the picker and returns the picked files, or none when it was cancelled. */
private fun pickedFiles(title: String, showsOnlyImages: Boolean): List<File> {
    val dialog = fileDialogAboveActiveWindow(title)
    dialog.isMultipleMode = true
    if (showsOnlyImages) dialog.showOnlyImages()
    dialog.isVisible = true
    return dialog.files.toList()
}
