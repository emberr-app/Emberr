// Adds picked or dropped files to a text file as links, with a copy of each file beside it.
package com.emberr.presentation.markdownfile.documents

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import com.emberr.domain.util.media.isImageExtension
import com.emberr.domain.util.system.showNativeToast
import com.emberr.presentation.markdownfile.files.fileOrCopyIn
import com.emberr.presentation.markdownfile.files.markdownAddressOf
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.editor_could_not_add_file
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import java.io.File
import java.io.IOException

/** Copies files into the text file's folder and returns a Markdown link to each; files that can't be copied are left out. */
suspend fun documentLinksBeside(textFile: File, documents: List<File>): List<String> = withContext(Dispatchers.IO) {
    documents.mapNotNull { document ->
        try {
            val folder = textFile.canonicalFile.parentFile
            val documentFile = fileOrCopyIn(folder, document)
            documentLinkOf(documentFile.name, documentFile.relativeTo(folder).invariantSeparatorsPath)
        } catch (_: IOException) {
            null
        }
    }
}

/** Returns the files that are added as links, which leaves out folders and pictures. */
fun documentsAmong(files: List<File>): List<File> =
    files.filter { file -> file.isFile && !isImageExtension(file.extension) }

/** Writes a link that shows the file's name; square brackets become round ones, because they would end the link's text. */
fun documentLinkOf(fileName: String, path: String): String {
    val shownName = fileName.replace('[', '(').replace(']', ')')
    return "[$shownName](${markdownAddressOf(path)})"
}

/** Returns what saves files beside the text file and hands on their links and where they were dropped, until the window closes. */
@Composable
fun rememberDocumentAdder(
    textFile: File,
    onAdded: (links: List<String>, droppedAt: Int?) -> Unit
): (documents: List<File>, droppedAt: Int?) -> Unit {
    val scope = rememberCoroutineScope()
    val latestOnAdded by rememberUpdatedState(onAdded)
    val latestFailureMessage by rememberUpdatedState(stringResource(Res.string.editor_could_not_add_file))
    return remember(textFile, scope) {
        { documents, droppedAt ->
            // Copies the files without holding up typing.
            scope.launch {
                val links = documentLinksBeside(textFile, documents)
                if (links.isNotEmpty()) latestOnAdded(links, droppedAt)
                if (links.size < documents.size) showNativeToast(latestFailureMessage)
            }
        }
    }
}
