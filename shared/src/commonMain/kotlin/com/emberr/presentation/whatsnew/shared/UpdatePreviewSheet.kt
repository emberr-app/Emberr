// The sheet for the What's New previews: it slides up from the bottom on phones and stands in the middle on desktop.
package com.emberr.presentation.whatsnew.shared

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.sheets.BottomSheetShape
import com.emberr.presentation.shared.components.sheets.sheetCardColor
import com.emberr.presentation.shared.components.visuals.emberrBorder
import com.emberr.presentation.shared.components.visuals.emberrSoftBorderColor

private const val SCRIM_ALPHA = 0.32f
private const val SCRIM_FADE_MILLIS = 220
private const val SHEET_SLIDE_IN_MILLIS = 260
private const val SHEET_SLIDE_OUT_MILLIS = 220
private const val CARD_FADE_MILLIS = 180
private val SheetSidePadding = 20.dp
private val SheetBottomPadding = 20.dp
private val PhoneSheetTopGap = 24.dp
private val DesktopCardWidth = 480.dp
private val DesktopCardEdgeGap = 24.dp
private val DesktopCardShape = RoundedCornerShape(22.dp)

/** Shows a sheet like the app's own over the dimmed preview while isShown is on. */
@Composable
internal fun BoxScope.UpdatePreviewSheet(isShown: Boolean, content: @Composable ColumnScope.() -> Unit) {
    UpdatePreviewOverlay(isShown = isShown) {
        if (isDesktopPlatform) {
            SheetSurface(
                shape = DesktopCardShape,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.width(DesktopCardWidth),
                content = content
            )
        } else {
            SheetSurface(shape = BottomSheetShape, color = sheetCardColor(), modifier = Modifier.fillMaxWidth(), content = content)
        }
    }
}

/** Dims the preview and shows a card over it while isShown is on; the card draws its own surface. */
@Composable
internal fun BoxScope.UpdatePreviewOverlay(isShown: Boolean, card: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = isShown,
        enter = fadeIn(tween(SCRIM_FADE_MILLIS)),
        exit = fadeOut(tween(SCRIM_FADE_MILLIS)),
        modifier = Modifier.matchParentSize()
    ) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = SCRIM_ALPHA)))
    }
    if (isDesktopPlatform) DesktopCardPlace(isShown, card) else PhoneSheetPlace(isShown, card)
}

/** Slides the card up from the bottom; what doesn't fit is cut off, as when a real sheet can still scroll. */
@Composable
private fun BoxScope.PhoneSheetPlace(isShown: Boolean, card: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = isShown,
        enter = slideInVertically(tween(SHEET_SLIDE_IN_MILLIS)) { fullHeight -> fullHeight },
        exit = slideOutVertically(tween(SHEET_SLIDE_OUT_MILLIS)) { fullHeight -> fullHeight },
        modifier = Modifier.align(Alignment.BottomCenter).padding(top = UpdatePreviewStatusBarHeight + PhoneSheetTopGap)
    ) {
        card()
    }
}

/** Fades the card in, in the middle of the window; what doesn't fit is cut off, as when a real sheet can still scroll. */
@Composable
private fun BoxScope.DesktopCardPlace(isShown: Boolean, card: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = isShown,
        enter = fadeIn(tween(CARD_FADE_MILLIS)),
        exit = fadeOut(tween(CARD_FADE_MILLIS)),
        modifier = Modifier.align(Alignment.Center).padding(vertical = DesktopCardEdgeGap)
    ) {
        card()
    }
}

/** The sheet's card with its color, border and padding; its content keeps its full height. */
@Composable
private fun SheetSurface(shape: Shape, color: Color, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Box(modifier = modifier.clip(shape).background(color).emberrBorder(shape, color = emberrSoftBorderColor)) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState(), enabled = false)
                .padding(start = SheetSidePadding, end = SheetSidePadding, bottom = SheetBottomPadding),
            content = content
        )
    }
}
