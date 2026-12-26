// Copies the text of an open file or saves it as another file: as Markdown, as plain text or as a PDF.
package com.emberr.presentation.markdownfile.export

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import com.emberr.domain.textfile.TextFileSession
import com.emberr.domain.util.system.showNativeToast
import com.emberr.presentation.markdownfile.export.pdf.pdfOf
import com.emberr.presentation.markdownfile.sections.MarkdownFileState
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.note_copied_as_markdown
import emberr.shared.generated.resources.note_copied_to_clipboard
import emberr.shared.generated.resources.textfile_export
import emberr.shared.generated.resources.textfile_save_failed
import emberr.shared.generated.resources.textfile_saved_as
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import java.io.File
import java.io.IOException

/** What a file can be exported as. */
enum class ExportFormat(val extension: String) {
    MARKDOWN("md"),
    PLAIN_TEXT("txt"),
    PDF("pdf")
}

/** Exports the text as it is when it is asked for, also when it isn't saved yet. */
class FileExporter(
    private val state: MarkdownFileState,
    private val textFile: File,
    private val session: TextFileSession,
    private val clipboardManager: ClipboardManager,
    private val scope: CoroutineScope
) {
    /** Puts the whole text on the clipboard, as Markdown or as plain text. */
    fun copy(format: ExportFormat) {
        // Converts the text without holding up the window, then copies it.
        scope.launch {
            clipboardManager.setText(AnnotatedString(textAs(format)))
            val message = if (format == ExportFormat.MARKDOWN) Res.string.note_copied_as_markdown else Res.string.note_copied_to_clipboard
            showNativeToast(getString(message))
        }
    }

    /** Asks where to save the text and saves it there. */
    fun save(format: ExportFormat) {
        // Opens the save window after the click is done, because the open window holds up everything behind it.
        scope.launch(Dispatchers.Main) {
            val chosenFile = chosenCopyOf(textFile, format.extension, getString(Res.string.textfile_export)) ?: return@launch
            val message = try {
                val bytes = bytesAs(format)
                val savedFile = withContext(Dispatchers.IO) { saveCopy(textFile, chosenFile, format.extension, bytes) }
                getString(Res.string.textfile_saved_as, savedFile.name)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: IOException) {
                getString(Res.string.textfile_save_failed)
            } catch (unexpectedError: RuntimeException) {
                unexpectedError.printStackTrace()
                getString(Res.string.textfile_save_failed)
            }
            showNativeToast(message)
        }
    }

    /** Returns the contents of the file to save. */
    private suspend fun bytesAs(format: ExportFormat): ByteArray =
        if (format == ExportFormat.PDF) {
            pdfOf(state.value.text, session.isMarkdown, textFile)
        } else {
            session.bytesOfCopyWith(textAs(format))
        }

    /** Returns the text in a format; only Markdown that becomes plain text is changed. */
    private suspend fun textAs(format: ExportFormat): String {
        val text = state.value.text
        if (format == ExportFormat.MARKDOWN || !session.isMarkdown) return text
        return withContext(Dispatchers.Default) { plainTextOfMarkdown(text) }
    }
}

/** Remembers what exports the open file; an export only stops when the window closes. */
@Composable
fun rememberFileExporter(state: MarkdownFileState, textFile: File, session: TextFileSession): FileExporter {
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    return remember(state, textFile, session, clipboardManager, scope) {
        FileExporter(state, textFile, session, clipboardManager, scope)
    }
}
