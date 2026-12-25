// Makes Emberr the default app for .md files on Linux.
package com.emberr.domain.textfile.defaultapp

import com.emberr.core.desktop.runSystemCommand
import com.emberr.domain.textfile.DefaultMarkdownApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val MARKDOWN_TYPE = "text/markdown"
private const val PLAIN_TEXT_TYPE = "text/plain"
private const val INSTALLED_ENTRY_NAME = "emberr.desktop"

/** Changes the default through xdg-mime; an AppImage first gets a desktop entry, because nothing installs one for it. */
class LinuxDefaultMarkdownApp(private val appImageEntry: AppImageDesktopEntry?) : DefaultMarkdownApp {

    override val isPickedInSystemSettings = false

    /** Asks the system which app opens .md files and checks that it is this copy of Emberr. */
    override suspend fun isEmberr(): Boolean = withContext(Dispatchers.IO) {
        val entryName = defaultEntryNameFor(MARKDOWN_TYPE)
        when {
            entryName.isNullOrEmpty() -> false
            appImageEntry != null -> appImageEntry.startsThisAppImage(entryName)
            else -> entryName == INSTALLED_ENTRY_NAME
        }
    }

    /** Makes Emberr the default for .md files and checks that the system took the change. */
    override suspend fun chooseEmberr(): Boolean = withContext(Dispatchers.IO) {
        if (appImageEntry == null) {
            makeDefault(INSTALLED_ENTRY_NAME, MARKDOWN_TYPE)
        } else {
            if (!addAppImageEntry(appImageEntry)) return@withContext false
            makeDefault(AppImageDesktopEntry.ENTRY_NAME, MARKDOWN_TYPE)
        }
        isEmberr()
    }

    /** Saves the AppImage's entry, and gives .txt files back to their app when the entry took them over. */
    private fun addAppImageEntry(entry: AppImageDesktopEntry): Boolean {
        val plainTextEntryBefore = defaultEntryNameFor(PLAIN_TEXT_TYPE)
        if (!entry.save()) return false
        runSystemCommand("update-desktop-database", entry.entryDirectory.path)

        val wasTakenOver = plainTextEntryBefore != AppImageDesktopEntry.ENTRY_NAME &&
            defaultEntryNameFor(PLAIN_TEXT_TYPE) == AppImageDesktopEntry.ENTRY_NAME
        if (wasTakenOver && !plainTextEntryBefore.isNullOrEmpty()) makeDefault(plainTextEntryBefore, PLAIN_TEXT_TYPE)
        return true
    }

    /** Returns the file name of the desktop entry that opens this type, or nothing when none does. */
    private fun defaultEntryNameFor(fileType: String): String? =
        runSystemCommand("xdg-mime", "query", "default", fileType)

    /** Tells the system to open this type with the given desktop entry. */
    private fun makeDefault(entryName: String, fileType: String) {
        runSystemCommand("xdg-mime", "default", entryName, fileType)
    }
}
