// Opens web links in the browser the user already has.
package com.emberr.domain.util.network

import com.emberr.domain.util.system.runLauncher
import com.emberr.domain.util.system.showNativeToast
import java.awt.Desktop
import java.net.URI
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.message_could_not_open_link
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString

/** Lists the commands that can open a link on this system, best one first. */
private fun launchersFor(url: String): List<List<String>> {
    val operatingSystem = System.getProperty("os.name").orEmpty().lowercase()
    return when {
        operatingSystem.contains("win") -> listOf(
            listOf("rundll32", "url.dll,FileProtocolHandler", url)
        )
        operatingSystem.contains("mac") -> listOf(
            listOf("open", url)
        )
        else -> listOf(
            listOf("gio", "open", url),
            listOf("xdg-open", url),
            listOf("x-www-browser", url)
        )
    }
}

/** Tries each command, then Java's own way, and shows a message when none works. */
private fun openWithFirstWorkingLauncher(url: String) {
    if (launchersFor(url).any { runLauncher(it) }) return

    try {
        Desktop.getDesktop().browse(URI(url))
    } catch (_: Exception) {
        showNativeToast(runBlocking { getString(Res.string.message_could_not_open_link) })
    }
}

/** Opens a web link on a background thread, and returns false for anything that isn't a web address. */
actual fun openLinkInRunningBrowser(url: String): Boolean {
    if (!url.startsWith("http://") && !url.startsWith("https://")) return false

    Thread { openWithFirstWorkingLauncher(url) }
        .apply {
            isDaemon = true
            name = "emberr-link-launcher"
        }
        .start()

    return true
}
