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
import kotlinx.coroutines.delay

private const val TYPING_PAUSE_BEFORE_BUTTONS_SHOW_MILLIS = 1000L

/** A place over a section, counted from the section's top. */
private data class HoveredPlace(val sectionId: String, val top: Float)

/** Holds which section the mouse is over and how far down, and that typing hides the buttons for a moment. */
class PageMouse {
    private var hoveredPlace by mutableStateOf<HoveredPlace?>(null)
    var isIgnoredWhileTyping by mutableStateOf(false)
    var typedChangeCount by mutableIntStateOf(0)
        private set

    /** Gives the mouse position that a section's buttons should follow, or null when none should show there. */
    fun topIn(sectionId: String): Float? {
        val place = hoveredPlace ?: return null
        return if (isIgnoredWhileTyping || place.sectionId != sectionId) null else place.top
    }

    /** Takes over a mouse move inside a section. */
    fun moveTo(sectionId: String, top: Float) {
        hoveredPlace = HoveredPlace(sectionId, top)
    }

    /** Forgets the mouse when it leaves the section it was over. */
    fun leave(sectionId: String) {
        if (hoveredPlace?.sectionId == sectionId) hoveredPlace = null
    }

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

/** Records the mouse over a section and the margins beside it. */
fun Modifier.followsPageMouse(pageMouse: PageMouse, sectionId: String): Modifier =
    pointerInput(pageMouse, sectionId) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val mouse = event.changes.first()
                if (mouse.positionChangedIgnoreConsumed()) pageMouse.isIgnoredWhileTyping = false
                if (event.type == PointerEventType.Exit) {
                    pageMouse.leave(sectionId)
                } else {
                    pageMouse.moveTo(sectionId, mouse.position.y)
                }
            }
        }
    }
