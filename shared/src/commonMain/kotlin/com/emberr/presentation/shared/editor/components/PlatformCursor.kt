// Sets the mouse cursor shown over an element on desktop; does nothing on phones.
package com.emberr.presentation.shared.editor.components

import androidx.compose.ui.Modifier

/** The mouse cursors the app shows on desktop; DEFAULT is the system arrow. */
enum class DesktopCursor { DEFAULT, HAND, RESIZE_HORIZONTAL, RESIZE_VERTICAL }

/** Shows this cursor while the mouse is over the element, over its children's own cursors too when overrideDescendants is true. */
expect fun Modifier.desktopPointerCursor(
    cursor: DesktopCursor,
    overrideDescendants: Boolean = false
): Modifier
