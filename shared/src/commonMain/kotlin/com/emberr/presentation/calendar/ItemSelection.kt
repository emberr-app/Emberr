// Box-selecting calendar items with the mouse, and the right-click menu and dialog that delete the selected items.
package com.emberr.presentation.calendar

import com.emberr.domain.calendar.CalendarItem
import com.emberr.domain.calendar.isTask
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import com.emberr.presentation.shared.components.dialogs.EmberrAlertDialog
import com.emberr.presentation.shared.components.buttons.EmberrButtonDanger
import com.emberr.presentation.shared.components.buttons.EmberrButtonSecondary
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.editor.selection.SelectionBoxBorderColor
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.menus.MenuAtTap
import com.emberr.presentation.shared.components.menus.MenuTapAnchor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar_delete_selected_events
import emberr.shared.generated.resources.calendar_delete_selected_events_question
import emberr.shared.generated.resources.calendar_delete_selected_items
import emberr.shared.generated.resources.calendar_delete_selected_items_question
import emberr.shared.generated.resources.calendar_delete_selected_tasks
import emberr.shared.generated.resources.calendar_delete_selected_tasks_question
import emberr.shared.generated.resources.calendar_delete_these_days
import emberr.shared.generated.resources.calendar_delete_whole_series
import emberr.shared.generated.resources.calendar_some_selected_items_repeat
import emberr.shared.generated.resources.common_cancel
import emberr.shared.generated.resources.common_delete
import org.jetbrains.compose.resources.PluralStringResource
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

private class PlacedItemCard(val item: CalendarItem, val coordinates: LayoutCoordinates)

@Stable
class ItemSelectionState {
    var selectedItemsByKey by mutableStateOf<Map<String, CalendarItem>>(emptyMap())
        private set
    var selectionBoxInContent by mutableStateOf<Rect?>(null)
        internal set
    var isMenuOpen by mutableStateOf(false)
    internal var contentCoordinates: LayoutCoordinates? = null
    internal var gridCoordinates: LayoutCoordinates? = null
    private val placedCards = mutableMapOf<String, PlacedItemCard>()

    val hasSelection: Boolean get() = selectedItemsByKey.isNotEmpty()
    val selectedItems: List<CalendarItem> get() = selectedItemsByKey.values.toList()

    fun isSelected(item: CalendarItem): Boolean = selectionKeyOf(item) in selectedItemsByKey

    fun toggle(item: CalendarItem) {
        val key = selectionKeyOf(item)
        selectedItemsByKey = if (key in selectedItemsByKey) selectedItemsByKey - key else selectedItemsByKey + (key to item)
    }

    fun selectOnly(item: CalendarItem) {
        selectedItemsByKey = mapOf(selectionKeyOf(item) to item)
    }

    fun select(items: Collection<CalendarItem>) {
        selectedItemsByKey = items.associateBy(::selectionKeyOf)
    }

    fun selectAllShownItems() {
        select(placedCards.values.filter { it.coordinates.isAttached }.map { it.item })
    }

    fun clear() {
        selectedItemsByKey = emptyMap()
        selectionBoxInContent = null
        isMenuOpen = false
    }

    internal fun placeCard(cardKey: String, item: CalendarItem, coordinates: LayoutCoordinates) {
        placedCards[cardKey] = PlacedItemCard(item, coordinates)
    }

    internal fun removeCard(cardKey: String) {
        placedCards.remove(cardKey)
    }

    internal fun itemCardAt(pointInWindow: Offset): CalendarItem? =
        placedCards.values.lastOrNull { card -> card.coordinates.isAttached && card.coordinates.boundsInWindow().contains(pointInWindow) }?.item

    internal fun isOverItemCard(pointInContent: Offset): Boolean = cardBoundsInContent().any { (_, bounds) -> bounds.contains(pointInContent) }

    internal fun itemsTouching(boxInContent: Rect): List<CalendarItem> =
        cardBoundsInContent().filter { (_, bounds) -> bounds.overlaps(boxInContent) }.map { (item, _) -> item }

    private fun cardBoundsInContent(): List<Pair<CalendarItem, Rect>> {
        val content = contentCoordinates?.takeIf { it.isAttached } ?: return emptyList()
        return placedCards.values
            .filter { it.coordinates.isAttached }
            .map { card -> card.item to content.localBoundingBoxOf(card.coordinates) }
    }

    private fun selectionKeyOf(item: CalendarItem): String = "${item.kind}|${item.id}|${item.occurrenceDateString}"
}

internal fun Modifier.selectItemsWithBox(selection: ItemSelectionState, onLongPressStartsBox: () -> Unit): Modifier =
    onPlaced { selection.contentCoordinates = it }
        .pointerInput(selection) {
            awaitEachGesture {
                if (isDesktopPlatform) drawSelectionBoxWithMouse(selection) else drawSelectionBoxAfterLongPress(selection, onLongPressStartsBox)
            }
        }
        .drawWithContent {
            drawContent()
            val box = selection.selectionBoxInContent ?: return@drawWithContent
            drawRect(color = SelectionBoxBorderColor.copy(alpha = SELECTION_BOX_FILL_ALPHA), topLeft = box.topLeft, size = Size(box.width, box.height))
            drawRect(color = SelectionBoxBorderColor, topLeft = box.topLeft, size = Size(box.width, box.height), style = Stroke(width = 1.dp.toPx()))
        }

internal fun Modifier.opensItemSelectionMenuOnRightClick(selection: ItemSelectionState, anchor: MenuTapAnchor): Modifier =
    onPlaced { selection.gridCoordinates = it }
        .pointerInput(selection, anchor) {
            if (!isDesktopPlatform) return@pointerInput
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.type != PointerEventType.Press || !event.buttons.isSecondaryPressed) continue
                    val change = event.changes.firstOrNull() ?: continue
                    val grid = selection.gridCoordinates?.takeIf { it.isAttached } ?: continue
                    val pressedItem = selection.itemCardAt(grid.localToWindow(change.position)) ?: continue
                    change.consume()
                    if (!selection.isSelected(pressedItem)) selection.selectOnly(pressedItem)
                    anchor.tapPosition = change.position
                    selection.isMenuOpen = true
                }
            }
        }

private suspend fun AwaitPointerEventScope.drawSelectionBoxWithMouse(selection: ItemSelectionState) {
    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
    if (!currentEvent.buttons.isPrimaryPressed || selection.isOverItemCard(down.position)) return
    val addsToSelection = currentEvent.keyboardModifiers.isCtrlPressed || currentEvent.keyboardModifiers.isMetaPressed
    val itemsSelectedBefore = if (addsToSelection) selection.selectedItems else emptyList()
    var isDrawingBox = false

    while (true) {
        val change = awaitPointerEvent(PointerEventPass.Main).changes.firstOrNull { it.id == down.id } ?: break
        if (!change.pressed) break
        if (!isDrawingBox && (change.position - down.position).getDistance() < viewConfiguration.touchSlop) continue
        isDrawingBox = true
        change.consume()
        selection.showSelectionBox(down.position, change.position, itemsSelectedBefore)
    }
    selection.selectionBoxInContent = null
}

private suspend fun AwaitPointerEventScope.drawSelectionBoxAfterLongPress(selection: ItemSelectionState, onLongPressStartsBox: () -> Unit) {
    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
    if (selection.isOverItemCard(down.position) || !awaitLongPressWithoutMoving(down)) return
    onLongPressStartsBox()
    val itemsSelectedBefore = selection.selectedItems
    selection.showSelectionBox(down.position, down.position, itemsSelectedBefore)

    while (true) {
        val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
        change.consume()
        if (!change.pressed) break
        selection.showSelectionBox(down.position, change.position, itemsSelectedBefore)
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

private fun ItemSelectionState.showSelectionBox(start: Offset, end: Offset, itemsSelectedBefore: List<CalendarItem>) {
    val box = Rect(left = min(start.x, end.x), top = min(start.y, end.y), right = max(start.x, end.x), bottom = max(start.y, end.y))
    selectionBoxInContent = box
    select(itemsSelectedBefore + itemsTouching(box))
}

@Composable
internal fun Modifier.clearsItemSelectionOnEscape(selection: ItemSelectionState): Modifier {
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

/** The desktop right-click menu for the selected calendar items, offering to delete them. */
@Composable
internal fun ItemSelectionMenu(selection: ItemSelectionState, anchor: MenuTapAnchor, onDeleteSelectedItems: () -> Unit) {
    if (!isDesktopPlatform) return
    val selectedCount = selection.selectedItemsByKey.size
    MenuAtTap(anchor, menuWidth = SelectionMenuWidth) {
        EmberrDesktopMenu(
            expanded = selection.isMenuOpen && selectedCount > 0,
            onDismissRequest = { selection.isMenuOpen = false },
            modifier = Modifier.width(SelectionMenuWidth)
        ) {
            EmberrDesktopMenuOption(
                label = pluralStringResource(deleteSelectedItemsLabel(selection.selectedItems), selectedCount, selectedCount),
                labelColor = MaterialTheme.colorScheme.error,
                onClick = {
                    selection.isMenuOpen = false
                    onDeleteSelectedItems()
                }
            )
        }
    }
}

private fun deleteSelectedItemsLabel(items: List<CalendarItem>): PluralStringResource = when {
    items.all { it.isTask } -> Res.plurals.calendar_delete_selected_tasks
    items.none { it.isTask } -> Res.plurals.calendar_delete_selected_events
    else -> Res.plurals.calendar_delete_selected_items
}

private fun deleteSelectedItemsQuestion(items: List<CalendarItem>): PluralStringResource = when {
    items.all { it.isTask } -> Res.plurals.calendar_delete_selected_tasks_question
    items.none { it.isTask } -> Res.plurals.calendar_delete_selected_events_question
    else -> Res.plurals.calendar_delete_selected_items_question
}

@Composable
internal fun ConfirmSelectedItemsDeletionDialog(
    items: List<CalendarItem>,
    onDismiss: () -> Unit,
    onDelete: (deletesWholeSeries: Boolean) -> Unit
) {
    val hasRepeatingItems = items.any { it.recurrenceRule != null }
    EmberrAlertDialog(
        onDismissRequest = onDismiss,
        title = pluralStringResource(deleteSelectedItemsQuestion(items), items.size, items.size)
    ) {
        if (hasRepeatingItems) {
            Text(
                text = stringResource(Res.string.calendar_some_selected_items_repeat),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
            )
        }
        Spacer(Modifier.height(24.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (hasRepeatingItems) {
                EmberrButtonDanger(text = stringResource(Res.string.calendar_delete_these_days), onClick = { onDelete(false) }, modifier = Modifier.fillMaxWidth())
                EmberrButtonDanger(text = stringResource(Res.string.calendar_delete_whole_series), onClick = { onDelete(true) }, modifier = Modifier.fillMaxWidth())
            } else {
                EmberrButtonDanger(text = stringResource(Res.string.common_delete), onClick = { onDelete(false) }, modifier = Modifier.fillMaxWidth())
            }
            EmberrButtonSecondary(
                text = stringResource(Res.string.common_cancel),
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
