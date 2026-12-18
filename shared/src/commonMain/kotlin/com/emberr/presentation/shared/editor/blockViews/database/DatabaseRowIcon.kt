// The small icon before a database row's title, and the size and tint that the database's inline icons share.
package com.emberr.presentation.shared.editor.blockViews.database

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.icons.NoteIconView
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.file_text
import org.jetbrains.compose.resources.painterResource

internal val DatabaseInlineIconSize = if (isDesktopPlatform) 18.dp else 16.dp
private const val DesktopInlineIconAlpha = 0.6f
private const val MobilePageIconAlpha = 0.6f

/** Returns the tint for small icons inside the database: a soft grey on desktop, and [mobileTint] on phones. */
@Composable
internal fun databaseInlineIconTint(mobileTint: Color): Color =
    if (isDesktopPlatform) MaterialTheme.colorScheme.onSurface.copy(alpha = DesktopInlineIconAlpha) else mobileTint

/** Shows a row's own icon at the size of [emojiStyle], or a page icon when the row has none. */
@Composable
internal fun DatabaseRowIcon(icon: String?, emojiStyle: TextStyle, modifier: Modifier = Modifier) {
    if (icon != null) {
        val customIconSize = with(LocalDensity.current) { emojiStyle.fontSize.toDp() }
        NoteIconView(savedIcon = icon, iconSize = customIconSize, modifier = modifier) { emoji ->
            Text(text = emoji, style = emojiStyle)
        }
    } else {
        Icon(
            painter = painterResource(Res.drawable.file_text),
            contentDescription = null,
            tint = databaseInlineIconTint(mobileTint = MaterialTheme.colorScheme.onSurface.copy(alpha = MobilePageIconAlpha)),
            modifier = modifier.size(DatabaseInlineIconSize)
        )
    }
}
