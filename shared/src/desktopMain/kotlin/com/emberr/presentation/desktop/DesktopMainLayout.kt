// Places the sidebar, top row, panes and AI panel in the desktop window.
package com.emberr.presentation.desktop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.emberr.presentation.desktop.window.showTitleBarOnlyFromTopEdge
import com.emberr.presentation.shared.components.visuals.EmberrBlur
import com.emberr.presentation.shared.components.visuals.drawEdgesInside
import com.emberr.presentation.shared.components.visuals.emberrBlur
import com.emberr.presentation.shared.components.visuals.emberrBorderColor
import com.emberr.presentation.shared.components.visuals.emberrBorderWidth
import com.emberr.presentation.shared.components.visuals.wholePixelLineWidth
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeSource
import java.awt.Cursor

private val SIDEBAR_RESIZE_HANDLE_WIDTH = 16.dp
private val AI_PANEL_RESIZE_HANDLE_WIDTH = 8.dp
private val PEEK_EDGE_WIDTH = 16.dp
private val PEEK_SIDEBAR_START_MARGIN = 16.dp
private val PEEK_SIDEBAR_VERTICAL_MARGIN = 12.dp
private val PeekSidebarShape = RoundedCornerShape(18.dp)
private const val PEEK_SIDEBAR_BLUR_Z_INDEX = 10f
private const val PEEK_EDGE_Z_INDEX = 20f
private const val SIDEBAR_RESIZE_HANDLE_Z_INDEX = 22f
private const val PEEK_EXIT_AREA_Z_INDEX = 24f
private const val PEEK_SIDEBAR_Z_INDEX = 25f
private val FRAMED_PANEL_CORNER_RADIUS = 8.dp
private val MIN_SIDEBAR_WIDTH = 240.dp
private val MAX_SIDEBAR_WIDTH = 520.dp
private val MIN_AI_PANEL_WIDTH = 320.dp
private val MAX_AI_PANEL_WIDTH = 640.dp
private const val SIDE_PANEL_ANIMATION_MILLIS = 280

/** Lays out the docked or peeking sidebar beside the top row and the panel under it; without a top row the panel starts at the top of the window. */
@Composable
internal fun DesktopMainLayout(
    isSidebarVisible: Boolean,
    sidebarWidth: Dp,
    onSidebarWidthChange: (Dp) -> Unit,
    onSidebarResizeFinished: () -> Unit,
    isPeeking: Boolean,
    onPeekingChange: (Boolean) -> Unit,
    isPanelBorderEnabled: Boolean,
    panelBorderWidth: Dp,
    isAiPanelVisible: Boolean,
    aiPanelWidth: Dp,
    onAiPanelWidthChange: (Dp) -> Unit,
    hazeState: HazeState,
    sidebar: @Composable () -> Unit,
    topRow: (@Composable () -> Unit)?,
    panel: @Composable BoxScope.() -> Unit,
    aiPanel: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        Row(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
            DockedSidebar(isVisible = isSidebarVisible, width = sidebarWidth, sidebar = sidebar)
            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                topRow?.invoke()
                val isPanelAtWindowTop = topRow == null
                FramedPanel(
                    isFramed = isSidebarVisible && isPanelBorderEnabled,
                    hasTopBorder = isPanelAtWindowTop,
                    borderWidth = panelBorderWidth
                ) {
                    val titleBarReveal = if (isPanelAtWindowTop) Modifier.showTitleBarOnlyFromTopEdge() else Modifier
                    Box(modifier = Modifier.weight(1f).fillMaxHeight().then(titleBarReveal), content = panel)
                    AiSidePanel(
                        isVisible = isAiPanelVisible,
                        width = aiPanelWidth,
                        onWidthChange = onAiPanelWidthChange,
                        content = aiPanel
                    )
                }
            }
        }

        if (isSidebarVisible) {
            SidebarResizeHandle(
                sidebarWidth = sidebarWidth,
                onSidebarWidthChange = onSidebarWidthChange,
                onSidebarResizeFinished = onSidebarResizeFinished
            )
        }

        PeekSidebar(
            isSidebarVisible = isSidebarVisible,
            isPeeking = isPeeking,
            onPeekingChange = onPeekingChange,
            width = sidebarWidth,
            hazeState = hazeState,
            sidebar = sidebar
        )
    }
}

/** The sidebar beside the page, which slides open and closed. */
@Composable
private fun RowScope.DockedSidebar(isVisible: Boolean, width: Dp, sidebar: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = isVisible,
        enter = expandHorizontally(
            expandFrom = Alignment.Start,
            animationSpec = tween(SIDE_PANEL_ANIMATION_MILLIS, easing = FastOutSlowInEasing)
        ),
        exit = shrinkHorizontally(
            shrinkTowards = Alignment.Start,
            animationSpec = tween(SIDE_PANEL_ANIMATION_MILLIS, easing = FastOutSlowInEasing)
        )
    ) {
        Box(
            modifier = Modifier
                .width(width)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.surface)
        ) {
            sidebar()
        }
    }
}

/** Draws the panel with a border while framed; the top one is left out under the top row. */
@Composable
private fun ColumnScope.FramedPanel(
    isFramed: Boolean,
    hasTopBorder: Boolean,
    borderWidth: Dp,
    content: @Composable RowScope.() -> Unit
) {
    val framedProgress by animateFloatAsState(
        targetValue = if (isFramed) 1f else 0f,
        animationSpec = tween(SIDE_PANEL_ANIMATION_MILLIS, easing = FastOutSlowInEasing)
    )
    val framedShape = RoundedCornerShape(FRAMED_PANEL_CORNER_RADIUS * framedProgress)
    Row(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .padding(
                top = if (hasTopBorder) borderWidth * framedProgress else 0.dp,
                end = borderWidth * framedProgress,
                bottom = borderWidth * framedProgress
            )
            .clip(framedShape)
            .background(MaterialTheme.colorScheme.background),
        content = content
    )
}

/** The AI chat at the right of the page; dragging its left edge changes its width. */
@Composable
private fun RowScope.AiSidePanel(
    isVisible: Boolean,
    width: Dp,
    onWidthChange: (Dp) -> Unit,
    content: @Composable () -> Unit
) {
    val currentWidth by rememberUpdatedState(width)
    val currentOnWidthChange by rememberUpdatedState(onWidthChange)
    AnimatedVisibility(
        visible = isVisible,
        enter = expandHorizontally(
            expandFrom = Alignment.End,
            animationSpec = tween(SIDE_PANEL_ANIMATION_MILLIS, easing = FastOutSlowInEasing)
        ),
        exit = shrinkHorizontally(
            shrinkTowards = Alignment.End,
            animationSpec = tween(SIDE_PANEL_ANIMATION_MILLIS, easing = FastOutSlowInEasing)
        )
    ) {
        val dividerColor = emberrBorderColor
        val dividerWidth = emberrBorderWidth
        Box(
            modifier = Modifier
                .width(width)
                .fillMaxHeight()
                .drawWithContent {
                    drawContent()
                    drawEdgesInside(dividerColor, wholePixelLineWidth(dividerWidth), left = true)
                }
        ) {
            content()
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .width(AI_PANEL_RESIZE_HANDLE_WIDTH)
                    .pointerHoverIcon(PointerIcon(Cursor(Cursor.E_RESIZE_CURSOR)))
                    .pointerInput(Unit) {
                        var draggedWidth = currentWidth
                        detectHorizontalDragGestures(
                            onDragStart = { draggedWidth = currentWidth }
                        ) { change, dragAmount ->
                            change.consume()
                            draggedWidth = (draggedWidth - dragAmount.toDp()).coerceIn(MIN_AI_PANEL_WIDTH, MAX_AI_PANEL_WIDTH)
                            currentOnWidthChange(draggedWidth)
                        }
                    }
            )
        }
    }
}

/** The invisible strip over the edge of the sidebar that is dragged to change its width. */
@Composable
private fun BoxScope.SidebarResizeHandle(
    sidebarWidth: Dp,
    onSidebarWidthChange: (Dp) -> Unit,
    onSidebarResizeFinished: () -> Unit
) {
    val currentSidebarWidth by rememberUpdatedState(sidebarWidth)
    val currentOnSidebarWidthChange by rememberUpdatedState(onSidebarWidthChange)
    val currentOnSidebarResizeFinished by rememberUpdatedState(onSidebarResizeFinished)
    Box(
        modifier = Modifier
            .align(Alignment.TopStart)
            .offset(x = sidebarWidth - SIDEBAR_RESIZE_HANDLE_WIDTH / 2)
            .fillMaxHeight()
            .width(SIDEBAR_RESIZE_HANDLE_WIDTH)
            .zIndex(SIDEBAR_RESIZE_HANDLE_Z_INDEX)
            .pointerHoverIcon(PointerIcon(Cursor(Cursor.E_RESIZE_CURSOR)))
            .pointerInput(Unit) {
                var draggedWidth = currentSidebarWidth
                detectHorizontalDragGestures(
                    onDragStart = { draggedWidth = currentSidebarWidth },
                    onDragEnd = { currentOnSidebarResizeFinished() }
                ) { change, dragAmount ->
                    change.consume()
                    draggedWidth = (draggedWidth + dragAmount.toDp()).coerceIn(MIN_SIDEBAR_WIDTH, MAX_SIDEBAR_WIDTH)
                    currentOnSidebarWidthChange(draggedWidth)
                }
            }
    )
}

/** Slides the hidden sidebar over the page while the mouse is at the left edge of the window or over the sidebar. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun BoxScope.PeekSidebar(
    isSidebarVisible: Boolean,
    isPeeking: Boolean,
    onPeekingChange: (Boolean) -> Unit,
    width: Dp,
    hazeState: HazeState,
    sidebar: @Composable () -> Unit
) {
    if (!isSidebarVisible) {
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxHeight()
                .width(PEEK_EDGE_WIDTH)
                .zIndex(PEEK_EDGE_Z_INDEX)
                .onPointerEvent(PointerEventType.Enter) { onPeekingChange(true) }
        )
    }

    if (!isSidebarVisible && isPeeking) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = width + PEEK_SIDEBAR_START_MARGIN)
                .zIndex(PEEK_EXIT_AREA_Z_INDEX)
                .onPointerEvent(PointerEventType.Enter) { onPeekingChange(false) }
        )
    }

    AnimatedVisibility(
        visible = !isSidebarVisible && isPeeking,
        enter = slideInHorizontally(animationSpec = tween(220, easing = FastOutSlowInEasing)) { -it },
        exit = slideOutHorizontally(animationSpec = tween(200, easing = FastOutSlowInEasing)) { -it },
        modifier = Modifier.align(Alignment.TopStart).zIndex(PEEK_SIDEBAR_Z_INDEX)
    ) {
        Box(
            modifier = Modifier
                .padding(start = PEEK_SIDEBAR_START_MARGIN, top = PEEK_SIDEBAR_VERTICAL_MARGIN, bottom = PEEK_SIDEBAR_VERTICAL_MARGIN)
                .width(width)
                .fillMaxHeight()
                .clip(PeekSidebarShape)
                .hazeSource(hazeState, zIndex = PEEK_SIDEBAR_BLUR_Z_INDEX)
                .emberrBlur(
                    hazeState,
                    EmberrBlur.Thick.copy(
                        backgroundColor = MaterialTheme.colorScheme.surface,
                        tints = listOf(HazeTint(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))),
                        fallbackTint = HazeTint(MaterialTheme.colorScheme.surface)
                    )
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { }
        ) {
            sidebar()
        }
    }
}
