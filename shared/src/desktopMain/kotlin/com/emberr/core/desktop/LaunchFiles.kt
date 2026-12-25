// Reads which files Emberr was asked to open when it was started.
package com.emberr.core.desktop

import java.net.URI
import java.nio.file.Path

private const val FILE_ADDRESS_START = "file:"
private const val OPTION_START = "-"

/** Finds the files among the arguments the app was started with. */
fun filesToOpenFrom(arguments: Array<String>): List<Path> = arguments.mapNotNull { argument -> fileFrom(argument) }

/** Turns a path or a "file:" address into a complete path, or returns null when it isn't one. */
private fun fileFrom(argument: String): Path? {
    if (argument.isBlank() || argument.startsWith(OPTION_START)) return null
    val file = try {
        if (argument.startsWith(FILE_ADDRESS_START)) Path.of(URI.create(argument)) else Path.of(argument)
    } catch (_: IllegalArgumentException) {
        return null
    }
    return if (file.fileName == null) null else file.toAbsolutePath()
}
