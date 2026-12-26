// Opens links in a text file: web pages, other text files, documents, and headings and footnotes in the same file.
package com.emberr.presentation.markdownfile.links

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import com.emberr.domain.importer.markdown.internalPathOf
import com.emberr.domain.importer.markdown.isExternalDestination
import com.emberr.domain.importer.markdown.webAddressOf
import com.emberr.domain.textfile.MARKDOWN_FILE_ENDING
import com.emberr.domain.util.system.openFileInItsApp
import com.emberr.domain.util.system.showNativeToast
import com.emberr.presentation.shared.editor.links.rememberWebLinkActions
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.editor_could_not_open_link
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import java.io.File
import java.io.IOException

private const val FILE_ADDRESS_START = "file://"
private val textFileEndings = listOf(MARKDOWN_FILE_ENDING, ".txt")

/** The files a link may open in another app; anything that could run code when it opens is left out. */
private val documentExtensions = setOf(
    "pdf", "epub", "rtf", "doc", "docx", "odt", "xls", "xlsx", "ods", "csv", "tsv", "ppt", "pptx", "odp",
    "png", "jpg", "jpeg", "webp", "gif", "bmp", "heic",
    "mp3", "m4a", "wav", "ogg", "flac", "mp4", "m4v", "mov", "mkv", "webm", "avi",
    "zip", "7z", "tar", "gz"
)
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

/** Returns what a link opens: a web address, the address of a text file or document, or a heading in the same file, or null for anything else. */
fun openableAddressOf(destination: String): String? {
    val webAddress = webAddressOf(destination)
    if (webAddress != null) return webAddress
    if (isHeadingAddress(destination)) return destination
    val isExternal = isExternalDestination(destination) && !destination.startsWith(FILE_ADDRESS_START, ignoreCase = true)
    val path = internalPathOf(destination)
    if (isExternal || (!isTextFileName(path) && !isDocumentName(path))) return null
    return destination
}

/** Returns the file an Obsidian link like [[Plan#Goals|my plan]] opens, the heading for one like [[#Goals]], or null for an embed. */
fun wikiLinkAddressOf(wikiLink: String): String? {
    if (wikiLink.startsWith("!")) return null
    val destination = wikiLink.removeSurrounding("[[", "]]").substringBefore('|').trim()
    if (isHeadingAddress(destination)) return destination
    val target = destination.substringBefore('#').trim()
    if (target.isEmpty()) return null
    return if (isTextFileName(target) || isDocumentName(target)) target else target + MARKDOWN_FILE_ENDING
}

/** Returns what opens a clicked link, or gives a message when that fails; onOpenPlaceInFile returns whether it found the place. */
@Composable
fun rememberLinkOpener(
    folder: File,
    onOpenFile: (File) -> Unit,
    onOpenPlaceInFile: (address: String) -> Boolean
): (address: String) -> Unit {
    val scope = rememberCoroutineScope()
    val webLinkActions = rememberWebLinkActions()
    val couldNotOpenMessage = stringResource(Res.string.editor_could_not_open_link)
    return { address ->
        val file = localFileFor(address, folder)
        val isPlaceInFile = isHeadingAddress(address) || isFootnoteAddress(address)
        when {
            webAddressOf(address) != null -> webLinkActions.openLink(address)
            isPlaceInFile -> if (!onOpenPlaceInFile(address)) showNativeToast(couldNotOpenMessage)
            file == null || !file.isFile -> showNativeToast(couldNotOpenMessage)
            isTextFileName(file.name) -> onOpenFile(file)
            // Starts the other app without holding up the page.
            else -> scope.launch { if (!openDocument(file)) showNativeToast(couldNotOpenMessage) }
        }
    }
}

/** Opens a document in its usual app and returns whether that worked; the real file is checked, because a shortcut can have a harmless name. */
private suspend fun openDocument(file: File): Boolean {
    val realFile = try {
        file.canonicalFile
    } catch (_: IOException) {
        return false
    }
    return isDocumentName(realFile.name) && openFileInItsApp(realFile)
}

/** Whether a path ends like a document that is safe to open from a link. */
private fun isDocumentName(path: String): Boolean = path.substringAfterLast('.', "").lowercase() in documentExtensions

/** Whether a path ends like the files Emberr opens as text. */
private fun isTextFileName(path: String): Boolean = textFileEndings.any { ending -> path.endsWith(ending, ignoreCase = true) }
