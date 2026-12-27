// Recognizes the mouse presses that open a linked note in a new tab.
package com.emberr.presentation.shared.editor.links

import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import com.emberr.domain.util.system.isDesktopPlatform

/** True for a middle click, and for a left click with Ctrl or Cmd held. */
internal val PointerEvent.asksForNewTab: Boolean
    get() {
        val isCommandPressed = keyboardModifiers.isCtrlPressed || keyboardModifiers.isMetaPressed
        return buttons.isTertiaryPressed || (buttons.isPrimaryPressed && isCommandPressed)
    }

/** Runs the action on a press that asks for a new tab, before a normal click can react to it. */
internal fun Modifier.opensNewTabOnPress(isEnabled: Boolean, onOpenInNewTab: () -> Unit): Modifier {
    if (!isDesktopPlatform || !isEnabled) return this
    return composed {
        val latestOnOpenInNewTab by rememberUpdatedState(onOpenInNewTab)
        pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.type != PointerEventType.Press || !event.asksForNewTab) continue
                    event.changes.forEach { change -> change.consume() }
                    latestOnOpenInNewTab()
                }
            }
        }
    }
}
