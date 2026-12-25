// Picks how the default app for .md files is changed on this system and kind of install.
package com.emberr.domain.textfile

import com.emberr.domain.textfile.defaultapp.AppImageDesktopEntry
import com.emberr.domain.textfile.defaultapp.LinuxDefaultMarkdownApp
import com.emberr.domain.textfile.defaultapp.WindowsDefaultMarkdownApp
import com.emberr.domain.textfile.defaultapp.windowsLauncherPathOrNull
import com.emberr.domain.update.appimage.RunningAppImage
import com.emberr.domain.update.tarball.TarballInstallation
import com.emberr.domain.update.tarball.linuxDataHome
import com.emberr.domain.util.system.isLinuxDesktop
import com.emberr.domain.util.system.isWindowsDesktop

/** Returns null when Emberr runs without being installed, because the system then has nothing to open files with. */
actual fun defaultMarkdownAppOrNull(): DefaultMarkdownApp? {
    if (isWindowsDesktop) {
        return if (windowsLauncherPathOrNull() == null) null else WindowsDefaultMarkdownApp()
    }
    if (!isLinuxDesktop) return null

    val appImageFile = RunningAppImage.fileOrNull()
    val mountDirectory = RunningAppImage.mountDirectoryOrNull()
    if (appImageFile != null && mountDirectory != null) {
        return LinuxDefaultMarkdownApp(AppImageDesktopEntry(appImageFile, mountDirectory, linuxDataHome()))
    }
    return if (TarballInstallation.forRunningAppOrNull() == null) null else LinuxDefaultMarkdownApp(appImageEntry = null)
}
