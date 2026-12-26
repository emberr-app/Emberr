// The round button that stands in the top corner of a text file's page.
package com.emberr.presentation.markdownfile.pagebuttons

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import com.emberr.presentation.shared.components.buttons.TopBarIconButton
import dev.chrisbanes.haze.HazeState

/** Shows the button like the ones in a note's top bar; clicking it leaves the keyboard where it is. */
@Composable
fun PageButton(icon: Painter, description: String, tooltip: String, hazeState: HazeState, onClick: () -> Unit) {
    Box(Modifier.focusProperties { canFocus = false }) {
        TopBarIconButton(
            icon = icon,
            contentDescription = description,
            bgColor = Color.Transparent,
            tint = MaterialTheme.colorScheme.primary,
            hazeState = hazeState,
            tooltip = tooltip,
            onClick = onClick
        )
    }
}
