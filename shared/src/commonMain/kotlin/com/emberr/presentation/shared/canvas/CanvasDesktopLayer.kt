// The desktop canvas controls drawn over the canvas: options and zoom buttons, back button, title, tool cards and toolbar.
package com.emberr.presentation.shared.canvas

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.move.NoteDestinationChoices
import com.emberr.presentation.shared.StickyNoteWindowBus
import com.emberr.presentation.shared.components.layout.PageHeaderTopPadding
import com.emberr.presentation.shared.components.layout.TopHeaderBarTopPadding
import com.emberr.presentation.shared.components.layout.pageHasBackButton
import dev.chrisbanes.haze.HazeState

private val TOOL_PANEL_BOTTOM_CLEARANCE = 76.dp
private val TOOL_PANEL_MIN_HEIGHT = 120.dp
private val TOOL_CARD_TOP_BELOW_CONTROL = 76.dp
private val CONTROLS_SIDE_PADDING = 22.dp
private val CONTROLS_BOTTOM_PADDING = 20.dp

/** Keeps a long title clear of the buttons on the right. */
private val TITLE_END_PADDING = 82.dp

/** Places the desktop canvas controls on screen: options and zoom buttons, back button, title, tool cards and toolbar. */
@Composable
internal fun BoxScope.CanvasDesktopLayer(
    noteId: String,
    viewModel: CanvasViewModel,
    hazeState: HazeState,
    isEmbedded: Boolean,
    isStickyNote: Boolean,
    isFullScreen: Boolean,
    onToggleFullScreen: (() -> Unit)?,
    onNavigateBack: () -> Unit,
    isFavorite: Boolean,
    canBeFavorited: Boolean,
    canBeDuplicated: Boolean,
    destinationChoices: NoteDestinationChoices,
    areControlsVisible: Boolean,
    areControlsHidden: Boolean,
    drawingFadeModifier: Modifier,
    boardHeight: Dp,
    activeTool: CanvasTool?,
    isDotGridVisible: Boolean,
    onToggleDotGrid: () -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onShowBusiestArea: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onMoveClick: () -> Unit,
    onToolClick: (CanvasTool) -> Unit,
    toolCards: @Composable (cardModifier: Modifier, areCardsOpen: Boolean) -> Unit
) {
    val isFullPage = !isEmbedded && !isStickyNote
    val controlsTopPadding = if (isFullPage) PageHeaderTopPadding else TopHeaderBarTopPadding
    val areShownControlsVisible = areControlsVisible && !areControlsHidden

    AnimatedVisibility(
        visible = areShownControlsVisible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(top = controlsTopPadding, end = CONTROLS_SIDE_PADDING)
            .then(drawingFadeModifier)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CanvasOptionsButton(
                hazeState = hazeState,
                showStickyNoteOption = !isStickyNote,
                showFavoriteOption = !isEmbedded && canBeFavorited,
                showDuplicateOption = !isEmbedded && canBeDuplicated,
                showMoveToTrashOption = !isEmbedded,
                isFavorite = isFavorite,
                loadCurrentTitle = { viewModel.currentTitle() },
                onTitleSave = { newTitle -> viewModel.saveCanvasTitle(newTitle) },
                onRename = { newTitle -> viewModel.renameCanvas(newTitle) },
                onToggleFavorite = { viewModel.toggleFavorite() },
                onDuplicate = { viewModel.duplicateCanvas() },
                moveOptions = if (!isEmbedded && canBeDuplicated) canvasMoveOptions(viewModel, destinationChoices) else null,
                onOpenAsStickyNote = { StickyNoteWindowBus.open(noteId) },
                onMoveToTrash = { viewModel.moveCanvasToTrash(onMoved = onNavigateBack) }
            )
            if (onToggleFullScreen != null) {
                CanvasFullScreenButton(hazeState = hazeState, isFullScreen = isFullScreen, onToggle = onToggleFullScreen)
            }
            CanvasZoomButtons(
                hazeState = hazeState,
                onZoomIn = onZoomIn,
                onShowBusiestArea = onShowBusiestArea,
                onZoomOut = onZoomOut
            )
            CanvasUndoRedoButtons(
                hazeState = hazeState,
                onUndo = onUndo,
                onRedo = onRedo
            )
            CanvasDotGridButton(
                hazeState = hazeState,
                isDotGridVisible = isDotGridVisible,
                onToggle = onToggleDotGrid
            )
        }
    }

    val showsBackButton = isFullPage && pageHasBackButton()
    AnimatedVisibility(
        visible = showsBackButton && areShownControlsVisible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier
            .align(Alignment.TopStart)
            .padding(start = CONTROLS_SIDE_PADDING, top = controlsTopPadding)
            .then(drawingFadeModifier)
    ) {
        CanvasBackButton(hazeState = hazeState, onClick = onNavigateBack)
    }

    if (isEmbedded && !areControlsHidden) {
        val canvasTitle by viewModel.title.collectAsState()
        CanvasTitlePill(
            title = canvasTitle,
            hazeState = hazeState,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = CONTROLS_SIDE_PADDING, top = controlsTopPadding, end = TITLE_END_PADDING)
                .then(drawingFadeModifier)
        )
    }

    val hasControlAboveToolCard = isEmbedded || showsBackButton
    val toolCardTop = if (hasControlAboveToolCard) TOOL_CARD_TOP_BELOW_CONTROL else controlsTopPadding
    val toolCardMaxHeight = (boardHeight - toolCardTop - TOOL_PANEL_BOTTOM_CLEARANCE).coerceAtLeast(TOOL_PANEL_MIN_HEIGHT)
    toolCards(
        Modifier
            .align(Alignment.TopStart)
            .padding(start = CONTROLS_SIDE_PADDING, top = toolCardTop)
            .heightIn(max = toolCardMaxHeight),
        true
    )

    AnimatedVisibility(
        visible = areShownControlsVisible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(start = CONTROLS_SIDE_PADDING, end = CONTROLS_SIDE_PADDING, bottom = CONTROLS_BOTTOM_PADDING)
            .then(drawingFadeModifier)
    ) {
        CanvasToolbar(
            hazeState = hazeState,
            activeTool = activeTool,
            onMoveClick = onMoveClick,
            onToolClick = onToolClick
        )
    }
}
