// The Gallery view of a database block: row cards in a grid that can be reordered by dragging, gliding and sliding into their new places.
package com.emberr.presentation.shared.editor.blockViews.database.gallery

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.emberr.presentation.shared.components.drag.GestureCoordinates
import com.emberr.presentation.shared.components.drag.dragGesture
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseBlockEditor
import com.emberr.presentation.shared.editor.blockViews.database.rows.DatabaseCardDimensions
import com.emberr.presentation.shared.editor.blockViews.database.rows.DatabaseCardShape
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseDropIndicator
import com.emberr.presentation.shared.editor.blockViews.database.rows.DatabaseRowCard
import com.emberr.presentation.shared.editor.blockViews.database.rows.DatabaseRowSelection
import com.emberr.presentation.shared.editor.blockViews.database.rows.rememberDatabaseRowMenuState
import com.emberr.presentation.shared.editor.blockViews.database.DraggedItemShadowElevation
import com.emberr.presentation.shared.editor.blockViews.database.DraggedItemZIndex
import com.emberr.presentation.shared.editor.blockViews.database.DropIndicatorThickness
import com.emberr.presentation.shared.editor.blockViews.database.ForgetPendingDropWhenSaved
import com.emberr.presentation.shared.editor.blockViews.database.RowReorderDragState
import com.emberr.presentation.shared.editor.blockViews.database.rows.dimensions
import com.emberr.presentation.shared.editor.blockViews.database.inOrderOf
import com.emberr.presentation.shared.editor.blockViews.database.draggedSourceAlpha
import com.emberr.presentation.shared.editor.blockViews.database.rememberVerticalDragAutoScroll
import com.emberr.presentation.shared.editor.blockViews.database.rows.slidesToNewPlace
import com.emberr.presentation.shared.editor.blockViews.database.verticalDragAutoScroll
import com.emberr.domain.database.DatabaseRow
import com.emberr.domain.database.dropMovesRow
import com.emberr.domain.database.rowWithId
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseView
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val CardGap = 12.dp

/** Shows the rows as a grid of cards of equal height that can be reordered by dragging. */
@Composable
internal fun DatabaseGallery(
    block: DatabaseBlock,
    view: DatabaseView,
    rows: List<DatabaseRow>,
    inSelectionMode: Boolean,
    canReorder: Boolean,
    editor: DatabaseBlockEditor,
    rowSelection: DatabaseRowSelection,
    onOpenRow: (String) -> Unit,
    onMoveRow: (rowNoteId: String, nextToRowId: String, isAfter: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val dimensions = view.cardSize.dimensions()
    val dragState = remember(view.id) { RowReorderDragState() }
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    var galleryOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    val autoScroll = rememberVerticalDragAutoScroll(isDragging = dragState.isDragging, pointerInRoot = { dragState.pointerInRoot })
    val shownRows = remember(rows, dragState.pendingRowOrder) { rows.inOrderOf(dragState.pendingRowOrder) }
    val shownRowIds = shownRows.map { it.noteId }
    val latestShownRowIds by rememberUpdatedState(shownRowIds)
    val latestOnMoveRow by rememberUpdatedState(onMoveRow)

    ForgetPendingDropWhenSaved(
        dragState.pendingRowOrder,
        rows,
        isSaved = { rowOrder -> rows.map { it.noteId } == rowOrder },
        onForget = { dragState.pendingRowOrder = null }
    )

    /** Drops the dragged card next to the card under the pointer and glides it into its new place. */
    fun dropDraggedCard() {
        // Starts right away so the copy is still under the pointer on the next frame, then glides in the gallery's own scope.
        coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) { dragState.drop(latestShownRowIds, latestOnMoveRow) }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .verticalDragAutoScroll(autoScroll)
            .onGloballyPositioned { galleryOriginInRoot = it.positionInRoot() }
    ) {
        EqualHeightCardGrid(minimumCardWidth = dimensions.width, gap = CardGap, modifier = Modifier.fillMaxWidth()) {
            shownRows.forEach { row ->
                key(row.noteId) {
                    DatabaseGalleryCard(
                        block = block,
                        view = view,
                        row = row,
                        dimensions = dimensions,
                        inSelectionMode = inSelectionMode,
                        canReorder = canReorder,
                        editor = editor,
                        dragState = dragState,
                        shownRowIds = shownRowIds,
                        rowSelection = rowSelection,
                        onOpen = { onOpenRow(row.noteId) },
                        onDrop = { dropDraggedCard() }
                    )
                }
            }
        }

        val draggedRow = shownRows.rowWithId(dragState.draggedRowNoteId)
        if (draggedRow != null) {
            val spot = dragState.dropSpot()
            val spotBounds = if (spot == null) null else dragState.rowBoundsInRoot[spot.nextToRowId]
            if (spot != null && spotBounds != null && dropMovesRow(shownRowIds, draggedRow.noteId, spot.nextToRowId, spot.isAfter)) {
                val halfGapPx = with(density) { (CardGap / 2).toPx() }
                val lineX = if (spot.isAfter) spotBounds.right + halfGapPx else spotBounds.left - halfGapPx
                DatabaseDropIndicator(
                    offset = Offset(lineX, spotBounds.top) - galleryOriginInRoot,
                    width = DropIndicatorThickness,
                    height = with(density) { spotBounds.height.toDp() }
                )
            }
        }

        val liftedRow = shownRows.rowWithId(dragState.liftedRowNoteId)
        if (liftedRow != null) {
            val liftedBounds = dragState.shownLiftedBoundsInRoot()
            val cardOffset = liftedBounds.topLeft - galleryOriginInRoot
            DatabaseRowCard(
                block = block,
                view = view,
                row = liftedRow,
                dimensions = dimensions,
                inSelectionMode = true,
                onOpen = {},
                modifier = Modifier
                    .zIndex(DraggedItemZIndex)
                    .offset { IntOffset(cardOffset.x.roundToInt(), cardOffset.y.roundToInt()) }
                    .size(with(density) { liftedBounds.width.toDp() }, with(density) { liftedBounds.height.toDp() })
                    .alpha(dragState.liftedAlpha)
                    .shadow(elevation = DraggedItemShadowElevation, shape = DatabaseCardShape)
            )
        }
    }
}

/** Shows one gallery card with its three-dot menu, also opened when a phone long press ends without dragging, which reports where it sits, can be picked up to reorder, slides when cards around it move and hides while its dropped copy glides onto it. */
@Composable
private fun DatabaseGalleryCard(
    block: DatabaseBlock,
    view: DatabaseView,
    row: DatabaseRow,
    dimensions: DatabaseCardDimensions,
    inSelectionMode: Boolean,
    canReorder: Boolean,
    editor: DatabaseBlockEditor,
    dragState: RowReorderDragState,
    shownRowIds: List<String>,
    rowSelection: DatabaseRowSelection,
    onOpen: () -> Unit,
    onDrop: () -> Unit
) {
    val gestureCoordinates = remember { GestureCoordinates() }
    val latestOnDrop by rememberUpdatedState(onDrop)
    val isBeingDragged = dragState.draggedRowNoteId == row.noteId
    val isSettling = dragState.isSettling(row.noteId)
    val rowMenuState = rememberDatabaseRowMenuState()

    // Forgets this card's place when it leaves the gallery, so a drop never lands next to a card that is gone.
    DisposableEffect(row.noteId) {
        onDispose { dragState.rowBoundsInRoot.remove(row.noteId) }
    }

    DatabaseRowCard(
        block = block,
        view = view,
        row = row,
        dimensions = dimensions,
        inSelectionMode = inSelectionMode,
        onOpen = onOpen,
        modifier = Modifier
            .slidesToNewPlace()
            .onGloballyPositioned { coordinates ->
                gestureCoordinates.coordinates = coordinates
                dragState.rowBoundsInRoot[row.noteId] = coordinates.boundsInRoot()
                if (isSettling) dragState.glide.landingBoundsInRoot = coordinates.boundsInRoot()
            }
            .alpha(draggedSourceAlpha(isBeingDragged, isSettling)),
        gestureModifier = Modifier.dragGesture(
            key = row.noteId,
            isEnabled = canReorder,
            gestureCoordinates = gestureCoordinates,
            onStart = { pointerInRoot, pointerInCard, cardSize -> dragState.startDrag(row.noteId, pointerInRoot, pointerInCard, cardSize) },
            onMove = { dragState.pointerInRoot = it },
            onDrop = { latestOnDrop() },
            onCancel = { dragState.reset() },
            onLongPressWithoutDrag = if (inSelectionMode || rowSelection.isSelecting) null else ({ rowMenuState.showsMenu = true })
        ),
        rowMenuEditor = editor,
        shownRowIds = shownRowIds,
        rowSelection = rowSelection,
        rowMenuState = rowMenuState
    )
}

/** Lays out cards in as many columns as fit, every card as tall as the tallest one. */
@Composable
private fun EqualHeightCardGrid(
    minimumCardWidth: Dp,
    gap: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Layout(content = content, modifier = modifier) { cards, constraints ->
        val minimumCardWidthPx = minimumCardWidth.roundToPx().coerceAtMost(constraints.maxWidth)
        val gapPx = gap.roundToPx()
        val cardsPerLine = maxOf(1, (constraints.maxWidth + gapPx) / (minimumCardWidthPx + gapPx))
        val cardWidthPx = (constraints.maxWidth - (cardsPerLine - 1) * gapPx) / cardsPerLine
        val tallestCardHeight = cards.maxOfOrNull { it.maxIntrinsicHeight(cardWidthPx) } ?: 0
        val placedCards = cards.map { it.measure(Constraints.fixed(cardWidthPx, tallestCardHeight)) }
        val lineCount = lineCountFor(cardCount = placedCards.size, cardsPerLine = cardsPerLine)
        val gridHeight = if (lineCount == 0) 0 else lineCount * tallestCardHeight + (lineCount - 1) * gapPx

        layout(width = constraints.maxWidth, height = gridHeight) {
            placedCards.forEachIndexed { index, card ->
                card.place(
                    x = (index % cardsPerLine) * (cardWidthPx + gapPx),
                    y = (index / cardsPerLine) * (tallestCardHeight + gapPx)
                )
            }
        }
    }
}

/** Returns how many lines [cardCount] cards fill when each line holds [cardsPerLine], counting a part-filled last line. */
private fun lineCountFor(cardCount: Int, cardsPerLine: Int): Int = (cardCount + cardsPerLine - 1) / cardsPerLine
