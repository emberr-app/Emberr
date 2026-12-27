// Keeps the hiding title bar from sliding over things you want to click near the top of the window.
package com.emberr.presentation.desktop.window

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent

/** Knows whether the mouse is over something the title bar should not slide over. */
class TitleBarRevealBlocker {
    var isPointerOverBlockingElement by mutableStateOf(false)
}

/** Gives the window content its blocker, or null when the title bar never hides. */
val LocalTitleBarRevealBlocker = staticCompositionLocalOf<TitleBarRevealBlocker?> { null }

/** While the mouse is over this element, only the very top edge of the window shows the title bar. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun Modifier.showTitleBarOnlyFromTopEdge(): Modifier {
    val blocker = LocalTitleBarRevealBlocker.current ?: return this
    // Lifts the block when the element goes away under the mouse.
    DisposableEffect(blocker) {
        onDispose { blocker.isPointerOverBlockingElement = false }
    }
    return this
        .onPointerEvent(PointerEventType.Enter) { blocker.isPointerOverBlockingElement = true }
        .onPointerEvent(PointerEventType.Exit) { blocker.isPointerOverBlockingElement = false }
}
