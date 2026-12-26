// Shows a file in the computer's file manager.
package com.emberr.domain.util.system

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Opens the folder of a file with the file selected, or only the folder when that isn't possible, and returns whether it worked. */
suspend fun showInItsFolder(file: File): Boolean {
    val folder = file.absoluteFile.parentFile ?: return false
    val isShown = withContext(Dispatchers.IO) { selectInFileManager(file.absoluteFile) }
    return isShown || openFileInItsApp(folder)
}

/** Asks the file manager to select a file, and returns false on systems without a way to ask. */
private fun selectInFileManager(file: File): Boolean {
    val systemName = System.getProperty("os.name").orEmpty().lowercase()
    return when {
        "linux" in systemName -> runLauncher(linuxSelectCommand(file))
        "windows" in systemName -> {
            // Explorer reports a failure even when it worked, so its answer says nothing.
            runLauncher(listOf("explorer.exe", "/select,", file.path))
            true
        }
        else -> false
    }
}

/** Returns the command that every common Linux file manager answers to; a "'" would end the address too early. */
private fun linuxSelectCommand(file: File): List<String> {
    val address = file.toPath().toUri().toString().replace("'", "%27")
    return listOf(
        "gdbus", "call", "--session",
        "--dest", "org.freedesktop.FileManager1",
        "--object-path", "/org/freedesktop/FileManager1",
        "--method", "org.freedesktop.FileManager1.ShowItems",
        "['$address']", ""
    )
}
