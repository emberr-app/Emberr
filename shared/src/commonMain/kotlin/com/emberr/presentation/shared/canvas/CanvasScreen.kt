// The canvas note screen: the board, its gestures and dialogs, and the desktop or phone controls on top.
package com.emberr.presentation.shared.canvas

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emberr.data.local.room.entity.CanvasEdgeEntity
import com.emberr.data.local.room.entity.CanvasNodeEntity
import com.emberr.data.local.room.entity.CanvasNodeShape
import com.emberr.data.local.room.entity.CanvasSide
import com.emberr.data.local.room.entity.CanvasStrokeTool
import com.emberr.domain.canvas.CanvasViewPosition
import com.emberr.domain.canvas.isFreeText
import com.emberr.domain.canvas.textStyle
import com.emberr.domain.canvas.isGroup
import com.emberr.domain.canvas.isImage
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.colorpicker.savedCustomColorOrNull
import com.emberr.presentation.shared.components.input.KmpBackHandler
import com.emberr.presentation.shared.components.colorpicker.readableTextColorOn
import com.emberr.presentation.shared.components.text.shownCanvasGroupTitle
import com.emberr.ui.theme.LocalAppIsDark
import com.emberr.ui.theme.LocalHoldsPaperGrainStill
import com.emberr.ui.theme.LocalPaperGrainMover
import com.emberr.ui.theme.NotePaperTextureBox
import com.emberr.ui.theme.PaperTextureArea
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.canvas_add_label
import emberr.shared.generated.resources.canvas_create_group
import emberr.shared.generated.resources.canvas_duplicate
import emberr.shared.generated.resources.canvas_edit_label
import emberr.shared.generated.resources.canvas_paste_image
import emberr.shared.generated.resources.canvas_ungroup
import emberr.shared.generated.resources.common_delete
import emberr.shared.generated.resources.copy
import emberr.shared.generated.resources.group
import emberr.shared.generated.resources.image
import emberr.shared.generated.resources.square
import emberr.shared.generated.resources.text_type
import emberr.shared.generated.resources.trash
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.abs
import kotlin.math.roundToInt

private const val GRID_SPACING_UNITS = 20f
private const val EDGE_MIN_CONTROL_UNITS = 30f
private const val EDGE_MAX_CONTROL_UNITS = 150f
private val HANDLE_RADIUS = 5.dp
private const val SNAPPED_HANDLE_SCALE = 1.5f
private val TOUCH_HANDLE_RADIUS = 7.dp
private val FREE_TEXT_MIN_TEXT_WIDTH = 8.dp
private const val FREE_TEXT_SIZE_CHANGE_TO_SAVE = 0.5f
private val KEYBOARD_CLEARANCE = 24.dp
private const val ZOOM_BUTTON_STEP = 1.25f
private const val VIEW_POSITION_SAVE_DELAY_MILLIS = 500L
private const val TOOL_SETTINGS_SAVE_DELAY_MILLIS = 300L
private const val CONTROLS_RETURN_DELAY_MILLIS = 600L
private const val CONTROLS_FADE_OUT_MILLIS = 150
private const val CONTROLS_FADE_IN_MILLIS = 250
private val EDGE_LABEL_CORNER_RADIUS = 4.dp
private val EDGE_LABEL_HORIZONTAL_PADDING = 6.dp
private val EDGE_LABEL_VERTICAL_PADDING = 2.dp
private val EDGE_LABEL_MIN_EDITING_WIDTH = 40.dp
private const val EDGE_LABEL_TEXT_ALPHA = 0.8f
internal val EDGE_STROKE_WIDTH = 1.5.dp
internal val SELECTED_EDGE_STROKE_WIDTH = 2.5.dp
internal val ARROW_SIZE = 9.dp
private val CARD_CORNER_RADIUS = 6.dp
private val GROUP_CORNER_RADIUS = 10.dp
internal const val DOT_ALPHA = 0.18f
private const val COLORED_GROUP_FILL_ALPHA = 0.35f
private const val GROUP_TITLE_ALPHA = 0.75f
private const val GROUP_BORDER_ALPHA = 0.35f
private const val SHAPE_LINE_ALPHA = 0.45f
private val SELECTION_LINE_WIDTH = 1.5.dp
private val SELECTION_DASH_LENGTH = 6.dp
private val SELECTION_DASH_GAP = 4.dp
internal val SELECTION_BOX_PADDING = 6.dp
private val SELECTION_BOX_CORNER_RADIUS = 6.dp

/** Shows a canvas note: the infinite board with boxes, arrows and drawings, plus its toolbars, menus and controls. */
@Composable
fun CanvasScreen(
    noteId: String,
    modifier: Modifier = Modifier,
    isStickyNote: Boolean = false,
    isEmbedded: Boolean = false,
    isActive: Boolean = true,
    isFullScreen: Boolean = false,
    onToggleFullScreen: (() -> Unit)? = null,
    onNavigateBack: () -> Unit = {},
    toolPillHost: CanvasToolPillHost? = null,
    onToolPillVisibleChange: (Boolean) -> Unit = {},
    viewModel: CanvasViewModel = koinViewModel(key = "canvas:$noteId")
) {
    // Loads the canvas
    LaunchedEffect(noteId) { viewModel.loadCanvas(noteId) }

    val isAddingImage by viewModel.isAddingImage.collectAsState()
    val isFavorite by viewModel.isFavorite.collectAsState()
    val canBeFavorited by viewModel.canBeFavorited.collectAsState()
    val canBeDuplicated by viewModel.canBeDuplicated.collectAsState()
    val destinationChoices by viewModel.destinationChoices.collectAsState()
    val board = rememberCanvasBoardState(noteId, viewModel)
    var isDotGridVisible by remember(noteId) { mutableStateOf(viewModel.isDotGridVisible(noteId)) }
    var isToolListOpen by remember(noteId) { mutableStateOf(false) }
    var areControlsHidden by remember(noteId) { mutableStateOf(false) }
    var hasRestoredViewPosition by remember(noteId) { mutableStateOf(false) }
    val hazeState = remember { HazeState() }
    var previousEditingNodeId by remember(noteId) { mutableStateOf<String?>(null) }
    // Finishes the text of a box when editing moves away from it
    LaunchedEffect(board.editingNodeId) {
        val finishedNodeId = previousEditingNodeId
        previousEditingNodeId = board.editingNodeId
        if (finishedNodeId != null && finishedNodeId != board.editingNodeId) viewModel.finishTextEditing(finishedNodeId)
    }
    var previousEditingEdgeId by remember(noteId) { mutableStateOf<String?>(null) }
    // Finishes an arrow label when editing moves away from it
    LaunchedEffect(board.editingEdgeId) {
        val finishedEdgeId = previousEditingEdgeId
        previousEditingEdgeId = board.editingEdgeId
        if (finishedEdgeId != null && finishedEdgeId != board.editingEdgeId) viewModel.finishEdgeLabelEditing(finishedEdgeId)
    }
    // Stops editing an arrow label once its arrow is no longer selected
    LaunchedEffect(board.selection) {
        val labelEdgeId = board.editingEdgeId ?: return@LaunchedEffect
        if (board.selection != CanvasSelection.Edge(labelEdgeId)) board.editingEdgeId = null
    }
    // Forgets the label sizes of deleted arrows
    LaunchedEffect(board.canvas.edges) {
        val edgeIds = board.canvas.edges.mapTo(HashSet()) { it.edgeId }
        board.edgeLabelSizes.keys.retainAll(edgeIds)
    }
    // Takes the keyboard when a canvas inside a note is opened for editing, and resets its tools when it is left
    LaunchedEffect(isActive, isFullScreen) {
        if (!isEmbedded) return@LaunchedEffect
        if (isActive) {
            board.canvasFocusRequester.requestFocus()
        } else {
            board.editingNodeId = null
            board.selection = CanvasSelection.None
            board.isSelectingMultiple = false
            board.hoveredNodeId = null
            board.pointerIcon = PointerIcon.Hand
            board.activeTool = null
            board.eraserScreenPosition = null
            board.isToolPanelOpen = false
            isToolListOpen = false
            areControlsHidden = false
            board.pastePillAnchor = null
        }
    }

    val pixelDensity = LocalDensity.current.density

    /** Returns the world point at the middle of the board and the zoom, so the view can be saved and restored. */
    fun currentViewPosition(): CanvasViewPosition {
        val worldCenter = board.viewport.screenToWorld(Offset(board.boardSize.width / 2f, board.boardSize.height / 2f), pixelDensity)
        return CanvasViewPosition(centerX = worldCenter.x, centerY = worldCenter.y, zoom = board.viewport.zoom)
    }

    /** Moves the view to the position saved last time, once, as soon as the board's size is known. */
    fun restoreSavedViewOnce(boardWidthPx: Int, boardHeightPx: Int) {
        if (hasRestoredViewPosition || boardWidthPx <= 0 || boardHeightPx <= 0) return
        viewModel.savedViewPosition(noteId)?.let { saved ->
            board.viewport = canvasViewportCenteredOn(
                worldCenter = Offset(saved.centerX, saved.centerY),
                zoom = saved.zoom,
                screenCenter = Offset(boardWidthPx / 2f, boardHeightPx / 2f),
                density = pixelDensity
            )
        }
        hasRestoredViewPosition = true
    }

    // Saves the view position a moment after the board stops moving
    LaunchedEffect(noteId, hasRestoredViewPosition) {
        if (!hasRestoredViewPosition) return@LaunchedEffect
        snapshotFlow { currentViewPosition() }.collectLatest { position ->
            delay(VIEW_POSITION_SAVE_DELAY_MILLIS)
            viewModel.saveViewPosition(noteId, position)
        }
    }

    // Saves the view position when the canvas closes
    DisposableEffect(noteId) {
        onDispose {
            if (hasRestoredViewPosition) viewModel.saveViewPosition(noteId, currentViewPosition())
        }
    }
    val backgroundColor = MaterialTheme.colorScheme.background
    val dotColor = MaterialTheme.colorScheme.onSurface.copy(alpha = DOT_ALPHA)
    val edgeColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
    val accentColor = MaterialTheme.colorScheme.primary
    val handleFillColor = MaterialTheme.colorScheme.surface
    val handleBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
    val strokeInkColor = MaterialTheme.colorScheme.onSurface
    val isDarkTheme = LocalAppIsDark.current

    // Saves the tool settings a moment after they were picked
    LaunchedEffect(board.penStyle, board.highlighterStyle, board.eraserRadius, board.textToolStyle, board.lineStyle, board.lineStrokeStyle) {
        delay(TOOL_SETTINGS_SAVE_DELAY_MILLIS)
        viewModel.saveStrokeStyle(CanvasStrokeTool.PEN, board.penStyle)
        viewModel.saveStrokeStyle(CanvasStrokeTool.HIGHLIGHTER, board.highlighterStyle)
        viewModel.saveEraserRadius(board.eraserRadius)
        viewModel.saveTextStyle(board.textToolStyle)
        viewModel.saveLineStyle(board.lineStyle)
        viewModel.saveStrokeStyle(CanvasStrokeTool.LINE, board.lineStrokeStyle)
    }

    /** Returns the ink color for a saved color name with the given opacity, using the theme text color by default. */
    fun penInkColorFor(colorName: String?, opacity: Float): Color =
        (canvasInkColorOrNull(colorName) ?: strokeInkColor).copy(alpha = opacity)

    // Removes the live drawing once the finished stroke is part of the canvas
    LaunchedEffect(board.canvas.strokes) {
        if (board.isFinishedStrokeWaitingToAppear) {
            board.liveStrokePoints.clear()
            board.liveLine = null
            board.isFinishedStrokeWaitingToAppear = false
        }
    }

    /** Stops text editing, clears the selection and gives keyboard focus back to the board. */
    fun leaveEditingAndSelection() {
        board.editingNodeId = null
        board.selection = CanvasSelection.None
        board.isSelectingMultiple = false
        board.canvasFocusRequester.requestFocus()
    }

    val keyboardHeightPx = WindowInsets.ime.getBottom(LocalDensity.current)
    val isKeyboardOpen = keyboardHeightPx > 0
    val textBeingEdited = board.editingNodeId?.let { nodeId -> "box:$nodeId" } ?: board.editingEdgeId?.let { edgeId -> "label:$edgeId" }
    var textEditedWithKeyboard by remember(noteId) { mutableStateOf<String?>(null) }
    // Stops text editing when the phone keyboard is closed
    LaunchedEffect(isKeyboardOpen, textBeingEdited) {
        when {
            isDesktopPlatform -> Unit
            textBeingEdited == null -> textEditedWithKeyboard = null
            isKeyboardOpen -> textEditedWithKeyboard = textBeingEdited
            textBeingEdited == textEditedWithKeyboard -> leaveEditingAndSelection()
        }
    }
    val keyboardClearancePx = with(LocalDensity.current) { KEYBOARD_CLEARANCE.toPx() }
    /** Returns the world rectangle of the arrow label being edited, or null when no label is being edited. */
    fun editingEdgeLabelWorldRect(): Rect? {
        val edge = board.canvas.edges.firstOrNull { it.edgeId == board.editingEdgeId } ?: return null
        val worldCurve = worldCurveFor(edge, board.canvas.nodes.associateBy { it.nodeId }) ?: return null
        return edgeLabelWorldRect(worldCurve, board.edgeLabelSizes[edge.edgeId] ?: Size.Zero)
    }

    // Moves the board up when the keyboard covers the text being edited
    LaunchedEffect(board.editingNodeId, board.editingEdgeId, keyboardHeightPx, board.boardSize) {
        if (isDesktopPlatform || (isEmbedded && !isFullScreen) || keyboardHeightPx == 0) return@LaunchedEffect
        val editingWorldRect = board.canvas.nodes.firstOrNull { it.nodeId == board.editingNodeId }?.worldRect
            ?: editingEdgeLabelWorldRect()
            ?: return@LaunchedEffect
        val editingRect = board.viewport.worldRectToScreen(editingWorldRect, pixelDensity)
        val visibleBottom = board.boardSize.height - keyboardHeightPx - keyboardClearancePx
        val hiddenBelowKeyboard = editingRect.bottom - visibleBottom
        if (hiddenBelowKeyboard <= 0f) return@LaunchedEffect
        val roomAboveBox = (editingRect.top - keyboardClearancePx).coerceAtLeast(0f)
        board.animatePanTo(board.viewport.panOffset - Offset(0f, minOf(hiddenBelowKeyboard, roomAboveBox)))
    }

    /** Closes the tool list and the open tool settings panel. */
    fun closeToolCards() {
        isToolListOpen = false
        board.isToolPanelOpen = false
    }

    KmpBackHandler(enabled = !isDesktopPlatform && board.activeTool != null) {
        board.dropActiveTool()
    }

    KmpBackHandler(enabled = !isDesktopPlatform && (board.editingNodeId != null || board.selection != CanvasSelection.None)) {
        leaveEditingAndSelection()
    }

    KmpBackHandler(enabled = !isDesktopPlatform && (isToolListOpen || board.isToolPanelOpen)) {
        closeToolCards()
    }

    val drawingControlsAlpha = remember(noteId) { Animatable(1f) }
    // Fades the controls out while drawing, and back in a moment after the finger is lifted
    LaunchedEffect(noteId) {
        snapshotFlow {
            val isDrawingStrokeOrLine = !board.isFinishedStrokeWaitingToAppear && (board.liveStrokePoints.isNotEmpty() || board.liveLine != null)
            !isDesktopPlatform && (isDrawingStrokeOrLine || board.lassoLoopPoints.isNotEmpty() || board.eraserScreenPosition != null)
        }.collectLatest { isPenOnBoard ->
            if (isPenOnBoard) {
                drawingControlsAlpha.animateTo(0f, tween(CONTROLS_FADE_OUT_MILLIS))
            } else {
                delay(CONTROLS_RETURN_DELAY_MILLIS)
                drawingControlsAlpha.animateTo(1f, tween(CONTROLS_FADE_IN_MILLIS))
            }
        }
    }

    val isSelectionBarVisible = board.isSelectingMultiple && board.selection != CanvasSelection.None
    val isEditingAnyText = board.editingNodeId != null || board.editingEdgeId != null
    val isDrawing = drawingControlsAlpha.targetValue == 0f
    val isToolPillVisible = !areControlsHidden && !isSelectionBarVisible && !isEditingAnyText && !isDrawing
    // Reports whether the bottom controls are on screen, so the tabs button beside them can hide with them
    DisposableEffect(isToolPillVisible) {
        onToolPillVisibleChange(isToolPillVisible)
        onDispose { onToolPillVisibleChange(true) }
    }

    /** Deletes the given boxes, strokes or arrow, then stops editing and clears the selection. */
    fun deleteItems(target: CanvasSelection) {
        when (target) {
            is CanvasSelection.Items -> viewModel.deleteNodesAndStrokes(target.nodeIds, target.strokeIds)
            is CanvasSelection.Edge -> viewModel.deleteEdge(target.edgeId)
            CanvasSelection.None -> Unit
        }
        board.editingNodeId = null
        board.selection = CanvasSelection.None
    }

    /** Closes the tool panel and adds a box of the given shape in the middle of the visible board. */
    fun placeShapeAtBoardCenter(shape: CanvasNodeShape) {
        board.isToolPanelOpen = false
        val boardCenter = Offset(board.boardSize.width / 2f, board.boardSize.height / 2f)
        board.createBoxAt(board.viewport.screenToWorld(boardCenter, pixelDensity), groupToGrowId = null, shape = shape)
    }

    /** Returns the world point at the middle of the visible board. */
    fun boardCenterInWorld(): Offset = board.viewport.screenToWorld(Offset(board.boardSize.width / 2f, board.boardSize.height / 2f), pixelDensity)

    val pickImages = rememberCanvasImagesPicker { pickedFiles -> viewModel.addImagesFromFiles(pickedFiles, boardCenterInWorld()) }

    /** Builds the menu options (label, group, ungroup, duplicate, delete) for the given selection. */
    fun contextMenuOptionsFor(target: CanvasSelection): List<CanvasMenuOption> {
        val deleteOption = CanvasMenuOption(Res.string.common_delete, Res.drawable.trash, isDestructive = true) { deleteItems(target) }
        if (target is CanvasSelection.Edge) {
            val hasLabel = board.canvas.edges.any { it.edgeId == target.edgeId && !it.label.isNullOrBlank() }
            val labelOption = CanvasMenuOption(if (hasLabel) Res.string.canvas_edit_label else Res.string.canvas_add_label, Res.drawable.text_type) {
                board.selection = target
                board.editingEdgeId = target.edgeId
            }
            return listOf(labelOption, deleteOption)
        }
        if (target !is CanvasSelection.Items) return listOf(deleteOption)
        val clickedGroup = target.singleSelectedNodeId?.let { nodeId ->
            board.canvas.nodes.firstOrNull { it.nodeId == nodeId && it.isGroup }
        }
        val groupingOption = when {
            clickedGroup != null -> CanvasMenuOption(Res.string.canvas_ungroup, Res.drawable.square) {
                viewModel.ungroup(clickedGroup.nodeId)
                board.selection = CanvasSelection.None
            }
            target.nodeIds.isNotEmpty() -> CanvasMenuOption(Res.string.canvas_create_group, Res.drawable.group) {
                val newGroupId = viewModel.createGroup(target.nodeIds)
                board.selection = newGroupId?.let { CanvasSelection.Items(setOf(it)) } ?: CanvasSelection.None
            }
            else -> null
        }
        val duplicateOption = CanvasMenuOption(Res.string.canvas_duplicate, Res.drawable.copy) {
            val copies = viewModel.duplicateItems(target.nodeIds, target.strokeIds)
            board.editingNodeId = null
            board.selection = copies?.let { selectionOfItems(it.nodeIds, it.strokeIds) } ?: CanvasSelection.None
        }
        return listOfNotNull(groupingOption, duplicateOption, deleteOption)
    }

    NotePaperTextureBox(
        area = PaperTextureArea.CANVAS,
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
    ) {
        val paperGrainMover = LocalPaperGrainMover.current
        // Moves the paper texture together with the board
        LaunchedEffect(noteId, paperGrainMover) {
            var previousPanOffset = board.viewport.panOffset
            snapshotFlow { board.viewport.panOffset }.collect { panOffset ->
                paperGrainMover.moveGrainBy(panOffset - previousPanOffset)
                previousPanOffset = panOffset
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = hazeState)
                .background(backgroundColor)
                .onSizeChanged { board.boardSize = it }
                .pointerHoverIcon(board.pointerIcon)
                .focusRequester(board.canvasFocusRequester)
                .focusable()
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    val isEditingGroupTitle = board.canvas.nodes.any { it.nodeId == board.editingNodeId && it.isGroup }
                    val isEditingText = board.editingNodeId != null || board.editingEdgeId != null
                    val isCommandPressed = event.isCtrlPressed || event.isMetaPressed
                    when {
                        event.key == Key.Escape && board.activeTool != null -> {
                            board.dropActiveTool()
                            true
                        }
                        !isEditingText && isCommandPressed && event.key == Key.Z && !event.isShiftPressed -> {
                            viewModel.undo()
                            true
                        }
                        !isEditingText && isCommandPressed &&
                            (event.key == Key.Y || (event.key == Key.Z && event.isShiftPressed)) -> {
                            viewModel.redo()
                            true
                        }
                        (event.key == Key.Escape || event.key == Key.Enter) && board.editingEdgeId != null -> {
                            board.editingEdgeId = null
                            board.canvasFocusRequester.requestFocus()
                            true
                        }
                        event.key == Key.Escape && board.editingNodeId != null -> {
                            board.editingNodeId = null
                            board.canvasFocusRequester.requestFocus()
                            true
                        }
                        event.key == Key.Enter && isEditingGroupTitle -> {
                            board.editingNodeId = null
                            board.canvasFocusRequester.requestFocus()
                            true
                        }
                        !isEditingText && isCommandPressed && event.key == Key.V -> {
                            viewModel.pasteImageFromClipboard(boardCenterInWorld())
                            true
                        }
                        !isEditingText && (event.key == Key.Delete || event.key == Key.Backspace) -> {
                            deleteItems(board.selection)
                            true
                        }
                        else -> false
                    }
                }
                .pointerInput(board) {
                    if (isDesktopPlatform) handleCanvasMouseGestures(board) else handleCanvasTouchGestures(board)
                }
        ) {
            restoreSavedViewOnce(constraints.maxWidth, constraints.maxHeight)

            Canvas(Modifier.fillMaxSize()) {
                if (isDotGridVisible) drawDotGrid(board.viewport, pixelDensity, dotColor)
            }

            board.canvas.nodes.filter { it.isGroup }.sortedByDescending { it.width * it.height }.forEach { group ->
                key(group.nodeId) {
                    CanvasGroupCard(
                        group = group,
                        viewport = board.viewport,
                        isSelected = group.nodeId in board.selection.selectedNodeIds,
                        isEditingTitle = board.editingNodeId == group.nodeId,
                        cursorColor = accentColor,
                        onTitleChange = { title -> viewModel.updateNodeText(group.nodeId, title) }
                    )
                }
            }

            Canvas(Modifier.fillMaxSize()) {
                val nodesById = board.canvas.nodes.associateBy { it.nodeId }
                val draggingEdgeEnd = board.dragPreview as? CanvasDragPreview.DraggingEdgeEnd
                val arrowSize = ARROW_SIZE.toPx() * board.viewport.zoom.coerceAtMost(1f)
                board.canvas.edges.forEach { edge ->
                    if (edge.edgeId == draggingEdgeEnd?.detachedEdgeId) return@forEach
                    val curve = screenCurveFor(edge, nodesById, board.viewport, pixelDensity) ?: return@forEach
                    val isSelected = board.selection == CanvasSelection.Edge(edge.edgeId)
                    drawCanvasEdge(
                        curve = curve,
                        color = canvasInkColorOrNull(edge.color) ?: if (isSelected) accentColor else edgeColor,
                        strokeWidth = (if (isSelected) SELECTED_EDGE_STROKE_WIDTH else EDGE_STROKE_WIDTH).toPx(),
                        arrowSize = arrowSize,
                        linePattern = edge.linePattern
                    )
                }
                draggingEdgeEnd?.let { preview ->
                    val anchoredNode = nodesById[preview.anchoredNodeId] ?: return@let
                    val anchoredPoint = anchoredNode.anchorOn(preview.anchoredSide)
                    val snapTarget = preview.snapTarget
                    val snappedNode = snapTarget?.let { nodesById[it.nodeId] }
                    val loosePoint = if (snapTarget != null && snappedNode != null) snappedNode.anchorOn(snapTarget.side) else preview.looseEndWorld
                    val looseSide = if (snappedNode != null) snapTarget.side else null
                    val controlDistance = edgeControlDistance(anchoredPoint, loosePoint, EDGE_MIN_CONTROL_UNITS, EDGE_MAX_CONTROL_UNITS)
                    val worldCurve = if (preview.isDraggingArrowHead) {
                        edgeCurve(anchoredPoint, preview.anchoredSide, loosePoint, looseSide, controlDistance)
                    } else {
                        edgeCurve(loosePoint, looseSide, anchoredPoint, preview.anchoredSide, controlDistance)
                    }
                    drawCanvasEdge(worldCurve.toScreen(board.viewport, pixelDensity), CanvasSelectionColor, SELECTED_EDGE_STROKE_WIDTH.toPx(), arrowSize)
                }
            }

            val nodesById = board.canvas.nodes.associateBy { it.nodeId }
            val detachedEdgeId = (board.dragPreview as? CanvasDragPreview.DraggingEdgeEnd)?.detachedEdgeId
            board.canvas.edges.forEach { edge ->
                val isEditingLabel = edge.edgeId == board.editingEdgeId
                val label = edge.label.orEmpty()
                if (label.isBlank() && !isEditingLabel) return@forEach
                if (edge.edgeId == detachedEdgeId) return@forEach
                val worldCurve = worldCurveFor(edge, nodesById) ?: return@forEach
                key(edge.edgeId) {
                    CanvasEdgeLabel(
                        text = label,
                        worldCenter = worldCurve.pointAt(0.5f),
                        viewport = board.viewport,
                        isSelected = board.selection == CanvasSelection.Edge(edge.edgeId),
                        isEditing = isEditingLabel,
                        cursorColor = accentColor,
                        onTextChange = { text -> viewModel.updateEdgeLabel(edge.edgeId, text) },
                        onDone = {
                            board.editingEdgeId = null
                            board.canvasFocusRequester.requestFocus()
                        },
                        onSizeMeasured = { worldSize -> board.edgeLabelSizes[edge.edgeId] = worldSize }
                    )
                }
            }

            board.canvas.nodes.filter { !it.isGroup }.forEach { node ->
                key(node.nodeId) {
                    if (node.isFreeText) {
                        CanvasFreeTextCard(
                            node = node,
                            viewport = board.viewport,
                            isSelected = node.nodeId in board.selection.selectedNodeIds,
                            isEditing = board.editingNodeId == node.nodeId,
                            cursorColor = accentColor,
                            onTextChange = { text -> viewModel.updateNodeText(node.nodeId, text) },
                            onSizeMeasured = { width, height -> viewModel.setFreeTextSize(node.nodeId, width, height) }
                        )
                    } else if (node.isImage) {
                        CanvasImageCard(
                            node = node,
                            viewport = board.viewport,
                            isSelected = node.nodeId in board.selection.selectedNodeIds
                        )
                    } else {
                        CanvasNodeCard(
                            node = node,
                            viewport = board.viewport,
                            isSelected = node.nodeId in board.selection.selectedNodeIds,
                            isEditing = board.editingNodeId == node.nodeId,
                            scrollState = board.nodeScrollStates.getOrPut(node.nodeId) { ScrollState(initial = 0) },
                            cursorColor = accentColor,
                            onTextChange = { text -> viewModel.updateNodeText(node.nodeId, text) },
                            onTextHeightMeasured = { textHeight -> viewModel.growNodeToFitText(node.nodeId, textHeight) }
                        )
                    }
                }
            }

            Canvas(Modifier.fillMaxSize()) {
                board.strokeCache.forgetStrokesNotIn(board.canvas.strokes)
                val pixelsPerUnit = board.viewport.pixelsPerUnit(pixelDensity)
                val visibleBoardArea = Rect(
                    topLeft = board.viewport.screenToWorld(Offset.Zero, pixelDensity),
                    bottomRight = board.viewport.screenToWorld(Offset(size.width, size.height), pixelDensity)
                )
                val (highlighterStrokes, penStrokes) = board.canvas.strokes
                    .filter { stroke -> board.strokeCache.boundsOnBoard(stroke).overlaps(visibleBoardArea) }
                    .partition { it.tool == CanvasStrokeTool.HIGHLIGHTER }

                val highlighterAlpha = if (isDarkTheme) HIGHLIGHTER_ALPHA_IN_DARK_THEME else HIGHLIGHTER_ALPHA_IN_LIGHT_THEME

                /** Returns the see-through highlighter color for a saved color name, adjusted for light or dark theme. */
                fun highlighterColorFor(colorName: String?, opacity: Float) =
                    canvasHighlighterColorFor(colorName, isDarkTheme).copy(alpha = highlighterAlpha * opacity)

                /** Draws the stroke still being drawn, but only if it uses the given tool. */
                fun DrawScope.drawLiveStrokeIfUsing(tool: CanvasStrokeTool, color: Color) {
                    if (board.liveStrokeTool != tool || board.liveStrokePoints.isEmpty()) return
                    val style = board.styleFor(tool)
                    val outline = canvasStrokeOutline(board.liveStrokePoints, style.width, style.usesPressure, isComplete = false)
                    drawPath(outline.toSmoothPath(), color)
                }

                withTransform({
                    translate(board.viewport.panOffset.x, board.viewport.panOffset.y)
                    scale(pixelsPerUnit, pixelsPerUnit, pivot = Offset.Zero)
                }) {
                    highlighterStrokes.forEach { stroke ->
                        translate(stroke.x, stroke.y) { drawPath(board.strokeCache.pathFor(stroke), highlighterColorFor(stroke.color, stroke.opacity)) }
                    }
                    drawLiveStrokeIfUsing(CanvasStrokeTool.HIGHLIGHTER, highlighterColorFor(board.highlighterStyle.colorName, board.highlighterStyle.opacity))
                    penStrokes.forEach { stroke ->
                        val inkColor = penInkColorFor(stroke.color, stroke.opacity)
                        if (stroke.tool == CanvasStrokeTool.LINE) {
                            board.strokeCache.lineEndsOf(stroke)?.let { (lineStart, lineEnd) ->
                                drawCanvasLine(lineStart, lineEnd, stroke.width, inkColor, stroke.linePattern, stroke.hasArrowHead)
                            }
                        } else {
                            translate(stroke.x, stroke.y) { drawPath(board.strokeCache.pathFor(stroke), inkColor) }
                        }
                    }
                    board.liveLine?.let { (lineStart, lineEnd) ->
                        drawCanvasLine(
                            start = lineStart,
                            end = lineEnd,
                            width = board.lineStrokeStyle.width,
                            color = penInkColorFor(board.lineStrokeStyle.colorName, board.lineStrokeStyle.opacity),
                            pattern = board.lineStyle.pattern,
                            hasArrowHead = board.lineStyle.hasArrowHead
                        )
                    }
                    drawLiveStrokeIfUsing(CanvasStrokeTool.PEN, penInkColorFor(board.penStyle.colorName, board.penStyle.opacity))
                }
                board.eraserScreenPosition?.let { center ->
                    drawCircle(color = handleBorderColor, radius = board.eraserRadiusInPixels(), center = center, style = Stroke(width = 1.dp.toPx()))
                }
            }

            Canvas(Modifier.fillMaxSize()) {
                (board.dragPreview as? CanvasDragPreview.DrawingShape)?.let { preview ->
                    val screenRect = board.viewport.worldRectToScreen(board.shapeToDraw.rectDrawnBetween(preview.startWorld, preview.currentWorld), pixelDensity)
                    drawRect(
                        color = accentColor,
                        topLeft = screenRect.topLeft,
                        size = screenRect.size,
                        style = Stroke(width = EDGE_STROKE_WIDTH.toPx())
                    )
                }
                if (board.lassoLoopPoints.size >= 2) {
                    val loopPath = Path()
                    board.lassoLoopPoints.forEachIndexed { index, worldPoint ->
                        val screenPoint = board.viewport.worldToScreen(worldPoint, pixelDensity)
                        if (index == 0) loopPath.moveTo(screenPoint.x, screenPoint.y) else loopPath.lineTo(screenPoint.x, screenPoint.y)
                    }
                    drawPath(loopPath, CanvasSelectionColor, style = dashedSelectionLine())
                }
                board.visibleSelectionBoxOnScreen()?.let { selectionBox -> drawSelectionBox(selectionBox) }
                val draggingEdgeEnd = board.dragPreview as? CanvasDragPreview.DraggingEdgeEnd
                val handleRadius = (if (isDesktopPlatform) HANDLE_RADIUS else TOUCH_HANDLE_RADIUS).toPx()
                val handleNodeIds = listOfNotNull(board.hoveredNodeId, board.selection.singleSelectedNodeId.takeUnless { board.isSelectingMultiple })
                val nodesShowingHandles = if (draggingEdgeEnd != null) {
                    board.canvas.nodes.filter { it.nodeId != draggingEdgeEnd.anchoredNodeId }
                } else {
                    board.canvas.nodes.filter { it.nodeId in handleNodeIds && it.nodeId != board.editingNodeId }
                }
                nodesShowingHandles.forEach { node ->
                    CanvasSide.entries.forEach { side ->
                        val center = board.viewport.worldToScreen(node.anchorOn(side), pixelDensity)
                        drawCircle(color = handleFillColor, radius = handleRadius, center = center)
                        drawCircle(color = handleBorderColor, radius = handleRadius, center = center, style = Stroke(width = 1.dp.toPx()))
                    }
                }
                draggingEdgeEnd?.snapTarget?.let { snapTarget ->
                    val snappedNode = board.canvas.nodes.firstOrNull { it.nodeId == snapTarget.nodeId } ?: return@let
                    val center = board.viewport.worldToScreen(snappedNode.anchorOn(snapTarget.side), pixelDensity)
                    drawCircle(color = CanvasSelectionColor, radius = handleRadius * SNAPPED_HANDLE_SCALE, center = center)
                }
            }
        }

        val selectedNode = board.selection.singleSelectedNodeId?.let { nodeId -> board.canvas.nodes.firstOrNull { it.nodeId == nodeId } }
        val isTypingInFreeText = selectedNode != null && selectedNode.isFreeText && board.editingNodeId == selectedNode.nodeId
        if (selectedNode != null && board.dragPreview == null && !board.isSelectingMultiple && !isTypingInFreeText) {
            val pillAnchorWorldRect = if (selectedNode.isGroup) selectedNode.groupTitleWorldRect else selectedNode.worldRect
            val pillAnchorRect = board.viewport.worldRectToScreen(pillAnchorWorldRect, pixelDensity)
            CanvasSelectionPill(
                boxTopCenterOnScreen = Offset(pillAnchorRect.center.x, pillAnchorRect.top),
                currentColorName = selectedNode.color,
                onDelete = { deleteItems(CanvasSelection.Items(setOf(selectedNode.nodeId))) },
                onColorSelected = { colorName -> viewModel.setNodeColor(selectedNode.nodeId, colorName) },
                showsColorOption = !selectedNode.isFreeText && !selectedNode.isImage
            )
        }

        val selectedEdge = (board.selection as? CanvasSelection.Edge)?.let { edgeSelection -> board.canvas.edges.firstOrNull { it.edgeId == edgeSelection.edgeId } }
        val selectedEdgeCurve = selectedEdge?.let { edge -> worldCurveFor(edge, board.canvas.nodes.associateBy { it.nodeId }) }
        if (selectedEdge != null && selectedEdgeCurve != null && board.dragPreview == null && !board.isSelectingMultiple) {
            val showsLabel = !selectedEdge.label.isNullOrBlank() || board.editingEdgeId == selectedEdge.edgeId
            val labelSize = board.edgeLabelSizes[selectedEdge.edgeId]?.takeIf { showsLabel }
            val pillAnchorWorld = if (labelSize != null) {
                edgeLabelWorldRect(selectedEdgeCurve, labelSize).topCenter
            } else {
                selectedEdgeCurve.pointAt(0.5f)
            }
            CanvasEdgeSelectionPill(
                anchorOnScreen = board.viewport.worldToScreen(pillAnchorWorld, pixelDensity),
                currentColorName = selectedEdge.color,
                currentLinePattern = selectedEdge.linePattern,
                onDelete = { deleteItems(CanvasSelection.Edge(selectedEdge.edgeId)) },
                onColorSelected = { colorName -> viewModel.setEdgeColor(selectedEdge.edgeId, colorName) },
                onLinePatternSelected = { linePattern -> viewModel.setEdgeLinePattern(selectedEdge.edgeId, linePattern) }
            )
        }

        val selectedLine = board.selection.selectedStrokeIds.singleOrNull()
            ?.takeIf { board.selection.selectedNodeIds.isEmpty() }
            ?.let { strokeId -> board.canvas.strokes.firstOrNull { it.strokeId == strokeId && it.tool == CanvasStrokeTool.LINE } }
        val selectedLineBox = selectedLine?.let { board.selectedItemsBoundsOnScreen() }
        if (selectedLine != null && selectedLineBox != null && !board.isSelectingMultiple) {
            CanvasLineSelectionPill(
                anchorOnScreen = Offset(selectedLineBox.center.x, selectedLineBox.top),
                onDelete = { deleteItems(lineOnlySelection(selectedLine.strokeId)) }
            )
        }

        board.contextMenuRequest?.let { request ->
            CanvasContextMenu(
                anchorOnScreen = request.anchorOnScreen,
                options = if (request.target == CanvasSelection.None) {
                    val pasteWorldCenter = board.viewport.screenToWorld(request.anchorOnScreen, pixelDensity)
                    listOf(CanvasMenuOption(Res.string.canvas_paste_image, Res.drawable.image) { viewModel.pasteImageFromClipboard(pasteWorldCenter) })
                } else {
                    contextMenuOptionsFor(request.target)
                },
                onDismiss = { board.contextMenuRequest = null }
            )
        }

        if (isAddingImage) CanvasAddingImageOverlay()

        board.pastePillAnchor?.let { anchor ->
            CanvasPastePill(
                anchorOnScreen = anchor,
                onPaste = {
                    board.pastePillAnchor = null
                    viewModel.pasteImageFromClipboard(board.viewport.screenToWorld(anchor, pixelDensity))
                }
            )
        }

        CompositionLocalProvider(LocalHoldsPaperGrainStill provides true) {
            val areControlsVisible = !isEmbedded || isActive
            val drawingFadeModifier = Modifier.graphicsLayer { alpha = drawingControlsAlpha.value }

            /** Stops text editing and undoes the last canvas change. */
            fun undoCanvasStep() {
                board.editingNodeId = null
                viewModel.undo()
            }

            /** Stops text editing and redoes the last undone canvas change. */
            fun redoCanvasStep() {
                board.editingNodeId = null
                viewModel.redo()
            }

            /** Shows or hides the dot grid background and saves the choice for this note. */
            fun toggleDotGrid() {
                isDotGridVisible = !isDotGridVisible
                viewModel.saveDotGridVisible(noteId, isDotGridVisible)
            }

            /** Picks a tool (or puts it away if already picked), clears the selection and opens the image picker for Image. */
            fun chooseTool(tool: CanvasTool) {
                board.activeTool = if (board.activeTool == tool || tool == CanvasTool.IMAGE) null else tool
                board.isToolPanelOpen = !isDesktopPlatform && board.activeTool == CanvasTool.SHAPES
                board.editingNodeId = null
                board.selection = CanvasSelection.None
                board.isSelectingMultiple = false
                board.hoveredNodeId = null
                board.eraserScreenPosition = null
                board.pointerIcon = when {
                    board.activeTool.drawsOnBoard || board.activeTool == CanvasTool.LASSO -> PointerIcon.Crosshair
                    board.activeTool == CanvasTool.TEXT -> PointerIcon.Text
                    else -> PointerIcon.Default
                }
                board.canvasFocusRequester.requestFocus()
                if (tool == CanvasTool.IMAGE) {
                    pickImages()
                }
            }

            val selectedFreeText = board.selection.singleSelectedNodeId?.let { nodeId ->
                board.canvas.nodes.firstOrNull { it.nodeId == nodeId && it.isFreeText }
            }
            val lineToStyle = selectedLine?.takeIf { board.activeTool == CanvasTool.LINE || !board.activeTool.hasToolSettings() }
            val hasCardToOpen = board.activeTool.hasToolSettings() || selectedFreeText != null || lineToStyle != null
            // Closes the settings card when there is nothing left to set
            LaunchedEffect(hasCardToOpen) {
                if (!hasCardToOpen) board.isToolPanelOpen = false
            }

            val toolCards: @Composable (Modifier, Boolean) -> Unit = { cardModifier, areCardsOpen ->
                AnimatedVisibility(
                    visible = board.activeTool == CanvasTool.PEN && areCardsOpen,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = cardModifier
                ) {
                    CanvasStrokeStylePanel(
                        tool = CanvasStrokeTool.PEN,
                        style = board.penStyle,
                        hazeState = hazeState,
                        onStyleChange = { newStyle -> board.penStyle = newStyle },
                        onInteractionFinished = { board.canvasFocusRequester.requestFocus() }
                    )
                }
                AnimatedVisibility(
                    visible = board.activeTool == CanvasTool.HIGHLIGHTER && areCardsOpen,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = cardModifier
                ) {
                    CanvasStrokeStylePanel(
                        tool = CanvasStrokeTool.HIGHLIGHTER,
                        style = board.highlighterStyle,
                        hazeState = hazeState,
                        onStyleChange = { newStyle -> board.highlighterStyle = newStyle },
                        onInteractionFinished = { board.canvasFocusRequester.requestFocus() }
                    )
                }
                AnimatedVisibility(
                    visible = (board.activeTool == CanvasTool.TEXT || selectedFreeText != null) && areCardsOpen,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = cardModifier
                ) {
                    CanvasTextStylePanel(
                        style = selectedFreeText?.textStyle ?: board.textToolStyle,
                        hazeState = hazeState,
                        onStyleChange = { newStyle ->
                            board.textToolStyle = newStyle
                            selectedFreeText?.let { viewModel.setFreeTextStyle(it.nodeId, newStyle) }
                        }
                    )
                }
                AnimatedVisibility(
                    visible = (board.activeTool == CanvasTool.LINE || lineToStyle != null) && areCardsOpen,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = cardModifier
                ) {
                    CanvasLinePanel(
                        selectedStyle = lineToStyle?.lineStyle ?: board.lineStyle,
                        strokeStyle = lineToStyle?.let { line -> board.lineStrokeStyle.copy(colorName = line.color, width = line.width) } ?: board.lineStrokeStyle,
                        hazeState = hazeState,
                        onStyleChange = { newStyle ->
                            board.lineStyle = newStyle
                            lineToStyle?.let { viewModel.setLineStyle(it.strokeId, newStyle) }
                        },
                        onStrokeStyleChange = { newStyle ->
                            board.lineStrokeStyle = newStyle
                            lineToStyle?.let { viewModel.setLineColorAndWidth(it.strokeId, newStyle.colorName, newStyle.width) }
                        }
                    )
                }
                AnimatedVisibility(
                    visible = board.activeTool == CanvasTool.SHAPES && areCardsOpen,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = cardModifier
                ) {
                    CanvasShapePanel(
                        hazeState = hazeState,
                        selectedShape = if (isDesktopPlatform) board.shapeToDraw else null,
                        onShapeSelected = { shape ->
                            if (isDesktopPlatform) board.shapeToDraw = shape else placeShapeAtBoardCenter(shape)
                        }
                    )
                }
                AnimatedVisibility(
                    visible = board.activeTool == CanvasTool.ERASER && areCardsOpen,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = cardModifier
                ) {
                    CanvasEraserSizePanel(
                        radius = board.eraserRadius,
                        hazeState = hazeState,
                        onRadiusChange = { newRadius -> board.eraserRadius = newRadius },
                        onInteractionFinished = { board.canvasFocusRequester.requestFocus() }
                    )
                }
            }

            if (isDesktopPlatform) {
                CanvasDesktopLayer(
                    noteId = noteId,
                    viewModel = viewModel,
                    hazeState = hazeState,
                    isEmbedded = isEmbedded,
                    isStickyNote = isStickyNote,
                    isFullScreen = isFullScreen,
                    onToggleFullScreen = onToggleFullScreen,
                    onNavigateBack = onNavigateBack,
                    isFavorite = isFavorite,
                    canBeFavorited = canBeFavorited,
                    canBeDuplicated = canBeDuplicated,
                    destinationChoices = destinationChoices,
                    areControlsVisible = areControlsVisible,
                    areControlsHidden = areControlsHidden,
                    drawingFadeModifier = drawingFadeModifier,
                    boardHeight = with(LocalDensity.current) { board.boardSize.height.toDp() },
                    activeTool = board.activeTool,
                    isDotGridVisible = isDotGridVisible,
                    onToggleDotGrid = { toggleDotGrid() },
                    onZoomIn = { board.zoomAroundBoardCenter(ZOOM_BUTTON_STEP) },
                    onZoomOut = { board.zoomAroundBoardCenter(1f / ZOOM_BUTTON_STEP) },
                    onShowBusiestArea = { board.showBusiestArea() },
                    onUndo = { undoCanvasStep() },
                    onRedo = { redoCanvasStep() },
                    onMoveClick = {
                        board.dropActiveTool()
                        board.canvasFocusRequester.requestFocus()
                    },
                    onToolClick = { tool -> chooseTool(tool) },
                    toolCards = toolCards
                )
            } else {
                CanvasPhoneLayer(
                    noteId = noteId,
                    viewModel = viewModel,
                    hazeState = hazeState,
                    toolPillHost = toolPillHost,
                    isEmbedded = isEmbedded,
                    isFullScreen = isFullScreen,
                    onToggleFullScreen = onToggleFullScreen,
                    onNavigateBack = onNavigateBack,
                    isFavorite = isFavorite,
                    canBeFavorited = canBeFavorited,
                    canBeDuplicated = canBeDuplicated,
                    destinationChoices = destinationChoices,
                    areControlsVisible = areControlsVisible,
                    areControlsHidden = areControlsHidden,
                    onHideControls = { areControlsHidden = true },
                    onShowControls = { areControlsHidden = false },
                    drawingFadeModifier = drawingFadeModifier,
                    boardWidthPx = board.boardSize.width,
                    zoomPercent = { (board.viewport.zoom * 100).roundToInt() },
                    onZoomIn = { board.zoomAroundBoardCenter(ZOOM_BUTTON_STEP) },
                    onZoomOut = { board.zoomAroundBoardCenter(1f / ZOOM_BUTTON_STEP) },
                    onShowBusiestArea = { board.showBusiestArea() },
                    isDotGridVisible = isDotGridVisible,
                    onToggleDotGrid = { toggleDotGrid() },
                    onUndo = { undoCanvasStep() },
                    onRedo = { redoCanvasStep() },
                    activeTool = board.activeTool,
                    isEditingText = board.editingNodeId != null,
                    isToolListOpen = isToolListOpen,
                    isToolPanelOpen = board.isToolPanelOpen,
                    hasCardToOpen = hasCardToOpen,
                    onToolButtonClick = {
                        isToolListOpen = !isToolListOpen
                        board.isToolPanelOpen = false
                    },
                    onToolSettingsClick = {
                        isToolListOpen = false
                        board.isToolPanelOpen = !board.isToolPanelOpen
                    },
                    onCloseToolCards = { closeToolCards() },
                    onMovePicked = {
                        isToolListOpen = false
                        board.dropActiveTool()
                    },
                    onToolPicked = { tool ->
                        isToolListOpen = false
                        chooseTool(tool)
                    },
                    isSelectionBarVisible = isSelectionBarVisible,
                    selectedCount = if (board.selection is CanvasSelection.Edge) 1 else board.selection.selectedItemCount,
                    selectionOptions = contextMenuOptionsFor(board.selection).map { option ->
                        option.copy(onClick = {
                            option.onClick()
                            board.isSelectingMultiple = board.selection.showsSelectionBox
                        })
                    },
                    onCloseSelection = { leaveEditingAndSelection() },
                    toolCards = toolCards
                )
            }
        }
    }
}

/** Draws a group on the board: its title above (editable when editing) and its filled, outlined area below. */
@Composable
internal fun CanvasGroupCard(
    group: CanvasNodeEntity,
    viewport: CanvasViewport,
    isSelected: Boolean,
    isEditingTitle: Boolean,
    cursorColor: Color,
    onTitleChange: (String) -> Unit
) {
    val baseDensity = LocalDensity.current
    val screenTopLeft = viewport.worldToScreen(group.groupTitleWorldRect.topLeft, baseDensity.density)
    val zoomedDensity = Density(baseDensity.density * viewport.zoom, baseDensity.fontScale)
    val groupShape = RoundedCornerShape(GROUP_CORNER_RADIUS)
    val selectionBorderWidth = (2f / viewport.zoom).dp
    val groupBorderWidth = (1f / viewport.zoom).dp
    val groupBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = GROUP_BORDER_ALPHA)
    val fillColor = if (group.color == null) {
        MaterialTheme.colorScheme.background
    } else {
        canvasNodeBackgroundFor(group.color).copy(alpha = COLORED_GROUP_FILL_ALPHA)
    }
    val titleStyle = MaterialTheme.typography.bodyLarge.copy(
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = GROUP_TITLE_ALPHA),
        fontWeight = FontWeight.Medium
    )

    Box(
        Modifier
            .offset { IntOffset(screenTopLeft.x.roundToInt(), screenTopLeft.y.roundToInt()) }
            .wrapContentSize(align = Alignment.TopStart, unbounded = true)
    ) {
        CompositionLocalProvider(LocalDensity provides zoomedDensity) {
            Column {
                Box(
                    modifier = Modifier
                        .size(group.width.dp, CANVAS_GROUP_TITLE_HEIGHT.dp)
                        .padding(start = 4.dp, bottom = 4.dp),
                    contentAlignment = Alignment.BottomStart
                ) {
                    val shownTitle = shownCanvasGroupTitle(group.text)
                    if (isEditingTitle) {
                        CanvasNodeTextField(
                            text = shownTitle,
                            textStyle = titleStyle,
                            cursorColor = cursorColor,
                            onTextChange = onTitleChange,
                            singleLine = true
                        )
                    } else {
                        Text(text = shownTitle, style = titleStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Box(
                    Modifier
                        .size(group.width.dp, group.height.dp)
                        .background(fillColor, groupShape)
                        .then(
                            if (isSelected) Modifier.border(selectionBorderWidth, CanvasSelectionColor, groupShape)
                            else Modifier.border(groupBorderWidth, groupBorderColor, groupShape)
                        )
                )
            }
        }
    }
}

/** Draws a box on the board in its shape and color, showing its text or a text field while it is being edited. */
@Composable
internal fun CanvasNodeCard(
    node: CanvasNodeEntity,
    viewport: CanvasViewport,
    isSelected: Boolean,
    isEditing: Boolean,
    scrollState: ScrollState,
    cursorColor: Color,
    onTextChange: (String) -> Unit,
    onTextHeightMeasured: (Float) -> Unit
) {
    val baseDensity = LocalDensity.current
    val screenTopLeft = viewport.worldToScreen(Offset(node.x, node.y), baseDensity.density)
    val zoomedDensity = Density(baseDensity.density * viewport.zoom, baseDensity.fontScale)
    val shape = node.shape
    val cardShape = remember(shape) {
        if (shape.isPlainCard) RoundedCornerShape(CARD_CORNER_RADIUS) else CanvasNodeOutlineShape(shape, CARD_CORNER_RADIUS)
    }
    val selectionBorderWidth = (2f / viewport.zoom).dp
    val shapeLineWidth = (1f / viewport.zoom).dp
    val shapeLineColor = MaterialTheme.colorScheme.onSurface.copy(alpha = SHAPE_LINE_ALPHA)
    val backgroundColor = canvasNodeBackgroundFor(node.color)
    val textStyle = MaterialTheme.typography.bodyLarge.copy(
        color = savedCustomColorOrNull(node.color)?.let(::readableTextColorOn) ?: MaterialTheme.colorScheme.onSurface,
        textAlign = if (shape.hasRectangularTextArea) TextAlign.Start else TextAlign.Center
    )
    val textPadding = shape.textPadding(node.width, node.height)
    val textAreaHeight = node.height - textPadding.top - textPadding.bottom
    var textHiddenWhenEditingStarted by remember(isEditing) { mutableStateOf<Int?>(null) }

    Box(
        Modifier
            .offset { IntOffset(screenTopLeft.x.roundToInt(), screenTopLeft.y.roundToInt()) }
            .wrapContentSize(align = Alignment.TopStart, unbounded = true)
    ) {
        CompositionLocalProvider(LocalDensity provides zoomedDensity) {
            Box(
                modifier = Modifier
                    .width(node.width.dp)
                    .then(if (isEditing) Modifier.heightIn(min = node.height.dp) else Modifier.height(node.height.dp))
                    .then(if (isSelected) Modifier.border(selectionBorderWidth, CanvasSelectionColor, cardShape) else Modifier)
                    .clip(cardShape)
                    .background(backgroundColor)
                    .then(
                        if (shape.isPlainCard) Modifier
                        else Modifier.drawBehind { drawShapeLines(shape, shapeLineColor, shapeLineWidth.toPx()) }
                    )
                    .padding(
                        start = textPadding.start.dp,
                        top = textPadding.top.dp,
                        end = textPadding.end.dp,
                        bottom = textPadding.bottom.dp
                    ),
                contentAlignment = if (shape.hasRectangularTextArea) Alignment.TopStart else Alignment.Center
            ) {
                if (isEditing) {
                    CanvasNodeTextField(
                        text = node.text,
                        textStyle = textStyle,
                        cursorColor = cursorColor,
                        onTextChange = onTextChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .layout { measurable, constraints ->
                                val fullTextHeight = measurable.maxIntrinsicHeight(constraints.maxWidth)
                                val hiddenTextHeight = textHiddenWhenEditingStarted
                                    ?: (fullTextHeight - textAreaHeight.dp.roundToPx()).coerceAtLeast(0)
                                        .also { textHiddenWhenEditingStarted = it }
                                val shownTextHeight = (fullTextHeight - hiddenTextHeight)
                                    .coerceIn(constraints.minHeight, constraints.maxHeight)
                                val placeable = measurable.measure(
                                    constraints.copy(minHeight = shownTextHeight, maxHeight = shownTextHeight)
                                )
                                onTextHeightMeasured(shownTextHeight.toDp().value)
                                layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                            }
                    )
                } else {
                    Text(text = node.text, style = textStyle, modifier = Modifier.verticalScroll(scrollState))
                }
            }
        }
    }
}

/** Draws an arrow's label centered on a world point, as text or a one-line text field, and reports its size. */
@Composable
internal fun CanvasEdgeLabel(
    text: String,
    worldCenter: Offset,
    viewport: CanvasViewport,
    isSelected: Boolean,
    isEditing: Boolean,
    cursorColor: Color,
    onTextChange: (String) -> Unit,
    onDone: () -> Unit,
    onSizeMeasured: (Size) -> Unit
) {
    val baseDensity = LocalDensity.current
    val screenCenter = viewport.worldToScreen(worldCenter, baseDensity.density)
    val pixelsPerUnit = viewport.pixelsPerUnit(baseDensity.density)
    val zoomedDensity = Density(pixelsPerUnit, baseDensity.fontScale)
    val textStyle = MaterialTheme.typography.labelSmall.copy(
        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = EDGE_LABEL_TEXT_ALPHA),
        textAlign = TextAlign.Center
    )

    Box(
        Modifier.layout { measurable, _ ->
            val placeable = measurable.measure(Constraints())
            layout(placeable.width, placeable.height) {
                placeable.place(
                    x = (screenCenter.x - placeable.width / 2f).roundToInt(),
                    y = (screenCenter.y - placeable.height / 2f).roundToInt()
                )
            }
        }
    ) {
        CompositionLocalProvider(LocalDensity provides zoomedDensity) {
            val labelModifier = Modifier
                .onSizeChanged { measured -> onSizeMeasured(Size(measured.width / pixelsPerUnit, measured.height / pixelsPerUnit)) }
                .widthIn(min = if (isEditing) EDGE_LABEL_MIN_EDITING_WIDTH else 0.dp, max = CANVAS_EDGE_LABEL_MAX_WIDTH.dp)
                .background(MaterialTheme.colorScheme.background, RoundedCornerShape(EDGE_LABEL_CORNER_RADIUS))
                .padding(horizontal = EDGE_LABEL_HORIZONTAL_PADDING, vertical = EDGE_LABEL_VERTICAL_PADDING)
            if (isEditing) {
                CanvasNodeTextField(
                    text = text,
                    textStyle = textStyle,
                    cursorColor = cursorColor,
                    onTextChange = onTextChange,
                    singleLine = true,
                    onDone = onDone,
                    modifier = labelModifier
                )
            } else {
                Text(text = text, style = textStyle, modifier = labelModifier)
            }
        }
    }
}

/** Draws a free text item with its own font and colors, and reports its new size when it grows or shrinks. */
@Composable
internal fun CanvasFreeTextCard(
    node: CanvasNodeEntity,
    viewport: CanvasViewport,
    isSelected: Boolean,
    isEditing: Boolean,
    cursorColor: Color,
    onTextChange: (String) -> Unit,
    onSizeMeasured: (width: Float, height: Float) -> Unit
) {
    val baseDensity = LocalDensity.current
    val screenTopLeft = viewport.worldToScreen(Offset(node.x, node.y), baseDensity.density)
    val zoomedDensity = Density(baseDensity.density * viewport.zoom, baseDensity.fontScale)
    val selectionBorderWidth = (1f / viewport.zoom).dp
    val style = node.textStyle
    val textStyle = MaterialTheme.typography.bodyLarge.copy(
        color = canvasInkColorOrNull(style.textColor)
            ?: savedCustomColorOrNull(style.backgroundColor)?.let(::readableTextColorOn)
            ?: MaterialTheme.colorScheme.onSurface,
        fontFamily = CanvasTextFont.named(style.fontFamily).fontFamily(),
        fontWeight = FontWeight(style.fontWeight),
        fontSize = style.fontSize.sp,
        lineHeight = (style.fontSize * CANVAS_FREE_TEXT_LINE_HEIGHT_RATIO).sp,
        textAlign = CanvasTextAlignment.named(style.textAlign).textAlign
    )
    val backgroundColor = style.backgroundColor?.let { canvasNodeBackgroundFor(it) }

    Box(
        Modifier
            .offset { IntOffset(screenTopLeft.x.roundToInt(), screenTopLeft.y.roundToInt()) }
            .wrapContentSize(align = Alignment.TopStart, unbounded = true)
    ) {
        CompositionLocalProvider(LocalDensity provides zoomedDensity) {
            Box(
                modifier = Modifier
                    .onSizeChanged { size ->
                        val measuredWidth = size.width / zoomedDensity.density
                        val measuredHeight = size.height / zoomedDensity.density
                        val sizeChanged = abs(measuredWidth - node.width) > FREE_TEXT_SIZE_CHANGE_TO_SAVE ||
                            abs(measuredHeight - node.height) > FREE_TEXT_SIZE_CHANGE_TO_SAVE
                        if ((isEditing || isSelected) && sizeChanged) onSizeMeasured(measuredWidth, measuredHeight)
                    }
                    .then(
                        if (isSelected && !isEditing) Modifier.border(selectionBorderWidth, CanvasSelectionColor, RoundedCornerShape(CARD_CORNER_RADIUS))
                        else Modifier
                    )
                    .then(
                        if (backgroundColor != null) Modifier.background(backgroundColor, RoundedCornerShape(CARD_CORNER_RADIUS))
                        else Modifier
                    )
                    .padding(CANVAS_FREE_TEXT_PADDING.dp)
            ) {
                if (isEditing) {
                    CanvasNodeTextField(
                        text = node.text,
                        textStyle = textStyle,
                        cursorColor = cursorColor,
                        onTextChange = onTextChange,
                        modifier = Modifier.widthIn(min = FREE_TEXT_MIN_TEXT_WIDTH).width(IntrinsicSize.Max)
                    )
                } else {
                    Text(text = node.text, style = textStyle, softWrap = false)
                }
            }
        }
    }
}

/** Draws the outline of a non-card shape, plus its extra detail line when the shape has one. */
private fun DrawScope.drawShapeLines(shape: CanvasNodeShape, color: Color, lineWidth: Float) {
    val cornerRadius = CARD_CORNER_RADIUS.toPx()
    drawPath(shape.outlinePath(size, cornerRadius), color, style = Stroke(width = lineWidth * 2f))
    shape.detailLinePath(size, CANVAS_DOUBLE_LINE_GAP.dp.toPx(), cornerRadius)?.let { detailLine ->
        drawPath(detailLine, color, style = Stroke(width = lineWidth))
    }
}

/** Shows a text field that takes focus right away with the cursor at the end, used to edit board text. */
@Composable
private fun CanvasNodeTextField(
    text: String,
    textStyle: TextStyle,
    cursorColor: Color,
    onTextChange: (String) -> Unit,
    singleLine: Boolean = false,
    onDone: (() -> Unit)? = null,
    modifier: Modifier = Modifier.fillMaxSize()
) {
    val focusRequester = remember { FocusRequester() }
    var fieldValue by remember { mutableStateOf(TextFieldValue(text, TextRange(text.length))) }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    BasicTextField(
        value = fieldValue,
        onValueChange = { newValue ->
            fieldValue = newValue
            if (newValue.text != text) onTextChange(newValue.text)
        },
        textStyle = textStyle,
        singleLine = singleLine,
        keyboardOptions = if (onDone == null) KeyboardOptions.Default else KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = if (onDone == null) KeyboardActions.Default else KeyboardActions(onDone = { onDone() }),
        cursorBrush = SolidColor(cursorColor),
        modifier = modifier.focusRequester(focusRequester)
    )
}

internal val CanvasTool?.strokeTool: CanvasStrokeTool?
    get() = when (this) {
        CanvasTool.PEN -> CanvasStrokeTool.PEN
        CanvasTool.HIGHLIGHTER -> CanvasStrokeTool.HIGHLIGHTER
        else -> null
    }

internal val CanvasTool?.drawsOrErases: Boolean
    get() = strokeTool != null || this == CanvasTool.ERASER

internal val CanvasTool?.drawsOnBoard: Boolean
    get() = drawsOrErases || this == CanvasTool.LINE

/** Returns an arrow's curve in screen pixels, or null if one of its boxes is missing. */
internal fun screenCurveFor(
    edge: CanvasEdgeEntity,
    nodesById: Map<String, CanvasNodeEntity>,
    viewport: CanvasViewport,
    density: Float
): CanvasCurve? = worldCurveFor(edge, nodesById)?.toScreen(viewport, density)

/** Returns an arrow's curve in world units between the sides of its two boxes, or null if a box is missing. */
internal fun worldCurveFor(edge: CanvasEdgeEntity, nodesById: Map<String, CanvasNodeEntity>): CanvasCurve? {
    val fromNode = nodesById[edge.fromNodeId] ?: return null
    val toNode = nodesById[edge.toNodeId] ?: return null
    val startWorld = fromNode.anchorOn(edge.fromSide)
    val endWorld = toNode.anchorOn(edge.toSide)
    return edgeCurve(
        start = startWorld,
        startSide = edge.fromSide,
        end = endWorld,
        endSide = edge.toSide,
        controlDistance = edgeControlDistance(startWorld, endWorld, EDGE_MIN_CONTROL_UNITS, EDGE_MAX_CONTROL_UNITS)
    )
}

/** Returns this curve with all its points converted from world units to screen pixels. */
private fun CanvasCurve.toScreen(viewport: CanvasViewport, density: Float): CanvasCurve = CanvasCurve(
    start = viewport.worldToScreen(start, density),
    startControl = viewport.worldToScreen(startControl, density),
    endControl = viewport.worldToScreen(endControl, density),
    end = viewport.worldToScreen(end, density)
)

/** Returns the thin dashed line style used for selection boxes and the lasso loop. */
internal fun DrawScope.dashedSelectionLine(): Stroke = Stroke(
    width = SELECTION_LINE_WIDTH.toPx(),
    cap = StrokeCap.Round,
    pathEffect = PathEffect.dashPathEffect(floatArrayOf(SELECTION_DASH_LENGTH.toPx(), SELECTION_DASH_GAP.toPx()))
)

/** Draws a dashed rounded selection box around the given screen rectangle. */
internal fun DrawScope.drawSelectionBox(screenRect: Rect, alpha: Float = 1f) {
    drawRoundRect(
        color = CanvasSelectionColor,
        topLeft = screenRect.topLeft,
        size = screenRect.size,
        cornerRadius = CornerRadius(SELECTION_BOX_CORNER_RADIUS.toPx()),
        alpha = alpha,
        style = dashedSelectionLine()
    )
}

/** Draws the background dot grid, doubling the gap between dots when zoomed out so they never crowd together. */
internal fun DrawScope.drawDotGrid(viewport: CanvasViewport, density: Float, color: Color) {
    var spacing = GRID_SPACING_UNITS * viewport.pixelsPerUnit(density)
    while (spacing < 14f * density) spacing *= 2f
    val dots = mutableListOf<Offset>()
    var x = viewport.panOffset.x.mod(spacing)
    while (x < size.width) {
        var y = viewport.panOffset.y.mod(spacing)
        while (y < size.height) {
            dots.add(Offset(x, y))
            y += spacing
        }
        x += spacing
    }
    drawPoints(dots, PointMode.Points, color, strokeWidth = 2f * density, cap = StrokeCap.Round)
}

/** Draws an arrow as a curved line in the chosen pattern with an open arrow head at its end. */
internal fun DrawScope.drawCanvasEdge(curve: CanvasCurve, color: Color, strokeWidth: Float, arrowSize: Float, linePattern: String? = null) {
    val directionIntoTarget = (curve.end - curve.endControl).takeIf { it.getDistance() > 0.01f } ?: (curve.end - curve.start)
    val directionLength = directionIntoTarget.getDistance()
    if (directionLength < 0.01f) return

    val linePath = Path().apply {
        moveTo(curve.start.x, curve.start.y)
        cubicTo(curve.startControl.x, curve.startControl.y, curve.endControl.x, curve.endControl.y, curve.end.x, curve.end.y)
    }
    drawPath(linePath, color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, pathEffect = canvasEdgePathEffect(linePattern, strokeWidth)))
    drawOpenArrowHead(
        tip = curve.end,
        directionIntoTip = directionIntoTarget / directionLength,
        wingLength = arrowSize,
        color = color,
        strokeWidth = strokeWidth
    )
}
