// A window that edits one real file and saves it as you type.
package com.emberr.presentation.markdownfile.window

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.domain.textfile.TextFileOpenError
import com.emberr.domain.textfile.TextFileProblem
import com.emberr.domain.textfile.TextFileSession
import com.emberr.domain.textfile.TextFileState
import com.emberr.presentation.desktop.window.DesktopWindowTheme
import com.emberr.presentation.desktop.window.EmberrWindowFrame
import com.emberr.presentation.desktop.window.handleInterfaceScaleShortcut
import com.emberr.presentation.desktop.window.raiseWindowToFront
import com.emberr.presentation.home.note.noteContentMaxWidthFor
import com.emberr.presentation.markdownfile.MarkdownPreviewEditor
import com.emberr.presentation.markdownfile.find.TextSearch
import com.emberr.presentation.markdownfile.find.handleOpenSearchShortcut
import com.emberr.presentation.markdownfile.links.MARKDOWN_FILE_ENDING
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

private const val WINDOW_ICON_PATH = "app_icon.png"
private val gapAboveAndBelowScrollbar = 8.dp
private val statusLineSidePadding = 16.dp
private val statusLineVerticalPadding = 8.dp

/** Shows one open file in its own window, which closes only once everything typed is saved or given up. */
@Composable
fun TextFileWindow(
    openFile: OpenTextFile,
    hasCustomFrame: Boolean,
    autoHidesTitleBar: Boolean,
    onOpenFile: (File) -> Unit,
    onClose: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val session = openFile.session
    val settingsManager = koinInject<SettingsManager>()
    val windowState = rememberTextFileWindowState(settingsManager)
    val search = remember { TextSearch() }
    val textFile = remember(openFile) { openFile.realFile.toFile() }
    val saveAndClose: () -> Unit = {
        // Saves the last edits, then closes the window unless saving failed.
        scope.launch { if (openFile.saveBeforeClosing()) onClose() }
    }

    Window(
        onCloseRequest = saveAndClose,
        title = session.fileName,
        state = windowState,
        undecorated = hasCustomFrame,
        transparent = hasCustomFrame,
        icon = painterResource(WINDOW_ICON_PATH),
        onPreviewKeyEvent = { event ->
            handleOpenSearchShortcut(event, search) || handleInterfaceScaleShortcut(event, settingsManager)
        }
    ) {
        val isWindowFocused = LocalWindowInfo.current.isWindowFocused
        // Reads the file once when the window opens.
        LaunchedEffect(session) { session.open() }
        // Looks for changes made by other apps each time you come back to the window.
        LaunchedEffect(session, isWindowFocused) {
            if (isWindowFocused) session.checkForOutsideChanges()
        }
        // Brings the window forward when it opens and each time its file is opened again.
        LaunchedEffect(openFile.raiseCount) {
            windowState.isMinimized = false
            raiseWindowToFront(window)
        }
        DesktopWindowTheme(window, windowState) {
            EmberrWindowFrame(
                windowState = windowState,
                isEnabled = hasCustomFrame,
                windowTitle = session.fileName,
                autoHideTitleBar = autoHidesTitleBar,
                onCloseRequest = saveAndClose
            ) {
                TextFilePage(session, search, textFile, onOpenFile)
                TextFileToasts(isWindowFocused)
                if (openFile.showsNotSavedDialog) {
                    TextFileNotSavedDialog(
                        fileName = session.fileName,
                        onTryAgain = saveAndClose,
                        onCloseWithoutSaving = onClose,
                        onDismiss = { openFile.showsNotSavedDialog = false }
                    )
                }
            }
        }
    }
}

/** Shows the file's text, or why it can't be shown, and asks which version to keep when another app changed it. */
@Composable
private fun TextFilePage(session: TextFileSession, search: TextSearch, textFile: File, onOpenFile: (File) -> Unit) {
    val scope = rememberCoroutineScope()
    val state by session.state.collectAsState()
    val problem by session.problem.collectAsState()

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        when (val currentState = state) {
            TextFileState.Opening -> Unit
            is TextFileState.CannotOpen -> CannotOpenMessage(currentState.error, session.fileName)
            is TextFileState.Open -> {
                OpenTextFileEditor(session, currentState, search, textFile, onOpenFile, Modifier.weight(1f).fillMaxWidth())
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
}

/** Edits the loaded text and passes every change on to be saved. */
@Composable
private fun OpenTextFileEditor(
    session: TextFileSession,
    state: TextFileState.Open,
    search: TextSearch,
    textFile: File,
    onOpenFile: (File) -> Unit,
    modifier: Modifier
) {
    var value by remember { mutableStateOf(TextFieldValue(state.loadedText)) }
    var shownLoadNumber by remember { mutableIntStateOf(state.loadNumber) }
    // Swaps in the text when the file is read again, keeping the cursor near its place.
    LaunchedEffect(state.loadNumber) {
        if (shownLoadNumber == state.loadNumber) return@LaunchedEffect
        val cursor = value.selection.start.coerceAtMost(state.loadedText.length)
        value = TextFieldValue(state.loadedText, TextRange(cursor))
        shownLoadNumber = state.loadNumber
    }
    val settingsManager = koinInject<SettingsManager>()
    val noteWidth by settingsManager.desktopNoteWidthFlow.collectAsState(initial = settingsManager.getDesktopNoteWidth())
    val scrollState = rememberScrollState()
    BoxWithConstraints(modifier) {
        MarkdownPreviewEditor(
            value = value,
            onValueChange = { newValue ->
                val isTextChanged = newValue.text != value.text
                value = newValue
                if (isTextChanged) session.onTextChange(newValue.text, shownLoadNumber)
            },
            scrollState = scrollState,
            search = search,
            textFile = textFile,
            onOpenFile = onOpenFile,
            isMarkdown = session.fileName.endsWith(MARKDOWN_FILE_ENDING, ignoreCase = true),
            isReadOnly = state.isReadOnly,
            pageMaxWidth = noteContentMaxWidthFor(noteWidth, maxWidth),
            modifier = Modifier.fillMaxSize()
        )
        EmberrVerticalScrollbar(
            scrollState = scrollState,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .padding(vertical = gapAboveAndBelowScrollbar)
        )
    }
}

/** Explains in the middle of the window why the file can't be opened. */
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
