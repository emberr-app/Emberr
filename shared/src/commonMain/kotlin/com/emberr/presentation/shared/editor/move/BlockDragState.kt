// Tracks a block drag in the editor: what is dragged, where it would land, and the touch and mouse gestures that move it.
package com.emberr.presentation.shared.editor.move

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.selectionIdOfBlock
import com.emberr.domain.util.format.decimalText
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.system.triggerHapticFeedback
import com.emberr.presentation.shared.editor.ColumnRowItem
import com.emberr.presentation.shared.editor.DesktopExtraBlockPadding
import com.emberr.presentation.shared.editor.DrawnColumn
import com.emberr.presentation.shared.editor.EditorListItem
import com.emberr.presentation.shared.editor.EditorListItems
import com.emberr.presentation.shared.editor.components.DesktopCursor
import com.emberr.presentation.shared.editor.components.desktopPointerCursor
import com.emberr.ui.theme.LocalAppIsDark
import kotlinx.coroutines.coroutineScope
import kotlin.math.roundToInt

private const val MovedBlockAlpha = 0.35f
private const val DraggedCopyAlpha = 0.55f
private const val MovedBlockFadeMillis = 150
private const val DropIntoBlockHighlightAlphaInDarkTheme = 0.15f
private const val DropIntoBlockHighlightAlphaInLightTheme = 0.1f
private val DropIntoBlockHighlightInset = 8.dp + DesktopExtraBlockPadding
private val CountBadgeMostRoomAbove = 8.dp
private val CountBadgeGapFromBlockEnd = BlockTextInsetAtNoIndent + DesktopExtraBlockPadding

private class ScrollAnchor(
    val blockIdKeptInPlace: String?,
    val offsetOfKeptBlock: Int,
    val listIndexOfFirstItem: Int
)

data class BlockDropSpot(
    val target: BlockDropTarget,
    val indentationLevel: Int,
    val line: BlockDropLinePlace?
)

@Stable
class BlockDragState internal constructor(internal val listState: LazyListState, private val density: Density) {
    private var shownBlocks: List<NoteBlock> = emptyList()
    private var listItems = EditorListItems(emptyList())
    internal var topInsetPx = 0f

    var grabbedBlockId by mutableStateOf<String?>(null)
        private set
    var idsOfDraggedBlocksWithChildren by mutableStateOf<Set<String>>(emptySet())
        private set
    var dropSpot by mutableStateOf<BlockDropSpot?>(null)
        private set
    var pointerInList by mutableStateOf(Offset.Zero)
        private set
    val isDragging: Boolean get() = grabbedBlockId != null
    var isHandleHiddenWhileTyping by mutableStateOf(false)
        internal set
    internal var idOfSelectedBlockBeingHeld: String? = null
    internal var indentationLevelInNoteForDrop: (blockIds: Set<String>, target: BlockDropTarget) -> Int? = { _, _ -> null }
    internal var idsMovedTogetherWhenDragging: (blockIds: Set<String>) -> Set<String> = { blockIds -> blockIds }

    internal val layoutRegistry = BlockLayoutRegistry()
    internal var grabOffsetInBlock = Offset.Zero
        private set

    var draggedBlockIds by mutableStateOf<Set<String>>(emptySet())
        private set
    private var pendingScrollAnchor: ScrollAnchor? = null

    fun updateShownBlocks(blocks: List<NoteBlock>, items: EditorListItems) {
        if (blocks === shownBlocks && items === listItems) return
        shownBlocks = blocks
        listItems = items
        restoreScrollAnchor()
        if (isDragging) followChangedBlocksWhileDragging()
    }

    private fun followChangedBlocksWhileDragging() {
        if (grabbedBlockId !in listItems.itemIndexByBlockId) {
            stopDragging()
            return
        }
        idsOfDraggedBlocksWithChildren = idsMovedTogetherWhenDragging(draggedBlockIds)
        refreshDropSpot()
    }

    fun startDragging(grabbedBlockId: String, blockIdsToMove: Set<String>, pointerInWindow: Offset) {
        val list = layoutRegistry.listCoordinates?.takeIf { it.isAttached } ?: return
        if (grabbedBlockId !in listItems.itemIndexByBlockId) return
        val pointer = list.windowToLocal(pointerInWindow)
        grabOffsetInBlock = pointer - layoutRegistry.topLeftOfBlockInList(grabbedBlockId, list, fallback = pointer)
        draggedBlockIds = blockIdsToMove
        idsOfDraggedBlocksWithChildren = idsMovedTogetherWhenDragging(blockIdsToMove)
        this.grabbedBlockId = grabbedBlockId
        followPointer(pointer)
    }

    internal fun followPointer(pointer: Offset) {
        pointerInList = pointer
        dropSpot = dropSpotFinder().dropSpotAt(pointer)
    }

    internal fun refreshDropSpot() {
        dropSpot = dropSpotFinder().dropSpotAt(pointerInList)
    }

    internal fun blockIdAt(pointer: Offset): String? = dropSpotFinder().blockIdAt(pointer)

    /** Gives the id a row is selected under: a Callout 2's top row stands for its whole box. */
    internal fun selectionIdOf(blockId: String): String = shownBlocks.selectionIdOfBlock(blockId)

    private fun dropSpotFinder() = BlockDropSpotFinder(
        listState = listState,
        density = density,
        layoutRegistry = layoutRegistry,
        shownBlocks = shownBlocks,
        listItems = listItems,
        draggedBlockIds = draggedBlockIds,
        indentationLevelInNoteForDrop = indentationLevelInNoteForDrop
    )

    internal fun drop(onDrop: (blockIds: Set<String>, target: BlockDropTarget) -> Boolean) {
        val spot = dropSpot
        if (spot == null) {
            stopDragging()
            return
        }
        val blockIds = draggedBlockIds
        val scrollAnchor = scrollAnchorForDrop(spot.target)
        stopDragging()
        if (onDrop(blockIds, spot.target)) pendingScrollAnchor = scrollAnchor
    }

    private fun scrollAnchorForDrop(target: BlockDropTarget): ScrollAnchor? {
        val blockItems = listState.layoutInfo.visibleItemsInfo.filter { listItems.indexOfVisibleItem(it) != null }
        val firstBlockItem = blockItems.firstOrNull() ?: return null
        val listIndexOfFirstItem = firstBlockItem.index - (listItems.indexOfVisibleItem(firstBlockItem) ?: return null)
        val blockIdKeptInPlace = when (target) {
            is BlockDropTarget.BetweenBlocks -> target.afterBlockId
            is BlockDropTarget.IntoCollapsedBlock -> target.blockId
            is BlockDropTarget.IntoColumn -> target.afterBlockId ?: firstBlockIdInColumn(target.columnId) ?: return null
            is BlockDropTarget.BesideBlock -> target.blockId
        }
        val indexOfKeptItem = if (blockIdKeptInPlace == null) 0 else listItems.itemIndexByBlockId[blockIdKeptInPlace]
        val keptItem = blockItems.firstOrNull { listItems.indexOfVisibleItem(it) == indexOfKeptItem }
        return keptItem?.let { ScrollAnchor(blockIdKeptInPlace, it.offset, listIndexOfFirstItem) }
    }

    /** Finds the first block shown in a column, which may sit in a row on the page or in an inner row. */
    private fun firstBlockIdInColumn(columnId: String): String? =
        drawnColumnWithId(columnId, listItems.items)?.shownBlocks?.firstOrNull()?.block?.id

    /** Finds the drawn column with this id among the rows in these items and the inner rows of their columns. */
    private fun drawnColumnWithId(columnId: String, items: List<EditorListItem>): DrawnColumn? {
        for (row in items.filterIsInstance<ColumnRowItem>()) {
            for (column in row.columns) {
                if (column.id == columnId) return column
                drawnColumnWithId(columnId, column.items)?.let { return it }
            }
        }
        return null
    }

    private fun restoreScrollAnchor() {
        val anchor = pendingScrollAnchor ?: return
        pendingScrollAnchor = null
        val indexOfKeptItem = if (anchor.blockIdKeptInPlace == null) 0 else listItems.itemIndexByBlockId[anchor.blockIdKeptInPlace] ?: return
        listState.requestScrollToItem(anchor.listIndexOfFirstItem + indexOfKeptItem, -anchor.offsetOfKeptBlock)
    }

    internal fun isDropTargetInside(blockId: String): Boolean =
        (dropSpot?.target as? BlockDropTarget.IntoCollapsedBlock)?.blockId == blockId

    internal fun stopDragging() {
        if (!isDragging) return
        grabbedBlockId = null
        idsOfDraggedBlocksWithChildren = emptySet()
        dropSpot = null
        draggedBlockIds = emptySet()
    }

    internal fun boundsOfDraggedCopy(): Rect? {
        val layer = grabbedBlockId?.let { layoutRegistry.layerOfBlock(it) } ?: return null
        return Rect(pointerInList - grabOffsetInBlock, layer.size.toSize())
    }
}

@Composable
fun rememberBlockDragState(listState: LazyListState): BlockDragState {
    val density = LocalDensity.current
    return remember(listState, density) { BlockDragState(listState, density) }
}

/** Follows a block drag over the list and drops it on release; on phones a long press on a selected block starts the drag. */
@Composable
fun Modifier.movesDraggedBlocks(
    state: BlockDragState,
    selectedBlockIds: () -> Set<String>,
    canMoveBlock: (blockId: String) -> Boolean,
    onDrop: (blockIds: Set<String>, target: BlockDropTarget) -> Boolean
): Modifier {
    val latestSelectedBlockIds by rememberUpdatedState(selectedBlockIds)
    val latestCanMoveBlock by rememberUpdatedState(canMoveBlock)
    val latestOnDrop by rememberUpdatedState(onDrop)
    return onGloballyPositioned { state.layoutRegistry.listCoordinates = it }
        .then(if (state.isDragging) Modifier.desktopPointerCursor(DesktopCursor.HAND, overrideDescendants = true) else Modifier)
        .pointerInput(state) {
            coroutineScope {
                val autoScroll = DragAutoScroll(this, state.listState) { state.refreshDropSpot() }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val pressedBlockId = if (isDesktopPlatform) null else state.blockIdAt(down.position)
                    if (pressedBlockId != null && state.selectionIdOf(pressedBlockId) in latestSelectedBlockIds()) {
                        state.idOfSelectedBlockBeingHeld = pressedBlockId
                    }
                    try {
                        val dragStart = awaitLongPressDragStart(
                            down = down,
                            pressedBlockId = pressedBlockId,
                            state = state,
                            selectedBlockIds = { latestSelectedBlockIds() },
                            canMoveBlock = { blockId -> latestCanMoveBlock(blockId) }
                        ) ?: return@awaitEachGesture
                        followDragUntilRelease(dragStart, state, autoScroll, onDrop = { blockIds, target -> latestOnDrop(blockIds, target) })
                    } finally {
                        state.idOfSelectedBlockBeingHeld = null
                        autoScroll.stop()
                        state.stopDragging()
                    }
                }
            }
        }
}

/** Waits for a long press that then moves on a selected block, starts the drag, and gives back that pointer change, or null when the touch ends first. */
private suspend fun AwaitPointerEventScope.awaitLongPressDragStart(
    down: PointerInputChange,
    pressedBlockId: String?,
    state: BlockDragState,
    selectedBlockIds: () -> Set<String>,
    canMoveBlock: (blockId: String) -> Boolean
): PointerInputChange? {
    val longPressTime = down.uptimeMillis + viewConfiguration.longPressTimeoutMillis
    var hasCheckedLongPress = false
    while (true) {
        val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: return null
        if (state.isDragging) return change
        if (!change.pressed) return null
        val hasMovedPastSlop = (change.position - down.position).getDistance() > viewConfiguration.touchSlop
        if (pressedBlockId == null || hasCheckedLongPress || !hasMovedPastSlop) continue
        hasCheckedLongPress = true
        val selectedIds = selectedBlockIds()
        val pressedSelectionId = state.selectionIdOf(pressedBlockId)
        val canStartDrag = change.uptimeMillis >= longPressTime &&
            pressedSelectionId in selectedIds &&
            canMoveBlock(pressedSelectionId)
        val list = state.layoutRegistry.listCoordinates?.takeIf { it.isAttached }
        if (!canStartDrag || list == null) continue
        triggerHapticFeedback()
        state.startDragging(pressedBlockId, selectedIds, list.localToWindow(change.position))
        if (state.isDragging) return change
    }
}

private suspend fun AwaitPointerEventScope.followDragUntilRelease(
    dragStart: PointerInputChange,
    state: BlockDragState,
    autoScroll: DragAutoScroll,
    onDrop: (blockIds: Set<String>, target: BlockDropTarget) -> Boolean
) {
    var change = dragStart
    while (true) {
        change.consume()
        if (!change.pressed) {
            state.drop(onDrop)
            return
        }
        state.followPointer(change.position)
        autoScroll.scrollAt(autoScrollSpeedAt(change.position.y, size.height.toFloat(), state.topInsetPx))
        change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == dragStart.id } ?: return
        if (!state.isDragging) return
    }
}

@Composable
fun Modifier.blockDragAppearance(state: BlockDragState, blockId: String): Modifier {
    val layer = rememberGraphicsLayer()
    DisposableEffect(state, blockId, layer) {
        state.layoutRegistry.rememberBlockLayer(blockId, layer)
        onDispose { state.layoutRegistry.forgetBlock(blockId, layer) }
    }
    val pinnableContainer = LocalPinnableContainer.current
    val isGrabbed = state.grabbedBlockId == blockId
    DisposableEffect(isGrabbed, pinnableContainer) {
        val pinnedBlock = if (isGrabbed) pinnableContainer?.pin() else null
        onDispose { pinnedBlock?.release() }
    }
    val blockAlpha by animateFloatAsState(
        targetValue = if (blockId in state.idsOfDraggedBlocksWithChildren) MovedBlockAlpha else 1f,
        animationSpec = tween(MovedBlockFadeMillis)
    )
    val highlightAlpha = if (LocalAppIsDark.current) DropIntoBlockHighlightAlphaInDarkTheme else DropIntoBlockHighlightAlphaInLightTheme
    val highlightColor = MaterialTheme.colorScheme.primary.copy(alpha = highlightAlpha)
    val isDropTarget by remember(state, blockId) { derivedStateOf { state.isDropTargetInside(blockId) } }
    return onPlaced { state.layoutRegistry.rememberBlockCoordinates(blockId, it) }
        .graphicsLayer { alpha = blockAlpha }
        .drawWithContent {
            layer.record { this@drawWithContent.drawContent() }
            drawLayer(layer)
            if (isDropTarget) drawDropIntoBlockHighlight(highlightColor)
        }
}

private fun DrawScope.drawDropIntoBlockHighlight(color: Color) {
    val inset = DropIntoBlockHighlightInset.toPx()
    if (size.width <= inset * 2) return
    drawRect(color = color, topLeft = Offset(inset, 0f), size = Size(size.width - inset * 2, size.height))
}

@Composable
fun BlockDraggedCopy(state: BlockDragState) {
    val grabbedBlockId = state.grabbedBlockId ?: return
    Canvas(modifier = Modifier.fillMaxSize().graphicsLayer { alpha = DraggedCopyAlpha }) {
        val layer = state.layoutRegistry.layerOfBlock(grabbedBlockId) ?: return@Canvas
        val topLeft = state.pointerInList - state.grabOffsetInBlock
        translate(left = topLeft.x, top = topLeft.y) { drawLayer(layer) }
    }
    val draggedBlockCount = state.draggedBlockIds.size
    if (draggedBlockCount > 1) {
        DraggedBlockCountBadge(draggedBlockCount, boundsOfDraggedCopy = state::boundsOfDraggedCopy)
    }
}

@Composable
private fun DraggedBlockCountBadge(count: Int, boundsOfDraggedCopy: () -> Rect?) {
    Text(
        text = decimalText(count.toDouble(), minimumFractionDigits = 0, maximumFractionDigits = 0),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .layout { measurable, constraints ->
                val badge = measurable.measure(constraints)
                layout(badge.width, badge.height) {
                    val copy = boundsOfDraggedCopy() ?: return@layout
                    val x = copy.right - CountBadgeGapFromBlockEnd.toPx() - badge.width
                    val y = copy.top + minOf((copy.height - badge.height) / 2, CountBadgeMostRoomAbove.toPx())
                    badge.place(x.roundToInt(), y.roundToInt())
                }
            }
    )
}
