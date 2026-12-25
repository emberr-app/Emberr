// Finds the AppImage the app is running from.
package com.emberr.domain.update.appimage

import java.io.File

/** Reads what the AppImage runtime tells the app about itself. */
object RunningAppImage {

    /** Returns the AppImage file, or null when the app was started some other way. */
    fun fileOrNull(): File? {
        val appImagePath = System.getenv("APPIMAGE") ?: return null
        val mountDirectory = mountDirectoryOrNull() ?: return null
        val runtimeDirectory = System.getProperty("java.home") ?: return null

        val isRunningFromThisMount = File(runtimeDirectory).canonicalPath
            .startsWith(mountDirectory.canonicalPath + File.separator)

        return File(appImagePath).takeIf { isRunningFromThisMount && it.isFile }
    }

    /** Returns the folder where the files inside the AppImage can be read while it runs. */
    fun mountDirectoryOrNull(): File? = System.getenv("APPDIR")?.let(::File)
}
