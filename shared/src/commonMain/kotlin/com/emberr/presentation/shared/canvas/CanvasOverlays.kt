// The menus, pills and panels drawn over a canvas: tools, colors and selection actions.
package com.emberr.presentation.shared.canvas

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.emberr.presentation.shared.components.menus.EmberrDesktopNameMenuContent
import com.emberr.data.local.room.entity.CanvasNodeShape
import com.emberr.data.local.room.entity.CanvasStrokeTool
import com.emberr.domain.canvas.CanvasLineStyle
import com.emberr.domain.canvas.LINE_PATTERN_DASHED
import com.emberr.domain.canvas.LINE_PATTERN_DASH_DOT
import com.emberr.domain.canvas.LINE_PATTERN_DOTTED
import com.emberr.domain.canvas.CanvasStrokeStyle
import com.emberr.domain.canvas.CanvasTextStyle
import com.emberr.domain.canvas.CanvasStrokePoint
import com.emberr.domain.util.format.decimalText
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.colorpicker.savedCustomColorOrNull
import com.emberr.presentation.shared.components.visuals.EmberrBlur
import com.emberr.presentation.shared.components.colorpicker.EmberrColorPickerPopup
import com.emberr.presentation.shared.components.colorpicker.ColorSwatchGap
import com.emberr.presentation.shared.components.colorpicker.EmberrColorSwatch
import com.emberr.presentation.shared.components.buttons.NoRippleIndicationNodeFactory
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuFieldPadding
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.menus.EmberrMenuIcon
import com.emberr.presentation.shared.components.visuals.EmberrShadowElevation
import com.emberr.presentation.shared.components.controls.EmberrSlider
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.input.IconTooltipPosition
import com.emberr.presentation.shared.components.menus.SquareFrameMenuIconSize
import com.emberr.presentation.shared.components.menus.EmberrDesktopNameMenuWidth
import com.emberr.presentation.shared.components.buttons.TopBarIconButton
import com.emberr.presentation.shared.components.buttons.TopBarIconButtonGroup
import com.emberr.presentation.shared.components.buttons.TopBarIconButtonItem
import com.emberr.presentation.shared.components.visuals.customEmberrShadow
import com.emberr.presentation.shared.components.visuals.emberrBlur
import com.emberr.presentation.shared.components.visuals.emberrBorder
import com.emberr.presentation.shared.components.colorpicker.hexOfColor
import com.emberr.presentation.shared.components.colorpicker.label
import com.emberr.domain.move.NoteDestination
import com.emberr.domain.move.NoteDestinationChoices
import com.emberr.presentation.shared.move.CopyToOtherSpaceDialog
import com.emberr.presentation.shared.move.NoteMoveDesktopSubmenu
import com.emberr.presentation.shared.move.NoteMoveOptions
import com.emberr.ui.theme.HighlightColor
import com.emberr.ui.theme.LocalAppIsDark
import dev.chrisbanes.haze.HazeState
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.arrow_left
import emberr.shared.generated.resources.canvas_adding_image
import emberr.shared.generated.resources.canvas_align
import emberr.shared.generated.resources.canvas_align_center
import emberr.shared.generated.resources.canvas_align_left
import emberr.shared.generated.resources.canvas_align_right
import emberr.shared.generated.resources.canvas_background
import emberr.shared.generated.resources.canvas_arrow_color
import emberr.shared.generated.resources.canvas_box_color
import emberr.shared.generated.resources.canvas_clear
import emberr.shared.generated.resources.canvas_color
import emberr.shared.generated.resources.components_custom_color
import emberr.shared.generated.resources.canvas_duplicate
import emberr.shared.generated.resources.copy
import emberr.shared.generated.resources.canvas_default_ink
import emberr.shared.generated.resources.canvas_delete_arrow
import emberr.shared.generated.resources.canvas_delete_box
import emberr.shared.generated.resources.canvas_delete_line
import emberr.shared.generated.resources.canvas_exit_full_screen
import emberr.shared.generated.resources.canvas_follow_pressure
import emberr.shared.generated.resources.canvas_font
import emberr.shared.generated.resources.canvas_font_default
import emberr.shared.generated.resources.canvas_full_screen
import emberr.shared.generated.resources.canvas_go_to_boxes
import emberr.shared.generated.resources.canvas_hide_dots
import emberr.shared.generated.resources.canvas_line
import emberr.shared.generated.resources.canvas_line_arrow
import emberr.shared.generated.resources.canvas_line_dashed_arrow
import emberr.shared.generated.resources.canvas_line_dash_dot_line
import emberr.shared.generated.resources.canvas_line_dashed_line
import emberr.shared.generated.resources.canvas_line_dotted_arrow
import emberr.shared.generated.resources.canvas_line_dotted_line
import emberr.shared.generated.resources.canvas_line_solid_line
import emberr.shared.generated.resources.canvas_line_style
import emberr.shared.generated.resources.canvas_more_options
import emberr.shared.generated.resources.canvas_more_tools
import emberr.shared.generated.resources.canvas_move_to_trash
import emberr.shared.generated.resources.canvas_no_background
import emberr.shared.generated.resources.canvas_opacity
import emberr.shared.generated.resources.canvas_open_as_sticky_note
import emberr.shared.generated.resources.canvas_options
import emberr.shared.generated.resources.canvas_paste_image
import emberr.shared.generated.resources.canvas_pressure
import emberr.shared.generated.resources.canvas_redo
import emberr.shared.generated.resources.canvas_rename
import emberr.shared.generated.resources.canvas_rename_canvas
import emberr.shared.generated.resources.canvas_same_thickness
import emberr.shared.generated.resources.canvas_shape_circle
import emberr.shared.generated.resources.canvas_shape_database
import emberr.shared.generated.resources.canvas_shape_diamond
import emberr.shared.generated.resources.canvas_shape_double_circle
import emberr.shared.generated.resources.canvas_shape_double_rectangle
import emberr.shared.generated.resources.canvas_shape_double_square
import emberr.shared.generated.resources.canvas_shape_double_triangle
import emberr.shared.generated.resources.canvas_shape_hexagon
import emberr.shared.generated.resources.canvas_shape_oval
import emberr.shared.generated.resources.canvas_shape_parallelogram
import emberr.shared.generated.resources.canvas_shape_pentagon
import emberr.shared.generated.resources.canvas_shape_pill
import emberr.shared.generated.resources.canvas_shape_rectangle
import emberr.shared.generated.resources.canvas_shape_square
import emberr.shared.generated.resources.canvas_shape_trapezoid
import emberr.shared.generated.resources.canvas_shape_triangle
import emberr.shared.generated.resources.canvas_shapes
import emberr.shared.generated.resources.canvas_show_dots
import emberr.shared.generated.resources.canvas_size
import emberr.shared.generated.resources.canvas_size_large
import emberr.shared.generated.resources.canvas_size_medium
import emberr.shared.generated.resources.canvas_size_small
import emberr.shared.generated.resources.canvas_stroke
import emberr.shared.generated.resources.canvas_stroke_width
import emberr.shared.generated.resources.canvas_title_placeholder
import emberr.shared.generated.resources.canvas_tool_eraser
import emberr.shared.generated.resources.canvas_tool_highlighter
import emberr.shared.generated.resources.canvas_tool_image
import emberr.shared.generated.resources.canvas_tool_lasso
import emberr.shared.generated.resources.canvas_tool_line
import emberr.shared.generated.resources.canvas_tool_move
import emberr.shared.generated.resources.canvas_tool_pen
import emberr.shared.generated.resources.canvas_tool_shapes
import emberr.shared.generated.resources.canvas_tool_text
import emberr.shared.generated.resources.canvas_undo
import emberr.shared.generated.resources.canvas_untitled_canvas
import emberr.shared.generated.resources.note_unfavorite
import emberr.shared.generated.resources.note_favorite
import emberr.shared.generated.resources.canvas_weight
import emberr.shared.generated.resources.canvas_weight_bold
import emberr.shared.generated.resources.canvas_weight_medium
import emberr.shared.generated.resources.canvas_weight_regular
import emberr.shared.generated.resources.canvas_width_medium
import emberr.shared.generated.resources.canvas_width_thick
import emberr.shared.generated.resources.canvas_width_thin
import emberr.shared.generated.resources.canvas_zoom_in
import emberr.shared.generated.resources.canvas_zoom_out
import emberr.shared.generated.resources.chevron_left
import emberr.shared.generated.resources.common_back
import emberr.shared.generated.resources.common_color_blue
import emberr.shared.generated.resources.common_color_green
import emberr.shared.generated.resources.common_color_orange
import emberr.shared.generated.resources.common_color_red
import emberr.shared.generated.resources.dot_grid
import emberr.shared.generated.resources.dot_grid_off
import emberr.shared.generated.resources.ellipsis
import emberr.shared.generated.resources.fuzzybubbles_bold
import emberr.shared.generated.resources.fuzzybubbles_regular
import emberr.shared.generated.resources.eraser
import emberr.shared.generated.resources.image
import emberr.shared.generated.resources.lasso
import emberr.shared.generated.resources.line_tool
import emberr.shared.generated.resources.maximize_2
import emberr.shared.generated.resources.minimize_2
import emberr.shared.generated.resources.minus
import emberr.shared.generated.resources.move
import emberr.shared.generated.resources.palette
import emberr.shared.generated.resources.pen
import emberr.shared.generated.resources.plus
import emberr.shared.generated.resources.redo_circle
import emberr.shared.generated.resources.scan_line
import emberr.shared.generated.resources.shapes
import emberr.shared.generated.resources.square_arrow_out_up_right
import emberr.shared.generated.resources.star
import emberr.shared.generated.resources.star_outline
import emberr.shared.generated.resources.text_highlight
import emberr.shared.generated.resources.text_input_focus
import emberr.shared.generated.resources.textalign_center2
import emberr.shared.generated.resources.textalign_left2
import emberr.shared.generated.resources.textalign_right2
import emberr.shared.generated.resources.trash
import emberr.shared.generated.resources.undo_circle
import emberr.shared.generated.resources.x
import emberr.shared.generated.resources.yuyushort_regular
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.Font
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

val CanvasSelectionColor = Color(0xFF4F5B8A)

private val SelectionPillShape = RoundedCornerShape(50)
private val SelectionPillGap = 8.dp
private val SelectionPillPadding = 4.dp
private val MenuBelowPillOffset = DpOffset(x = 0.dp, y = SelectionPillPadding + SelectionPillGap)
private const val PALETTE_SWATCHES_PER_ROW = 6
private val SelectionBarShape = RoundedCornerShape(12.dp)
private val TitlePillShape = RoundedCornerShape(50)
private const val SHAPE_PICKER_COLUMNS = 4
private val ShapeOptionSize = 40.dp
private val ShapeOptionGap = 4.dp
private val ShapeOptionShape = RoundedCornerShape(10.dp)
private val ShapeIconSize = 22.dp
private const val MAX_SHAPE_ICON_RATIO = 1.6f
private const val TOOL_PANEL_SELECTED_TINT_ALPHA = 0.15f
private val ToolPanelShape = RoundedCornerShape(16.dp)
private val ToolPanelWidth = if (isDesktopPlatform) 256.dp else 320.dp
private val ToolPanelPadding = if (isDesktopPlatform) 16.dp else 24.dp
private val ShapeOptionWidth = if (isDesktopPlatform) {
    (ToolPanelWidth - ToolPanelPadding * 2 - ShapeOptionGap * (SHAPE_PICKER_COLUMNS - 1)) / SHAPE_PICKER_COLUMNS
} else {
    ShapeOptionSize
}
private val ToolPanelExtraSectionSpacing = if (isDesktopPlatform) 0.dp else 4.dp
private const val LINE_STYLE_COLUMNS = 3
private val ToolPanelOptionWidth = if (isDesktopPlatform) 44.dp else 52.dp
private val ToolPanelOptionHeight = if (isDesktopPlatform) 36.dp else 40.dp
private val ToolPanelFontOptionWidth = if (isDesktopPlatform) 32.dp else 40.dp
private val ToolPanelOptionShape = RoundedCornerShape(10.dp)
private val WidthOptionLabels = listOf(Res.string.canvas_width_thin, Res.string.canvas_width_medium, Res.string.canvas_width_thick)
private val WidthPreviewThicknesses = listOf(1.5.dp, 3.dp, 5.dp)
private val HighlighterColorsAfterYellow = listOf(HighlightColor.GREEN, HighlightColor.BLUE, HighlightColor.PINK, HighlightColor.ORANGE)
val ERASER_RADIUS_OPTIONS = listOf(6f, 10f, 18f)
private val EraserSizeLabels = listOf(Res.string.canvas_size_small, Res.string.canvas_size_medium, Res.string.canvas_size_large)
private val EraserPreviewRadii = listOf(3.dp, 5.dp, 8.dp)
private const val PRESSURE_PREVIEW_POINTS = 24
private val TextWeightOptions = listOf(
    FontWeight.Normal.weight to Res.string.canvas_weight_regular,
    FontWeight.Medium.weight to Res.string.canvas_weight_medium,
    FontWeight.Bold.weight to Res.string.canvas_weight_bold
)
private val TextSizeOptions = listOf(16f to Res.string.canvas_size_small, 24f to Res.string.canvas_size_medium, 32f to Res.string.canvas_size_large)
private val TextSizePreviewSizes = listOf(11.sp, 14.sp, 17.sp)
internal val MobilePillHeight = 44.dp
internal val MobilePillItemSpacing = 8.dp
private val MobilePillItemWidth = 44.dp
private val MobilePillSelectedBackgroundHeight = 36.dp
private val MobilePillSelectedBackgroundExtraWidth = 8.dp
private const val MOBILE_PILL_PRESS_FADE_MILLIS = 200
private val MobilePillHighlightGap = (MobilePillHeight - MobilePillSelectedBackgroundHeight) / 2
private val MobilePillHorizontalPadding = MobilePillHighlightGap + MobilePillSelectedBackgroundExtraWidth / 2

/** Returns the box background color for a saved color name or custom "#RRGGBB" code, or the theme surface color when none matches. */
@Composable
fun canvasNodeBackgroundFor(colorName: String?): Color {
    val isDarkTheme = LocalAppIsDark.current
    return HighlightColor.entries.firstOrNull { it.storageName == colorName }?.backgroundFor(isDarkTheme)
        ?: savedCustomColorOrNull(colorName)
        ?: MaterialTheme.colorScheme.surface
}

/** Builds the open canvas's Move to options from where it can go. */
internal fun canvasMoveOptions(viewModel: CanvasViewModel, destinationChoices: NoteDestinationChoices): NoteMoveOptions =
    NoteMoveOptions(
        choices = destinationChoices,
        onMoveTo = { destination -> viewModel.moveCanvas(destination) },
        onCopyToSpace = { destination -> viewModel.copyCanvasToSpace(destination) },
        loadMovePlaces = { viewModel.movePlaces() }
    )

/** Shows the desktop three-dot canvas button that opens the options menu, the rename popup and the prompt for copying into another space. */
@Composable
fun CanvasOptionsButton(
    hazeState: HazeState,
    showStickyNoteOption: Boolean,
    showFavoriteOption: Boolean,
    showDuplicateOption: Boolean,
    showMoveToTrashOption: Boolean,
    isFavorite: Boolean,
    loadCurrentTitle: suspend () -> String,
    onTitleSave: (String) -> Unit,
    onRename: (String) -> Unit,
    onToggleFavorite: () -> Unit,
    onDuplicate: () -> Unit,
    moveOptions: NoteMoveOptions?,
    onOpenAsStickyNote: () -> Unit,
    onMoveToTrash: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showOptionsMenu by remember { mutableStateOf(false) }
    var showRenameUi by remember { mutableStateOf(false) }
    var placeToCopyTo by remember { mutableStateOf<NoteDestination?>(null) }

    Box(modifier = modifier) {
        TopBarIconButton(
            icon = painterResource(Res.drawable.ellipsis),
            contentDescription = stringResource(Res.string.canvas_options),
            bgColor = Color.Transparent,
            tint = MaterialTheme.colorScheme.primary,
            hazeState = hazeState,
            hazeStyle = EmberrBlur.Regular,
            tooltip = stringResource(Res.string.canvas_more_options),
            tooltipPosition = IconTooltipPosition.Start,
            onClick = { showOptionsMenu = true }
        )
        CanvasDesktopOptionsMenus(
            showOptionsMenu = showOptionsMenu,
            showRenamePopup = showRenameUi,
            showStickyNoteOption = showStickyNoteOption,
            showFavoriteOption = showFavoriteOption,
            showDuplicateOption = showDuplicateOption,
            showMoveToTrashOption = showMoveToTrashOption,
            isFavorite = isFavorite,
            loadCurrentTitle = loadCurrentTitle,
            onOpenRename = {
                showOptionsMenu = false
                showRenameUi = true
            },
            onDismissOptions = { showOptionsMenu = false },
            onDismissRename = { showRenameUi = false },
            onTitleSave = onTitleSave,
            onRename = onRename,
            onToggleFavorite = onToggleFavorite,
            onDuplicate = onDuplicate,
            moveOptions = moveOptions,
            onPickMovePlaceInOtherSpace = { destination -> placeToCopyTo = destination },
            onOpenAsStickyNote = onOpenAsStickyNote,
            onMoveToTrash = onMoveToTrash
        )
        if (moveOptions != null) {
            CopyToOtherSpaceDialog(place = placeToCopyTo, onDismiss = { placeToCopyTo = null }, onCopy = moveOptions.onCopyToSpace)
        }
    }
}

/** Shows the desktop canvas options menu (rename, favorite, duplicate, move, sticky note, trash) and the rename popup menu. */
@Composable
private fun CanvasDesktopOptionsMenus(
    showOptionsMenu: Boolean,
    showRenamePopup: Boolean,
    showStickyNoteOption: Boolean,
    showFavoriteOption: Boolean,
    showDuplicateOption: Boolean,
    showMoveToTrashOption: Boolean,
    isFavorite: Boolean,
    loadCurrentTitle: suspend () -> String,
    onOpenRename: () -> Unit,
    onDismissOptions: () -> Unit,
    onDismissRename: () -> Unit,
    onTitleSave: (String) -> Unit,
    onRename: (String) -> Unit,
    onToggleFavorite: () -> Unit,
    onDuplicate: () -> Unit,
    moveOptions: NoteMoveOptions?,
    onPickMovePlaceInOtherSpace: (NoteDestination) -> Unit,
    onOpenAsStickyNote: () -> Unit,
    onMoveToTrash: () -> Unit
) {
    EmberrDesktopMenu(expanded = showOptionsMenu, onDismissRequest = onDismissOptions) {
        Column(Modifier.width(240.dp)) {
            EmberrDesktopMenuOption(
                label = stringResource(Res.string.canvas_rename),
                icon = { EmberrMenuIcon(Res.drawable.pen) },
                onClick = onOpenRename
            )
            if (showFavoriteOption) {
                EmberrDesktopMenuOption(
                    label = favoriteLabelFor(isFavorite),
                    icon = { EmberrMenuIcon(favoriteIconFor(isFavorite)) },
                    onClick = {
                        onDismissOptions()
                        onToggleFavorite()
                    }
                )
            }
            if (showDuplicateOption) {
                EmberrDesktopMenuOption(
                    label = stringResource(Res.string.canvas_duplicate),
                    icon = { EmberrMenuIcon(Res.drawable.copy) },
                    onClick = {
                        onDismissOptions()
                        onDuplicate()
                    }
                )
            }
            if (moveOptions != null) NoteMoveDesktopSubmenu(moveOptions, onCloseMenu = onDismissOptions, onPickInOtherSpace = onPickMovePlaceInOtherSpace)
            if (showStickyNoteOption) {
                EmberrDesktopMenuOption(
                    label = stringResource(Res.string.canvas_open_as_sticky_note),
                    icon = { EmberrMenuIcon(Res.drawable.square_arrow_out_up_right, iconSize = SquareFrameMenuIconSize) },
                    onClick = {
                        onDismissOptions()
                        onOpenAsStickyNote()
                    }
                )
            }
            if (showMoveToTrashOption) {
                EmberrDesktopMenuOption(
                    label = stringResource(Res.string.canvas_move_to_trash),
                    icon = { EmberrMenuIcon(Res.drawable.trash, tint = MaterialTheme.colorScheme.error) },
                    labelColor = MaterialTheme.colorScheme.error,
                    onClick = {
                        onDismissOptions()
                        onMoveToTrash()
                    }
                )
            }
        }
    }
    EmberrDesktopMenu(
        expanded = showRenamePopup,
        onDismissRequest = onDismissRename,
        modifier = Modifier.width(EmberrDesktopNameMenuWidth)
    ) {
        CanvasRenamePopup(
            loadCurrentTitle = loadCurrentTitle,
            onTitleSave = onTitleSave,
            onRename = onRename,
            onDone = onDismissRename
        )
    }
}

/** Returns a filled star icon when the canvas is a favorite, or an outlined star when it is not. */
@Composable
internal fun favoriteIconFor(isFavorite: Boolean): Painter =
    painterResource(if (isFavorite) Res.drawable.star else Res.drawable.star_outline)

/** Returns the translated "Unfavorite" or "Favorite" menu label depending on the current favorite state. */
@Composable
internal fun favoriteLabelFor(isFavorite: Boolean): String =
    stringResource(if (isFavorite) Res.string.note_unfavorite else Res.string.note_favorite)

/** Shows the canvas title in a blurred rounded pill, falling back to "Untitled canvas" when the title is blank. */
@Composable
fun CanvasTitlePill(title: String, hazeState: HazeState, modifier: Modifier = Modifier) {
    Surface(
        shape = TitlePillShape,
        color = Color.Transparent,
        modifier = modifier
            .height(44.dp)
            .emberrBorder(TitlePillShape)
            .customEmberrShadow(TitlePillShape)
            .clip(TitlePillShape)
            .emberrBlur(hazeState, EmberrBlur.Regular)
    ) {
        Box(modifier = Modifier.padding(horizontal = 16.dp), contentAlignment = Alignment.CenterStart) {
            Text(
                text = title.ifBlank { stringResource(Res.string.canvas_untitled_canvas) },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Shows a blurred back-arrow button that leaves the canvas when clicked. */
@Composable
fun CanvasBackButton(hazeState: HazeState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier) {
        TopBarIconButton(
            icon = painterResource(Res.drawable.chevron_left),
            contentDescription = stringResource(Res.string.common_back),
            bgColor = Color.Transparent,
            tint = MaterialTheme.colorScheme.primary,
            hazeState = hazeState,
            hazeStyle = EmberrBlur.Regular,
            tooltip = stringResource(Res.string.common_back),
            onClick = onClick
        )
    }
}

/** Lays out every box shape as clickable options in rows, highlighting the selected shape. */
@Composable
private fun CanvasShapeGrid(tint: Color, selectedShape: CanvasNodeShape?, onShapeSelected: (CanvasNodeShape) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(ShapeOptionGap)) {
        CanvasNodeShape.entries.chunked(SHAPE_PICKER_COLUMNS).forEach { rowOfShapes ->
            ToolPanelSpreadRow(spacing = ShapeOptionGap) {
                rowOfShapes.forEach { shape ->
                    CanvasShapeOption(shape = shape, tint = tint, isSelected = shape == selectedShape, onClick = { onShapeSelected(shape) })
                }
            }
        }
    }
}

/** Shows one clickable shape choice with a tooltip, tinted in the background when it is selected. */
@Composable
private fun CanvasShapeOption(shape: CanvasNodeShape, tint: Color, isSelected: Boolean, onClick: () -> Unit) {
    val label = shape.label()
    IconTooltip(text = label) {
        Box(
            modifier = Modifier
                .size(width = ShapeOptionWidth, height = ShapeOptionSize)
                .clip(ShapeOptionShape)
                .background(if (isSelected) tint.copy(alpha = TOOL_PANEL_SELECTED_TINT_ALPHA) else Color.Transparent)
                .focusProperties { canFocus = false }
                .clickable(onClick = onClick)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center
        ) {
            ShapeIcon(shape = shape, tint = tint)
        }
    }
}

/** Draws a small outline of a shape, sized to keep the shape's width-to-height ratio. */
@Composable
private fun ShapeIcon(shape: CanvasNodeShape, tint: Color) {
    val shapeRatio = shape.defaultWorldSize.width / shape.defaultWorldSize.height
    val iconWidth = if (shapeRatio >= 1f) ShapeIconSize else ShapeIconSize * shapeRatio
    val iconHeight = if (shapeRatio >= 1f) ShapeIconSize / shapeRatio.coerceAtMost(MAX_SHAPE_ICON_RATIO) else ShapeIconSize
    Canvas(Modifier.size(iconWidth, iconHeight)) {
        val lineStyle = Stroke(width = 1.5.dp.toPx())
        val cornerRadius = 3.dp.toPx()
        drawPath(shape.outlinePath(size, cornerRadius), tint, style = lineStyle)
        shape.detailLinePath(size, doubleLineGap = 3.dp.toPx(), cornerRadius = cornerRadius)?.let { detailLine ->
            drawPath(detailLine, tint, style = lineStyle)
        }
    }
}

/** Shows the Shapes tool card with a grid of shapes to pick from. */
@Composable
fun CanvasShapePanel(hazeState: HazeState, selectedShape: CanvasNodeShape?, onShapeSelected: (CanvasNodeShape) -> Unit, modifier: Modifier = Modifier) {
    CanvasToolPanelSurface(hazeState = hazeState, modifier = modifier) {
        ToolPanelSection(stringResource(Res.string.canvas_shapes)) {
            CanvasShapeGrid(tint = MaterialTheme.colorScheme.primary, selectedShape = selectedShape, onShapeSelected = onShapeSelected)
        }
    }
}

/** Returns the translated name of this shape, such as "Circle" or "Hexagon". */
@Composable
private fun CanvasNodeShape.label(): String = stringResource(
    when (this) {
        CanvasNodeShape.RECTANGLE -> Res.string.canvas_shape_rectangle
        CanvasNodeShape.SQUARE -> Res.string.canvas_shape_square
        CanvasNodeShape.CIRCLE -> Res.string.canvas_shape_circle
        CanvasNodeShape.OVAL -> Res.string.canvas_shape_oval
        CanvasNodeShape.TRIANGLE -> Res.string.canvas_shape_triangle
        CanvasNodeShape.DIAMOND -> Res.string.canvas_shape_diamond
        CanvasNodeShape.PENTAGON -> Res.string.canvas_shape_pentagon
        CanvasNodeShape.HEXAGON -> Res.string.canvas_shape_hexagon
        CanvasNodeShape.PARALLELOGRAM -> Res.string.canvas_shape_parallelogram
        CanvasNodeShape.TRAPEZOID -> Res.string.canvas_shape_trapezoid
        CanvasNodeShape.PILL -> Res.string.canvas_shape_pill
        CanvasNodeShape.DATABASE -> Res.string.canvas_shape_database
        CanvasNodeShape.DOUBLE_RECTANGLE -> Res.string.canvas_shape_double_rectangle
        CanvasNodeShape.DOUBLE_SQUARE -> Res.string.canvas_shape_double_square
        CanvasNodeShape.DOUBLE_CIRCLE -> Res.string.canvas_shape_double_circle
        CanvasNodeShape.DOUBLE_TRIANGLE -> Res.string.canvas_shape_double_triangle
    }
)

/** Slides up a phone bottom bar showing how many items are selected, a clear button and the selection actions. */
@Composable
fun CanvasSelectionActionBar(
    isVisible: Boolean,
    selectedCount: Int,
    options: List<CanvasMenuOption>,
    onClose: () -> Unit,
    hazeState: HazeState,
    modifier: Modifier = Modifier
) {
    val tint = MaterialTheme.colorScheme.primary

    AnimatedVisibility(
        visible = isVisible,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        modifier = modifier.padding(horizontal = 24.dp)
    ) {
        Surface(
            shape = SelectionBarShape,
            color = Color.Transparent,
            modifier = Modifier
                .padding(bottom = 32.dp)
                .emberrBorder(SelectionBarShape)
                .customEmberrShadow(SelectionBarShape)
                .clip(SelectionBarShape)
                .emberrBlur(hazeState, EmberrBlur.Regular)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                SelectionBarIcon(painterResource(Res.drawable.x), stringResource(Res.string.canvas_clear), tint, onClose)
                Text(
                    text = "$selectedCount",
                    style = MaterialTheme.typography.bodyLarge,
                    color = tint
                )
                Box(Modifier.width(1.dp).height(18.dp).background(tint.copy(alpha = 0.2f)))
                options.forEach { option ->
                    SelectionBarIcon(painterResource(option.icon), stringResource(option.label), tint, option.onClick)
                }
            }
        }
    }
}

/** Shows one clickable icon with a tooltip inside the phone selection action bar. */
@Composable
private fun SelectionBarIcon(icon: Painter, contentDescription: String, tint: Color, onClick: () -> Unit) {
    IconTooltip(text = contentDescription, position = IconTooltipPosition.Above) {
        Icon(
            painter = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier
                .size(18.dp)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
        )
    }
}

/** Shows the desktop vertical group of zoom in, go to boxes and zoom out buttons. */
@Composable
fun CanvasZoomButtons(
    hazeState: HazeState,
    onZoomIn: () -> Unit,
    onShowBusiestArea: () -> Unit,
    onZoomOut: () -> Unit
) {
    val zoomInLabel = stringResource(Res.string.canvas_zoom_in)
    val goToBoxesLabel = stringResource(Res.string.canvas_go_to_boxes)
    val zoomOutLabel = stringResource(Res.string.canvas_zoom_out)
    TopBarIconButtonGroup(
        items = listOf(
            TopBarIconButtonItem(painterResource(Res.drawable.plus), zoomInLabel, onZoomIn, tooltip = zoomInLabel),
            TopBarIconButtonItem(painterResource(Res.drawable.scan_line), goToBoxesLabel, onShowBusiestArea, tooltip = goToBoxesLabel),
            TopBarIconButtonItem(painterResource(Res.drawable.minus), zoomOutLabel, onZoomOut, tooltip = zoomOutLabel)
        ),
        bgColor = Color.Transparent,
        tint = MaterialTheme.colorScheme.primary,
        hazeState = hazeState,
        hazeStyle = EmberrBlur.Regular,
        isVertical = true,
        tooltipPosition = IconTooltipPosition.Start
    )
}

/** Shows the desktop vertical group of undo and redo buttons. */
@Composable
fun CanvasUndoRedoButtons(hazeState: HazeState, onUndo: () -> Unit, onRedo: () -> Unit) {
    val undoLabel = stringResource(Res.string.canvas_undo)
    val redoLabel = stringResource(Res.string.canvas_redo)
    TopBarIconButtonGroup(
        items = listOf(
            TopBarIconButtonItem(painterResource(Res.drawable.undo_circle), undoLabel, onUndo, tooltip = undoLabel),
            TopBarIconButtonItem(painterResource(Res.drawable.redo_circle), redoLabel, onRedo, tooltip = redoLabel)
        ),
        bgColor = Color.Transparent,
        tint = MaterialTheme.colorScheme.primary,
        hazeState = hazeState,
        hazeStyle = EmberrBlur.Regular,
        isVertical = true,
        tooltipPosition = IconTooltipPosition.Start
    )
}

enum class CanvasTool { PEN, HIGHLIGHTER, ERASER, LASSO, TEXT, SHAPES, LINE, IMAGE }

internal val CanvasTool.icon: DrawableResource
    get() = when (this) {
        CanvasTool.PEN -> Res.drawable.pen
        CanvasTool.HIGHLIGHTER -> Res.drawable.text_highlight
        CanvasTool.ERASER -> Res.drawable.eraser
        CanvasTool.LASSO -> Res.drawable.lasso
        CanvasTool.TEXT -> Res.drawable.text_input_focus
        CanvasTool.SHAPES -> Res.drawable.shapes
        CanvasTool.LINE -> Res.drawable.arrow_left
        CanvasTool.IMAGE -> Res.drawable.image
    }

internal val CanvasTool.iconSize: Dp
    get() = when (this) {
        CanvasTool.PEN -> 20.dp
        CanvasTool.HIGHLIGHTER -> 22.dp
        CanvasTool.ERASER -> 22.dp
        CanvasTool.LASSO -> 22.dp
        CanvasTool.TEXT -> 24.dp
        CanvasTool.SHAPES -> 22.dp
        CanvasTool.LINE -> 22.dp
        CanvasTool.IMAGE -> 22.dp
    }

/** Returns the translated name of this canvas tool, such as "Pen" or "Eraser". */
@Composable
internal fun CanvasTool.label(): String = stringResource(
    when (this) {
        CanvasTool.PEN -> Res.string.canvas_tool_pen
        CanvasTool.HIGHLIGHTER -> Res.string.canvas_tool_highlighter
        CanvasTool.ERASER -> Res.string.canvas_tool_eraser
        CanvasTool.LASSO -> Res.string.canvas_tool_lasso
        CanvasTool.TEXT -> Res.string.canvas_tool_text
        CanvasTool.SHAPES -> Res.string.canvas_tool_shapes
        CanvasTool.LINE -> Res.string.canvas_tool_line
        CanvasTool.IMAGE -> Res.string.canvas_tool_image
    }
)

/** Shows the desktop bottom toolbar with the Move button and one button per canvas tool, highlighting the active one. */
@Composable
fun CanvasToolbar(hazeState: HazeState, activeTool: CanvasTool?, onMoveClick: () -> Unit, onToolClick: (CanvasTool) -> Unit) {
    val moveLabel = stringResource(Res.string.canvas_tool_move)
    val moveItem = TopBarIconButtonItem(
        icon = painterResource(Res.drawable.move),
        contentDescription = moveLabel,
        onClick = onMoveClick,
        isSelected = activeTool == null,
        tooltip = moveLabel
    )
    TopBarIconButtonGroup(
        items = listOf(moveItem) + CanvasTool.entries.map { tool ->
            val toolLabel = tool.label()
            TopBarIconButtonItem(
                icon = painterResource(tool.icon),
                contentDescription = toolLabel,
                onClick = { onToolClick(tool) },
                isSelected = tool == activeTool,
                iconSize = tool.iconSize,
                tooltip = toolLabel
            )
        },
        bgColor = Color.Transparent,
        tint = MaterialTheme.colorScheme.primary,
        hazeState = hazeState,
        hazeStyle = EmberrBlur.Regular,
        horizontalPadding = 8.dp,
        horizontalItemSpacing = 4.dp,
        scrollChevronLabel = stringResource(Res.string.canvas_more_tools),
        tooltipPosition = IconTooltipPosition.Above
    )
}

private data class CanvasColorChoice(val colorName: String?, val color: Color, val label: String)

/** Returns the colors offered for a drawing tool: ink colors for pen and line, highlight colors for the highlighter. */
@Composable
private fun strokeColorChoicesFor(tool: CanvasStrokeTool): List<CanvasColorChoice> {
    val isDarkTheme = LocalAppIsDark.current
    return when (tool) {
        CanvasStrokeTool.PEN, CanvasStrokeTool.LINE -> listOf(CanvasColorChoice(null, MaterialTheme.colorScheme.onSurface, stringResource(Res.string.canvas_default_ink))) +
            CanvasInkColor.entries.map { inkColor ->
                CanvasColorChoice(inkColor.storageName, inkColor.color, inkColor.label())
            }
        CanvasStrokeTool.HIGHLIGHTER -> {
            val yellow = HighlightColor.defaultColor
            listOf(CanvasColorChoice(null, yellow.backgroundFor(isDarkTheme), yellow.label())) +
                HighlighterColorsAfterYellow.map { highlightColor ->
                    CanvasColorChoice(highlightColor.storageName, highlightColor.backgroundFor(isDarkTheme), highlightColor.label())
                }
        }
    }
}

/** Returns the custom color for a saved "#RRGGBB" code, else the color of the choice with the given saved name, or the first choice's color when none matches. */
private fun List<CanvasColorChoice>.colorFor(colorName: String?): Color =
    savedCustomColorOrNull(colorName) ?: firstOrNull { choice -> choice.colorName == colorName }?.color ?: first().color

/** Returns the translated name of this ink color, such as "Red" or "Blue". */
@Composable
private fun CanvasInkColor.label(): String = stringResource(
    when (this) {
        CanvasInkColor.RED -> Res.string.common_color_red
        CanvasInkColor.GREEN -> Res.string.common_color_green
        CanvasInkColor.BLUE -> Res.string.common_color_blue
        CanvasInkColor.ORANGE -> Res.string.common_color_orange
    }
)

/** Shows the pen or highlighter settings card for picking color, width, pressure and opacity. */
@Composable
fun CanvasStrokeStylePanel(
    tool: CanvasStrokeTool,
    style: CanvasStrokeStyle,
    hazeState: HazeState,
    onStyleChange: (CanvasStrokeStyle) -> Unit,
    onInteractionFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    /** Applies the new stroke style and then reports that the change is finished. */
    fun change(newStyle: CanvasStrokeStyle) {
        onStyleChange(newStyle)
        onInteractionFinished()
    }

    CanvasToolPanelSurface(hazeState = hazeState, modifier = modifier) {
        ToolPanelSection(stringResource(Res.string.canvas_stroke)) {
            ToolPanelSpreadRow(spacing = ColorSwatchGap) {
                val colorChoices = strokeColorChoicesFor(tool)
                colorChoices.forEach { choice ->
                    ToolPanelColorSwatch(
                        color = choice.color,
                        label = choice.label,
                        isSelected = style.colorName == choice.colorName,
                        onClick = { change(style.copy(colorName = choice.colorName)) }
                    )
                }
                ToolPanelCustomColorSwatch(
                    title = stringResource(Res.string.canvas_stroke),
                    currentColorName = style.colorName,
                    currentColor = colorChoices.colorFor(style.colorName),
                    onColorPicked = { colorHex -> change(style.copy(colorName = colorHex)) }
                )
            }
        }
        ToolPanelSection(stringResource(Res.string.canvas_stroke_width)) {
            ToolPanelRow(spacing = 8.dp) {
                tool.widthOptions.forEachIndexed { index, width ->
                    ToolPanelOptionButton(
                        modifier = mobileShareOfRow(),
                        label = stringResource(WidthOptionLabels[index]),
                        isSelected = style.width == width,
                        onClick = { change(style.copy(width = width)) }
                    ) { color -> WidthPreview(thickness = WidthPreviewThicknesses[index], color = color) }
                }
            }
        }
        ToolPanelSection(stringResource(Res.string.canvas_pressure)) {
            ToolPanelRow(spacing = 8.dp) {
                ToolPanelOptionButton(
                    modifier = mobileShareOfRow(),
                    label = stringResource(Res.string.canvas_same_thickness),
                    isSelected = !style.usesPressure,
                    onClick = { change(style.copy(usesPressure = false)) }
                ) { color -> PressurePreview(usesPressure = false, color = color) }
                ToolPanelOptionButton(
                    modifier = mobileShareOfRow(),
                    label = stringResource(Res.string.canvas_follow_pressure),
                    isSelected = style.usesPressure,
                    onClick = { change(style.copy(usesPressure = true)) }
                ) { color -> PressurePreview(usesPressure = true, color = color) }
            }
        }
        ToolPanelSection(stringResource(Res.string.canvas_opacity)) {
            EmberrSlider(
                value = style.opacity,
                onValueChange = { opacity -> onStyleChange(style.copy(opacity = opacity)) },
                onValueChangeFinished = onInteractionFinished
            )
            if (isDesktopPlatform) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(decimalText(0.0, minimumFractionDigits = 0, maximumFractionDigits = 0), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                    Text(decimalText(100.0, minimumFractionDigits = 0, maximumFractionDigits = 0), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

/** Shows the eraser settings card with small, medium and large size choices. */
@Composable
fun CanvasEraserSizePanel(
    radius: Float,
    hazeState: HazeState,
    onRadiusChange: (Float) -> Unit,
    onInteractionFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    CanvasToolPanelSurface(hazeState = hazeState, modifier = modifier) {
        ToolPanelSection(stringResource(Res.string.canvas_size)) {
            ToolPanelRow(spacing = 8.dp) {
                ERASER_RADIUS_OPTIONS.forEachIndexed { index, option ->
                    ToolPanelOptionButton(
                        modifier = mobileShareOfRow(),
                        label = stringResource(EraserSizeLabels[index]),
                        isSelected = radius == option,
                        onClick = {
                            onRadiusChange(option)
                            onInteractionFinished()
                        }
                    ) { color ->
                        Canvas(Modifier.size(18.dp)) {
                            drawCircle(color = color, radius = EraserPreviewRadii[index].toPx(), style = Stroke(width = 1.5.dp.toPx()))
                        }
                    }
                }
            }
        }
    }
}

enum class CanvasTextFont(val storageName: String?, val fontName: String?, val hasMediumWeight: Boolean) {
    FUZZY_BUBBLES("fuzzybubbles", "Fuzzy Bubbles", hasMediumWeight = false),
    YUYU_SHORT("yuyushort", "Yuyu Short", hasMediumWeight = false),
    DEFAULT(null, null, hasMediumWeight = true),
    SERIF("serif", "Serif", hasMediumWeight = false),
    MONOSPACE("monospace", "Monospace", hasMediumWeight = false);

    companion object {
        /** Returns the font whose saved name matches, or the default font when none matches. */
        fun named(storageName: String?): CanvasTextFont = entries.firstOrNull { it.storageName == storageName } ?: DEFAULT
    }
}

enum class CanvasTextAlignment(val storageName: String?, val label: StringResource, val icon: DrawableResource, val textAlign: TextAlign) {
    LEFT(null, Res.string.canvas_align_left, Res.drawable.textalign_left2, TextAlign.Start),
    CENTER("center", Res.string.canvas_align_center, Res.drawable.textalign_center2, TextAlign.Center),
    RIGHT("right", Res.string.canvas_align_right, Res.drawable.textalign_right2, TextAlign.End);

    companion object {
        /** Returns the text alignment whose saved name matches, or left alignment when none matches. */
        fun named(storageName: String?): CanvasTextAlignment = entries.firstOrNull { it.storageName == storageName } ?: LEFT
    }
}

/** Returns the font's display name, or the translated word for "Default" for the default font. */
@Composable
private fun CanvasTextFont.label(): String = fontName ?: stringResource(Res.string.canvas_font_default)

/** Returns the Compose font family used to draw text in this canvas font. */
@Composable
fun CanvasTextFont.fontFamily(): FontFamily? = when (this) {
    CanvasTextFont.FUZZY_BUBBLES -> FontFamily(
        Font(Res.font.fuzzybubbles_regular, FontWeight.Normal),
        Font(Res.font.fuzzybubbles_bold, FontWeight.Bold)
    )
    CanvasTextFont.YUYU_SHORT -> FontFamily(Font(Res.font.yuyushort_regular, FontWeight.Normal))
    CanvasTextFont.DEFAULT -> MaterialTheme.typography.bodyLarge.fontFamily
    CanvasTextFont.SERIF -> FontFamily.Serif
    CanvasTextFont.MONOSPACE -> FontFamily.Monospace
}

/** Returns a copy of this text style with a new font, switching Medium weight to Regular if the font lacks Medium. */
private fun CanvasTextStyle.withFont(font: CanvasTextFont): CanvasTextStyle {
    val keepsWeight = font.hasMediumWeight || fontWeight != FontWeight.Medium.weight
    return copy(fontFamily = font.storageName, fontWeight = if (keepsWeight) fontWeight else FontWeight.Normal.weight)
}

/** Returns the font weight choices for the style's font, leaving out Medium when that font has no Medium weight. */
private fun weightOptionsFor(style: CanvasTextStyle): List<Pair<Int, StringResource>> {
    val font = CanvasTextFont.named(style.fontFamily)
    return TextWeightOptions.filter { (weight, _) -> font.hasMediumWeight || weight != FontWeight.Medium.weight }
}

/** Shows the text tool settings card for picking font, weight, color, background, size and alignment. */
@Composable
fun CanvasTextStylePanel(
    style: CanvasTextStyle,
    hazeState: HazeState,
    onStyleChange: (CanvasTextStyle) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDarkTheme = LocalAppIsDark.current

    CanvasToolPanelSurface(hazeState = hazeState, modifier = modifier, sectionSpacing = 12.dp) {
        ToolPanelSection(stringResource(Res.string.canvas_font)) {
            ToolPanelRow(spacing = 5.dp) {
                CanvasTextFont.entries.forEach { font ->
                    ToolPanelOptionButton(
                        modifier = mobileShareOfRow(),
                        label = font.label(),
                        isSelected = style.fontFamily == font.storageName,
                        onClick = { onStyleChange(style.withFont(font)) },
                        width = ToolPanelFontOptionWidth
                    ) { color -> Text("Aa", color = color, fontFamily = font.fontFamily(), fontSize = 14.sp) }
                }
            }
        }
        ToolPanelSection(stringResource(Res.string.canvas_weight)) {
            ToolPanelRow(spacing = 8.dp) {
                weightOptionsFor(style).forEach { (weight, label) ->
                    ToolPanelOptionButton(
                        modifier = mobileShareOfRow(),
                        label = stringResource(label),
                        isSelected = style.fontWeight == weight,
                        onClick = { onStyleChange(style.copy(fontWeight = weight)) }
                    ) { color -> Text("Aa", color = color, fontWeight = FontWeight(weight), fontSize = 14.sp) }
                }
            }
        }
        ToolPanelSection(stringResource(Res.string.canvas_color)) {
            ToolPanelSpreadRow(spacing = ColorSwatchGap) {
                ToolPanelColorSwatch(
                    color = MaterialTheme.colorScheme.onSurface,
                    label = stringResource(Res.string.canvas_default_ink),
                    isSelected = style.textColor == null,
                    onClick = { onStyleChange(style.copy(textColor = null)) }
                )
                CanvasInkColor.entries.forEach { inkColor ->
                    ToolPanelColorSwatch(
                        color = inkColor.color,
                        label = inkColor.label(),
                        isSelected = style.textColor == inkColor.storageName,
                        onClick = { onStyleChange(style.copy(textColor = inkColor.storageName)) }
                    )
                }
                ToolPanelCustomColorSwatch(
                    title = stringResource(Res.string.canvas_color),
                    currentColorName = style.textColor,
                    currentColor = canvasInkColorOrNull(style.textColor) ?: MaterialTheme.colorScheme.onSurface,
                    onColorPicked = { colorHex -> onStyleChange(style.copy(textColor = colorHex)) }
                )
            }
        }
        ToolPanelSection(stringResource(Res.string.canvas_background)) {
            ToolPanelSpreadRow(spacing = ColorSwatchGap) {
                ToolPanelColorSwatch(
                    color = null,
                    label = stringResource(Res.string.canvas_no_background),
                    isSelected = style.backgroundColor == null,
                    onClick = { onStyleChange(style.copy(backgroundColor = null)) }
                )
                HighlightColor.suggestedColors.forEach { highlightColor ->
                    ToolPanelColorSwatch(
                        color = highlightColor.backgroundFor(isDarkTheme),
                        label = highlightColor.label(),
                        isSelected = style.backgroundColor == highlightColor.storageName,
                        onClick = { onStyleChange(style.copy(backgroundColor = highlightColor.storageName)) }
                    )
                }
                ToolPanelCustomColorSwatch(
                    title = stringResource(Res.string.canvas_background),
                    currentColorName = style.backgroundColor,
                    currentColor = canvasNodeBackgroundFor(style.backgroundColor),
                    onColorPicked = { colorHex -> onStyleChange(style.copy(backgroundColor = colorHex)) }
                )
            }
        }
        ToolPanelSection(stringResource(Res.string.canvas_size)) {
            ToolPanelRow(spacing = 8.dp) {
                TextSizeOptions.forEachIndexed { index, (size, label) ->
                    ToolPanelOptionButton(
                        modifier = mobileShareOfRow(),
                        label = stringResource(label),
                        isSelected = style.fontSize == size,
                        onClick = { onStyleChange(style.copy(fontSize = size)) }
                    ) { color -> Text("A", color = color, fontSize = TextSizePreviewSizes[index]) }
                }
            }
        }
        ToolPanelSection(stringResource(Res.string.canvas_align)) {
            ToolPanelRow(spacing = 8.dp) {
                CanvasTextAlignment.entries.forEach { alignment ->
                    ToolPanelOptionButton(
                        modifier = mobileShareOfRow(),
                        label = stringResource(alignment.label),
                        isSelected = style.textAlign == alignment.storageName,
                        onClick = { onStyleChange(style.copy(textAlign = alignment.storageName)) }
                    ) { color -> Icon(painterResource(alignment.icon), contentDescription = null, tint = color, modifier = Modifier.size(18.dp)) }
                }
            }
        }
    }
}

/** Draws the shared blurred, scrollable card that every tool settings panel sits inside. */
@Composable
private fun CanvasToolPanelSurface(
    hazeState: HazeState,
    modifier: Modifier,
    sectionSpacing: Dp = 16.dp,
    content: @Composable () -> Unit
) {
    Surface(
        shape = ToolPanelShape,
        color = Color.Transparent,
        modifier = modifier
            .then(if (isDesktopPlatform) Modifier.width(ToolPanelWidth) else Modifier.widthIn(max = ToolPanelWidth))
            .emberrBorder(ToolPanelShape)
            .then(if (isDesktopPlatform) Modifier.customEmberrShadow(ToolPanelShape) else Modifier)
            .clip(ToolPanelShape)
            .emberrBlur(hazeState, EmberrBlur.Regular)
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(ToolPanelPadding),
            verticalArrangement = Arrangement.spacedBy(sectionSpacing + ToolPanelExtraSectionSpacing)
        ) {
            content()
        }
    }
}

/** Shows a small faded section title with the section's controls underneath it in a tool panel. */
@Composable
private fun ToolPanelSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
        )
        content()
    }
}

/** Shows one shared color circle, kept out of keyboard focus so canvas shortcuts keep working. */
@Composable
private fun ToolPanelColorSwatch(color: Color?, label: String, isSelected: Boolean, onClick: () -> Unit, isCustomColorSwatch: Boolean = false) {
    EmberrColorSwatch(
        color = color,
        label = label,
        isSelected = isSelected,
        onClick = onClick,
        modifier = Modifier.focusProperties { canFocus = false },
        isCustomColorSwatch = isCustomColorSwatch
    )
}

/** The last swatch in a color row: a rainbow that opens the color grid, or the picked custom color once one is chosen. */
@Composable
private fun ToolPanelCustomColorSwatch(
    title: String,
    currentColorName: String?,
    currentColor: Color,
    onColorPicked: (String) -> Unit
) {
    var isPickerOpen by remember { mutableStateOf(false) }
    val customColor = savedCustomColorOrNull(currentColorName)
    Box {
        ToolPanelColorSwatch(
            color = customColor,
            label = stringResource(Res.string.components_custom_color),
            isSelected = customColor != null,
            onClick = { isPickerOpen = true },
            isCustomColorSwatch = true
        )
        CanvasCustomColorPicker(
            expanded = isPickerOpen,
            title = title,
            currentColor = currentColor,
            onColorPicked = onColorPicked,
            onDismiss = { isPickerOpen = false }
        )
    }
}

/** Opens the color grid for a canvas color and saves each finished pick right away, keeping the picker open. */
@Composable
private fun CanvasCustomColorPicker(
    expanded: Boolean,
    title: String,
    currentColor: Color,
    onColorPicked: (String) -> Unit,
    onDismiss: () -> Unit,
    desktopMenuOffset: DpOffset = DpOffset.Zero
) {
    EmberrColorPickerPopup(
        expanded = expanded,
        title = title,
        colorHex = hexOfColor(currentColor),
        onColorChange = onColorPicked,
        desktopMenuOffset = desktopMenuOffset,
        onDismiss = onDismiss
    )
}

/** Shows one rounded clickable option with a tooltip and a small preview, tinted when it is selected. */
@Composable
private fun ToolPanelOptionButton(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = ToolPanelOptionWidth,
    content: @Composable (Color) -> Unit
) {
    val tint = MaterialTheme.colorScheme.primary
    val contentColor = if (isSelected) tint else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
    Box(modifier = modifier) {
        IconTooltip(text = label) {
            Box(
                modifier = Modifier
                    .then(if (isDesktopPlatform) Modifier.width(width) else Modifier.fillMaxWidth())
                    .height(ToolPanelOptionHeight)
                    .clip(ToolPanelOptionShape)
                    .background(if (isSelected) tint.copy(alpha = TOOL_PANEL_SELECTED_TINT_ALPHA) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                    .focusProperties { canFocus = false }
                    .clickable(onClick = onClick)
                    .semantics { contentDescription = label },
                contentAlignment = Alignment.Center
            ) {
                content(contentColor)
            }
        }
    }
}

/** Lays out tool panel options in an evenly spaced row that fills the full width on phone. */
@Composable
private fun ToolPanelRow(spacing: Dp, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = if (isDesktopPlatform) Modifier else Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing),
        content = content
    )
}

/** Lays out items in a row with fixed gaps on desktop, or spread across the full width on phone. */
@Composable
private fun ToolPanelSpreadRow(spacing: Dp, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = if (isDesktopPlatform) Modifier else Modifier.fillMaxWidth(),
        horizontalArrangement = if (isDesktopPlatform) Arrangement.spacedBy(spacing) else Arrangement.SpaceBetween,
        content = content
    )
}

/** Returns a modifier that gives an item an equal share of the row width on phone, and nothing on desktop. */
private fun RowScope.mobileShareOfRow(): Modifier = if (isDesktopPlatform) Modifier else Modifier.weight(1f)

/** Draws a small wavy sample stroke showing either even thickness or thickness that follows pen pressure. */
@Composable
private fun PressurePreview(usesPressure: Boolean, color: Color) {
    Canvas(Modifier.size(width = 22.dp, height = 12.dp)) {
        val points = (0..PRESSURE_PREVIEW_POINTS).map { step ->
            val progress = step.toFloat() / PRESSURE_PREVIEW_POINTS
            CanvasStrokePoint(
                x = progress * size.width,
                y = size.height / 2 + sin(progress * 2 * PI).toFloat() * size.height * 0.3f,
                pressure = 0.15f + 0.85f * sin(progress * PI).toFloat()
            )
        }
        val outline = canvasStrokeOutline(points, width = 2.5.dp.toPx(), usesPressure = usesPressure, isComplete = true)
        drawPath(outline.toSmoothPath(), color)
    }
}

/** Draws the phone blurred round pill container that holds a row of tool buttons. */
@Composable
internal fun CanvasMobilePill(
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    contentModifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    Surface(
        shape = CircleShape,
        color = Color.Transparent,
        modifier = modifier
            .height(MobilePillHeight)
            .emberrBorder(CircleShape)
            .customEmberrShadow(CircleShape)
            .clip(CircleShape)
            .emberrBlur(hazeState, EmberrBlur.Regular)
    ) {
        Row(
            modifier = contentModifier.padding(horizontal = MobilePillHorizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(MobilePillItemSpacing),
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

/** Shows one phone pill button that shows a light highlight when selected and briefly flashes it when pressed. */
@Composable
internal fun MobilePillItem(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    content: @Composable (Color) -> Unit
) {
    val tint = MaterialTheme.colorScheme.primary
    IconTooltip(text = label, position = IconTooltipPosition.Above) {
        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        val pressHighlightAlpha by animateFloatAsState(
            targetValue = if (isPressed) 1f else 0f,
            animationSpec = if (isPressed) snap() else tween(MOBILE_PILL_PRESS_FADE_MILLIS)
        )
        val highlightAlpha = if (isSelected) 1f else pressHighlightAlpha
        Box(
            modifier = Modifier
                .size(width = MobilePillItemWidth, height = MobilePillHeight)
                .clickable(
                    interactionSource = interactionSource,
                    indication = NoRippleIndicationNodeFactory,
                    onClick = onClick
                )
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center
        ) {
            if (highlightAlpha > 0f) {
                Box(
                    Modifier
                        .requiredSize(width = MobilePillItemWidth + MobilePillSelectedBackgroundExtraWidth, height = MobilePillSelectedBackgroundHeight)
                        .graphicsLayer { alpha = highlightAlpha }
                        .background(MaterialTheme.colorScheme.surface, CircleShape)
                )
            }
            content(tint)
        }
    }
}

/** Draws a short horizontal line with the given thickness to preview a stroke width option. */
@Composable
private fun WidthPreview(thickness: Dp, color: Color) {
    Canvas(Modifier.size(width = 16.dp, height = 12.dp)) {
        drawLine(
            color = color,
            start = Offset(0f, size.height / 2),
            end = Offset(size.width, size.height / 2),
            strokeWidth = thickness.toPx(),
            cap = StrokeCap.Round
        )
    }
}

/** Returns the translated name of this line style, such as "Arrow" or "Dashed line". */
@Composable
private fun CanvasLineStyle.label(): String = stringResource(
    when (this) {
        CanvasLineStyle.ARROW -> Res.string.canvas_line_arrow
        CanvasLineStyle.DOTTED_ARROW -> Res.string.canvas_line_dotted_arrow
        CanvasLineStyle.DASHED_ARROW -> Res.string.canvas_line_dashed_arrow
        CanvasLineStyle.SOLID_LINE -> Res.string.canvas_line_solid_line
        CanvasLineStyle.DOTTED_LINE -> Res.string.canvas_line_dotted_line
        CanvasLineStyle.DASHED_LINE -> Res.string.canvas_line_dashed_line
    }
)

/** Draws a small sample of a line style, with its dash pattern and arrow head if it has one. */
@Composable
private fun LinePreview(style: CanvasLineStyle, color: Color) {
    Canvas(Modifier.size(width = 24.dp, height = 14.dp)) {
        drawCanvasLine(
            start = Offset(1.dp.toPx(), size.height / 2),
            end = Offset(size.width - 1.dp.toPx(), size.height / 2),
            width = 1.75.dp.toPx(),
            color = color,
            pattern = style.pattern,
            hasArrowHead = style.hasArrowHead
        )
    }
}

/** Shows the line tool settings card for picking the line style, color and width. */
@Composable
fun CanvasLinePanel(
    selectedStyle: CanvasLineStyle,
    strokeStyle: CanvasStrokeStyle,
    hazeState: HazeState,
    onStyleChange: (CanvasLineStyle) -> Unit,
    onStrokeStyleChange: (CanvasStrokeStyle) -> Unit,
    modifier: Modifier = Modifier
) {
    CanvasToolPanelSurface(hazeState = hazeState, modifier = modifier) {
        ToolPanelSection(stringResource(Res.string.canvas_line)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CanvasLineStyle.entries.chunked(LINE_STYLE_COLUMNS).forEach { rowOfStyles ->
                    ToolPanelRow(spacing = 8.dp) {
                        rowOfStyles.forEach { style ->
                            ToolPanelOptionButton(
                                modifier = mobileShareOfRow(),
                                label = style.label(),
                                isSelected = selectedStyle == style,
                                onClick = { onStyleChange(style) }
                            ) { color -> LinePreview(style = style, color = color) }
                        }
                        if (!isDesktopPlatform) {
                            repeat(LINE_STYLE_COLUMNS - rowOfStyles.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
        ToolPanelSection(stringResource(Res.string.canvas_stroke)) {
            ToolPanelSpreadRow(spacing = ColorSwatchGap) {
                val colorChoices = strokeColorChoicesFor(CanvasStrokeTool.LINE)
                colorChoices.forEach { choice ->
                    ToolPanelColorSwatch(
                        color = choice.color,
                        label = choice.label,
                        isSelected = strokeStyle.colorName == choice.colorName,
                        onClick = { onStrokeStyleChange(strokeStyle.copy(colorName = choice.colorName)) }
                    )
                }
                ToolPanelCustomColorSwatch(
                    title = stringResource(Res.string.canvas_stroke),
                    currentColorName = strokeStyle.colorName,
                    currentColor = colorChoices.colorFor(strokeStyle.colorName),
                    onColorPicked = { colorHex -> onStrokeStyleChange(strokeStyle.copy(colorName = colorHex)) }
                )
            }
        }
        ToolPanelSection(stringResource(Res.string.canvas_stroke_width)) {
            ToolPanelRow(spacing = 8.dp) {
                CanvasStrokeTool.LINE.widthOptions.forEachIndexed { index, width ->
                    ToolPanelOptionButton(
                        modifier = mobileShareOfRow(),
                        label = stringResource(WidthOptionLabels[index]),
                        isSelected = strokeStyle.width == width,
                        onClick = { onStrokeStyleChange(strokeStyle.copy(width = width)) }
                    ) { color -> WidthPreview(thickness = WidthPreviewThicknesses[index], color = color) }
                }
            }
        }
    }
}

/** Shows the desktop button that shows or hides the dot grid behind the canvas. */
@Composable
fun CanvasDotGridButton(hazeState: HazeState, isDotGridVisible: Boolean, onToggle: () -> Unit) {
    val dotGridLabel = stringResource(if (isDotGridVisible) Res.string.canvas_hide_dots else Res.string.canvas_show_dots)
    TopBarIconButton(
        icon = painterResource(if (isDotGridVisible) Res.drawable.dot_grid else Res.drawable.dot_grid_off),
        contentDescription = dotGridLabel,
        bgColor = Color.Transparent,
        tint = MaterialTheme.colorScheme.primary,
        hazeState = hazeState,
        hazeStyle = EmberrBlur.Regular,
        tooltip = dotGridLabel,
        tooltipPosition = IconTooltipPosition.Start,
        onClick = onToggle
    )
}

/** Shows a button that enters or exits full screen, with the icon and label matching the current state. */
@Composable
fun CanvasFullScreenButton(hazeState: HazeState, isFullScreen: Boolean, onToggle: () -> Unit) {
    val fullScreenLabel = stringResource(if (isFullScreen) Res.string.canvas_exit_full_screen else Res.string.canvas_full_screen)
    TopBarIconButton(
        icon = painterResource(if (isFullScreen) Res.drawable.minimize_2 else Res.drawable.maximize_2),
        contentDescription = fullScreenLabel,
        bgColor = Color.Transparent,
        tint = MaterialTheme.colorScheme.primary,
        hazeState = hazeState,
        hazeStyle = EmberrBlur.Regular,
        iconSize = 18.dp,
        tooltip = fullScreenLabel,
        tooltipPosition = IconTooltipPosition.Start,
        onClick = onToggle
    )
}

/** Shows the desktop rename form once the canvas title has loaded, saving while typing and renaming once on close. */
@Composable
private fun CanvasRenamePopup(
    loadCurrentTitle: suspend () -> String,
    onTitleSave: (String) -> Unit,
    onRename: (String) -> Unit,
    onDone: () -> Unit
) {
    var currentTitle by remember { mutableStateOf<String?>(null) }
    // Loads the canvas's current title once the form opens.
    LaunchedEffect(Unit) { currentTitle = loadCurrentTitle() }
    val loadedTitle = currentTitle ?: return

    EmberrDesktopNameMenuContent(
        title = stringResource(Res.string.canvas_rename_canvas),
        initialName = loadedTitle,
        placeholder = stringResource(Res.string.canvas_title_placeholder),
        onNameSave = onTitleSave,
        onDone = onDone,
        onClose = onRename
    )
}

/** Shows a small pill above a selected box with a delete button and, optionally, a box color picker. */
@Composable
fun CanvasSelectionPill(
    boxTopCenterOnScreen: Offset,
    currentColorName: String?,
    onDelete: () -> Unit,
    onColorSelected: (String?) -> Unit,
    showsColorOption: Boolean = true
) {
    var showPalette by remember { mutableStateOf(false) }
    var showsCustomColorPicker by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.selectionPillAbove(boxTopCenterOnScreen, MaterialTheme.colorScheme.surface),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SelectionPillButton(painterResource(Res.drawable.trash), stringResource(Res.string.canvas_delete_box), onDelete)
        if (showsColorOption) {
            Box {
                SelectionPillButton(painterResource(Res.drawable.palette), stringResource(Res.string.canvas_box_color)) { showPalette = true }
                EmberrDesktopMenu(expanded = showPalette, onDismissRequest = { showPalette = false }, offset = MenuBelowPillOffset) {
                    CanvasColorPalette(
                        choices = HighlightColor.suggestedColors.map { highlightColor ->
                            CanvasColorChoice(highlightColor.storageName, canvasNodeBackgroundFor(highlightColor.storageName), highlightColor.label())
                        },
                        noColorLabel = stringResource(Res.string.canvas_no_background),
                        currentColorName = currentColorName,
                        onColorSelected = { colorName ->
                            onColorSelected(colorName)
                            showPalette = false
                        },
                        onCustomColorClick = {
                            showPalette = false
                            showsCustomColorPicker = true
                        }
                    )
                }
                CanvasCustomColorPicker(
                    expanded = showsCustomColorPicker,
                    title = stringResource(Res.string.canvas_box_color),
                    currentColor = canvasNodeBackgroundFor(currentColorName),
                    onColorPicked = onColorSelected,
                    onDismiss = { showsCustomColorPicker = false },
                    desktopMenuOffset = MenuBelowPillOffset
                )
            }
        }
    }
}

/** Shows a small pill above a selected arrow with delete, arrow color and line style buttons. */
@Composable
fun CanvasEdgeSelectionPill(
    anchorOnScreen: Offset,
    currentColorName: String?,
    currentLinePattern: String?,
    onDelete: () -> Unit,
    onColorSelected: (String?) -> Unit,
    onLinePatternSelected: (String?) -> Unit
) {
    var showsColors by remember { mutableStateOf(false) }
    var showsCustomColorPicker by remember { mutableStateOf(false) }
    var showsLinePatterns by remember { mutableStateOf(false) }
    val arrowColorChoices = strokeColorChoicesFor(CanvasStrokeTool.LINE)

    Row(
        modifier = Modifier.selectionPillAbove(anchorOnScreen, MaterialTheme.colorScheme.surface),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SelectionPillButton(painterResource(Res.drawable.trash), stringResource(Res.string.canvas_delete_arrow), onDelete)
        Box {
            SelectionPillButton(painterResource(Res.drawable.palette), stringResource(Res.string.canvas_arrow_color)) { showsColors = true }
            EmberrDesktopMenu(expanded = showsColors, onDismissRequest = { showsColors = false }, offset = MenuBelowPillOffset) {
                CanvasColorPalette(
                    choices = arrowColorChoices,
                    currentColorName = currentColorName,
                    onColorSelected = { colorName ->
                        onColorSelected(colorName)
                        showsColors = false
                    },
                    onCustomColorClick = {
                        showsColors = false
                        showsCustomColorPicker = true
                    }
                )
            }
            CanvasCustomColorPicker(
                expanded = showsCustomColorPicker,
                title = stringResource(Res.string.canvas_arrow_color),
                currentColor = arrowColorChoices.colorFor(currentColorName),
                onColorPicked = onColorSelected,
                onDismiss = { showsCustomColorPicker = false },
                desktopMenuOffset = MenuBelowPillOffset
            )
        }
        Box {
            SelectionPillButton(painterResource(Res.drawable.line_tool), stringResource(Res.string.canvas_line_style)) { showsLinePatterns = true }
            EmberrDesktopMenu(expanded = showsLinePatterns, onDismissRequest = { showsLinePatterns = false }, offset = MenuBelowPillOffset) {
                Row(Modifier.padding(EmberrDesktopMenuFieldPadding), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ArrowLinePatterns.forEach { linePattern ->
                        ToolPanelOptionButton(
                            label = arrowLinePatternLabel(linePattern),
                            isSelected = currentLinePattern == linePattern,
                            onClick = {
                                onLinePatternSelected(linePattern)
                                showsLinePatterns = false
                            }
                        ) { color -> ArrowLinePatternPreview(linePattern = linePattern, color = color) }
                    }
                }
            }
        }
    }
}

/** Shows a small pill above a selected line with a delete button. */
@Composable
fun CanvasLineSelectionPill(anchorOnScreen: Offset, onDelete: () -> Unit) {
    Row(
        modifier = Modifier.selectionPillAbove(anchorOnScreen, MaterialTheme.colorScheme.surface),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SelectionPillButton(painterResource(Res.drawable.trash), stringResource(Res.string.canvas_delete_line), onDelete)
    }
}

private val ArrowLinePatterns = listOf(null, LINE_PATTERN_DASHED, LINE_PATTERN_DOTTED, LINE_PATTERN_DASH_DOT)

/** Returns the translated name for an arrow line pattern: dashed, dotted, dash-dot, or solid by default. */
@Composable
private fun arrowLinePatternLabel(linePattern: String?): String = stringResource(
    when (linePattern) {
        LINE_PATTERN_DASHED -> Res.string.canvas_line_dashed_line
        LINE_PATTERN_DOTTED -> Res.string.canvas_line_dotted_line
        LINE_PATTERN_DASH_DOT -> Res.string.canvas_line_dash_dot_line
        else -> Res.string.canvas_line_solid_line
    }
)

/** Draws a short horizontal line using the given dash pattern to preview an arrow line style. */
@Composable
private fun ArrowLinePatternPreview(linePattern: String?, color: Color) {
    Canvas(Modifier.size(width = 28.dp, height = 14.dp)) {
        val lineWidth = 1.5.dp.toPx()
        drawLine(
            color = color,
            start = Offset(1.dp.toPx(), size.height / 2),
            end = Offset(size.width - 1.dp.toPx(), size.height / 2),
            strokeWidth = lineWidth,
            cap = StrokeCap.Round,
            pathEffect = canvasEdgePathEffect(linePattern, lineWidth)
        )
    }
}

/** Places a pill centered just above a screen point and gives it a shadow, rounded clip, background and padding. */
private fun Modifier.selectionPillAbove(anchorOnScreen: Offset, background: Color): Modifier = this
    .layout { measurable, _ ->
        val placeable = measurable.measure(Constraints())
        val gap = SelectionPillGap.roundToPx()
        layout(placeable.width, placeable.height) {
            placeable.place(
                IntOffset(
                    x = (anchorOnScreen.x - placeable.width / 2f).roundToInt(),
                    y = (anchorOnScreen.y - placeable.height - gap).roundToInt()
                )
            )
        }
    }
    .customEmberrShadow(SelectionPillShape, EmberrShadowElevation.Standard)
    .clip(SelectionPillShape)
    .background(background)
    .padding(SelectionPillPadding)

/** Shows a clickable "Paste image" pill just above a screen point. */
@Composable
fun CanvasPastePill(anchorOnScreen: Offset, onPaste: () -> Unit) {
    Row(
        modifier = Modifier
            .layout { measurable, _ ->
                val placeable = measurable.measure(Constraints())
                val gap = SelectionPillGap.roundToPx()
                layout(placeable.width, placeable.height) {
                    placeable.place(
                        IntOffset(
                            x = (anchorOnScreen.x - placeable.width / 2f).roundToInt(),
                            y = (anchorOnScreen.y - placeable.height - gap).roundToInt()
                        )
                    )
                }
            }
            .customEmberrShadow(SelectionPillShape, EmberrShadowElevation.Standard)
            .clip(SelectionPillShape)
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onPaste)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(Res.drawable.image),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(18.dp)
        )
        Text(stringResource(Res.string.canvas_paste_image), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
    }
}

private val AddingImageCardShape = RoundedCornerShape(16.dp)
private const val ADDING_IMAGE_SCRIM_ALPHA = 0.32f

private object WindowTopLeftPositionProvider : PopupPositionProvider {
    /** Returns the top-left corner of the window so the popup always covers the whole window. */
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset = IntOffset.Zero
}

/** Covers the window with a dim popup and a spinner card saying the image is being added, blocking other taps. */
@Composable
fun CanvasAddingImageOverlay() {
    Popup(
        popupPositionProvider = WindowTopLeftPositionProvider,
        properties = PopupProperties(focusable = true, dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = ADDING_IMAGE_SCRIM_ALPHA)),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .customEmberrShadow(AddingImageCardShape, EmberrShadowElevation.Standard)
                    .clip(AddingImageCardShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 28.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    strokeWidth = 3.dp,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(stringResource(Res.string.canvas_adding_image), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

/** Shows one round clickable icon button with a tooltip inside a selection pill. */
@Composable
private fun SelectionPillButton(icon: Painter, contentDescription: String, onClick: () -> Unit) {
    IconTooltip(text = contentDescription, position = IconTooltipPosition.Above) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = icon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/** Shows the shared color circles in rows, starting with an optional slashed "no color" circle and ending with the custom color circle. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CanvasColorPalette(
    choices: List<CanvasColorChoice>,
    currentColorName: String?,
    onColorSelected: (String?) -> Unit,
    onCustomColorClick: () -> Unit,
    noColorLabel: String? = null
) {
    val customColor = savedCustomColorOrNull(currentColorName)
    FlowRow(
        maxItemsInEachRow = PALETTE_SWATCHES_PER_ROW,
        horizontalArrangement = Arrangement.spacedBy(ColorSwatchGap),
        verticalArrangement = Arrangement.spacedBy(ColorSwatchGap),
        modifier = Modifier.padding(EmberrDesktopMenuFieldPadding)
    ) {
        if (noColorLabel != null) {
            ToolPanelColorSwatch(color = null, label = noColorLabel, isSelected = currentColorName == null, onClick = { onColorSelected(null) })
        }
        choices.forEach { choice ->
            ToolPanelColorSwatch(
                color = choice.color,
                label = choice.label,
                isSelected = choice.colorName == currentColorName,
                onClick = { onColorSelected(choice.colorName) }
            )
        }
        ToolPanelColorSwatch(
            color = customColor,
            label = stringResource(Res.string.components_custom_color),
            isSelected = customColor != null,
            onClick = onCustomColorClick,
            isCustomColorSwatch = true
        )
    }
}

data class CanvasMenuOption(
    val label: StringResource,
    val icon: DrawableResource,
    val isDestructive: Boolean = false,
    val onClick: () -> Unit
)

/** Shows a menu of actions at a screen point, running the picked option and then closing the menu. */
@Composable
fun CanvasContextMenu(
    anchorOnScreen: Offset,
    options: List<CanvasMenuOption>,
    onDismiss: () -> Unit
) {
    Box(Modifier.offset { IntOffset(anchorOnScreen.x.roundToInt(), anchorOnScreen.y.roundToInt()) }) {
        EmberrDesktopMenu(expanded = options.isNotEmpty(), onDismissRequest = onDismiss) {
            Column(Modifier.width(200.dp)) {
                options.forEach { option ->
                    val optionColor = if (option.isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                    EmberrDesktopMenuOption(
                        label = stringResource(option.label),
                        icon = { EmberrMenuIcon(option.icon, tint = optionColor) },
                        labelColor = optionColor,
                        onClick = {
                            option.onClick()
                            onDismiss()
                        }
                    )
                }
            }
        }
    }
}
