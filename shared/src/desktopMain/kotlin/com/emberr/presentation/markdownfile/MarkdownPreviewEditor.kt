// The page that edits a file, as its Markdown preview or as written, in a list of sections that each hold a part of the text.
package com.emberr.presentation.markdownfile

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.presentation.markdownfile.export.FileExporter
import com.emberr.presentation.markdownfile.files.rememberFileAdder
import com.emberr.presentation.markdownfile.find.ScrollToCurrentMatch
import com.emberr.presentation.markdownfile.find.TextSearchBar
import com.emberr.presentation.markdownfile.find.TextSearchResult
import com.emberr.presentation.markdownfile.find.rememberSectionMatches
import com.emberr.presentation.markdownfile.find.rememberTextSearchResult
import com.emberr.presentation.markdownfile.gutter.PageMouse
import com.emberr.presentation.markdownfile.gutter.rememberPageMouse
import com.emberr.presentation.markdownfile.links.rememberLinkTargets
import com.emberr.presentation.markdownfile.links.rememberLinkOpener
import com.emberr.presentation.markdownfile.optionsmenu.TextFileOptionsButton
import com.emberr.presentation.markdownfile.pictures.FullScreenPicture
import com.emberr.presentation.markdownfile.pictures.LoadPictures
import com.emberr.presentation.markdownfile.pictures.fileDropTarget
import com.emberr.presentation.markdownfile.previewswitch.PreviewSwitchButton
import com.emberr.presentation.markdownfile.sections.MarkdownFileState
import com.emberr.presentation.markdownfile.sections.SectionPreviews
import com.emberr.presentation.markdownfile.sections.SectionSelectionCommands
import com.emberr.presentation.markdownfile.sections.SectionSelectionHost
import com.emberr.presentation.markdownfile.sections.SectionView
import com.emberr.presentation.markdownfile.sections.handleSectionSelectionKey
import com.emberr.presentation.markdownfile.sections.rememberSectionPreviews
import com.emberr.presentation.markdownfile.sections.scrollToLineAt
import com.emberr.presentation.markdownfile.slash.MarkdownSlashMenu
import com.emberr.presentation.markdownfile.slash.SlashCommand
import com.emberr.presentation.markdownfile.slash.rememberMarkdownSlashMenu
import com.emberr.presentation.markdownfile.page.OpenTextFile
import com.emberr.presentation.markdownfile.page.TextFileWidth
import com.emberr.presentation.shared.components.layout.PageHeaderTopPadding
import com.emberr.presentation.shared.components.layout.pageHasBackButton
import com.emberr.presentation.markdownfile.pagebuttons.PageButton
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.chevron_left
import emberr.shared.generated.resources.common_back
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import com.emberr.presentation.shared.components.layout.TopHeaderBarButtonSize
import com.emberr.presentation.shared.editor.selection.CrossBlockSelectionCommands
import com.emberr.presentation.shared.editor.selection.TextSelectionMenu
import com.emberr.presentation.shared.editor.selection.TextSelectionMenuActions
import com.emberr.presentation.shared.editor.selection.selectAcrossBlocksByDragging
import com.emberr.presentation.shared.editor.text.ClearanceAwareBringIntoViewSpec
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.launch
import java.io.File

private val pageButtonsTopMargin = PageHeaderTopPadding
private val pageButtonsSideMargin = 22.dp
private val gapAroundPageButtons = 8.dp
private val pageTopMargin = pageButtonsTopMargin + TopHeaderBarButtonSize + gapAroundPageButtons
private val pageBottomMargin = 32.dp
private val searchBarTopMargin = 16.dp
private val searchBarEndMargin = 24.dp
private val heightCoveredBySearchBar = 68.dp
private val tallestContentScrolledIntoView = 128.dp
private val marginBelowSelectionEnd = 48.dp

/** Edits a file as one continuous text; Markdown can show as its preview, and other files only show as written. */
@Composable
fun MarkdownPreviewEditor(
    state: MarkdownFileState,
    openFile: OpenTextFile,
    onNavigateBack: () -> Unit,
    onOpenFile: (File) -> Unit,
    isReadOnly: Boolean,
    exporter: FileExporter,
    textFileWidth: TextFileWidth,
    pageMaxWidth: Dp,
    modifier: Modifier = Modifier
) {
    val search = openFile.search
    val textFile = openFile.file
    val isMarkdown = openFile.session.isMarkdown
    val pictureFiles = openFile.pictureFiles
    val linkTargets = rememberLinkTargets(state)
    val previews = rememberSectionPreviews(
        showsPreview = state.showsPreview,
        isMarkdownFile = isMarkdown,
        pictureFiles = pictureFiles,
        linkTargets = linkTargets,
        pageWidthPx = state.textWidthPx
    )
    val pageMouse = rememberPageMouse()
    val actions = remember(state, previews, pageMouse, isReadOnly) { MarkdownEditorActions(state, previews, pageMouse, isReadOnly) }
    val fileAdder = rememberFileAdder(textFile, actions, openFile.scope)
    val runSlashCommand: (Int, SlashCommand) -> Unit = { slashIndex, command ->
        actions.runSlashCommand(slashIndex, command)
        fileAdder.openPickerFor(command)
    }
    val searchResult = rememberTextSearchResult(search, state, previews)
    val pastePicture: (() -> Unit)? = remember(fileAdder, actions) {
        if (actions.canAddMarkdown) ({ fileAdder.pastePicture() }) else null
    }

    if (state.showsPreview) LoadPictures(pictureFiles, linkTargets, currentText = remember(state) { { state.value.text } })
    MoveKeyboardToCursor(state)
    ConnectSelectionToSections(state, actions)
    ScrollToCurrentMatch(search, searchResult, state, heightCoveredBySearchBar)
    // Closes the full-screen picture when a search is started, so the search bar isn't behind it.
    LaunchedEffect(search.focusRequestCount) { state.openedPicture = null }

    val hazeState = remember { HazeState() }
    val dropTarget = Modifier.fileDropTarget(isEnabled = actions.canAddMarkdown) { files, positionInWindow ->
        fileAdder.addDroppedFiles(files, droppedAt = filePositionAt(positionInWindow, state) ?: 0)
    }
    Box(modifier.then(dropTarget)) {
        SectionsPage(
            state = state,
            actions = actions,
            previews = previews,
            pageMouse = pageMouse,
            searchResult = searchResult,
            hazeState = hazeState,
            isReadOnly = isReadOnly,
            pageMaxWidth = pageMaxWidth,
            onOpenLink = rememberLinkOpener(textFile.parentFile, onOpenFile, onOpenPlaceInFile = rememberPlaceOpener(state, actions)),
            onPastePicture = pastePicture,
            onSlashCommand = runSlashCommand
        )
        if (pageHasBackButton()) {
            val backLabel = stringResource(Res.string.common_back)
            Box(Modifier.align(Alignment.TopStart).padding(top = pageButtonsTopMargin, start = pageButtonsSideMargin)) {
                PageButton(
                    icon = painterResource(Res.drawable.chevron_left),
                    description = backLabel,
                    tooltip = backLabel,
                    hazeState = hazeState,
                    onClick = onNavigateBack
                )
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
        } else {
            Row(
                modifier = Modifier.align(Alignment.TopEnd).padding(top = pageButtonsTopMargin, end = pageButtonsSideMargin),
                horizontalArrangement = Arrangement.spacedBy(gapAroundPageButtons)
            ) {
                if (isMarkdown) PreviewSwitchButton(state, actions, hazeState)
                TextFileOptionsButton(
                    state = state,
                    search = search,
                    textFile = textFile,
                    isMarkdown = isMarkdown,
                    exporter = exporter,
                    textFileWidth = textFileWidth,
                    hazeState = hazeState
                )
            }
        }
        state.openedPicture?.let { opened ->
            FullScreenPicture(
                openedPicture = opened,
                onClose = { state.openedPicture = null },
                onDelete = if (isReadOnly) null else ({ actions.deletePicture(opened) })
            )
        }
    }
}

/** Shows the sections in a scrolling list, and handles undo and selections that reach over more than one of them. */
@Composable
private fun SectionsPage(
    state: MarkdownFileState,
    actions: MarkdownEditorActions,
    previews: SectionPreviews,
    pageMouse: PageMouse,
    searchResult: TextSearchResult,
    hazeState: HazeState,
    isReadOnly: Boolean,
    pageMaxWidth: Dp,
    onOpenLink: (address: String) -> Unit,
    onPastePicture: (() -> Unit)?,
    onSlashCommand: (slashIndex: Int, command: SlashCommand) -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    val latestActions by rememberUpdatedState(actions)
    val commands = remember(state, actions, clipboardManager, onPastePicture) {
        SectionSelectionCommands(state, actions, clipboardManager, onPastePicture)
    }
    var menuPosition by remember { mutableStateOf<Offset?>(null) }
    Box(
        Modifier
            .fillMaxSize()
            .hazeSource(hazeState)
            .onGloballyPositioned { coordinates -> state.pageCoordinates = coordinates }
            .onPreviewKeyEvent { event ->
                handleUndoShortcut(event) { isUndo -> actions.undoOrRedo(isUndo) } ||
                    handleSectionSelectionKey(event, state.selectionAcrossSections, commands)
            }
            .focusRequester(state.pageFocus)
            .focusTarget()
            .selectAcrossBlocksByDragging(
                selection = state.selectionAcrossSections,
                scrollableState = state.listState,
                topInsetPx = 0f,
                isBlockSelectionActive = { false },
                focusedBlockId = { state.focusedSectionId },
                onPress = {},
                onRightClickInsideSelection = { pressInWindow -> menuPosition = state.pageCoordinates?.windowToLocal(pressInWindow) },
                onDragEndedInsideOneBlock = { sectionId, range -> latestActions.selectInSection(sectionId, range) },
                selectedBlockIds = { emptySet() },
                selectBlocksWithBox = null,
                onSelectingBlocksWithBoxStarted = {},
                isOnBlockButton = { pointInWindow ->
                    val position = filePositionAt(pointInWindow, state, mustBeInsideSection = true)
                    position != null && latestActions.isOnTable(position)
                }
            )
            .pointerInput(state) {
                detectTapGestures { tap -> if (state.isBelowText(tap.y)) latestActions.continueBelowText() }
            }
    ) {
        SectionList(
            state = state,
            actions = actions,
            previews = previews,
            pageMouse = pageMouse,
            searchResult = searchResult,
            isReadOnly = isReadOnly,
            pageMaxWidth = pageMaxWidth,
            onOpenLink = onOpenLink,
            onPastePicture = onPastePicture,
            onSlashCommand = onSlashCommand
        )
        SelectionMenu(menuPosition, state, commands, actions.canAddMarkdown, isReadOnly, onClose = { menuPosition = null })
    }
}

/** Lists the sections, so only the ones on screen are laid out. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SectionList(
    state: MarkdownFileState,
    actions: MarkdownEditorActions,
    previews: SectionPreviews,
    pageMouse: PageMouse,
    searchResult: TextSearchResult,
    isReadOnly: Boolean,
    pageMaxWidth: Dp,
    onOpenLink: (address: String) -> Unit,
    onPastePicture: (() -> Unit)?,
    onSlashCommand: (slashIndex: Int, command: SlashCommand) -> Unit
) {
    val slashMenu = rememberSectionSlashMenu(state, previews, onSlashCommand)
    val sectionWithSlashMenu = state.slashPosition.index?.let { slashIndex -> state.sections.sectionAt(slashIndex).id }
    val density = LocalDensity.current
    val scrollOnlyToHiddenLines = remember(density) {
        ClearanceAwareBringIntoViewSpec(
            topInsetPx = 0f,
            bottomInsetPx = 0f,
            maxHeightShownWholePx = with(density) { tallestContentScrolledIntoView.toPx() }
        )
    }
    CompositionLocalProvider(LocalBringIntoViewSpec provides scrollOnlyToHiddenLines) {
        LazyColumn(
            state = state.listState,
            contentPadding = PaddingValues(top = pageTopMargin, bottom = pageBottomMargin),
            modifier = Modifier.fillMaxSize()
        ) {
            items(state.selectionAcrossSections.blockIdsInOrder, key = { sectionId -> sectionId }) { sectionId ->
                SectionView(
                    sectionId = sectionId,
                    state = state,
                    actions = actions,
                    previews = previews,
                    pageMouse = pageMouse,
                    slashMenu = if (sectionId == sectionWithSlashMenu) slashMenu else null,
                    matches = rememberSectionMatches(searchResult, sectionId),
                    isReadOnly = isReadOnly,
                    pageMaxWidth = pageMaxWidth,
                    onOpenLink = onOpenLink,
                    onPastePicture = onPastePicture
                )
            }
        }
    }
}

/** Builds the "/" menu, which can't add a box while its "/" is inside of one. */
@Composable
private fun rememberSectionSlashMenu(
    state: MarkdownFileState,
    previews: SectionPreviews,
    onSlashCommand: (slashIndex: Int, command: SlashCommand) -> Unit
): MarkdownSlashMenu = rememberMarkdownSlashMenu(
    slashPosition = state.slashPosition,
    currentValue = { state.value },
    isInsideBoxAt = { slashIndex ->
        val section = state.sections.sectionAt(slashIndex)
        val indexInSection = slashIndex - section.start
        previews.previewOf(section).linePairs.any { pair -> indexInSection in pair.opening.end..pair.closing.start }
    },
    onCommand = onSlashCommand
)

/** Shows the right-click menu of a selection that reaches over more than one section. */
@Composable
private fun SelectionMenu(
    position: Offset?,
    state: MarkdownFileState,
    commands: CrossBlockSelectionCommands,
    canFormat: Boolean,
    isReadOnly: Boolean,
    onClose: () -> Unit
) {
    if (position == null || !state.selectionAcrossSections.isActive) return
    TextSelectionMenu(
        positionInParent = position,
        actions = TextSelectionMenuActions(
            copy = { commands.copy() },
            cut = if (isReadOnly) null else ({ commands.cut() }),
            paste = if (isReadOnly) null else ({ commands.paste() }),
            delete = if (isReadOnly) null else ({ commands.replaceWith("") }),
            selectAll = { state.selectionAcrossSections.selectWholeNote() },
            toggleFormat = if (canFormat) ({ menuFormat -> commands.toggleFormat(menuFormat) }) else null,
            canColorBlockBackground = false
        ),
        onClose = {
            onClose()
            state.pageFocus.requestFocus()
        }
    )
}

/** Returns what goes to the heading or footnote of a clicked link and puts the cursor there, and tells whether there is one. */
@Composable
private fun rememberPlaceOpener(state: MarkdownFileState, actions: MarkdownEditorActions): (address: String) -> Boolean {
    val scope = rememberCoroutineScope()
    val latestActions by rememberUpdatedState(actions)
    val distanceFromTop = with(LocalDensity.current) { pageTopMargin.toPx() }
    return remember(state, scope, distanceFromTop) {
        { address ->
            val position = latestActions.linkedPositionOf(address)
            if (position != null) {
                // Scrolls first, so the cursor lands on a line that is already in view.
                scope.launch {
                    state.scrollToLineAt(position, distanceFromTop)
                    latestActions.moveCursorTo(position)
                }
            }
            position != null
        }
    }
}

/** Moves the keyboard to the section with the cursor each time that is asked for, and scrolls there when it is out of sight. */
@Composable
private fun MoveKeyboardToCursor(state: MarkdownFileState) {
    val requestCountAtStart = remember(state) { state.cursorFocusRequestCount }
    // Runs after the changed sections are on screen, because a text field can't take the keyboard before it exists.
    LaunchedEffect(state, state.cursorFocusRequestCount) {
        if (state.cursorFocusRequestCount == requestCountAtStart || state.selectionAcrossSections.isActive) return@LaunchedEffect
        val sectionId = state.sections.sectionAt(state.value.selection.end).id
        if (state.focusedSectionId == sectionId) return@LaunchedEffect
        state.fieldOnScreen(sectionId)?.focusRequester?.requestFocus()
    }
}

/** Lets the shared selection code work on this file's sections while the page is open. */
@Composable
private fun ConnectSelectionToSections(state: MarkdownFileState, actions: MarkdownEditorActions) {
    val scope = rememberCoroutineScope()
    val latestActions by rememberUpdatedState(actions)
    val scrollMarginPx = with(LocalDensity.current) { marginBelowSelectionEnd.toPx() }
    // Connects the page, and disconnects it when it closes.
    DisposableEffect(state, scope, scrollMarginPx) {
        state.selectionAcrossSections.host = SectionSelectionHost(state, { latestActions }, scope, scrollMarginPx)
        onDispose { state.selectionAcrossSections.host = null }
    }
}

/** Runs undo for Ctrl+Z and redo for Ctrl+Shift+Z or Ctrl+Y, and returns whether the key was one of them. */
private fun handleUndoShortcut(event: KeyEvent, undoOrRedo: (isUndo: Boolean) -> Unit): Boolean {
    val isCommandPressed = event.isCtrlPressed || event.isMetaPressed
    if (!isCommandPressed || (event.key != Key.Z && event.key != Key.Y)) return false
    val isUndo = event.key == Key.Z && !event.isShiftPressed
    if (event.type == KeyEventType.KeyDown) undoOrRedo(isUndo)
    return true
}

/** Finds the place in the file nearest to a point in the window, or returns null when no section is there. */
private fun filePositionAt(pointInWindow: Offset, state: MarkdownFileState, mustBeInsideSection: Boolean = false): Int? {
    val position = state.selectionAcrossSections.positionAt(pointInWindow, mustBeInsideSection) ?: return null
    return state.filePositionOf(position)
}
