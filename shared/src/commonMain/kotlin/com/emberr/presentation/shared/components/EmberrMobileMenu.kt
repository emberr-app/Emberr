package com.emberr.presentation.shared.components

import com.emberr.ui.theme.LocalAppIsDark
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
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
import com.emberr.domain.util.system.triggerHapticFeedback
import com.emberr.ui.theme.PaperTextureBox
import com.emberr.domain.util.system.triggerTickHapticFeedback
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

private val MobileMenuMinWidth = 220.dp
private val MobileMenuMaxWidth = 300.dp
private val MobileMenuOptionMinHeight = 48.dp
private val MobileMenuGapFromTrigger = 6.dp
private val MobileMenuShadowPadding = 24.dp
private val MobileMenuWindowMargin = 16.dp
private val MobileSubmenuSideShift = 80.dp
private val MobileMenuInnerPadding = 6.dp
private val MobileMenuOptionOuterHorizontalPadding = 2.dp
internal val MobileMenuShape = RoundedCornerShape(18.dp)
private const val MobileMenuAppearMillis = 120
private const val MobileMenuScrimAlpha = 0.3f
private const val MobileMenuDarkScrimAlpha = 0.6f
internal const val MobileMenuScrimFadeMillis = 150
private const val MobileMenuHoldToOpenMillis = 250L
private const val MobileMenuHighlightFadeMillis = 90
private const val MobileMenuHighlightAlpha = 0.08f
private const val MobileMenuDisabledAlpha = 0.38f
private val MobileMenuHighlightInset = 2.dp
private val MobileMenuHighlightCornerRadius = 12.dp
private val MobileMenuHighlightSpring = spring<Float>(stiffness = Spring.StiffnessMedium)

object MobileMenuPressClaim {
    private var claimedPointer: PointerId? = null

    internal fun claim(pointer: PointerId) {
        claimedPointer = pointer
    }

    fun isClaimed(pointer: PointerId): Boolean = claimedPointer == pointer
}

enum class MobileMenuPlacement { Trigger, Finger, Highlight }

@Stable
class MobileMenuAnchor {
    var triggerBounds by mutableStateOf(Rect.Zero)
    internal var areaCoordinates: LayoutCoordinates? = null
    internal var openMenuDragSelection: MobileMenuDragSelection? = null
    internal var liftedTriggerLayer: GraphicsLayer? = null

    internal var touchPositionInArea by mutableStateOf<Offset?>(null)
    internal var triggerShape by mutableStateOf<Shape?>(null)
    internal var highlightCoordinates: LayoutCoordinates? = null
    internal var highlightShape: Shape? = null

    internal fun recordTrigger(triggerCoordinates: LayoutCoordinates?, touchPositionInTrigger: Offset, shape: Shape?) {
        val area = areaCoordinates?.takeIf { it.isAttached } ?: return
        val trigger = triggerCoordinates?.takeIf { it.isAttached } ?: return
        triggerBounds = area.localBoundingBoxOf(trigger, clipBounds = false)
        touchPositionInArea = area.localPositionOf(trigger, touchPositionInTrigger)
        triggerShape = shape
    }
}

@Composable
fun rememberMobileMenuAnchor(): MobileMenuAnchor = remember { MobileMenuAnchor() }

@Stable
class MobileMenuScrimState {
    var isShown by mutableStateOf(false)
    var isHeldByNextLayer by mutableStateOf(false)
    var cutoutInWindow by mutableStateOf(Rect.Zero)
    var cutoutShape by mutableStateOf<Shape?>(null)
    var liftedTrigger by mutableStateOf<GraphicsLayer?>(null)
}

val LocalMobileMenuScrim = staticCompositionLocalOf<MobileMenuScrimState?> { null }

@Composable
fun MobileMenuScrim(state: MobileMenuScrimState, modifier: Modifier = Modifier) {
    val shownScrimAlpha = mobileMenuScrimAlpha()
    val scrimAlpha by animateFloatAsState(
        targetValue = if (state.isShown || state.isHeldByNextLayer) shownScrimAlpha else 0f,
        animationSpec = tween(MobileMenuScrimFadeMillis)
    )
    val cutoutFill by animateFloatAsState(
        targetValue = if (state.isHeldByNextLayer && !state.isShown) 1f else 0f,
        animationSpec = tween(MobileMenuScrimFadeMillis)
    )
    var scrimOriginInWindow by remember { mutableStateOf(Offset.Zero) }
    if (scrimAlpha == 0f) return

    Canvas(modifier = modifier.fillMaxSize().onGloballyPositioned { scrimOriginInWindow = it.positionInWindow() }) {
        val cutout = state.cutoutInWindow.translate(-scrimOriginInWindow)
        val liftedTrigger = state.liftedTrigger
        if (liftedTrigger != null) {
            drawRect(Color.Black.copy(alpha = scrimAlpha))
            val liftedTriggerAlpha = 1f - cutoutFill
            translate(cutout.left, cutout.top) {
                if (liftedTriggerAlpha >= 1f) {
                    drawLayer(liftedTrigger)
                } else if (liftedTriggerAlpha > 0f) {
                    drawContext.canvas.saveLayer(Rect(Offset.Zero, cutout.size), Paint().apply { alpha = liftedTriggerAlpha })
                    drawLayer(liftedTrigger)
                    drawContext.canvas.restore()
                }
            }
        } else {
            val cutoutOutline = Path().apply {
                val shape = state.cutoutShape
                if (shape == null) {
                    addRoundRect(RoundRect(cutout, CornerRadius(cutout.height / 2)))
                } else {
                    addOutline(shape.createOutline(cutout.size, layoutDirection, this@Canvas))
                    translate(cutout.topLeft)
                }
            }
            val scrimWithCutout = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(Offset.Zero, size))
                addPath(cutoutOutline)
            }
            drawPath(scrimWithCutout, Color.Black.copy(alpha = scrimAlpha))
            if (cutoutFill > 0f) {
                drawPath(cutoutOutline, Color.Black.copy(alpha = scrimAlpha * cutoutFill))
            }
        }
    }
}

private fun Modifier.takesNoSpaceInParent(): Modifier = layout { measurable, _ ->
    val placeable = measurable.measure(Constraints())
    layout(0, 0) { placeable.place(0, 0) }
}

fun Modifier.mobileMenuArea(anchor: MobileMenuAnchor): Modifier =
    onGloballyPositioned { anchor.areaCoordinates = it }

fun Modifier.mobileMenuHighlight(anchor: MobileMenuAnchor, shape: Shape): Modifier = onGloballyPositioned { coordinates ->
    anchor.highlightCoordinates = coordinates
    anchor.highlightShape = shape
}

fun Modifier.mobileMenuTrigger(anchor: MobileMenuAnchor, cutoutShape: Shape? = null): Modifier = composed {
    var triggerCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    onGloballyPositioned { triggerCoordinates = it }
        .pointerInput(anchor, cutoutShape) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                anchor.recordTrigger(triggerCoordinates, down.position, cutoutShape)
            }
        }
}

fun Modifier.mobileMenuLiftedTrigger(anchor: MobileMenuAnchor): Modifier = composed {
    val triggerLayer = rememberGraphicsLayer()
    DisposableEffect(anchor, triggerLayer) {
        anchor.liftedTriggerLayer = triggerLayer
        onDispose { if (anchor.liftedTriggerLayer === triggerLayer) anchor.liftedTriggerLayer = null }
    }
    mobileMenuTrigger(anchor).drawWithContent {
        triggerLayer.record { this@drawWithContent.drawContent() }
        drawLayer(triggerLayer)
    }
}

fun Modifier.opensMobileMenuOnHold(
    anchor: MobileMenuAnchor,
    holdMillis: Long = MobileMenuHoldToOpenMillis,
    onOpen: () -> Unit
): Modifier = composed {
    val latestOnOpen by rememberUpdatedState(onOpen)
    var buttonCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    onGloballyPositioned { buttonCoordinates = it }
        .pointerInput(anchor, holdMillis) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val endedBeforeHold = withTimeoutOrNull(holdMillis) {
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed || change.isConsumed) break
                        if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                    }
                }
                if (endedBeforeHold != null) return@awaitEachGesture

                MobileMenuPressClaim.claim(down.id)
                triggerHapticFeedback()
                latestOnOpen()
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                    change.consume()
                    val positionOnScreen = buttonCoordinates?.takeIf { it.isAttached }?.localToScreen(change.position)
                    val openMenu = anchor.openMenuDragSelection
                    if (positionOnScreen != null) openMenu?.highlightOptionAtScreenPosition(positionOnScreen)
                    if (!change.pressed) {
                        openMenu?.selectHighlightedOption()
                        break
                    }
                }
            }
        }
}

@Composable
fun EmberrMobileMenu(
    anchor: MobileMenuAnchor,
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    dimsScreen: Boolean = true,
    fixedLeftShift: Dp = 0.dp,
    towardMoreSpaceShift: Dp = 0.dp,
    cutoutShape: Shape? = null,
    placement: MobileMenuPlacement = MobileMenuPlacement.Trigger,
    anchorVerticalInset: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val density = LocalDensity.current
    val bounds = anchor.triggerBounds
    val triggerSize = with(density) { DpSize(bounds.width.toDp(), bounds.height.toDp()) }
    val touchPositionInTrigger = anchor.touchPositionInArea
        ?.takeIf { placement == MobileMenuPlacement.Finger }
        ?.minus(bounds.topLeft)
    val highlightInTrigger = if (placement == MobileMenuPlacement.Highlight) {
        val highlight = anchor.highlightCoordinates?.takeIf { it.isAttached }
        val area = anchor.areaCoordinates?.takeIf { it.isAttached }
        if (highlight != null && area != null) area.localBoundingBoxOf(highlight, clipBounds = false).translate(-bounds.topLeft) else null
    } else {
        null
    }
    val positionProvider = remember(density, fixedLeftShift, towardMoreSpaceShift, placement) {
        with(density) {
            MobileMenuPositionProvider(
                gapPx = MobileMenuGapFromTrigger.roundToPx(),
                shadowPaddingPx = MobileMenuShadowPadding.roundToPx(),
                windowMarginPx = MobileMenuWindowMargin.roundToPx(),
                fixedLeftShiftPx = fixedLeftShift.roundToPx(),
                towardMoreSpaceShiftPx = towardMoreSpaceShift.roundToPx(),
                centersOnAnchor = placement == MobileMenuPlacement.Finger
            )
        }
    }

    val scrim = LocalMobileMenuScrim.current
    var triggerBoundsInWindow by remember { mutableStateOf(Rect.Zero) }
    val menuVisibility = remember { MutableTransitionState(false) }
    menuVisibility.targetState = expanded

    if (scrim != null && expanded && dimsScreen) {
        DisposableEffect(scrim, triggerBoundsInWindow, cutoutShape, anchor.triggerShape) {
            val highlight = anchor.highlightCoordinates?.takeIf { it.isAttached }
            scrim.cutoutInWindow = highlight?.let { Rect(it.positionInWindow(), it.size.toSize()) } ?: triggerBoundsInWindow
            scrim.cutoutShape = cutoutShape ?: (if (highlight != null) anchor.highlightShape else anchor.triggerShape)
            scrim.liftedTrigger = anchor.liftedTriggerLayer
            scrim.isShown = true
            onDispose { scrim.isShown = false }
        }
    }

    Box(
        modifier = Modifier
            .takesNoSpaceInParent()
            .offset { bounds.topLeft.round() }
            .size(triggerSize)
            .onGloballyPositioned { triggerBoundsInWindow = Rect(it.positionInWindow(), it.size.toSize()) }
    ) {
        if (menuVisibility.currentState || menuVisibility.targetState) {
            val menuPopup: @Composable () -> Unit = {
                Popup(
                    popupPositionProvider = positionProvider,
                    onDismissRequest = onDismissRequest,
                    properties = PopupProperties(focusable = true, clippingEnabled = false)
                ) {
                    MobileMenuSurface(anchor = anchor, visibleState = menuVisibility, modifier = modifier, content = content)
                }
            }
            when {
                highlightInTrigger != null -> {
                    Box(
                        modifier = Modifier
                            .offset { highlightInTrigger.topLeft.round() }
                            .size(with(density) { DpSize(highlightInTrigger.width.toDp(), highlightInTrigger.height.toDp()) })
                    ) { menuPopup() }
                }
                touchPositionInTrigger == null -> {
                    Box(modifier = Modifier.fillMaxSize().padding(vertical = anchorVerticalInset)) { menuPopup() }
                }
                else -> {
                    Box(modifier = Modifier.offset { touchPositionInTrigger.round() }.size(0.dp)) { menuPopup() }
                }
            }
        }
    }
}

@Composable
private fun MobileMenuSurface(
    anchor: MobileMenuAnchor,
    visibleState: MutableTransitionState<Boolean>,
    modifier: Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val blurSource = LocalEmberrBlurSource.current
    val dragSelection = remember { MobileMenuDragSelection() }
    val highlight = rememberMobileMenuHighlight(dragSelection)

    DisposableEffect(anchor, dragSelection) {
        anchor.openMenuDragSelection = dragSelection
        onDispose { if (anchor.openMenuDragSelection === dragSelection) anchor.openMenuDragSelection = null }
    }

    BoxWithConstraints {
        val menuMaxHeight = (maxHeight - MobileMenuShadowPadding * 2 - MobileMenuWindowMargin * 2).coerceAtLeast(MobileMenuOptionMinHeight)
        val menuScrollState = rememberScrollState()
        AnimatedVisibility(
            visibleState = visibleState,
            enter = fadeIn(tween(MobileMenuAppearMillis)) + scaleIn(tween(MobileMenuAppearMillis), initialScale = 0.92f),
            exit = fadeOut(tween(MobileMenuAppearMillis)) + scaleOut(tween(MobileMenuAppearMillis), targetScale = 0.92f)
        ) {
            PaperTextureBox(
                modifier = modifier
                    .padding(MobileMenuShadowPadding)
                    .width(IntrinsicSize.Max)
                    .widthIn(min = MobileMenuMinWidth, max = MobileMenuMaxWidth)
                    .heightIn(max = menuMaxHeight)
                    .onGloballyPositioned { dragSelection.menuCoordinates = it }
                    .selectsOptionsByDragging(dragSelection)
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
                    .drawsMobileMenuHighlight(highlight, mobileMenuHighlightColor())
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(menuScrollState, enabled = menuScrollState.maxValue > 0)
                        .padding(MobileMenuInnerPadding)
                ) {
                    CompositionLocalProvider(
                        LocalMobileMenuDragSelection provides dragSelection,
                        LocalIndication provides NoRippleIndicationNodeFactory
                    ) {
                        content()
                    }
                }
            }
        }
    }
}

@Composable
fun EmberrMobileMenuCard(
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val dragSelection = remember { MobileMenuDragSelection() }
    val highlight = rememberMobileMenuHighlight(dragSelection)
    val cardScrollState = rememberScrollState()
    Box(
        modifier = modifier
            .width(IntrinsicSize.Max)
            .widthIn(min = MobileMenuMinWidth, max = MobileMenuMaxWidth)
            .onGloballyPositioned { dragSelection.menuCoordinates = it }
            .selectsOptionsByDragging(dragSelection)
            .emberrBorder(MobileMenuShape)
            .clip(MobileMenuShape)
            .emberrBlur(hazeState, EmberrBlur.Regular)
            .drawsMobileMenuHighlight(highlight, mobileMenuHighlightColor())
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(cardScrollState, enabled = cardScrollState.maxValue > 0)
                .padding(MobileMenuInnerPadding)
        ) {
            CompositionLocalProvider(
                LocalMobileMenuDragSelection provides dragSelection,
                LocalIndication provides NoRippleIndicationNodeFactory
            ) {
                content()
            }
        }
    }
}

@Stable
private class MobileMenuHighlight {
    val top = Animatable(0f)
    val bottom = Animatable(0f)
    val opacity = Animatable(0f)
    var bounds by mutableStateOf(Rect.Zero)
}

@Composable
private fun rememberMobileMenuHighlight(dragSelection: MobileMenuDragSelection): MobileMenuHighlight {
    val highlight = remember { MobileMenuHighlight() }
    LaunchedEffect(dragSelection) {
        snapshotFlow { dragSelection.highlightedBounds }.collectLatest { bounds ->
            if (bounds == null) {
                highlight.opacity.animateTo(0f, tween(MobileMenuHighlightFadeMillis))
                return@collectLatest
            }
            highlight.bounds = bounds
            if (highlight.opacity.value == 0f) {
                highlight.top.snapTo(bounds.top)
                highlight.bottom.snapTo(bounds.bottom)
            }
            coroutineScope {
                launch { highlight.opacity.animateTo(1f, tween(MobileMenuHighlightFadeMillis)) }
                launch { highlight.top.animateTo(bounds.top, MobileMenuHighlightSpring) }
                launch { highlight.bottom.animateTo(bounds.bottom, MobileMenuHighlightSpring) }
            }
        }
    }
    return highlight
}

@Composable
private fun mobileMenuHighlightColor(): Color = MaterialTheme.colorScheme.onSurface.copy(alpha = MobileMenuHighlightAlpha)

@Composable
internal fun mobileMenuScrimAlpha(): Float = if (LocalAppIsDark.current) MobileMenuDarkScrimAlpha else MobileMenuScrimAlpha

private fun Modifier.drawsMobileMenuHighlight(highlight: MobileMenuHighlight, color: Color): Modifier = drawBehind {
    val opacity = highlight.opacity.value
    if (opacity > 0f) {
        val inset = MobileMenuHighlightInset.toPx()
        drawRoundRect(
            color = color.copy(alpha = color.alpha * opacity),
            topLeft = Offset(highlight.bounds.left + inset, highlight.top.value + inset),
            size = Size(highlight.bounds.width - inset * 2, highlight.bottom.value - highlight.top.value - inset * 2),
            cornerRadius = CornerRadius(MobileMenuHighlightCornerRadius.toPx())
        )
    }
}

@Stable
internal class MobileMenuDragSelection {
    private val optionCoordinates = mutableMapOf<Any, LayoutCoordinates>()
    private val optionClicks = mutableMapOf<Any, () -> Unit>()
    private var highlightedOption: Any? = null
    var menuCoordinates: LayoutCoordinates? = null
    var highlightedBounds by mutableStateOf<Rect?>(null)
        private set

    fun addOption(option: Any, onClick: () -> Unit) {
        optionClicks[option] = onClick
    }

    fun removeOption(option: Any) {
        optionClicks.remove(option)
        optionCoordinates.remove(option)
        if (highlightedOption == option) clearHighlight()
    }

    fun placeOption(option: Any, coordinates: LayoutCoordinates) {
        optionCoordinates[option] = coordinates
    }

    fun highlightOptionAt(positionInMenu: Offset, ticksOnChange: Boolean) {
        val menu = menuCoordinates?.takeIf { it.isAttached } ?: return
        val optionUnderFinger = optionCoordinates.entries.reversed().firstNotNullOfOrNull { (option, coordinates) ->
            if (!coordinates.isAttached) return@firstNotNullOfOrNull null
            val bounds = menu.localBoundingBoxOf(coordinates, clipBounds = false)
            if (bounds.contains(positionInMenu)) option to bounds else null
        }
        val option = optionUnderFinger?.first
        if (ticksOnChange && option != null && option != highlightedOption) triggerTickHapticFeedback()
        highlightedOption = option
        highlightedBounds = optionUnderFinger?.second
    }

    fun highlightOptionAtScreenPosition(positionOnScreen: Offset) {
        val menu = menuCoordinates?.takeIf { it.isAttached } ?: return
        highlightOptionAt(menu.screenToLocal(positionOnScreen), ticksOnChange = true)
    }

    fun clearHighlight() {
        highlightedOption = null
        highlightedBounds = null
    }

    fun selectHighlightedOption() {
        val option = highlightedOption ?: return
        clearHighlight()
        optionClicks[option]?.invoke()
    }
}

private val LocalMobileMenuDragSelection = staticCompositionLocalOf<MobileMenuDragSelection?> { null }

@Composable
internal fun isInsideMobileMenu(): Boolean = LocalMobileMenuDragSelection.current != null

private fun Modifier.selectsOptionsByDragging(dragSelection: MobileMenuDragSelection): Modifier =
    pointerInput(dragSelection) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            dragSelection.highlightOptionAt(down.position, ticksOnChange = false)
            var isDragging = false
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                if (change == null || change.isConsumed) {
                    dragSelection.clearHighlight()
                    break
                }
                if (!change.pressed) {
                    if (isDragging) {
                        change.consume()
                        dragSelection.selectHighlightedOption()
                    } else {
                        dragSelection.clearHighlight()
                    }
                    break
                }
                if (!isDragging && (change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                    isDragging = true
                }
                if (isDragging) {
                    change.consume()
                    dragSelection.highlightOptionAt(change.position, ticksOnChange = true)
                }
            }
        }
    }

private class MobileMenuPositionProvider(
    private val gapPx: Int,
    private val shadowPaddingPx: Int,
    private val windowMarginPx: Int,
    private val fixedLeftShiftPx: Int,
    private val towardMoreSpaceShiftPx: Int,
    private val centersOnAnchor: Boolean
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val menuWidth = popupContentSize.width - shadowPaddingPx * 2
        val menuHeight = popupContentSize.height - shadowPaddingPx * 2

        val alignedMenuLeft = when {
            centersOnAnchor -> (anchorBounds.left + anchorBounds.width / 2 - menuWidth / 2)
                .coerceAtMost(windowSize.width - windowMarginPx - menuWidth)
            anchorBounds.left + menuWidth <= windowSize.width - windowMarginPx -> anchorBounds.left
            else -> anchorBounds.right - menuWidth
        }
        val hasMoreSpaceOnRight = windowSize.width - anchorBounds.right > anchorBounds.left
        val sideShiftPx = if (hasMoreSpaceOnRight) -towardMoreSpaceShiftPx else towardMoreSpaceShiftPx
        val menuLeft = (alignedMenuLeft - fixedLeftShiftPx - sideShiftPx)
            .coerceAtMost(windowSize.width - windowMarginPx - menuWidth)
            .coerceAtLeast(windowMarginPx)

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
fun Modifier.mobileMenuDragOption(enabled: Boolean = true, onSelect: () -> Unit): Modifier {
    val dragSelection = LocalMobileMenuDragSelection.current
    if (dragSelection == null || !enabled) return this
    val option = remember { Any() }
    val latestOnSelect by rememberUpdatedState(onSelect)
    DisposableEffect(dragSelection) {
        dragSelection.addOption(option) { latestOnSelect() }
        onDispose { dragSelection.removeOption(option) }
    }
    return onGloballyPositioned { dragSelection.placeOption(option, it) }
}

@Composable
fun EmberrMobileMenuDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 4.dp, horizontal = 16.dp),
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f).orHighContrastLine()
    )
}

@Composable
fun EmberrMobileMenuOption(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    isHighlighted: Boolean = false,
    enabled: Boolean = true,
    labelColor: Color? = null,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    selectedBackgroundColor: Color? = null
) {
    EmberrDesktopMenuOption(
        label = label,
        onClick = if (enabled) onClick else ({}),
        modifier = modifier
            .heightIn(min = MobileMenuOptionMinHeight)
            .mobileMenuDragOption(enabled = enabled, onSelect = onClick),
        isSelected = isSelected,
        icon = icon,
        outerHorizontalPadding = MobileMenuOptionOuterHorizontalPadding,
        labelColor = if (enabled) labelColor else (labelColor ?: MaterialTheme.colorScheme.onSurface).copy(alpha = MobileMenuDisabledAlpha),
        isHighlighted = isHighlighted,
        subtitle = subtitle,
        trailing = trailing,
        selectedBackgroundColor = selectedBackgroundColor
    )
}

@Composable
fun EmberrMobileSubmenuOption(
    label: String,
    isOpen: Boolean,
    onOpen: () -> Unit,
    onClose: () -> Unit,
    icon: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val submenuAnchor = rememberMobileMenuAnchor()
    Box(modifier = Modifier.onSizeChanged { size -> submenuAnchor.triggerBounds = Rect(Offset.Zero, size.toSize()) }) {
        CompositionLocalProvider(LocalShowsSubmenuChevron provides true) {
            EmberrMobileMenuOption(label = label, onClick = onOpen, isHighlighted = isOpen, icon = icon)
        }
        EmberrMobileMenu(
            anchor = submenuAnchor,
            expanded = isOpen,
            onDismissRequest = onClose,
            dimsScreen = false,
            towardMoreSpaceShift = MobileSubmenuSideShift,
            content = content
        )
    }
}
