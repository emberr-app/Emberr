package com.emberr.presentation.shared.editor.move

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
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
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.util.format.decimalText
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.system.triggerHapticFeedback
import com.emberr.presentation.shared.editor.columns.EditorListItem
import com.emberr.presentation.shared.editor.columns.EditorListItems
import com.emberr.presentation.shared.editor.columns.SingleBlockItem
import com.emberr.ui.theme.LocalAppIsDark
import kotlinx.coroutines.coroutineScope
import kotlin.math.roundToInt

private const val MovedBlockAlpha = 0.35f
private const val DraggedCopyAlpha = 0.55f
private const val MovedBlockFadeMillis = 150
private const val CollapsedBlockEdgeZoneFraction = 0.25f
private const val DropIntoBlockHighlightAlphaInDarkTheme = 0.15f
private const val DropIntoBlockHighlightAlphaInLightTheme = 0.1f
private val DropIntoBlockHighlightInset = 8.dp + if (isDesktopPlatform) 16.dp else 0.dp
private val CountBadgeMostRoomAbove = 8.dp

private class ListPlaceToKeepAfterDrop(
    val blockIdKeptInPlace: String?,
    val offsetOfKeptBlock: Int,
    val listIndexOfFirstItem: Int
)

data class BlockDropSpot(
    val target: BlockDropTarget,
    val indentationLevel: Int,
    val lineYInList: Float?
)

@Stable
class BlockDragState internal constructor(internal val listState: LazyListState) {
    var shownBlocks: List<NoteBlock> = emptyList()
        private set
    private var listItems = EditorListItems(emptyList())
    var topInsetPx = 0f

    var grabbedBlockId by mutableStateOf<String?>(null)
        private set
    var idsOfBlocksBeingMoved by mutableStateOf<Set<String>>(emptySet())
        private set
    var dropSpot by mutableStateOf<BlockDropSpot?>(null)
        private set
    var pointerInList by mutableStateOf(Offset.Zero)
        private set
    val isDragging: Boolean get() = grabbedBlockId != null
    var isHandleHiddenWhileTyping by mutableStateOf(false)
        internal set
    var idOfSelectedBlockBeingHeld: String? = null
        internal set

    internal var listCoordinates: LayoutCoordinates? = null
    internal var grabOffsetInBlock = Offset.Zero
        private set

    var draggedBlockIds by mutableStateOf<Set<String>>(emptySet())
        private set
    private var listPlaceToKeepAfterDrop: ListPlaceToKeepAfterDrop? = null
    private val layersOfBlocks = mutableMapOf<String, GraphicsLayer>()
    private val coordinatesOfBlocks = mutableMapOf<String, LayoutCoordinates>()
    private val coordinatesOfHandles = mutableMapOf<String, LayoutCoordinates>()

    fun showBlocks(blocks: List<NoteBlock>, items: EditorListItems) {
        if (blocks === shownBlocks && items === listItems) return
        shownBlocks = blocks
        listItems = items
        keepListPlaceAfterDrop()
    }

    fun startDragging(grabbedBlockId: String, blockIdsToMove: Set<String>, pointerInWindow: Offset) {
        val list = listCoordinates?.takeIf { it.isAttached } ?: return
        if (grabbedBlockId !in listItems.itemIndexByBlockId) return
        val pointer = list.windowToLocal(pointerInWindow)
        grabOffsetInBlock = pointer - topLeftOfBlockInList(grabbedBlockId, list, fallback = pointer)
        draggedBlockIds = blockIdsToMove
        idsOfBlocksBeingMoved = idsOfBlocksMovedTogether(shownBlocks, blockIdsToMove)
        this.grabbedBlockId = grabbedBlockId
        followPointer(pointer)
    }

    internal fun followPointer(pointer: Offset) {
        pointerInList = pointer
        dropSpot = dropSpotAt(pointer)
    }

    internal fun refreshDropSpot() {
        dropSpot = dropSpotAt(pointerInList)
    }

    internal fun drop(onDrop: (blockIds: Set<String>, target: BlockDropTarget) -> Boolean) {
        val spot = dropSpot
        if (spot == null) {
            stopDragging()
            return
        }
        val blockIds = draggedBlockIds
        val listPlaceToKeep = listPlaceToKeepAfterDropping(spot.target)
        stopDragging()
        if (onDrop(blockIds, spot.target)) listPlaceToKeepAfterDrop = listPlaceToKeep
    }

    private fun listPlaceToKeepAfterDropping(target: BlockDropTarget): ListPlaceToKeepAfterDrop? {
        val blockItems = listState.layoutInfo.visibleItemsInfo.filter { indexInListItems(it) != null }
        val firstBlockItem = blockItems.firstOrNull() ?: return null
        val listIndexOfFirstItem = firstBlockItem.index - (indexInListItems(firstBlockItem) ?: return null)
        val blockIdKeptInPlace = when (target) {
            is BlockDropTarget.BetweenBlocks -> target.afterBlockId
            is BlockDropTarget.IntoCollapsedBlock -> target.blockId
        }
        val indexOfKeptItem = if (blockIdKeptInPlace == null) 0 else listItems.itemIndexByBlockId[blockIdKeptInPlace]
        val keptItem = blockItems.firstOrNull { indexInListItems(it) == indexOfKeptItem }
        return keptItem?.let { ListPlaceToKeepAfterDrop(blockIdKeptInPlace, it.offset, listIndexOfFirstItem) }
    }

    private fun keepListPlaceAfterDrop() {
        val place = listPlaceToKeepAfterDrop ?: return
        listPlaceToKeepAfterDrop = null
        val indexOfKeptItem = if (place.blockIdKeptInPlace == null) 0 else listItems.itemIndexByBlockId[place.blockIdKeptInPlace] ?: return
        listState.requestScrollToItem(place.listIndexOfFirstItem + indexOfKeptItem, -place.offsetOfKeptBlock)
    }

    internal fun isDropTargetInside(blockId: String): Boolean =
        (dropSpot?.target as? BlockDropTarget.IntoCollapsedBlock)?.blockId == blockId

    internal fun stopDragging() {
        if (!isDragging) return
        grabbedBlockId = null
        idsOfBlocksBeingMoved = emptySet()
        dropSpot = null
        draggedBlockIds = emptySet()
    }

    fun isOnDragHandle(pointInWindow: Offset): Boolean =
        coordinatesOfHandles.values.any { it.isAttached && it.boundsInWindow().contains(pointInWindow) }

    internal fun rememberHandle(blockId: String, coordinates: LayoutCoordinates) {
        coordinatesOfHandles[blockId] = coordinates
    }

    internal fun forgetHandle(blockId: String) {
        coordinatesOfHandles.remove(blockId)
    }

    internal fun layerOfBlock(blockId: String): GraphicsLayer? = layersOfBlocks[blockId]

    internal fun boundsOfDraggedCopy(): Rect? {
        val layer = grabbedBlockId?.let { layersOfBlocks[it] } ?: return null
        return Rect(pointerInList - grabOffsetInBlock, layer.size.toSize())
    }

    internal fun rememberBlockLayer(blockId: String, layer: GraphicsLayer) {
        layersOfBlocks[blockId] = layer
    }

    internal fun rememberBlockCoordinates(blockId: String, coordinates: LayoutCoordinates) {
        coordinatesOfBlocks[blockId] = coordinates
    }

    internal fun forgetBlock(blockId: String, layer: GraphicsLayer) {
        if (layersOfBlocks[blockId] !== layer) return
        layersOfBlocks.remove(blockId)
        coordinatesOfBlocks.remove(blockId)
    }

    private fun topLeftOfBlockInList(blockId: String, list: LayoutCoordinates, fallback: Offset): Offset {
        val blockCoordinates = coordinatesOfBlocks[blockId]?.takeIf { it.isAttached } ?: return fallback
        return list.localPositionOf(blockCoordinates, Offset.Zero)
    }

    internal fun blockIdAt(pointer: Offset): String? {
        val layoutInfo = listState.layoutInfo
        val pointerYInItems = pointer.y + layoutInfo.viewportStartOffset
        val itemUnderPointer = layoutInfo.visibleItemsInfo
            .firstOrNull { pointerYInItems >= it.offset && pointerYInItems < it.offset + it.size }
            ?: return null
        return singleBlockOf(itemUnderPointer)?.id
    }

    private fun indexInListItems(item: LazyListItemInfo): Int? =
        (item.key as? String)?.let { listItems.itemIndexByKey[it] }

    private fun listItemOf(item: LazyListItemInfo): EditorListItem? = indexInListItems(item)?.let { listItems.items[it] }

    private fun singleBlockOf(item: LazyListItemInfo): NoteBlock? =
        (listItemOf(item) as? SingleBlockItem)?.shownBlock?.let { shownBlocks.getOrNull(it.index) }

    private fun dropSpotAt(pointer: Offset): BlockDropSpot? {
        val layoutInfo = listState.layoutInfo
        val blockItems = layoutInfo.visibleItemsInfo.filter { indexInListItems(it) != null }
        if (blockItems.isEmpty()) return null
        val pointerYInItems = pointer.y + layoutInfo.viewportStartOffset
        val dropIntoCollapsedBlock = collapsedBlockAt(pointerYInItems, blockItems)
            ?.let { blockId -> dropSpotFor(BlockDropTarget.IntoCollapsedBlock(blockId), lineYInList = null) }
        return dropIntoCollapsedBlock ?: dropSpotBetweenBlocksAt(pointerYInItems, blockItems, layoutInfo.viewportStartOffset)
    }

    private fun collapsedBlockAt(pointerYInItems: Float, blockItems: List<LazyListItemInfo>): String? {
        val itemUnderPointer = blockItems.firstOrNull { pointerYInItems >= it.offset && pointerYInItems < it.offset + it.size }
            ?: return null
        val block = singleBlockOf(itemUnderPointer) ?: return null
        if (!block.hidesItsChildren()) return null
        val edgeZone = itemUnderPointer.size * CollapsedBlockEdgeZoneFraction
        val isInMiddleOfRow = pointerYInItems > itemUnderPointer.offset + edgeZone &&
            pointerYInItems < itemUnderPointer.offset + itemUnderPointer.size - edgeZone
        return if (isInMiddleOfRow) block.id else null
    }

    private fun dropSpotBetweenBlocksAt(pointerYInItems: Float, blockItems: List<LazyListItemInfo>, viewportStartOffset: Int): BlockDropSpot? {
        val itemBelowPointer = blockItems.firstOrNull { it.offset + it.size / 2 > pointerYInItems }
        val afterBlockId: String?
        val lineYInItems: Int
        if (itemBelowPointer != null) {
            val indexOfFirstBlockBelow = listItemOf(itemBelowPointer)?.shownBlocks?.first()?.index ?: return null
            afterBlockId = shownBlocks.getOrNull(indexOfFirstBlockBelow - 1)?.id
            lineYInItems = itemBelowPointer.offset
        } else {
            val lastBlockItem = blockItems.last()
            afterBlockId = listItemOf(lastBlockItem)?.shownBlocks?.last()?.block?.id
            lineYInItems = lastBlockItem.offset + lastBlockItem.size
        }
        return dropSpotFor(BlockDropTarget.BetweenBlocks(afterBlockId), lineYInList = (lineYInItems - viewportStartOffset).toFloat())
    }

    private fun dropSpotFor(target: BlockDropTarget, lineYInList: Float?): BlockDropSpot? {
        val indentationLevel = indentationLevelForDrop(shownBlocks, draggedBlockIds, target) ?: return null
        return BlockDropSpot(target, indentationLevel, lineYInList)
    }
}

@Composable
fun rememberBlockDragState(listState: LazyListState): BlockDragState =
    remember(listState) { BlockDragState(listState) }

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
    return onGloballyPositioned { state.listCoordinates = it }
        .pointerInput(state) {
            coroutineScope {
                val autoScroll = DragAutoScroll(this, state.listState) { state.refreshDropSpot() }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val pressedBlockId = if (isDesktopPlatform) null else state.blockIdAt(down.position)
                    if (pressedBlockId != null && pressedBlockId in latestSelectedBlockIds()) {
                        state.idOfSelectedBlockBeingHeld = pressedBlockId
                    }
                    val longPressTime = down.uptimeMillis + viewConfiguration.longPressTimeoutMillis
                    var mayStartDragAfterLongPress = true
                    try {
                        while (true) {
                            val change = awaitPointerEvent(PointerEventPass.Initial).changes
                                .firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                            if (!state.isDragging) {
                                if (!change.pressed) return@awaitEachGesture
                                val hasMovedPastSlop = (change.position - down.position).getDistance() > viewConfiguration.touchSlop
                                if (pressedBlockId == null || !mayStartDragAfterLongPress || !hasMovedPastSlop) continue
                                mayStartDragAfterLongPress = false
                                val selectedIds = latestSelectedBlockIds()
                                val canStartDrag = change.uptimeMillis >= longPressTime &&
                                    pressedBlockId in selectedIds &&
                                    latestCanMoveBlock(pressedBlockId)
                                val list = state.listCoordinates?.takeIf { it.isAttached }
                                if (!canStartDrag || list == null) continue
                                triggerHapticFeedback()
                                state.startDragging(pressedBlockId, selectedIds, list.localToWindow(change.position))
                                if (!state.isDragging) continue
                            }
                            change.consume()
                            if (!change.pressed) {
                                state.drop(latestOnDrop)
                                return@awaitEachGesture
                            }
                            state.followPointer(change.position)
                            autoScroll.scrollAt(autoScrollSpeedAt(change.position.y, size.height.toFloat(), state.topInsetPx))
                        }
                    } finally {
                        state.idOfSelectedBlockBeingHeld = null
                        autoScroll.stop()
                        state.stopDragging()
                    }
                }
            }
        }
}

@Composable
fun Modifier.blockDragAppearance(state: BlockDragState, blockId: String): Modifier {
    val layer = rememberGraphicsLayer()
    DisposableEffect(state, blockId, layer) {
        state.rememberBlockLayer(blockId, layer)
        onDispose { state.forgetBlock(blockId, layer) }
    }
    val pinnableContainer = LocalPinnableContainer.current
    val isGrabbed = state.grabbedBlockId == blockId
    DisposableEffect(isGrabbed, pinnableContainer) {
        val pinnedBlock = if (isGrabbed) pinnableContainer?.pin() else null
        onDispose { pinnedBlock?.release() }
    }
    val blockAlpha by animateFloatAsState(
        targetValue = if (blockId in state.idsOfBlocksBeingMoved) MovedBlockAlpha else 1f,
        animationSpec = tween(MovedBlockFadeMillis)
    )
    val highlightAlpha = if (LocalAppIsDark.current) DropIntoBlockHighlightAlphaInDarkTheme else DropIntoBlockHighlightAlphaInLightTheme
    val highlightColor = MaterialTheme.colorScheme.primary.copy(alpha = highlightAlpha)
    return onPlaced { state.rememberBlockCoordinates(blockId, it) }
        .graphicsLayer { alpha = blockAlpha }
        .drawWithContent {
            layer.record { this@drawWithContent.drawContent() }
            drawLayer(layer)
            if (state.isDropTargetInside(blockId)) drawDropIntoBlockHighlight(highlightColor)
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
        val layer = state.layerOfBlock(grabbedBlockId) ?: return@Canvas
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
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .layout { measurable, constraints ->
                val badge = measurable.measure(constraints)
                layout(badge.width, badge.height) {
                    val copy = boundsOfDraggedCopy() ?: return@layout
                    val x = copy.right - BlockTextInsetAtNoIndent.toPx() - badge.width
                    val y = copy.top + minOf((copy.height - badge.height) / 2, CountBadgeMostRoomAbove.toPx())
                    badge.place(x.roundToInt(), y.roundToInt())
                }
            }
    )
}
