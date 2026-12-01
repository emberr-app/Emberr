package com.emberr.presentation.whatsnew

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.BottomSheetShape
import com.emberr.presentation.shared.components.TopBarIconButton
import com.emberr.presentation.shared.components.customEmberrShadow
import com.emberr.presentation.shared.components.emberrBorder
import com.emberr.presentation.shared.components.emberrSoftBorderColor
import com.emberr.presentation.shared.components.orHighContrastLine
import com.emberr.presentation.shared.components.sheetCardColor
import com.emberr.presentation.shared.editor.formatting.shortcutHintForFormat
import com.emberr.presentation.shared.editor.slash.SlashMenuItemData
import com.emberr.presentation.shared.editor.text.BlockBackground
import com.emberr.presentation.shared.editor.text.blockBackgroundBottomRoom
import com.emberr.presentation.shared.editor.text.blockBackgroundSideRoom
import com.emberr.presentation.shared.editor.text.blockBackgroundTopRoom
import com.emberr.presentation.shared.editor.text.drawBlockBackground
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
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import emberr.shared.generated.resources.common_back
import emberr.shared.generated.resources.note_options
import org.jetbrains.compose.resources.stringResource

private val UpdatePreviewShape = RoundedCornerShape(22.dp)
internal val UpdatePreviewNoteTopPadding = 20.dp
private val DesktopPreviewDrawnWidth = 960.dp
private val MobilePreviewDrawnWidth = 360.dp
private const val DESKTOP_PREVIEW_WIDTH_TO_HEIGHT_RATIO = 2f
internal const val MOBILE_PREVIEW_WIDTH_TO_HEIGHT_RATIO = 3f / 4f
private val KeyCapShape = RoundedCornerShape(8.dp)
private val KeyCapsStayShownAfterPress = 1400.milliseconds
internal val UpdatePreviewToolbarShape = RoundedCornerShape(12.dp)
private val KeyboardKeyShape = RoundedCornerShape(6.dp)
private val LightKeyboardColors = KeyboardColors(background = Color(0xFFE4E4E7), key = Color(0xFFFFFFFF))
private val DarkKeyboardColors = KeyboardColors(background = Color(0xFF1B1B1D), key = Color(0xFF3A3A3D))
private val KeyboardRowKeyCounts = listOf(10, 9, 7)
private val KeyboardHeight = 124.dp
internal val UpdatePreviewCaretBlinkDelay = 500.milliseconds
private const val SHOWN_TOOLBAR_ITEM_COUNT = 12
private const val UPDATE_PREVIEW_SCRIM_ALPHA = 0.32f
private const val SHEET_SCRIM_FADE_MILLIS = 220
private const val SHEET_SLIDE_IN_MILLIS = 260
private const val SHEET_SLIDE_OUT_MILLIS = 220
private val UpdatePreviewSheetSidePadding = 20.dp
private val UpdatePreviewMenuShape = RoundedCornerShape(18.dp)
internal val UpdatePreviewMenuGrowsFromTopStart = TransformOrigin(pivotFractionX = 0f, pivotFractionY = 0f)
internal val UpdatePreviewMenuGrowsFromTopEnd = TransformOrigin(pivotFractionX = 1f, pivotFractionY = 0f)
private const val DEFAULT_MENU_ANIMATION_MILLIS = 120
private val TextMenuShape = RoundedCornerShape(50)
private val ToastShape = RoundedCornerShape(50)
private val FormattingPreviewNoteMaxWidth = 520.dp
private val NoMenuAction: () -> Unit = {}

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
internal fun Modifier.updatePreviewSheetSurface(): Modifier = this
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
internal fun UpdatePreviewSheetHeader(title: String, subtitle: String? = null) {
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
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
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
    growsFrom: TransformOrigin = UpdatePreviewMenuGrowsFromTopStart,
    animationMillis: Int = DEFAULT_MENU_ANIMATION_MILLIS,
    verticalPadding: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    AnimatedVisibility(
        visible = isShown,
        enter = fadeIn(tween(animationMillis)) + scaleIn(tween(animationMillis), initialScale = 0.96f, transformOrigin = growsFrom),
        exit = fadeOut(tween(animationMillis)) + scaleOut(tween(animationMillis), targetScale = 0.96f, transformOrigin = growsFrom),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .width(width)
                .customEmberrShadow(UpdatePreviewMenuShape)
                .clip(UpdatePreviewMenuShape)
                .background(MaterialTheme.colorScheme.surface)
                .emberrBorder(UpdatePreviewMenuShape, color = emberrSoftBorderColor)
                .padding(horizontal = 6.dp, vertical = verticalPadding),
            content = content
        )
    }
}

@Composable
internal fun UpdatePreviewTextMenu(
    labels: List<StringResource>,
    pressedLabel: StringResource?,
    isShown: Boolean,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = isShown,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(180)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .customEmberrShadow(TextMenuShape)
                .clip(TextMenuShape)
                .background(MaterialTheme.colorScheme.surface)
                .emberrBorder(TextMenuShape)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            labels.forEach { label ->
                val isPressed = label == pressedLabel
                Text(
                    text = stringResource(label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(TextMenuShape)
                        .background(if (isPressed) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f) else Color.Transparent)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
internal fun UpdatePreviewToast(message: String, isShown: Boolean, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = isShown,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.inverseOnSurface,
            modifier = Modifier
                .background(MaterialTheme.colorScheme.inverseSurface, ToastShape)
                .padding(horizontal = 16.dp, vertical = 10.dp)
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
internal fun FormattingPreviewNote(title: String, lines: @Composable () -> Unit) {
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
                .then(if (isDesktopPlatform) Modifier.widthIn(max = FormattingPreviewNoteMaxWidth) else Modifier)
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
internal fun FormattingPreviewNoteLine(
    textBeforeAnchor: AnnotatedString,
    modifier: Modifier = Modifier,
    textAfterAnchor: String = "",
    background: BlockBackground? = null,
    showsCaret: Boolean = false,
    popupBelowAnchor: @Composable () -> Unit = {}
) {
    val isDarkTheme = LocalAppIsDark.current
    var anchorXPx by remember { mutableIntStateOf(0) }
    var lineHeightPx by remember { mutableIntStateOf(0) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawBlockBackground(background, isDarkTheme, startInset = 0.dp, endInset = 0.dp)
            .padding(horizontal = blockBackgroundSideRoom(background))
            .padding(top = blockBackgroundTopRoom(background), bottom = blockBackgroundBottomRoom(background))
            .padding(vertical = 3.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.onSizeChanged { size -> lineHeightPx = size.height }
        ) {
            Text(
                text = textBeforeAnchor,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.onSizeChanged { size -> anchorXPx = size.width }
            )
            if (textAfterAnchor.isNotEmpty()) {
                Text(
                    text = textAfterAnchor,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            if (showsCaret) {
                UpdatePreviewCaret(height = 22.dp)
            }
        }
        Box(
            modifier = Modifier.layout { measurable, _ ->
                val popup = measurable.measure(Constraints())
                layout(0, 0) { popup.place(anchorXPx, lineHeightPx + 4.dp.roundToPx()) }
            }
        ) {
            popupBelowAnchor()
        }
    }
}
