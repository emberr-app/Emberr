// Draws one block row in the editor, with its text field or block view and the controls around it.
package com.emberr.presentation.shared.editor

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.data.local.room.entity.CustomPropertyEntity
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.model.BookBlock
import com.emberr.domain.model.BookmarkBlock
import com.emberr.domain.model.BulletedListBlock
import com.emberr.domain.model.CalloutBlock
import com.emberr.domain.model.CalloutBoxBlock
import com.emberr.domain.model.CanvasBlock
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.CodeBlock
import com.emberr.domain.model.ColumnBlock
import com.emberr.domain.model.ColumnsBlock
import com.emberr.domain.model.CredentialsBlock
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DocumentBlock
import com.emberr.domain.model.HeadingBlock
import com.emberr.domain.model.ImageBlock
import com.emberr.domain.model.LinkedNoteBlock
import com.emberr.domain.model.MovieBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.NumberedListBlock
import com.emberr.domain.model.PropertyBlock
import com.emberr.domain.model.QuoteBlock
import com.emberr.domain.model.SolidDividerBlock
import com.emberr.domain.model.TableBlock
import com.emberr.domain.model.TextBlock
import com.emberr.domain.model.ThreeDotDividerBlock
import com.emberr.domain.model.ToggleBlock
import com.emberr.domain.model.UnknownBlock
import com.emberr.domain.model.VoiceBlock
import com.emberr.domain.model.ReadingListBlock
import com.emberr.domain.model.WatchlistBlock
import com.emberr.domain.model.inlineSpansOrEmpty
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.editor.blockViews.callout.accentColor
import com.emberr.presentation.shared.editor.blockViews.callout.displayName
import com.emberr.presentation.shared.editor.blockViews.code.CodeBlockHeader
import com.emberr.presentation.shared.editor.blockViews.code.codeBlockLinesModifier
import com.emberr.presentation.shared.editor.blockViews.code.rememberCodeHighlighting
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseTitleLineHeight
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseVerticalPadding
import com.emberr.presentation.shared.editor.formatting.ColorPickerFormatName
import com.emberr.presentation.shared.editor.formatting.HighlightColorCircles
import com.emberr.presentation.shared.editor.formatting.TextAndBackgroundColorCircles
import com.emberr.presentation.shared.editor.formatting.TextFormatContextMenu
import com.emberr.presentation.shared.editor.links.HoveredLink
import com.emberr.presentation.shared.editor.links.LinkContextMenu
import com.emberr.presentation.shared.editor.links.LinkHoverCard
import com.emberr.presentation.shared.editor.links.hoveredLinkAt
import com.emberr.presentation.shared.editor.links.linkHover
import com.emberr.presentation.shared.editor.links.openLinksOnPress
import com.emberr.presentation.shared.editor.links.rememberLinkHoverState
import com.emberr.presentation.shared.editor.links.rememberWebLinkActions
import com.emberr.presentation.shared.editor.markdown.MarkdownClipboardActions
import com.emberr.presentation.shared.editor.markdown.copyEmberrMarkdown
import com.emberr.presentation.shared.editor.markdown.inlineMarkdownOf
import com.emberr.presentation.shared.editor.move.BlockGutterLine
import com.emberr.presentation.shared.editor.move.LocalBlockGutterLine
import com.emberr.presentation.shared.editor.move.inBlockGutter
import com.emberr.presentation.shared.editor.selection.LocalCrossBlockSelection
import com.emberr.presentation.shared.editor.text.ScrollOnlyWhenHiddenBringIntoViewSpec
import com.emberr.ui.theme.LocalAppIsDark
import com.emberr.ui.theme.LocalAutomaticLinksEnabled
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds
import com.emberr.presentation.shared.editor.selection.BlockSelectionHorizontalPadding
import com.emberr.presentation.shared.editor.selection.BlockSelectionOverlay
import com.emberr.presentation.shared.editor.blockViews.checkbox.CheckboxReminderPickerDialogs
import com.emberr.presentation.shared.editor.blockViews.checkbox.CheckboxReminderRow
import com.emberr.presentation.shared.editor.blockViews.checkbox.ReminderPickerState
import com.emberr.presentation.shared.editor.blockViews.checkbox.SubtaskCountLabel
import com.emberr.presentation.shared.editor.blockViews.checkbox.SubtaskProgress
import com.emberr.presentation.shared.editor.slash.DesktopMenuAnchor
import com.emberr.presentation.shared.editor.slash.DesktopSlashMenuPopups
import com.emberr.presentation.shared.editor.slash.rememberSlashMenuSections
import com.emberr.presentation.shared.editor.text.AcceptImagesFromKeyboard
import com.emberr.presentation.shared.editor.text.BlockBackground
import com.emberr.presentation.shared.editor.text.BlockLeadingMarker
import com.emberr.presentation.shared.editor.text.IsolatedEditorTextField
import com.emberr.presentation.shared.editor.text.RichTextVisualTransformation
import com.emberr.presentation.shared.editor.text.blockBackgroundEndInset
import com.emberr.presentation.shared.editor.text.blockBackgroundStartInset
import com.emberr.presentation.shared.editor.text.blockBackgroundSideRoom
import com.emberr.presentation.shared.editor.text.blockBackgroundTopRoom
import com.emberr.presentation.shared.editor.text.blockBackgroundBottomRoom
import com.emberr.presentation.shared.editor.text.blockContentModifier
import com.emberr.presentation.shared.editor.text.drawBlockBackground
import com.emberr.presentation.shared.editor.text.blockEndPadding
import com.emberr.presentation.shared.editor.text.blockStartPadding
import com.emberr.presentation.shared.editor.text.blockTextStyle
import com.emberr.presentation.shared.editor.text.blockVerticalPadding
import com.emberr.presentation.shared.editor.text.displayedCharacterRect
import emberr.shared.generated.resources.common_untitled
import emberr.shared.generated.resources.editor_code_placeholder
import emberr.shared.generated.resources.editor_fold_callout
import emberr.shared.generated.resources.editor_pinned
import emberr.shared.generated.resources.editor_type_something
import emberr.shared.generated.resources.editor_unfold_callout
import emberr.shared.generated.resources.editor_untitled_task
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.chevron_right
import emberr.shared.generated.resources.thumbtack
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

val DefaultBlockShape = RoundedCornerShape(12.dp)
val DesktopExtraBlockPadding = if (isDesktopPlatform) 16.dp else 0.dp
private val TrailingInfoStartPadding = 8.dp
private val TrailingInfoTopPadding = 4.dp
private val PinIconClearance = 20.dp
private val SubtaskCountEndPadding = 6.dp
private val CalloutFoldChevronInset = 2.dp

/** Shows one block of a note: its marker, text or block view, menus, selection tint and desktop gutter buttons. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteBlockItem(
    block: NoteBlock,
    actions: EditorActions,
    displayedIndentationLevel: Int = block.indentationLevel,
    showsPinIcon: Boolean = block.isPinned,
    focusRequest: FocusRequest?,
    selectedBlockIds: ImmutableSet<String>,
    inSelectionMode: Boolean,
    activeBlockId: String?,
    onFocus: (String) -> Unit,
    modifier: Modifier = Modifier,
    background: BlockBackground? = null,
    showSlashMenu: Boolean = false,
    slashQuery: String = "",
    allLinkableNotes: List<NoteMetadataEntity> = emptyList(),
    mentionedNotesById: Map<String, NoteMetadataEntity> = emptyMap(),
    noteTitlesById: Map<String, String> = emptyMap(),
    customProperties: List<CustomPropertyEntity> = emptyList(),
    onDismissSlashMenu: () -> Unit = {},
    showNoteLinkMenu: Boolean = false,
    onDismissNoteLinkMenu: () -> Unit = {},
    showCanvasLinkMenu: Boolean = false,
    onDismissCanvasLinkMenu: () -> Unit = {},
    showDatabaseLinkMenu: Boolean = false,
    onDismissDatabaseLinkMenu: () -> Unit = {},
    onLinkMenuBack: (() -> Unit)? = null,
    isFirstChildOfToggleOrCallout: Boolean = false,
    emptyNotePlaceholder: String = "",
    selectionRequest: SelectionRequest? = null,
    validNoteIds: Set<String> = emptySet(),
    hoverableNoteIds: Set<String> = emptySet(),
    onRightClick: ((Offset) -> Unit)? = null,
    onShiftClick: ((String) -> Unit)? = null,
    trailingLabel: String? = null,
    subtaskProgress: SubtaskProgress? = null,
    blockButtons: (@Composable (placement: Modifier) -> Unit)? = null,
    blockButtonsContentStart: Dp? = null,
    selectionTintDrawnByCallout: Boolean = false,
) {
    val density = LocalDensity.current
    val focusRequester = remember { FocusRequester() }
    val isActiveBlock = block.id == activeBlockId
    val isSelected = selectedBlockIds.contains(block.id)

    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    var isFocused by remember { mutableStateOf(false) }
    var displayedCursorOffsetFromTap by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()
    val crossBlockSelection = LocalCrossBlockSelection.current

    val text = when (block) {
        is CodeBlock -> block.code
        is QuoteBlock -> block.text
        is TextBlock -> block.text
        is HeadingBlock -> block.text
        is CheckboxBlock -> block.text
        is BulletedListBlock -> block.text
        is NumberedListBlock -> block.text
        is ToggleBlock -> block.text
        is CalloutBlock -> block.text
        is BookmarkBlock, is ImageBlock, is DocumentBlock, is TableBlock, is VoiceBlock -> ""
        else -> ""
    }

    val placeholderText = when {
        block is CheckboxBlock && block.reminderTimestamp != null -> stringResource(Res.string.editor_untitled_task)
        block is CalloutBlock -> block.calloutType.displayName()
        block is CodeBlock -> stringResource(Res.string.editor_code_placeholder)
        isFirstChildOfToggleOrCallout -> stringResource(Res.string.editor_type_something)
        else -> emptyNotePlaceholder
    }

    val reminderPickerState = remember { ReminderPickerState() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val webLinkActions = rememberWebLinkActions()
    val linkHoverState = rememberLinkHoverState()
    val imeInsets = WindowInsets.ime
    val isKeyboardOpen = imeInsets.getBottom(density) > 0

    val afterKeyboardCloses: (action: () -> Unit) -> Unit = { action ->
        if (!isKeyboardOpen) {
            action()
        } else {
            reminderPickerState.isReminderPickerOpening = true
            focusManager.clearFocus()
            keyboardController?.hide()
            // Waits until the keyboard has closed, or a short timeout, before running the action.
            scope.launch {
                withTimeoutOrNull(600.milliseconds) {
                    snapshotFlow { imeInsets.getBottom(density) }.first { it == 0 }
                }
                delay(50L.milliseconds)
                action()
                reminderPickerState.isReminderPickerOpening = false
            }
        }
    }

    val isTextBased = showsEditableText(block)
    // Moves focus into this block's text when the editor asks for it, opening the keyboard if needed.
    LaunchedEffect(focusRequest?.nonce) {
        if (focusRequest == null || focusRequest.id != block.id) return@LaunchedEffect

        if (!isTextBased) {
            actions.onClearFocusRequest()
            return@LaunchedEffect
        }

        val grabbed = runCatching { focusRequester.requestFocus() }.isSuccess
        if (!grabbed) {
            withFrameNanos {}
            runCatching { focusRequester.requestFocus() }
        }
        if (!isKeyboardOpen) keyboardController?.show()
        actions.onClearFocusRequest()
    }

    val isDarkTheme = LocalAppIsDark.current
    val textStyle = blockTextStyle(block, isDarkTheme)

    val internalVerticalPadding = blockVerticalPadding(block)

    val clipboardManager = LocalClipboardManager.current
    val markdownClipboardActions = remember { MarkdownClipboardActions() }
    val customTextSelectionColors = TextSelectionColors(
        handleColor = MaterialTheme.colorScheme.secondary,
        backgroundColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
    )

    val startPadding = blockStartPadding(block, displayedIndentationLevel, DesktopExtraBlockPadding)
    val endPadding = blockEndPadding(block, DesktopExtraBlockPadding)

    val isSlashMenuActiveHere = isDesktopPlatform && isActiveBlock && showSlashMenu
    val isNoteLinkMenuActiveHere = isDesktopPlatform && isActiveBlock && showNoteLinkMenu
    val isCanvasLinkMenuActiveHere = isDesktopPlatform && isActiveBlock && showCanvasLinkMenu
    val isDatabaseLinkMenuActiveHere = isDesktopPlatform && isActiveBlock && showDatabaseLinkMenu

    var colorCirclesFormat by remember { mutableStateOf<String?>(null) }
    var colorCirclesAnchorRect by remember { mutableStateOf(Rect.Zero) }

    val slashMenuSections = rememberSlashMenuSections(
        isSlashMenuActiveHere = isSlashMenuActiveHere,
        mostColumnsInsertable = if (isSlashMenuActiveHere) actions.mostColumnsInsertableAt(block.id) else 0,
        slashQuery = slashQuery,
        customProperties = customProperties,
        actions = actions,
        onDismissSlashMenu = onDismissSlashMenu,
        onChooseColor = { formatName -> colorCirclesFormat = formatName }
    )
    val slashMenuFilteredItems = remember(slashMenuSections) { slashMenuSections.flatMap { it.items } }
    var slashMenuSelectedIndex by remember(slashQuery) { mutableIntStateOf(0) }

    var blockTopLeftInWindow by remember { mutableStateOf(Offset.Zero) }
    val handleRightClick: (Offset) -> Unit = { pressPositionInBlock ->
        if (!isSelected) actions.onToggleSelection(block.id)
        onRightClick?.invoke(blockTopLeftInWindow + pressPositionInBlock)
    }
    val latestRightClickHandler by rememberUpdatedState(handleRightClick)
    var blockButtonsBounds by remember { mutableStateOf<Rect?>(null) }
    val gutterLine = remember { BlockGutterLine() }
    val latestShowsBlockButtons by rememberUpdatedState(blockButtons != null)
    val latestShiftClickHandler by rememberUpdatedState(onShiftClick)
    val latestInSelectionMode by rememberUpdatedState(inSelectionMode)
    val isPointerOnNoteLink: () -> Boolean = {
        val hoveredNoteLink = linkHoverState.hoveredLink as? HoveredLink.Note
        block is LinkedNoteBlock || (hoveredNoteLink != null && hoveredNoteLink.noteId in validNoteIds)
    }
    val latestIsPointerOnNoteLink by rememberUpdatedState(isPointerOnNoteLink)

    val blockMouseModifier = if (isDesktopPlatform && (onRightClick != null || onShiftClick != null)) {
        Modifier
            .onGloballyPositioned { blockTopLeftInWindow = it.positionInWindow() }
            .pointerInput(block.id) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.type != PointerEventType.Press) continue
                        val press = event.changes.firstOrNull() ?: continue
                        if (press.isConsumed) continue
                        val isOnBlockButtons = latestShowsBlockButtons && blockButtonsBounds?.contains(press.position) == true
                        if (isOnBlockButtons) continue

                        val startsSelectionWithCtrlClick = event.buttons.isPrimaryPressed &&
                            (event.keyboardModifiers.isCtrlPressed || event.keyboardModifiers.isMetaPressed) &&
                            !latestInSelectionMode &&
                            !latestIsPointerOnNoteLink() &&
                            !GlobalEditorState.isPointerOverWatchlistTitle
                        if (startsSelectionWithCtrlClick) {
                            press.consume()
                            actions.onToggleSelection(block.id)
                            continue
                        }
                        if (isFocused) continue

                        val opensContextMenu = event.buttons.isSecondaryPressed &&
                            linkHoverState.hoveredLink == null &&
                            !GlobalEditorState.isPointerOverDatabaseViewPill &&
                            !GlobalEditorState.isPointerOverRightClickMenu
                        val extendsSelection = event.buttons.isPrimaryPressed &&
                            event.keyboardModifiers.isShiftPressed &&
                            latestInSelectionMode

                        if (opensContextMenu) {
                            press.consume()
                            latestRightClickHandler(press.position)
                        } else if (extendsSelection) {
                            press.consume()
                            latestShiftClickHandler?.invoke(block.id)
                        }
                    }
                }
            }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawBlockBackground(
                background = background,
                isDarkTheme = isDarkTheme,
                startInset = blockBackgroundStartInset(block, startPadding),
                endInset = blockBackgroundEndInset(endPadding)
            )
            .then(blockMouseModifier)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { if (inSelectionMode) actions.onToggleSelection(block.id) },
                onLongClick = if (isDesktopPlatform) {
                    null
                } else {
                    { if (!GlobalEditorState.pressStartedOnViewPill) actions.onToggleSelection(block.id) }
                }
            )
            .then(if (isDesktopPlatform) Modifier.onPlaced { coordinates -> gutterLine.rememberBlock(coordinates) } else Modifier)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = startPadding + blockBackgroundSideRoom(background),
                    end = endPadding + blockBackgroundSideRoom(background)
                )
                .then(
                    if (isDesktopPlatform && crossBlockSelection != null) {
                        Modifier.onPlaced { crossBlockSelection.rememberBlockContentCoordinates(block.id, it) }
                    } else {
                        Modifier
                    }
                )
                .padding(
                    top = internalVerticalPadding + blockBackgroundTopRoom(background),
                    bottom = internalVerticalPadding + blockBackgroundBottomRoom(background)
                ),
            verticalAlignment = Alignment.Top
        ) {
            BlockLeadingMarker(block = block, textStyle = textStyle, actions = actions)

            val textFieldWrapperModifier = blockContentModifier(block)
                .onFocusChanged { focusState ->
                    val currentlyFocused = focusState.isFocused || focusState.hasFocus
                    isFocused = currentlyFocused
                    if (currentlyFocused) onFocus(block.id) else GlobalEditorState.currentSelection = TextRange.Zero
                }

            val linkColor = MaterialTheme.colorScheme.primary
            val fadedLinkColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
            val inlineSpans = block.inlineSpansOrEmpty()
            val untitledNoteTitle = stringResource(Res.string.common_untitled)
            val codeHighlighting = if (block is CodeBlock) rememberCodeHighlighting(block.language) else null
            val automaticLinksEnabled = LocalAutomaticLinksEnabled.current
            val richTextTransformation: VisualTransformation = remember(
                codeHighlighting, linkColor, fadedLinkColor, isDarkTheme, validNoteIds, inlineSpans, linkHoverState.hoveredLink, noteTitlesById, untitledNoteTitle, automaticLinksEnabled
            ) {
                codeHighlighting ?: RichTextVisualTransformation(linkColor, fadedLinkColor, isDarkTheme, validNoteIds, inlineSpans, linkHoverState.hoveredLink, noteTitlesById, untitledNoteTitle, automaticLinksEnabled)
            }
            val latestText by rememberUpdatedState(text)
            val latestRichTextTransformation by rememberUpdatedState(richTextTransformation)

            Column(modifier = textFieldWrapperModifier) {
                if (block is CodeBlock) {
                    CodeBlockHeader(
                        block = block,
                        onUpdateOptions = { language, wrapsLines, showsLineNumbers ->
                            actions.onUpdateCodeBlockOptions(block.id, language, wrapsLines, showsLineNumbers)
                        }
                    )
                }
                if (isTextBased) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (block is CodeBlock) codeBlockLinesModifier(block, textLayoutResult, textStyle) else Modifier)
                            .linkHover(linkHoverState, hoverableNoteIds) { textLayoutResult }
                            .openLinksOnPress(
                                validNoteIds = validNoteIds,
                                onOpenWebLink = { webLinkActions.openLink(it) },
                                onOpenNoteLink = { actions.onNoteLinkClick(it) },
                                onOpenNoteLinkInNewTab = { actions.onOpenLinkedNoteInNewTab(it) },
                                onOpenEmail = { webLinkActions.openEmail(it) },
                                onOpenPhone = { webLinkActions.openPhone(it) },
                                onRightClickLink = { link, at -> linkHoverState.openMenuFor(link, at) },
                                currentTextLayout = { textLayoutResult }
                            )
                    ) {
                        CompositionLocalProvider(
                            LocalTextSelectionColors provides customTextSelectionColors,
                            LocalBringIntoViewSpec provides ScrollOnlyWhenHiddenBringIntoViewSpec
                        ) {

                            TextFormatContextMenu(
                                onToggleFormat = { actions.onToggleFormat(it) },
                                markdownClipboardActions = markdownClipboardActions,
                                onPasteImage = if (block is CodeBlock) null else ({ actions.onPasteImage(block.id) })
                            ) {
                                AcceptImagesFromKeyboard(
                                    onImageFromKeyboard = if (block is CodeBlock) null else ({ uriString, onImageSaved -> actions.onImageFromKeyboard(block.id, uriString, onImageSaved) })
                                ) {
                                    IsolatedEditorTextField(
                                        initialText = text,
                                        placeholderText = placeholderText,
                                        placeholderColor = if (block is CalloutBlock) block.calloutType.accentColor().copy(alpha = 0.7f) else Color.Unspecified,
                                        blockId = block.id,
                                        isCodeBlock = block is CodeBlock,
                                        textStyle = textStyle,
                                        inSelectionMode = inSelectionMode,
                                        focusRequester = focusRequester,
                                        onUpdateText = { id, newText -> actions.onUpdateText(id, newText) },
                                        onStartNewUndoStep = { actions.onStartNewUndoStep() },
                                        onEnterPressed = { id, before, after -> actions.onEnterPressed(id, before, after) },
                                        onShiftEnterPressed = { id, before, after -> actions.onShiftEnterPressed(id, before, after) },
                                        onBackspaceOnEmpty = { id -> actions.onBackspaceOnEmpty(id) },
                                        onBackspaceAtStart = { id -> actions.onBackspaceAtStartOfText(id) },
                                        onDeleteAtEnd = { id -> actions.onDeleteAtEndOfText(id) },
                                        backspaceLeavesTopOfNote = { id -> actions.backspaceLeavesTopOfNote(id) },
                                        breaksLineOnShiftEnter = block is TextBlock || block is HeadingBlock,
                                        onIndentRequested = { increase -> actions.onAdjustIndentation(increase) },
                                        onMarkdownShortcut = { id, literalText, shortcut -> actions.onMarkdownShortcut(id, literalText, shortcut) },
                                        onPasteMarkdown = { id, pasted ->
                                            actions.onPasteMarkdown(id, pasted.replacedStart, pasted.replacedEnd, pasted.text) != null
                                        },
                                        markdownClipboardActions = markdownClipboardActions,
                                        onCopyAsMarkdown = if (block !is CodeBlock) {
                                            { start, end -> clipboardManager.copyEmberrMarkdown(inlineMarkdownOf(block, start, end)) }
                                        } else {
                                            null
                                        },
                                        allLinkableNotes = allLinkableNotes,
                                        onCreateLinkedNote = { actions.onCreateLinkedNote(it) },
                                        onOpenNote = { actions.onNoteLinkClick(it) },
                                        visualTransformation = richTextTransformation,
                                        selectionRequest = selectionRequest,
                                        focusRequest = focusRequest,
                                        onTextLayout = { textLayoutResult = it },
                                        displayedCursorOffsetFromTap = displayedCursorOffsetFromTap,
                                        onCursorFromTapPlaced = { displayedCursorOffsetFromTap = null },
                                        isSlashMenuOpen = isSlashMenuActiveHere,
                                        onSlashMenuNavigate = { delta ->
                                            val count = slashMenuFilteredItems.size
                                            if (count > 0) {
                                                slashMenuSelectedIndex = ((slashMenuSelectedIndex + delta) % count + count) % count
                                            }
                                        },
                                        onSlashMenuConfirm = {
                                            slashMenuFilteredItems.getOrNull(slashMenuSelectedIndex)?.action?.invoke()
                                        },
                                        onSlashMenuDismiss = onDismissSlashMenu,
                                        onFormattingShortcut = { format -> actions.onFormattingShortcut(format) },
                                        onPasteImage = { actions.onPasteImage(block.id) }
                                    )
                                }
                            }

                        }

                        if (isSlashMenuActiveHere || isNoteLinkMenuActiveHere || isCanvasLinkMenuActiveHere || isDatabaseLinkMenuActiveHere) {
                            val slashRect = remember(text, richTextTransformation, textLayoutResult) {
                                displayedCharacterRect(text, text.lastIndexOf('/'), richTextTransformation, textLayoutResult) ?: Rect.Zero
                            }
                            SideEffect { colorCirclesAnchorRect = slashRect }
                            DesktopSlashMenuPopups(
                                anchorRect = slashRect,
                                isSlashMenuActiveHere = isSlashMenuActiveHere,
                                slashMenuSections = slashMenuSections,
                                slashMenuSelectedIndex = slashMenuSelectedIndex,
                                onDismissSlashMenu = onDismissSlashMenu,
                                isNoteLinkMenuActiveHere = isNoteLinkMenuActiveHere,
                                onDismissNoteLinkMenu = onDismissNoteLinkMenu,
                                isCanvasLinkMenuActiveHere = isCanvasLinkMenuActiveHere,
                                onDismissCanvasLinkMenu = onDismissCanvasLinkMenu,
                                isDatabaseLinkMenuActiveHere = isDatabaseLinkMenuActiveHere,
                                onDismissDatabaseLinkMenu = onDismissDatabaseLinkMenu,
                                onLinkMenuBack = onLinkMenuBack,
                                allLinkableNotes = allLinkableNotes,
                                actions = actions
                            )
                        }

                        val openColorCirclesFormat = colorCirclesFormat
                        if (openColorCirclesFormat != null) {
                            DesktopMenuAnchor(anchorRect = colorCirclesAnchorRect) {
                                EmberrDesktopMenu(
                                    expanded = true,
                                    onDismissRequest = { colorCirclesFormat = null }
                                ) {
                                    val chooseColor: (String) -> Unit = { formatWithColor -> actions.onToggleFormat(formatWithColor) }
                                    val closeColorCircles = { colorCirclesFormat = null }
                                    if (openColorCirclesFormat == ColorPickerFormatName) {
                                        TextAndBackgroundColorCircles(onColorChosen = chooseColor, onClose = closeColorCircles)
                                    } else {
                                        HighlightColorCircles(onColorChosen = chooseColor, onClose = closeColorCircles)
                                    }
                                }
                            }
                        }

                        if (!isFocused && !inSelectionMode) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .pointerHoverIcon(PointerIcon.Text)
                                    .pointerInput(block.id) {
                                        detectTapGestures(
                                            onTap = { pos ->
                                                val layoutResult = textLayoutResult
                                                val tappedLink = layoutResult?.hoveredLinkAt(pos, validNoteIds)

                                                when (tappedLink) {
                                                    is HoveredLink.Web -> webLinkActions.openLink(tappedLink.url)
                                                    is HoveredLink.Email -> webLinkActions.openEmail(tappedLink.email)
                                                    is HoveredLink.Phone -> webLinkActions.openPhone(tappedLink.phone)
                                                    is HoveredLink.Note -> actions.onNoteLinkClick(tappedLink.noteId)
                                                    null -> layoutResult?.let { displayedCursorOffsetFromTap = it.getOffsetForPosition(pos) }
                                                }
                                            },
                                            onLongPress = { pos ->
                                                when (val pressedLink = textLayoutResult?.hoveredLinkAt(pos, validNoteIds)) {
                                                    is HoveredLink.Web -> webLinkActions.copyLink(pressedLink.url)
                                                    is HoveredLink.Email -> webLinkActions.copyLink(pressedLink.email)
                                                    is HoveredLink.Phone -> webLinkActions.copyLink(pressedLink.phone)
                                                    else -> if (!isDesktopPlatform) {
                                                        val pressedWord = storedWordAt(pos, latestText, latestRichTextTransformation, textLayoutResult)
                                                        if (crossBlockSelection != null && pressedWord != null) {
                                                            crossBlockSelection.selectWord(block.id, pressedWord)
                                                        } else {
                                                            actions.onToggleSelection(block.id)
                                                        }
                                                    }
                                                }
                                            }
                                        )
                                    }
                            )
                        }

                        LinkHoverCard(
                            hoverState = linkHoverState,
                            onOpenNoteLink = { actions.onNoteLinkClick(it) },
                            findNote = { noteId -> mentionedNotesById[noteId] }
                        )

                        LinkContextMenu(
                            hoverState = linkHoverState,
                            onOpenNoteLink = { actions.onNoteLinkClick(it) },
                            findNote = { noteId -> allLinkableNotes.find { it.noteId == noteId } }
                        )
                    }

                    if (block is CheckboxBlock) {
                        CheckboxReminderRow(
                            block = block,
                            actions = actions,
                            isActiveBlock = isActiveBlock,
                            pickerState = reminderPickerState,
                            afterKeyboardCloses = afterKeyboardCloses
                        )
                    }
                } else {
                    key(block.id) {
                        CompositionLocalProvider(LocalBlockGutterLine provides if (isDesktopPlatform) gutterLine else null) {
                            NonTextBlockContent(
                                block = block,
                                actions = actions,
                                inSelectionMode = inSelectionMode,
                                focusRequest = focusRequest,
                                afterKeyboardCloses = afterKeyboardCloses
                            )
                        }
                    }
                }
            }

            if (block is CalloutBlock && block.isFoldable) {
                val foldRotation by animateFloatAsState(
                    targetValue = if (block.isExpanded) 90f else 0f,
                    animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
                    label = "calloutFoldRotation"
                )
                Icon(
                    painterResource(Res.drawable.chevron_right), if (block.isExpanded) stringResource(Res.string.editor_fold_callout) else stringResource(Res.string.editor_unfold_callout),
                    tint = block.calloutType.accentColor(),
                    modifier = Modifier
                        .padding(end = if (showsPinIcon) 20.dp else 0.dp)
                        .size(24.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { actions.onToggleExpand(block.id) }
                        .rotate(foldRotation)
                        .padding(CalloutFoldChevronInset)
                )
            }

            if (subtaskProgress != null) {
                val endSpaceForPin = if (showsPinIcon) PinIconClearance else 0.dp
                SubtaskCountLabel(
                    progress = subtaskProgress,
                    modifier = Modifier.padding(
                        start = TrailingInfoStartPadding,
                        top = TrailingInfoTopPadding,
                        end = SubtaskCountEndPadding + endSpaceForPin
                    )
                )
            }

            if (trailingLabel != null) {
                Text(
                    text = trailingLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                    maxLines = 1,
                    modifier = Modifier.padding(start = TrailingInfoStartPadding, top = TrailingInfoTopPadding)
                )
            }
        }

        if (showsPinIcon) {
            Icon(
                painterResource(Res.drawable.thumbtack), stringResource(Res.string.editor_pinned),
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 16.dp)
                    .size(15.dp)
            )
        }

        if (block is CheckboxBlock) {
            CheckboxReminderPickerDialogs(block = block, actions = actions, pickerState = reminderPickerState)
        }

        BlockSelectionOverlay(
            blockId = block.id,
            isSelected = isSelected && !selectionTintDrawnByCallout,
            inSelectionMode = inSelectionMode,
            horizontalPadding = BlockSelectionHorizontalPadding,
            onToggleSelection = { actions.onToggleSelection(block.id) }
        )

        if (blockButtons != null) {
            val firstLine = gutterFirstLine(
                block = block,
                isTextBased = isTextBased,
                markedFirstLine = gutterLine.boundsInBlock,
                textLayoutResult = textLayoutResult,
                contentTop = internalVerticalPadding + blockBackgroundTopRoom(background),
                density = density
            )
            blockButtons(
                Modifier
                    .inBlockGutter(
                        contentStart = blockButtonsContentStart ?: (startPadding + blockBackgroundSideRoom(background)),
                        firstLineTop = firstLine.top,
                        firstLineHeight = firstLine.height
                    )
                    .onPlaced { coordinates -> blockButtonsBounds = coordinates.boundsInParent() }
            )
        }
    }
}

/** Returns true for blocks whose text is typed right in the note, and false for media, cards, dividers and layout blocks. */
private fun showsEditableText(block: NoteBlock): Boolean = when (block) {
    is BookmarkBlock,
    is ImageBlock,
    is DocumentBlock,
    is TableBlock,
    is VoiceBlock,
    is SolidDividerBlock,
    is ThreeDotDividerBlock,
    is LinkedNoteBlock,
    is CanvasBlock,
    is PropertyBlock,
    is DatabaseBlock,
    is MovieBlock,
    is WatchlistBlock,
    is BookBlock,
    is ReadingListBlock,
    is CredentialsBlock,
    is UnknownBlock,
    is ColumnsBlock,
    is ColumnBlock,
    is CalloutBoxBlock -> false
    else -> true
}

/** The top and height of the row a block's gutter buttons centre on; a null height lines them up with the block's top. */
private class GutterFirstLine(val top: Dp, val height: Dp?)

/** Picks the row the gutter buttons centre on: a row the block view marked, a database title or the first text line. */
private fun gutterFirstLine(
    block: NoteBlock,
    isTextBased: Boolean,
    markedFirstLine: Rect?,
    textLayoutResult: TextLayoutResult?,
    contentTop: Dp,
    density: Density
): GutterFirstLine {
    if (markedFirstLine != null) {
        val top = with(density) { markedFirstLine.top.toDp() }
        val height = with(density) { markedFirstLine.height.toDp() }
        return GutterFirstLine(top, height)
    }
    if (block is DatabaseBlock) {
        val titleHeight = with(density) { DatabaseTitleLineHeight.toDp() }
        return GutterFirstLine(contentTop + DatabaseVerticalPadding, titleHeight)
    }
    val textLayout = if (isTextBased && block !is CodeBlock) textLayoutResult else null
    if (textLayout == null || textLayout.lineCount == 0) return GutterFirstLine(contentTop, null)
    val textLineHeight = with(density) { textLayout.getLineBottom(0).toDp() }
    return GutterFirstLine(contentTop, textLineHeight)
}

private fun storedWordAt(
    position: Offset,
    text: String,
    visualTransformation: VisualTransformation,
    textLayout: TextLayoutResult?
): TextRange? {
    if (textLayout == null) return null
    val line = textLayout.getLineForVerticalPosition(position.y)
    val isOnText = position.y <= textLayout.getLineBottom(line) &&
        position.x >= textLayout.getLineLeft(line) &&
        position.x <= textLayout.getLineRight(line)
    if (!isOnText) return null
    val displayedWord = textLayout.getWordBoundary(textLayout.getOffsetForPosition(position))
    if (displayedWord.collapsed) return null
    val offsetMapping = visualTransformation.filter(AnnotatedString(text)).offsetMapping
    return TextRange(offsetMapping.transformedToOriginal(displayedWord.start), offsetMapping.transformedToOriginal(displayedWord.end))
}
