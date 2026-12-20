// One row's bar in the database Timeline view: its title that stays in view, its drag and resize grips, its row menu opened by a right-click on desktop or a long press on phones, and the faint spot it lands on while dragged.
package com.emberr.presentation.shared.editor.blockViews.database.timeline

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import com.emberr.domain.database.CalendarBar
import com.emberr.domain.database.DatabaseRow
import com.emberr.domain.database.TimelineBarPart
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.drag.GestureCoordinates
import com.emberr.presentation.shared.components.drag.dragGesture
import com.emberr.presentation.shared.components.text.shownNoteTitle
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseRowChip
import com.emberr.presentation.shared.editor.blockViews.database.rows.DatabaseRowMenuAtPlace
import com.emberr.presentation.shared.editor.blockViews.database.rows.DatabaseRowMenuState
import com.emberr.presentation.shared.editor.blockViews.database.rows.rememberDatabaseRowMenuState
import com.emberr.presentation.shared.editor.blockViews.database.rows.phoneRowMenuArea
import com.emberr.presentation.shared.editor.blockViews.database.rows.reportsPressPlace
import com.emberr.presentation.shared.editor.blockViews.opensMenuOnRightClick
import com.emberr.presentation.shared.editor.blockViews.database.DraggedItemShadowElevation
import com.emberr.presentation.shared.editor.blockViews.database.shape
import com.emberr.presentation.shared.editor.components.DesktopCursor
import com.emberr.presentation.shared.editor.components.desktopPointerCursor
import kotlin.math.roundToInt

internal val BarHeight = 28.dp
private val BarSideInset = 2.dp
private const val BAR_SIDE_INSET_LARGEST_DAY_SHARE = 0.25f
private val MinimumBarWidth = 6.dp
private val MinimumBarWidthForTitle = 64.dp
private val OutsideTitleGap = 6.dp
private val ResizeHandleWidth = 8.dp
private val MinimumBarWidthForResizeHandles = 24.dp
private val ResizeGripWidth = 4.dp
private val ResizeGripHeight = 14.dp
private const val LANDING_SPOT_ALPHA = 0.06f
private const val BAR_MOTION_MILLIS = 120
private val LandingSpotBorderWidth = 1.dp

/** Shows one row's bar, [barDayCount] days long in all, with its title kept at the view's left edge, following the pointer while dragged and with a drag grip on each end and [rowMenu] where it is right-clicked on desktop, or over the bar when a phone long press ends without dragging. */
@Composable
internal fun DatabaseTimelineBar(
    bar: CalendarBar,
    barDayCount: Int,
    barRangeStartIndex: Int,
    firstStripDayIndex: Int,
    dayWidth: Dp,
    dayWidthPixels: Float,
    lineHeightPixels: Float,
    followsPointer: Boolean,
    isSettling: Boolean,
    canMoveUpAndDown: Boolean,
    trackWidth: Dp,
    trackOffsetPixels: () -> Float,
    showsIcon: Boolean,
    canOpen: Boolean,
    canDrag: Boolean,
    dragState: TimelineDragState,
    onOpen: () -> Unit,
    onDrop: () -> Unit,
    rowMenu: @Composable (row: DatabaseRow, menuState: DatabaseRowMenuState) -> Unit
) {
    val rowNoteId = bar.row.noteId
    val isBeingDragged = dragState.draggedRowNoteId == rowNoteId
    val sizeMotion: AnimationSpec<Dp> = if (isBeingDragged) tween(BAR_MOTION_MILLIS) else snap()
    val placedBarStart = barStartOf(bar, barRangeStartIndex, dayWidth)
    val placedBarWidth = barWidthOf(bar, dayWidth)
    val slidingBarStart by animateDpAsState(targetValue = placedBarStart, animationSpec = sizeMotion)
    val slidingBarWidth by animateDpAsState(targetValue = placedBarWidth, animationSpec = sizeMotion)
    val barStart = if (isBeingDragged) slidingBarStart else placedBarStart
    val barWidth = if (isBeingDragged) slidingBarWidth else placedBarWidth
    val firstStripDayStart = dayWidth * firstStripDayIndex
    val showsTitleInside = barWidthOfDays(barDayCount, dayWidth) >= MinimumBarWidthForTitle
    val shape = bar.shape()
    val gestureCoordinates = remember { GestureCoordinates() }
    val latestOnDrop by rememberUpdatedState(onDrop)
    val latestDayWidthPixels by rememberUpdatedState(dayWidthPixels)
    val latestLineHeightPixels by rememberUpdatedState(lineHeightPixels)
    val hoverSource = remember { MutableInteractionSource() }
    val isHovered by hoverSource.collectIsHoveredAsState()
    val isResizing = isBeingDragged && dragState.draggedPart != TimelineBarPart.WHOLE
    val hasResizeHandles = isDesktopPlatform && canDrag && (placedBarWidth >= MinimumBarWidthForResizeHandles || isResizing)
    val menuState = rememberDatabaseRowMenuState()
    var menuPlace by remember { mutableStateOf(IntOffset.Zero) }

    /** Returns whether the grip on [part] shows: while the mouse is over the bar or that end is being dragged. */
    fun showsGrip(part: TimelineBarPart): Boolean = isHovered || (isBeingDragged && dragState.draggedPart == part)

    /** Returns how far the whole bar is moved from its own spot: with the pointer while dragged, or gliding in after a drop. */
    fun dragMovement(): IntOffset = when {
        followsPointer -> barMovement(dragState.pointerMovement(), canMoveUpAndDown)
        isSettling -> dragState.settleOffset.round()
        else -> IntOffset.Zero
    }

    /** Returns how far right the title moves inside the bar, so it stays at the view's left edge while the bar starts before that edge. */
    fun Density.titleShiftPixels(): Int {
        val barLeftInView = (barStart - firstStripDayStart).toPx() + dragMovement().x + trackOffsetPixels()
        return (-barLeftInView).roundToInt().coerceAtLeast(0)
    }

    Box(modifier = Modifier.fillMaxSize().offset { dragMovement() }) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset { IntOffset((barStart - firstStripDayStart).roundToPx(), 0) }
                .width(barWidth)
                .height(BarHeight)
                .onGloballyPositioned { gestureCoordinates.coordinates = it }
                .phoneRowMenuArea(menuState)
                .hoverable(hoverSource)
                .shadow(elevation = if (isBeingDragged || isSettling) DraggedItemShadowElevation else 0.dp, shape = shape)
                .clip(shape)
                .reportsPressPlace { pressPlace -> menuPlace = pressPlace }
                .opensMenuOnRightClick(isEnabled = canOpen) { menuState.showsMenu = true }
                .clickable(enabled = canOpen, onClick = onOpen)
                .dragGesture(
                    key = rowNoteId,
                    isEnabled = canDrag,
                    gestureCoordinates = gestureCoordinates,
                    onStart = { pointerInRoot, _, _ ->
                        dragState.startDrag(rowNoteId, TimelineBarPart.WHOLE, pointerInRoot, latestDayWidthPixels, latestLineHeightPixels)
                    },
                    onMove = { pointerInRoot -> dragState.pointerInRoot = pointerInRoot },
                    onDrop = { latestOnDrop() },
                    onCancel = { dragState.reset() },
                    onLongPressWithoutDrag = if (canOpen) ({ menuState.showsMenu = true }) else null
                )
        ) {
            if (showsTitleInside) {
                DatabaseRowChip(
                    row = bar.row,
                    showsIcon = showsIcon,
                    shape = shape,
                    modifier = Modifier.fillMaxSize(),
                    contentShiftPixels = { titleShiftPixels() }
                )
            } else {
                Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface, shape))
            }
            if (hasResizeHandles && !bar.startsBeforeShownDays) {
                DatabaseTimelineResizeHandle(
                    rowNoteId = rowNoteId,
                    part = TimelineBarPart.START,
                    showsGrip = showsGrip(TimelineBarPart.START),
                    dragState = dragState,
                    dayWidthPixels = { latestDayWidthPixels },
                    lineHeightPixels = { latestLineHeightPixels },
                    onDrop = { latestOnDrop() },
                    modifier = Modifier.align(Alignment.CenterStart)
                )
            }
            if (hasResizeHandles && !bar.endsAfterShownDays) {
                DatabaseTimelineResizeHandle(
                    rowNoteId = rowNoteId,
                    part = TimelineBarPart.END,
                    showsGrip = showsGrip(TimelineBarPart.END),
                    dragState = dragState,
                    dayWidthPixels = { latestDayWidthPixels },
                    lineHeightPixels = { latestLineHeightPixels },
                    onDrop = { latestOnDrop() },
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }
            DatabaseRowMenuAtPlace(place = if (isDesktopPlatform) menuPlace else IntOffset.Zero) {
                rowMenu(bar.row, menuState)
            }
        }
        if (!showsTitleInside) {
            val titleStart = placedBarStart - firstStripDayStart + placedBarWidth + OutsideTitleGap
            Text(
                text = shownNoteTitle(bar.row.title),
                style = MaterialTheme.typography.labelSmall,
                color = if (bar.row.title.isBlank()) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = titleStart)
                    .widthIn(max = (trackWidth - titleStart).coerceAtLeast(0.dp))
            )
        }
    }
}

/** Returns the gap on each side of a bar inside its days, at most a quarter of a day so bars on narrow days keep some width. */
internal fun barSideInset(dayWidth: Dp): Dp = minOf(BarSideInset, dayWidth * BAR_SIDE_INSET_LARGEST_DAY_SHARE)

/** Returns how far from the start of today [bar] starts, its day indices counted from the day [countedFromIndex] days after today. */
private fun barStartOf(bar: CalendarBar, countedFromIndex: Int, dayWidth: Dp): Dp =
    dayWidth * (countedFromIndex + bar.firstDayIndex) + barSideInset(dayWidth)

/** Returns how wide [bar] is across its shown days. */
private fun barWidthOf(bar: CalendarBar, dayWidth: Dp): Dp = barWidthOfDays(bar.lastDayIndex - bar.firstDayIndex + 1, dayWidth)

/** Returns how wide a bar across [dayCount] days is, never so thin that it can't be seen or grabbed. */
private fun barWidthOfDays(dayCount: Int, dayWidth: Dp): Dp = maxOf(dayWidth * dayCount - barSideInset(dayWidth) * 2, MinimumBarWidth)

/** Returns how far a dragged bar moves with the pointer, in whole pixels: sideways only when it can't move to another line. */
private fun barMovement(pointerMovement: Offset, canMoveUpAndDown: Boolean): IntOffset {
    val upAndDown = if (canMoveUpAndDown) pointerMovement.y.roundToInt() else 0
    return IntOffset(pointerMovement.x.roundToInt(), upAndDown)
}

/** Shows a faint outlined spot where a dragged bar lands, [linesMoved] lines below its own, sliding smoothly to each new spot. */
@Composable
internal fun DatabaseTimelineLandingSpot(bar: CalendarBar, firstStripDayIndex: Int, dayWidth: Dp, linesMoved: Int, lineHeightPixels: Float) {
    val landingMotion = tween<Dp>(BAR_MOTION_MILLIS)
    val landingStart by animateDpAsState(targetValue = barStartOf(bar, firstStripDayIndex, dayWidth), animationSpec = landingMotion)
    val firstStripDayStart = dayWidth * firstStripDayIndex
    val landingWidth by animateDpAsState(targetValue = barWidthOf(bar, dayWidth), animationSpec = landingMotion)
    val landingLineOffset by animateFloatAsState(targetValue = linesMoved * lineHeightPixels, animationSpec = tween(BAR_MOTION_MILLIS))
    val shape = bar.shape()
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset { IntOffset((landingStart - firstStripDayStart).roundToPx(), landingLineOffset.roundToInt()) }
                .width(landingWidth)
                .height(BarHeight)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = LANDING_SPOT_ALPHA), shape)
                .border(LandingSpotBorderWidth, MaterialTheme.colorScheme.outline, shape)
        )
    }
}

/** Shows a thin strip at one end of a bar on desktop that drags only that end, with a resize cursor and a grip when [showsGrip] is on. */
@Composable
private fun DatabaseTimelineResizeHandle(
    rowNoteId: String,
    part: TimelineBarPart,
    showsGrip: Boolean,
    dragState: TimelineDragState,
    dayWidthPixels: () -> Float,
    lineHeightPixels: () -> Float,
    onDrop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gestureCoordinates = remember { GestureCoordinates() }
    Box(
        modifier = modifier
            .width(ResizeHandleWidth)
            .fillMaxHeight()
            .desktopPointerCursor(DesktopCursor.RESIZE_HORIZONTAL)
            .onGloballyPositioned { gestureCoordinates.coordinates = it }
            .dragGesture(
                key = rowNoteId,
                isEnabled = true,
                gestureCoordinates = gestureCoordinates,
                onStart = { pointerInRoot, _, _ -> dragState.startDrag(rowNoteId, part, pointerInRoot, dayWidthPixels(), lineHeightPixels()) },
                onMove = { pointerInRoot -> dragState.pointerInRoot = pointerInRoot },
                onDrop = onDrop,
                onCancel = { dragState.reset() }
            ),
        contentAlignment = Alignment.Center
    ) {
        if (showsGrip) {
            Box(
                modifier = Modifier
                    .size(width = ResizeGripWidth, height = ResizeGripHeight)
                    .background(MaterialTheme.colorScheme.outline, CircleShape)
            )
        }
    }
}
