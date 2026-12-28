// The small rounded button that shows one setting of an event or to-do, and the pill that shows more settings.
package com.emberr.presentation.calendar.itemeditor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar_add_details
import emberr.shared.generated.resources.calendar_fewer_details
import emberr.shared.generated.resources.chevron_down
import emberr.shared.generated.resources.minus
import emberr.shared.generated.resources.plus
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val ChipShape = RoundedCornerShape(8.dp)
private val ChipHorizontalPadding = 10.dp
private val ChipVerticalPadding = 5.dp

/** A small rounded button used for each setting in the item editor, with an optional icon, color dot or leading content. */
@Composable
internal fun ItemEditorChip(
    label: String,
    onClick: (() -> Unit)?,
    icon: Painter? = null,
    dotColor: Color? = null,
    isSelected: Boolean = false,
    isEnabled: Boolean = true,
    opensMenu: Boolean = true,
    labelMaxLines: Int = 1,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null
) {
    val contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val containerColor = if (isSelected) MaterialTheme.colorScheme.primary else chipContainerColor()

    Row(
        modifier = modifier
            .alpha(if (isEnabled) 1f else 0.5f)
            .clip(ChipShape)
            .background(containerColor)
            .then(if (onClick != null) Modifier.clickable(enabled = isEnabled, onClick = onClick) else Modifier)
            .padding(horizontal = ChipHorizontalPadding, vertical = ChipVerticalPadding),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                painter = icon,
                contentDescription = null,
                tint = contentColor.copy(alpha = if (isSelected) 1f else 0.7f),
                modifier = Modifier.size(14.dp)
            )
        }
        if (dotColor != null) {
            ChoiceDot(dotColor)
        }
        if (leading != null) {
            leading()
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = labelMaxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (opensMenu) {
            Icon(
                painter = painterResource(Res.drawable.chevron_down),
                contentDescription = null,
                tint = contentColor.copy(alpha = 0.7f),
                modifier = Modifier.padding(start = 2.dp).size(14.dp)
            )
        }
    }
}

/** Returns the background color for editor chips, which differs between desktop and phone. */
@Composable
private fun chipContainerColor(): Color = when {
    isDesktopPlatform -> MaterialTheme.colorScheme.surfaceContainerHigh
    else -> MaterialTheme.colorScheme.surfaceVariant
}

/** The small plus or minus pill that shows or hides the extra item settings below it. */
@Composable
internal fun DetailsTogglePill(showsDetails: Boolean, onClick: () -> Unit) {
    val labelLineHeight = with(LocalDensity.current) { MaterialTheme.typography.labelSmall.lineHeight.toDp() }
    Box(
        modifier = Modifier
            .height(labelLineHeight + ChipVerticalPadding * 2)
            .clip(ChipShape)
            .background(chipContainerColor())
            .clickable(onClick = onClick)
            .padding(horizontal = ChipHorizontalPadding),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(if (showsDetails) Res.drawable.minus else Res.drawable.plus),
            contentDescription = if (showsDetails) stringResource(Res.string.calendar_fewer_details) else stringResource(Res.string.calendar_add_details),
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            modifier = Modifier.size(14.dp)
        )
    }
}

/** Draws a small colored circle, used for category colors in menus. */
@Composable
internal fun ChoiceDot(color: Color) {
    Box(modifier = Modifier.size(8.dp).background(color, CircleShape))
}
