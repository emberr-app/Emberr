// Adds pictures and documents to a text file, whether they are pasted, picked from the "/" menu or dropped.
package com.emberr.presentation.markdownfile.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.emberr.presentation.markdownfile.MarkdownEditorActions
import com.emberr.presentation.markdownfile.documents.documentsAmong
import com.emberr.presentation.markdownfile.documents.rememberDocumentAdder
import com.emberr.presentation.markdownfile.documents.rememberFilePicker
import com.emberr.presentation.markdownfile.pictures.PictureAdder
import com.emberr.presentation.markdownfile.pictures.rememberPictureAdder
import com.emberr.presentation.markdownfile.slash.SlashCommand
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.desktop_select_document
import emberr.shared.generated.resources.desktop_select_image
import kotlinx.coroutines.CoroutineScope
import org.jetbrains.compose.resources.stringResource
import java.io.File

/** Sends added files to the right place: pictures are shown on the page, and other files become links. */
class FileAdder(
    private val pictureAdder: PictureAdder,
    private val addDocuments: (documents: List<File>, droppedAt: Int?) -> Unit,
    private val openPicturePicker: () -> Unit,
    private val openDocumentPicker: () -> Unit
) {
    /** Adds the picture on the clipboard at the cursor. */
    fun pastePicture() = pictureAdder.pasteFromClipboard()

    /** Adds dropped files at the place in the text they were dropped on. */
    fun addDroppedFiles(files: List<File>, droppedAt: Int) {
        pictureAdder.addFiles(files, droppedAt)
        addDocuments(documentsAmong(files), droppedAt)
    }

    /** Opens the file picker for the "/" menu's picture and document commands, and does nothing for the others. */
    fun openPickerFor(command: SlashCommand) {
        when (command) {
            SlashCommand.PickPictures -> openPicturePicker()
            SlashCommand.PickDocuments -> openDocumentPicker()
            else -> Unit
        }
    }
}

/** Remembers what adds files to a text file, with their pickers; the scope must outlive the page, so copying goes on when another tab is shown. */
@Composable
fun rememberFileAdder(textFile: File, actions: MarkdownEditorActions, scope: CoroutineScope): FileAdder {
    val pictureAdder = rememberPictureAdder(textFile, scope) { addresses, droppedAt -> actions.addPictures(addresses, droppedAt) }
    val addDocuments = rememberDocumentAdder(textFile, scope) { links, droppedAt -> actions.addDocumentLinks(links, droppedAt) }
    val openPicturePicker = rememberFilePicker(stringResource(Res.string.desktop_select_image), showsOnlyImages = true) { files ->
        pictureAdder.addFiles(files, droppedAt = null)
    }
    val openDocumentPicker = rememberFilePicker(stringResource(Res.string.desktop_select_document), showsOnlyImages = false) { files ->
        addDocuments(files, null)
    }
    return remember(pictureAdder, addDocuments, openPicturePicker, openDocumentPicker) {
        FileAdder(pictureAdder, addDocuments, openPicturePicker, openDocumentPicker)
    }
}
