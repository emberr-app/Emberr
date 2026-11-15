package com.emberr.presentation.calendar

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import com.emberr.presentation.shared.components.EmberrAlertDialog
import com.emberr.presentation.shared.components.EmberrButtonSecondary
import com.emberr.presentation.shared.components.EmberrDesktopMenu
import com.emberr.presentation.shared.components.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.EmberrShadowElevation
import com.emberr.presentation.shared.components.MenuAtTap
import com.emberr.presentation.shared.components.MenuTapAnchor
import com.emberr.presentation.shared.components.shrinkToFitOneLine
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar_delete_selected_events
import emberr.shared.generated.resources.calendar_delete_selected_events_question
import emberr.shared.generated.resources.calendar_delete_these_days
import emberr.shared.generated.resources.calendar_delete_whole_series
import emberr.shared.generated.resources.calendar_some_selected_events_repeat
import emberr.shared.generated.resources.common_cancel
import emberr.shared.generated.resources.common_delete
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import kotlin.math.max
import kotlin.math.min

private const val SELECTION_BOX_FILL_ALPHA = 0.12f
private val SelectionMenuWidth = 220.dp
private val SelectionBoxColor = Color(0xFF4F5B8A)

private class PlacedEventCard(val event: CalendarEvent, val coordinates: LayoutCoordinates)

@Stable
class EventSelectionState {
    var selectedEventsByKey by mutableStateOf<Map<String, CalendarEvent>>(emptyMap())
        private set
    var selectionBoxInContent by mutableStateOf<Rect?>(null)
        internal set
    var isMenuOpen by mutableStateOf(false)
    internal var contentCoordinates: LayoutCoordinates? = null
    internal var gridCoordinates: LayoutCoordinates? = null
    private val placedCards = mutableMapOf<String, PlacedEventCard>()

    val hasSelection: Boolean get() = selectedEventsByKey.isNotEmpty()
    val selectedEvents: List<CalendarEvent> get() = selectedEventsByKey.values.toList()

    fun isSelected(event: CalendarEvent): Boolean = selectionKeyOf(event) in selectedEventsByKey

    fun toggle(event: CalendarEvent) {
        val key = selectionKeyOf(event)
        selectedEventsByKey = if (key in selectedEventsByKey) selectedEventsByKey - key else selectedEventsByKey + (key to event)
    }

    fun selectOnly(event: CalendarEvent) {
        selectedEventsByKey = mapOf(selectionKeyOf(event) to event)
    }

    fun select(events: Collection<CalendarEvent>) {
        selectedEventsByKey = events.associateBy(::selectionKeyOf)
    }

    fun selectAllShownEvents() {
        select(placedCards.values.filter { it.coordinates.isAttached }.map { it.event })
    }

    fun clear() {
        selectedEventsByKey = emptyMap()
        selectionBoxInContent = null
        isMenuOpen = false
    }

    internal fun placeCard(cardKey: String, event: CalendarEvent, coordinates: LayoutCoordinates) {
        placedCards[cardKey] = PlacedEventCard(event, coordinates)
    }

    internal fun removeCard(cardKey: String) {
        placedCards.remove(cardKey)
    }

    internal fun eventCardAt(pointInWindow: Offset): CalendarEvent? =
        placedCards.values.lastOrNull { card -> card.coordinates.isAttached && card.coordinates.boundsInWindow().contains(pointInWindow) }?.event

    internal fun isOverEventCard(pointInContent: Offset): Boolean = cardBoundsInContent().any { (_, bounds) -> bounds.contains(pointInContent) }

    internal fun eventsTouching(boxInContent: Rect): List<CalendarEvent> =
        cardBoundsInContent().filter { (_, bounds) -> bounds.overlaps(boxInContent) }.map { (event, _) -> event }

    private fun cardBoundsInContent(): List<Pair<CalendarEvent, Rect>> {
        val content = contentCoordinates?.takeIf { it.isAttached } ?: return emptyList()
        return placedCards.values
            .filter { it.coordinates.isAttached }
            .map { card -> card.event to content.localBoundingBoxOf(card.coordinates) }
    }

    private fun selectionKeyOf(event: CalendarEvent): String = "${event.blockId}|${event.occurrenceDateString}"
}

internal fun Modifier.selectEventsWithBox(selection: EventSelectionState, onLongPressStartsBox: () -> Unit): Modifier =
    onPlaced { selection.contentCoordinates = it }
        .pointerInput(selection) {
            awaitEachGesture {
                if (isDesktopPlatform) drawSelectionBoxWithMouse(selection) else drawSelectionBoxAfterLongPress(selection, onLongPressStartsBox)
            }
        }
        .drawWithContent {
            drawContent()
            val box = selection.selectionBoxInContent ?: return@drawWithContent
            drawRect(color = SelectionBoxColor.copy(alpha = SELECTION_BOX_FILL_ALPHA), topLeft = box.topLeft, size = Size(box.width, box.height))
            drawRect(color = SelectionBoxColor, topLeft = box.topLeft, size = Size(box.width, box.height), style = Stroke(width = 1.dp.toPx()))
        }

internal fun Modifier.opensEventSelectionMenuOnRightClick(selection: EventSelectionState, anchor: MenuTapAnchor): Modifier =
    onPlaced { selection.gridCoordinates = it }
        .pointerInput(selection, anchor) {
            if (!isDesktopPlatform) return@pointerInput
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.type != PointerEventType.Press || !event.buttons.isSecondaryPressed) continue
                    val change = event.changes.firstOrNull() ?: continue
                    val grid = selection.gridCoordinates?.takeIf { it.isAttached } ?: continue
                    val pressedEvent = selection.eventCardAt(grid.localToWindow(change.position)) ?: continue
                    change.consume()
                    if (!selection.isSelected(pressedEvent)) selection.selectOnly(pressedEvent)
                    anchor.tapPosition = change.position
                    selection.isMenuOpen = true
                }
            }
        }

private suspend fun AwaitPointerEventScope.drawSelectionBoxWithMouse(selection: EventSelectionState) {
    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
    if (!currentEvent.buttons.isPrimaryPressed || selection.isOverEventCard(down.position)) return
    val addsToSelection = currentEvent.keyboardModifiers.isCtrlPressed || currentEvent.keyboardModifiers.isMetaPressed
    val eventsSelectedBefore = if (addsToSelection) selection.selectedEvents else emptyList()
    var isDrawingBox = false

    while (true) {
        val change = awaitPointerEvent(PointerEventPass.Main).changes.firstOrNull { it.id == down.id } ?: break
        if (!change.pressed) break
        if (!isDrawingBox && (change.position - down.position).getDistance() < viewConfiguration.touchSlop) continue
        isDrawingBox = true
        change.consume()
        selection.showSelectionBox(down.position, change.position, eventsSelectedBefore)
    }
    selection.selectionBoxInContent = null
}

private suspend fun AwaitPointerEventScope.drawSelectionBoxAfterLongPress(selection: EventSelectionState, onLongPressStartsBox: () -> Unit) {
    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
    if (selection.isOverEventCard(down.position) || !awaitLongPressWithoutMoving(down)) return
    onLongPressStartsBox()
    val eventsSelectedBefore = selection.selectedEvents
    selection.showSelectionBox(down.position, down.position, eventsSelectedBefore)

    while (true) {
        val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
        change.consume()
        if (!change.pressed) break
        selection.showSelectionBox(down.position, change.position, eventsSelectedBefore)
    }
    selection.selectionBoxInContent = null
}

private suspend fun AwaitPointerEventScope.awaitLongPressWithoutMoving(down: PointerInputChange): Boolean {
    val endedBeforeLongPress = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
        while (true) {
            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
            val hasMoved = (change.position - down.position).getDistance() > viewConfiguration.touchSlop
            if (!change.pressed || change.isConsumed || hasMoved) break
        }
        true
    }
    return endedBeforeLongPress == null
}

private fun EventSelectionState.showSelectionBox(start: Offset, end: Offset, eventsSelectedBefore: List<CalendarEvent>) {
    val box = Rect(left = min(start.x, end.x), top = min(start.y, end.y), right = max(start.x, end.x), bottom = max(start.y, end.y))
    selectionBoxInContent = box
    select(eventsSelectedBefore + eventsTouching(box))
}

@Composable
internal fun Modifier.clearsEventSelectionOnEscape(selection: EventSelectionState): Modifier {
    if (!isDesktopPlatform) return this
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(selection.hasSelection) {
        if (selection.hasSelection && !selection.isMenuOpen) runCatching { focusRequester.requestFocus() }
    }
    return focusRequester(focusRequester)
        .onPreviewKeyEvent { keyEvent ->
            if (keyEvent.type == KeyEventType.KeyDown && keyEvent.key == Key.Escape && selection.hasSelection) {
                selection.clear()
                true
            } else {
                false
            }
        }
        .focusable()
}

@Composable
internal fun EventSelectionMenu(selection: EventSelectionState, anchor: MenuTapAnchor, onDeleteSelectedEvents: () -> Unit) {
    if (!isDesktopPlatform) return
    val selectedCount = selection.selectedEventsByKey.size
    MenuAtTap(anchor, menuWidth = SelectionMenuWidth) {
        EmberrDesktopMenu(
            expanded = selection.isMenuOpen && selectedCount > 0,
            onDismissRequest = { selection.isMenuOpen = false },
            modifier = Modifier.width(SelectionMenuWidth)
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                EmberrDesktopMenuOption(
                    label = pluralStringResource(Res.plurals.calendar_delete_selected_events, selectedCount, selectedCount),
                    labelColor = MaterialTheme.colorScheme.error,
                    onClick = {
                        selection.isMenuOpen = false
                        onDeleteSelectedEvents()
                    }
                )
            }
        }
    }
}

@Composable
internal fun ConfirmSelectedEventsDeletionDialog(
    events: List<CalendarEvent>,
    onDismiss: () -> Unit,
    onDelete: (deletesWholeSeries: Boolean) -> Unit
) {
    val hasRepeatingEvents = events.any { it.recurrenceRule != null }
    EmberrAlertDialog(
        onDismissRequest = onDismiss,
        title = pluralStringResource(Res.plurals.calendar_delete_selected_events_question, events.size, events.size)
    ) {
        if (hasRepeatingEvents) {
            Text(
                text = stringResource(Res.string.calendar_some_selected_events_repeat),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
            )
        }
        Spacer(Modifier.height(24.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (hasRepeatingEvents) {
                DeleteButton(text = stringResource(Res.string.calendar_delete_these_days), onClick = { onDelete(false) })
                DeleteButton(text = stringResource(Res.string.calendar_delete_whole_series), onClick = { onDelete(true) })
            } else {
                DeleteButton(text = stringResource(Res.string.common_delete), onClick = { onDelete(false) })
            }
            EmberrButtonSecondary(
                text = stringResource(Res.string.common_cancel),
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun DeleteButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(46.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = EmberrShadowElevation.None)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            textAlign = TextAlign.Center,
            autoSize = shrinkToFitOneLine(MaterialTheme.typography.bodyLarge)
        )
    }
}
