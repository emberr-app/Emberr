// Checks that the AppImage's desktop entry starts the right file when its path has unusual characters.
package com.emberr.domain.textfile.defaultapp

import kotlin.test.Test
import kotlin.test.assertEquals

/** Tests the text of the desktop entry. */
class AppImageDesktopEntryTest {

    /** Only the command and the icon change, and special characters in the path are escaped. */
    @Test
    fun pointsTheEntryToTheAppImage() {
        val entry = appImageDesktopEntryText(
            bundledEntryText = "[Desktop Entry]\nExec=Emberr %F\nIcon=emberr\nMimeType=text/markdown;text/plain;\n",
            appImagePath = "/home/me/My Apps/100% \$free/Emberr.AppImage",
            iconPath = "/home/me/icons/emberr-appimage.png",
            isHiddenFromMenu = true
        )

        val expectedEntry = "[Desktop Entry]\n" +
            "Exec=\"/home/me/My Apps/100%% \\\\\$free/Emberr.AppImage\" %F\n" +
            "Icon=/home/me/icons/emberr-appimage.png\n" +
            "MimeType=text/markdown;text/plain;\n" +
            "NoDisplay=true\n"
        assertEquals(expectedEntry, entry)
    }
}
