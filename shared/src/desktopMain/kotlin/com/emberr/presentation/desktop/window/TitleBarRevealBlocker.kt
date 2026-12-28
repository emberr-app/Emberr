// Keeps the hiding title bar from sliding over things you want to click near the top of the window.
package com.emberr.presentation.desktop.window

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent

/** Knows whether the mouse is over something the title bar should not slide over; elements can lie inside each other. */
class TitleBarRevealBlocker {
    private var hoveredElements by mutableStateOf(emptySet<Any>())
    val isPointerOverBlockingElement: Boolean get() = hoveredElements.isNotEmpty()

    /** Counts this element as being under the mouse. */
    fun onPointerEntered(element: Any) {
        hoveredElements = hoveredElements + element
    }

    /** Stops counting this element, also when it wasn't under the mouse. */
    fun onPointerLeft(element: Any) {
        hoveredElements = hoveredElements - element
    }
}

/** Gives the window content its blocker, or null when the title bar never hides. */
val LocalTitleBarRevealBlocker = staticCompositionLocalOf<TitleBarRevealBlocker?> { null }

/** While the mouse is over this element, only the very top edge of the window shows the title bar. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun Modifier.showTitleBarOnlyFromTopEdge(): Modifier {
    val blocker = LocalTitleBarRevealBlocker.current ?: return this
    val element = remember { Any() }
    // Lifts the block when the element goes away under the mouse.
    DisposableEffect(blocker) {
        onDispose { blocker.onPointerLeft(element) }
    }
    return this
        .onPointerEvent(PointerEventType.Enter) { blocker.onPointerEntered(element) }
        .onPointerEvent(PointerEventType.Exit) { blocker.onPointerLeft(element) }
}
