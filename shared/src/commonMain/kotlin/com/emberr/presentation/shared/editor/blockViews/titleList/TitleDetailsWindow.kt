// The window or sheet that shows a movie's or book's details, and its colors.
package com.emberr.presentation.shared.editor.blockViews.titleList

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheet
import com.emberr.presentation.shared.components.sheets.LocalDialogWindowTitleBar
import com.emberr.presentation.shared.components.dialogs.desktopDialogSize
import com.emberr.presentation.shared.components.dialogs.fullScreenDialogProperties
import com.emberr.ui.theme.LocalAppIsDark
import com.emberr.ui.theme.PaperTextureBox
import com.emberr.presentation.shared.editor.blockViews.movie.chipContainerColor

internal val DialogShape = RoundedCornerShape(24.dp)

/** The colors used throughout the details. */
internal data class DetailsColors(
    val text: Color,
    val secondaryText: Color,
    val panel: Color,
    val chipBackground: Color
)

/** Returns the details colors of the current theme. */
@Composable
internal fun detailsColors(): DetailsColors =
    DetailsColors(
        text = MaterialTheme.colorScheme.onSurface,
        secondaryText = MaterialTheme.colorScheme.outline,
        panel = if (LocalAppIsDark.current) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
        chipBackground = chipContainerColor()
    )

/** Shows a title's details in a centered window on desktop and in a bottom sheet on phones. */
@Composable
internal fun TitleDetailsWindow(
    onDismiss: () -> Unit,
    popups: @Composable () -> Unit = {},
    content: @Composable (onClose: () -> Unit) -> Unit
) {
    val dialogWindowTitleBar = LocalDialogWindowTitleBar.current

    if (isDesktopPlatform) {
        Dialog(
            onDismissRequest = onDismiss,
            properties = fullScreenDialogProperties()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    ),
                contentAlignment = Alignment.Center
            ) {
                dialogWindowTitleBar?.invoke()
                PaperTextureBox(
                    modifier = Modifier
                        .desktopDialogSize()
                        .safeDrawingPadding()
                        .clip(DialogShape)
                        .background(detailsBackgroundColor())
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                ) {
                    content(onDismiss)
                }
            }
            popups()
        }
    } else {
        EmberrBottomSheet(
            expanded = true,
            onDismiss = onDismiss,
            contentHorizontalPadding = 0.dp,
            scrollsContent = false
        ) { closeAnd ->
            content { closeAnd {} }
        }
        popups()
    }
}

/** Returns the color behind the details. */
@Composable
internal fun detailsBackgroundColor(): Color =
    if (LocalAppIsDark.current) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.background
