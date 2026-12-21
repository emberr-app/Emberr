// A small menu for the What's New previews, drawn as the desktop menu on desktop and the phone menu on phones.
package com.emberr.presentation.whatsnew.shared

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuOption

private val MaterialMenuVerticalPadding = 8.dp
private val EmberrDesktopMenuVerticalPadding = 5.dp
private val DesktopMenuVerticalPadding = MaterialMenuVerticalPadding + EmberrDesktopMenuVerticalPadding
private val MobileMenuInnerPadding = 6.dp
private val DefaultDesktopMenuWidth = 240.dp
private val MenuWindowEdgeMargin = 8.dp
private const val MOBILE_MENU_APPEAR_MILLIS = 160

/** Pops a menu in and out at its place: the desktop menu card on desktop, the phone menu card on phones. */
@Composable
internal fun UpdatePreviewMenu(
    isShown: Boolean,
    modifier: Modifier = Modifier,
    desktopWidth: Dp = DefaultDesktopMenuWidth,
    content: @Composable ColumnScope.() -> Unit
) {
    if (isDesktopPlatform) {
        UpdatePreviewPopupMenu(isShown = isShown, width = desktopWidth, modifier = modifier) {
            Spacer(modifier = Modifier.height(DesktopMenuVerticalPadding))
            content()
            Spacer(modifier = Modifier.height(DesktopMenuVerticalPadding))
        }
        return
    }
    val appearProgress by animateFloatAsState(if (isShown) 1f else 0f, tween(MOBILE_MENU_APPEAR_MILLIS))
    if (appearProgress > 0f) {
        Column(
            modifier = modifier
                .updatePreviewMobileMenuSurface(appearProgress)
                .padding(MobileMenuInnerPadding),
            content = content
        )
    }
}

/** One menu row with an optional icon and trailing part, highlighted while the pointer or finger is on it. */
@Composable
internal fun UpdatePreviewMenuRow(
    label: String,
    isHighlighted: Boolean,
    icon: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    labelColor: Color? = null
) {
    if (isDesktopPlatform) {
        EmberrDesktopMenuOption(label = label, onClick = {}, isHighlighted = isHighlighted, icon = icon, trailing = trailing, labelColor = labelColor)
    } else {
        EmberrMobileMenuOption(label = label, onClick = {}, isHighlighted = isHighlighted, icon = icon, trailing = trailing, labelColor = labelColor)
    }
}

/** Places a menu with its top-left corner at the anchor, moved up or left just enough to stay inside the scene, as real menus do near the window's edge. */
internal fun Modifier.updatePreviewMenuPlacedToFit(anchor: DpOffset): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(Constraints())
    val edgeMargin = MenuWindowEdgeMargin.roundToPx()
    val largestX = (constraints.maxWidth - placeable.width - edgeMargin).coerceAtLeast(0)
    val largestY = (constraints.maxHeight - placeable.height - edgeMargin).coerceAtLeast(0)
    layout(constraints.maxWidth, constraints.maxHeight) {
        placeable.place(anchor.x.roundToPx().coerceAtMost(largestX), anchor.y.roundToPx().coerceAtMost(largestY))
    }
}

/** Places a menu at anchorX just under belowY, or ending just above aboveY when it would run past the scene's bottom, as dropdown menus flip near the window's edge. */
internal fun Modifier.updatePreviewMenuDroppedFrom(anchorX: Dp, belowY: Dp, aboveY: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(Constraints())
    val edgeMargin = MenuWindowEdgeMargin.roundToPx()
    val topWhenBelow = belowY.roundToPx()
    val fitsBelow = topWhenBelow + placeable.height + edgeMargin <= constraints.maxHeight
    val topWhenAbove = (aboveY.roundToPx() - placeable.height).coerceAtLeast(edgeMargin)
    layout(constraints.maxWidth, constraints.maxHeight) {
        placeable.place(anchorX.roundToPx(), if (fitsBelow) topWhenBelow else topWhenAbove)
    }
}
