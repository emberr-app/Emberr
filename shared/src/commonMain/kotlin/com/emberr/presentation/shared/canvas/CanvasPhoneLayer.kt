// The phone canvas controls drawn over the canvas: top bar, back button, scrim, tool list, tool pill and selection bar.
package com.emberr.presentation.shared.canvas

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.emberr.domain.move.NoteDestinationChoices
import com.emberr.presentation.shared.components.buttons.notificationPinFor
import com.emberr.ui.theme.LocalAppIsDark
import dev.chrisbanes.haze.HazeState

private val MOBILE_TOOL_PANEL_TOP_CLEARANCE = 66.dp
private val MOBILE_TOOL_PANEL_BOTTOM_CLEARANCE = 76.dp
private val MOBILE_TITLE_PILL_END_SPACE = 116.dp
private const val TOOL_CARDS_DIM_ALPHA = 0.3f
private const val TOOL_CARDS_DARK_DIM_ALPHA = 0.6f
private const val TOOL_CARDS_DIM_FADE_MILLIS = 150

/** Places the phone canvas controls on screen: top bar, back button, dim scrim, tool list, tool pill and selection bar. */
@Composable
internal fun BoxScope.CanvasPhoneLayer(
    noteId: String,
    viewModel: CanvasViewModel,
    hazeState: HazeState,
    isEmbedded: Boolean,
    isFullScreen: Boolean,
    onToggleFullScreen: (() -> Unit)?,
    onNavigateBack: () -> Unit,
    isFavorite: Boolean,
    canBeFavorited: Boolean,
    canBeDuplicated: Boolean,
    destinationChoices: NoteDestinationChoices,
    areControlsVisible: Boolean,
    areControlsHidden: Boolean,
    onHideControls: () -> Unit,
    onShowControls: () -> Unit,
    drawingFadeModifier: Modifier,
    boardWidthPx: Int,
    zoomPercent: () -> Int,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onShowBusiestArea: () -> Unit,
    isDotGridVisible: Boolean,
    onToggleDotGrid: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    activeTool: CanvasTool?,
    isEditingText: Boolean,
    isToolListOpen: Boolean,
    isToolPanelOpen: Boolean,
    hasCardToOpen: Boolean,
    onToolButtonClick: () -> Unit,
    onToolSettingsClick: () -> Unit,
    onCloseToolCards: () -> Unit,
    onMovePicked: () -> Unit,
    onToolPicked: (CanvasTool) -> Unit,
    isSelectionBarVisible: Boolean,
    selectedCount: Int,
    selectionOptions: List<CanvasMenuOption>,
    onCloseSelection: () -> Unit,
    toolCards: @Composable (cardModifier: Modifier, areCardsOpen: Boolean) -> Unit
) {
    val drawsUnderSystemBars = !isEmbedded || isFullScreen
    val areShownControlsVisible = areControlsVisible && !areControlsHidden
    val areToolCardsAllowed = areShownControlsVisible && !isSelectionBarVisible && !isEditingText
    var toolPillWidthPx by remember(noteId) { mutableIntStateOf(0) }
    var toolListWidthPx by remember(noteId) { mutableIntStateOf(0) }
    val canvasTitle by viewModel.title.collectAsState()

    AnimatedVisibility(
        visible = areShownControlsVisible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier
            .align(Alignment.TopEnd)
            .then(if (drawsUnderSystemBars) Modifier.statusBarsPadding() else Modifier)
            .padding(top = 10.dp, end = 16.dp)
            .then(drawingFadeModifier)
    ) {
        CanvasMobileTopBar(
            hazeState = hazeState,
            isFullScreen = isFullScreen,
            onToggleFullScreen = onToggleFullScreen,
            zoomPercent = zoomPercent,
            onZoomIn = onZoomIn,
            onZoomOut = onZoomOut,
            onShowBusiestArea = onShowBusiestArea,
            isDotGridVisible = isDotGridVisible,
            onToggleDotGrid = onToggleDotGrid,
            onHideControls = onHideControls,
            showFavoriteOption = !isEmbedded && canBeFavorited,
            showDuplicateOption = !isEmbedded && canBeDuplicated,
            showMoveToTrashOption = !isEmbedded,
            isFavorite = isFavorite,
            notificationPin = if (isEmbedded) null else notificationPinFor(noteId, canvasTitle),
            loadCurrentTitle = { viewModel.currentTitle() },
            onRename = { newTitle -> viewModel.renameCanvas(newTitle) },
            onToggleFavorite = { viewModel.toggleFavorite() },
            onDuplicate = { viewModel.duplicateCanvas() },
            moveOptions = if (!isEmbedded && canBeDuplicated) canvasMoveOptions(viewModel, destinationChoices) else null,
            onMoveToTrash = { viewModel.moveCanvasToTrash(onMoved = onNavigateBack) }
        )
    }

    if (isEmbedded && !areControlsHidden) {
        CanvasTitlePill(
            title = canvasTitle,
            hazeState = hazeState,
            modifier = Modifier
                .align(Alignment.TopStart)
                .then(if (drawsUnderSystemBars) Modifier.statusBarsPadding() else Modifier)
                .padding(start = 16.dp, top = 10.dp, end = MOBILE_TITLE_PILL_END_SPACE)
                .then(drawingFadeModifier)
        )
    }

    if (!isEmbedded && !areControlsHidden) {
        CanvasBackButton(
            hazeState = hazeState,
            onClick = onNavigateBack,
            modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(top = 10.dp, start = 16.dp).then(drawingFadeModifier)
        )
    }

    val isDimShown = areToolCardsAllowed && (isToolListOpen || (isToolPanelOpen && hasCardToOpen))
    val dimAlpha = if (LocalAppIsDark.current) TOOL_CARDS_DARK_DIM_ALPHA else TOOL_CARDS_DIM_ALPHA
    AnimatedVisibility(
        visible = isDimShown,
        enter = fadeIn(tween(TOOL_CARDS_DIM_FADE_MILLIS)),
        exit = fadeOut(tween(TOOL_CARDS_DIM_FADE_MILLIS)),
        modifier = Modifier.matchParentSize()
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = dimAlpha))
                .clickable(interactionSource = null, indication = null) { onCloseToolCards() }
        )
    }

    toolCards(
        Modifier
            .align(Alignment.BottomCenter)
            .then(if (drawsUnderSystemBars) Modifier.systemBarsPadding() else Modifier)
            .padding(start = 16.dp, top = MOBILE_TOOL_PANEL_TOP_CLEARANCE, end = 16.dp, bottom = MOBILE_TOOL_PANEL_BOTTOM_CLEARANCE)
            .then(drawingFadeModifier),
        isToolPanelOpen && areToolCardsAllowed
    )

    if (areControlsVisible && areControlsHidden) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .then(if (drawsUnderSystemBars) Modifier.navigationBarsPadding() else Modifier)
                .padding(end = 16.dp, bottom = 16.dp)
                .then(drawingFadeModifier)
        ) {
            CanvasShowControlsButton(hazeState = hazeState, onClick = onShowControls)
        }
    }

    CanvasSelectionActionBar(
        isVisible = isSelectionBarVisible,
        selectedCount = selectedCount,
        options = selectionOptions,
        onClose = onCloseSelection,
        hazeState = hazeState,
        modifier = Modifier.align(Alignment.BottomCenter).then(if (drawsUnderSystemBars) Modifier.navigationBarsPadding() else Modifier)
    )

    val navigationBarSidesPx = if (drawsUnderSystemBars) {
        WindowInsets.navigationBars.getLeft(LocalDensity.current, LocalLayoutDirection.current) +
            WindowInsets.navigationBars.getRight(LocalDensity.current, LocalLayoutDirection.current)
    } else {
        0
    }
    val toolListStart = with(LocalDensity.current) {
        ((boardWidthPx - navigationBarSidesPx - maxOf(toolPillWidthPx, toolListWidthPx)) / 2).coerceAtLeast(0).toDp()
    }
    AnimatedVisibility(
        visible = isToolListOpen && areToolCardsAllowed,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier
            .align(Alignment.BottomStart)
            .then(if (drawsUnderSystemBars) Modifier.systemBarsPadding() else Modifier)
            .padding(start = toolListStart, top = MOBILE_TOOL_PANEL_TOP_CLEARANCE, end = 16.dp, bottom = MOBILE_TOOL_PANEL_BOTTOM_CLEARANCE)
            .then(drawingFadeModifier)
    ) {
        CanvasMobileToolList(
            hazeState = hazeState,
            activeTool = activeTool,
            modifier = Modifier.onSizeChanged { toolListWidthPx = it.width },
            onMovePicked = onMovePicked,
            onToolPicked = onToolPicked
        )
    }

    if (!isSelectionBarVisible && !isEditingText) {
        AnimatedVisibility(
            visible = areShownControlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .then(if (drawsUnderSystemBars) Modifier.navigationBarsPadding() else Modifier)
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                .then(drawingFadeModifier)
        ) {
            CanvasMobileToolPill(
                hazeState = hazeState,
                activeTool = activeTool,
                isToolListOpen = isToolListOpen,
                isToolPanelOpen = isToolPanelOpen,
                showsToolSettings = hasCardToOpen,
                onToolButtonClick = onToolButtonClick,
                onToolSettingsClick = onToolSettingsClick,
                onUndo = onUndo,
                onRedo = onRedo,
                modifier = Modifier.onSizeChanged { toolPillWidthPx = it.width }
            )
        }
    }
}
