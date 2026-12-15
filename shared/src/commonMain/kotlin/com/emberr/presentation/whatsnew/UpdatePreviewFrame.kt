package com.emberr.presentation.whatsnew

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import com.emberr.presentation.shared.components.visuals.EmberrPillShadowAmbientColor
import com.emberr.presentation.shared.components.visuals.EmberrPillShadowSpotColor
import com.emberr.presentation.shared.components.menus.MobileMenuShape
import com.emberr.presentation.shared.editor.move.AddBlockButtonWidth
import com.emberr.presentation.shared.editor.move.dragHandleIconColor
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.compositeOver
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
import com.emberr.presentation.shared.editor.formatting.shortcutHintForFormat
import com.emberr.presentation.shared.editor.slash.SlashMenuItemData
import com.emberr.presentation.shared.editor.toolbar.DefaultKeyboardToolbarItems
import com.emberr.presentation.shared.editor.toolbar.KeyboardToolbarItem
import com.emberr.presentation.shared.editor.toolbar.KeyboardToolbarItemIcon
import com.emberr.presentation.shared.editor.toolbar.ToolbarButton
import com.emberr.presentation.shared.editor.toolbar.ToolbarDivider
import com.emberr.ui.theme.LocalAppIsDark
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.chevron_left
import emberr.shared.generated.resources.editor_format_bold
import emberr.shared.generated.resources.editor_format_highlight
import emberr.shared.generated.resources.editor_format_italic
import emberr.shared.generated.resources.editor_format_strikethrough
import emberr.shared.generated.resources.editor_format_underline
import emberr.shared.generated.resources.ellipsis
import emberr.shared.generated.resources.format_bold
import emberr.shared.generated.resources.italic
import emberr.shared.generated.resources.keyboard
import emberr.shared.generated.resources.text_highlight
import emberr.shared.generated.resources.text_x
import emberr.shared.generated.resources.underline
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds
import org.jetbrains.compose.resources.painterResource
import emberr.shared.generated.resources.common_back
import emberr.shared.generated.resources.note_options
import org.jetbrains.compose.resources.stringResource

private val UpdatePreviewShape = RoundedCornerShape(22.dp)
internal val UpdatePreviewNoteTopPadding = 20.dp
private val DesktopPreviewDrawnWidth = 960.dp
private val MobilePreviewDrawnWidth = 360.dp
private const val DESKTOP_PREVIEW_WIDTH_TO_HEIGHT_RATIO = 2f
private const val MOBILE_PREVIEW_WIDTH_TO_HEIGHT_RATIO = 3f / 4f
private val KeyCapShape = RoundedCornerShape(8.dp)
private val KeyCapsStayShownAfterPress = 1400.milliseconds
internal val UpdatePreviewToolbarShape = RoundedCornerShape(12.dp)
private val KeyboardKeyShape = RoundedCornerShape(6.dp)
private val LightKeyboardColors = KeyboardColors(background = Color(0xFFE4E4E7), key = Color(0xFFFFFFFF))
private val DarkKeyboardColors = KeyboardColors(background = Color(0xFF1B1B1D), key = Color(0xFF3A3A3D))
private val KeyboardRowKeyCounts = listOf(10, 9, 7)
private val KeyboardHeight = 124.dp
private val UpdatePreviewCaretBlinkDelay = 500.milliseconds
private const val SHOWN_TOOLBAR_ITEM_COUNT = 12
private const val UPDATE_PREVIEW_SCRIM_ALPHA = 0.32f
private const val SHEET_SCRIM_FADE_MILLIS = 220
private const val SHEET_SLIDE_IN_MILLIS = 260
private const val SHEET_SLIDE_OUT_MILLIS = 220
private val UpdatePreviewSheetSidePadding = 20.dp
private val UpdatePreviewMenuShape = RoundedCornerShape(18.dp)
private val UpdatePreviewMenuGrowsFromTopStart = TransformOrigin(pivotFractionX = 0f, pivotFractionY = 0f)
private const val DEFAULT_MENU_ANIMATION_MILLIS = 120
private val UpdatePreviewNoteMaxWidth = 520.dp
private val NoMenuAction: () -> Unit = {}
private val UpdatePreviewMenuGrowsFromTopEnd = TransformOrigin(pivotFractionX = 1f, pivotFractionY = 0f)
private const val MOBILE_MENU_HIDDEN_SCALE = 0.92f
private val MobileMenuMinWidth = 220.dp
private val MobileMenuMaxWidth = 300.dp
private val AddIconEmptyEdge = 6.dp
internal val UpdatePreviewHandleCenterX = AddBlockButtonWidth - AddIconEmptyEdge + 12.dp
internal val UpdatePreviewDropLineThickness = 2.dp
internal const val UPDATE_PREVIEW_DRAGGED_COPY_ALPHA = 0.55f
internal const val UPDATE_PREVIEW_MOVED_BLOCK_ALPHA = 0.35f
private const val GUTTER_FADE_MILLIS = 150
private const val POINTER_FADE_MILLIS = 200
internal val UpdatePreviewTouchDotSize = 36.dp
private val PointerCanvasSize = 26.dp
private val PointerOutlineWidth = 2.dp
private val FingerLineWidth = 1.dp
private const val POINTER_EDGE_ROOM = 1.5f
private val ArrowPointerHotspot = Offset(POINTER_EDGE_ROOM, POINTER_EDGE_ROOM)
private val HandPointerHotspot = Offset(POINTER_EDGE_ROOM + 7.5f, POINTER_EDGE_ROOM)
private val PointerFillColor = Color.White
private val PointerOutlineColor = Color(0xFF1A1A1A)

private class KeyboardColors(val background: Color, val key: Color)

@Composable
internal fun UpdatePreviewFrame(content: @Composable BoxScope.() -> Unit) {
    val drawnWidth = if (isDesktopPlatform) DesktopPreviewDrawnWidth else MobilePreviewDrawnWidth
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

@Composable
private fun BoxScope.TouchBlocker() {
    Box(modifier = Modifier.matchParentSize().pointerInput(Unit) {})
}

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

@Composable
internal fun BoxScope.UpdatePreviewCornerKeyCaps(keys: List<String>, isShown: Boolean) {
    UpdatePreviewKeyCaps(
        keys = keys,
        isShown = isShown,
        modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(top = 12.dp, end = 14.dp)
    )
}

@Composable
private fun UpdatePreviewKeyCaps(keys: List<String>, isShown: Boolean, modifier: Modifier = Modifier) {
    var lastPressedKeys by remember { mutableStateOf(keys) }
    var isStayingAfterPress by remember { mutableStateOf(false) }

    LaunchedEffect(isShown, keys) {
        if (isShown) lastPressedKeys = keys
    }

    LaunchedEffect(isShown) {
        if (isShown) {
            isStayingAfterPress = true
        } else {
            delay(KeyCapsStayShownAfterPress)
            isStayingAfterPress = false
        }
    }

    val surfaceColor = MaterialTheme.colorScheme.surface
    val pressedColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f).compositeOver(surfaceColor)
    val keyBackground by animateColorAsState(
        targetValue = if (isShown) pressedColor else surfaceColor,
        animationSpec = tween(150),
        label = "key_cap_background"
    )

    AnimatedVisibility(
        visible = isShown || isStayingAfterPress,
        enter = fadeIn(tween(200)),
        exit = fadeOut(tween(300)),
        modifier = modifier
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (if (isShown) keys else lastPressedKeys).forEach { key ->
                Text(
                    text = key,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .clip(KeyCapShape)
                        .background(keyBackground)
                        .emberrBorder(KeyCapShape)
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
internal fun UpdatePreviewCaret(height: Dp, modifier: Modifier = Modifier) {
    var isCaretShown by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(UpdatePreviewCaretBlinkDelay)
            isCaretShown = !isCaretShown
        }
    }

    Box(
        modifier = modifier
            .padding(start = 1.dp)
            .width(1.5.dp)
            .height(height)
            .alpha(if (isCaretShown) 1f else 0f)
            .background(MaterialTheme.colorScheme.onBackground)
    )
}

@Composable
internal fun UpdatePreviewKeyboardToolbar(modifier: Modifier = Modifier) {
    val tint = MaterialTheme.colorScheme.primary

    Row(
        modifier = modifier
            .fillMaxWidth()
            .emberrBorder(UpdatePreviewToolbarShape)
            .customEmberrShadow(UpdatePreviewToolbarShape)
            .clip(UpdatePreviewToolbarShape)
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            DefaultKeyboardToolbarItems.take(SHOWN_TOOLBAR_ITEM_COUNT).forEach { item ->
                if (item == KeyboardToolbarItem.DIVIDER) {
                    ToolbarDivider(tint)
                } else {
                    ToolbarButton(onClick = {}) { KeyboardToolbarItemIcon(item, tint) }
                }
            }
        }
        ToolbarDivider(tint)
        ToolbarButton(onClick = {}) {
            Icon(painterResource(Res.drawable.keyboard), contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
internal fun UpdatePreviewKeyboard(modifier: Modifier = Modifier) {
    val keyboardColors = if (LocalAppIsDark.current) DarkKeyboardColors else LightKeyboardColors

    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(KeyboardHeight)
            .background(keyboardColors.background)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        KeyboardRowKeyCounts.forEach { keyCount ->
            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
            ) {
                repeat(keyCount) {
                    Box(
                        modifier = Modifier
                            .width(30.dp)
                            .fillMaxHeight()
                            .clip(KeyboardKeyShape)
                            .background(keyboardColors.key)
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .width(200.dp)
                    .fillMaxHeight()
                    .clip(KeyboardKeyShape)
                    .background(keyboardColors.key)
            )
        }
    }
}

@Composable
private fun Modifier.updatePreviewSheetSurface(): Modifier = this
    .clip(BottomSheetShape)
    .background(sheetCardColor())
    .emberrBorder(BottomSheetShape, color = emberrSoftBorderColor)

@Composable
internal fun BoxScope.UpdatePreviewBottomSheet(isShown: Boolean, content: @Composable ColumnScope.() -> Unit) {
    AnimatedVisibility(
        visible = isShown,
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
        Column(modifier = Modifier.fillMaxWidth().updatePreviewSheetSurface(), content = content)
    }
}

@Composable
internal fun UpdatePreviewSheetHeader(title: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = UpdatePreviewSheetSidePadding,
                    end = UpdatePreviewSheetSidePadding,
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
                modifier = Modifier.padding(horizontal = UpdatePreviewSheetSidePadding).padding(bottom = 12.dp),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f).orHighContrastLine()
            )
        }
    }
}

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
                .padding(horizontal = 6.dp),
            content = content
        )
    }
}

@Composable
internal fun formattingPreviewMenuItems(): List<SlashMenuItemData> = listOf(
    SlashMenuItemData(stringResource(Res.string.editor_format_bold), Res.drawable.format_bold, 13.dp, NoMenuAction)
        .copy(shortcutHint = shortcutHintForFormat("bold")),
    SlashMenuItemData(stringResource(Res.string.editor_format_italic), Res.drawable.italic, 13.dp, NoMenuAction)
        .copy(shortcutHint = shortcutHintForFormat("italic")),
    SlashMenuItemData(stringResource(Res.string.editor_format_underline), Res.drawable.underline, 15.dp, NoMenuAction)
        .copy(shortcutHint = shortcutHintForFormat("underline")),
    SlashMenuItemData(stringResource(Res.string.editor_format_strikethrough), Res.drawable.text_x, 15.dp, NoMenuAction)
        .copy(shortcutHint = shortcutHintForFormat("strike")),
    SlashMenuItemData(stringResource(Res.string.editor_format_highlight), Res.drawable.text_highlight, 19.dp, NoMenuAction)
        .copy(shortcutHint = shortcutHintForFormat("highlight"))
)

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

@Composable
internal fun UpdatePreviewNoteLine(text: AnnotatedString) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
    )
}

internal class UpdatePreviewPointerPosition {
    val x = Animatable(0f)
    val y = Animatable(0f)

    suspend fun snapTo(newX: Dp, newY: Dp) {
        x.snapTo(newX.value)
        y.snapTo(newY.value)
    }

    suspend fun moveTo(newX: Dp, newY: Dp, durationMillis: Int) {
        coroutineScope {
            launch { x.animateTo(newX.value, tween(durationMillis, easing = FastOutSlowInEasing)) }
            launch { y.animateTo(newY.value, tween(durationMillis, easing = FastOutSlowInEasing)) }
        }
    }
}

@Composable
internal fun UpdatePreviewBlockGutterButtons(isShown: Boolean, modifier: Modifier = Modifier) {
    val buttonsAlpha by animateFloatAsState(if (isShown) 1f else 0f, tween(GUTTER_FADE_MILLIS))
    val iconColor = dragHandleIconColor()

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .offset(x = -AddIconEmptyEdge)
            .graphicsLayer { alpha = buttonsAlpha }
    ) {
        Icon(
            imageVector = Icons.Default.Add,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(AddBlockButtonWidth)
        )
        Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Default.DragIndicator,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
internal fun UpdatePreviewDesktopPointer(position: UpdatePreviewPointerPosition, isShown: Boolean) {
    val pointerAlpha by animateFloatAsState(if (isShown) 1f else 0f, tween(POINTER_FADE_MILLIS))

    UpdatePreviewPointer(
        isHand = false,
        modifier = Modifier
            .offset(
                x = position.x.value.dp - ArrowPointerHotspot.x.dp,
                y = position.y.value.dp - ArrowPointerHotspot.y.dp
            )
            .graphicsLayer { alpha = pointerAlpha }
    )
}

internal fun updatePreviewPointerHotspot(isHand: Boolean): Offset =
    if (isHand) HandPointerHotspot else ArrowPointerHotspot

@Composable
internal fun UpdatePreviewPointer(isHand: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier.size(PointerCanvasSize)) {
        val unit = 1.dp.toPx()
        val pointerShape = if (isHand) handPointerPath(unit) else arrowPointerPath(unit)
        drawPath(pointerShape, PointerOutlineColor, style = Stroke(width = PointerOutlineWidth.toPx(), join = StrokeJoin.Round))
        drawPath(pointerShape, PointerFillColor)
        if (isHand) {
            handFingerGaps(unit).forEach { (gapStart, gapEnd) ->
                drawLine(PointerOutlineColor, gapStart, gapEnd, strokeWidth = FingerLineWidth.toPx())
            }
        }
    }
}

@Composable
internal fun UpdatePreviewTouchDot(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(UpdatePreviewTouchDotSize)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f), CircleShape)
            .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f), CircleShape)
    )
}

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

private fun handPointerPath(unit: Float): Path {
    val handParts = listOf(
        roundedRectPath(5.5f, 0f, 9.5f, 13f, 2f, unit),
        roundedRectPath(9.5f, 6.5f, 13f, 13f, 1.75f, unit),
        roundedRectPath(13f, 7.5f, 16.5f, 13.5f, 1.75f, unit),
        roundedRectPath(3f, 10f, 16.5f, 21.5f, 4f, unit),
        roundedRectPath(0f, 11f, 6f, 15.5f, 2.25f, unit)
    )
    return handParts.reduce { combined, part -> Path().apply { op(combined, part, PathOperation.Union) } }
}

private fun roundedRectPath(left: Float, top: Float, right: Float, bottom: Float, cornerRadius: Float, unit: Float): Path =
    Path().apply {
        addRoundRect(
            RoundRect(
                left = (left + POINTER_EDGE_ROOM) * unit,
                top = (top + POINTER_EDGE_ROOM) * unit,
                right = (right + POINTER_EDGE_ROOM) * unit,
                bottom = (bottom + POINTER_EDGE_ROOM) * unit,
                cornerRadius = CornerRadius(cornerRadius * unit)
            )
        )
    }

private fun handFingerGaps(unit: Float): List<Pair<Offset, Offset>> = listOf(
    Offset(9.5f, 8.5f) to Offset(9.5f, 12.5f),
    Offset(13f, 9.5f) to Offset(13f, 13f)
).map { (gapStart, gapEnd) ->
    (gapStart + Offset(POINTER_EDGE_ROOM, POINTER_EDGE_ROOM)) * unit to (gapEnd + Offset(POINTER_EDGE_ROOM, POINTER_EDGE_ROOM)) * unit
}
