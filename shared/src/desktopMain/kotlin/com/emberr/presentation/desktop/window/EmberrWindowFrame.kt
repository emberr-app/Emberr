// The custom window frame: rounded corners, shadow, resize edges and a title bar that can hide itself.
package com.emberr.presentation.desktop.window

import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Size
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
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import com.emberr.presentation.shared.components.visuals.EmberrShadowElevation
import com.emberr.presentation.shared.components.visuals.EmberrWindowShadow
import com.emberr.presentation.shared.components.sheets.LocalDialogWindowTitleBar
import com.emberr.ui.theme.PaperTextureBox

private val CloseHoverColor = Color(0xFFE04B4B)
private val TitleBarRevealBand = 22.dp

/** The strip at the window's top edge that always shows the title bar; it is as high as the free space above the tabs. */
private val TopEdgeRevealBand = 8.dp
private const val TitleBarRevealMillis = 150
private const val DoubleTapTimeoutMillis = 500L
private val DoubleTapSlop = 16.dp
private val DragThreshold = 4.dp
private val TitleBarEnterTransition = slideInVertically(tween(TitleBarRevealMillis)) { -it } +
    fadeIn(tween(TitleBarRevealMillis))
private val TitleBarExitTransition = slideOutVertically(tween(TitleBarRevealMillis)) { -it } +
    fadeOut(tween(TitleBarRevealMillis))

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

private val WindowFrameSize.windowButtonSize: Dp
    get() = if (this == WindowFrameSize.Compact) 22.dp else 26.dp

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

/** Draws the custom frame around a window's content, or only the content when the system draws the frame. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun WindowScope.EmberrWindowFrame(
    windowState: WindowState,
    isEnabled: Boolean,
    windowTitle: String,
    frameSize: WindowFrameSize = WindowFrameSize.Regular,
    autoHideTitleBar: Boolean = true,
    onCloseRequest: () -> Unit,
    content: @Composable () -> Unit
) {
    if (!isEnabled) {
        PaperTextureBox(modifier = Modifier.fillMaxSize(), propagateMinConstraints = true) {
            content()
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
                val titleBar: @Composable () -> Unit = {
                    EmberrTitleBar(
                        windowTitle = windowTitle,
                        frameSize = frameSize,
                        isMaximized = isMaximized,
                        onMinimize = { windowState.isMinimized = true },
                        onToggleMaximize = {
                            windowState.placement =
                                if (isMaximized) WindowPlacement.Floating else WindowPlacement.Maximized
                        },
                        onClose = onCloseRequest
                    )
                }

                if (!autoHideTitleBar) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        titleBar()
                        Box(modifier = Modifier.fillMaxSize()) { content() }
                    }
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

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun WindowScope.EmberrTitleBar(
    windowTitle: String,
    frameSize: WindowFrameSize,
    isMaximized: Boolean,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit
) {
    var previousTapTimeMillis by remember { mutableStateOf(0L) }
    var previousTapPosition by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(frameSize.titleBarHeight)
            .onPointerEvent(PointerEventType.Press) { event ->
                if (!event.buttons.isSecondaryPressed) return@onPointerEvent
                val mouseEvent = event.awtEventOrNull ?: return@onPointerEvent
                NativeWindowActions.showWindowMenu(
                    window = window,
                    screenX = mouseEvent.xOnScreen,
                    screenY = mouseEvent.yOnScreen
                )
            }
            .pointerInput(window) {
                val doubleTapSlopPx = DoubleTapSlop.toPx()
                val dragThresholdPx = DragThreshold.toPx()

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    val downMouseEvent = currentEvent.awtEventOrNull

                    val tapTimeMillis = downMouseEvent?.`when` ?: 0L
                    val isDoubleTap =
                        tapTimeMillis - previousTapTimeMillis <= DoubleTapTimeoutMillis &&
                            (down.position - previousTapPosition).getDistance() <= doubleTapSlopPx

                    if (isDoubleTap) {
                        previousTapTimeMillis = 0L
                        onToggleMaximize()
                        return@awaitEachGesture
                    }

                    previousTapTimeMillis = tapTimeMillis
                    previousTapPosition = down.position

                    while (true) {
                        val dragEvent = awaitPointerEvent()
                        val dragChange = dragEvent.changes.firstOrNull { it.id == down.id } ?: break
                        if (!dragChange.pressed) break
                        if ((dragChange.position - down.position).getDistance() <= dragThresholdPx) {
                            continue
                        }

                        val dragMouseEvent = dragEvent.awtEventOrNull
                        if (dragMouseEvent != null) {
                            previousTapTimeMillis = 0L
                            NativeWindowActions.beginMove(
                                window = window,
                                screenX = dragMouseEvent.xOnScreen,
                                screenY = dragMouseEvent.yOnScreen
                            )
                        }
                        break
                    }
                }
            }
    ) {
        val buttonLayout = remember { DesktopWindowButtonLayout.current }

        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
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
                modifier = Modifier.padding(horizontal = 8.dp).weight(1f)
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

@Composable
private fun WindowButton(
    frameSize: WindowFrameSize,
    onClick: () -> Unit,
    hoverColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
    drawGlyph: androidx.compose.ui.graphics.drawscope.DrawScope.(Color) -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isCloseButton = hoverColor == CloseHoverColor

    val backgroundColor = when {
        isHovered -> hoverColor
        else -> Color.Transparent
    }
    val glyphColor = when {
        isHovered && isCloseButton -> Color.White
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Box(
        modifier = Modifier
            .size(frameSize.windowButtonSize)
            .clip(RoundedCornerShape(percent = 50))
            .background(backgroundColor)
            .hoverable(interactionSource)
            .pointerInput(onClick) { detectTapGestures(onTap = { onClick() }) },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(10.dp)) { drawGlyph(glyphColor) }
    }
}

private fun DrawScope.drawMinimizeGlyph(color: Color) {
    drawLine(
        color = color,
        start = Offset(0f, size.height / 2f),
        end = Offset(size.width, size.height / 2f),
        strokeWidth = 1.4.dp.toPx(),
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawMaximizeGlyph(color: Color) {
    drawRect(color = color, style = Stroke(width = 1.4.dp.toPx()))
}

private fun DrawScope.drawRestoreGlyph(color: Color) {
    val inset = size.width * 0.25f
    val stroke = Stroke(width = 1.4.dp.toPx())
    drawRect(
        color = color,
        topLeft = Offset(inset, 0f),
        size = Size(size.width - inset, size.height - inset),
        style = stroke
    )
    drawRect(
        color = color,
        topLeft = Offset(0f, inset),
        size = Size(size.width - inset, size.height - inset),
        style = stroke
    )
}

private fun DrawScope.drawCloseGlyph(color: Color) {
    val stroke = 1.4.dp.toPx()
    drawLine(color, Offset(0f, 0f), Offset(size.width, size.height), stroke, StrokeCap.Round)
    drawLine(color, Offset(size.width, 0f), Offset(0f, size.height), stroke, StrokeCap.Round)
}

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

private fun DrawScope.drawWindowShadow(cornerRadius: Float, strength: Float) {
    drawBlurredRoundedRect(cornerRadius, EmberrWindowShadow.AmbientBlur, EmberrWindowShadow.AmbientDrop, EmberrWindowShadow.AmbientAlpha * strength)
    drawBlurredRoundedRect(cornerRadius, EmberrWindowShadow.ContactBlur, EmberrWindowShadow.ContactDrop, EmberrWindowShadow.ContactAlpha * strength)
}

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

@Composable
private fun WindowButtonGroup(
    buttons: List<WindowButtonKind>,
    frameSize: WindowFrameSize,
    isMaximized: Boolean,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit
) {
    if (buttons.isEmpty()) return

    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        buttons.forEach { button ->
            when (button) {
                WindowButtonKind.Minimize ->
                    WindowButton(frameSize = frameSize, onClick = onMinimize) { color -> drawMinimizeGlyph(color) }

                WindowButtonKind.Maximize ->
                    WindowButton(frameSize = frameSize, onClick = onToggleMaximize) { color ->
                        if (isMaximized) drawRestoreGlyph(color) else drawMaximizeGlyph(color)
                    }

                WindowButtonKind.Close ->
                    WindowButton(frameSize = frameSize, onClick = onClose, hoverColor = CloseHoverColor) { color ->
                        drawCloseGlyph(color)
                    }
            }
        }
    }
}
