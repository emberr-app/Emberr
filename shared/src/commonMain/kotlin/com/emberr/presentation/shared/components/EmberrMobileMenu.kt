package com.emberr.presentation.shared.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties

private val MobileMenuWidth = 220.dp
private val MobileMenuOptionMinHeight = 48.dp
private val MobileMenuGapFromTrigger = 6.dp
private val MobileMenuShadowPadding = 24.dp
private val MobileMenuWindowMargin = 12.dp
private val MobileMenuInnerPadding = 6.dp
private val MobileMenuOptionOuterHorizontalPadding = 2.dp
private val MobileMenuShape = RoundedCornerShape(18.dp)
private const val MobileMenuAppearMillis = 120
private const val MobileMenuScrimAlpha = 0.3f
private const val MobileMenuScrimFadeMillis = 150

@Stable
class MobileMenuAnchor {
    var triggerBounds by mutableStateOf(Rect.Zero)
    internal var areaCoordinates: LayoutCoordinates? = null

    internal fun recordTrigger(triggerCoordinates: LayoutCoordinates?) {
        val area = areaCoordinates?.takeIf { it.isAttached } ?: return
        val trigger = triggerCoordinates?.takeIf { it.isAttached } ?: return
        triggerBounds = area.localBoundingBoxOf(trigger, clipBounds = false)
    }
}

@Composable
fun rememberMobileMenuAnchor(): MobileMenuAnchor = remember { MobileMenuAnchor() }

@Stable
class MobileMenuScrimState {
    var isShown by mutableStateOf(false)
    var cutoutInWindow by mutableStateOf(Rect.Zero)
}

val LocalMobileMenuScrim = staticCompositionLocalOf<MobileMenuScrimState?> { null }

@Composable
fun MobileMenuScrim(state: MobileMenuScrimState) {
    val scrimAlpha by animateFloatAsState(
        targetValue = if (state.isShown) MobileMenuScrimAlpha else 0f,
        animationSpec = tween(MobileMenuScrimFadeMillis)
    )
    var scrimOriginInWindow by remember { mutableStateOf(Offset.Zero) }
    if (scrimAlpha == 0f) return

    Canvas(modifier = Modifier.fillMaxSize().onGloballyPositioned { scrimOriginInWindow = it.positionInWindow() }) {
        val cutout = state.cutoutInWindow.translate(-scrimOriginInWindow)
        val scrimWithCutout = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(Offset.Zero, size))
            addRoundRect(RoundRect(cutout, CornerRadius(cutout.height / 2)))
        }
        drawPath(scrimWithCutout, Color.Black.copy(alpha = scrimAlpha))
    }
}

fun Modifier.mobileMenuArea(anchor: MobileMenuAnchor): Modifier =
    onGloballyPositioned { anchor.areaCoordinates = it }

fun Modifier.mobileMenuTrigger(anchor: MobileMenuAnchor): Modifier = composed {
    var triggerCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    onGloballyPositioned { triggerCoordinates = it }
        .pointerInput(anchor) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                anchor.recordTrigger(triggerCoordinates)
            }
        }
}

@Composable
fun EmberrMobileMenu(
    anchor: MobileMenuAnchor,
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val density = LocalDensity.current
    val bounds = anchor.triggerBounds
    val triggerSize = with(density) { DpSize(bounds.width.toDp(), bounds.height.toDp()) }
    val positionProvider = remember(density) {
        with(density) {
            MobileMenuPositionProvider(
                gapPx = MobileMenuGapFromTrigger.roundToPx(),
                shadowPaddingPx = MobileMenuShadowPadding.roundToPx(),
                windowMarginPx = MobileMenuWindowMargin.roundToPx()
            )
        }
    }

    val scrim = LocalMobileMenuScrim.current
    var triggerBoundsInWindow by remember { mutableStateOf(Rect.Zero) }
    val menuVisibility = remember { MutableTransitionState(false) }
    menuVisibility.targetState = expanded

    if (scrim != null && expanded) {
        DisposableEffect(scrim, triggerBoundsInWindow) {
            scrim.cutoutInWindow = triggerBoundsInWindow
            scrim.isShown = true
            onDispose { scrim.isShown = false }
        }
    }

    Box(
        modifier = Modifier
            .offset { bounds.topLeft.round() }
            .size(triggerSize)
            .onGloballyPositioned { triggerBoundsInWindow = Rect(it.positionInWindow(), it.size.toSize()) }
    ) {
        if (menuVisibility.currentState || menuVisibility.targetState) {
            Popup(
                popupPositionProvider = positionProvider,
                onDismissRequest = onDismissRequest,
                properties = PopupProperties(focusable = true)
            ) {
                MobileMenuSurface(visibleState = menuVisibility, modifier = modifier, content = content)
            }
        }
    }
}

@Composable
private fun MobileMenuSurface(
    visibleState: MutableTransitionState<Boolean>,
    modifier: Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val blurSource = LocalEmberrBlurSource.current

    AnimatedVisibility(
        visibleState = visibleState,
        enter = fadeIn(tween(MobileMenuAppearMillis)) + scaleIn(tween(MobileMenuAppearMillis), initialScale = 0.92f),
        exit = fadeOut(tween(MobileMenuAppearMillis)) + scaleOut(tween(MobileMenuAppearMillis), targetScale = 0.92f)
    ) {
        Column(
            modifier = modifier
                .padding(MobileMenuShadowPadding)
                .width(MobileMenuWidth)
                .emberrBorder(MobileMenuShape)
                .customEmberrShadow(
                    shape = MobileMenuShape,
                    spotColor = EmberrPillShadowSpotColor,
                    ambientColor = EmberrPillShadowAmbientColor
                )
                .clip(MobileMenuShape)
                .then(
                    if (blurSource != null) Modifier.emberrBlur(blurSource, EmberrBlur.Regular)
                    else Modifier.background(MaterialTheme.colorScheme.background)
                )
                .padding(MobileMenuInnerPadding),
            content = content
        )
    }
}

private class MobileMenuPositionProvider(
    private val gapPx: Int,
    private val shadowPaddingPx: Int,
    private val windowMarginPx: Int
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val menuWidth = popupContentSize.width - shadowPaddingPx * 2
        val menuHeight = popupContentSize.height - shadowPaddingPx * 2

        val menuLeft = if (anchorBounds.left + menuWidth <= windowSize.width - windowMarginPx) {
            anchorBounds.left
        } else {
            (anchorBounds.right - menuWidth).coerceAtLeast(windowMarginPx)
        }

        val belowTop = anchorBounds.bottom + gapPx
        val aboveTop = anchorBounds.top - gapPx - menuHeight
        val menuTop = when {
            belowTop + menuHeight <= windowSize.height - windowMarginPx -> belowTop
            aboveTop >= windowMarginPx -> aboveTop
            else -> belowTop.coerceAtMost(windowSize.height - windowMarginPx - menuHeight).coerceAtLeast(windowMarginPx)
        }

        return IntOffset(menuLeft - shadowPaddingPx, menuTop - shadowPaddingPx)
    }
}

@Composable
fun EmberrMobileMenuOption(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    icon: (@Composable () -> Unit)? = null
) {
    EmberrDesktopMenuOption(
        label = label,
        onClick = onClick,
        modifier = modifier.heightIn(min = MobileMenuOptionMinHeight),
        isSelected = isSelected,
        icon = icon,
        outerHorizontalPadding = MobileMenuOptionOuterHorizontalPadding
    )
}
