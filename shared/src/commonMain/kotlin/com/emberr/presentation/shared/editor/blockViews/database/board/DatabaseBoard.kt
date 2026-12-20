// The Board view of a database block: group columns, cards and dragging cards between groups.
package com.emberr.presentation.shared.editor.blockViews.database.board

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.emberr.domain.database.DatabaseBoardGroup
import com.emberr.domain.database.DatabaseBoardGroupValue
import com.emberr.domain.database.DatabaseRow
import com.emberr.domain.database.groupByColumn
import com.emberr.domain.database.hiddenIn
import com.emberr.domain.database.inManualOrder
import com.emberr.domain.database.loadedRows
import com.emberr.domain.database.manualRowOrderAfterDrop
import com.emberr.domain.database.rowWithId
import com.emberr.domain.database.shownIn
import com.emberr.domain.database.withCellMovedBetweenGroups
import com.emberr.domain.database.withItemMovedBefore
import com.emberr.domain.database.withRowShownAs
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseCardSize
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.DatabaseView
import com.emberr.domain.model.cleanPropertyTagName
import com.emberr.domain.model.tagPoolKey
import com.emberr.domain.model.valueTypeOf
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.buttons.LoadMoreButton
import com.emberr.presentation.shared.components.controls.EmberrTextField
import com.emberr.presentation.shared.components.drag.GestureCoordinates
import com.emberr.presentation.shared.components.drag.dragGesture
import com.emberr.presentation.shared.components.drag.scrollWhenPointerNearEdges
import com.emberr.presentation.shared.components.layout.EmberrHorizontalScrollbar
import com.emberr.presentation.shared.components.menus.EmberrDesktopNameMenuContent
import com.emberr.presentation.shared.components.menus.MenuAtTap
import com.emberr.presentation.shared.components.menus.menuTapAnchor
import com.emberr.presentation.shared.components.menus.mobileMenuArea
import com.emberr.presentation.shared.components.menus.mobileMenuTrigger
import com.emberr.presentation.shared.components.menus.rememberMenuTapAnchor
import com.emberr.presentation.shared.components.menus.rememberMobileMenuAnchor
import com.emberr.presentation.shared.components.visuals.customEmberrShadow
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseActionsMenu
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseAddRowButton
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseBlockEditor
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseBoardGroupLabel
import com.emberr.presentation.shared.editor.blockViews.database.rows.DatabaseCardDimensions
import com.emberr.presentation.shared.editor.blockViews.database.rows.DatabaseCardShape
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseDropIndicator
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenu
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuButtons
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuContent
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuLayer
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuOption
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseOptionIcon
import com.emberr.presentation.shared.editor.blockViews.database.rows.DatabaseRowCard
import com.emberr.presentation.shared.editor.blockViews.database.rows.DatabaseRowSelection
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseSidePadding
import com.emberr.presentation.shared.editor.blockViews.database.rows.rememberDatabaseRowMenuState
import com.emberr.presentation.shared.editor.blockViews.database.DesktopDatabaseMenuMaxWidth
import com.emberr.presentation.shared.editor.blockViews.database.DraggedItemShadowElevation
import com.emberr.presentation.shared.editor.blockViews.database.DraggedItemSourceAlpha
import com.emberr.presentation.shared.editor.blockViews.database.DraggedItemZIndex
import com.emberr.presentation.shared.editor.blockViews.database.DropIndicatorThickness
import com.emberr.presentation.shared.editor.blockViews.database.ForgetPendingDropWhenSaved
import com.emberr.presentation.shared.editor.blockViews.database.rows.dimensions
import com.emberr.presentation.shared.editor.blockViews.database.displayLabelOf
import com.emberr.presentation.shared.editor.blockViews.database.draggedSourceAlpha
import com.emberr.presentation.shared.editor.blockViews.database.labelText
import com.emberr.presentation.shared.editor.blockViews.database.openActionsMenu
import com.emberr.presentation.shared.editor.blockViews.database.rememberGroupCalculationLabel
import com.emberr.presentation.shared.editor.blockViews.database.rememberRowGroups
import com.emberr.presentation.shared.editor.blockViews.database.rememberVerticalDragAutoScroll
import com.emberr.presentation.shared.editor.blockViews.database.rows.slidesToNewPlace
import com.emberr.presentation.shared.editor.blockViews.database.verticalDragAutoScroll
import com.emberr.presentation.shared.editor.blockViews.property.PropertyTagColorChoices
import com.emberr.presentation.shared.editor.blockViews.property.rememberPropertyTagColor
import com.emberr.presentation.shared.editor.blockViews.property.rememberPropertyTagColorName
import com.emberr.ui.theme.paperGrainIgnoresScrollInside
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.chevron_right
import emberr.shared.generated.resources.common_cancel
import emberr.shared.generated.resources.database_add
import emberr.shared.generated.resources.database_add_a_group
import emberr.shared.generated.resources.database_board_needs_group_column
import emberr.shared.generated.resources.database_collapse_group
import emberr.shared.generated.resources.database_color
import emberr.shared.generated.resources.database_expand_group
import emberr.shared.generated.resources.database_group_name
import emberr.shared.generated.resources.database_group_name_taken
import emberr.shared.generated.resources.database_hidden_groups
import emberr.shared.generated.resources.database_hide_group
import emberr.shared.generated.resources.database_new_group
import emberr.shared.generated.resources.eye_closed
import emberr.shared.generated.resources.minimize_2
import emberr.shared.generated.resources.palette
import emberr.shared.generated.resources.plus
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private val BoardColumnGap = 12.dp
private val BoardColumnPadding = 6.dp
private val CollapsedColumnWidth = 48.dp
private val BoardEdgeScrollZone = 56.dp
private val VerticalLabelMaxLength = 240.dp
private val BoardColumnShape = RoundedCornerShape(10.dp)
private val BoardCardGap = 8.dp
private const val OptionGroupBackgroundAlpha = 0.18f
private const val NeutralGroupBackgroundAlpha = 0.04f
private const val DropTargetShadeAlpha = 0.08f
private val BoardItemShape = RoundedCornerShape(8.dp)
private val MissingGroupColumnVerticalPadding = 12.dp
private val ScrollbarTopPadding = 4.dp
private val GroupHeaderHorizontalPadding = 6.dp
private val GroupHeaderVerticalPadding = 4.dp
private val GroupHeaderItemGap = 8.dp
private val ColorChoicesVerticalPadding = 8.dp
private val CollapsedColumnVerticalPadding = 10.dp
private val CollapsedColumnItemGap = 10.dp
private val ExpandIconSize = 14.dp
private const val QuarterTurnDegrees = 90f
private val HiddenGroupsGap = 4.dp
private val HiddenGroupsTitleHorizontalPadding = 6.dp
private val HiddenGroupsTitleVerticalPadding = 4.dp
private val HiddenGroupRowPadding = 6.dp
private val AddGroupButtonHorizontalPadding = 8.dp
private val AddGroupButtonVerticalPadding = 6.dp
private val AddGroupIconSize = 16.dp
private val AddGroupIconGap = 6.dp
private val NewGroupFieldVerticalPadding = 6.dp
private val NameTakenMessagePadding = 4.dp

/** Returns how wide a board column is for this card size. */
private fun DatabaseCardSize.boardColumnWidth(): Dp = when (this) {
    DatabaseCardSize.SMALL -> 200.dp
    DatabaseCardSize.MEDIUM -> 260.dp
    DatabaseCardSize.LARGE -> 320.dp
}

/** Returns the option name of an option group, or null for no group or any other kind of group. */
private fun optionNameOf(group: DatabaseBoardGroup?): String? {
    if (group == null) return null
    val value = group.value
    return if (value is DatabaseBoardGroupValue.Option) value.name else null
}

/** Where a dragged card would land: its group, the row it goes before, and the group's last other row for dropping at the end. */
private data class CardDropSpot(
    val group: DatabaseBoardGroup,
    val beforeRowId: String?,
    val lastOtherRowId: String?
)

/** Shows the rows as cards in one column per group, which can be dragged between groups and reordered; the columns scroll sideways to the block's edges and rest in line with its title. */
@Composable
internal fun DatabaseBoard(
    block: DatabaseBlock,
    view: DatabaseView,
    rows: List<DatabaseRow>,
    newRowIds: List<String>,
    inSelectionMode: Boolean,
    isLocked: Boolean,
    editor: DatabaseBlockEditor,
    rowSelection: DatabaseRowSelection,
    onOpenRow: (String) -> Unit,
    runAfterKeyboardCloses: (() -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val blocksEdits = inSelectionMode || isLocked
    val groupColumn = block.groupByColumn(view)
    val valueType = if (groupColumn == null) null else block.valueTypeOf(groupColumn)
    if (groupColumn == null || valueType == null) {
        Text(
            text = stringResource(Res.string.database_board_needs_group_column),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.outline,
            modifier = modifier.padding(horizontal = DatabaseSidePadding, vertical = MissingGroupColumnVerticalPadding)
        )
        return
    }

    val tagPoolKey = groupColumn.tagPoolKey
    val usesManualOrder = view.sorts.isEmpty()
    var pendingDrop by remember(view.id) { mutableStateOf<PendingBoardDrop?>(null) }
    val shownRows = remember(rows, pendingDrop) { rows.withRowShownAs(pendingDrop?.movedRow) }
    val shownManualRowOrder = pendingDrop?.manualRowOrder ?: view.manualRowOrder
    val orderedRows = remember(shownRows, usesManualOrder, shownManualRowOrder) {
        if (usesManualOrder) shownRows.inManualOrder(shownManualRowOrder) else shownRows
    }
    val groups = rememberRowGroups(orderedRows, groupColumn, valueType, view.dateGrouping, editor)
    val groupsByKey = groups.associateBy { it.key }
    val shownGroups = groups.shownIn(view)
    val hiddenGroups = groups.hiddenIn(view)
    val shownOptionGroups = shownGroups.filter { it.value is DatabaseBoardGroupValue.Option }
    val canReorderColumns = tagPoolKey != null && valueType.holdsTags && !blocksEdits
    val columnLabel = block.displayLabelOf(groupColumn)
    val columnWidth = view.cardSize.boardColumnWidth()
    val cardDimensions = view.cardSize.dimensions().copy(width = columnWidth - BoardColumnPadding * 2)
    val calculationLabel = rememberGroupCalculationLabel(block, view)
    val loadedCardCounts = remember(view.id, view.loadLimit) { mutableStateMapOf<String, Int>() }

    val dragState = remember { BoardDragState() }
    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    var boardOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var boardSize by remember { mutableStateOf(IntSize.Zero) }
    val autoScroll = rememberVerticalDragAutoScroll(isDragging = dragState.isDraggingCard, pointerInRoot = { dragState.pointerInRoot })

    val latestGroups by rememberUpdatedState(groups)
    val latestShownOptionGroups by rememberUpdatedState(shownOptionGroups)
    val latestOrderedRows by rememberUpdatedState(orderedRows)
    val orderedRowIds = remember(orderedRows) { orderedRows.map { it.noteId } }
    val latestView by rememberUpdatedState(view)
    val latestGroupColumn by rememberUpdatedState(groupColumn)
    val latestTagPoolKey by rememberUpdatedState(tagPoolKey)
    val latestUsesManualOrder by rememberUpdatedState(usesManualOrder)
    val latestNewRowIds by rememberUpdatedState(newRowIds)

    ForgetPendingDropWhenSaved(
        pendingDrop,
        rows,
        view.manualRowOrder,
        isSaved = { drop -> savedBoardShows(drop, rows, view.manualRowOrder, groupColumn) },
        onForget = { pendingDrop = null }
    )

    /** Returns the cards of a group that are loaded so far, plus rows that were just added. */
    fun loadedCardsOf(group: DatabaseBoardGroup): List<DatabaseRow> =
        group.rows.loadedRows(loadedCardCounts[group.key] ?: latestView.loadLimit, latestNewRowIds)

    /** Returns the group with [groupKey] from the newest groups, or null when it is gone. */
    fun latestGroupWithKey(groupKey: String?): DatabaseBoardGroup? = latestGroups.firstOrNull { it.key == groupKey }

    /** Returns the group under the pointer and the card the dragged card would land before, or null when not over a group. */
    fun cardDropSpot(): CardDropSpot? {
        val draggedRowId = dragState.draggedRowNoteId ?: return null
        val targetGroup = latestGroupWithKey(dragState.columnUnderPointer()) ?: return null
        val otherRows = loadedCardsOf(targetGroup).filter { it.noteId != draggedRowId }
        val beforeRow = otherRows.firstOrNull { row ->
            val bounds = dragState.cardBoundsInRoot[cardBoundsKey(targetGroup.key, row.noteId)]
            bounds != null && bounds.center.y > dragState.pointerInRoot.y
        }
        return CardDropSpot(group = targetGroup, beforeRowId = beforeRow?.noteId, lastOtherRowId = otherRows.lastOrNull()?.noteId)
    }

    /** Returns the key of the option column the dragged column would land before, or null for the end. */
    fun columnDropBeforeKey(): String? {
        val draggedKey = dragState.draggedColumnKey
        return latestShownOptionGroups.filter { it.key != draggedKey }.firstOrNull { group ->
            val bounds = dragState.columnBoundsInRoot[group.key]
            bounds != null && bounds.center.x > dragState.pointerInRoot.x
        }?.key
    }

    /** Shows the card of [rowNoteId] in [toGroup] and in [newManualRowOrder] at once, before the save of its drop comes back. */
    fun showDropBeforeSave(rowNoteId: String, fromGroup: DatabaseBoardGroup, toGroup: DatabaseBoardGroup, newManualRowOrder: List<String>?) {
        val movesGroup = fromGroup.value != toGroup.value
        if (!movesGroup && newManualRowOrder == null) return
        val row = latestOrderedRows.rowWithId(rowNoteId)
        val movedRow = if (row != null && movesGroup) row.withCellMovedBetweenGroups(latestGroupColumn, fromGroup.value, toGroup.value) else null
        pendingDrop = PendingBoardDrop(movedRow = movedRow, manualRowOrder = newManualRowOrder)
    }

    /** Glides the lifted copy of the dropped card of [rowNoteId] from [startBounds] into the group with [groupKey]. */
    fun settleDroppedCard(rowNoteId: String, groupKey: String, startBounds: Rect) {
        val collapsedColumnBounds = if (groupKey in latestView.collapsedGroupKeys) dragState.columnBoundsInRoot[groupKey] else null
        // Starts right away so the copy is still under the pointer on the next frame, then glides in the board's own scope.
        coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) { dragState.settle(rowNoteId, groupKey, startBounds, collapsedColumnBounds) }
    }

    /** Moves the dragged card to the group and place it was dropped on and shows it there before the save; a drop outside the groups goes back. */
    fun dropDraggedCard() {
        val rowNoteId = dragState.draggedRowNoteId
        val fromGroup = latestGroupWithKey(dragState.draggedFromGroupKey)
        val spot = cardDropSpot()
        val startBounds = dragState.liftedBoundsInRoot()
        if (rowNoteId != null && fromGroup != null && spot != null) {
            val currentView = latestView
            val newManualRowOrder = if (latestUsesManualOrder) {
                val shownRowIds = latestOrderedRows.map { it.noteId }
                val shownRowIdSet = shownRowIds.toSet()
                val currentOrder = shownRowIds + currentView.manualRowOrder.filterNot { it in shownRowIdSet }
                val orderAfterDrop = manualRowOrderAfterDrop(shownRowIds, currentView.manualRowOrder, rowNoteId, spot.beforeRowId, spot.lastOtherRowId)
                if (orderAfterDrop != currentOrder) orderAfterDrop else null
            } else {
                null
            }
            showDropBeforeSave(rowNoteId, fromGroup, spot.group, newManualRowOrder)
            settleDroppedCard(rowNoteId, spot.group.key, startBounds)
            editor.moveCard(block.id, currentView.id, rowNoteId, latestGroupColumn, fromGroup.value, spot.group.value, newManualRowOrder)
        } else if (rowNoteId != null && fromGroup != null) {
            settleDroppedCard(rowNoteId, fromGroup.key, startBounds)
        }
        dragState.reset()
    }

    /** Saves the new order of the option columns after one is dragged to another place. */
    fun dropDraggedColumn() {
        val draggedKey = dragState.draggedColumnKey
        val draggedName = optionNameOf(latestGroupWithKey(draggedKey))
        val currentTagPoolKey = latestTagPoolKey
        if (draggedName != null && currentTagPoolKey != null) {
            val optionNames = latestGroups.mapNotNull { optionNameOf(it) }
            val beforeName = optionNameOf(latestGroupWithKey(columnDropBeforeKey()))
            val lastShownName = optionNameOf(latestShownOptionGroups.lastOrNull { it.key != draggedKey })
            val namesWithoutDragged = optionNames - draggedName
            val anchorName = when {
                beforeName != null -> beforeName
                lastShownName != null -> namesWithoutDragged.getOrNull(namesWithoutDragged.indexOf(lastShownName) + 1)
                else -> null
            }
            val newOrder = optionNames.withItemMovedBefore(draggedName, anchorName)
            if (newOrder != optionNames) editor.reorderGroupOptions(currentTagPoolKey, newOrder)
        }
        dragState.reset()
    }

    // Scrolls the board sideways while a dragged card is near its left or right edge.
    LaunchedEffect(dragState.isDragging) {
        val edgeZonePx = with(density) { BoardEdgeScrollZone.toPx() }
        while (dragState.isDragging) {
            val pointerX = dragState.pointerInRoot.x - boardOriginInRoot.x
            scrollState.scrollWhenPointerNearEdges(pointerX, boardSize.width, edgeZonePx)
            withFrameNanos { }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .verticalDragAutoScroll(autoScroll)
            .onGloballyPositioned { coordinates ->
                boardOriginInRoot = coordinates.positionInRoot()
                boardSize = coordinates.size
            }
    ) {
        Column {
            Row(
                modifier = Modifier.paperGrainIgnoresScrollInside().horizontalScroll(scrollState).padding(horizontal = DatabaseSidePadding),
                horizontalArrangement = Arrangement.spacedBy(BoardColumnGap),
                verticalAlignment = Alignment.Top
            ) {
                shownGroups.forEach { group ->
                    key(group.key) {
                        val isDropTarget = dragState.isDraggingCard &&
                            dragState.draggedFromGroupKey != group.key &&
                            dragState.columnUnderPointer() == group.key
                        if (group.key in view.collapsedGroupKeys) {
                            DatabaseCollapsedBoardColumn(
                                group = group,
                                columnLabel = columnLabel,
                                tagPoolKey = tagPoolKey,
                                isDropTarget = isDropTarget,
                                inSelectionMode = blocksEdits,
                                dragState = dragState,
                                onExpand = { editor.changeView(block.id, view.id) { it.copy(collapsedGroupKeys = it.collapsedGroupKeys - group.key) } }
                            )
                        } else {
                            DatabaseBoardColumn(
                                block = block,
                                view = view,
                                group = group,
                                groupColumn = groupColumn,
                                columnLabel = columnLabel,
                                tagPoolKey = tagPoolKey,
                                width = columnWidth,
                                cardDimensions = cardDimensions,
                                loadedCards = loadedCardsOf(group),
                                calculationLabel = calculationLabel(group.rows),
                                isDropTarget = isDropTarget,
                                canBeDragged = canReorderColumns && group.value is DatabaseBoardGroupValue.Option,
                                inSelectionMode = blocksEdits,
                                canOpenCards = !inSelectionMode,
                                dragState = dragState,
                                editor = editor,
                                shownRowIds = orderedRowIds,
                                rowSelection = rowSelection,
                                onOpenRow = onOpenRow,
                                onDropCard = { dropDraggedCard() },
                                onDropColumn = { dropDraggedColumn() },
                                onLoadMore = {
                                    loadedCardCounts[group.key] = (loadedCardCounts[group.key] ?: view.loadLimit) + view.loadLimit
                                },
                                runAfterKeyboardCloses = runAfterKeyboardCloses
                            )
                        }
                    }
                }

                if (valueType.holdsTags && tagPoolKey != null && !blocksEdits) {
                    DatabaseAddGroupButton(
                        existingNames = groups.mapNotNull { optionNameOf(it) },
                        onAdd = { name -> editor.addGroupOption(tagPoolKey, name) },
                        runAfterKeyboardCloses = runAfterKeyboardCloses
                    )
                }

                if (hiddenGroups.isNotEmpty()) {
                    DatabaseHiddenGroupsColumn(
                        hiddenGroups = hiddenGroups,
                        columnLabel = columnLabel,
                        tagPoolKey = tagPoolKey,
                        width = columnWidth,
                        inSelectionMode = blocksEdits,
                        onShowGroup = { groupKey ->
                            editor.changeView(block.id, view.id) { it.copy(hiddenGroupKeys = it.hiddenGroupKeys - groupKey) }
                        }
                    )
                }
            }
            EmberrHorizontalScrollbar(
                scrollState = scrollState,
                modifier = Modifier.fillMaxWidth().padding(start = DatabaseSidePadding, end = DatabaseSidePadding, top = ScrollbarTopPadding),
                showsWhenScrollbarsAreOff = true
            )
        }

        if (dragState.isDraggingCard) {
            val spot = cardDropSpot()
            val movesToAnotherColumn = spot != null && spot.group.key != dragState.draggedFromGroupKey
            if (spot != null && (usesManualOrder || movesToAnotherColumn) && spot.group.key !in view.collapsedGroupKeys) {
                val columnBounds = dragState.columnBoundsInRoot[spot.group.key]
                val beforeBounds = dragState.cardBoundsOf(spot.group.key, spot.beforeRowId)
                val lastBounds = dragState.cardBoundsOf(spot.group.key, spot.lastOtherRowId)
                val halfGapPx = with(density) { (BoardCardGap / 2).toPx() }
                val lineY = when {
                    beforeBounds != null -> beforeBounds.top - halfGapPx
                    lastBounds != null -> lastBounds.bottom + halfGapPx
                    else -> null
                }
                if (columnBounds != null && lineY != null) {
                    DatabaseDropIndicator(
                        offset = Offset(columnBounds.left, lineY) - boardOriginInRoot,
                        width = with(density) { columnBounds.width.toDp() },
                        height = DropIndicatorThickness
                    )
                }
            }
        }

        if (dragState.isDraggingColumn) {
            val dropBeforeKey = columnDropBeforeKey()
            val lastOtherGroup = shownOptionGroups.lastOrNull { it.key != dragState.draggedColumnKey }
            val beforeBounds = if (dropBeforeKey == null) null else dragState.columnBoundsInRoot[dropBeforeKey]
            val lastBounds = if (lastOtherGroup == null) null else dragState.columnBoundsInRoot[lastOtherGroup.key]
            val halfGapPx = with(density) { (BoardColumnGap / 2).toPx() }
            val lineX = when {
                beforeBounds != null -> beforeBounds.left - halfGapPx
                lastBounds != null -> lastBounds.right + halfGapPx
                else -> null
            }
            if (lineX != null) {
                DatabaseDropIndicator(
                    offset = Offset(lineX, boardOriginInRoot.y) - boardOriginInRoot,
                    width = DropIndicatorThickness,
                    height = with(density) { boardSize.height.toDp() }
                )
            }
        }

        val liftedRow = orderedRows.rowWithId(dragState.draggedRowNoteId ?: dragState.glide.rowNoteId)
        if (liftedRow != null) {
            val liftedBounds = if (dragState.isDraggingCard) dragState.liftedBoundsInRoot() else dragState.glide.boundsInRoot
            val cardOffset = liftedBounds.topLeft - boardOriginInRoot
            DatabaseRowCard(
                block = block,
                view = view,
                row = liftedRow,
                dimensions = cardDimensions,
                inSelectionMode = true,
                onOpen = {},
                modifier = Modifier
                    .zIndex(DraggedItemZIndex)
                    .offset { IntOffset(cardOffset.x.roundToInt(), cardOffset.y.roundToInt()) }
                    .width(with(density) { liftedBounds.width.toDp() })
                    .alpha(if (dragState.isDraggingCard) 1f else dragState.glide.alpha)
                    .shadow(elevation = DraggedItemShadowElevation, shape = DatabaseCardShape)
            )
        }

        val draggedColumnKey = dragState.draggedColumnKey
        val draggedColumnGroup = if (draggedColumnKey == null) null else groupsByKey[draggedColumnKey]
        if (draggedColumnGroup != null) {
            val headerOffset = dragState.pointerInRoot - boardOriginInRoot - dragState.grabOffset
            Box(
                modifier = Modifier
                    .zIndex(DraggedItemZIndex)
                    .offset { IntOffset(headerOffset.x.roundToInt(), headerOffset.y.roundToInt()) }
                    .width(with(density) { dragState.draggedItemSize.width.toDp() })
                    .shadow(elevation = DraggedItemShadowElevation, shape = BoardItemShape)
                    .background(MaterialTheme.colorScheme.surface, BoardItemShape)
                    .padding(horizontal = GroupHeaderHorizontalPadding, vertical = GroupHeaderVerticalPadding)
            ) {
                DatabaseBoardGroupLabel(value = draggedColumnGroup.value, columnLabel = columnLabel, tagPoolKey = tagPoolKey)
            }
        }
    }
}

/** Returns a group column's background: a light tint of the option's color, or a neutral grey for other groups. */
@Composable
private fun rememberBoardGroupBackground(value: DatabaseBoardGroupValue, tagPoolKey: String?): Color =
    if (value is DatabaseBoardGroupValue.Option) {
        rememberPropertyTagColor(tagPoolKey, value.name).copy(alpha = OptionGroupBackgroundAlpha)
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = NeutralGroupBackgroundAlpha)
    }

/** Shows one group column: its header, its cards, Load more and the New button. */
@Composable
private fun DatabaseBoardColumn(
    block: DatabaseBlock,
    view: DatabaseView,
    group: DatabaseBoardGroup,
    groupColumn: DatabaseColumnTarget,
    columnLabel: String,
    tagPoolKey: String?,
    width: Dp,
    cardDimensions: DatabaseCardDimensions,
    loadedCards: List<DatabaseRow>,
    calculationLabel: String?,
    isDropTarget: Boolean,
    canBeDragged: Boolean,
    inSelectionMode: Boolean,
    canOpenCards: Boolean,
    dragState: BoardDragState,
    editor: DatabaseBlockEditor,
    shownRowIds: List<String>,
    rowSelection: DatabaseRowSelection,
    onOpenRow: (String) -> Unit,
    onDropCard: () -> Unit,
    onDropColumn: () -> Unit,
    onLoadMore: () -> Unit,
    runAfterKeyboardCloses: (() -> Unit) -> Unit
) {
    // Forgets this group column's place when it leaves the board, so a drop never targets a column that is gone.
    DisposableEffect(group.key) {
        onDispose { dragState.columnBoundsInRoot.remove(group.key) }
    }
    val isBeingDragged = dragState.draggedColumnKey == group.key

    Column(
        modifier = Modifier
            .width(width)
            .onGloballyPositioned { dragState.columnBoundsInRoot[group.key] = it.boundsInRoot() }
            .alpha(if (isBeingDragged) DraggedItemSourceAlpha else 1f)
            .background(rememberBoardGroupBackground(group.value, tagPoolKey), BoardColumnShape)
            .background(if (isDropTarget) MaterialTheme.colorScheme.onSurface.copy(alpha = DropTargetShadeAlpha) else Color.Transparent, BoardColumnShape)
            .padding(BoardColumnPadding),
        verticalArrangement = Arrangement.spacedBy(BoardCardGap)
    ) {
        DatabaseBoardColumnHeader(
            group = group,
            columnLabel = columnLabel,
            tagPoolKey = tagPoolKey,
            calculationLabel = calculationLabel,
            canBeDragged = canBeDragged,
            inSelectionMode = inSelectionMode,
            dragState = dragState,
            onCollapse = { editor.changeView(block.id, view.id) { it.copy(collapsedGroupKeys = it.collapsedGroupKeys + group.key) } },
            onHide = { editor.changeView(block.id, view.id) { it.copy(hiddenGroupKeys = it.hiddenGroupKeys + group.key) } },
            onColorChosen = { optionName, colorName -> if (tagPoolKey != null) editor.setGroupOptionColor(tagPoolKey, optionName, colorName) },
            onDrop = onDropColumn,
            runAfterKeyboardCloses = runAfterKeyboardCloses
        )
        loadedCards.forEach { row ->
            key(row.noteId) {
                DatabaseBoardCard(
                    block = block,
                    view = view,
                    row = row,
                    group = group,
                    cardDimensions = cardDimensions,
                    inSelectionMode = inSelectionMode,
                    canOpen = canOpenCards,
                    dragState = dragState,
                    editor = editor,
                    shownRowIds = shownRowIds,
                    rowSelection = rowSelection,
                    onOpen = { editor.openRow(row.noteId, onOpenRow) },
                    onDrop = onDropCard
                )
            }
        }
        if (loadedCards.size < group.rows.size) {
            LoadMoreButton(onClick = onLoadMore)
        }
        if (!inSelectionMode) {
            DatabaseAddRowButton(onClick = { editor.addRowInGroup(block.id, groupColumn, group.value) })
        }
    }
}

/** Shows one draggable row card with its three-dot menu, also opened when a phone long press ends without dragging, which slides when cards around it move and hides while its dropped copy glides onto it. */
@Composable
private fun DatabaseBoardCard(
    block: DatabaseBlock,
    view: DatabaseView,
    row: DatabaseRow,
    group: DatabaseBoardGroup,
    cardDimensions: DatabaseCardDimensions,
    inSelectionMode: Boolean,
    canOpen: Boolean,
    dragState: BoardDragState,
    editor: DatabaseBlockEditor,
    shownRowIds: List<String>,
    rowSelection: DatabaseRowSelection,
    onOpen: () -> Unit,
    onDrop: () -> Unit
) {
    val gestureCoordinates = remember { GestureCoordinates() }
    val latestOnDrop by rememberUpdatedState(onDrop)
    val boundsKey = cardBoundsKey(group.key, row.noteId)
    val isBeingDragged = dragState.draggedRowNoteId == row.noteId && dragState.draggedFromGroupKey == group.key
    val isSettling = dragState.glide.rowNoteId == row.noteId && dragState.landingCardKey == boundsKey
    val rowMenuState = rememberDatabaseRowMenuState()

    // Forgets this card's place when it leaves the column, so a drop never lands next to a card that is gone.
    DisposableEffect(boundsKey) {
        onDispose { dragState.cardBoundsInRoot.remove(boundsKey) }
    }

    DatabaseRowCard(
        block = block,
        view = view,
        row = row,
        dimensions = cardDimensions,
        inSelectionMode = !canOpen,
        onOpen = onOpen,
        modifier = Modifier
            .slidesToNewPlace()
            .fillMaxWidth()
            .onGloballyPositioned { coordinates ->
                gestureCoordinates.coordinates = coordinates
                dragState.cardBoundsInRoot[boundsKey] = coordinates.boundsInRoot()
                if (isSettling) dragState.glide.landingBoundsInRoot = coordinates.boundsInRoot()
            }
            .alpha(draggedSourceAlpha(isBeingDragged, isSettling))
            .customEmberrShadow(DatabaseCardShape),
        gestureModifier = Modifier.dragGesture(
            key = boundsKey,
            isEnabled = !inSelectionMode,
            gestureCoordinates = gestureCoordinates,
            onStart = { pointerInRoot, pointerInCard, cardSize ->
                dragState.startCardDrag(row.noteId, group.key, pointerInRoot, pointerInCard, cardSize)
            },
            onMove = { dragState.pointerInRoot = it },
            onDrop = { latestOnDrop() },
            onCancel = { dragState.reset() },
            onLongPressWithoutDrag = if (canOpen && !rowSelection.isSelecting) ({ rowMenuState.showsMenu = true }) else null
        ),
        rowMenuEditor = editor,
        shownRowIds = shownRowIds,
        rowSelection = rowSelection,
        rowMenuState = rowMenuState
    )
}

/** Shows a group column's label, row count and calculation, with a menu to collapse, hide or color the group. */
@Composable
private fun DatabaseBoardColumnHeader(
    group: DatabaseBoardGroup,
    columnLabel: String,
    tagPoolKey: String?,
    calculationLabel: String?,
    canBeDragged: Boolean,
    inSelectionMode: Boolean,
    dragState: BoardDragState,
    onCollapse: () -> Unit,
    onHide: () -> Unit,
    onColorChosen: (optionName: String, colorName: String?) -> Unit,
    onDrop: () -> Unit,
    runAfterKeyboardCloses: (() -> Unit) -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    val labelText = group.value.labelText(columnLabel)
    val gestureCoordinates = remember { GestureCoordinates() }
    val latestOnDrop by rememberUpdatedState(onDrop)
    val optionName = optionNameOf(group)
    val tapAnchor = rememberMenuTapAnchor()
    val menuAnchor = rememberMobileMenuAnchor()
    var showsColorSheet by remember { mutableStateOf(false) }

    Box(modifier = Modifier.menuTapAnchor(tapAnchor).then(if (isDesktopPlatform) Modifier else Modifier.mobileMenuArea(menuAnchor))) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { gestureCoordinates.coordinates = it }
                .then(if (isDesktopPlatform) Modifier else Modifier.mobileMenuTrigger(menuAnchor))
                .clip(BoardItemShape)
                .clickable(enabled = !inSelectionMode) { openActionsMenu(runAfterKeyboardCloses) { showMenu = true } }
                .dragGesture(
                    key = group.key,
                    isEnabled = canBeDragged,
                    gestureCoordinates = gestureCoordinates,
                    onStart = { pointerInRoot, pointerInHeader, headerSize ->
                        dragState.startColumnDrag(group.key, pointerInRoot, pointerInHeader, headerSize)
                    },
                    onMove = { dragState.pointerInRoot = it },
                    onDrop = { latestOnDrop() },
                    onCancel = { dragState.reset() }
                )
                .padding(horizontal = GroupHeaderHorizontalPadding, vertical = GroupHeaderVerticalPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f, fill = false)) {
                DatabaseBoardGroupLabel(value = group.value, columnLabel = columnLabel, tagPoolKey = tagPoolKey)
            }
            Spacer(modifier = Modifier.width(GroupHeaderItemGap))
            Text(
                text = group.rows.size.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline
            )
            if (calculationLabel != null) {
                Spacer(modifier = Modifier.width(GroupHeaderItemGap))
                Text(
                    text = calculationLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        val groupMenu = @Composable {
            DatabaseActionsMenu(
                anchor = menuAnchor,
                expanded = showMenu,
                title = labelText,
                onDismiss = { showMenu = false }
            ) { closeAnd ->
                if (optionName != null && tagPoolKey != null) {
                    if (isDesktopPlatform) {
                        DatabaseMenuLayer(
                            title = stringResource(Res.string.database_color),
                            anchor = { openLayer ->
                                DatabaseMenuOption(
                                    label = stringResource(Res.string.database_color),
                                    icon = { DatabaseOptionIcon(Res.drawable.palette) },
                                    onClick = openLayer
                                )
                            }
                        ) { _ ->
                            DatabaseGroupColorChoices(
                                optionName = optionName,
                                tagPoolKey = tagPoolKey,
                                onColorChosen = onColorChosen
                            )
                        }
                    } else {
                        DatabaseMenuOption(
                            label = stringResource(Res.string.database_color),
                            icon = { DatabaseOptionIcon(Res.drawable.palette) },
                            onClick = { closeAnd { showsColorSheet = true } }
                        )
                    }
                }
                DatabaseMenuOption(
                    label = stringResource(Res.string.database_collapse_group),
                    icon = { DatabaseOptionIcon(Res.drawable.minimize_2) },
                    onClick = { closeAnd(onCollapse) }
                )
                DatabaseMenuOption(
                    label = stringResource(Res.string.database_hide_group),
                    icon = { DatabaseOptionIcon(Res.drawable.eye_closed) },
                    onClick = { closeAnd(onHide) }
                )
            }
        }

        if (isDesktopPlatform) {
            MenuAtTap(tapAnchor, menuWidth = DesktopDatabaseMenuMaxWidth) { groupMenu() }
        } else {
            groupMenu()
            if (optionName != null && tagPoolKey != null) {
                DatabaseMenu(
                    expanded = showsColorSheet,
                    title = stringResource(Res.string.database_color),
                    onDismiss = { showsColorSheet = false }
                ) { _ ->
                    DatabaseGroupColorChoices(
                        optionName = optionName,
                        tagPoolKey = tagPoolKey,
                        onColorChosen = onColorChosen
                    )
                }
            }
        }
    }
}

/** Lists the colors for an option group and saves the chosen one for that option. */
@Composable
private fun DatabaseGroupColorChoices(
    optionName: String,
    tagPoolKey: String,
    onColorChosen: (optionName: String, colorName: String?) -> Unit
) {
    DatabaseMenuContent {
        PropertyTagColorChoices(
            tagName = optionName,
            selectedColorName = rememberPropertyTagColorName(tagPoolKey, optionName),
            onColorChosen = { colorName -> onColorChosen(optionName, colorName) },
            modifier = Modifier.padding(vertical = ColorChoicesVerticalPadding)
        )
    }
}

/** Shows a collapsed group as a narrow column with its label written sideways, which expands when clicked. */
@Composable
private fun DatabaseCollapsedBoardColumn(
    group: DatabaseBoardGroup,
    columnLabel: String,
    tagPoolKey: String?,
    isDropTarget: Boolean,
    inSelectionMode: Boolean,
    dragState: BoardDragState,
    onExpand: () -> Unit
) {
    // Forgets this group column's place when it leaves the board, so a drop never targets a column that is gone.
    DisposableEffect(group.key) {
        onDispose { dragState.columnBoundsInRoot.remove(group.key) }
    }

    Column(
        modifier = Modifier
            .width(CollapsedColumnWidth)
            .onGloballyPositioned { dragState.columnBoundsInRoot[group.key] = it.boundsInRoot() }
            .clip(BoardColumnShape)
            .background(rememberBoardGroupBackground(group.value, tagPoolKey))
            .background(if (isDropTarget) MaterialTheme.colorScheme.onSurface.copy(alpha = DropTargetShadeAlpha) else Color.Transparent)
            .clickable(enabled = !inSelectionMode, onClick = onExpand)
            .padding(vertical = CollapsedColumnVerticalPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(CollapsedColumnItemGap)
    ) {
        Icon(
            painter = painterResource(Res.drawable.chevron_right),
            contentDescription = stringResource(Res.string.database_expand_group),
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(ExpandIconSize)
        )
        Text(
            text = group.rows.size.toString(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline
        )
        Text(
            text = group.value.labelText(columnLabel),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.verticalText()
        )
    }
}

/** Turns text a quarter turn and swaps its width and height so it fits in a narrow column. */
private fun Modifier.verticalText(): Modifier = this
    .layout { measurable, _ ->
        val placeable = measurable.measure(Constraints(maxWidth = VerticalLabelMaxLength.roundToPx()))
        layout(width = placeable.height, height = placeable.width) {
            placeable.place(
                x = -(placeable.width / 2 - placeable.height / 2),
                y = -(placeable.height / 2 - placeable.width / 2)
            )
        }
    }
    .rotate(QuarterTurnDegrees)

/** Shows the hidden groups in a column at the end, each with a way to show it again. */
@Composable
private fun DatabaseHiddenGroupsColumn(
    hiddenGroups: List<DatabaseBoardGroup>,
    columnLabel: String,
    tagPoolKey: String?,
    width: Dp,
    inSelectionMode: Boolean,
    onShowGroup: (String) -> Unit
) {
    Column(
        modifier = Modifier.width(width).padding(BoardColumnPadding),
        verticalArrangement = Arrangement.spacedBy(HiddenGroupsGap)
    ) {
        Text(
            text = stringResource(Res.string.database_hidden_groups),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(horizontal = HiddenGroupsTitleHorizontalPadding, vertical = HiddenGroupsTitleVerticalPadding)
        )
        hiddenGroups.forEach { group ->
            key(group.key) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(BoardItemShape)
                        .clickable(enabled = !inSelectionMode) { onShowGroup(group.key) }
                        .padding(HiddenGroupRowPadding),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f, fill = false)) {
                        DatabaseBoardGroupLabel(value = group.value, columnLabel = columnLabel, tagPoolKey = tagPoolKey)
                    }
                    Spacer(modifier = Modifier.width(GroupHeaderItemGap))
                    Text(
                        text = group.rows.size.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }
        }
    }
}

/** Shows the Add group button at the end of the board that opens the new group page. */
@Composable
private fun DatabaseAddGroupButton(
    existingNames: List<String>,
    onAdd: (String) -> Unit,
    runAfterKeyboardCloses: (() -> Unit) -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    Box {
        Row(
            modifier = Modifier
                .padding(top = BoardColumnPadding)
                .clip(BoardItemShape)
                .clickable { runAfterKeyboardCloses { showMenu = true } }
                .padding(horizontal = AddGroupButtonHorizontalPadding, vertical = AddGroupButtonVerticalPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(Res.drawable.plus),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(AddGroupIconSize)
            )
            Spacer(modifier = Modifier.width(AddGroupIconGap))
            Text(text = stringResource(Res.string.database_add_a_group), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.outline, maxLines = 1)
        }

        DatabaseMenu(expanded = showMenu, title = stringResource(Res.string.database_new_group), onDismiss = { showMenu = false }, showsCloseButton = false) { closeAnd ->
            if (isDesktopPlatform) {
                DesktopNewGroupContent(existingNames = existingNames, onAdd = onAdd, onDone = { closeAnd { } })
            } else {
                DatabaseNewGroupPage(
                    existingNames = existingNames,
                    onCancel = { closeAnd { } },
                    onAdd = { name -> closeAnd { onAdd(name) } }
                )
            }
        }
    }
}

/** Shows the desktop new group form with no buttons: the group is added when the menu closes, unless the name is blank or taken. */
@Composable
private fun DesktopNewGroupContent(existingNames: List<String>, onAdd: (String) -> Unit, onDone: () -> Unit) {
    val nameTakenMessage = stringResource(Res.string.database_group_name_taken)

    EmberrDesktopNameMenuContent(
        title = stringResource(Res.string.database_new_group),
        initialName = "",
        placeholder = stringResource(Res.string.database_group_name),
        onNameSave = { name ->
            val cleanedName = cleanPropertyTagName(name)
            if (cleanedName.isNotEmpty()) onAdd(cleanedName)
        },
        onDone = onDone,
        savesWhileTyping = false,
        problemWith = { name ->
            val cleanedName = cleanPropertyTagName(name)
            if (existingNames.any { it.equals(cleanedName, ignoreCase = true) }) nameTakenMessage else null
        }
    )
}

/** Shows the name field for a new group, warning when the name is taken, and adds it on Add or Enter. */
@Composable
private fun DatabaseNewGroupPage(existingNames: List<String>, onCancel: () -> Unit, onAdd: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    val cleanedName = cleanPropertyTagName(name)
    val isNameTaken = existingNames.any { it.equals(cleanedName, ignoreCase = true) }
    val addGroup = { if (cleanedName.isNotEmpty() && !isNameTaken) onAdd(cleanedName) }

    DatabaseMenuContent {
        EmberrTextField(
            value = name,
            onValueChange = { name = it },
            placeholder = stringResource(Res.string.database_group_name),
            modifier = Modifier.fillMaxWidth().padding(vertical = NewGroupFieldVerticalPadding),
            onSubmit = addGroup
        )
        if (isNameTaken) {
            Text(
                text = stringResource(Res.string.database_group_name_taken),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = NameTakenMessagePadding, bottom = NameTakenMessagePadding)
            )
        }
    }
    DatabaseMenuButtons(
        cancelText = stringResource(Res.string.common_cancel),
        onCancel = onCancel,
        confirmText = stringResource(Res.string.database_add),
        onConfirm = addGroup
    )
}
