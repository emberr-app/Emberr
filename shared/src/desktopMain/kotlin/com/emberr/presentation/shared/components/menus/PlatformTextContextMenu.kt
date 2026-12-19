// The desktop right-click menu for text (cut, copy, paste, select all), drawn as the shared desktop menu.
package com.emberr.presentation.shared.components.menus

import androidx.compose.foundation.ContextMenuItem
import androidx.compose.foundation.ContextMenuRepresentation
import androidx.compose.foundation.ContextMenuState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalContextMenuRepresentation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.IntOffset

/** Shows a text field's right-click items in the shared desktop menu, opened where the click happened. */
@OptIn(ExperimentalFoundationApi::class)
private object EmberrContextMenuRepresentation : ContextMenuRepresentation {
    /** Draws the open right-click menu, or nothing while it is closed or has no items. */
    @Composable
    override fun Representation(state: ContextMenuState, items: () -> List<ContextMenuItem>) {
        val status = state.status
        if (status !is ContextMenuState.Status.Open) return

        val menuItems = items()
        if (menuItems.isEmpty()) return

        EmberrDesktopMenuAtPosition(
            position = IntOffset(status.rect.left.toInt(), status.rect.top.toInt()),
            onDismissRequest = { state.status = ContextMenuState.Status.Closed }
        ) {
            menuItems.forEach { item ->
                EmberrDesktopMenuOption(
                    label = item.label,
                    onClick = {
                        state.status = ContextMenuState.Status.Closed
                        item.onClick()
                    }
                )
            }
        }
    }
}

/** Makes every right-click text menu inside the content use Emberr's desktop menu. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
actual fun EmberrTextContextMenu(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalContextMenuRepresentation provides EmberrContextMenuRepresentation,
        content = content
    )
}
