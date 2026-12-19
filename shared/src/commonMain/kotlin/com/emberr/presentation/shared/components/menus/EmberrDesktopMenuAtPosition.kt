// A desktop menu that opens at a clicked point, for right-click menus that have no row to open from.
package com.emberr.presentation.shared.components.menus

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

private val ClickMenuMinWidth = 160.dp
private val ClickMenuMaxWidth = 280.dp

/** Opens the shared desktop menu at a point inside the parent layout, such as where a right-click happened, even when the parent forces its size on children. */
@Composable
fun EmberrDesktopMenuAtPosition(
    position: IntOffset,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Box {
        Box(modifier = Modifier.offset { position }.size(0.dp)) {
            EmberrDesktopMenu(
                expanded = true,
                onDismissRequest = onDismissRequest,
                modifier = Modifier.widthIn(min = ClickMenuMinWidth, max = ClickMenuMaxWidth),
                content = content
            )
        }
    }
}
