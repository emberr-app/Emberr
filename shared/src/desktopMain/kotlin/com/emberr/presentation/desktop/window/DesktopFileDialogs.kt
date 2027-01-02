// Lets the user pick a file for a note, and opens files in other programs.
package com.emberr.presentation.desktop.window

import com.emberr.presentation.settings.data.importer.showOnlyImages
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.desktop_error
import emberr.shared.generated.resources.desktop_file_not_found_message
import emberr.shared.generated.resources.desktop_file_not_found_title
import emberr.shared.generated.resources.desktop_open_file_failed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import javax.swing.JOptionPane
import javax.swing.SwingUtilities

/** Asks for an image and passes its path on, unless the dialog is cancelled. */
fun pickImage(window: Frame, dialogTitle: String, onPathSelected: (String) -> Unit) {
    val dialog = FileDialog(window, dialogTitle, FileDialog.LOAD)
    dialog.showOnlyImages()
    passOnPickedFile(dialog, onPathSelected)
}

/** Asks for any file and passes its path on, unless the dialog is cancelled. */
fun pickDocument(window: Frame, dialogTitle: String, onPathSelected: (String) -> Unit) {
    passOnPickedFile(FileDialog(window, dialogTitle, FileDialog.LOAD), onPathSelected)
}

/** Shows the dialog, waits for the answer and passes the path on. */
private fun passOnPickedFile(dialog: FileDialog, onPathSelected: (String) -> Unit) {
    dialog.isVisible = true
    val pickedFile = dialog.files.firstOrNull()
    if (pickedFile != null) onPathSelected(pickedFile.absolutePath)
}

/** Opens a media file by name, or any file by path, in its usual program and tells the user when that fails. */
fun openFileOrTellWhy(path: String, mediaDirectory: File, window: Frame, messageScope: CoroutineScope) {
    try {
        val file = openedFileFor(path, mediaDirectory)
        if (file.exists()) {
            Desktop.getDesktop().open(file)
            return
        }
        // Tells that the file is missing.
        messageScope.launch {
            showMessage(
                window = window,
                message = getString(Res.string.desktop_file_not_found_message),
                title = getString(Res.string.desktop_file_not_found_title),
                messageType = JOptionPane.WARNING_MESSAGE
            )
        }
    } catch (cause: Exception) {
        cause.printStackTrace()
        // Tells why the file could not be opened.
        messageScope.launch {
            showMessage(
                window = window,
                message = getString(Res.string.desktop_open_file_failed, cause.message.toString()),
                title = getString(Res.string.desktop_error),
                messageType = JOptionPane.ERROR_MESSAGE
            )
        }
    }
}

/** The file at this path, or the one with this name in the media folder. */
private fun openedFileFor(path: String, mediaDirectory: File): File {
    val cleanPath = path.removePrefix("file://")
    val isFullPath = cleanPath.contains("/") || cleanPath.contains("\\")
    return if (isFullPath) File(cleanPath) else File(mediaDirectory, cleanPath)
}

/** Shows a system message box over the window once the current event is handled. */
fun showMessage(window: Frame, message: String, title: String, messageType: Int) {
    SwingUtilities.invokeLater {
        JOptionPane.showMessageDialog(window, message, title, messageType)
    }
}
