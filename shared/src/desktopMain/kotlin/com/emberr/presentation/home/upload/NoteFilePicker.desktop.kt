// Opens the desktop file dialog for note and canvas files.
package com.emberr.presentation.home.upload

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.emberr.domain.importer.ImportPaths
import com.emberr.presentation.shared.files.fileDialogAboveActiveWindow
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.import_markdown_picker_title
import org.jetbrains.compose.resources.stringResource

/** Returns a function that opens the file dialog, where several files can be picked. */
@Composable
actual fun rememberNoteFilePicker(onFilesPicked: (List<String>) -> Unit): () -> Unit {
    val latestOnFilesPicked by rememberUpdatedState(onFilesPicked)
    val latestPickerTitle by rememberUpdatedState(stringResource(Res.string.import_markdown_picker_title))
    return remember {
        {
            val dialog = fileDialogAboveActiveWindow(latestPickerTitle)
            dialog.isMultipleMode = true
            dialog.setFilenameFilter { _, name -> ImportPaths.isSupportedNoteFile(name) }
            dialog.isVisible = true
            latestOnFilesPicked(dialog.files.map { file -> file.absolutePath })
        }
    }
}
