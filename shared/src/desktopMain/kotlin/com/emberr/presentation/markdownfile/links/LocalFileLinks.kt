// Opens links in a text file: web pages in the browser, and other text files on this computer in Emberr.
package com.emberr.presentation.markdownfile.links

import androidx.compose.runtime.Composable
import com.emberr.domain.importer.markdown.internalPathOf
import com.emberr.domain.importer.markdown.isExternalDestination
import com.emberr.domain.importer.markdown.webAddressOf
import com.emberr.domain.util.system.showNativeToast
import com.emberr.presentation.shared.editor.links.rememberWebLinkActions
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.editor_could_not_open_link
import org.jetbrains.compose.resources.stringResource
import java.io.File

private const val FILE_ADDRESS_START = "file://"
internal const val MARKDOWN_FILE_ENDING = ".md"
private val textFileEndings = listOf(MARKDOWN_FILE_ENDING, ".txt")
private val networkPathStart = Regex("""^[\\/][\\/?]""")

/** Finds the file an address leads to; websites and network folders give null, so opening a file never contacts another computer. */
fun localFileFor(address: String, folder: File): File? {
    val isFileAddress = address.startsWith(FILE_ADDRESS_START, ignoreCase = true)
    if (!isFileAddress && isExternalDestination(address)) return null
    val path = internalPathOf(if (isFileAddress) address.substring(FILE_ADDRESS_START.length) else address)
    if (path.isEmpty() || networkPathStart.containsMatchIn(path)) return null
    val file = File(path)
    if (file.isAbsolute) return file
    return if (isFileAddress) null else File(folder, path)
}

/** Returns what a link opens: a web address or the address of a text file, or null for anything else. */
fun openableAddressOf(destination: String): String? {
    val webAddress = webAddressOf(destination)
    if (webAddress != null) return webAddress
    val isExternal = isExternalDestination(destination) && !destination.startsWith(FILE_ADDRESS_START, ignoreCase = true)
    if (isExternal || !isTextFileName(internalPathOf(destination))) return null
    return destination
}

/** Returns the text file an Obsidian link like [[Plan#Goals|my plan]] opens, or null for an embed or a link within the same file. */
fun wikiLinkAddressOf(wikiLink: String): String? {
    if (wikiLink.startsWith("!")) return null
    val target = wikiLink.removeSurrounding("[[", "]]").substringBefore('|').substringBefore('#').trim()
    if (target.isEmpty()) return null
    return if (isTextFileName(target)) target else target + MARKDOWN_FILE_ENDING
}

/** Returns what opens a clicked link; a file that isn't there only gives a message. */
@Composable
fun rememberLinkOpener(folder: File, onOpenFile: (File) -> Unit): (address: String) -> Unit {
    val webLinkActions = rememberWebLinkActions()
    val couldNotOpenMessage = stringResource(Res.string.editor_could_not_open_link)
    return { address ->
        val file = localFileFor(address, folder)
        when {
            webAddressOf(address) != null -> webLinkActions.openLink(address)
            file != null && file.isFile -> onOpenFile(file)
            else -> showNativeToast(couldNotOpenMessage)
        }
    }
}

/** Whether a path ends like the files Emberr opens as text. */
private fun isTextFileName(path: String): Boolean = textFileEndings.any { ending -> path.endsWith(ending, ignoreCase = true) }
