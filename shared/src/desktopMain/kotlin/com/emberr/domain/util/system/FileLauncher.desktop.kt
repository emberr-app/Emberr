// Opens a file in the app the computer uses for its type.
package com.emberr.domain.util.system

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.io.File
import java.io.IOException

/** Opens a file in its usual app and returns whether that worked. */
suspend fun openFileInItsApp(file: File): Boolean = withContext(Dispatchers.IO) {
    openWithLinuxLauncher(file) || openWithJava(file)
}

/** Opens a file with the commands Linux has for it, and returns false on other systems or when none works. */
private fun openWithLinuxLauncher(file: File): Boolean {
    val isLinux = System.getProperty("os.name").orEmpty().lowercase().contains("linux")
    if (!isLinux) return false
    return runLauncher(listOf("gio", "open", file.path)) || runLauncher(listOf("xdg-open", file.path))
}

/** Opens a file the way Java does it and returns whether that worked. */
private fun openWithJava(file: File): Boolean = try {
    Desktop.getDesktop().open(file)
    true
} catch (_: IOException) {
    false
} catch (_: UnsupportedOperationException) {
    false
} catch (_: IllegalArgumentException) {
    false
}
