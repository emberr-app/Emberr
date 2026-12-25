// The page that edits a file while showing its Markdown preview, with checkboxes, pictures and tables on top.
package com.emberr.presentation.markdownfile

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.presentation.markdownfile.find.ScrollToCurrentMatch
import com.emberr.presentation.markdownfile.find.TextSearch
import com.emberr.presentation.markdownfile.find.TextSearchBar
import com.emberr.presentation.markdownfile.find.rememberTextSearchResult
import com.emberr.presentation.markdownfile.gutter.AddLineButton
import com.emberr.presentation.markdownfile.gutter.CopyCodeButton
import com.emberr.presentation.markdownfile.gutter.PageMouse
import com.emberr.presentation.markdownfile.gutter.followsPageMouse
import com.emberr.presentation.markdownfile.gutter.rememberPageMouse
import com.emberr.presentation.markdownfile.links.rememberLinkOpener
import com.emberr.presentation.markdownfile.pictures.FullScreenPicture
import com.emberr.presentation.markdownfile.pictures.KeepCaptionInView
import com.emberr.presentation.markdownfile.pictures.LoadPictures
import com.emberr.presentation.markdownfile.pictures.PictureFiles
import com.emberr.presentation.markdownfile.pictures.fileDropTarget
import com.emberr.presentation.markdownfile.pictures.rememberPictureAdder
import com.emberr.presentation.markdownfile.preview.EmptyFileHint
import com.emberr.presentation.markdownfile.preview.MarkdownPreviewOverlays
import com.emberr.presentation.markdownfile.preview.ShownRange
import com.emberr.presentation.markdownfile.slash.MarkdownSlashMenuPopup
import com.emberr.presentation.markdownfile.slash.rememberMarkdownSlashMenu
import com.emberr.presentation.shared.editor.centeredWithMaxWidth
import com.emberr.presentation.shared.editor.text.ClearanceAwareBringIntoViewSpec
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import java.io.File

private val pageSideMargin = 48.dp
private val pageTopMargin = 32.dp
private val searchBarTopMargin = 24.dp
private val searchBarEndMargin = 24.dp
private val heightCoveredBySearchBar = 76.dp
private val tallestContentScrolledIntoView = 128.dp

/** Edits a file as one continuous text; Markdown shows only its preview and other text shows as written. */
@Composable
fun MarkdownPreviewEditor(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    scrollState: ScrollState,
    search: TextSearch,
    textFile: File,
    onOpenFile: (File) -> Unit,
    isMarkdown: Boolean,
    isReadOnly: Boolean,
    pageMaxWidth: Dp,
    modifier: Modifier = Modifier
) {
    val folder = textFile.parentFile
    val state = remember { MarkdownEditorState(value) }
    val pictureFiles = remember(folder) { PictureFiles(folder) }
    val text = rememberEditorText(value, isMarkdown, isReadOnly, pictureFiles, state.pageWidthPx)
    val preview = text.preview
    LoadPictures(pictureFiles, addresses = remember(preview) { preview.pictures.map { picture -> picture.address }.distinct() })

    val changes = remember(text, state, onValueChange) { EditorChanges(text, state, onValueChange) }
    val slashMenu = rememberMarkdownSlashMenu(value, preview) { slashIndex, command -> changes.runSlashCommand(slashIndex, command) }
    val pageMouse = rememberPageMouse()
    val actions = MarkdownEditorActions(text, state, changes, slashMenu, pageMouse)
    val pictureAdder = rememberPictureAdder(textFile) { addresses, droppedAt -> actions.addPictures(addresses, droppedAt) }
    val searchResult = rememberTextSearchResult(search, value, preview) { cellText -> text.cellPreviewOf(cellText) }

    KeepCaptionInView(value.selection, preview, rememberCursorEdges(text, state), scrollState, pageTopMargin)
    ScrollToCurrentMatch(search, searchResult, scrollState, state.textLayout, pageTopMargin, heightCoveredBySearchBar)
    // Closes the full-screen picture when a search is started, so the search bar isn't behind it.
    LaunchedEffect(search.focusRequestCount) { state.openedPicture = null }

    val hazeState = remember { HazeState() }
    val dropTarget = Modifier.fileDropTarget(isEnabled = text.canAddMarkdown) { files, positionInWindow ->
        val shownOffset = shownOffsetAt(positionInWindow, state.textFieldCoordinates, state.textLayout.value)
        pictureAdder.addDroppedFiles(files, droppedAt = preview.offsetMapping.transformedToOriginal(shownOffset))
    }
    Box(modifier.then(dropTarget)) {
        ScrollingPage(scrollState, pageMouse, pageMaxWidth, hazeState, onUndoOrRedo = { isUndo -> actions.undoOrRedo(isUndo) }) {
            MarkdownTextField(
                text = text,
                state = state,
                actions = actions,
                slashMenu = slashMenu,
                searchResult = searchResult,
                onOpenLink = rememberLinkOpener(folder, onOpenFile),
                onPastePicture = if (text.canAddMarkdown) ({ pictureAdder.pasteFromClipboard() }) else null,
                modifier = Modifier.fillMaxWidth()
            )
            if (text.canAddMarkdown && value.text.isEmpty()) EmptyFileHint(state.textLayout)
            MarkdownSlashMenuPopup(slashMenu, preview, state.textLayout.value)
            MarkdownPreviewOverlays(
                preview = preview,
                textLayout = state.textLayout,
                visibleRange = rememberVisibleRange(state, scrollState),
                searchResult = searchResult,
                isReadOnly = isReadOnly,
                onOpenPicture = { picture -> state.openedPicture = picture },
                onReplaceSourceText = { range, replacement -> changes.replaceSourceText(range, replacement) }
            )
            CopyCodeButton(pageMouse, preview, state.textLayout)
            if (text.canAddMarkdown) {
                AddLineButton(pageMouse, value.text, preview, state.textLayout) { block -> actions.addLineBelow(block) }
            }
        }
        if (search.isOpen) {
            TextSearchBar(
                search = search,
                result = searchResult,
                hazeState = hazeState,
                onClose = { actions.closeSearch(search, searchResult.currentMatch) },
                modifier = Modifier.align(Alignment.TopEnd).padding(top = searchBarTopMargin, end = searchBarEndMargin)
            )
        }
        state.openedPicture?.let { opened ->
            FullScreenPicture(
                openedPicture = opened,
                onClose = { state.openedPicture = null },
                onDelete = if (isReadOnly) null else ({ actions.deletePicture(opened.picture) })
            )
        }
    }
}

/** Scrolls the page with its margins and handles undo for everything on it, including table cells. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ScrollingPage(
    scrollState: ScrollState,
    pageMouse: PageMouse,
    pageMaxWidth: Dp,
    hazeState: HazeState,
    onUndoOrRedo: (isUndo: Boolean) -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    val density = LocalDensity.current
    val scrollOnlyToHiddenLines = remember(density) {
        ClearanceAwareBringIntoViewSpec(
            topInsetPx = 0f,
            bottomInsetPx = 0f,
            maxHeightShownWholePx = with(density) { tallestContentScrolledIntoView.toPx() }
        )
    }
    CompositionLocalProvider(LocalBringIntoViewSpec provides scrollOnlyToHiddenLines) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(hazeState)
                .onPreviewKeyEvent { event -> handleUndoShortcut(event, onUndoOrRedo) }
                .verticalScroll(scrollState)
                .followsPageMouse(pageMouse, pageTopMargin)
                .centeredWithMaxWidth(pageMaxWidth)
                .padding(horizontal = pageSideMargin, vertical = pageTopMargin),
            content = content
        )
    }
}

/** Remembers which part of the text is on screen, so only what is near it is drawn. */
@Composable
private fun rememberVisibleRange(state: MarkdownEditorState, scrollState: ScrollState): ShownRange {
    val visibleRange by remember(state, scrollState) {
        derivedStateOf { visibleRangeOf(state.textLayout.value, scrollState) }
    }
    return visibleRange
}

/** Runs undo for Ctrl+Z and redo for Ctrl+Shift+Z or Ctrl+Y, and returns whether the key was one of them. */
private fun handleUndoShortcut(event: KeyEvent, undoOrRedo: (isUndo: Boolean) -> Unit): Boolean {
    val isCommandPressed = event.isCtrlPressed || event.isMetaPressed
    if (!isCommandPressed || (event.key != Key.Z && event.key != Key.Y)) return false
    val isUndo = event.key == Key.Z && !event.isShiftPressed
    if (event.type == KeyEventType.KeyDown) undoOrRedo(isUndo)
    return true
}

/** Finds the text at a place in the window, or the start of the text before it is laid out. */
private fun shownOffsetAt(positionInWindow: Offset, textField: LayoutCoordinates?, textLayout: TextLayoutResult?): Int {
    if (textField == null || textLayout == null || !textField.isAttached) return 0
    return textLayout.getOffsetForPosition(textField.windowToLocal(positionInWindow))
}

/** Finds which part of the text is scrolled into view. */
private fun visibleRangeOf(textLayout: TextLayoutResult?, scrollState: ScrollState): ShownRange {
    if (textLayout == null) return ShownRange(0, 0)
    val top = scrollState.value.toFloat()
    val firstLine = textLayout.getLineForVerticalPosition(top)
    val lastLine = textLayout.getLineForVerticalPosition(top + scrollState.viewportSize)
    return ShownRange(textLayout.getLineStart(firstLine), textLayout.getLineEnd(lastLine))
}
