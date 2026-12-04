package com.emberr.presentation.shared.canvas

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.data.local.room.entity.CanvasStrokeTool
import com.emberr.domain.canvas.CanvasStrokeStyle
import com.emberr.domain.canvas.CanvasTextStyle
import com.emberr.presentation.shared.components.EmberrBlur
import com.emberr.presentation.shared.components.EmberrMenuIcon
import com.emberr.presentation.shared.components.EmberrMobileMenu
import com.emberr.presentation.shared.components.EmberrMobileMenuDivider
import com.emberr.presentation.shared.components.EmberrMobileMenuOption
import com.emberr.presentation.shared.components.NameBottomSheet
import com.emberr.presentation.shared.components.NoRippleIndicationNodeFactory
import com.emberr.presentation.shared.components.TopBarIconButton
import com.emberr.presentation.shared.components.TopBarIconButtonGroup
import com.emberr.presentation.shared.components.TopBarIconButtonItem
import com.emberr.presentation.shared.components.mobileMenuArea
import com.emberr.presentation.shared.components.mobileMenuDragOption
import com.emberr.presentation.shared.components.mobileMenuTrigger
import com.emberr.presentation.shared.components.opensMobileMenuOnHold
import com.emberr.presentation.shared.components.rememberMobileMenuAnchor
import com.emberr.presentation.shared.components.shrinkToFitOneLine
import dev.chrisbanes.haze.HazeState
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.canvas_choose_tool
import emberr.shared.generated.resources.canvas_exit_full_screen
import emberr.shared.generated.resources.canvas_full_screen
import emberr.shared.generated.resources.canvas_go_to_boxes
import emberr.shared.generated.resources.canvas_hide_controls
import emberr.shared.generated.resources.canvas_hide_dots
import emberr.shared.generated.resources.canvas_more_options
import emberr.shared.generated.resources.canvas_move_to_trash
import emberr.shared.generated.resources.canvas_redo
import emberr.shared.generated.resources.canvas_rename
import emberr.shared.generated.resources.canvas_rename_canvas
import emberr.shared.generated.resources.canvas_show_controls
import emberr.shared.generated.resources.canvas_show_dots
import emberr.shared.generated.resources.canvas_title_placeholder
import emberr.shared.generated.resources.canvas_tool_settings
import emberr.shared.generated.resources.canvas_undo
import emberr.shared.generated.resources.canvas_zoom
import emberr.shared.generated.resources.canvas_zoom_in
import emberr.shared.generated.resources.canvas_zoom_out
import emberr.shared.generated.resources.chevron_down
import emberr.shared.generated.resources.common_percent_value
import emberr.shared.generated.resources.dot_grid
import emberr.shared.generated.resources.dot_grid_off
import emberr.shared.generated.resources.ellipsis
import emberr.shared.generated.resources.eye_closed
import emberr.shared.generated.resources.eye_open
import emberr.shared.generated.resources.maximize_2
import emberr.shared.generated.resources.minimize_2
import emberr.shared.generated.resources.minus
import emberr.shared.generated.resources.pen
import emberr.shared.generated.resources.plus
import emberr.shared.generated.resources.redo_circle
import emberr.shared.generated.resources.scan_line
import emberr.shared.generated.resources.search
import emberr.shared.generated.resources.sliders_horizontal
import emberr.shared.generated.resources.trash
import emberr.shared.generated.resources.undo_circle
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val TOOL_GRID_COLUMNS = 4
private val ToolGridCellSize = 64.dp
private val ToolGridSpacing = 4.dp
private val ToolGridCellShape = RoundedCornerShape(14.dp)
private val PillToolIconSize = 20.dp
private val PillToolChevronSize = 16.dp
private val PillToolButtonWidth = 72.dp
private val PillToolChevronGap = 8.dp
private val ToolColorDotSize = 20.dp
private val ZoomStepButtonSize = 36.dp
private val ZoomPercentWidth = 48.dp

@Composable
fun CanvasMobileTopBar(
    hazeState: HazeState,
    isFullScreen: Boolean,
    onToggleFullScreen: (() -> Unit)?,
    zoomPercent: () -> Int,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onShowBusiestArea: () -> Unit,
    isDotGridVisible: Boolean,
    onToggleDotGrid: () -> Unit,
    onHideControls: () -> Unit,
    showFavoriteOption: Boolean,
    showMoveToTrashOption: Boolean,
    isFavorite: Boolean,
    loadCurrentTitle: suspend () -> String,
    onRename: (String) -> Unit,
    onToggleFavorite: () -> Unit,
    onMoveToTrash: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showOptionsMenu by remember { mutableStateOf(false) }
    var showRenameSheet by remember { mutableStateOf(false) }
    var currentTitle by remember { mutableStateOf("") }
    val optionsMenuAnchor = rememberMobileMenuAnchor()
    val moreOptionsLabel = stringResource(Res.string.canvas_more_options)
    val fullScreenLabel = stringResource(if (isFullScreen) Res.string.canvas_exit_full_screen else Res.string.canvas_full_screen)
    val fullScreenIcon = painterResource(if (isFullScreen) Res.drawable.minimize_2 else Res.drawable.maximize_2)
    val moreOptionsIcon = painterResource(Res.drawable.ellipsis)

    LaunchedEffect(showRenameSheet) {
        if (showRenameSheet) currentTitle = loadCurrentTitle()
    }

    fun closeMenuThen(action: () -> Unit) {
        showOptionsMenu = false
        action()
    }

    val buttons = listOfNotNull(
        onToggleFullScreen?.let { toggle ->
            TopBarIconButtonItem(icon = fullScreenIcon, contentDescription = fullScreenLabel, onClick = toggle, iconSize = 18.dp)
        },
        TopBarIconButtonItem(
            icon = moreOptionsIcon,
            contentDescription = moreOptionsLabel,
            onClick = { showOptionsMenu = true },
            modifier = Modifier.opensMobileMenuOnHold(optionsMenuAnchor) { showOptionsMenu = true }
        )
    )

    Box(modifier.mobileMenuArea(optionsMenuAnchor).mobileMenuTrigger(optionsMenuAnchor)) {
        TopBarIconButtonGroup(
            items = buttons,
            bgColor = Color.Transparent,
            tint = MaterialTheme.colorScheme.primary,
            hazeState = hazeState,
            hazeStyle = EmberrBlur.Regular,
            horizontalPadding = 0.dp
        )

        EmberrMobileMenu(anchor = optionsMenuAnchor, expanded = showOptionsMenu, onDismissRequest = { showOptionsMenu = false }) {
            EmberrMobileMenuOption(
                label = stringResource(Res.string.canvas_zoom),
                icon = { EmberrMenuIcon(Res.drawable.search) },
                trailing = { ZoomStepper(zoomPercent = zoomPercent, onZoomIn = onZoomIn, onZoomOut = onZoomOut) },
                onClick = {}
            )
            EmberrMobileMenuOption(
                label = stringResource(Res.string.canvas_go_to_boxes),
                icon = { EmberrMenuIcon(Res.drawable.scan_line) },
                onClick = { closeMenuThen(onShowBusiestArea) }
            )
            EmberrMobileMenuOption(
                label = stringResource(if (isDotGridVisible) Res.string.canvas_hide_dots else Res.string.canvas_show_dots),
                icon = { EmberrMenuIcon(if (isDotGridVisible) Res.drawable.dot_grid_off else Res.drawable.dot_grid) },
                onClick = { closeMenuThen(onToggleDotGrid) }
            )
            EmberrMobileMenuOption(
                label = stringResource(Res.string.canvas_hide_controls),
                icon = { EmberrMenuIcon(Res.drawable.eye_closed) },
                onClick = { closeMenuThen(onHideControls) }
            )
            EmberrMobileMenuDivider()
            EmberrMobileMenuOption(
                label = stringResource(Res.string.canvas_rename),
                icon = { EmberrMenuIcon(Res.drawable.pen) },
                onClick = { closeMenuThen { showRenameSheet = true } }
            )
            if (showFavoriteOption) {
                EmberrMobileMenuOption(
                    label = favoriteLabelFor(isFavorite),
                    icon = { EmberrMenuIcon(favoriteIconFor(isFavorite)) },
                    onClick = { closeMenuThen(onToggleFavorite) }
                )
            }
            if (showMoveToTrashOption) {
                EmberrMobileMenuDivider()
                EmberrMobileMenuOption(
                    label = stringResource(Res.string.canvas_move_to_trash),
                    icon = { EmberrMenuIcon(Res.drawable.trash, tint = MaterialTheme.colorScheme.error) },
                    labelColor = MaterialTheme.colorScheme.error,
                    onClick = { closeMenuThen(onMoveToTrash) }
                )
            }
        }
    }

    NameBottomSheet(
        expanded = showRenameSheet,
        currentName = currentTitle,
        onDismiss = { showRenameSheet = false },
        onConfirm = onRename,
        title = stringResource(Res.string.canvas_rename_canvas),
        placeholder = stringResource(Res.string.canvas_title_placeholder)
    )
}

@Composable
private fun ZoomStepper(zoomPercent: () -> Int, onZoomIn: () -> Unit, onZoomOut: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        ZoomStepButton(Res.drawable.minus, stringResource(Res.string.canvas_zoom_out), onZoomOut)
        Text(
            text = stringResource(Res.string.common_percent_value, zoomPercent()),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(ZoomPercentWidth)
        )
        ZoomStepButton(Res.drawable.plus, stringResource(Res.string.canvas_zoom_in), onZoomIn)
    }
}

@Composable
private fun ZoomStepButton(icon: DrawableResource, label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(ZoomStepButtonSize)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
    }
}

@Composable
fun CanvasMobileToolPill(
    hazeState: HazeState,
    activeTool: CanvasTool?,
    lastPickedTool: CanvasTool,
    isToolPanelOpen: Boolean,
    penStyle: CanvasStrokeStyle,
    highlighterStyle: CanvasStrokeStyle,
    lineStrokeStyle: CanvasStrokeStyle,
    textStyle: CanvasTextStyle,
    onToolPicked: (CanvasTool) -> Unit,
    onToolSettingsClick: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showToolGrid by remember { mutableStateOf(false) }
    val toolGridAnchor = rememberMobileMenuAnchor()
    val shownTool = activeTool ?: lastPickedTool
    val settingsColor = when (activeTool) {
        CanvasTool.PEN -> inkColorOf(CanvasStrokeTool.PEN, penStyle.colorName)
        CanvasTool.HIGHLIGHTER -> inkColorOf(CanvasStrokeTool.HIGHLIGHTER, highlighterStyle.colorName)
        CanvasTool.LINE -> inkColorOf(CanvasStrokeTool.LINE, lineStrokeStyle.colorName)
        CanvasTool.TEXT -> inkColorOf(CanvasStrokeTool.PEN, textStyle.textColor)
        else -> null
    }
    val hasToolSettings = settingsColor != null || activeTool == CanvasTool.ERASER || activeTool == CanvasTool.SHAPES

    Box(modifier.mobileMenuArea(toolGridAnchor).mobileMenuTrigger(toolGridAnchor)) {
        CanvasMobilePill(hazeState) {
            Box(Modifier.opensMobileMenuOnHold(toolGridAnchor) { showToolGrid = true }) {
                MobilePillItem(
                    label = stringResource(Res.string.canvas_choose_tool),
                    isSelected = activeTool != null,
                    onClick = { showToolGrid = true },
                    width = PillToolButtonWidth
                ) { tint ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(PillToolChevronGap)) {
                        Icon(painterResource(shownTool.icon), contentDescription = null, tint = tint, modifier = Modifier.size(PillToolIconSize))
                        Icon(painterResource(Res.drawable.chevron_down), contentDescription = null, tint = tint, modifier = Modifier.size(PillToolChevronSize))
                    }
                }
            }
            if (hasToolSettings) {
                CanvasMobilePillDivider()
                MobilePillItem(
                    label = stringResource(Res.string.canvas_tool_settings),
                    isSelected = isToolPanelOpen,
                    onClick = onToolSettingsClick
                ) { tint ->
                    if (settingsColor != null) {
                        ToolColorDot(settingsColor)
                    } else {
                        Icon(painterResource(Res.drawable.sliders_horizontal), contentDescription = null, tint = tint, modifier = Modifier.size(PillToolIconSize))
                    }
                }
            }
            CanvasMobilePillDivider()
            PillIconItem(Res.drawable.undo_circle, stringResource(Res.string.canvas_undo), onClick = onUndo)
            PillIconItem(Res.drawable.redo_circle, stringResource(Res.string.canvas_redo), onClick = onRedo)
        }

        EmberrMobileMenu(anchor = toolGridAnchor, expanded = showToolGrid, onDismissRequest = { showToolGrid = false }) {
            ToolGrid(
                activeTool = activeTool,
                onToolPicked = { tool ->
                    showToolGrid = false
                    onToolPicked(tool)
                }
            )
        }
    }
}

@Composable
private fun inkColorOf(tool: CanvasStrokeTool, colorName: String?): Color {
    val choices = strokeColorChoicesFor(tool)
    return (choices.firstOrNull { it.colorName == colorName } ?: choices.first()).color
}

@Composable
private fun ToolColorDot(color: Color) {
    Box(
        Modifier
            .size(ToolColorDotSize)
            .clip(CircleShape)
            .background(color)
            .border(width = 0.5.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), shape = CircleShape)
    )
}

@Composable
private fun ToolGrid(activeTool: CanvasTool?, onToolPicked: (CanvasTool) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(ToolGridSpacing)) {
        CanvasTool.entries.chunked(TOOL_GRID_COLUMNS).forEach { rowOfTools ->
            Row(horizontalArrangement = Arrangement.spacedBy(ToolGridSpacing)) {
                rowOfTools.forEach { tool ->
                    ToolGridCell(tool = tool, isSelected = tool == activeTool, onClick = { onToolPicked(tool) })
                }
            }
        }
    }
}

@Composable
private fun ToolGridCell(tool: CanvasTool, isSelected: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .size(ToolGridCellSize)
            .clip(ToolGridCellShape)
            .background(if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent)
            .mobileMenuDragOption(onSelect = onClick)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = NoRippleIndicationNodeFactory,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
    ) {
        Icon(painterResource(tool.icon), contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(tool.iconSize))
        Text(
            text = tool.label(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            autoSize = shrinkToFitOneLine(MaterialTheme.typography.labelSmall),
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}

@Composable
private fun PillIconItem(icon: DrawableResource, label: String, iconSize: Dp = 22.dp, onClick: () -> Unit) {
    MobilePillItem(label = label, isSelected = false, onClick = onClick) { tint ->
        Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
    }
}

@Composable
private fun CanvasMobilePillDivider() {
    Box(
        Modifier
            .padding(horizontal = 4.dp)
            .width(1.dp)
            .height(20.dp)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
    )
}

@Composable
fun CanvasShowControlsButton(hazeState: HazeState, onClick: () -> Unit) {
    val showControlsLabel = stringResource(Res.string.canvas_show_controls)
    TopBarIconButton(
        icon = painterResource(Res.drawable.eye_open),
        contentDescription = showControlsLabel,
        bgColor = Color.Transparent,
        tint = MaterialTheme.colorScheme.primary,
        hazeState = hazeState,
        hazeStyle = EmberrBlur.Regular,
        tooltip = showControlsLabel,
        onClick = onClick
    )
}
