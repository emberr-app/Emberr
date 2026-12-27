// The phone canvas controls drawn over the canvas; on a canvas page the bottom bar draws the tool pill, inside a note this layer does.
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.emberr.domain.move.NoteDestinationChoices
import com.emberr.presentation.COMPACT_BOTTOM_BAR_BOTTOM_PADDING
import com.emberr.presentation.shared.components.buttons.notificationPinFor
import com.emberr.ui.theme.LocalAppIsDark
import dev.chrisbanes.haze.HazeState

private val MOBILE_TOOL_PANEL_TOP_CLEARANCE = 66.dp
private val CONTROLS_SIDE_PADDING = 16.dp
private val GAP_ABOVE_TOOL_PILL = 12.dp
private val MOBILE_TITLE_PILL_END_SPACE = 116.dp
private val MOBILE_TOOL_PILL_BOTTOM_PADDING = 16.dp
private const val TOOL_CARDS_DIM_ALPHA = 0.3f
private const val TOOL_CARDS_DARK_DIM_ALPHA = 0.6f
private const val TOOL_CARDS_DIM_FADE_MILLIS = 150

/** Places the phone canvas controls on screen, and lends the tool pill to the bottom bar when there is a host for it. */
@Composable
internal fun BoxScope.CanvasPhoneLayer(
    noteId: String,
    viewModel: CanvasViewModel,
    hazeState: HazeState,
    toolPillHost: CanvasToolPillHost?,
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
    val hasTabsButtonBeside = toolPillHost != null
    val toolCardsAlignment = if (hasTabsButtonBeside) Alignment.BottomStart else Alignment.BottomCenter
    val toolPillBottomPadding = if (hasTabsButtonBeside) COMPACT_BOTTOM_BAR_BOTTOM_PADDING else MOBILE_TOOL_PILL_BOTTOM_PADDING
    val toolCardsBottomPadding = toolPillBottomPadding + MobilePillHeight + GAP_ABOVE_TOOL_PILL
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
            .padding(top = 10.dp, end = CONTROLS_SIDE_PADDING)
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
                .padding(start = CONTROLS_SIDE_PADDING, top = 10.dp, end = MOBILE_TITLE_PILL_END_SPACE)
                .then(drawingFadeModifier)
        )
    }

    if (!isEmbedded && !areControlsHidden) {
        CanvasBackButton(
            hazeState = hazeState,
            onClick = onNavigateBack,
            modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(top = 10.dp, start = CONTROLS_SIDE_PADDING).then(drawingFadeModifier)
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
            .align(toolCardsAlignment)
            .then(if (drawsUnderSystemBars) Modifier.systemBarsPadding() else Modifier)
            .padding(start = CONTROLS_SIDE_PADDING, top = MOBILE_TOOL_PANEL_TOP_CLEARANCE, end = CONTROLS_SIDE_PADDING, bottom = toolCardsBottomPadding)
            .then(drawingFadeModifier),
        isToolPanelOpen && areToolCardsAllowed
    )

    if (areControlsVisible && areControlsHidden) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .then(if (drawsUnderSystemBars) Modifier.navigationBarsPadding() else Modifier)
                .padding(end = CONTROLS_SIDE_PADDING, bottom = 16.dp)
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
    val centeredToolListStart = with(LocalDensity.current) {
        ((boardWidthPx - navigationBarSidesPx - maxOf(toolPillWidthPx, toolListWidthPx)) / 2).coerceAtLeast(0).toDp()
    }
    val toolListStart = if (hasTabsButtonBeside) CONTROLS_SIDE_PADDING else centeredToolListStart
    AnimatedVisibility(
        visible = isToolListOpen && areToolCardsAllowed,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier
            .align(Alignment.BottomStart)
            .then(if (drawsUnderSystemBars) Modifier.systemBarsPadding() else Modifier)
            .padding(start = toolListStart, top = MOBILE_TOOL_PANEL_TOP_CLEARANCE, end = CONTROLS_SIDE_PADDING, bottom = toolCardsBottomPadding)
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

    val toolPill: CanvasToolPill = { look ->
        CanvasMobileToolPill(
            hazeState = look.hazeState,
            activeTool = activeTool,
            isToolListOpen = isToolListOpen,
            isToolPanelOpen = isToolPanelOpen,
            showsToolSettings = hasCardToOpen,
            onToolButtonClick = onToolButtonClick,
            onToolSettingsClick = onToolSettingsClick,
            onUndo = onUndo,
            onRedo = onRedo,
            modifier = look.pillModifier,
            contentModifier = look.toolsModifier
        )
    }
    val currentToolPill by rememberUpdatedState(toolPill)
    // Lends the tool pill to the bottom bar for as long as this canvas is on screen
    DisposableEffect(toolPillHost) {
        val lentToolPill: CanvasToolPill = { look -> currentToolPill(look) }
        toolPillHost?.show(lentToolPill)
        onDispose { toolPillHost?.remove(lentToolPill) }
    }

    if (toolPillHost == null && !isSelectionBarVisible && !isEditingText) {
        AnimatedVisibility(
            visible = areShownControlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .then(if (drawsUnderSystemBars) Modifier.navigationBarsPadding() else Modifier)
                .padding(start = CONTROLS_SIDE_PADDING, end = CONTROLS_SIDE_PADDING, bottom = toolPillBottomPadding)
                .then(drawingFadeModifier)
        ) {
            toolPill(CanvasToolPillLook(hazeState, pillModifier = Modifier.onSizeChanged { toolPillWidthPx = it.width }))
        }
    }
}
