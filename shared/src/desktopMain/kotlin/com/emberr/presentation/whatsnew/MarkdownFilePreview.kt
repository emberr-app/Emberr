// The What's New preview where a Markdown file is opened from the file manager and gets a to-do from the slash menu.
package com.emberr.presentation.whatsnew

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import com.emberr.presentation.markdownfile.find.SectionMatches
import com.emberr.presentation.markdownfile.preview.MarkdownPreviewOverlays
import com.emberr.presentation.markdownfile.preview.drawPreviewDecorations
import com.emberr.presentation.markdownfile.preview.markdownPreviewOf
import com.emberr.presentation.markdownfile.preview.rememberCursorEdges
import com.emberr.presentation.markdownfile.preview.rememberListMarkerWidths
import com.emberr.presentation.markdownfile.preview.rememberMarkdownPreviewColors
import com.emberr.presentation.markdownfile.sameHeightForEveryLine
import com.emberr.presentation.markdownfile.slash.markdownSlashMenuSections
import com.emberr.presentation.markdownfile.slash.menuWidth
import com.emberr.presentation.shared.components.layout.PageHeaderTopPadding
import com.emberr.presentation.shared.editor.slash.SlashMenuLabels
import com.emberr.presentation.shared.editor.slash.SlashMenuList
import com.emberr.presentation.shared.editor.slash.rememberSlashMenuLabels
import com.emberr.presentation.whatsnew.shared.NoteTopButton
import com.emberr.presentation.whatsnew.shared.UpdatePreviewBehindMenu
import com.emberr.presentation.whatsnew.shared.UpdatePreviewFrame
import com.emberr.presentation.whatsnew.shared.UpdatePreviewKey
import com.emberr.presentation.whatsnew.shared.UpdatePreviewLongPause
import com.emberr.presentation.whatsnew.shared.UpdatePreviewMenu
import com.emberr.presentation.whatsnew.shared.UpdatePreviewPointerPosition
import com.emberr.presentation.whatsnew.shared.UpdatePreviewScene
import com.emberr.presentation.whatsnew.shared.UpdatePreviewShortPause
import com.emberr.presentation.whatsnew.shared.UpdatePreviewStepPause
import com.emberr.presentation.whatsnew.shared.UpdatePreviewTapPoint
import com.emberr.presentation.whatsnew.shared.UpdatePreviewTargets
import com.emberr.presentation.whatsnew.shared.loopUpdatePreview
import com.emberr.presentation.whatsnew.shared.moveTo
import com.emberr.presentation.whatsnew.shared.pauseUpdatePreview
import com.emberr.presentation.whatsnew.shared.typeUpdatePreviewText
import com.emberr.presentation.whatsnew.shared.updatePreviewMenuDroppedFrom
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import dev.chrisbanes.haze.HazeState
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.code
import emberr.shared.generated.resources.editor_block_todo_list
import emberr.shared.generated.resources.ellipsis
import emberr.shared.generated.resources.file_code_corner
import emberr.shared.generated.resources.note_options
import emberr.shared.generated.resources.textfile_show_as_plain_text
import emberr.shared.generated.resources.whatsnew_preview_soup_basil
import emberr.shared.generated.resources.whatsnew_preview_soup_cream
import emberr.shared.generated.resources.whatsnew_preview_soup_title
import emberr.shared.generated.resources.whatsnew_preview_soup_tomatoes
import org.jetbrains.compose.resources.stringResource

private const val MARKDOWN_FILE_ENDING = ".md"
private const val MARKDOWN_FILE_TARGET = "markdown_file"
private const val FILE_TEXT_TARGET = "file_text"
private const val NEW_LINE = "\n"
private const val SLASH = "/"
private const val EMPTY_TODO = "- [ ] "
private const val ENTER_KEY_LABEL = "Enter"
private const val WINDOW_OPEN_MILLIS = 220
private const val WINDOW_OPEN_START_SCALE = 0.94f
private val PointerRestX = 600.dp
private val PointerRestY = 430.dp
private val SlashMenuMaxHeight = 220.dp
private val PageTopMargin = 64.dp
private val PageSideMargin = 48.dp
private val PageButtonsSideMargin = 22.dp
private val PageButtonsGap = 8.dp
private val CursorWidth = 2.dp

/** Loops the recipe file: a double-click in the file manager opens it in Emberr, then the slash menu adds a to-do and one more ingredient is typed. */
@Composable
internal fun MarkdownFilePreview() {
    val fileTitle = stringResource(Res.string.whatsnew_preview_soup_title)
    val fileName = fileTitle + MARKDOWN_FILE_ENDING
    val savedText = listOf(
        "# $fileTitle",
        "- [x] " + stringResource(Res.string.whatsnew_preview_soup_tomatoes),
        "- [x] " + stringResource(Res.string.whatsnew_preview_soup_cream)
    ).joinToString("\n")
    val newIngredient = stringResource(Res.string.whatsnew_preview_soup_basil)
    val slashMenuLabels = rememberSlashMenuLabels()
    val todoLabel = slashMenuLabels[Res.string.editor_block_todo_list]
    val todoSearch = todoLabel.substringBefore(' ').lowercase()
    val contentAlpha = remember { Animatable(0f) }
    val targets = remember { UpdatePreviewTargets() }
    val pointer = remember { UpdatePreviewPointerPosition() }
    val blurSource = remember { HazeState() }
    var isPointerShown by remember { mutableStateOf(false) }
    var isFileSelected by remember { mutableStateOf(false) }
    var isFileOpen by remember { mutableStateOf(false) }
    var typedText by remember { mutableStateOf("") }
    var slashSearch by remember { mutableStateOf("") }
    var isSlashMenuShown by remember { mutableStateOf(false) }
    var isEnterKeyShown by remember { mutableStateOf(false) }
    var isEnterKeyPressed by remember { mutableStateOf(false) }

    /** Types "/" on a new line, searches the menu for the to-do and picks it with Enter. */
    suspend fun addTodoFromSlashMenu() {
        typedText = NEW_LINE + SLASH
        slashSearch = ""
        pauseUpdatePreview(UpdatePreviewShortPause)
        isSlashMenuShown = true
        pauseUpdatePreview(UpdatePreviewLongPause)
        typeUpdatePreviewText(todoSearch) { textSoFar ->
            typedText = NEW_LINE + SLASH + textSoFar
            slashSearch = textSoFar
        }
        isEnterKeyShown = true
        pauseUpdatePreview(UpdatePreviewStepPause)
        isEnterKeyPressed = true
        isSlashMenuShown = false
        typedText = NEW_LINE + EMPTY_TODO
        pauseUpdatePreview(UpdatePreviewShortPause)
        isEnterKeyPressed = false
        pauseUpdatePreview(UpdatePreviewShortPause)
        isEnterKeyShown = false
    }

    // Replays the preview steps while the page is on screen.
    LaunchedEffect(newIngredient, todoSearch) {
        loopUpdatePreview(
            contentAlpha = contentAlpha,
            reset = {
                typedText = ""
                isSlashMenuShown = false
                isFileSelected = false
                isFileOpen = false
                pointer.snapTo(PointerRestX, PointerRestY)
            },
            steps = {
                pauseUpdatePreview(UpdatePreviewStepPause)
                isPointerShown = true
                pointer.moveTo(targets.pointIn(MARKDOWN_FILE_TARGET))
                pauseUpdatePreview(UpdatePreviewShortPause)
                isFileSelected = true
                pauseUpdatePreview(UpdatePreviewShortPause)
                isFileOpen = true
                isPointerShown = false
                pauseUpdatePreview(UpdatePreviewLongPause)
                addTodoFromSlashMenu()
                pauseUpdatePreview(UpdatePreviewShortPause)
                typeUpdatePreviewText(newIngredient) { textSoFar -> typedText = NEW_LINE + EMPTY_TODO + textSoFar }
            }
        )
    }

    UpdatePreviewFrame {
        UpdatePreviewScene(contentAlpha = contentAlpha, targets = targets) {
            UpdatePreviewBehindMenu(blurSource) {
                SampleFileManager(
                    markdownFileName = fileName,
                    isMarkdownFileSelected = isFileSelected,
                    markdownFileModifier = targets.targetModifier(MARKDOWN_FILE_TARGET)
                )
                AnimatedVisibility(
                    visible = isFileOpen,
                    enter = fadeIn(tween(WINDOW_OPEN_MILLIS)) + scaleIn(tween(WINDOW_OPEN_MILLIS), initialScale = WINDOW_OPEN_START_SCALE),
                    exit = fadeOut(tween(WINDOW_OPEN_MILLIS))
                ) {
                    OpenedFile(fileName = fileName, source = savedText + typedText, textModifier = targets.targetModifier(FILE_TEXT_TARGET))
                }
            }
            val textEnd = targets.bottomLeftOf(FILE_TEXT_TARGET)
            UpdatePreviewMenu(
                isShown = isSlashMenuShown,
                blurSource = blurSource,
                modifier = Modifier.updatePreviewMenuDroppedFrom(anchorX = textEnd.x, belowY = textEnd.y, aboveY = textEnd.y),
                desktopWidth = menuWidth
            ) {
                FileSlashMenuList(labels = slashMenuLabels, search = slashSearch, selectedLabel = todoLabel)
            }
            UpdatePreviewKey(label = ENTER_KEY_LABEL, isShown = isEnterKeyShown, isPressed = isEnterKeyPressed)
            UpdatePreviewTapPoint(position = pointer, isShown = isPointerShown)
        }
    }
}

/** Emberr's window with the file in a tab. */
@Composable
private fun OpenedFile(fileName: String, source: String, textModifier: Modifier) {
    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        UpdatePreviewTabRow(tabs = listOf(UpdatePreviewTab(fileName, Res.drawable.file_code_corner)), activeTabIndex = 0)
        Box(modifier = Modifier.fillMaxSize()) {
            MarkdownText(
                source = source,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = PageSideMargin, top = PageTopMargin, end = PageSideMargin)
                    .then(textModifier)
            )
            FilePageButtons(
                modifier = Modifier.align(Alignment.TopEnd).padding(top = PageHeaderTopPadding, end = PageButtonsSideMargin)
            )
        }
    }
}

/** The file editor's own "/" menu, filtered by the search; the to-do is selected once something is searched for. */
@Composable
private fun FileSlashMenuList(labels: SlashMenuLabels, search: String, selectedLabel: String) {
    val usesTwentyFourHourClock = LocalUsesTwentyFourHourClock.current
    val sections = remember(labels, search, usesTwentyFourHourClock) {
        markdownSlashMenuSections(labels, search, isInsideBox = false, usesTwentyFourHourClock = usesTwentyFourHourClock, onCommand = {})
    }
    val selectedIndex = if (search.isEmpty()) 0 else sections.flatMap { section -> section.items }.indexOfFirst { item -> item.label == selectedLabel }
    SlashMenuList(sections = sections, selectedIndex = selectedIndex, maxHeight = SlashMenuMaxHeight)
}

/** The buttons in the top corner of an open file: plain text and options. */
@Composable
private fun FilePageButtons(modifier: Modifier) {
    Row(horizontalArrangement = Arrangement.spacedBy(PageButtonsGap), modifier = modifier) {
        NoteTopButton(icon = Res.drawable.code, description = stringResource(Res.string.textfile_show_as_plain_text))
        NoteTopButton(icon = Res.drawable.ellipsis, description = stringResource(Res.string.note_options))
    }
}

/** Shows Markdown the way the app's file editor does, with the cursor at the end. */
@Composable
private fun MarkdownText(source: String, modifier: Modifier) {
    val colors = rememberMarkdownPreviewColors()
    val listMarkerWidths = rememberListMarkerWidths()
    val preview = remember(source, colors, listMarkerWidths) {
        markdownPreviewOf(source, colors, listMarkerWidthOf = listMarkerWidths::widthOf)
    }
    val textLayout = remember { mutableStateOf<TextLayoutResult?>(null) }
    val cursorEdges = rememberCursorEdges(textLayout, source.length, preview)
    val colorScheme = MaterialTheme.colorScheme

    Box(modifier = modifier) {
        Text(
            text = preview.shownText,
            style = MaterialTheme.typography.bodyLarge.copy(color = colorScheme.onBackground, lineHeightStyle = sameHeightForEveryLine),
            onTextLayout = { newLayout -> textLayout.value = newLayout },
            modifier = Modifier.fillMaxWidth().drawBehind {
                val currentLayout = textLayout.value ?: return@drawBehind
                drawPreviewDecorations(
                    decorations = preview.decorations,
                    textLayout = currentLayout,
                    pageColor = colorScheme.background,
                    surfaceColor = colorScheme.surface,
                    dividerColor = colorScheme.outlineVariant
                )
                if (cursorEdges == null) return@drawBehind
                val cursorX = currentLayout.getCursorRect(currentLayout.layoutInput.text.length).left
                drawRect(
                    color = colorScheme.primary,
                    topLeft = Offset(cursorX, cursorEdges.top),
                    size = Size(CursorWidth.toPx(), cursorEdges.bottom - cursorEdges.top)
                )
            }
        )
        MarkdownPreviewOverlays(
            preview = preview,
            textLayout = textLayout,
            matches = SectionMatches(matches = emptyList(), currentMatch = null),
            isReadOnly = true,
            onOpenPicture = { _, _ -> },
            onTableFocused = {},
            onReplaceSourceText = { _, _ -> }
        )
    }
}
