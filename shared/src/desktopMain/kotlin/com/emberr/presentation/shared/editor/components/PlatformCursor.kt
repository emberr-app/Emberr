// Sets the mouse cursor shown over an element on desktop through an AWT cursor.
package com.emberr.presentation.shared.editor.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import java.awt.Cursor

/** Shows this cursor while the mouse is over the element, over its children's own cursors too when overrideDescendants is true. */
actual fun Modifier.desktopPointerCursor(
    cursor: DesktopCursor,
    overrideDescendants: Boolean
): Modifier {
    val awtCursor = when (cursor) {
        DesktopCursor.DEFAULT -> Cursor(Cursor.DEFAULT_CURSOR)
        DesktopCursor.HAND -> Cursor(Cursor.HAND_CURSOR)
        DesktopCursor.RESIZE_HORIZONTAL -> Cursor(Cursor.E_RESIZE_CURSOR)
        DesktopCursor.RESIZE_VERTICAL -> Cursor(Cursor.N_RESIZE_CURSOR)
    }
    return this.pointerHoverIcon(PointerIcon(awtCursor), overrideDescendants)
}
