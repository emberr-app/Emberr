// The desktop canvas controls drawn over the canvas: options and zoom buttons, back button, title, tool cards and toolbar.
package com.emberr.presentation.shared.canvas

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import com.emberr.presentation.shared.components.layout.DesktopSidebarToggleButton
import com.emberr.presentation.shared.components.layout.DesktopSidebarToggleGap
import com.emberr.presentation.shared.components.layout.LocalDesktopSidebarToggle
import dev.chrisbanes.haze.HazeState

private val TOOL_PANEL_BOTTOM_CLEARANCE = 76.dp
private val TOOL_PANEL_MIN_HEIGHT = 120.dp

/** Places the desktop canvas controls on screen: options and zoom buttons, back button, title, tool cards and toolbar. */
@Composable
internal fun BoxScope.CanvasDesktopLayer(
    noteId: String,
    viewModel: CanvasViewModel,
    hazeState: HazeState,
    isEmbedded: Boolean,
    isStickyNote: Boolean,
    showBackButton: Boolean,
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
    val areShownControlsVisible = areControlsVisible && !areControlsHidden

    AnimatedVisibility(
        visible = areShownControlsVisible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(top = 20.dp, end = 22.dp)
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

    val isBackButtonVisible = !isEmbedded && !isStickyNote && showBackButton
    if (isBackButtonVisible) {
        val onShowSidebar = LocalDesktopSidebarToggle.current
        Row(
            modifier = Modifier.align(Alignment.TopStart).padding(top = 20.dp, start = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(DesktopSidebarToggleGap)
        ) {
            if (onShowSidebar != null) {
                DesktopSidebarToggleButton(onClick = onShowSidebar, hazeState = hazeState)
            }
            CanvasBackButton(hazeState = hazeState, onClick = onNavigateBack)
        }
    }

    if (isEmbedded && !areControlsHidden) {
        val canvasTitle by viewModel.title.collectAsState()
        CanvasTitlePill(
            title = canvasTitle,
            hazeState = hazeState,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 22.dp, top = 20.dp, end = 82.dp)
                .then(drawingFadeModifier)
        )
    }

    val hasControlAboveToolCard = isEmbedded || isBackButtonVisible
    val toolCardTop = if (hasControlAboveToolCard) 76.dp else 20.dp
    val toolCardMaxHeight = (boardHeight - toolCardTop - TOOL_PANEL_BOTTOM_CLEARANCE).coerceAtLeast(TOOL_PANEL_MIN_HEIGHT)
    toolCards(
        Modifier
            .align(Alignment.TopStart)
            .padding(start = 22.dp, top = toolCardTop)
            .heightIn(max = toolCardMaxHeight),
        true
    )

    AnimatedVisibility(
        visible = areShownControlsVisible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(start = 22.dp, end = 22.dp, bottom = 20.dp)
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
