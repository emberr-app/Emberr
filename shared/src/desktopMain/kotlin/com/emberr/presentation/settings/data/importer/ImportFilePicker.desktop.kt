// Opens the desktop file dialogs that Settings > Import uses, and limits a dialog to images.
package com.emberr.presentation.settings.data.importer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.emberr.domain.importer.ImportPaths
import com.emberr.presentation.shared.files.fileDialogAboveActiveWindow
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.import_calendar_choose_file
import emberr.shared.generated.resources.import_emberr_picker_title
import emberr.shared.generated.resources.import_markdown_picker_title
import org.jetbrains.compose.resources.stringResource
import java.awt.FileDialog

/** Returns a function that opens the file dialog for notes, canvases and .zip files, where several can be picked. */
@Composable
actual fun rememberImportFilePicker(onFilesPicked: (List<String>) -> Unit): () -> Unit {
    val latestOnFilesPicked by rememberUpdatedState(onFilesPicked)
    val latestPickerTitle by rememberUpdatedState(stringResource(Res.string.import_markdown_picker_title))
    return remember {
        {
            val dialog = fileDialogAboveActiveWindow(latestPickerTitle)
            dialog.isMultipleMode = true
            dialog.setFilenameFilter { _, name -> ImportPaths.isSupportedPickedFile(name) }
            dialog.isVisible = true
            latestOnFilesPicked(dialog.files.map { file -> file.absolutePath })
        }
    }
}

/** Returns a function that opens the file dialog for one Emberr backup. */
@Composable
actual fun rememberBackupFilePicker(onFilePicked: (String) -> Unit): () -> Unit {
    val latestOnFilePicked by rememberUpdatedState(onFilePicked)
    val latestPickerTitle by rememberUpdatedState(stringResource(Res.string.import_emberr_picker_title))
    return remember {
        {
            val dialog = fileDialogAboveActiveWindow(latestPickerTitle)
            dialog.setFilenameFilter { _, name -> name.endsWith(".emberr", ignoreCase = true) || name.endsWith(".zip", ignoreCase = true) }
            dialog.isVisible = true
            dialog.files.firstOrNull()?.let { file -> latestOnFilePicked(file.absolutePath) }
        }
    }
}

/** Returns a function that opens the file dialog for one calendar file. */
@Composable
actual fun rememberCalendarFilePicker(onFilePicked: (String) -> Unit): () -> Unit {
    val latestOnFilePicked by rememberUpdatedState(onFilePicked)
    val latestPickerTitle by rememberUpdatedState(stringResource(Res.string.import_calendar_choose_file))
    return remember {
        {
            val dialog = fileDialogAboveActiveWindow(latestPickerTitle)
            dialog.setFilenameFilter { _, name -> name.endsWith(".ics", ignoreCase = true) || name.endsWith(".zip", ignoreCase = true) }
            dialog.isVisible = true
            dialog.files.firstOrNull()?.let { file -> latestOnFilePicked(file.absolutePath) }
        }
    }
}

private val pickableImageExtensions = listOf("png", "jpg", "jpeg", "webp", "gif")

/** Hides files that aren't images; Windows needs the name pattern, other systems use the filter. */
internal fun FileDialog.showOnlyImages() {
    file = pickableImageExtensions.joinToString(";") { extension -> "*.$extension" }
    setFilenameFilter { _, name -> name.substringAfterLast('.', "").lowercase() in pickableImageExtensions }
}
