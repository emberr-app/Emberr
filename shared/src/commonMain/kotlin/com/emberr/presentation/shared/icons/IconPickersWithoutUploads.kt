// The icon pickers for things that can't use uploaded images, such as Callout 2 boxes: a desktop menu and a phone sheet.
package com.emberr.presentation.shared.icons

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private val DesktopIconMenuVerticalPadding = 4.dp

/** The desktop icon menu's content without an upload button; picking an icon hands back its saved text, and Remove hands back null. */
@Composable
internal fun DesktopIconMenuContentWithoutUploads(currentIcon: String?, onIconChange: (savedIcon: String?) -> Unit, onDismiss: () -> Unit) {
    Column(modifier = Modifier.width(DesktopIconMenuWidth).padding(vertical = DesktopIconMenuVerticalPadding)) {
        DesktopIconOptionsContent(
            noteIcon = currentIcon,
            onIconPicked = onIconChange,
            onUploadIcon = null,
            onRemoveIcon = { onIconChange(null) },
            onDismiss = onDismiss
        )
    }
}

/** The phone icon sheet without an upload button; picking an icon hands back its saved text, and the trash button hands back null. */
@Composable
internal fun PhoneIconSheetWithoutUploads(expanded: Boolean, currentIcon: String?, onDismiss: () -> Unit, onIconChange: (savedIcon: String?) -> Unit) {
    PhoneIconOptionsSheet(
        expanded = expanded,
        onDismiss = onDismiss,
        noteIcon = currentIcon,
        onIconPicked = onIconChange,
        onUploadClick = null,
        onRemoveIcon = { onIconChange(null) }
    )
}
