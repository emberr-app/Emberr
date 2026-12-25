// Follows the mouse over the page, so buttons can appear beside the text under it.
package com.emberr.presentation.markdownfile.gutter

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangedIgnoreConsumed
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.delay

private const val TYPING_PAUSE_BEFORE_BUTTONS_SHOW_MILLIS = 1000L

/** Holds how far down the text the mouse is, and that typing hides the buttons for a moment. */
class PageMouse {
    var top by mutableStateOf<Float?>(null)
    var isIgnoredWhileTyping by mutableStateOf(false)
    var typedChangeCount by mutableIntStateOf(0)
        private set

    /** The mouse position buttons should follow, or null when none should show. */
    val topWhileNotTyping: Float? get() = if (isIgnoredWhileTyping) null else top

    /** Hides the buttons until typing pauses or the mouse moves. */
    fun ignoreWhileTyping() {
        isIgnoredWhileTyping = true
        typedChangeCount++
    }
}

/** Remembers the mouse of one page. */
@Composable
fun rememberPageMouse(): PageMouse {
    val pageMouse = remember { PageMouse() }
    // Lets the buttons show again after a short typing pause.
    LaunchedEffect(pageMouse.typedChangeCount) {
        delay(TYPING_PAUSE_BEFORE_BUTTONS_SHOW_MILLIS)
        pageMouse.isIgnoredWhileTyping = false
    }
    return pageMouse
}

/** Records the mouse over the page, whose text starts below the given margin. */
fun Modifier.followsPageMouse(pageMouse: PageMouse, topMargin: Dp): Modifier =
    pointerInput(pageMouse, topMargin) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val mouse = event.changes.first()
                if (mouse.positionChangedIgnoreConsumed()) pageMouse.isIgnoredWhileTyping = false
                pageMouse.top = if (event.type == PointerEventType.Exit) null else mouse.position.y - topMargin.toPx()
            }
        }
    }
