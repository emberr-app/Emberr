// The + and drag handle beside a Table or List row on desktop, shown when the row or the gutter left of it is hovered, like a block's own buttons.
package com.emberr.presentation.shared.editor.blockViews.database.rows

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.drag.GestureCoordinates
import com.emberr.presentation.shared.components.drag.dragGesture
import com.emberr.presentation.shared.components.input.HintLinesTooltip
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseSidePadding
import com.emberr.presentation.shared.editor.blockViews.database.RowReorderDragState
import com.emberr.presentation.shared.editor.blockViews.opensMenuOnRightClick
import com.emberr.presentation.shared.editor.components.DesktopCursor
import com.emberr.presentation.shared.editor.components.desktopPointerCursor
import com.emberr.presentation.shared.editor.move.AddBlockButtonWidth
import com.emberr.presentation.shared.editor.move.BlockDragHandleGapBeforeContent
import com.emberr.presentation.shared.editor.move.BlockDragHandleHeight
import com.emberr.presentation.shared.editor.move.BlockAddIconSize
import com.emberr.presentation.shared.editor.move.BlockDragHandleIconSize
import com.emberr.presentation.shared.editor.move.BlockDragHandleWidth
import com.emberr.presentation.shared.editor.move.DesktopDragHandleGutter
import com.emberr.presentation.shared.editor.move.LocalBlockLayoutRegistry
import com.emberr.presentation.shared.editor.move.dragHandleIconColor
import com.emberr.presentation.shared.editor.move.inBlockGutter
import com.emberr.presentation.shared.editor.text.BlockContentSidePadding
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.database_add_row_shift_click_hint
import emberr.shared.generated.resources.database_insert_row_below
import emberr.shared.generated.resources.database_move_row
import emberr.shared.generated.resources.editor_add_block_click_hint
import emberr.shared.generated.resources.editor_drag_to_move
import emberr.shared.generated.resources.plus
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private val RowButtonsGapBeforeRows = BlockDragHandleGapBeforeContent + BlockContentSidePadding + DatabaseSidePadding
private val RowButtonsStartBeforeView = AddBlockButtonWidth + BlockDragHandleWidth + BlockDragHandleGapBeforeContent + BlockContentSidePadding
private val GutterHoverAreaStartBeforeView = RowButtonsStartBeforeView + DesktopDragHandleGutter
private val GutterHoverAreaWidth = GutterHoverAreaStartBeforeView + DatabaseSidePadding
private const val RowAddButtonIdPrefix = "database-row-add:"
private const val RowHandleIdPrefix = "database-row-handle:"

/** Which row the + and drag handle sit beside on desktop, and what keeps them shown: the mouse over the row, the gutter or the buttons, the open row menu, or a drag. */
@Stable
internal class RowGutterState(private val dragState: RowReorderDragState, val menuState: DatabaseRowMenuState) {
    var rowNoteId by mutableStateOf<String?>(null)
        private set
    var rowTopInRoot by mutableFloatStateOf(0f)
        private set
    private var isRowHovered by mutableStateOf(false)
    private var isGutterHovered by mutableStateOf(false)

    /** Returns whether the buttons show, given whether the mouse is over them. */
    fun showsButtons(areButtonsHovered: Boolean): Boolean {
        val shownRowNoteId = rowNoteId ?: return false
        return isRowHovered || isGutterHovered || areButtonsHovered || menuState.isOpen() || dragState.draggedRowNoteId == shownRowNoteId
    }

    /** Moves the buttons beside the row the mouse entered, unless a drag or the row menu holds them where they are. */
    fun onRowEntered(enteredRowNoteId: String) {
        if (!canMoveButtons()) return
        showButtonsBeside(enteredRowNoteId)
        isRowHovered = true
    }

    /** Shows the buttons beside the row level with the mouse in the gutter, or hides them when no row is level with it. */
    fun onGutterPointerAt(rowNoteIdLevelWithPointer: String?) {
        if (rowNoteIdLevelWithPointer == null) {
            isGutterHovered = false
            return
        }
        if (!canMoveButtons()) return
        showButtonsBeside(rowNoteIdLevelWithPointer)
        isGutterHovered = true
    }

    /** Returns whether the buttons may follow the mouse: not while a row is dragged or the row menu is open. */
    private fun canMoveButtons(): Boolean = !dragState.isDragging && !menuState.isOpen()

    /** Puts the buttons beside [shownRowNoteId], level with its top. */
    private fun showButtonsBeside(shownRowNoteId: String) {
        rowNoteId = shownRowNoteId
        rowTopInRoot = dragState.rowBoundsInRoot[shownRowNoteId]?.top ?: rowTopInRoot
    }

    /** Notes that the mouse left a row, so its buttons hide unless the mouse moved onto them. */
    fun onRowLeft(leftRowNoteId: String) {
        if (rowNoteId == leftRowNoteId) isRowHovered = false
    }

    /** Keeps the buttons beside their row when the row moves, such as while it slides to a new place. */
    fun onRowMoved(movedRowNoteId: String, topInRoot: Float) {
        if (rowNoteId == movedRowNoteId) rowTopInRoot = topInRoot
    }
}

/** Remembers where the row buttons of a view with [dragState] sit, with their own row menu. */
@Composable
internal fun rememberRowGutterState(dragState: RowReorderDragState): RowGutterState {
    val menuState = rememberDatabaseRowMenuState()
    return remember(dragState, menuState) { RowGutterState(dragState, menuState) }
}

/** Tells [gutterState] when the mouse enters or leaves this row on desktop, even while it is over the row's cells. */
internal fun Modifier.reportsRowHover(rowNoteId: String, gutterState: RowGutterState): Modifier {
    if (!isDesktopPlatform) return this
    return pointerInput(rowNoteId, gutterState) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                when (event.type) {
                    PointerEventType.Enter -> gutterState.onRowEntered(rowNoteId)
                    PointerEventType.Exit -> gutterState.onRowLeft(rowNoteId)
                }
            }
        }
    }
}

/** Shows the + and drag handle beside the hovered row on desktop, centered on its first [firstLineHeight] and placed against a view whose top is [viewTopInRoot] down the screen; [rowMenu] opens from the handle. */
@Composable
internal fun DatabaseRowGutterButtons(
    gutterState: RowGutterState,
    dragState: RowReorderDragState,
    viewTopInRoot: Float,
    firstLineHeight: Dp,
    onAddRow: (nextToRowId: String, isAfter: Boolean) -> Unit,
    onDrop: () -> Unit,
    rowMenu: @Composable (rowNoteId: String, menuState: DatabaseRowMenuState) -> Unit
) {
    val buttonsHoverSource = remember { MutableInteractionSource() }
    val areButtonsHovered by buttonsHoverSource.collectIsHoveredAsState()
    val density = LocalDensity.current
    val rowNoteId = gutterState.rowNoteId
    if (!isDesktopPlatform || rowNoteId == null || !gutterState.showsButtons(areButtonsHovered)) return

    val rowTop = with(density) { (gutterState.rowTopInRoot - viewTopInRoot).toDp() }
    Row(
        modifier = Modifier
            .inBlockGutter(contentStart = -BlockContentSidePadding, firstLineTop = rowTop, firstLineHeight = firstLineHeight)
            .hoverable(buttonsHoverSource)
    ) {
        if (dragState.isDragging) {
            Spacer(modifier = Modifier.width(AddBlockButtonWidth))
        } else {
            RowAddButton(rowNoteId = rowNoteId, onAddRow = onAddRow)
        }
        RowDragHandle(
            rowNoteId = rowNoteId,
            dragState = dragState,
            gutterState = gutterState,
            onDrop = onDrop,
            rowMenu = rowMenu
        )
        Spacer(modifier = Modifier.width(RowButtonsGapBeforeRows))
    }
}

/** Shows the + that adds a row below on click, or above on Shift-click. */
@Composable
private fun RowAddButton(rowNoteId: String, onAddRow: (nextToRowId: String, isAfter: Boolean) -> Unit) {
    val latestOnAddRow by rememberUpdatedState(onAddRow)
    val layoutRegistry = LocalBlockLayoutRegistry.current
    val buttonId = RowAddButtonIdPrefix + rowNoteId

    // Takes this + off the editor's list of block buttons when it hides.
    DisposableEffect(layoutRegistry, buttonId) {
        onDispose { layoutRegistry?.forgetAddButton(buttonId) }
    }
    HintLinesTooltip(
        linesWithBoldMarkedWords = listOf(
            stringResource(Res.string.editor_add_block_click_hint),
            stringResource(Res.string.database_add_row_shift_click_hint)
        )
    ) {
        Box(
            modifier = Modifier
                .size(AddBlockButtonWidth, BlockDragHandleHeight)
                .desktopPointerCursor(DesktopCursor.HAND)
                .onGloballyPositioned { coordinates -> layoutRegistry?.rememberAddButton(buttonId, coordinates) }
                .semantics(mergeDescendants = true) {
                    role = Role.Button
                    onClick {
                        latestOnAddRow(rowNoteId, true)
                        true
                    }
                }
                .pointerInput(rowNoteId) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        if (!currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
                        down.consume()
                        val addsAbove = currentEvent.keyboardModifiers.isShiftPressed
                        val release = waitForUpOrCancellation() ?: return@awaitEachGesture
                        release.consume()
                        latestOnAddRow(rowNoteId, !addsAbove)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(Res.drawable.plus),
                contentDescription = stringResource(Res.string.database_insert_row_below),
                tint = dragHandleIconColor(),
                modifier = Modifier.size(BlockAddIconSize)
            )
        }
    }
}

/** Shows the handle that drags the row to a new place, and opens [rowMenu] on click or right-click. */
@Composable
private fun RowDragHandle(
    rowNoteId: String,
    dragState: RowReorderDragState,
    gutterState: RowGutterState,
    onDrop: () -> Unit,
    rowMenu: @Composable (rowNoteId: String, menuState: DatabaseRowMenuState) -> Unit
) {
    val gestureCoordinates = remember { GestureCoordinates() }
    val latestOnDrop by rememberUpdatedState(onDrop)
    val layoutRegistry = LocalBlockLayoutRegistry.current
    val handleId = RowHandleIdPrefix + rowNoteId

    // Takes this handle off the editor's list of block buttons when it hides.
    DisposableEffect(layoutRegistry, handleId) {
        onDispose { layoutRegistry?.forgetHandle(handleId) }
    }

    IconTooltip(text = stringResource(Res.string.editor_drag_to_move)) {
        Box(
            modifier = Modifier
                .size(BlockDragHandleWidth, BlockDragHandleHeight)
                .desktopPointerCursor(DesktopCursor.HAND)
                .onGloballyPositioned { coordinates ->
                    gestureCoordinates.coordinates = coordinates
                    layoutRegistry?.rememberHandle(handleId, coordinates)
                }
                .opensMenuOnRightClick(isEnabled = true) { gutterState.menuState.showsMenu = true }
                .clickable(interactionSource = null, indication = null) { gutterState.menuState.showsMenu = true }
                .dragGesture(
                    key = rowNoteId,
                    isEnabled = true,
                    gestureCoordinates = gestureCoordinates,
                    onStart = { pointerInRoot, _, _ -> startDraggingRow(dragState, rowNoteId, pointerInRoot) },
                    onMove = { pointerInRoot -> dragState.pointerInRoot = pointerInRoot },
                    onDrop = { latestOnDrop() },
                    onCancel = { dragState.reset() }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.DragIndicator,
                contentDescription = stringResource(Res.string.database_move_row),
                tint = dragHandleIconColor(),
                modifier = Modifier.size(BlockDragHandleIconSize)
            )
            rowMenu(rowNoteId, gutterState.menuState)
        }
    }
}

/** Covers the gutter left of the rows on desktop, from the far edge of the editor's gutter to the rows, and shows the row buttons beside the row level with the mouse there; [modifier] must give it the view's size. */
@Composable
internal fun DatabaseRowGutterHoverArea(gutterState: RowGutterState, dragState: RowReorderDragState, modifier: Modifier = Modifier) {
    if (!isDesktopPlatform) return
    val areaCoordinates = remember { GestureCoordinates() }
    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .offset(x = -GutterHoverAreaStartBeforeView)
                .width(GutterHoverAreaWidth)
                .fillMaxHeight()
                .onGloballyPositioned { areaCoordinates.coordinates = it }
                .pointerInput(gutterState, dragState) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val pointer = event.changes.firstOrNull() ?: continue
                            val coordinates = areaCoordinates.coordinates
                            val rowNoteIdAtPointer = if (event.type == PointerEventType.Exit || coordinates == null) {
                                null
                            } else {
                                rowLevelWith(dragState, pointerYInRoot(coordinates, pointer.position))
                            }
                            gutterState.onGutterPointerAt(rowNoteIdAtPointer)
                        }
                    }
                }
        )
    }
}

/** Returns how far down the screen a point in the area with [coordinates] is. */
private fun pointerYInRoot(coordinates: LayoutCoordinates, positionInArea: Offset): Float =
    coordinates.localToRoot(positionInArea).y

/** Returns the row whose top and bottom are above and below [yInRoot], or null when no row is level with it. */
private fun rowLevelWith(dragState: RowReorderDragState, yInRoot: Float): String? {
    val rowAtY = dragState.rowBoundsInRoot.entries.firstOrNull { (_, bounds) -> yInRoot >= bounds.top && yInRoot < bounds.bottom }
    return rowAtY?.key
}

/** Starts dragging [rowNoteId] from [pointerInRoot], keeping the spot on the row where it was grabbed under the pointer. */
private fun startDraggingRow(dragState: RowReorderDragState, rowNoteId: String, pointerInRoot: Offset) {
    val rowBounds = dragState.rowBoundsInRoot[rowNoteId] ?: return
    val rowSize = IntSize(rowBounds.width.roundToInt(), rowBounds.height.roundToInt())
    dragState.startDrag(rowNoteId, pointerInRoot, pointerInRoot - rowBounds.topLeft, rowSize)
}
