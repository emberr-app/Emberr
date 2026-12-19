// The row, divider and section heading used by every desktop menu, plus the row and field padding that hand-built menu parts share with them.
package com.emberr.presentation.shared.components.menus

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.chevron_right
import org.jetbrains.compose.resources.painterResource
import com.emberr.presentation.shared.components.visuals.SelectedOptionBackground
import com.emberr.presentation.shared.components.visuals.highContrastBorder
import com.emberr.presentation.shared.components.visuals.orHighContrastLine

private val DESKTOP_OPTION_SHAPE = RoundedCornerShape(12.dp)
private val DESKTOP_OPTION_VERTICAL_SPACING = 1.dp
private val DESKTOP_OPTION_OUTER_HORIZONTAL_PADDING = 8.dp
private val DESKTOP_OPTION_INNER_HORIZONTAL_PADDING = 12.dp
private val DESKTOP_OPTION_INNER_VERTICAL_PADDING = 6.dp
private val DESKTOP_ICON_GAP = 12.dp
private val DESKTOP_TRAILING_GAP = 12.dp
private val DESKTOP_SELECTED_DOT_SIZE = 8.dp
private val DESKTOP_SUBMENU_CHEVRON_SIZE = 16.dp
private const val DESKTOP_HIGHLIGHTED_OPTION_ALPHA = 0.08f
private val DESKTOP_MENU_CONTENT_INSET = DESKTOP_OPTION_OUTER_HORIZONTAL_PADDING + DESKTOP_OPTION_INNER_HORIZONTAL_PADDING
private val DESKTOP_MENU_DIVIDER_VERTICAL_PADDING = 6.dp
private val DESKTOP_MENU_HEADING_TOP_PADDING = 8.dp
private val DESKTOP_MENU_HEADING_BOTTOM_PADDING = 4.dp
private const val DESKTOP_MENU_DIVIDER_ALPHA = 0.15f
private const val DESKTOP_MENU_HEADING_ALPHA = 0.6f

/** Space around a desktop menu row's highlight, for menu rows that are built by hand instead of with EmberrDesktopMenuOption. */
val EmberrDesktopMenuRowOuterPadding = PaddingValues(
    horizontal = DESKTOP_OPTION_OUTER_HORIZONTAL_PADDING,
    vertical = DESKTOP_OPTION_VERTICAL_SPACING
)

/** Space inside a desktop menu row's highlight, around its icon and label. */
val EmberrDesktopMenuRowInnerPadding = PaddingValues(
    horizontal = DESKTOP_OPTION_INNER_HORIZONTAL_PADDING,
    vertical = DESKTOP_OPTION_INNER_VERTICAL_PADDING
)

/** Padding around a field, form or picker in a desktop menu, so it lines up with the rows' highlights. */
val EmberrDesktopMenuFieldPadding = EmberrDesktopMenuRowOuterPadding

/** Lines up plain text in a desktop menu, such as a hint or an empty message, with the rows' labels. */
fun Modifier.desktopMenuTextPadding(): Modifier =
    padding(EmberrDesktopMenuRowOuterPadding).padding(EmberrDesktopMenuRowInnerPadding)

/** Shows one desktop menu row: optional icon, label and subtitle, a dot when selected, and an optional trailing part or submenu arrow. */
@Composable
fun EmberrDesktopMenuOption(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    subtitle: String? = null,
    icon: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    labelMaxLines: Int = 1,
    subtitleMaxLines: Int = 1,
    outerHorizontalPadding: Dp = DESKTOP_OPTION_OUTER_HORIZONTAL_PADDING,
    labelColor: Color? = null,
    labelFontFamily: FontFamily? = null,
    isHighlighted: Boolean = false,
    selectedBackgroundColor: Color? = null
) {
    val showsHighlight = isHighlighted || LocalRowSubmenuIsOpen.current
    val rowBackground = when {
        isSelected -> selectedBackgroundColor ?: SelectedOptionBackground
        showsHighlight -> MaterialTheme.colorScheme.onSurface.copy(alpha = DESKTOP_HIGHLIGHTED_OPTION_ALPHA)
        else -> Color.Transparent
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = outerHorizontalPadding,
                vertical = DESKTOP_OPTION_VERTICAL_SPACING
            )
            .clip(DESKTOP_OPTION_SHAPE)
            .then(if (isSelected) Modifier.highContrastBorder(DESKTOP_OPTION_SHAPE) else Modifier)
            .background(rowBackground)
            .clickable(onClick = onClick)
            .padding(EmberrDesktopMenuRowInnerPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            icon()
            Spacer(modifier = Modifier.width(DESKTOP_ICON_GAP))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Normal,
                fontFamily = labelFontFamily,
                color = labelColor ?: if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = labelMaxLines,
                overflow = TextOverflow.Ellipsis
            )

            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    maxLines = subtitleMaxLines,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (isSelected) {
            Spacer(modifier = Modifier.width(DESKTOP_TRAILING_GAP))
            Box(
                modifier = Modifier
                    .size(DESKTOP_SELECTED_DOT_SIZE)
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
            )
        }

        if (trailing != null) {
            Spacer(modifier = Modifier.width(DESKTOP_TRAILING_GAP))
            trailing()
        }

        if (LocalShowsSubmenuChevron.current) {
            Spacer(modifier = Modifier.width(DESKTOP_TRAILING_GAP))
            Icon(
                painter = painterResource(Res.drawable.chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(DESKTOP_SUBMENU_CHEVRON_SIZE)
            )
        }
    }
}

/** A thin line between groups of desktop menu rows, inset to where the rows' icons and labels start. */
@Composable
fun EmberrDesktopMenuDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = DESKTOP_MENU_CONTENT_INSET, vertical = DESKTOP_MENU_DIVIDER_VERTICAL_PADDING),
        color = MaterialTheme.colorScheme.outline.copy(alpha = DESKTOP_MENU_DIVIDER_ALPHA).orHighContrastLine()
    )
}

/** A small faded title above a group of desktop menu rows, starting where the rows' icons and labels start. */
@Composable
fun EmberrDesktopMenuSectionHeading(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = DESKTOP_MENU_HEADING_ALPHA),
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = DESKTOP_MENU_CONTENT_INSET,
                end = DESKTOP_MENU_CONTENT_INSET,
                top = DESKTOP_MENU_HEADING_TOP_PADDING,
                bottom = DESKTOP_MENU_HEADING_BOTTOM_PADDING
            )
    )
}
