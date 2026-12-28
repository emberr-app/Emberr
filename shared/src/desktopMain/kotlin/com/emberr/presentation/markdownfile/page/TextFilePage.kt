// The page of a tab that edits one real file and saves it as you type.
package com.emberr.presentation.markdownfile.page

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.domain.textfile.TextFileOpenError
import com.emberr.domain.textfile.TextFileProblem
import com.emberr.domain.textfile.TextFileState
import com.emberr.presentation.home.note.noteContentMaxWidthFor
import com.emberr.presentation.markdownfile.MarkdownPreviewEditor
import com.emberr.presentation.markdownfile.export.rememberFileExporter
import com.emberr.presentation.shared.components.layout.EmberrVerticalScrollbar
import com.emberr.presentation.textfile.TextFileChangedDialog
import com.emberr.presentation.textfile.TextFileNotSavedDialog
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.textfile_cannot_read
import emberr.shared.generated.resources.textfile_not_text
import emberr.shared.generated.resources.textfile_read_only
import emberr.shared.generated.resources.textfile_save_failed
import emberr.shared.generated.resources.textfile_too_large
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import java.io.File

private val gapAboveAndBelowScrollbar = 8.dp
private val statusLineSidePadding = 16.dp
private val statusLineVerticalPadding = 8.dp

/** Shows a file's text, or why it can't be shown, and asks what to do when it was changed elsewhere or couldn't be saved. */
@Composable
fun TextFilePage(
    openFile: OpenTextFile,
    onNavigateBack: () -> Unit,
    onOpenFile: (File) -> Unit,
    onCloseWithoutSaving: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val session = openFile.session
    val state by session.state.collectAsState()
    val problem by session.problem.collectAsState()
    val isWindowFocused = LocalWindowInfo.current.isWindowFocused

    // Reads the file when its tab comes to the screen, and looks for changes made by other apps when you come back to the window.
    LaunchedEffect(openFile, isWindowFocused) {
        if (isWindowFocused || state == TextFileState.Opening) openFile.readLatest()
    }
    // Closes the search when the tab leaves the screen, so coming back keeps your place instead of going to a match.
    DisposableEffect(openFile) {
        onDispose { openFile.search.close() }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        when (val currentState = state) {
            TextFileState.Opening -> Unit
            is TextFileState.CannotOpen -> CannotOpenMessage(currentState.error, session.fileName)
            is TextFileState.Open -> {
                OpenTextFileEditor(openFile, currentState, onNavigateBack, onOpenFile, Modifier.weight(1f).fillMaxWidth())
                if (problem == TextFileProblem.SAVE_FAILED) {
                    StatusLine(stringResource(Res.string.textfile_save_failed))
                } else if (currentState.isReadOnly) {
                    StatusLine(stringResource(Res.string.textfile_read_only))
                }
            }
        }
    }
    if (problem == TextFileProblem.CHANGED_ELSEWHERE) {
        TextFileChangedDialog(
            fileName = session.fileName,
            // Writes the text typed here over the other version.
            onKeepMine = { scope.launch { session.keepMine() } },
            // Shows the other version in place of the text typed here.
            onUseOther = { scope.launch { session.useOtherVersion() } }
        )
    }
    if (openFile.showsNotSavedDialog) {
        TextFileNotSavedDialog(
            fileName = session.fileName,
            // Saves again, and shows the dialog again when that fails too.
            onTryAgain = { scope.launch { openFile.saveBeforeClosing() } },
            onCloseWithoutSaving = onCloseWithoutSaving,
            onDismiss = { openFile.showsNotSavedDialog = false }
        )
    }
}

/** Edits the loaded text and passes every change on to be saved. */
@Composable
private fun OpenTextFileEditor(
    openFile: OpenTextFile,
    state: TextFileState.Open,
    onNavigateBack: () -> Unit,
    onOpenFile: (File) -> Unit,
    modifier: Modifier
) {
    val session = openFile.session
    val fileState = remember(openFile) { openFile.editorStateFor(state) }
    // Swaps in the text when the file is read again.
    LaunchedEffect(state.loadNumber) { fileState.showLoadedText(state.loadedText, state.loadNumber) }
    val settingsManager = koinInject<SettingsManager>()
    val textFileWidth = rememberTextFileWidth(settingsManager)
    val exporter = rememberFileExporter(fileState, openFile.file, session, openFile.scope)
    BoxWithConstraints(modifier) {
        MarkdownPreviewEditor(
            state = fileState,
            openFile = openFile,
            onNavigateBack = onNavigateBack,
            onOpenFile = onOpenFile,
            isReadOnly = state.isReadOnly,
            exporter = exporter,
            textFileWidth = textFileWidth,
            pageMaxWidth = noteContentMaxWidthFor(textFileWidth.shownWidth, maxWidth),
            modifier = Modifier.fillMaxSize()
        )
        EmberrVerticalScrollbar(
            listState = fileState.listState,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .padding(vertical = gapAboveAndBelowScrollbar)
        )
    }
}

/** Explains in the middle of the page why the file can't be opened. */
@Composable
private fun CannotOpenMessage(error: TextFileOpenError, fileName: String) {
    val message = when (error) {
        TextFileOpenError.CANNOT_READ -> stringResource(Res.string.textfile_cannot_read, fileName)
        TextFileOpenError.NOT_TEXT -> stringResource(Res.string.textfile_not_text, fileName)
        TextFileOpenError.TOO_LARGE -> stringResource(Res.string.textfile_too_large, fileName)
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text = message, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
    }
}

/** Shows one short line about the file under the editor. */
@Composable
private fun StatusLine(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.outline,
        modifier = Modifier.padding(horizontal = statusLineSidePadding, vertical = statusLineVerticalPadding)
    )
}
