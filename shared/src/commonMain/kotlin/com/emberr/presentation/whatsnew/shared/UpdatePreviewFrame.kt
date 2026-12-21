// Shared drawing parts for the What's New previews: the scaled frame, preview notes, sheets, menus and the pointer.
package com.emberr.presentation.whatsnew.shared

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import com.emberr.presentation.shared.components.visuals.EmberrPillShadowAmbientColor
import com.emberr.presentation.shared.components.visuals.EmberrPillShadowSpotColor
import com.emberr.presentation.shared.components.menus.LocalIsInsideDesktopMenu
import com.emberr.presentation.shared.components.menus.MobileMenuShape
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.sheets.BottomSheetShape
import com.emberr.presentation.shared.components.buttons.TopBarIconButton
import com.emberr.presentation.shared.components.visuals.customEmberrShadow
import com.emberr.presentation.shared.components.visuals.emberrBorder
import com.emberr.presentation.shared.components.visuals.emberrSoftBorderColor
import com.emberr.presentation.shared.components.visuals.orHighContrastLine
import com.emberr.presentation.shared.components.sheets.sheetCardColor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.chevron_left
import emberr.shared.generated.resources.ellipsis
import org.jetbrains.compose.resources.painterResource
import emberr.shared.generated.resources.common_back
import emberr.shared.generated.resources.note_options
import org.jetbrains.compose.resources.stringResource

private val UpdatePreviewShape = RoundedCornerShape(22.dp)
internal val UpdatePreviewNoteTopPadding = 20.dp
private val DesktopPreviewDrawnWidth = 960.dp
internal val UpdatePreviewCloseUpDrawnWidth = 720.dp
private val MobilePreviewDrawnWidth = 360.dp
private const val DESKTOP_PREVIEW_WIDTH_TO_HEIGHT_RATIO = 2f
private const val MOBILE_PREVIEW_WIDTH_TO_HEIGHT_RATIO = 3f / 4f
private const val UPDATE_PREVIEW_SCRIM_ALPHA = 0.32f
private const val SHEET_SCRIM_FADE_MILLIS = 220
private const val SHEET_SLIDE_IN_MILLIS = 260
private const val SHEET_SLIDE_OUT_MILLIS = 220
private val UpdatePreviewSheetSidePadding = 20.dp
private val UpdatePreviewSheetBottomPadding = 20.dp
private val UpdatePreviewMenuShape = RoundedCornerShape(18.dp)
private val UpdatePreviewMenuGrowsFromTopStart = TransformOrigin(pivotFractionX = 0f, pivotFractionY = 0f)
private const val DEFAULT_MENU_ANIMATION_MILLIS = 120
private val UpdatePreviewNoteMaxWidth = 520.dp
private val UpdatePreviewMenuGrowsFromTopEnd = TransformOrigin(pivotFractionX = 1f, pivotFractionY = 0f)
private const val MOBILE_MENU_HIDDEN_SCALE = 0.92f
private val MobileMenuMinWidth = 220.dp
private val MobileMenuMaxWidth = 300.dp
private const val POINTER_FADE_MILLIS = 200
internal val UpdatePreviewTouchDotSize = 36.dp
private val PointerCanvasSize = 26.dp
private val PointerOutlineWidth = 2.dp
private const val POINTER_EDGE_ROOM = 1.5f
private val ArrowPointerHotspot = Offset(POINTER_EDGE_ROOM, POINTER_EDGE_ROOM)
private val PointerFillColor = Color.White
private val PointerOutlineColor = Color(0xFF1A1A1A)

/** Draws a preview at a fixed width scaled to fit, inside a rounded bordered card that ignores touches; a smaller desktopDrawnWidth zooms a desktop preview in. */
@Composable
internal fun UpdatePreviewFrame(desktopDrawnWidth: Dp = DesktopPreviewDrawnWidth, content: @Composable BoxScope.() -> Unit) {
    val drawnWidth = if (isDesktopPlatform) desktopDrawnWidth else MobilePreviewDrawnWidth
    val widthToHeightRatio = if (isDesktopPlatform) DESKTOP_PREVIEW_WIDTH_TO_HEIGHT_RATIO else MOBILE_PREVIEW_WIDTH_TO_HEIGHT_RATIO

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val baseDensity = LocalDensity.current
        val drawingScale = maxWidth / drawnWidth
        val scaledDensity = remember(baseDensity, drawingScale) {
            Density(baseDensity.density * drawingScale, baseDensity.fontScale)
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(widthToHeightRatio)
                .clip(UpdatePreviewShape)
                .background(MaterialTheme.colorScheme.background)
                .emberrBorder(UpdatePreviewShape)
                .clearAndSetSemantics {}
        ) {
            CompositionLocalProvider(LocalDensity provides scaledDensity) {
                Box(modifier = Modifier.fillMaxSize(), content = content)
            }
            TouchBlocker()
        }
    }
}

/** Covers the preview so taps and clicks do nothing. */
@Composable
private fun BoxScope.TouchBlocker() {
    Box(modifier = Modifier.matchParentSize().pointerInput(Unit) {})
}

/** The note's back and options buttons along the top of a preview note. */
@Composable
internal fun UpdatePreviewNoteTopButtons(modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TopBarIconButton(
            icon = painterResource(Res.drawable.chevron_left),
            contentDescription = stringResource(Res.string.common_back),
            bgColor = MaterialTheme.colorScheme.background,
            tint = MaterialTheme.colorScheme.primary,
            onClick = {}
        )
        TopBarIconButton(
            icon = painterResource(Res.drawable.ellipsis),
            contentDescription = stringResource(Res.string.note_options),
            bgColor = MaterialTheme.colorScheme.background,
            tint = MaterialTheme.colorScheme.primary,
            onClick = {}
        )
    }
}

/** Gives a preview bottom sheet the app sheet's shape, color and border. */
@Composable
private fun Modifier.updatePreviewSheetSurface(): Modifier = this
    .clip(BottomSheetShape)
    .background(sheetCardColor())
    .emberrBorder(BottomSheetShape, color = emberrSoftBorderColor)

/** Slides a bottom sheet up while isShown is on, padded like the app's sheets, dimming the preview behind it unless dimsBehind is off. */
@Composable
internal fun BoxScope.UpdatePreviewBottomSheet(isShown: Boolean, dimsBehind: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    AnimatedVisibility(
        visible = isShown && dimsBehind,
        enter = fadeIn(tween(SHEET_SCRIM_FADE_MILLIS)),
        exit = fadeOut(tween(SHEET_SCRIM_FADE_MILLIS)),
        modifier = Modifier.matchParentSize()
    ) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = UPDATE_PREVIEW_SCRIM_ALPHA)))
    }
    AnimatedVisibility(
        visible = isShown,
        enter = slideInVertically(tween(SHEET_SLIDE_IN_MILLIS)) { fullHeight -> fullHeight },
        exit = slideOutVertically(tween(SHEET_SLIDE_OUT_MILLIS)) { fullHeight -> fullHeight },
        modifier = Modifier.align(Alignment.BottomCenter)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .updatePreviewSheetSurface()
                .padding(start = UpdatePreviewSheetSidePadding, end = UpdatePreviewSheetSidePadding, bottom = UpdatePreviewSheetBottomPadding),
            content = content
        )
    }
}

/** A preview sheet's bold title, with the line under it on phones. */
@Composable
internal fun UpdatePreviewSheetHeader(title: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    top = 28.dp,
                    bottom = if (isDesktopPlatform) 16.dp else 20.dp
                )
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        if (!isDesktopPlatform) {
            HorizontalDivider(
                modifier = Modifier.padding(bottom = 12.dp),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f).orHighContrastLine()
            )
        }
    }
}

/** Pops a desktop menu card in and out from its top-start corner, telling fields inside to draw as compact menu fields like the real desktop menu does. */
@Composable
internal fun UpdatePreviewPopupMenu(
    isShown: Boolean,
    width: Dp,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    AnimatedVisibility(
        visible = isShown,
        enter = fadeIn(tween(DEFAULT_MENU_ANIMATION_MILLIS)) + scaleIn(tween(DEFAULT_MENU_ANIMATION_MILLIS), initialScale = 0.96f, transformOrigin = UpdatePreviewMenuGrowsFromTopStart),
        exit = fadeOut(tween(DEFAULT_MENU_ANIMATION_MILLIS)) + scaleOut(tween(DEFAULT_MENU_ANIMATION_MILLIS), targetScale = 0.96f, transformOrigin = UpdatePreviewMenuGrowsFromTopStart),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .width(width)
                .customEmberrShadow(UpdatePreviewMenuShape)
                .clip(UpdatePreviewMenuShape)
                .background(MaterialTheme.colorScheme.surface)
                .emberrBorder(UpdatePreviewMenuShape, color = emberrSoftBorderColor)
                .padding(horizontal = 6.dp)
        ) {
            CompositionLocalProvider(LocalIsInsideDesktopMenu provides true) {
                content()
            }
        }
    }
}

/** A preview note: its top buttons, bold title and the lines below it. */
@Composable
internal fun UpdatePreviewNote(title: String, lines: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = UpdatePreviewNoteTopPadding)
    ) {
        UpdatePreviewNoteTopButtons(modifier = Modifier.padding(horizontal = 16.dp))
        Spacer(modifier = Modifier.height(18.dp))
        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .then(if (isDesktopPlatform) Modifier.widthIn(max = UpdatePreviewNoteMaxWidth) else Modifier)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(10.dp))
            lines()
        }
    }
}

/** One plain text line in a preview note. */
@Composable
internal fun UpdatePreviewNoteLine(text: AnnotatedString) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
    )
}

/** Where the preview pointer or finger is, in dp from the top-left of the box it moves in. */
internal class UpdatePreviewPointerPosition {
    val x = Animatable(0f)
    val y = Animatable(0f)

    /** Jumps to the point at once. */
    suspend fun snapTo(newX: Dp, newY: Dp) {
        x.snapTo(newX.value)
        y.snapTo(newY.value)
    }

    /** Glides to the point over durationMillis. */
    suspend fun moveTo(newX: Dp, newY: Dp, durationMillis: Int) {
        coroutineScope {
            // Moves across while the next launch moves down, so the pointer travels in a straight line.
            launch { x.animateTo(newX.value, tween(durationMillis, easing = FastOutSlowInEasing)) }
            // Moves down at the same time as the move across.
            launch { y.animateTo(newY.value, tween(durationMillis, easing = FastOutSlowInEasing)) }
        }
    }
}

/** The arrow pointer at the position, fading with isShown. */
@Composable
internal fun UpdatePreviewDesktopPointer(position: UpdatePreviewPointerPosition, isShown: Boolean) {
    val pointerAlpha by animateFloatAsState(if (isShown) 1f else 0f, tween(POINTER_FADE_MILLIS))

    UpdatePreviewPointer(
        modifier = Modifier
            .offset(
                x = position.x.value.dp - ArrowPointerHotspot.x.dp,
                y = position.y.value.dp - ArrowPointerHotspot.y.dp
            )
            .graphicsLayer { alpha = pointerAlpha }
    )
}

/** Draws the white arrow pointer with its dark outline. */
@Composable
private fun UpdatePreviewPointer(modifier: Modifier = Modifier) {
    Canvas(modifier.size(PointerCanvasSize)) {
        val pointerShape = arrowPointerPath(unit = 1.dp.toPx())
        drawPath(pointerShape, PointerOutlineColor, style = Stroke(width = PointerOutlineWidth.toPx(), join = StrokeJoin.Round))
        drawPath(pointerShape, PointerFillColor)
    }
}

/** The soft circle that stands for a finger on phones. */
@Composable
internal fun UpdatePreviewTouchDot(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(UpdatePreviewTouchDotSize)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f), CircleShape)
            .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f), CircleShape)
    )
}

/** Gives a preview phone menu the app menu's card look, growing in from its top-end corner as appearProgress rises. */
@Composable
internal fun Modifier.updatePreviewMobileMenuSurface(appearProgress: Float): Modifier = this
    .graphicsLayer {
        alpha = appearProgress
        val scale = MOBILE_MENU_HIDDEN_SCALE + (1f - MOBILE_MENU_HIDDEN_SCALE) * appearProgress
        scaleX = scale
        scaleY = scale
        transformOrigin = UpdatePreviewMenuGrowsFromTopEnd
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
    .background(MaterialTheme.colorScheme.background)

/** The outline of the arrow pointer. */
private fun arrowPointerPath(unit: Float): Path {
    val corners = listOf(
        Offset(0f, 0f),
        Offset(0f, 17f),
        Offset(4.2f, 13.2f),
        Offset(7f, 19.5f),
        Offset(9.6f, 18.4f),
        Offset(6.9f, 12.3f),
        Offset(12.2f, 12.3f)
    ).map { corner -> (corner + ArrowPointerHotspot) * unit }
    return Path().apply {
        moveTo(corners.first().x, corners.first().y)
        corners.drop(1).forEach { corner -> lineTo(corner.x, corner.y) }
        close()
    }
}
