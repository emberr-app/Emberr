// The custom window frame: rounded corners, shadow, resize edges and a title bar that can hide itself.
package com.emberr.presentation.desktop.window

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.awt.awtEventOrNull
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import java.awt.Cursor
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowScope
import androidx.compose.ui.window.WindowState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import com.emberr.presentation.shared.components.layout.LocalWindowButtonsHeight
import com.emberr.presentation.shared.components.visuals.EmberrShadowElevation
import com.emberr.presentation.shared.components.visuals.EmberrWindowShadow
import com.emberr.presentation.shared.components.sheets.LocalDialogWindowTitleBar
import com.emberr.ui.theme.PaperTextureBox

private val TitleBarRevealBand = 22.dp
private val TitleBarContentPadding = 8.dp

/** The strip at the window's top edge that always shows the title bar; it is a little thinner than the free space above the tabs. */
private val TopEdgeRevealBand = 8.dp
private const val TitleBarRevealMillis = 150
private val TitleBarEnterTransition = slideInVertically(tween(TitleBarRevealMillis)) { -it } +
    fadeIn(tween(TitleBarRevealMillis))
private val TitleBarExitTransition = slideOutVertically(tween(TitleBarRevealMillis)) { -it } +
    fadeOut(tween(TitleBarRevealMillis))

/** How big the frame is: Regular for the main window, Compact for sticky notes. */
enum class WindowFrameSize {
    Regular,
    Compact
}

private val WindowFrameSize.shadowMargin: Dp
    get() = if (this == WindowFrameSize.Compact) 10.dp else 18.dp

private val WindowFrameSize.cornerRadius: Dp
    get() = if (this == WindowFrameSize.Compact) 10.dp else 12.dp

private val WindowFrameSize.titleBarHeight: Dp
    get() = if (this == WindowFrameSize.Compact) 32.dp else 40.dp

private val WindowFrameSize.resizeBand: Dp
    get() = if (this == WindowFrameSize.Compact) 10.dp else 16.dp

/** Whether the hiding title bar shows: it comes from the top of the window, and stays until the mouse is below it. */
private fun shouldShowTitleBar(
    pointerY: Float,
    isShown: Boolean,
    isMouseButtonPressed: Boolean,
    isOverBlockingElement: Boolean,
    titleBarHeight: Float,
    revealBand: Float,
    topEdgeBand: Float
): Boolean {
    if (isShown) return pointerY <= titleBarHeight
    if (isMouseButtonPressed) return false
    val bandToReach = if (isOverBlockingElement) topEdgeBand else revealBand
    return pointerY <= bandToReach
}

/** Draws the custom frame around a window's content, or only the content when the system draws the frame; hasTopRowAtStart leaves out the title bar for content that shows WindowButtonsOverTopRow. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun WindowScope.EmberrWindowFrame(
    windowState: WindowState,
    isEnabled: Boolean,
    windowTitle: String,
    frameSize: WindowFrameSize = WindowFrameSize.Regular,
    autoHideTitleBar: Boolean = true,
    hasTopRowAtStart: Boolean = false,
    onCloseRequest: () -> Unit,
    content: @Composable () -> Unit
) {
    if (!isEnabled) {
        PaperTextureBox(modifier = Modifier.fillMaxSize(), propagateMinConstraints = true) {
            WindowsMergedTitleBar(hasTopRowAtStart = hasTopRowAtStart, content = content)
        }
        return
    }

    val isMaximized = windowState.placement == WindowPlacement.Maximized
    val frameShape: Shape = if (isMaximized) RectangleShape else RoundedCornerShape(frameSize.cornerRadius)

    val isWindowFocused = LocalWindowInfo.current.isWindowFocused
    val shadowStrength = if (isWindowFocused) 1f else EmberrWindowShadow.UnfocusedStrength
    val canResizeNatively = !isMaximized && NativeWindowActions.isAvailable

    // Hides the empty area that shows while the window is resized.
    LaunchedEffect(window) {
        NativeWindowActions.makeUncoveredAreaTransparentWhileResizing(window)
    }

    val invisibleBorderPx = with(LocalDensity.current) {
        if (isMaximized) 0 else frameSize.shadowMargin.roundToPx()
    }
    // Tells the system how wide the invisible border for the shadow is.
    LaunchedEffect(window, invisibleBorderPx) {
        NativeWindowActions.reportInvisibleBorderWidth(window, invisibleBorderPx)
    }

    val builtInResizeBand = when {
        isMaximized -> 0.dp
        NativeWindowActions.isAvailable -> 0.dp
        else -> frameSize.resizeBand
    }
    // Sets the width of Compose's own resize edges, which are off when the system resizes the window.
    LaunchedEffect(window, builtInResizeBand) {
        (window as? ComposeWindow)?.undecoratedResizerThickness = builtInResizeBand
    }

    var frameSizeInPixels by remember { mutableStateOf(IntSize.Zero) }
    var hoveredResizeEdge by remember { mutableStateOf<WindowResizeEdge?>(null) }
    var isTitleBarVisible by remember { mutableStateOf(false) }
    var isTopRowTheTitleBar by remember { mutableStateOf(hasTopRowAtStart) }
    val resizeBandPx = with(LocalDensity.current) { frameSize.resizeBand.toPx() }

    // Forgets the hovered edge when the window can't be resized.
    LaunchedEffect(canResizeNatively) {
        if (!canResizeNatively) hoveredResizeEdge = null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { frameSizeInPixels = it }
            .then(
                if (canResizeNatively) {
                    Modifier
                        .onPointerEvent(PointerEventType.Move) { event ->
                            hoveredResizeEdge = resizeEdgeAt(
                                position = event.changes.first().position,
                                frameSize = frameSizeInPixels,
                                bandWidth = resizeBandPx
                            )
                        }
                        .onPointerEvent(PointerEventType.Exit) { hoveredResizeEdge = null }
                        .onPointerEvent(PointerEventType.Press) { event ->
                            val edge = hoveredResizeEdge ?: return@onPointerEvent
                            val mouseEvent = event.awtEventOrNull ?: return@onPointerEvent
                            NativeWindowActions.beginResize(
                                window = window,
                                edge = edge,
                                screenX = mouseEvent.xOnScreen,
                                screenY = mouseEvent.yOnScreen
                            )
                        }
                        .pointerHoverIcon(cursorForResizeEdge(hoveredResizeEdge))
                } else {
                    Modifier
                }
            )
            .padding(if (isMaximized) 0.dp else frameSize.shadowMargin)
    ) {
        if (!isMaximized) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawWindowShadow(frameSize.cornerRadius.toPx(), shadowStrength)
            }
        }
        PaperTextureBox(modifier = Modifier.fillMaxSize().roundCornersWithoutEdgeBleed(frameShape), propagateMinConstraints = true) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background,
                shadowElevation = EmberrShadowElevation.None
            ) {
                val minimize: () -> Unit = { windowState.isMinimized = true }
                val toggleMaximize: () -> Unit = {
                    windowState.placement =
                        if (isMaximized) WindowPlacement.Floating else WindowPlacement.Maximized
                }
                val titleBar: @Composable () -> Unit = {
                    EmberrTitleBar(
                        windowTitle = windowTitle,
                        frameSize = frameSize,
                        isMaximized = isMaximized,
                        onMinimize = minimize,
                        onToggleMaximize = toggleMaximize,
                        onClose = onCloseRequest
                    )
                }

                if (!autoHideTitleBar) {
                    ContentWithFixedTitleBar(
                        isTopRowTheTitleBar = isTopRowTheTitleBar,
                        onTopRowReady = { isTopRowTheTitleBar = true },
                        isMaximized = isMaximized,
                        onMinimize = minimize,
                        onToggleMaximize = toggleMaximize,
                        onClose = onCloseRequest,
                        titleBar = titleBar,
                        content = content
                    )
                    return@Surface
                }

                val titleBarHeightPx = with(LocalDensity.current) { frameSize.titleBarHeight.toPx() }
                val revealBandPx = with(LocalDensity.current) { TitleBarRevealBand.toPx() }
                val topEdgeBandPx = with(LocalDensity.current) { TopEdgeRevealBand.toPx() }
                val titleBarRevealBlocker = remember { TitleBarRevealBlocker() }
                val titleBarAboveDialogs: @Composable () -> Unit = {
                    TitleBarAboveDialog(
                        frameSize = frameSize,
                        offsetPx = invisibleBorderPx,
                        widthPx = frameSizeInPixels.width - 2 * invisibleBorderPx,
                        shape = if (isMaximized) {
                            RectangleShape
                        } else {
                            RoundedCornerShape(topStart = frameSize.cornerRadius, topEnd = frameSize.cornerRadius)
                        },
                        titleBar = titleBar
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        // Runs after the content's own handlers, so the blocker already knows what the mouse is over.
                        .onPointerEvent(PointerEventType.Move, pass = PointerEventPass.Main) { event ->
                            isTitleBarVisible = shouldShowTitleBar(
                                pointerY = event.changes.first().position.y,
                                isShown = isTitleBarVisible,
                                isMouseButtonPressed = event.buttons.isPrimaryPressed,
                                isOverBlockingElement = titleBarRevealBlocker.isPointerOverBlockingElement,
                                titleBarHeight = titleBarHeightPx,
                                revealBand = revealBandPx,
                                topEdgeBand = topEdgeBandPx
                            )
                        }
                        .onPointerEvent(PointerEventType.Exit, pass = PointerEventPass.Initial) {
                            isTitleBarVisible = false
                        }
                ) {
                    CompositionLocalProvider(
                        LocalTitleBarRevealBlocker provides titleBarRevealBlocker,
                        LocalDialogWindowTitleBar provides titleBarAboveDialogs
                    ) {
                        content()
                    }

                    AnimatedVisibility(
                        visible = isTitleBarVisible,
                        modifier = Modifier.align(Alignment.TopCenter),
                        enter = TitleBarEnterTransition,
                        exit = TitleBarExitTransition
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = EmberrShadowElevation.Standard
                        ) {
                            titleBar()
                        }
                    }
                }
            }
        }
    }
}

/** Shows the content below a title bar that never hides, or lets the content's top row be the title bar. */
@Composable
private fun WindowScope.ContentWithFixedTitleBar(
    isTopRowTheTitleBar: Boolean,
    onTopRowReady: () -> Unit,
    isMaximized: Boolean,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
    titleBar: @Composable () -> Unit,
    content: @Composable () -> Unit
) {
    val topRowWindowButtons = remember(isMaximized, onClose) {
        topRowButtonsDrawnByEmberr(
            buttonLayout = DesktopWindowButtonLayout.current,
            isMaximized = isMaximized,
            onMinimize = onMinimize,
            onToggleMaximize = onToggleMaximize,
            onClose = onClose,
            removeTitleBar = onTopRowReady
        )
    }
    val topRowGestures = if (isTopRowTheTitleBar) {
        Modifier.actsAsTitleBar(window = window, stripHeight = WindowTopRowHeight, onToggleMaximize = onToggleMaximize)
    } else {
        Modifier
    }
    Column(modifier = Modifier.fillMaxSize()) {
        if (!isTopRowTheTitleBar) titleBar()
        Box(modifier = Modifier.fillMaxSize().then(topRowGestures)) {
            CompositionLocalProvider(
                LocalTopRowWindowButtons provides topRowWindowButtons,
                LocalWindowButtonsHeight provides if (isTopRowTheTitleBar) WindowTopRowHeight else 0.dp,
                content = content
            )
        }
    }
}

/** The hiding title bar for a dialog that covers the window; it comes down when the mouse reaches the top. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun TitleBarAboveDialog(
    frameSize: WindowFrameSize,
    offsetPx: Int,
    widthPx: Int,
    shape: Shape,
    titleBar: @Composable () -> Unit
) {
    val titleBarVisibility = remember { MutableTransitionState(false) }
    val isTitleBarOnScreen = titleBarVisibility.currentState || titleBarVisibility.targetState
    val positionProvider = remember(offsetPx) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize
            ): IntOffset = IntOffset(offsetPx, offsetPx)
        }
    }

    Popup(popupPositionProvider = positionProvider) {
        Box(
            modifier = Modifier
                .width(with(LocalDensity.current) { widthPx.toDp() })
                .height(if (isTitleBarOnScreen) frameSize.titleBarHeight else TitleBarRevealBand)
                .clip(shape)
                .onPointerEvent(PointerEventType.Enter) { titleBarVisibility.targetState = true }
                .onPointerEvent(PointerEventType.Exit) { titleBarVisibility.targetState = false }
        ) {
            AnimatedVisibility(
                visibleState = titleBarVisibility,
                enter = TitleBarEnterTransition,
                exit = TitleBarExitTransition
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = EmberrShadowElevation.Standard
                ) {
                    titleBar()
                }
            }
        }
    }
}

/** The title bar with the window's name between its buttons. */
@Composable
private fun WindowScope.EmberrTitleBar(
    windowTitle: String,
    frameSize: WindowFrameSize,
    isMaximized: Boolean,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(frameSize.titleBarHeight)
            .actsAsTitleBar(window = window, stripHeight = frameSize.titleBarHeight, onToggleMaximize = onToggleMaximize)
    ) {
        val buttonLayout = remember { DesktopWindowButtonLayout.current }

        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = TitleBarContentPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            WindowButtonGroup(
                buttons = buttonLayout.leadingButtons,
                frameSize = frameSize,
                isMaximized = isMaximized,
                onMinimize = onMinimize,
                onToggleMaximize = onToggleMaximize,
                onClose = onClose
            )
            Text(
                text = windowTitle,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = TitleBarContentPadding).weight(1f)
            )
            WindowButtonGroup(
                buttons = buttonLayout.trailingButtons,
                frameSize = frameSize,
                isMaximized = isMaximized,
                onMinimize = onMinimize,
                onToggleMaximize = onToggleMaximize,
                onClose = onClose
            )
        }
    }
}

/** Cuts the corners off the finished picture, so no background color shows along the rounded edge. */
private fun Modifier.roundCornersWithoutEdgeBleed(shape: Shape): Modifier =
    if (shape == RectangleShape) {
        this
    } else {
        graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithCache {
                val areaOutsideShape = Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRect(Rect(Offset.Zero, size))
                    addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache))
                }
                onDrawWithContent {
                    drawContent()
                    drawPath(areaOutsideShape, Color.Black, blendMode = BlendMode.DstOut)
                }
            }
    }

/** Draws a wide soft shadow and a tight one below the window; strength 1 is a focused window. */
private fun DrawScope.drawWindowShadow(cornerRadius: Float, strength: Float) {
    drawBlurredRoundedRect(cornerRadius, EmberrWindowShadow.AmbientBlur, EmberrWindowShadow.AmbientDrop, EmberrWindowShadow.AmbientAlpha * strength)
    drawBlurredRoundedRect(cornerRadius, EmberrWindowShadow.ContactBlur, EmberrWindowShadow.ContactDrop, EmberrWindowShadow.ContactAlpha * strength)
}

/** Draws one black blurred layer of the shadow, moved down by drop. */
private fun DrawScope.drawBlurredRoundedRect(
    cornerRadius: Float,
    blur: Dp,
    drop: Dp,
    alpha: Float
) {
    val paint = org.jetbrains.skia.Paint().apply {
        color = org.jetbrains.skia.Color.makeARGB((alpha * 255f).toInt(), 0, 0, 0)
        maskFilter = org.jetbrains.skia.MaskFilter.makeBlur(
            org.jetbrains.skia.FilterBlurMode.NORMAL,
            blur.toPx()
        )
    }
    val shadowRect = org.jetbrains.skia.RRect.makeXYWH(
        0f,
        drop.toPx(),
        size.width,
        size.height,
        cornerRadius
    )
    drawIntoCanvas { canvas -> canvas.nativeCanvas.drawRRect(shadowRect, paint) }
    paint.close()
}

/** The edge or corner within bandWidth of the mouse, or null when it is further inside. */
private fun resizeEdgeAt(position: Offset, frameSize: IntSize, bandWidth: Float): WindowResizeEdge? {
    if (frameSize.width <= 0 || frameSize.height <= 0) return null

    val isNearLeft = position.x <= bandWidth
    val isNearRight = position.x >= frameSize.width - bandWidth
    val isNearTop = position.y <= bandWidth
    val isNearBottom = position.y >= frameSize.height - bandWidth

    return when {
        isNearTop && isNearLeft -> WindowResizeEdge.TopLeft
        isNearTop && isNearRight -> WindowResizeEdge.TopRight
        isNearBottom && isNearLeft -> WindowResizeEdge.BottomLeft
        isNearBottom && isNearRight -> WindowResizeEdge.BottomRight
        isNearTop -> WindowResizeEdge.Top
        isNearBottom -> WindowResizeEdge.Bottom
        isNearLeft -> WindowResizeEdge.Left
        isNearRight -> WindowResizeEdge.Right
        else -> null
    }
}

/** The arrow cursor that shows which way this edge resizes; the normal cursor for null. */
private fun cursorForResizeEdge(edge: WindowResizeEdge?): PointerIcon {
    val cursorType = when (edge) {
        WindowResizeEdge.TopLeft -> Cursor.NW_RESIZE_CURSOR
        WindowResizeEdge.Top -> Cursor.N_RESIZE_CURSOR
        WindowResizeEdge.TopRight -> Cursor.NE_RESIZE_CURSOR
        WindowResizeEdge.Right -> Cursor.E_RESIZE_CURSOR
        WindowResizeEdge.BottomRight -> Cursor.SE_RESIZE_CURSOR
        WindowResizeEdge.Bottom -> Cursor.S_RESIZE_CURSOR
        WindowResizeEdge.BottomLeft -> Cursor.SW_RESIZE_CURSOR
        WindowResizeEdge.Left -> Cursor.W_RESIZE_CURSOR
        null -> Cursor.DEFAULT_CURSOR
    }
    return PointerIcon(Cursor(cursorType))
}
