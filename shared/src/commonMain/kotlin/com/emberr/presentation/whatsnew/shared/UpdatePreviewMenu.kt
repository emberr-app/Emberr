// A small menu for the What's New previews, drawn as the desktop menu on desktop and the phone menu on phones.
package com.emberr.presentation.whatsnew.shared

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.menus.LocalIsInsideDesktopMenu
import com.emberr.presentation.shared.components.menus.MobileMenuShape
import com.emberr.presentation.shared.components.visuals.EmberrBlur
import com.emberr.presentation.shared.components.visuals.EmberrPillShadowAmbientColor
import com.emberr.presentation.shared.components.visuals.EmberrPillShadowSpotColor
import com.emberr.presentation.shared.components.visuals.customEmberrShadow
import com.emberr.presentation.shared.components.visuals.emberrBlur
import com.emberr.presentation.shared.components.visuals.emberrBorder
import com.emberr.presentation.shared.components.visuals.emberrSoftBorderColor
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

private val MaterialMenuVerticalPadding = 8.dp
private val EmberrDesktopMenuVerticalPadding = 5.dp
private val DesktopMenuVerticalPadding = MaterialMenuVerticalPadding + EmberrDesktopMenuVerticalPadding
private val MobileMenuInnerPadding = 6.dp
private val DefaultDesktopMenuWidth = 240.dp
private val MenuWindowEdgeMargin = 8.dp
private const val MOBILE_MENU_APPEAR_MILLIS = 160
private const val DESKTOP_MENU_APPEAR_MILLIS = 120
private const val DESKTOP_MENU_HIDDEN_SCALE = 0.96f
private const val MOBILE_MENU_HIDDEN_SCALE = 0.92f
private val DesktopMenuShape = RoundedCornerShape(18.dp)
private val DesktopMenuSidePadding = 6.dp
private val MobileMenuMinWidth = 220.dp
private val MobileMenuMaxWidth = 300.dp
private val GrowsFromTopStart = TransformOrigin(pivotFractionX = 0f, pivotFractionY = 0f)
private val GrowsFromTopEnd = TransformOrigin(pivotFractionX = 1f, pivotFractionY = 0f)

/** Holds everything a preview menu opens over, so the menu can blur it; the menu itself must stay outside. */
@Composable
internal fun UpdatePreviewBehindMenu(blurSource: HazeState, content: @Composable BoxScope.() -> Unit) {
    Box(modifier = Modifier.fillMaxSize().hazeSource(blurSource), content = content)
}

/** Pops a menu in and out at its place with blurSource blurred behind it: the desktop menu card on desktop, the phone menu card on phones. */
@Composable
internal fun UpdatePreviewMenu(
    isShown: Boolean,
    blurSource: HazeState,
    modifier: Modifier = Modifier,
    desktopWidth: Dp = DefaultDesktopMenuWidth,
    content: @Composable ColumnScope.() -> Unit
) {
    if (isDesktopPlatform) {
        UpdatePreviewPopupMenu(isShown = isShown, blurSource = blurSource, width = desktopWidth, modifier = modifier) {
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
                .updatePreviewMobileMenuSurface(blurSource, appearProgress)
                .padding(MobileMenuInnerPadding),
            content = content
        )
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

/** Pops a desktop menu card in and out from its top-start corner, telling fields inside to draw as compact menu fields like the real desktop menu does. */
@Composable
private fun UpdatePreviewPopupMenu(
    isShown: Boolean,
    blurSource: HazeState,
    width: Dp,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    AnimatedVisibility(
        visible = isShown,
        enter = fadeIn(tween(DESKTOP_MENU_APPEAR_MILLIS)) + scaleIn(tween(DESKTOP_MENU_APPEAR_MILLIS), initialScale = DESKTOP_MENU_HIDDEN_SCALE, transformOrigin = GrowsFromTopStart),
        exit = fadeOut(tween(DESKTOP_MENU_APPEAR_MILLIS)) + scaleOut(tween(DESKTOP_MENU_APPEAR_MILLIS), targetScale = DESKTOP_MENU_HIDDEN_SCALE, transformOrigin = GrowsFromTopStart),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .width(width)
                .clip(DesktopMenuShape)
                .emberrBlur(blurSource, EmberrBlur.DesktopMenu)
                .emberrBorder(DesktopMenuShape, color = emberrSoftBorderColor)
                .padding(horizontal = DesktopMenuSidePadding)
        ) {
            CompositionLocalProvider(LocalIsInsideDesktopMenu provides true) {
                content()
            }
        }
    }
}

/** Gives a preview phone menu the app menu's card look, growing in from its top-end corner as appearProgress rises. */
@Composable
private fun Modifier.updatePreviewMobileMenuSurface(blurSource: HazeState, appearProgress: Float): Modifier = this
    .graphicsLayer {
        alpha = appearProgress
        val scale = MOBILE_MENU_HIDDEN_SCALE + (1f - MOBILE_MENU_HIDDEN_SCALE) * appearProgress
        scaleX = scale
        scaleY = scale
        transformOrigin = GrowsFromTopEnd
    }
    .width(IntrinsicSize.Max)
    .widthIn(min = MobileMenuMinWidth, max = MobileMenuMaxWidth)
    .emberrBorder(MobileMenuShape)
    .customEmberrShadow(
        shape = MobileMenuShape,
        spotColor = EmberrPillShadowSpotColor,
        ambientColor = EmberrPillShadowAmbientColor
    )
    .clip(MobileMenuShape)
    .emberrBlur(blurSource, EmberrBlur.MobileMenu)
