// Saves an exported copy of a text file where the user wants it.
package com.emberr.presentation.markdownfile.export

import com.emberr.domain.textfile.DesktopTextFileStorage
import com.emberr.presentation.markdownfile.files.filledNewFile
import com.emberr.presentation.shared.files.fileDialogAboveActiveWindow
import java.awt.FileDialog
import java.io.File

/** Asks where to save, starting in the text file's folder, and returns the chosen file or null when it was cancelled. */
internal fun chosenCopyOf(textFile: File, extension: String, dialogTitle: String): File? {
    val dialog = fileDialogAboveActiveWindow(dialogTitle)
    dialog.mode = FileDialog.SAVE
    dialog.directory = textFile.absoluteFile.parent
    dialog.file = "${textFile.nameWithoutExtension}.$extension"
    dialog.isVisible = true
    val chosenName = dialog.file ?: return null
    return File(dialog.directory, chosenName)
}

/** Saves the copy and returns its file; a name without the extension gets it, and a number when that file already exists. */
internal fun saveCopy(textFile: File, chosenFile: File, extension: String, bytes: ByteArray): File {
    val hasExtension = chosenFile.extension.equals(extension, ignoreCase = true)
    if (hasExtension && chosenFile.exists()) {
        replaceFile(chosenFile, textFile, bytes)
        return chosenFile
    }
    val folder = chosenFile.absoluteFile.parentFile
    val name = if (hasExtension) chosenFile.nameWithoutExtension else chosenFile.name
    val shownExtension = if (hasExtension) chosenFile.extension else extension
    return filledNewFile(folder, name, shownExtension) { file -> file.writeBytes(bytes) }
}

/** Replaces a file only once the whole copy is written; the open file is left alone, because the editor saves it. */
private fun replaceFile(chosenFile: File, textFile: File, bytes: ByteArray) {
    val isOpenFile = chosenFile.canonicalFile == textFile.canonicalFile
    if (!isOpenFile) DesktopTextFileStorage(chosenFile.toPath()).write(bytes)
}
