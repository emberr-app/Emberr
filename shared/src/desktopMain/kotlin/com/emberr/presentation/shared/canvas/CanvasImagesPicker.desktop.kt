// Opens the desktop file dialog for images added to a canvas.
package com.emberr.presentation.shared.canvas

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.emberr.presentation.settings.data.importer.showOnlyImages
import com.emberr.presentation.shared.files.fileDialogAboveActiveWindow
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.desktop_select_image
import org.jetbrains.compose.resources.stringResource

/** Returns a function that opens the file dialog, where several images can be picked. */
@Composable
actual fun rememberCanvasImagesPicker(onImagesPicked: (List<String>) -> Unit): () -> Unit {
    val latestOnImagesPicked by rememberUpdatedState(onImagesPicked)
    val pickerTitle = stringResource(Res.string.desktop_select_image)
    return remember(pickerTitle) {
        {
            val dialog = fileDialogAboveActiveWindow(pickerTitle)
            dialog.isMultipleMode = true
            dialog.showOnlyImages()
            dialog.isVisible = true
            val pickedPaths = dialog.files.map { it.absolutePath }
            if (pickedPaths.isNotEmpty()) latestOnImagesPicked(pickedPaths)
        }
    }
}
