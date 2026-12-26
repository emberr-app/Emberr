// The button in the corner of the page that changes between a Markdown file's preview and the text as it is written.
package com.emberr.presentation.markdownfile.previewswitch

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.emberr.presentation.markdownfile.MarkdownEditorActions
import com.emberr.presentation.markdownfile.sections.MarkdownFileState
import com.emberr.presentation.markdownfile.sections.scrollToLineAt
import com.emberr.presentation.shared.components.buttons.TopBarIconButton
import dev.chrisbanes.haze.HazeState
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.code
import emberr.shared.generated.resources.eye_open
import emberr.shared.generated.resources.textfile_show_as_plain_text
import emberr.shared.generated.resources.textfile_show_preview
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val FRAMES_UNTIL_PAGE_IS_REDRAWN = 2
private val shortestLineCountedAsVisible = 4.dp

/** Shows the round button with the name of what it changes to; clicking it leaves the keyboard where it is. */
@Composable
fun PreviewSwitchButton(state: MarkdownFileState, actions: MarkdownEditorActions, hazeState: HazeState, modifier: Modifier) {
    val switchPreview = rememberPreviewSwitch(state, actions)
    val label = stringResource(if (state.showsPreview) Res.string.textfile_show_as_plain_text else Res.string.textfile_show_preview)
    val icon = painterResource(if (state.showsPreview) Res.drawable.code else Res.drawable.eye_open)
    Box(modifier.focusProperties { canFocus = false }) {
        TopBarIconButton(
            icon = icon,
            contentDescription = label,
            bgColor = Color.Transparent,
            tint = MaterialTheme.colorScheme.primary,
            hazeState = hazeState,
            tooltip = label,
            onClick = switchPreview
        )
    }
}

/** Returns what changes the view and keeps the same text at the top of the page. */
@Composable
private fun rememberPreviewSwitch(state: MarkdownFileState, actions: MarkdownEditorActions): () -> Unit {
    val scope = rememberCoroutineScope()
    val latestActions by rememberUpdatedState(actions)
    val shortestVisiblePx = with(LocalDensity.current) { shortestLineCountedAsVisible.toPx() }
    return remember(state, scope, shortestVisiblePx) {
        {
            val positionAtTop = state.positionAtTopOfPage(shortestVisiblePx)
            val hadKeyboard = state.hasKeyboard
            state.switchPreview(positionAtTop)
            // Waits for the page to be drawn the other way, then scrolls to the exact line and gives the keyboard back.
            scope.launch {
                repeat(FRAMES_UNTIL_PAGE_IS_REDRAWN) { withFrameNanos {} }
                if (positionAtTop != null) state.scrollToLineAt(positionAtTop, distanceFromTop = 0f, isAnimated = false)
                returnKeyboard(state, latestActions, hadKeyboard)
            }
        }
    }
}

/** Gives the keyboard back to the cursor when it is on screen, and otherwise to the page, so undo works without scrolling away. */
private fun returnKeyboard(state: MarkdownFileState, actions: MarkdownEditorActions, hadKeyboard: Boolean) {
    if (hadKeyboard && state.isCursorOnPage()) {
        actions.moveCursorTo(state.value.selection.end)
    } else {
        state.pageFocus.requestFocus()
    }
}

/** Finds the text at the top of the page, skipping a line that hardly shows, or returns null when the page isn't scrolled. */
private fun MarkdownFileState.positionAtTopOfPage(shortestVisiblePx: Float): Int? {
    if (!listState.canScrollBackward) return null
    val page = pageCoordinates ?: return null
    val pointInFirstLine = page.localToWindow(Offset(x = 0f, y = shortestVisiblePx))
    val position = selectionAcrossSections.positionAt(pointInFirstLine, mustBeInsideBlock = false) ?: return null
    return filePositionOf(position)
}
