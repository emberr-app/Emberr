// The button in the corner of a code box that copies its code.
package com.emberr.presentation.markdownfile.gutter

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.emberr.presentation.markdownfile.preview.MarkdownPreview
import com.emberr.presentation.markdownfile.preview.PreviewDecoration
import com.emberr.presentation.markdownfile.preview.bottomOf
import com.emberr.presentation.markdownfile.preview.codeBoxColorFor
import com.emberr.presentation.markdownfile.preview.isUpToDateWith
import com.emberr.presentation.markdownfile.preview.letterMiddleOf
import com.emberr.presentation.markdownfile.preview.lineAt
import com.emberr.presentation.markdownfile.preview.topOf
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.editor.components.DesktopCursor
import com.emberr.presentation.shared.editor.components.desktopPointerCursor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.check
import emberr.shared.generated.resources.copy
import emberr.shared.generated.resources.editor_code_copied
import emberr.shared.generated.resources.editor_code_copy
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private val buttonSize = 24.dp
private val iconSize = 16.dp
private val buttonShape = RoundedCornerShape(6.dp)
private const val COPIED_TICK_MILLIS = 1500L

/** Shows the copy button beside the first text in the code box under the mouse. */
@Composable
fun BoxScope.CopyCodeButton(
    pageMouse: PageMouse,
    sectionId: String,
    preview: MarkdownPreview,
    textLayout: State<TextLayoutResult?>
) {
    val hoveredCodeBox by remember(pageMouse, sectionId, preview) {
        derivedStateOf { hoveredCodeBoxOf(pageMouse.topIn(sectionId), preview, textLayout.value) }
    }
    val codeBox = hoveredCodeBox ?: return
    Box(
        Modifier.align(Alignment.TopEnd).offset {
            val distancePastText = (buttonSize - iconSize) / 2
            val firstTextCenter = textLayout.value?.let { layout -> layout.letterMiddleOf(layout.lineAt(codeBox.firstTextOffset)) } ?: 0f
            IntOffset(distancePastText.roundToPx(), (firstTextCenter - buttonSize.toPx() / 2).roundToInt())
        }
    ) {
        val colorScheme = MaterialTheme.colorScheme
        CopyIconButton(codeBox.code, codeBoxColorFor(codeBox.place, colorScheme.background, colorScheme.surface))
    }
}

/** Copies the code when clicked and shows a tick for a moment. */
@Composable
private fun CopyIconButton(code: String, backgroundColor: Color) {
    val clipboardManager = LocalClipboardManager.current
    var copyCount by remember { mutableIntStateOf(0) }
    var showsTick by remember(code) { mutableStateOf(false) }
    // Turns the tick back into the copy icon a moment after the last click.
    LaunchedEffect(copyCount) {
        delay(COPIED_TICK_MILLIS)
        showsTick = false
    }
    val label = stringResource(if (showsTick) Res.string.editor_code_copied else Res.string.editor_code_copy)
    IconTooltip(text = label) {
        Box(
            modifier = Modifier
                .size(buttonSize)
                .desktopPointerCursor(DesktopCursor.DEFAULT)
                .clip(buttonShape)
                .background(backgroundColor)
                .focusProperties { canFocus = false }
                .clickable(role = Role.Button) {
                    clipboardManager.setText(AnnotatedString(code))
                    showsTick = true
                    copyCount++
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(if (showsTick) Res.drawable.check else Res.drawable.copy),
                contentDescription = label,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

/** Finds the code box under the mouse, or returns null when there is none or it holds no code. */
private fun hoveredCodeBoxOf(
    mouseTop: Float?,
    preview: MarkdownPreview,
    textLayout: TextLayoutResult?
): PreviewDecoration.CodeBox? {
    if (mouseTop == null || textLayout == null || !textLayout.isUpToDateWith(preview)) return null
    return preview.decorations.filterIsInstance<PreviewDecoration.CodeBox>().firstOrNull { codeBox ->
        val isUnderMouse = mouseTop >= textLayout.topOf(codeBox.shownRange) && mouseTop < textLayout.bottomOf(codeBox.shownRange)
        isUnderMouse && codeBox.code.isNotEmpty()
    }
}
