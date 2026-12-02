package com.emberr.presentation.shared.canvas

import com.emberr.presentation.shared.components.EmberrMobileMenu
import com.emberr.presentation.shared.components.EmberrMobileMenuOption
import com.emberr.presentation.shared.components.MobileMenuAnchor
import com.emberr.presentation.shared.components.mobileMenuArea
import com.emberr.presentation.shared.components.mobileMenuTrigger
import com.emberr.presentation.shared.components.opensMobileMenuOnHold
import com.emberr.presentation.shared.components.rememberMobileMenuAnchor
import com.emberr.presentation.shared.components.orHighContrastLine
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.emberr.data.local.room.entity.CanvasNodeShape
import com.emberr.data.local.room.entity.CanvasStrokeTool
import com.emberr.domain.canvas.CanvasLineStyle
import com.emberr.domain.canvas.LINE_PATTERN_DASHED
import com.emberr.domain.canvas.LINE_PATTERN_DASH_DOT
import com.emberr.domain.canvas.LINE_PATTERN_DOTTED
import com.emberr.domain.canvas.CanvasStrokeStyle
import com.emberr.domain.canvas.CanvasTextStyle
import com.emberr.domain.canvas.CanvasStrokePoint
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.home.RenameBottomSheet
import com.emberr.presentation.home.note.DesktopMenuItem
import com.emberr.presentation.home.note.SquareFrameMenuIconSize
import com.emberr.presentation.shared.components.BottomBarInputRequest
import com.emberr.presentation.shared.components.LocalBottomBarInput
import com.emberr.presentation.shared.components.EmberrBlur
import com.emberr.presentation.shared.components.NoRippleIndicationNodeFactory
import com.emberr.presentation.shared.components.EmberrButtonPrimary
import com.emberr.presentation.shared.components.EmberrButtonSecondary
import com.emberr.presentation.shared.components.EmberrDesktopMenu
import com.emberr.presentation.shared.components.EmberrShadowElevation
import com.emberr.presentation.shared.components.EmberrSlider
import com.emberr.presentation.shared.components.EmberrTextField
import com.emberr.presentation.shared.components.IconTooltip
import com.emberr.presentation.shared.components.IconTooltipPosition
import com.emberr.presentation.shared.components.TopBarIconButton
import com.emberr.presentation.shared.components.TopBarIconButtonGroup
import com.emberr.presentation.shared.components.TopBarIconButtonItem
import com.emberr.presentation.shared.components.customEmberrShadow
import com.emberr.presentation.shared.components.emberrBlur
import com.emberr.presentation.shared.components.emberrBorder
import com.emberr.presentation.shared.components.label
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
import emberr.shared.generated.resources.canvas_default_ink
import emberr.shared.generated.resources.canvas_delete_arrow
import emberr.shared.generated.resources.canvas_delete_box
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
import emberr.shared.generated.resources.canvas_rename_canvas_named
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
import emberr.shared.generated.resources.common_cancel
import emberr.shared.generated.resources.common_color_blue
import emberr.shared.generated.resources.common_color_green
import emberr.shared.generated.resources.common_color_orange
import emberr.shared.generated.resources.common_color_red
import emberr.shared.generated.resources.common_percent_value
import emberr.shared.generated.resources.common_save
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
import emberr.shared.generated.resources.text_type
import emberr.shared.generated.resources.textalign_center2
import emberr.shared.generated.resources.textalign_left2
import emberr.shared.generated.resources.textalign_right2
import emberr.shared.generated.resources.trash
import emberr.shared.generated.resources.undo_circle
import emberr.shared.generated.resources.x
import emberr.shared.generated.resources.yuyushort_regular
import kotlinx.coroutines.launch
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
private const val PALETTE_SWATCHES_PER_ROW = 5
private val SelectionBarShape = RoundedCornerShape(12.dp)
private val TitlePillShape = RoundedCornerShape(50)
private const val SHAPE_PICKER_COLUMNS = 4
private val ShapeOptionSize = 40.dp
private val ShapeOptionShape = RoundedCornerShape(10.dp)
private val ShapeIconSize = 22.dp
private const val MAX_SHAPE_ICON_RATIO = 1.6f
private val ToolPanelShape = RoundedCornerShape(16.dp)
private val ToolPanelWidth = 212.dp
private val ToolPanelSwatchShape = RoundedCornerShape(6.dp)
private val ToolPanelSwatchRingShape = RoundedCornerShape(8.dp)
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
private val MobilePillHorizontalPadding = 8.dp
private val MobilePillItemSpacing = 4.dp
private val MobilePillSelectedBackgroundWidth = 36.dp + MobilePillHorizontalPadding * 2
private val MobileOpacitySliderWidth = 150.dp
private val TextBackgroundColors = listOf(HighlightColor.YELLOW, HighlightColor.GREEN, HighlightColor.BLUE, HighlightColor.PINK)

@Composable
fun canvasNodeBackgroundFor(colorName: String?): Color {
    val isDarkTheme = LocalAppIsDark.current
    return HighlightColor.entries.firstOrNull { it.storageName == colorName }?.backgroundFor(isDarkTheme)
        ?: MaterialTheme.colorScheme.surface
}

@Composable
fun CanvasOptionsButton(
    hazeState: HazeState,
    showStickyNoteOption: Boolean,
    showFavoriteOption: Boolean,
    showMoveToTrashOption: Boolean,
    isFavorite: Boolean,
    loadCurrentTitle: suspend () -> String,
    onRename: (String) -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenAsStickyNote: () -> Unit,
    onMoveToTrash: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showOptionsMenu by remember { mutableStateOf(false) }
    var showRenamePopup by remember { mutableStateOf(false) }
    val optionsMenuAnchor = rememberMobileMenuAnchor()
    val bottomBarInput = LocalBottomBarInput.current
    val renameScope = rememberCoroutineScope()
    val titlePlaceholder = stringResource(Res.string.canvas_title_placeholder)
    val saveLabel = stringResource(Res.string.common_save)

    Box(
        modifier = modifier.then(
            if (isDesktopPlatform) {
                Modifier
            } else {
                Modifier
                    .mobileMenuArea(optionsMenuAnchor)
                    .mobileMenuTrigger(optionsMenuAnchor)
                    .opensMobileMenuOnHold(optionsMenuAnchor) { showOptionsMenu = true }
            }
        )
    ) {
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
        if (!isDesktopPlatform) {
            CanvasMobileOptionsMenu(
                anchor = optionsMenuAnchor,
                showOptionsMenu = showOptionsMenu,
                showRenameSheet = showRenamePopup,
                showFavoriteOption = showFavoriteOption,
                showMoveToTrashOption = showMoveToTrashOption,
                isFavorite = isFavorite,
                loadCurrentTitle = loadCurrentTitle,
                onOpenRename = {
                    showOptionsMenu = false
                    if (bottomBarInput != null) {
                        renameScope.launch {
                            val currentTitle = loadCurrentTitle()
                            bottomBarInput.open(
                                BottomBarInputRequest(
                                    caption = {
                                        stringResource(
                                            Res.string.canvas_rename_canvas_named,
                                            currentTitle.ifBlank { stringResource(Res.string.canvas_untitled_canvas) }
                                        )
                                    },
                                    placeholder = titlePlaceholder,
                                    confirmDescription = saveLabel,
                                    initialText = currentTitle,
                                    onConfirm = onRename
                                )
                            )
                        }
                    } else {
                        showRenamePopup = true
                    }
                },
                onDismissOptions = { showOptionsMenu = false },
                onDismissRename = { showRenamePopup = false },
                onRename = onRename,
                onToggleFavorite = onToggleFavorite,
                onMoveToTrash = onMoveToTrash
            )
        } else {
            CanvasDesktopOptionsMenus(
                showOptionsMenu = showOptionsMenu,
                showRenamePopup = showRenamePopup,
                showStickyNoteOption = showStickyNoteOption,
                showFavoriteOption = showFavoriteOption,
                showMoveToTrashOption = showMoveToTrashOption,
                isFavorite = isFavorite,
                loadCurrentTitle = loadCurrentTitle,
                onOpenRename = {
                    showOptionsMenu = false
                    showRenamePopup = true
                },
                onDismissOptions = { showOptionsMenu = false },
                onDismissRename = { showRenamePopup = false },
                onRename = onRename,
                onToggleFavorite = onToggleFavorite,
                onOpenAsStickyNote = onOpenAsStickyNote,
                onMoveToTrash = onMoveToTrash
            )
        }
    }
}

@Composable
private fun CanvasDesktopOptionsMenus(
    showOptionsMenu: Boolean,
    showRenamePopup: Boolean,
    showStickyNoteOption: Boolean,
    showFavoriteOption: Boolean,
    showMoveToTrashOption: Boolean,
    isFavorite: Boolean,
    loadCurrentTitle: suspend () -> String,
    onOpenRename: () -> Unit,
    onDismissOptions: () -> Unit,
    onDismissRename: () -> Unit,
    onRename: (String) -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenAsStickyNote: () -> Unit,
    onMoveToTrash: () -> Unit
) {
    EmberrDesktopMenu(expanded = showOptionsMenu, onDismissRequest = onDismissOptions) {
        Column(Modifier.width(240.dp).padding(vertical = 4.dp)) {
            DesktopMenuItem(painterResource(Res.drawable.pen), stringResource(Res.string.canvas_rename)) { onOpenRename() }
            if (showFavoriteOption) {
                DesktopMenuItem(favoriteIconFor(isFavorite), favoriteLabelFor(isFavorite)) {
                    onDismissOptions()
                    onToggleFavorite()
                }
            }
            if (showStickyNoteOption) {
                DesktopMenuItem(
                    painterResource(Res.drawable.square_arrow_out_up_right),
                    stringResource(Res.string.canvas_open_as_sticky_note),
                    iconSize = SquareFrameMenuIconSize
                ) {
                    onDismissOptions()
                    onOpenAsStickyNote()
                }
            }
            if (showMoveToTrashOption) {
                DesktopMenuItem(painterResource(Res.drawable.trash), stringResource(Res.string.canvas_move_to_trash), isDestructive = true) {
                    onDismissOptions()
                    onMoveToTrash()
                }
            }
        }
    }
    EmberrDesktopMenu(
        expanded = showRenamePopup,
        onDismissRequest = onDismissRename,
        modifier = Modifier.width(280.dp)
    ) {
        CanvasRenamePopup(
            loadCurrentTitle = loadCurrentTitle,
            onConfirm = { newTitle ->
                onRename(newTitle)
                onDismissRename()
            },
            onDismiss = onDismissRename
        )
    }
}

@Composable
private fun favoriteIconFor(isFavorite: Boolean): Painter =
    painterResource(if (isFavorite) Res.drawable.star else Res.drawable.star_outline)

@Composable
private fun favoriteLabelFor(isFavorite: Boolean): String =
    stringResource(if (isFavorite) Res.string.note_unfavorite else Res.string.note_favorite)

@Composable
private fun CanvasMobileOptionsMenu(
    anchor: MobileMenuAnchor,
    showOptionsMenu: Boolean,
    showRenameSheet: Boolean,
    showFavoriteOption: Boolean,
    showMoveToTrashOption: Boolean,
    isFavorite: Boolean,
    loadCurrentTitle: suspend () -> String,
    onOpenRename: () -> Unit,
    onDismissOptions: () -> Unit,
    onDismissRename: () -> Unit,
    onRename: (String) -> Unit,
    onToggleFavorite: () -> Unit,
    onMoveToTrash: () -> Unit
) {
    var currentTitle by remember { mutableStateOf("") }
    LaunchedEffect(showRenameSheet) {
        if (showRenameSheet) currentTitle = loadCurrentTitle()
    }

    EmberrMobileMenu(anchor = anchor, expanded = showOptionsMenu, onDismissRequest = onDismissOptions) {
        EmberrMobileMenuOption(
            label = stringResource(Res.string.canvas_rename),
            icon = { CanvasMenuIcon(painterResource(Res.drawable.pen)) },
            onClick = onOpenRename
        )
        if (showFavoriteOption) {
            EmberrMobileMenuOption(
                label = favoriteLabelFor(isFavorite),
                icon = { CanvasMenuIcon(favoriteIconFor(isFavorite)) },
                onClick = {
                    onDismissOptions()
                    onToggleFavorite()
                }
            )
        }
        if (showMoveToTrashOption) {
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 4.dp, horizontal = 16.dp),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f).orHighContrastLine()
            )
            EmberrMobileMenuOption(
                label = stringResource(Res.string.canvas_move_to_trash),
                icon = { CanvasMenuIcon(painterResource(Res.drawable.trash), tint = MaterialTheme.colorScheme.error) },
                labelColor = MaterialTheme.colorScheme.error,
                onClick = {
                    onDismissOptions()
                    onMoveToTrash()
                }
            )
        }
    }
    RenameBottomSheet(
        expanded = showRenameSheet,
        currentName = currentTitle,
        onDismiss = onDismissRename,
        onRename = { newTitle ->
            onRename(newTitle)
            onDismissRename()
        },
        title = stringResource(Res.string.canvas_rename_canvas),
        placeholder = stringResource(Res.string.canvas_title_placeholder)
    )
}

@Composable
private fun CanvasMenuIcon(icon: Painter, tint: Color = MaterialTheme.colorScheme.onSurface) {
    Icon(painter = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
}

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
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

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

@Composable
private fun CanvasShapeGrid(tint: Color, onShapeSelected: (CanvasNodeShape) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        CanvasNodeShape.entries.chunked(SHAPE_PICKER_COLUMNS).forEach { rowOfShapes ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                rowOfShapes.forEach { shape ->
                    CanvasShapeOption(shape = shape, tint = tint, onClick = { onShapeSelected(shape) })
                }
            }
        }
    }
}

@Composable
private fun CanvasShapeOption(shape: CanvasNodeShape, tint: Color, onClick: () -> Unit) {
    val label = shape.label()
    IconTooltip(text = label) {
        Box(
            modifier = Modifier
                .size(ShapeOptionSize)
                .clip(ShapeOptionShape)
                .focusProperties { canFocus = false }
                .clickable(onClick = onClick)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center
        ) {
            ShapeIcon(shape = shape, tint = tint)
        }
    }
}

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

@Composable
fun CanvasShapePanel(hazeState: HazeState, onShapeSelected: (CanvasNodeShape) -> Unit, modifier: Modifier = Modifier) {
    CanvasToolPanelSurface(hazeState = hazeState, modifier = modifier) {
        ToolPanelSection(stringResource(Res.string.canvas_shapes)) {
            CanvasShapeGrid(tint = MaterialTheme.colorScheme.primary, onShapeSelected = onShapeSelected)
        }
    }
}

@Composable
fun CanvasMobileShapeSettings(hazeState: HazeState, onShapeSelected: (CanvasNodeShape) -> Unit, modifier: Modifier = Modifier) {
    Box(modifier) {
        CanvasMobilePill(hazeState, isScrollable = true) {
            CanvasNodeShape.entries.forEach { shape ->
                MobilePillItem(label = shape.label(), isSelected = false, onClick = { onShapeSelected(shape) }) { color ->
                    ShapeIcon(shape = shape, tint = color)
                }
            }
        }
    }
}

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

private val CanvasTool.icon: DrawableResource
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

private val CanvasTool.iconSize: Dp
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

@Composable
private fun CanvasTool.label(): String = stringResource(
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

@Composable
fun CanvasToolbar(hazeState: HazeState, activeTool: CanvasTool?, onToolClick: (CanvasTool) -> Unit) {
    TopBarIconButtonGroup(
        items = CanvasTool.entries.map { tool ->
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

private data class StrokeColorChoice(val colorName: String?, val color: Color, val label: String)

@Composable
private fun strokeColorChoicesFor(tool: CanvasStrokeTool): List<StrokeColorChoice> {
    val isDarkTheme = LocalAppIsDark.current
    return when (tool) {
        CanvasStrokeTool.PEN, CanvasStrokeTool.LINE -> listOf(StrokeColorChoice(null, MaterialTheme.colorScheme.onSurface, stringResource(Res.string.canvas_default_ink))) +
            CanvasInkColor.entries.map { inkColor ->
                StrokeColorChoice(inkColor.storageName, inkColor.color, inkColor.label())
            }
        CanvasStrokeTool.HIGHLIGHTER -> {
            val yellow = HighlightColor.defaultColor
            listOf(StrokeColorChoice(null, yellow.backgroundFor(isDarkTheme), yellow.label())) +
                HighlighterColorsAfterYellow.map { highlightColor ->
                    StrokeColorChoice(highlightColor.storageName, highlightColor.backgroundFor(isDarkTheme), highlightColor.label())
                }
        }
    }
}

@Composable
private fun CanvasInkColor.label(): String = stringResource(
    when (this) {
        CanvasInkColor.RED -> Res.string.common_color_red
        CanvasInkColor.GREEN -> Res.string.common_color_green
        CanvasInkColor.BLUE -> Res.string.common_color_blue
        CanvasInkColor.ORANGE -> Res.string.common_color_orange
    }
)

@Composable
fun CanvasStrokeStylePanel(
    tool: CanvasStrokeTool,
    style: CanvasStrokeStyle,
    hazeState: HazeState,
    onStyleChange: (CanvasStrokeStyle) -> Unit,
    onInteractionFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    fun change(newStyle: CanvasStrokeStyle) {
        onStyleChange(newStyle)
        onInteractionFinished()
    }

    CanvasToolPanelSurface(hazeState = hazeState, modifier = modifier) {
        ToolPanelSection(stringResource(Res.string.canvas_stroke)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                strokeColorChoicesFor(tool).forEach { choice ->
                    ToolPanelColorSwatch(
                        color = choice.color,
                        label = choice.label,
                        isSelected = style.colorName == choice.colorName,
                        onClick = { change(style.copy(colorName = choice.colorName)) }
                    )
                }
            }
        }
        ToolPanelSection(stringResource(Res.string.canvas_stroke_width)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                tool.widthOptions.forEachIndexed { index, width ->
                    ToolPanelOptionButton(
                        label = stringResource(WidthOptionLabels[index]),
                        isSelected = style.width == width,
                        onClick = { change(style.copy(width = width)) }
                    ) { color -> WidthPreview(thickness = WidthPreviewThicknesses[index], color = color) }
                }
            }
        }
        ToolPanelSection(stringResource(Res.string.canvas_pressure)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolPanelOptionButton(
                    label = stringResource(Res.string.canvas_same_thickness),
                    isSelected = !style.usesPressure,
                    onClick = { change(style.copy(usesPressure = false)) }
                ) { color -> PressurePreview(usesPressure = false, color = color) }
                ToolPanelOptionButton(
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
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("0", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                Text("100", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ERASER_RADIUS_OPTIONS.forEachIndexed { index, option ->
                    ToolPanelOptionButton(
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
        fun named(storageName: String?): CanvasTextFont = entries.firstOrNull { it.storageName == storageName } ?: DEFAULT
    }
}

enum class CanvasTextAlignment(val storageName: String?, val label: StringResource, val icon: DrawableResource, val textAlign: TextAlign) {
    LEFT(null, Res.string.canvas_align_left, Res.drawable.textalign_left2, TextAlign.Start),
    CENTER("center", Res.string.canvas_align_center, Res.drawable.textalign_center2, TextAlign.Center),
    RIGHT("right", Res.string.canvas_align_right, Res.drawable.textalign_right2, TextAlign.End);

    companion object {
        fun named(storageName: String?): CanvasTextAlignment = entries.firstOrNull { it.storageName == storageName } ?: LEFT
    }
}

@Composable
private fun CanvasTextFont.label(): String = fontName ?: stringResource(Res.string.canvas_font_default)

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

private fun CanvasTextStyle.withFont(font: CanvasTextFont): CanvasTextStyle {
    val keepsWeight = font.hasMediumWeight || fontWeight != FontWeight.Medium.weight
    return copy(fontFamily = font.storageName, fontWeight = if (keepsWeight) fontWeight else FontWeight.Normal.weight)
}

private fun weightOptionsFor(style: CanvasTextStyle): List<Pair<Int, StringResource>> {
    val font = CanvasTextFont.named(style.fontFamily)
    return TextWeightOptions.filter { (weight, _) -> font.hasMediumWeight || weight != FontWeight.Medium.weight }
}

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
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                CanvasTextFont.entries.forEach { font ->
                    ToolPanelOptionButton(
                        label = font.label(),
                        isSelected = style.fontFamily == font.storageName,
                        onClick = { onStyleChange(style.withFont(font)) },
                        width = 32.dp
                    ) { color -> Text("Aa", color = color, fontFamily = font.fontFamily(), fontSize = 14.sp) }
                }
            }
        }
        ToolPanelSection(stringResource(Res.string.canvas_weight)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                weightOptionsFor(style).forEach { (weight, label) ->
                    ToolPanelOptionButton(
                        label = stringResource(label),
                        isSelected = style.fontWeight == weight,
                        onClick = { onStyleChange(style.copy(fontWeight = weight)) }
                    ) { color -> Text("Aa", color = color, fontWeight = FontWeight(weight), fontSize = 14.sp) }
                }
            }
        }
        ToolPanelSection(stringResource(Res.string.canvas_color)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
            }
        }
        ToolPanelSection(stringResource(Res.string.canvas_background)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ToolPanelColorSwatch(
                    color = null,
                    label = stringResource(Res.string.canvas_no_background),
                    isSelected = style.backgroundColor == null,
                    onClick = { onStyleChange(style.copy(backgroundColor = null)) }
                )
                TextBackgroundColors.forEach { highlightColor ->
                    ToolPanelColorSwatch(
                        color = highlightColor.backgroundFor(isDarkTheme),
                        label = highlightColor.label(),
                        isSelected = style.backgroundColor == highlightColor.storageName,
                        onClick = { onStyleChange(style.copy(backgroundColor = highlightColor.storageName)) }
                    )
                }
            }
        }
        ToolPanelSection(stringResource(Res.string.canvas_size)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextSizeOptions.forEachIndexed { index, (size, label) ->
                    ToolPanelOptionButton(
                        label = stringResource(label),
                        isSelected = style.fontSize == size,
                        onClick = { onStyleChange(style.copy(fontSize = size)) }
                    ) { color -> Text("A", color = color, fontSize = TextSizePreviewSizes[index]) }
                }
            }
        }
        ToolPanelSection(stringResource(Res.string.canvas_align)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CanvasTextAlignment.entries.forEach { alignment ->
                    ToolPanelOptionButton(
                        label = stringResource(alignment.label),
                        isSelected = style.textAlign == alignment.storageName,
                        onClick = { onStyleChange(style.copy(textAlign = alignment.storageName)) }
                    ) { color -> Icon(painterResource(alignment.icon), contentDescription = null, tint = color, modifier = Modifier.size(18.dp)) }
                }
            }
        }
    }
}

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
            .width(ToolPanelWidth)
            .emberrBorder(ToolPanelShape)
            .customEmberrShadow(ToolPanelShape)
            .clip(ToolPanelShape)
            .emberrBlur(hazeState, EmberrBlur.Regular)
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(sectionSpacing)
        ) {
            content()
        }
    }
}

@Composable
private fun ToolPanelSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
        )
        content()
    }
}

@Composable
private fun ToolPanelColorSwatch(color: Color?, label: String, isSelected: Boolean, onClick: () -> Unit) {
    val emptySwatchSlashColor = MaterialTheme.colorScheme.outline
    Box(
        modifier = Modifier
            .size(28.dp)
            .border(width = 2.dp, color = if (isSelected) CanvasSelectionColor else Color.Transparent, shape = ToolPanelSwatchRingShape)
            .padding(3.dp)
            .clip(ToolPanelSwatchShape)
            .background(color ?: Color.Transparent)
            .then(
                if (color == null) Modifier.drawBehind { drawEmptySwatchSlash(emptySwatchSlashColor) } else Modifier
            )
            .border(width = 0.5.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), shape = ToolPanelSwatchShape)
            .focusProperties { canFocus = false }
            .clickable(onClick = onClick)
            .semantics { contentDescription = label }
    )
}

@Composable
private fun ToolPanelOptionButton(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    width: Dp = 44.dp,
    content: @Composable (Color) -> Unit
) {
    val tint = MaterialTheme.colorScheme.primary
    val contentColor = if (isSelected) tint else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
    IconTooltip(text = label) {
        Box(
            modifier = Modifier
                .size(width = width, height = 36.dp)
                .clip(ToolPanelOptionShape)
                .background(if (isSelected) tint.copy(alpha = 0.15f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                .focusProperties { canFocus = false }
                .clickable(onClick = onClick)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center
        ) {
            content(contentColor)
        }
    }
}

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

enum class CanvasStrokeSettingsCategory(val label: StringResource) {
    STROKE(Res.string.canvas_stroke),
    WIDTH(Res.string.canvas_stroke_width),
    PRESSURE(Res.string.canvas_pressure),
    OPACITY(Res.string.canvas_opacity)
}

enum class CanvasTextSettingsCategory(val label: StringResource) {
    FONT(Res.string.canvas_font),
    WEIGHT(Res.string.canvas_weight),
    COLOR(Res.string.canvas_color),
    BACKGROUND(Res.string.canvas_background),
    SIZE(Res.string.canvas_size),
    ALIGN(Res.string.canvas_align)
}

@Composable
fun CanvasMobileStrokeSettings(
    tool: CanvasStrokeTool,
    style: CanvasStrokeStyle,
    openCategory: CanvasStrokeSettingsCategory?,
    hazeState: HazeState,
    onCategoryClick: (CanvasStrokeSettingsCategory) -> Unit,
    onStyleChange: (CanvasStrokeStyle) -> Unit,
    modifier: Modifier = Modifier
) {
    val colorChoices = strokeColorChoicesFor(tool)
    val currentColor = (colorChoices.firstOrNull { it.colorName == style.colorName } ?: colorChoices.first()).color
    val widthOptions = tool.widthOptions
    val selectedWidthIndex = widthOptions.indexOf(style.width).coerceAtLeast(0)

    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when (openCategory) {
            CanvasStrokeSettingsCategory.STROKE -> CanvasMobilePill(hazeState) {
                colorChoices.forEach { choice ->
                    MobileColorOption(
                        color = choice.color,
                        label = choice.label,
                        isSelected = style.colorName == choice.colorName,
                        onClick = { onStyleChange(style.copy(colorName = choice.colorName)) }
                    )
                }
            }
            CanvasStrokeSettingsCategory.WIDTH -> CanvasMobilePill(hazeState) {
                widthOptions.forEachIndexed { index, width ->
                    MobilePillItem(
                        label = stringResource(WidthOptionLabels[index]),
                        isSelected = style.width == width,
                        onClick = { onStyleChange(style.copy(width = width)) }
                    ) { color -> WidthPreview(thickness = WidthPreviewThicknesses[index], color = color) }
                }
            }
            CanvasStrokeSettingsCategory.PRESSURE -> CanvasMobilePill(hazeState) {
                MobilePillItem(
                    label = stringResource(Res.string.canvas_same_thickness),
                    isSelected = !style.usesPressure,
                    onClick = { onStyleChange(style.copy(usesPressure = false)) }
                ) { color -> PressurePreview(usesPressure = false, color = color) }
                MobilePillItem(
                    label = stringResource(Res.string.canvas_follow_pressure),
                    isSelected = style.usesPressure,
                    onClick = { onStyleChange(style.copy(usesPressure = true)) }
                ) { color -> PressurePreview(usesPressure = true, color = color) }
            }
            CanvasStrokeSettingsCategory.OPACITY -> CanvasMobilePill(hazeState) {
                EmberrSlider(
                    value = style.opacity,
                    onValueChange = { opacity -> onStyleChange(style.copy(opacity = opacity)) },
                    modifier = Modifier.width(MobileOpacitySliderWidth).padding(start = 8.dp)
                )
                Text(
                    text = stringResource(Res.string.common_percent_value, (style.opacity * 100).roundToInt()),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.width(44.dp).padding(start = 8.dp)
                )
            }
            null -> Unit
        }

        CanvasMobilePill(hazeState) {
            CanvasStrokeSettingsCategory.entries.forEach { category ->
                MobilePillItem(
                    label = stringResource(category.label),
                    isSelected = openCategory == category,
                    onClick = { onCategoryClick(category) }
                ) { color ->
                    when (category) {
                        CanvasStrokeSettingsCategory.STROKE -> SettingsColorDot(color = currentColor)
                        CanvasStrokeSettingsCategory.WIDTH -> WidthPreview(thickness = WidthPreviewThicknesses[selectedWidthIndex], color = color)
                        CanvasStrokeSettingsCategory.PRESSURE -> PressurePreview(usesPressure = style.usesPressure, color = color)
                        CanvasStrokeSettingsCategory.OPACITY -> Box(
                            Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(color.copy(alpha = style.opacity))
                                .border(width = 1.5.dp, color = color, shape = CircleShape)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CanvasMobileEraserSettings(
    radius: Float,
    hazeState: HazeState,
    onRadiusChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier) {
        CanvasMobilePill(hazeState) {
            ERASER_RADIUS_OPTIONS.forEachIndexed { index, option ->
                MobilePillItem(
                    label = stringResource(EraserSizeLabels[index]),
                    isSelected = radius == option,
                    onClick = { onRadiusChange(option) }
                ) { color ->
                    Canvas(Modifier.size(18.dp)) {
                        drawCircle(color = color, radius = EraserPreviewRadii[index].toPx(), style = Stroke(width = 1.5.dp.toPx()))
                    }
                }
            }
        }
    }
}

@Composable
fun CanvasMobileTextSettings(
    style: CanvasTextStyle,
    openCategory: CanvasTextSettingsCategory?,
    hazeState: HazeState,
    onCategoryClick: (CanvasTextSettingsCategory) -> Unit,
    onStyleChange: (CanvasTextStyle) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDarkTheme = LocalAppIsDark.current
    val currentFont = CanvasTextFont.named(style.fontFamily)
    val textColorChoices = strokeColorChoicesFor(CanvasStrokeTool.PEN)
    val currentTextColor = (textColorChoices.firstOrNull { it.colorName == style.textColor } ?: textColorChoices.first()).color
    val currentBackground = TextBackgroundColors.firstOrNull { it.storageName == style.backgroundColor }?.backgroundFor(isDarkTheme)
    val selectedSizeIndex = TextSizeOptions.indexOfFirst { (size, _) -> size == style.fontSize }.coerceAtLeast(0)

    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when (openCategory) {
            CanvasTextSettingsCategory.FONT -> CanvasMobilePill(hazeState) {
                CanvasTextFont.entries.forEach { font ->
                    MobilePillItem(
                        label = font.label(),
                        isSelected = style.fontFamily == font.storageName,
                        onClick = { onStyleChange(style.withFont(font)) }
                    ) { color -> Text("Aa", color = color, fontFamily = font.fontFamily(), fontSize = 14.sp) }
                }
            }
            CanvasTextSettingsCategory.WEIGHT -> CanvasMobilePill(hazeState) {
                weightOptionsFor(style).forEach { (weight, label) ->
                    MobilePillItem(
                        label = stringResource(label),
                        isSelected = style.fontWeight == weight,
                        onClick = { onStyleChange(style.copy(fontWeight = weight)) }
                    ) { color -> Text("Aa", color = color, fontFamily = currentFont.fontFamily(), fontWeight = FontWeight(weight), fontSize = 14.sp) }
                }
            }
            CanvasTextSettingsCategory.COLOR -> CanvasMobilePill(hazeState) {
                textColorChoices.forEach { choice ->
                    MobileColorOption(
                        color = choice.color,
                        label = choice.label,
                        isSelected = style.textColor == choice.colorName,
                        onClick = { onStyleChange(style.copy(textColor = choice.colorName)) }
                    )
                }
            }
            CanvasTextSettingsCategory.BACKGROUND -> CanvasMobilePill(hazeState) {
                MobileColorOption(
                    color = null,
                    label = stringResource(Res.string.canvas_no_background),
                    isSelected = style.backgroundColor == null,
                    onClick = { onStyleChange(style.copy(backgroundColor = null)) }
                )
                TextBackgroundColors.forEach { highlightColor ->
                    MobileColorOption(
                        color = highlightColor.backgroundFor(isDarkTheme),
                        label = highlightColor.label(),
                        isSelected = style.backgroundColor == highlightColor.storageName,
                        onClick = { onStyleChange(style.copy(backgroundColor = highlightColor.storageName)) }
                    )
                }
            }
            CanvasTextSettingsCategory.SIZE -> CanvasMobilePill(hazeState) {
                TextSizeOptions.forEachIndexed { index, (size, label) ->
                    MobilePillItem(
                        label = stringResource(label),
                        isSelected = style.fontSize == size,
                        onClick = { onStyleChange(style.copy(fontSize = size)) }
                    ) { color -> Text("A", color = color, fontSize = TextSizePreviewSizes[index]) }
                }
            }
            CanvasTextSettingsCategory.ALIGN -> CanvasMobilePill(hazeState) {
                CanvasTextAlignment.entries.forEach { alignment ->
                    MobilePillItem(
                        label = stringResource(alignment.label),
                        isSelected = style.textAlign == alignment.storageName,
                        onClick = { onStyleChange(style.copy(textAlign = alignment.storageName)) }
                    ) { color -> Icon(painterResource(alignment.icon), contentDescription = null, tint = color, modifier = Modifier.size(18.dp)) }
                }
            }
            null -> Unit
        }

        CanvasMobilePill(hazeState) {
            CanvasTextSettingsCategory.entries.forEach { category ->
                MobilePillItem(
                    label = stringResource(category.label),
                    isSelected = openCategory == category,
                    onClick = { onCategoryClick(category) }
                ) { color ->
                    when (category) {
                        CanvasTextSettingsCategory.FONT -> Text("Aa", color = color, fontFamily = currentFont.fontFamily(), fontSize = 14.sp)
                        CanvasTextSettingsCategory.WEIGHT -> Text("B", color = color, fontWeight = FontWeight(style.fontWeight), fontSize = 15.sp)
                        CanvasTextSettingsCategory.COLOR -> SettingsColorDot(color = currentTextColor)
                        CanvasTextSettingsCategory.BACKGROUND -> SettingsColorDot(color = currentBackground)
                        CanvasTextSettingsCategory.SIZE -> Text("A", color = color, fontSize = TextSizePreviewSizes[selectedSizeIndex])
                        CanvasTextSettingsCategory.ALIGN -> Icon(
                            painterResource(CanvasTextAlignment.named(style.textAlign).icon),
                            contentDescription = null,
                            tint = color,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsColorDot(color: Color?) {
    val emptySlashColor = MaterialTheme.colorScheme.outline
    Box(
        Modifier
            .size(18.dp)
            .clip(CircleShape)
            .background(color ?: Color.Transparent)
            .then(if (color == null) Modifier.drawBehind { drawEmptySwatchSlash(emptySlashColor) } else Modifier)
            .border(width = 0.5.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), shape = CircleShape)
    )
}

private fun DrawScope.drawEmptySwatchSlash(color: Color) {
    drawLine(color, Offset(size.width, 0f), Offset(0f, size.height), strokeWidth = 1.5.dp.toPx())
}

@Composable
private fun CanvasMobilePill(hazeState: HazeState, isScrollable: Boolean = false, content: @Composable RowScope.() -> Unit) {
    Surface(
        shape = CircleShape,
        color = Color.Transparent,
        modifier = Modifier
            .height(44.dp)
            .emberrBorder(CircleShape)
            .customEmberrShadow(CircleShape)
            .clip(CircleShape)
            .emberrBlur(hazeState, EmberrBlur.Regular)
    ) {
        Row(
            modifier = Modifier
                .then(if (isScrollable) Modifier.horizontalScroll(rememberScrollState()) else Modifier)
                .padding(horizontal = MobilePillHorizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(MobilePillItemSpacing),
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

@Composable
private fun MobilePillItem(label: String, isSelected: Boolean, onClick: () -> Unit, content: @Composable (Color) -> Unit) {
    val tint = MaterialTheme.colorScheme.primary
    IconTooltip(text = label, position = IconTooltipPosition.Above) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = NoRippleIndicationNodeFactory,
                    onClick = onClick
                )
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center
        ) {
            if (isSelected) {
                Box(Modifier.requiredSize(width = MobilePillSelectedBackgroundWidth, height = 36.dp).background(MaterialTheme.colorScheme.surface, CircleShape))
            }
            content(tint)
        }
    }
}

@Composable
private fun MobileColorOption(color: Color?, label: String, isSelected: Boolean, onClick: () -> Unit) {
    val emptySlashColor = MaterialTheme.colorScheme.outline
    Box(
        modifier = Modifier
            .size(44.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = NoRippleIndicationNodeFactory,
                onClick = onClick
            )
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(32.dp)
                .border(width = 2.dp, color = if (isSelected) CanvasSelectionColor else Color.Transparent, shape = CircleShape)
                .padding(4.dp)
                .clip(CircleShape)
                .background(color ?: Color.Transparent)
                .then(if (color == null) Modifier.drawBehind { drawEmptySwatchSlash(emptySlashColor) } else Modifier)
                .border(width = 0.5.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), shape = CircleShape)
        )
    }
}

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
                CanvasLineStyle.entries.chunked(3).forEach { rowOfStyles ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowOfStyles.forEach { style ->
                            ToolPanelOptionButton(
                                label = style.label(),
                                isSelected = selectedStyle == style,
                                onClick = { onStyleChange(style) }
                            ) { color -> LinePreview(style = style, color = color) }
                        }
                    }
                }
            }
        }
        ToolPanelSection(stringResource(Res.string.canvas_stroke)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                strokeColorChoicesFor(CanvasStrokeTool.LINE).forEach { choice ->
                    ToolPanelColorSwatch(
                        color = choice.color,
                        label = choice.label,
                        isSelected = strokeStyle.colorName == choice.colorName,
                        onClick = { onStrokeStyleChange(strokeStyle.copy(colorName = choice.colorName)) }
                    )
                }
            }
        }
        ToolPanelSection(stringResource(Res.string.canvas_stroke_width)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CanvasStrokeTool.LINE.widthOptions.forEachIndexed { index, width ->
                    ToolPanelOptionButton(
                        label = stringResource(WidthOptionLabels[index]),
                        isSelected = strokeStyle.width == width,
                        onClick = { onStrokeStyleChange(strokeStyle.copy(width = width)) }
                    ) { color -> WidthPreview(thickness = WidthPreviewThicknesses[index], color = color) }
                }
            }
        }
    }
}

enum class CanvasLineSettingsCategory(val label: StringResource) {
    STYLE(Res.string.canvas_line_style),
    STROKE(Res.string.canvas_stroke),
    WIDTH(Res.string.canvas_stroke_width)
}

@Composable
fun CanvasMobileLineSettings(
    selectedStyle: CanvasLineStyle,
    strokeStyle: CanvasStrokeStyle,
    openCategory: CanvasLineSettingsCategory?,
    hazeState: HazeState,
    onCategoryClick: (CanvasLineSettingsCategory) -> Unit,
    onStyleChange: (CanvasLineStyle) -> Unit,
    onStrokeStyleChange: (CanvasStrokeStyle) -> Unit,
    modifier: Modifier = Modifier
) {
    val colorChoices = strokeColorChoicesFor(CanvasStrokeTool.LINE)
    val currentColor = (colorChoices.firstOrNull { it.colorName == strokeStyle.colorName } ?: colorChoices.first()).color
    val widthOptions = CanvasStrokeTool.LINE.widthOptions
    val selectedWidthIndex = widthOptions.indexOf(strokeStyle.width).coerceAtLeast(0)

    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when (openCategory) {
            CanvasLineSettingsCategory.STYLE -> CanvasMobilePill(hazeState) {
                CanvasLineStyle.entries.forEach { style ->
                    MobilePillItem(
                        label = style.label(),
                        isSelected = selectedStyle == style,
                        onClick = { onStyleChange(style) }
                    ) { color -> LinePreview(style = style, color = color) }
                }
            }
            CanvasLineSettingsCategory.STROKE -> CanvasMobilePill(hazeState) {
                colorChoices.forEach { choice ->
                    MobileColorOption(
                        color = choice.color,
                        label = choice.label,
                        isSelected = strokeStyle.colorName == choice.colorName,
                        onClick = { onStrokeStyleChange(strokeStyle.copy(colorName = choice.colorName)) }
                    )
                }
            }
            CanvasLineSettingsCategory.WIDTH -> CanvasMobilePill(hazeState) {
                widthOptions.forEachIndexed { index, width ->
                    MobilePillItem(
                        label = stringResource(WidthOptionLabels[index]),
                        isSelected = strokeStyle.width == width,
                        onClick = { onStrokeStyleChange(strokeStyle.copy(width = width)) }
                    ) { color -> WidthPreview(thickness = WidthPreviewThicknesses[index], color = color) }
                }
            }
            null -> Unit
        }

        CanvasMobilePill(hazeState) {
            CanvasLineSettingsCategory.entries.forEach { category ->
                MobilePillItem(
                    label = stringResource(category.label),
                    isSelected = openCategory == category,
                    onClick = { onCategoryClick(category) }
                ) { color ->
                    when (category) {
                        CanvasLineSettingsCategory.STYLE -> LinePreview(style = selectedStyle, color = color)
                        CanvasLineSettingsCategory.STROKE -> SettingsColorDot(color = currentColor)
                        CanvasLineSettingsCategory.WIDTH -> WidthPreview(thickness = WidthPreviewThicknesses[selectedWidthIndex], color = color)
                    }
                }
            }
        }
    }
}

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

@Composable
private fun CanvasRenamePopup(
    loadCurrentTitle: suspend () -> String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var titleInput by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { titleInput = loadCurrentTitle() }
    val submit = { if (titleInput.isNotBlank()) onConfirm(titleInput.trim()) }

    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(
            text = stringResource(Res.string.canvas_rename_canvas),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(bottom = 18.dp)
        )
        EmberrTextField(
            value = titleInput,
            onValueChange = { titleInput = it },
            placeholder = stringResource(Res.string.canvas_title_placeholder),
            modifier = Modifier.fillMaxWidth(),
            onSubmit = submit
        )
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EmberrButtonSecondary(text = stringResource(Res.string.common_cancel), onClick = onDismiss, modifier = Modifier.weight(1f))
            EmberrButtonPrimary(text = stringResource(Res.string.common_save), onClick = submit, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
fun CanvasSelectionPill(
    boxTopCenterOnScreen: Offset,
    currentColorName: String?,
    onDelete: () -> Unit,
    onColorSelected: (String?) -> Unit,
    showsColorOption: Boolean = true
) {
    var showPalette by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.selectionPillAbove(boxTopCenterOnScreen, MaterialTheme.colorScheme.surface),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SelectionPillButton(painterResource(Res.drawable.trash), stringResource(Res.string.canvas_delete_box), onDelete)
        if (showsColorOption) {
            Box {
                SelectionPillButton(painterResource(Res.drawable.palette), stringResource(Res.string.canvas_box_color)) { showPalette = true }
                EmberrDesktopMenu(expanded = showPalette, onDismissRequest = { showPalette = false }) {
                    CanvasColorPalette(
                        swatches = (listOf<String?>(null) + HighlightColor.entries.map { it.storageName }).map { colorName ->
                            colorName to canvasNodeBackgroundFor(colorName)
                        },
                        currentColorName = currentColorName,
                        onColorSelected = { colorName ->
                            onColorSelected(colorName)
                            showPalette = false
                        }
                    )
                }
            }
        }
    }
}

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
    var showsLinePatterns by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.selectionPillAbove(anchorOnScreen, MaterialTheme.colorScheme.surface),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SelectionPillButton(painterResource(Res.drawable.trash), stringResource(Res.string.canvas_delete_arrow), onDelete)
        Box {
            SelectionPillButton(painterResource(Res.drawable.palette), stringResource(Res.string.canvas_arrow_color)) { showsColors = true }
            EmberrDesktopMenu(expanded = showsColors, onDismissRequest = { showsColors = false }) {
                CanvasColorPalette(
                    swatches = strokeColorChoicesFor(CanvasStrokeTool.LINE).map { choice -> choice.colorName to choice.color },
                    currentColorName = currentColorName,
                    onColorSelected = { colorName ->
                        onColorSelected(colorName)
                        showsColors = false
                    }
                )
            }
        }
        Box {
            SelectionPillButton(painterResource(Res.drawable.line_tool), stringResource(Res.string.canvas_line_style)) { showsLinePatterns = true }
            EmberrDesktopMenu(expanded = showsLinePatterns, onDismissRequest = { showsLinePatterns = false }) {
                Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

private val ArrowLinePatterns = listOf(null, LINE_PATTERN_DASHED, LINE_PATTERN_DOTTED, LINE_PATTERN_DASH_DOT)

@Composable
private fun arrowLinePatternLabel(linePattern: String?): String = stringResource(
    when (linePattern) {
        LINE_PATTERN_DASHED -> Res.string.canvas_line_dashed_line
        LINE_PATTERN_DOTTED -> Res.string.canvas_line_dotted_line
        LINE_PATTERN_DASH_DOT -> Res.string.canvas_line_dash_dot_line
        else -> Res.string.canvas_line_solid_line
    }
)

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
    .padding(4.dp)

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
        Text(stringResource(Res.string.canvas_paste_image), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

private val AddingImageCardShape = RoundedCornerShape(16.dp)
private const val ADDING_IMAGE_SCRIM_ALPHA = 0.32f

private object WindowTopLeftPositionProvider : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset = IntOffset.Zero
}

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
                Text(stringResource(Res.string.canvas_adding_image), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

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

@Composable
private fun CanvasColorPalette(swatches: List<Pair<String?, Color>>, currentColorName: String?, onColorSelected: (String?) -> Unit) {
    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        swatches.chunked(PALETTE_SWATCHES_PER_ROW).forEach { rowOfSwatches ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowOfSwatches.forEach { (colorName, swatchColor) ->
                    val isCurrent = colorName == currentColorName
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(swatchColor)
                            .border(
                                width = if (isCurrent) 2.dp else 0.5.dp,
                                color = if (isCurrent) CanvasSelectionColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                shape = CircleShape
                            )
                            .clickable { onColorSelected(colorName) }
                    )
                }
            }
        }
    }
}

data class CanvasMenuOption(
    val label: StringResource,
    val icon: DrawableResource,
    val isDestructive: Boolean = false,
    val onClick: () -> Unit
)

@Composable
fun CanvasContextMenu(
    anchorOnScreen: Offset,
    options: List<CanvasMenuOption>,
    onDismiss: () -> Unit
) {
    Box(Modifier.offset { IntOffset(anchorOnScreen.x.roundToInt(), anchorOnScreen.y.roundToInt()) }) {
        EmberrDesktopMenu(expanded = options.isNotEmpty(), onDismissRequest = onDismiss) {
            Column(Modifier.width(200.dp).padding(vertical = 4.dp)) {
                options.forEach { option ->
                    DesktopMenuItem(painterResource(option.icon), stringResource(option.label), isDestructive = option.isDestructive) {
                        option.onClick()
                        onDismiss()
                    }
                }
            }
        }
    }
}
