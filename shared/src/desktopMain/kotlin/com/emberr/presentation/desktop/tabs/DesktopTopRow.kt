// The row above the desktop page, with the tabs, the show-sidebar button and room for the window buttons.
package com.emberr.presentation.desktop.tabs

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.emberr.domain.repository.NoteRepository
import com.emberr.presentation.desktop.DesktopNavigationState
import com.emberr.presentation.desktop.SIDEBAR_BUTTON_ICON_SIZE
import com.emberr.presentation.desktop.window.LocalTopRowWindowButtons
import com.emberr.presentation.desktop.window.TopRowFreeSpace
import com.emberr.presentation.desktop.window.WindowTopRowHeight
import com.emberr.presentation.desktop.window.showTitleBarOnlyFromTopEdge
import com.emberr.presentation.shared.components.buttons.PlainIconButton
import com.emberr.presentation.shared.components.layout.TopHeaderBarButtonSize
import com.emberr.presentation.shared.components.visuals.flippedHorizontally
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.components_show_sidebar
import emberr.shared.generated.resources.sidebar
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Empty space always left after the tabs, where the hiding title bar comes down without reaching the very top edge. */
private val TITLE_BAR_REVEAL_GAP = 56.dp

/** Empty space always left between the tabs and the window buttons, to drag the window. */
private val WINDOW_DRAG_GAP = 24.dp

/** Keeps the sidebar button clear of the window edge that opens the peeking sidebar. */
private val SIDEBAR_BUTTON_START_GAP = 16.dp

/** How far one step of the mouse wheel moves the tabs. */
private val WHEEL_SCROLL_STEP = 48.dp

/** How close to the ends of the row a dragged tab makes it scroll. */
private val DRAG_SCROLL_EDGE_WIDTH = 40.dp

/** How far the row scrolls each second while a tab is dragged to its end. */
private val DRAG_SCROLL_DISTANCE_PER_SECOND = 500.dp

private const val NANOS_PER_SECOND = 1_000_000_000f

/** The row above the page: the show-sidebar button, the tabs when they are on, and room for the window buttons. */
@Composable
internal fun DesktopTopRow(
    navigation: DesktopNavigationState,
    noteRepository: NoteRepository,
    today: LocalDate,
    showsTabs: Boolean,
    isSidebarVisible: Boolean,
    onShowSidebar: () -> Unit,
    dragState: DesktopTabDragState
) {
    val windowButtons = LocalTopRowWindowButtons.current
    val leadingButtonsWidth = windowButtons?.leadingWidth ?: 0.dp
    val spaceAfterTabs = if (windowButtons == null) TITLE_BAR_REVEAL_GAP else WINDOW_DRAG_GAP + windowButtons.trailingWidth
    Box(Modifier.fillMaxWidth().height(WindowTopRowHeight)) {
        TopRowFreeSpace()
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .padding(
                    start = if (isSidebarVisible) 0.dp else leadingButtonsWidth,
                    end = spaceAfterTabs
                )
        ) {
            val sidebarButtonSpace = if (isSidebarVisible) 0.dp else SIDEBAR_BUTTON_START_GAP + TopHeaderBarButtonSize
            val tabWidths = tabWidthsFor(
                tabCount = navigation.tabs.size,
                availableWidth = maxWidth - sidebarButtonSpace - TAB_CORNER_RADIUS * 2
            )
            Row(
                modifier = Modifier.fillMaxHeight().showTitleBarOnlyFromTopEdge(),
                verticalAlignment = Alignment.Bottom
            ) {
                if (!isSidebarVisible) ShowSidebarButton(onClick = onShowSidebar)
                if (showsTabs && navigation.hasLoadedTabs) {
                    OpenTabsRow(
                        navigation = navigation,
                        noteRepository = noteRepository,
                        today = today,
                        tabWidths = tabWidths,
                        dragState = dragState
                    )
                }
            }
        }
    }
}

/** The button before the tabs that brings the hidden sidebar back. */
@Composable
private fun ShowSidebarButton(onClick: () -> Unit) {
    val sidebarIcon = painterResource(Res.drawable.sidebar)
    val showSidebarLabel = stringResource(Res.string.components_show_sidebar)
    Box(modifier = Modifier.padding(start = SIDEBAR_BUTTON_START_GAP).height(TAB_HEIGHT)) {
        PlainIconButton(
            icon = remember(sidebarIcon) { sidebarIcon.flippedHorizontally() },
            contentDescription = showSidebarLabel,
            tint = MaterialTheme.colorScheme.primary,
            iconSize = SIDEBAR_BUTTON_ICON_SIZE,
            tooltip = showSidebarLabel,
            onClick = onClick
        )
    }
}

/** The tabs side by side, scrolling sideways when they don't fit; a dragged tab changes places with the others. */
@Composable
private fun OpenTabsRow(
    navigation: DesktopNavigationState,
    noteRepository: NoteRepository,
    today: LocalDate,
    tabWidths: TabWidths,
    dragState: DesktopTabDragState
) {
    val density = LocalDensity.current
    val activeWidth = with(density) { tabWidths.active.toPx() }
    val inactiveWidth = with(density) { tabWidths.inactive.toPx() }
    val currentRowLayout: () -> TabRowLayout = {
        TabRowLayout(navigation.tabs, navigation.activeTab, activeWidth = activeWidth, inactiveWidth = inactiveWidth)
    }
    val moveDraggedTab: () -> Unit = {
        val tab = dragState.draggedTab
        if (tab != null && navigation.dropTargetOf(dragState) == null) {
            val rowLayout = currentRowLayout()
            val shownLeft = rowLayout.leftInsideRow(tab, dragState.draggedLeft)
            navigation.moveTab(tab, newIndex = rowLayout.placeFor(tab, left = shownLeft))
        }
    }
    ScrollRowWhileDragging(navigation = navigation, dragState = dragState, onScrolled = moveDraggedTab)

    Row(
        modifier = Modifier
            .fillMaxHeight()
            .onGloballyPositioned { coordinates ->
                dragState.updateRowBounds(leftInWindow = coordinates.positionInWindow().x, width = coordinates.size.width.toFloat())
            }
            .scrollsWithMouseWheel(dragState.scrollState)
            .horizontalScroll(dragState.scrollState)
            .padding(horizontal = TAB_CORNER_RADIUS),
        verticalAlignment = Alignment.Bottom
    ) {
        navigation.tabs.forEach { tab ->
            key(tab.id) {
                DraggableTab(
                    tab = tab,
                    navigation = navigation,
                    noteRepository = noteRepository,
                    today = today,
                    tabWidths = tabWidths,
                    currentRowLayout = currentRowLayout,
                    dragState = dragState,
                    onMoved = moveDraggedTab
                )
            }
        }
    }
}

/** One tab of the row, which follows the mouse while dragged and slides aside for another dragged tab. */
@Composable
private fun DraggableTab(
    tab: DesktopTab,
    navigation: DesktopNavigationState,
    noteRepository: NoteRepository,
    today: LocalDate,
    tabWidths: TabWidths,
    currentRowLayout: () -> TabRowLayout,
    dragState: DesktopTabDragState,
    onMoved: () -> Unit
) {
    val isActive = tab == navigation.activeTab
    val isDragged = tab == dragState.draggedTab
    val left = currentRowLayout().leftOf(tab)
    val slidingLeft = remember { Animatable(left) }
    // Slides the tab to its new place while another tab is dragged past it.
    LaunchedEffect(left) {
        if (dragState.draggedTab != null) {
            slidingLeft.animateTo(left, tween(TAB_SLIDE_MILLIS))
        } else {
            slidingLeft.snapTo(left)
        }
    }
    // Ends the drag when the dragged tab is closed.
    DisposableEffect(tab) {
        onDispose { dragState.stop(tab) }
    }

    /** How far from its place the tab is drawn. */
    fun shiftFromPlace(): Float = when {
        isDragged -> currentRowLayout().leftInsideRow(tab, dragState.draggedLeft) - left
        dragState.draggedTab != null -> slidingLeft.value - left
        else -> 0f
    }

    val settleScope = rememberCoroutineScope()

    /** Slides the tab from where it was let go into its place. */
    fun slideIntoPlace() {
        val rowLayout = currentRowLayout()
        // Runs the slide, which ends the drag when it is done.
        settleScope.launch {
            dragState.settle(from = rowLayout.leftInsideRow(tab, dragState.draggedLeft), to = rowLayout.leftOf(tab))
        }
    }

    DesktopTabItem(
        tab = tab,
        isActive = isActive,
        isDragged = isDragged,
        width = if (isActive) tabWidths.active else tabWidths.inactive,
        noteRepository = noteRepository,
        today = today,
        shiftFromPlace = { shiftFromPlace() },
        onSelect = { navigation.selectTab(tab) },
        menuActions = tabMenuActionsFor(tab, navigation),
        onDragStart = { cursorInWindow -> dragState.start(tab, cursorInWindow, left = currentRowLayout().leftOf(tab)) },
        onDrag = { cursorInWindow ->
            dragState.moveTo(cursorInWindow)
            onMoved()
        },
        onDragEnd = {
            if (navigation.dropTabIntoPage(tab, dragState.cursorInWindow)) dragState.stop(tab) else slideIntoPlace()
        },
        onDragCancel = { slideIntoPlace() }
    )
}

/** Scrolls the tabs while one is dragged near the end of the row, so hidden places can be reached. */
@Composable
private fun ScrollRowWhileDragging(
    navigation: DesktopNavigationState,
    dragState: DesktopTabDragState,
    onScrolled: () -> Unit
) {
    val density = LocalDensity.current
    val edgeWidth = with(density) { DRAG_SCROLL_EDGE_WIDTH.toPx() }
    val distancePerSecond = with(density) { DRAG_SCROLL_DISTANCE_PER_SECOND.toPx() }
    val currentOnScrolled by rememberUpdatedState(onScrolled)
    // Scrolls a little on every frame until the drag ends.
    LaunchedEffect(dragState.isDragging) {
        if (!dragState.isDragging) return@LaunchedEffect
        var previousFrameNanos = withFrameNanos { frameNanos -> frameNanos }
        while (dragState.isDragging) {
            val frameNanos = withFrameNanos { nanos -> nanos }
            val secondsPassed = (frameNanos - previousFrameNanos) / NANOS_PER_SECOND
            previousFrameNanos = frameNanos
            val isOverPage = navigation.dropTargetOf(dragState) != null
            val direction = dragState.scrollDirectionNearEnds(edgeWidth)
            if (isOverPage || direction == 0) continue
            dragState.scrollState.dispatchRawDelta(direction * distancePerSecond * secondsPassed)
            currentOnScrolled()
        }
    }
}

/** Moves the tabs sideways when a normal mouse wheel turns over them. */
@OptIn(ExperimentalComposeUiApi::class)
private fun Modifier.scrollsWithMouseWheel(scrollState: ScrollState): Modifier =
    onPointerEvent(PointerEventType.Scroll) { event ->
        val scrollDelta = event.changes.first().scrollDelta
        if (scrollDelta.x == 0f) scrollState.dispatchRawDelta(scrollDelta.y * WHEEL_SCROLL_STEP.toPx())
    }
