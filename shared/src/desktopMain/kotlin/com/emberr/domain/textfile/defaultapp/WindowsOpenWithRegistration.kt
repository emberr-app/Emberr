// Adds Emberr to the "Open with" list of .md and .txt files on Windows, without making it the default.
package com.emberr.domain.textfile.defaultapp

import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.Win32Exception
import com.sun.jna.platform.win32.WinReg

internal const val WINDOWS_APP_NAME = "Emberr"
internal const val WINDOWS_FILE_TYPE_NAME = "Emberr.TextFile"

private const val LAUNCHER_PATH_PROPERTY = "jpackage.app-path"
private const val CLASSES_KEY = "Software\\Classes"
private const val CAPABILITIES_KEY = "Software\\Emberr\\Capabilities"
private const val REGISTERED_APPS_KEY = "Software\\RegisteredApplications"
private const val KEY_DEFAULT_VALUE = ""
private const val FILE_TYPES_CHANGED_EVENT = 0x08000000
private const val NO_EXTRA_DETAILS = 0
private val openableExtensions = listOf(".md", ".txt")

/** One text value in the current user's part of the registry. */
private class RegistryValue(val key: String, val name: String, val text: String)

/** The Windows call that makes Explorer read the file types again. */
private interface ShellChangeLibrary : Library {
    /** Tells Explorer what kind of change happened. */
    fun SHChangeNotify(eventId: Int, flags: Int, firstItem: Pointer?, secondItem: Pointer?)
}

/** Finds the installed Emberr.exe, or returns null when the app runs straight from the build. */
internal fun windowsLauncherPathOrNull(): String? = System.getProperty(LAUNCHER_PATH_PROPERTY)

/** Writes the "Open with" entries that are missing or point to another folder. */
fun addEmberrToWindowsOpenWithList() {
    val launcherPath = windowsLauncherPathOrNull() ?: return
    try {
        val outdatedValues = openWithValuesFor(launcherPath).filterNot { value -> isSaved(value) }
        if (outdatedValues.isEmpty()) return
        outdatedValues.forEach { value -> save(value) }
        Native.load("shell32", ShellChangeLibrary::class.java)
            .SHChangeNotify(FILE_TYPES_CHANGED_EVENT, NO_EXTRA_DETAILS, null, null)
    } catch (cause: Win32Exception) {
        System.err.println("Could not add Emberr to the Open with list: ${cause.message}")
    }
}

/** Lists the values that describe Emberr's file type, its extensions and its page in the Windows settings. */
private fun openWithValuesFor(launcherPath: String): List<RegistryValue> = buildList {
    add(RegistryValue("$CLASSES_KEY\\$WINDOWS_FILE_TYPE_NAME\\DefaultIcon", KEY_DEFAULT_VALUE, "\"$launcherPath\",0"))
    add(
        RegistryValue(
            "$CLASSES_KEY\\$WINDOWS_FILE_TYPE_NAME\\shell\\open\\command",
            KEY_DEFAULT_VALUE,
            "\"$launcherPath\" \"%1\""
        )
    )
    add(RegistryValue(CAPABILITIES_KEY, "ApplicationName", WINDOWS_APP_NAME))
    add(RegistryValue(CAPABILITIES_KEY, "ApplicationDescription", WINDOWS_APP_NAME))
    openableExtensions.forEach { extension ->
        add(RegistryValue("$CLASSES_KEY\\$extension\\OpenWithProgids", WINDOWS_FILE_TYPE_NAME, ""))
        add(RegistryValue("$CAPABILITIES_KEY\\FileAssociations", extension, WINDOWS_FILE_TYPE_NAME))
    }
    add(RegistryValue(REGISTERED_APPS_KEY, WINDOWS_APP_NAME, CAPABILITIES_KEY))
}

/** Tells whether the registry already holds this exact value. */
private fun isSaved(value: RegistryValue): Boolean =
    Advapi32Util.registryValueExists(WinReg.HKEY_CURRENT_USER, value.key, value.name) &&
        Advapi32Util.registryGetStringValue(WinReg.HKEY_CURRENT_USER, value.key, value.name) == value.text

/** Saves a value, creating its key first when needed. */
private fun save(value: RegistryValue) {
    Advapi32Util.registryCreateKey(WinReg.HKEY_CURRENT_USER, value.key)
    Advapi32Util.registrySetStringValue(WinReg.HKEY_CURRENT_USER, value.key, value.name, value.text)
}
