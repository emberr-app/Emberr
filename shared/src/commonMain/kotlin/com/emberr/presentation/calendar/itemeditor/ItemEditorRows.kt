// The building blocks of the event and to-do sheet: rows with an icon and a value.
package com.emberr.presentation.calendar.itemeditor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.menus.MobileMenuAnchor
import com.emberr.presentation.shared.components.menus.mobileMenuArea
import com.emberr.presentation.shared.components.menus.opensMobileMenuOnHold
import com.emberr.presentation.shared.components.menus.rememberMobileMenuAnchor
import com.emberr.presentation.shared.components.visuals.orHighContrastLine
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.chevron_right
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

private val RowVerticalPadding = 11.dp
private val RowIconSize = 18.dp
internal val RowIconGap = 12.dp
private val RowChevronSize = 16.dp
private val CategoryDotSize = 10.dp
private val GroupDividerGap = 6.dp
private const val DIVIDER_ALPHA = 0.12f
private const val ROW_ICON_ALPHA = 0.55f
private const val ROW_CHEVRON_ALPHA = 0.4f
private const val EMPTY_VALUE_ALPHA = 0.6f
internal const val DISABLED_ROW_ALPHA = 0.5f
private const val MAX_VALUE_LINES = 3

/** The thin faded line used throughout the sheet, as wide as its content. */
@Composable
internal fun ItemDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = DIVIDER_ALPHA).orHighContrastLine(),
        modifier = modifier
    )
}

/** The line between two groups of rows, with a little space around it. */
@Composable
internal fun ItemGroupDivider() {
    ItemDivider(modifier = Modifier.padding(vertical = GroupDividerGap))
}

/** The height of one line of row text, which icons use to line up with the first line. */
@Composable
private fun rowLineHeight(): Dp = with(LocalDensity.current) { MaterialTheme.typography.bodyLarge.lineHeight.toDp() }

/** One row: a small icon or mark level with the first line of the content; screen readers read the description, if any, for the icon. */
@Composable
internal fun ItemIconRow(
    leading: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    iconDescription: String? = null,
    content: @Composable RowScope.() -> Unit
) {
    val iconSemantics = if (iconDescription != null) Modifier.semantics { contentDescription = iconDescription } else Modifier
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = RowVerticalPadding),
        horizontalArrangement = Arrangement.spacedBy(RowIconGap),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier.size(width = RowIconSize, height = rowLineHeight()).then(iconSemantics),
            contentAlignment = Alignment.Center
        ) {
            Box(modifier = Modifier.wrapContentWidth(unbounded = true)) { leading() }
        }
        content()
    }
}

/** The faded icon at the start of a row. */
@Composable
internal fun ItemRowIcon(icon: DrawableResource) {
    Icon(
        painter = painterResource(icon),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = ROW_ICON_ALPHA),
        modifier = Modifier.size(RowIconSize)
    )
}

/** A row that only shows a value. */
@Composable
internal fun ItemValueRow(iconDescription: String, value: String, leading: @Composable () -> Unit) {
    ItemIconRow(iconDescription = iconDescription, leading = leading) {
        ItemRowValue(value = value, isSet = true, modifier = Modifier.weight(1f))
    }
}

/** A row that opens a menu or picker under its value when tapped, or when held on phones; a value that is not set looks faded. */
@Composable
internal fun ItemMenuRow(
    iconDescription: String,
    value: String,
    isSet: Boolean,
    leading: @Composable () -> Unit,
    isEnabled: Boolean = true,
    menu: @Composable BoxScope.(anchor: MobileMenuAnchor, isOpen: Boolean, closeMenu: () -> Unit) -> Unit
) {
    var isMenuOpen by remember { mutableStateOf(false) }
    val menuAnchor = rememberMobileMenuAnchor()
    val longPressMillis = LocalViewConfiguration.current.longPressTimeoutMillis
    val opensOnHold = isEnabled && !isDesktopPlatform
    val holdModifier = if (opensOnHold) {
        Modifier.opensMobileMenuOnHold(menuAnchor, holdMillis = longPressMillis) { isMenuOpen = true }
    } else {
        Modifier
    }

    ItemIconRow(
        iconDescription = iconDescription,
        leading = leading,
        modifier = Modifier
            .alpha(if (isEnabled) 1f else DISABLED_ROW_ALPHA)
            .then(holdModifier)
            .clickable(enabled = isEnabled) { isMenuOpen = true }
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .mobileMenuArea(menuAnchor)
                .onSizeChanged { size -> menuAnchor.triggerBounds = Rect(Offset.Zero, size.toSize()) }
        ) {
            ItemRowValue(value = value, isSet = isSet)
            menu(menuAnchor, isMenuOpen) { isMenuOpen = false }
        }
        ItemRowChevron()
    }
}

/** The value text of a row, faded when nothing is set. */
@Composable
private fun ItemRowValue(value: String, isSet: Boolean, modifier: Modifier = Modifier) {
    Text(
        text = value,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isSet) 1f else EMPTY_VALUE_ALPHA),
        maxLines = MAX_VALUE_LINES,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

/** The small arrow at the end of a row that opens something, level with the first line. */
@Composable
internal fun ItemRowChevron() {
    Box(modifier = Modifier.height(rowLineHeight()), contentAlignment = Alignment.Center) {
        Icon(
            painter = painterResource(Res.drawable.chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = ROW_CHEVRON_ALPHA),
            modifier = Modifier.size(RowChevronSize)
        )
    }
}

/** Draws a small colored circle, used for category colors in rows and menus. */
@Composable
internal fun ChoiceDot(color: Color) {
    Box(modifier = Modifier.size(CategoryDotSize).background(color, CircleShape))
}
