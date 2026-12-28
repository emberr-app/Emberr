// The boxes that show events and to-dos in the day and week grid, and the copy that follows the finger while moving one.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.emberr.presentation.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.drag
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.TaskPriority
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.calendar.itemeditor.CalendarItemChipAvatarSize
import com.emberr.presentation.calendar.itemeditor.CalendarItemChipAvatars
import com.emberr.presentation.shared.components.tasks.TaskStatusCheckbox
import com.emberr.presentation.shared.components.tasks.showsInProgressMark
import com.emberr.presentation.shared.editor.components.DesktopCursor
import com.emberr.presentation.shared.editor.components.desktopPointerCursor
import com.emberr.presentation.shared.components.colorpicker.readableTextColorOn
import com.emberr.presentation.shared.components.people.PersonOption
import com.emberr.ui.theme.LocalAppIsDark
import androidx.compose.material3.ExperimentalMaterial3Api

private val CalendarItemChipShape = RoundedCornerShape(8.dp)

private val CalendarItemChipHeightForTwoLines = 52.dp

private val CalendarItemChipLabelsVerticalPadding = 4.dp

private val CalendarItemChipLabelsSpacing = 4.dp

private val CalendarItemChipCheckboxSize = 18.dp

private val DesktopResizeHandleHeight = 6.dp

internal const val MouseMoveStartSlopRatio = 0.1f

private val TouchResizeHandleHeight = 12.dp

private val ResizeDashShape = RoundedCornerShape(percent = 50)

private val ResizeDashDarkModeColor = Color(0xFFDDDDDD)

internal const val CheckedTaskTitleAlpha = 0.45f

/** Draws one event or task box in the day or week grid, with tap, long press, move and resize gestures. */
@Composable
fun CalendarItemChip(
    text: String,
    timeText: String,
    color: Color,
    hasCategory: Boolean,
    isTask: Boolean,
    isDone: Boolean,
    height: Dp,
    isInResizeMode: Boolean,
    onResizeStart: (edge: ItemResizeEdge, pointerInWindow: Offset) -> Unit,
    onResizeMove: (pointerInWindow: Offset) -> Unit,
    onResizeEnd: () -> Unit,
    onResizeCancel: () -> Unit,
    modifier: Modifier = Modifier,
    people: List<PersonOption> = emptyList(),
    taskPriority: TaskPriority = TaskPriority.NONE,
    taskIsInProgress: Boolean = false,
    resizableEdges: Set<ItemResizeEdge> = ItemResizeEdge.entries.toSet(),
    onMoveStart: ((pointerInWindow: Offset, pointerId: PointerId, cardTopLeftInWindow: Offset, cardSize: IntSize) -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    isSelected: Boolean = false,
    onCommandClick: (() -> Unit)? = null,
    onDoneChange: ((Boolean) -> Unit)? = null,
    onClick: () -> Unit
) {
    val textColor = if (hasCategory) readableTextColorOn(color) else MaterialTheme.colorScheme.onSurface
    val resizeDashColor = if (LocalAppIsDark.current && !hasCategory) ResizeDashDarkModeColor else textColor
    val currentOnMoveStart by rememberUpdatedState(onMoveStart)
    val currentOnLongClick by rememberUpdatedState(onLongClick)
    val currentIsInResizeMode by rememberUpdatedState(isInResizeMode)
    var chipCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var wasPressedWithCommandKey by remember { mutableStateOf(false) }

    Surface(
        shape = CalendarItemChipShape,
        color = color,
        border = when {
            isSelected -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
            isInResizeMode -> BorderStroke(1.5.dp, textColor)
            else -> null
        },
        modifier = modifier
            .height(height)
            .clip(CalendarItemChipShape)
            .clickable {
                val commandClick = onCommandClick
                if (wasPressedWithCommandKey && commandClick != null) commandClick() else onClick()
            }
            .onPlaced { chipCoordinates = it }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    wasPressedWithCommandKey = isDesktopPlatform &&
                        (currentEvent.keyboardModifiers.isCtrlPressed || currentEvent.keyboardModifiers.isMetaPressed)
                    if (isDesktopPlatform && !currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
                    val coordinates = chipCoordinates?.takeIf { it.isAttached } ?: return@awaitEachGesture
                    val downInWindow = coordinates.localToWindow(down.position)
                    val moveStart = when {
                        isDesktopPlatform -> awaitItemMoveStart(down, viewConfiguration.touchSlop * MouseMoveStartSlopRatio)
                        currentIsInResizeMode -> awaitItemMoveStart(down, viewConfiguration.touchSlop)
                        else -> awaitItemMoveStartAfterLongPress(down) { currentOnLongClick?.invoke() }
                    } ?: return@awaitEachGesture
                    val onStart = currentOnMoveStart ?: return@awaitEachGesture
                    onStart(downInWindow, moveStart.id, coordinates.positionInWindow(), coordinates.size)
                    drag(moveStart.id) { change -> change.consume() }
                }
            }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            CalendarItemChipLabels(
                text = text,
                timeText = timeText,
                textColor = textColor,
                isTask = isTask,
                isDone = isDone,
                height = height,
                people = people,
                chipColor = color,
                taskPriority = taskPriority,
                taskIsInProgress = taskIsInProgress,
                onDoneChange = onDoneChange
            )

            if (isDesktopPlatform || isInResizeMode) {
                if (ItemResizeEdge.TOP in resizableEdges) {
                    ItemResizeHandle(
                        edge = ItemResizeEdge.TOP,
                        showDash = isInResizeMode,
                        dashColor = resizeDashColor,
                        onResizeStart = onResizeStart,
                        onResizeMove = onResizeMove,
                        onResizeEnd = onResizeEnd,
                        onResizeCancel = onResizeCancel,
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                }
                if (ItemResizeEdge.BOTTOM in resizableEdges) {
                    ItemResizeHandle(
                        edge = ItemResizeEdge.BOTTOM,
                        showDash = isInResizeMode,
                        dashColor = resizeDashColor,
                        onResizeStart = onResizeStart,
                        onResizeMove = onResizeMove,
                        onResizeEnd = onResizeEnd,
                        onResizeCancel = onResizeCancel,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        }
    }
}

/** Waits until the finger has moved far enough to start moving an item, or returns null if the touch ends first. */
internal suspend fun AwaitPointerEventScope.awaitItemMoveStart(
    down: PointerInputChange,
    moveStartDistance: Float
): PointerInputChange? {
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return null
        if (!change.pressed || change.isConsumed) return null
        if ((change.position - down.position).getDistance() >= moveStartDistance) {
            change.consume()
            return change
        }
    }
}

/** Waits for a long press, then for the finger to move, and returns that move so the item can be dragged. */
internal suspend fun AwaitPointerEventScope.awaitItemMoveStartAfterLongPress(
    down: PointerInputChange,
    onLongPress: () -> Unit
): PointerInputChange? {
    val longPress = awaitLongPressOrCancellation(down.id) ?: return null
    onLongPress()
    longPress.consume()
    while (true) {
        val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == longPress.id }
            ?: return null
        change.consume()
        if (!change.pressed) return null
        if ((change.position - longPress.position).getDistance() >= viewConfiguration.touchSlop) return change
    }
}

/** Draws the floating copy of an event or task that follows the finger while it is being moved. */
@Composable
fun CalendarItemMovePreviewChip(
    text: String,
    timeText: String,
    color: Color,
    hasCategory: Boolean,
    isTask: Boolean,
    isDone: Boolean,
    height: Dp,
    people: List<PersonOption>,
    modifier: Modifier = Modifier,
    taskPriority: TaskPriority = TaskPriority.NONE,
    taskIsInProgress: Boolean = false
) {
    val textColor = if (hasCategory) readableTextColorOn(color) else MaterialTheme.colorScheme.onSurface
    Surface(
        shape = CalendarItemChipShape,
        color = color,
        shadowElevation = 6.dp,
        modifier = modifier.height(height)
    ) {
        CalendarItemChipLabels(
            text = text,
            timeText = timeText,
            textColor = textColor,
            isTask = isTask,
            isDone = isDone,
            height = height,
            people = people,
            chipColor = color,
            taskPriority = taskPriority,
            taskIsInProgress = taskIsInProgress
        )
    }
}

/** Shows the item's title, time and people inside a calendar box, with a checkbox first for tasks, fitting as much as its height allows. */
@Composable
private fun CalendarItemChipLabels(
    text: String,
    timeText: String,
    textColor: Color,
    isTask: Boolean,
    isDone: Boolean,
    height: Dp,
    people: List<PersonOption> = emptyList(),
    chipColor: Color = Color.Unspecified,
    taskPriority: TaskPriority = TaskPriority.NONE,
    taskIsInProgress: Boolean = false,
    onDoneChange: ((Boolean) -> Unit)? = null
) {
    val typography = MaterialTheme.typography
    val heightForAvatars = with(LocalDensity.current) {
        CalendarItemChipLabelsVerticalPadding * 2 + typography.bodyLarge.lineHeight.toDp() + typography.labelSmall.lineHeight.toDp() +
            CalendarItemChipLabelsSpacing * 2 + CalendarItemChipAvatarSize
    }
    Column(
        modifier = Modifier.padding(horizontal = 8.dp, vertical = CalendarItemChipLabelsVerticalPadding),
        verticalArrangement = Arrangement.spacedBy(CalendarItemChipLabelsSpacing)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (isTask) {
                TaskStatusCheckbox(
                    isChecked = isDone,
                    isInProgress = showsInProgressMark(taskIsInProgress),
                    priority = taskPriority,
                    canChangeStatus = false,
                    onCheckedChange = onDoneChange,
                    onInProgressChange = null,
                    modifier = Modifier.padding(end = 4.dp),
                    checkboxSize = CalendarItemChipCheckboxSize
                )
            }
            Text(
                text = text.ifBlank { untitledItemTitle(isTask) },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Normal,
                color = if (isDone) textColor.copy(alpha = CheckedTaskTitleAlpha) else textColor,
                textDecoration = if (isDone) TextDecoration.LineThrough else null,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (height >= CalendarItemChipHeightForTwoLines) {
            Text(
                text = timeText,
                style = MaterialTheme.typography.labelSmall,
                color = textColor.copy(alpha = 0.7f),
                maxLines = 1
            )
        }
        if (people.isNotEmpty() && height >= heightForAvatars) {
            CalendarItemChipAvatars(people = people, ringColor = chipColor)
        }
    }
}

/** Draws the top or bottom handle of an event or task box that the user drags to change its start or end time. */
@Composable
private fun ItemResizeHandle(
    edge: ItemResizeEdge,
    showDash: Boolean,
    dashColor: Color,
    onResizeStart: (edge: ItemResizeEdge, pointerInWindow: Offset) -> Unit,
    onResizeMove: (pointerInWindow: Offset) -> Unit,
    onResizeEnd: () -> Unit,
    onResizeCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentOnResizeStart by rememberUpdatedState(onResizeStart)
    val currentOnResizeMove by rememberUpdatedState(onResizeMove)
    val currentOnResizeEnd by rememberUpdatedState(onResizeEnd)
    val currentOnResizeCancel by rememberUpdatedState(onResizeCancel)
    var handleCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }

    Box(
        contentAlignment = if (edge == ItemResizeEdge.TOP) Alignment.TopCenter else Alignment.BottomCenter,
        modifier = modifier
            .fillMaxWidth()
            .height(if (isDesktopPlatform) DesktopResizeHandleHeight else TouchResizeHandleHeight)
            .onPlaced { handleCoordinates = it }
            .desktopPointerCursor(DesktopCursor.RESIZE_VERTICAL)
            .pointerInput(edge) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val coordinates = handleCoordinates?.takeIf { it.isAttached } ?: return@awaitEachGesture
                    down.consume()
                    currentOnResizeStart(edge, coordinates.localToWindow(down.position))
                    val released = drag(down.id) { change ->
                        change.consume()
                        currentOnResizeMove(coordinates.localToWindow(change.position))
                    }
                    if (released) currentOnResizeEnd() else currentOnResizeCancel()
                }
            }
    ) {
        if (showDash) {
            Box(
                modifier = Modifier
                    .padding(vertical = 3.dp)
                    .size(width = 18.dp, height = 3.dp)
                    .background(dashColor, ResizeDashShape)
            )
        }
    }
}
