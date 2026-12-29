// A note for the What's New previews, drawn with the same styles and spacing as the app's own notes.
package com.emberr.presentation.whatsnew.shared

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.TextBlock
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.buttons.TopBarIconButton
import com.emberr.presentation.shared.components.controls.EmberrCheckbox
import com.emberr.presentation.shared.components.layout.PageHeaderTopPadding
import com.emberr.presentation.shared.editor.DesktopExtraBlockPadding
import com.emberr.presentation.shared.editor.text.blockContentModifier
import com.emberr.presentation.shared.editor.text.blockEndPadding
import com.emberr.presentation.shared.editor.text.blockStartPadding
import com.emberr.presentation.shared.editor.text.blockTextStyle
import com.emberr.presentation.shared.editor.text.blockVerticalPadding
import com.emberr.presentation.shared.editor.blockViews.checkbox.TaskDateText
import com.emberr.presentation.shared.editor.move.DesktopDragHandleGutter
import com.emberr.ui.theme.LocalAppIsDark
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.chevron_left
import emberr.shared.generated.resources.common_back
import emberr.shared.generated.resources.ellipsis
import emberr.shared.generated.resources.note_options
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val NOTE_TITLE_SIZE_TIMES_TITLE = 1.5f
private const val NOTE_TITLE_LINE_HEIGHT_TIMES_TITLE = 1.2f
private val TopButtonsSidePadding = if (isDesktopPlatform) 22.dp else 16.dp
private val ButtonsToTitleGap = if (isDesktopPlatform) 28.dp else 20.dp
private val TitleBottomGap = 16.dp
private val TitleSidePadding = if (isDesktopPlatform) 35.dp else 19.dp
private val NoteSidePadding = if (isDesktopPlatform) DesktopDragHandleGutter else 0.dp
private val CheckboxAreaSize = 24.dp
private val CheckboxToTextGap = 4.dp
private val CheckboxShiftUp = 2.dp
private val CursorWidth = 2.dp

/** A page of the app: its round top buttons, its big title and the blocks below it. */
@Composable
internal fun UpdatePreviewNote(title: String, showsBackButton: Boolean = !isDesktopPlatform, blocks: @Composable ColumnScope.() -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(top = UpdatePreviewStatusBarHeight + PageHeaderTopPadding)) {
        UpdatePreviewNoteTopButtons(showsBackButton = showsBackButton, modifier = Modifier.padding(horizontal = TopButtonsSidePadding))
        Spacer(modifier = Modifier.height(ButtonsToTitleGap))
        Column(
            modifier = Modifier
                .wrapContentHeight(align = Alignment.Top, unbounded = true)
                .padding(horizontal = NoteSidePadding)
        ) {
            NoteTitle(title)
            blocks()
        }
    }
}

/** The note's title in the size the app uses. */
@Composable
private fun NoteTitle(title: String) {
    val titleStyle = MaterialTheme.typography.titleLarge.let { style ->
        style.copy(
            fontSize = style.fontSize * NOTE_TITLE_SIZE_TIMES_TITLE,
            lineHeight = style.lineHeight * NOTE_TITLE_LINE_HEIGHT_TIMES_TITLE
        )
    }
    Text(
        text = title,
        style = titleStyle,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(start = TitleSidePadding, end = TitleSidePadding, bottom = TitleBottomGap)
    )
}

/** The round back button on the left, when the page has one, and the options button on the right. */
@Composable
private fun UpdatePreviewNoteTopButtons(showsBackButton: Boolean, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth()) {
        if (showsBackButton) {
            NoteTopButton(icon = Res.drawable.chevron_left, description = stringResource(Res.string.common_back))
        }
        Spacer(modifier = Modifier.weight(1f))
        NoteTopButton(icon = Res.drawable.ellipsis, description = stringResource(Res.string.note_options))
    }
}

/** One round top button in the page's color. */
@Composable
internal fun NoteTopButton(icon: DrawableResource, description: String) {
    TopBarIconButton(
        icon = painterResource(icon),
        contentDescription = description,
        bgColor = MaterialTheme.colorScheme.background,
        tint = MaterialTheme.colorScheme.primary,
        onClick = {}
    )
}

/** Gives a block the same space around it as in a real note. */
@Composable
internal fun UpdatePreviewBlockPlace(block: NoteBlock, modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = blockStartPadding(block, displayedIndentationLevel = 0, desktopExtraPadding = DesktopExtraBlockPadding),
                end = blockEndPadding(block, desktopExtraPadding = DesktopExtraBlockPadding)
            )
            .padding(vertical = blockVerticalPadding(block)),
        verticalAlignment = Alignment.Top,
        content = content
    )
}

/** A line of text in a note, with a cursor after the given number of letters while it is being typed. */
@Composable
internal fun UpdatePreviewTextLine(text: AnnotatedString, cursorOffset: Int? = null, textModifier: Modifier = Modifier) {
    val block = TextBlock(id = "", text = text.text)
    UpdatePreviewBlockPlace(block) {
        Box(modifier = blockContentModifier(block)) {
            TextWithCursor(text = text, style = blockTextStyle(block, LocalAppIsDark.current), cursorOffset = cursorOffset, modifier = textModifier)
        }
    }
}

/** Text with the editor's cursor drawn in it. */
@Composable
internal fun TextWithCursor(text: AnnotatedString, style: TextStyle, cursorOffset: Int?, modifier: Modifier = Modifier) {
    var textLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val cursorColor = MaterialTheme.colorScheme.secondary
    Text(
        text = text,
        style = style,
        onTextLayout = { newLayout -> textLayout = newLayout },
        modifier = modifier.drawBehind {
            val currentLayout = textLayout
            if (currentLayout == null || cursorOffset == null) return@drawBehind
            val offsetInText = cursorOffset.coerceAtMost(currentLayout.layoutInput.text.length)
            val cursor = currentLayout.getCursorRect(offsetInText)
            drawRect(color = cursorColor, topLeft = cursor.topLeft, size = Size(CursorWidth.toPx(), cursor.height))
        }
    )
}

/** A to-do with its checkbox and, when it has one, its date below it. */
@Composable
internal fun UpdatePreviewTodo(todo: CheckboxBlock) {
    UpdatePreviewBlockPlace(todo) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(end = CheckboxToTextGap).offset(y = -CheckboxShiftUp).size(CheckboxAreaSize)
        ) {
            EmberrCheckbox(checked = todo.isChecked, onCheckedChange = null)
        }
        Column(modifier = blockContentModifier(todo)) {
            Text(text = todo.text, style = blockTextStyle(todo, LocalAppIsDark.current))
            if (todo.reminderTimestamp != null) TaskDateText(block = todo, dailyPageDate = null, showsPriorityMarks = false)
        }
    }
}
