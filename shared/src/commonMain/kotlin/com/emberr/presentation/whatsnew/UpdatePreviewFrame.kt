package com.emberr.presentation.whatsnew

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.TopBarIconButton
import com.emberr.presentation.shared.components.customEmberrShadow
import com.emberr.presentation.shared.components.emberrBorder
import com.emberr.presentation.shared.editor.toolbar.DefaultKeyboardToolbarItems
import com.emberr.presentation.shared.editor.toolbar.KeyboardToolbarItem
import com.emberr.presentation.shared.editor.toolbar.KeyboardToolbarItemIcon
import com.emberr.presentation.shared.editor.toolbar.ToolbarButton
import com.emberr.presentation.shared.editor.toolbar.ToolbarDivider
import com.emberr.ui.theme.LocalAppIsDark
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.chevron_left
import emberr.shared.generated.resources.ellipsis
import emberr.shared.generated.resources.keyboard
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds
import org.jetbrains.compose.resources.painterResource
import emberr.shared.generated.resources.common_back
import emberr.shared.generated.resources.whatsnew_preview_options
import org.jetbrains.compose.resources.stringResource

internal val UpdatePreviewShape = RoundedCornerShape(22.dp)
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
private val CaretBlinkDelay = 500.milliseconds
private const val SHOWN_TOOLBAR_ITEM_COUNT = 12

private class KeyboardColors(val background: Color, val key: Color)

@Composable
internal fun UpdatePreviewFrame(
    fitsContentHeight: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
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
                .then(if (fitsContentHeight) Modifier else Modifier.aspectRatio(widthToHeightRatio))
                .clip(UpdatePreviewShape)
                .background(MaterialTheme.colorScheme.background)
                .emberrBorder(UpdatePreviewShape)
                .clearAndSetSemantics {}
        ) {
            CompositionLocalProvider(LocalDensity provides scaledDensity) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (fitsContentHeight) Modifier else Modifier.fillMaxHeight()),
                    content = content
                )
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
            contentDescription = stringResource(Res.string.whatsnew_preview_options),
            bgColor = MaterialTheme.colorScheme.background,
            tint = MaterialTheme.colorScheme.primary,
            onClick = {}
        )
    }
}

@Composable
internal fun UpdatePreviewKeyCaps(keys: List<String>, isShown: Boolean, modifier: Modifier = Modifier) {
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
            delay(CaretBlinkDelay)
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
