// Adds the desktop entry that lets Linux open .md and .txt files with the Emberr AppImage.
package com.emberr.domain.textfile.defaultapp

import java.io.File
import java.io.IOException

private const val BUNDLED_ENTRY_NAME = "emberr.desktop"
private const val BUNDLED_ICON_NAME = "emberr.png"
private const val SAVED_ICON_NAME = "emberr-appimage.png"
private const val EXEC_START = "Exec="
private const val ICON_START = "Icon="
private const val HIDDEN_FROM_MENU_LINE = "NoDisplay=true"
private val charactersEscapedInsideQuotes = Regex("[\"`$\\\\]")

/** Saves an entry for the running AppImage in the user's data folder, copied from the one inside the AppImage. */
class AppImageDesktopEntry(
    private val appImageFile: File,
    private val mountDirectory: File,
    dataHome: File
) {
    val entryDirectory = File(dataHome, "applications")
    private val entryFile = File(entryDirectory, ENTRY_NAME)
    private val iconFile = File(dataHome, "icons/$SAVED_ICON_NAME")

    /** Writes the entry and its icon, hidden when the app menu already has an icon for this AppImage. */
    fun save(): Boolean = try {
        entryDirectory.mkdirs()
        File(mountDirectory, BUNDLED_ICON_NAME).copyTo(iconFile, overwrite = true)
        val entryText = appImageDesktopEntryText(
            bundledEntryText = File(mountDirectory, BUNDLED_ENTRY_NAME).readText(),
            appImagePath = appImageFile.path,
            iconPath = iconFile.path,
            isHiddenFromMenu = hasAnotherMenuIcon()
        )
        entryFile.writeText(entryText)
        true
    } catch (_: IOException) {
        false
    }

    /** Tells whether the entry with this file name starts the AppImage that is running. */
    fun startsThisAppImage(entryName: String): Boolean {
        val quotedPath = quotedForExec(appImageFile.path)
        return readEntryLines(File(entryDirectory, entryName)).any { line ->
            line.startsWith(EXEC_START) && (appImageFile.path in line || quotedPath in line)
        }
    }

    /** Looks for a visible entry that the user or another tool made for this AppImage. */
    private fun hasAnotherMenuIcon(): Boolean =
        entryDirectory.listFiles().orEmpty().any { file ->
            file.extension == "desktop" &&
                file.name != ENTRY_NAME &&
                startsThisAppImage(file.name) &&
                HIDDEN_FROM_MENU_LINE !in readEntryLines(file)
        }

    /** Returns no lines when the entry is missing or can't be read. */
    private fun readEntryLines(file: File): List<String> = try {
        file.readLines()
    } catch (_: IOException) {
        emptyList()
    }

    /** Holds the file name the system knows the entry by. */
    companion object {
        const val ENTRY_NAME = "emberr-appimage.desktop"
    }
}

/** Points the entry from inside the AppImage to the AppImage file and the saved icon. */
internal fun appImageDesktopEntryText(
    bundledEntryText: String,
    appImagePath: String,
    iconPath: String,
    isHiddenFromMenu: Boolean
): String {
    val lines = bundledEntryText.trimEnd().lines().map { line ->
        when {
            line.startsWith(EXEC_START) -> "$EXEC_START${quotedForExec(appImagePath)} %F"
            line.startsWith(ICON_START) -> ICON_START + iconPath.replace("\\", "\\\\")
            else -> line
        }
    }
    val menuLines = if (isHiddenFromMenu) listOf(HIDDEN_FROM_MENU_LINE) else emptyList()
    return (lines + menuLines).joinToString(separator = "\n", postfix = "\n")
}

/** Quotes a path the way the desktop entry format asks: escaped for the quotes, then once more for the file. */
private fun quotedForExec(path: String): String {
    val escapedForQuotes = charactersEscapedInsideQuotes.replace(path) { match -> "\\" + match.value }
    val escapedForFile = escapedForQuotes.replace("\\", "\\\\")
    return "\"" + escapedForFile.replace("%", "%%") + "\""
}
