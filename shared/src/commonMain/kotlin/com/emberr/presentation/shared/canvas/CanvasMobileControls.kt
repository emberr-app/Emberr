package com.emberr.presentation.shared.canvas

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.EmberrBlur
import com.emberr.presentation.shared.components.EmberrMenuIcon
import com.emberr.presentation.shared.components.EmberrMobileMenu
import com.emberr.presentation.shared.components.EmberrMobileMenuCard
import com.emberr.presentation.shared.components.EmberrMobileMenuDivider
import com.emberr.presentation.shared.components.EmberrMobileMenuOption
import com.emberr.presentation.shared.components.NameBottomSheet
import com.emberr.presentation.shared.components.TopBarIconButton
import com.emberr.presentation.shared.components.TopBarIconButtonGroup
import com.emberr.presentation.shared.components.TopBarIconButtonItem
import com.emberr.presentation.shared.components.mobileMenuArea
import com.emberr.presentation.shared.components.mobileMenuTrigger
import com.emberr.presentation.shared.components.opensMobileMenuOnHold
import com.emberr.presentation.shared.components.rememberMobileMenuAnchor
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
import emberr.shared.generated.resources.canvas_tool_move
import emberr.shared.generated.resources.canvas_tool_settings
import emberr.shared.generated.resources.canvas_undo
import emberr.shared.generated.resources.canvas_zoom
import emberr.shared.generated.resources.canvas_zoom_in
import emberr.shared.generated.resources.canvas_zoom_out
import emberr.shared.generated.resources.common_percent_value
import emberr.shared.generated.resources.dot_grid
import emberr.shared.generated.resources.dot_grid_off
import emberr.shared.generated.resources.ellipsis
import emberr.shared.generated.resources.eye_closed
import emberr.shared.generated.resources.eye_open
import emberr.shared.generated.resources.maximize_2
import emberr.shared.generated.resources.minimize_2
import emberr.shared.generated.resources.minus
import emberr.shared.generated.resources.move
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

private val PillToolIconSize = 20.dp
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
    isToolGridOpen: Boolean,
    isToolPanelOpen: Boolean,
    showsToolSettings: Boolean,
    onToolButtonClick: () -> Unit,
    onToolSettingsClick: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier) {
        CanvasMobilePill(hazeState) {
            MobilePillItem(
                label = stringResource(Res.string.canvas_choose_tool),
                isSelected = activeTool != null || isToolGridOpen,
                onClick = onToolButtonClick
            ) { tint ->
                Icon(painterResource(activeTool?.icon ?: Res.drawable.move), contentDescription = null, tint = tint, modifier = Modifier.size(PillToolIconSize))
            }
            AnimatedVisibility(
                visible = showsToolSettings,
                enter = fadeIn() + expandHorizontally(),
                exit = fadeOut() + shrinkHorizontally()
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(MobilePillItemSpacing),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CanvasMobilePillDivider()
                    MobilePillItem(
                        label = stringResource(Res.string.canvas_tool_settings),
                        isSelected = isToolPanelOpen,
                        onClick = onToolSettingsClick
                    ) { tint ->
                        Icon(painterResource(Res.drawable.sliders_horizontal), contentDescription = null, tint = tint, modifier = Modifier.size(PillToolIconSize))
                    }
                }
            }
            CanvasMobilePillDivider()
            PillIconItem(Res.drawable.undo_circle, stringResource(Res.string.canvas_undo), onClick = onUndo)
            PillIconItem(Res.drawable.redo_circle, stringResource(Res.string.canvas_redo), onClick = onRedo)
        }
    }
}

@Composable
fun CanvasMobileToolList(
    hazeState: HazeState,
    activeTool: CanvasTool?,
    onMovePicked: () -> Unit,
    onToolPicked: (CanvasTool) -> Unit,
    modifier: Modifier = Modifier
) {
    EmberrMobileMenuCard(hazeState = hazeState, modifier = modifier) {
        EmberrMobileMenuOption(
            label = stringResource(Res.string.canvas_tool_move),
            isSelected = activeTool == null,
            icon = { EmberrMenuIcon(Res.drawable.move) },
            onClick = onMovePicked,
            selectedBackgroundColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        )
        CanvasTool.entries.forEach { tool ->
            EmberrMobileMenuOption(
                label = tool.label(),
                isSelected = tool == activeTool,
                icon = { EmberrMenuIcon(tool.icon) },
                onClick = { onToolPicked(tool) },
                selectedBackgroundColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

fun CanvasTool?.hasToolSettings(): Boolean =
    this != null && this != CanvasTool.LASSO && this != CanvasTool.IMAGE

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
