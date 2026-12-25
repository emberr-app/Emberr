// Lets the user make Emberr the default app for .md files on Windows.
package com.emberr.domain.textfile.defaultapp

import com.emberr.domain.textfile.DefaultMarkdownApp
import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.Win32Exception
import com.sun.jna.platform.win32.WinReg
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.io.IOException
import java.net.URI

private const val EMBERR_DEFAULT_APPS_PAGE = "ms-settings:defaultapps?registeredAppUser=$WINDOWS_APP_NAME"
private const val CHOSEN_MARKDOWN_APP_KEY =
    "Software\\Microsoft\\Windows\\CurrentVersion\\Explorer\\FileExts\\.md\\UserChoice"
private const val CHOSEN_FILE_TYPE_VALUE = "ProgId"

/** Opens the Windows page for default apps, because Windows only lets the user change them. */
class WindowsDefaultMarkdownApp : DefaultMarkdownApp {

    override val isPickedInSystemSettings = true

    /** Reads the app the user chose for .md files from the registry. */
    override suspend fun isEmberr(): Boolean = withContext(Dispatchers.IO) {
        try {
            Advapi32Util.registryValueExists(WinReg.HKEY_CURRENT_USER, CHOSEN_MARKDOWN_APP_KEY, CHOSEN_FILE_TYPE_VALUE) &&
                Advapi32Util.registryGetStringValue(
                    WinReg.HKEY_CURRENT_USER,
                    CHOSEN_MARKDOWN_APP_KEY,
                    CHOSEN_FILE_TYPE_VALUE
                ) == WINDOWS_FILE_TYPE_NAME
        } catch (_: Win32Exception) {
            false
        }
    }

    /** Opens Emberr's page in the Windows settings, or the general default apps page on older versions. */
    override suspend fun chooseEmberr(): Boolean = withContext(Dispatchers.IO) {
        try {
            Desktop.getDesktop().browse(URI(EMBERR_DEFAULT_APPS_PAGE))
            true
        } catch (_: IOException) {
            false
        } catch (_: UnsupportedOperationException) {
            false
        }
    }
}
