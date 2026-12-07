package com.emberr.presentation.shared.editor.blockViews

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.IconTooltip
import com.emberr.presentation.shared.components.EmberrMenuIcon
import com.emberr.presentation.shared.components.ColumnWidthSlider
import com.emberr.presentation.shared.components.SelectedCellOutlineWidth
import com.emberr.presentation.shared.components.rememberSheetSlot
import com.emberr.presentation.shared.components.EmberrMobileMenuDivider
import com.emberr.domain.model.InlineSpan
import com.emberr.domain.model.TableBlock
import com.emberr.domain.model.TableCellContentType
import com.emberr.domain.model.TableCellStyle
import com.emberr.domain.model.TextAlignment
import com.emberr.domain.table.DeviceTableLayoutStore
import com.emberr.domain.table.effectiveColumnIds
import com.emberr.domain.table.effectiveRowIds
import com.emberr.domain.table.newTableLineId
import com.emberr.domain.table.withSwapped
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.EmberrMobileMenu
import com.emberr.presentation.shared.components.EmberrMobileMenuOption
import com.emberr.presentation.shared.components.EmberrMobileSubmenuOption
import com.emberr.presentation.shared.components.MobileMenuAnchor
import com.emberr.presentation.shared.components.mobileMenuArea
import com.emberr.presentation.shared.components.mobileMenuTrigger
import com.emberr.presentation.shared.components.rememberMobileMenuAnchor
import com.emberr.presentation.shared.components.wholePixelWidth
import com.emberr.presentation.shared.components.drawEdgesInside
import com.emberr.presentation.shared.components.drawTopAndSidesOutside
import com.emberr.presentation.shared.components.wholePixelLineWidth
import com.emberr.presentation.shared.components.EmberrCustomColorSwatch
import com.emberr.presentation.shared.components.EmberrDesktopMenu
import com.emberr.presentation.shared.components.hexOfColor
import com.emberr.presentation.shared.components.readableTextColorOn
import com.emberr.presentation.shared.components.EmberrHorizontalScrollbar
import com.emberr.presentation.shared.components.LocalShowsSubmenuChevron
import com.emberr.presentation.shared.components.MenuAtTap
import com.emberr.presentation.shared.components.horizontalScrollFromBackAndForwardButtons
import com.emberr.presentation.shared.components.menuTapAnchor
import com.emberr.presentation.shared.components.rememberKeyboardHandoff
import com.emberr.presentation.shared.components.rememberMenuTapAnchor
import com.emberr.presentation.shared.editor.GlobalEditorState
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseAlignmentOptions
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenu
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuLayer
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuOption
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuSectionDivider
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuSectionLabel
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseOptionIcon
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseStyleColorChoices
import com.emberr.presentation.shared.editor.blockViews.database.databaseBackgroundColorNamed
import com.emberr.presentation.shared.editor.blockViews.database.databaseTextColorNamed
import com.emberr.presentation.shared.editor.components.DesktopCursor
import com.emberr.presentation.shared.editor.components.desktopPointerCursor
import com.emberr.presentation.shared.editor.formatting.formatForShortcut
import com.emberr.presentation.shared.editor.links.HoveredLink
import com.emberr.presentation.shared.editor.links.LinkContextMenu
import com.emberr.presentation.shared.editor.links.LinkHoverCard
import com.emberr.presentation.shared.editor.links.WebLinkVisualTransformation
import com.emberr.presentation.shared.editor.links.hoveredLinkAt
import com.emberr.presentation.shared.editor.links.linkHover
import com.emberr.presentation.shared.editor.links.openLinksOnPress
import com.emberr.presentation.shared.editor.links.rememberLinkHoverState
import com.emberr.presentation.shared.editor.links.rememberWebLinkActions
import com.emberr.presentation.shared.editor.text.ScrollOnlyWhenHiddenBringIntoViewSpec
import com.emberr.presentation.shared.editor.text.TapToCursorPosition
import com.emberr.ui.theme.HighlightColor
import com.emberr.ui.theme.LocalAppIsDark
import com.emberr.ui.theme.LocalAutomaticLinksEnabled
import com.emberr.ui.theme.tableGridLineColor
import com.emberr.presentation.shared.components.orHighContrastLine
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.arrow_down
import emberr.shared.generated.resources.arrow_left
import emberr.shared.generated.resources.arrow_right
import emberr.shared.generated.resources.arrow_up
import emberr.shared.generated.resources.chevron_right
import emberr.shared.generated.resources.code
import emberr.shared.generated.resources.format_bold
import emberr.shared.generated.resources.italic
import emberr.shared.generated.resources.link
import emberr.shared.generated.resources.mail
import emberr.shared.generated.resources.move_left
import emberr.shared.generated.resources.move_right
import emberr.shared.generated.resources.move_down
import emberr.shared.generated.resources.move_up
import emberr.shared.generated.resources.palette
import emberr.shared.generated.resources.phone
import emberr.shared.generated.resources.plus
import emberr.shared.generated.resources.text_x
import emberr.shared.generated.resources.trash
import emberr.shared.generated.resources.underline
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.koin.compose.koinInject
import kotlin.time.Duration.Companion.milliseconds
import org.jetbrains.compose.resources.stringResource
import emberr.shared.generated.resources.editor_block_code
import emberr.shared.generated.resources.editor_format_bold
import emberr.shared.generated.resources.editor_format_italic
import emberr.shared.generated.resources.editor_format_strikethrough
import emberr.shared.generated.resources.editor_format_underline
import emberr.shared.generated.resources.editor_slash_section_alignment
import emberr.shared.generated.resources.editor_table_add_column
import emberr.shared.generated.resources.editor_table_add_row
import emberr.shared.generated.resources.editor_table_background_color
import emberr.shared.generated.resources.editor_table_cell_actions
import emberr.shared.generated.resources.editor_table_column_width
import emberr.shared.generated.resources.editor_table_content_email
import emberr.shared.generated.resources.editor_table_content_link
import emberr.shared.generated.resources.editor_table_content_phone
import emberr.shared.generated.resources.editor_table_content_type
import emberr.shared.generated.resources.editor_table_delete_column
import emberr.shared.generated.resources.editor_table_delete_row
import emberr.shared.generated.resources.editor_table_delete_table
import emberr.shared.generated.resources.editor_table_format
import emberr.shared.generated.resources.editor_table_insert_column_left
import emberr.shared.generated.resources.editor_table_insert_column_right
import emberr.shared.generated.resources.editor_table_insert_row_above
import emberr.shared.generated.resources.editor_table_insert_row_below
import emberr.shared.generated.resources.editor_table_move_column_left
import emberr.shared.generated.resources.editor_table_move_column_right
import emberr.shared.generated.resources.editor_table_move_row_down
import emberr.shared.generated.resources.editor_table_move_row_up
import emberr.shared.generated.resources.editor_table_new_row
import emberr.shared.generated.resources.editor_table_reset_style
import emberr.shared.generated.resources.editor_table_insert
import emberr.shared.generated.resources.editor_table_move
import emberr.shared.generated.resources.editor_table_style
import emberr.shared.generated.resources.editor_table_style_cell
import emberr.shared.generated.resources.editor_table_style_column
import emberr.shared.generated.resources.editor_table_style_row
import emberr.shared.generated.resources.editor_table_text_color
import com.emberr.ui.theme.paperGrainIgnoresScrollInside

private const val DefaultColumnWidth = 140
private val CellMinHeight = 44.dp
private val CellHorizontalPadding = 12.dp
private val CellVerticalPadding = 9.dp
private val GutterSize = 44.dp
private val SidePadding = 18.dp
private val MenuMinWidth = 240.dp
private val MenuMaxWidth = 300.dp
private val TableLineWidth = 0.8.dp

private val MenuRowInset: Dp
    get() = if (isDesktopPlatform) 8.dp else 0.dp

private val MenuRowInnerPadding: Dp
    get() = if (isDesktopPlatform) 12.dp else 0.dp

private val MenuTextInset: Dp
    get() = if (isDesktopPlatform) 20.dp else 0.dp

private fun String.toColorOrNull(): Color? = try {
    Color(this.removePrefix("#").toLong(16) or 0xFF000000)
} catch (_: Exception) {
    null
}


private fun Modifier.tableOutline(color: Color): Modifier = drawBehind {
    drawTopAndSidesOutside(color, wholePixelLineWidth(TableLineWidth))
}

private enum class TableStyleScope { CELL, ROW, COLUMN }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TableBlockView(
    block: TableBlock,
    inSelectionMode: Boolean,
    onDelete: () -> Unit,
    onUpdateTable: (rows: List<List<String>>) -> Unit,
    onChangeTableShape: (rows: List<List<String>>, rowIds: List<String>, columnIds: List<String>) -> Unit,
    onUpdateTableStyle: (
        cellStyles: Map<String, TableCellStyle>,
        rowStyles: Map<String, TableCellStyle>,
        columnStyles: Map<String, TableCellStyle>
    ) -> Unit,
    onFormatSelectedText: (String) -> Unit = {}
) {
    val rows = block.rows
    val columnCount = rows.firstOrNull()?.size ?: 0
    val borderColor = tableGridLineColor
    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    val keyboardHandoff = rememberKeyboardHandoff()

    var activeRowIndex by remember { mutableStateOf(-1) }
    var activeColIndex by remember { mutableStateOf(-1) }
    var showCellActions by remember { mutableStateOf(false) }
    val styleSheet = rememberSheetSlot<TableStyleScope>()
    var lastMenuCellKey by remember { mutableStateOf<String?>(null) }

    fun closeMenu() {
        showCellActions = false
        activeRowIndex = -1
        activeColIndex = -1
    }

    fun openCellActions(rowIndex: Int, colIndex: Int) {
        activeRowIndex = rowIndex
        activeColIndex = colIndex
        lastMenuCellKey = cellMenuKey(block.effectiveRowIds().getOrNull(rowIndex), block.effectiveColumnIds().getOrNull(colIndex))
        if (isDesktopPlatform) keyboardHandoff.run { showCellActions = true } else showCellActions = true
    }

    fun updateCell(rowIndex: Int, colIndex: Int, newValue: String) {
        onUpdateTable(
            rows.mapIndexed { r, row ->
                if (r != rowIndex) row else row.mapIndexed { c, cell -> if (c == colIndex) newValue else cell }
            }
        )
    }

    val rowIds = block.effectiveRowIds()
    val columnIds = block.effectiveColumnIds()

    fun addRow() = onChangeTableShape(rows + listOf(List(columnCount) { "" }), rowIds + newTableLineId(), columnIds)
    fun addColumn() {
        onChangeTableShape(rows.map { it + "" }, rowIds, columnIds + newTableLineId())
        coroutineScope.launch {
            delay(150.milliseconds)
            scrollState.animateScrollTo(scrollState.maxValue)
        }
    }
    fun insertRowAt(index: Int) = onChangeTableShape(
        rows.toMutableList().apply { add(index, List(columnCount) { "" }) },
        rowIds.toMutableList().apply { add(index, newTableLineId()) },
        columnIds
    )
    fun insertColumnAt(index: Int) = onChangeTableShape(
        rows.map { row -> row.toMutableList().apply { add(index, "") } },
        rowIds,
        columnIds.toMutableList().apply { add(index, newTableLineId()) }
    )

    fun deleteRowAt(index: Int) {
        if (rows.size <= 1) return
        onChangeTableShape(
            rows.filterIndexed { i, _ -> i != index },
            rowIds.filterIndexed { i, _ -> i != index },
            columnIds
        )
    }

    fun deleteColumnAt(index: Int) {
        if (columnCount <= 1) return
        onChangeTableShape(
            rows.map { row -> row.filterIndexed { i, _ -> i != index } },
            rowIds,
            columnIds.filterIndexed { i, _ -> i != index }
        )
    }

    val tableLayoutStore = koinInject<DeviceTableLayoutStore>()
    val deviceLayout = rememberDeviceTableLayout(block.id)

    // Overrides the saved widths while a drag is in progress, so the column resizes instantly
    // on every pointer delta. Re-keyed (and thus cleared) whenever the saved widths change -
    // i.e. once this same drag's own onDragStopped commit lands, or a sync update arrives.
    val liveColumnWidths = remember(block.columnWidths, deviceLayout.columnWidths) { mutableStateMapOf<Int, Int>() }

    fun columnWidthFor(colIndex: Int): Int =
        liveColumnWidths[colIndex]
            ?: deviceLayout.columnWidths[columnIds.getOrNull(colIndex)]
            ?: deviceLayout.columnWidths["$colIndex"]
            ?: block.columnWidths["$colIndex"]
            ?: DefaultColumnWidth

    fun saveColumnWidth(colIndex: Int, width: Int) {
        tableLayoutStore.setColumnWidth(block.id, columnIds.getOrNull(colIndex) ?: "$colIndex", width.coerceIn(40, 600))
    }

    fun moveRow(index: Int, targetIndex: Int) {
        if (targetIndex !in rows.indices) return
        onChangeTableShape(rows.withSwapped(index, targetIndex), rowIds.withSwapped(index, targetIndex), columnIds)
    }

    fun moveColumn(index: Int, targetIndex: Int) {
        if (targetIndex !in 0 until columnCount) return
        onChangeTableShape(
            rows.map { row -> row.withSwapped(index, targetIndex) },
            rowIds,
            columnIds.withSwapped(index, targetIndex)
        )
    }

    fun styleKeyFor(scope: TableStyleScope): String = when (scope) {
        TableStyleScope.CELL -> "$activeRowIndex:$activeColIndex"
        TableStyleScope.ROW -> "$activeRowIndex"
        TableStyleScope.COLUMN -> "$activeColIndex"
    }

    fun currentStyleFor(scope: TableStyleScope): TableCellStyle {
        val key = styleKeyFor(scope)
        return when (scope) {
            TableStyleScope.CELL -> block.cellStyles[key]
            TableStyleScope.ROW -> block.rowStyles[key]
            TableStyleScope.COLUMN -> block.columnStyles[key]
        } ?: TableCellStyle()
    }

    fun applyStyle(scope: TableStyleScope, newStyle: TableCellStyle) {
        val key = styleKeyFor(scope)
        when (scope) {
            TableStyleScope.CELL -> onUpdateTableStyle(block.cellStyles + (key to newStyle), block.rowStyles, block.columnStyles)
            TableStyleScope.ROW -> onUpdateTableStyle(block.cellStyles, block.rowStyles + (key to newStyle), block.columnStyles)
            TableStyleScope.COLUMN -> onUpdateTableStyle(block.cellStyles, block.rowStyles, block.columnStyles + (key to newStyle))
        }
    }

    fun resetStyle(scope: TableStyleScope) {
        val key = styleKeyFor(scope)
        when (scope) {
            TableStyleScope.CELL -> onUpdateTableStyle(block.cellStyles - key, block.rowStyles, block.columnStyles)
            TableStyleScope.ROW -> onUpdateTableStyle(block.cellStyles, block.rowStyles - key, block.columnStyles)
            TableStyleScope.COLUMN -> onUpdateTableStyle(block.cellStyles, block.rowStyles, block.columnStyles - key)
        }
    }

    fun effectiveStyle(rowIndex: Int, colIndex: Int): TableCellStyle {
        val layersNearestFirst = listOfNotNull(
            block.cellStyles["$rowIndex:$colIndex"],
            block.rowStyles["$rowIndex"],
            block.columnStyles["$colIndex"]
        )
        if (layersNearestFirst.isEmpty()) return TableCellStyle()

        return TableCellStyle(
            backgroundColorHex = layersNearestFirst.firstNotNullOfOrNull { it.backgroundColorHex },
            textColorHex = layersNearestFirst.firstNotNullOfOrNull { it.textColorHex },
            isBold = layersNearestFirst.any { it.isBold },
            isItalic = layersNearestFirst.any { it.isItalic },
            isUnderlined = layersNearestFirst.any { it.isUnderlined },
            isStrikeThrough = layersNearestFirst.any { it.isStrikeThrough },
            isCode = layersNearestFirst.any { it.isCode },
            contentType = layersNearestFirst
                .firstOrNull { it.contentType != TableCellContentType.NONE }
                ?.contentType ?: TableCellContentType.NONE,
            alignment = layersNearestFirst.firstNotNullOfOrNull { it.alignment }
        )
    }

    val cellActionsBody = @Composable {
        val rowIndex = activeRowIndex
        val colIndex = activeColIndex
        if (rowIndex in rows.indices && colIndex in 0 until columnCount) {
            SheetMenuRow(painterResource(Res.drawable.arrow_up), stringResource(Res.string.editor_table_insert_row_above)) {
                insertRowAt(rowIndex); closeMenu()
            }
            SheetMenuRow(painterResource(Res.drawable.arrow_down), stringResource(Res.string.editor_table_insert_row_below)) {
                insertRowAt(rowIndex + 1); closeMenu()
            }
            SheetMenuRow(painterResource(Res.drawable.arrow_left), stringResource(Res.string.editor_table_insert_column_left)) {
                insertColumnAt(colIndex); closeMenu()
            }
            SheetMenuRow(painterResource(Res.drawable.arrow_right), stringResource(Res.string.editor_table_insert_column_right)) {
                insertColumnAt(colIndex + 1); closeMenu()
            }

            TableMenuDivider()

            if (rowIndex > 0) {
                SheetMenuRow(painterResource(Res.drawable.move_up), stringResource(Res.string.editor_table_move_row_up)) {
                    moveRow(rowIndex, rowIndex - 1); closeMenu()
                }
            }
            if (rowIndex < rows.lastIndex) {
                SheetMenuRow(painterResource(Res.drawable.move_down), stringResource(Res.string.editor_table_move_row_down)) {
                    moveRow(rowIndex, rowIndex + 1); closeMenu()
                }
            }
            if (colIndex > 0) {
                SheetMenuRow(painterResource(Res.drawable.move_left), stringResource(Res.string.editor_table_move_column_left)) {
                    moveColumn(colIndex, colIndex - 1); closeMenu()
                }
            }
            if (colIndex < columnCount - 1) {
                SheetMenuRow(painterResource(Res.drawable.move_right), stringResource(Res.string.editor_table_move_column_right)) {
                    moveColumn(colIndex, colIndex + 1); closeMenu()
                }
            }

            TableMenuDivider()

            listOf(
                stringResource(Res.string.editor_table_style_cell) to TableStyleScope.CELL,
                stringResource(Res.string.editor_table_style_row) to TableStyleScope.ROW,
                stringResource(Res.string.editor_table_style_column) to TableStyleScope.COLUMN
            ).forEach { (label, scope) ->
                TableStyleMenuLayer(
                    label = label,
                    style = currentStyleFor(scope),
                    onStyleChange = { applyStyle(scope, it) },
                    onReset = { resetStyle(scope); closeMenu() }
                )
            }

            TableMenuDivider()

            SheetMenuRow(painterResource(Res.drawable.trash), stringResource(Res.string.editor_table_delete_row), MaterialTheme.colorScheme.error) {
                deleteRowAt(rowIndex); closeMenu()
            }
            SheetMenuRow(painterResource(Res.drawable.trash), stringResource(Res.string.editor_table_delete_column), MaterialTheme.colorScheme.error) {
                deleteColumnAt(colIndex); closeMenu()
            }
        }
    }

    val cellMenuActions = TableCellMenuActions(
        insertRowAt = ::insertRowAt,
        insertColumnAt = ::insertColumnAt,
        moveRow = ::moveRow,
        moveColumn = ::moveColumn,
        deleteRowAt = ::deleteRowAt,
        deleteColumnAt = ::deleteColumnAt,
        openStyleSheet = { scope ->
            showCellActions = false
            styleSheet.open(scope)
        },
        columnWidthFor = ::columnWidthFor,
        showColumnWidth = { colIndex, width -> liveColumnWidths[colIndex] = width },
        saveColumnWidth = ::saveColumnWidth,
        closeMenu = ::closeMenu
    )

    CompositionLocalProvider(LocalBringIntoViewSpec provides ScrollOnlyWhenHiddenBringIntoViewSpec) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScrollFromBackAndForwardButtons(scrollState, movesPaperGrain = false)
                    .paperGrainIgnoresScrollInside()
                    .horizontalScroll(scrollState)
            ) {
                Column(modifier = Modifier.padding(horizontal = SidePadding)) {
                    Surface(
                        shape = RoundedCornerShape(0.dp),
                        color = Color.Transparent,
                        modifier = Modifier.tableOutline(borderColor)
                    ) {
                        Column {
                            rows.forEachIndexed { rowIndex, row ->
                                Row(modifier = Modifier.height(IntrinsicSize.Max).defaultMinSize(minHeight = CellMinHeight)) {
                                    row.forEachIndexed { columnIndex, cellValue ->
                                        val isActiveCell = activeRowIndex == rowIndex && activeColIndex == columnIndex
                                        val isHighlighted = isActiveCell && showCellActions
                                        val cellStyle = effectiveStyle(rowIndex, columnIndex)
                                        val cellKey = "$rowIndex:$columnIndex"
                                        val tapAnchor = rememberMenuTapAnchor()
                                        val cellMenuAnchor = rememberMobileMenuAnchor()

                                        Box(
                                            modifier = Modifier
                                                .menuTapAnchor(tapAnchor)
                                                .then(
                                                    if (isDesktopPlatform) {
                                                        Modifier
                                                    } else {
                                                        Modifier
                                                            .mobileMenuArea(cellMenuAnchor)
                                                            .mobileMenuTrigger(cellMenuAnchor, cutoutShape = RectangleShape)
                                                    }
                                                )
                                        ) {
                                            TableGridCell(
                                                value = cellValue,
                                                cellKey = cellKey,
                                                spans = block.cellSpans[cellKey].orEmpty(),
                                                style = cellStyle,
                                                width = columnWidthFor(columnIndex).dp,
                                                inSelectionMode = inSelectionMode,
                                                isHighlighted = isHighlighted,
                                                borderColor = borderColor,
                                                onValueChange = { updateCell(rowIndex, columnIndex, it) },
                                                onLongPress = { openCellActions(rowIndex, columnIndex) },
                                                onFormatSelectedText = onFormatSelectedText
                                            )

                                            if (!isDesktopPlatform && cellMenuKey(rowIds.getOrNull(rowIndex), columnIds.getOrNull(columnIndex)) == lastMenuCellKey) {
                                                TableCellMobileMenu(
                                                    anchor = cellMenuAnchor,
                                                    expanded = isActiveCell && showCellActions,
                                                    rowIndex = rowIndex,
                                                    colIndex = columnIndex,
                                                    rowCount = rows.size,
                                                    columnCount = columnCount,
                                                    actions = cellMenuActions
                                                )
                                            }

                                            if (isDesktopPlatform) {
                                                MenuAtTap(tapAnchor, menuWidth = MenuMaxWidth) {
                                                    EmberrDesktopMenu(
                                                        expanded = isActiveCell && showCellActions,
                                                        onDismissRequest = { closeMenu() }
                                                    ) {
                                                        TableMenuPopupContent(title = stringResource(Res.string.editor_table_cell_actions)) { cellActionsBody() }
                                                    }
                                                }

                                                if (rowIndex == 0) {
                                                    val density = LocalDensity.current
                                                    var widthDragAccumulator by remember(columnIndex) { mutableStateOf(0f) }
                                                    Box(
                                                        modifier = Modifier
                                                            .align(Alignment.CenterEnd)
                                                            .fillMaxHeight()
                                                            .width(8.dp)
                                                            .desktopPointerCursor(DesktopCursor.RESIZE_HORIZONTAL)
                                                            .draggable(
                                                                orientation = Orientation.Horizontal,
                                                                state = rememberDraggableState { delta ->
                                                                    widthDragAccumulator += with(density) { delta.toDp().value }
                                                                    val wholePixels = widthDragAccumulator.toInt()
                                                                    if (wholePixels != 0) {
                                                                        widthDragAccumulator -= wholePixels
                                                                        val newWidth = (columnWidthFor(columnIndex) + wholePixels).coerceIn(40, 600)
                                                                        liveColumnWidths[columnIndex] = newWidth
                                                                    }
                                                                },
                                                                onDragStopped = {
                                                                    liveColumnWidths[columnIndex]?.let { saveColumnWidth(columnIndex, it) }
                                                                }
                                                            )
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Box(
                                        modifier = Modifier
                                            .width(GutterSize)
                                            .fillMaxHeight()
                                            .defaultMinSize(minHeight = CellMinHeight)
                                            .drawBehind {
                                                drawEdgesInside(borderColor, wholePixelLineWidth(TableLineWidth), bottom = true)
                                            }
                                            .then(
                                                if (rowIndex == 0 && !inSelectionMode) Modifier.clickable { addColumn() } else Modifier
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (rowIndex == 0 && !inSelectionMode) {
                                            IconTooltip(text = stringResource(Res.string.editor_table_add_column)) {
                                                Icon(painterResource(Res.drawable.plus), contentDescription = stringResource(Res.string.editor_table_add_column), modifier = Modifier.size(17.dp), tint = MaterialTheme.colorScheme.outline)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!inSelectionMode) {
                val tableWidth = (0 until columnCount).sumOf { columnWidthFor(it) }.dp + GutterSize
                Row(
                    modifier = Modifier
                        .padding(horizontal = SidePadding)
                        .widthIn(max = tableWidth)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { addRow() }
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(painterResource(Res.drawable.plus), contentDescription = stringResource(Res.string.editor_table_add_row), modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.width(7.dp))
                        Text(text = stringResource(Res.string.editor_table_new_row), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                    }
                    Spacer(Modifier.weight(1f))
                    IconTooltip(text = stringResource(Res.string.editor_table_delete_table)) {
                        Icon(
                            painterResource(Res.drawable.trash),
                            contentDescription = stringResource(Res.string.editor_table_delete_table),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .padding(top = 6.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onDelete)
                                .padding(horizontal = 8.dp, vertical = 7.dp)
                                .size(16.dp)
                        )
                    }
                }
            }

            EmberrHorizontalScrollbar(
                scrollState = scrollState,
                modifier = Modifier.fillMaxWidth().padding(start = SidePadding, end = SidePadding, top = 4.dp)
            )
        }
    }

    val shownStyleScope = styleSheet.shownSheet
    if (!isDesktopPlatform && shownStyleScope != null) {
        DatabaseMenu(
            expanded = styleSheet.isOpen,
            title = stringResource(
                when (shownStyleScope) {
                    TableStyleScope.CELL -> Res.string.editor_table_style_cell
                    TableStyleScope.ROW -> Res.string.editor_table_style_row
                    TableStyleScope.COLUMN -> Res.string.editor_table_style_column
                }
            ),
            onDismiss = {
                styleSheet.close()
                closeMenu()
            }
        ) { closeAnd ->
            TableStyleSheetContent(
                style = currentStyleFor(shownStyleScope),
                onStyleChange = { applyStyle(shownStyleScope, it) },
                onReset = { closeAnd { resetStyle(shownStyleScope) } }
            )
        }
    }
}

private fun cellMenuKey(rowId: String?, columnId: String?): String = "$rowId:$columnId"

private class TableCellMenuActions(
    val insertRowAt: (index: Int) -> Unit,
    val insertColumnAt: (index: Int) -> Unit,
    val moveRow: (index: Int, targetIndex: Int) -> Unit,
    val moveColumn: (index: Int, targetIndex: Int) -> Unit,
    val deleteRowAt: (index: Int) -> Unit,
    val deleteColumnAt: (index: Int) -> Unit,
    val openStyleSheet: (TableStyleScope) -> Unit,
    val columnWidthFor: (colIndex: Int) -> Int,
    val showColumnWidth: (colIndex: Int, width: Int) -> Unit,
    val saveColumnWidth: (colIndex: Int, width: Int) -> Unit,
    val closeMenu: () -> Unit
)

@Composable
private fun TableCellMobileMenu(
    anchor: MobileMenuAnchor,
    expanded: Boolean,
    rowIndex: Int,
    colIndex: Int,
    rowCount: Int,
    columnCount: Int,
    actions: TableCellMenuActions
) {
    var openSubmenu by remember(expanded) { mutableStateOf<TableCellSubmenu?>(null) }

    EmberrMobileMenu(anchor = anchor, expanded = expanded, onDismissRequest = actions.closeMenu, cutoutShape = RectangleShape) {
        if (rowIndex in 0 until rowCount && colIndex in 0 until columnCount) {
            EmberrMobileSubmenuOption(
                label = stringResource(Res.string.editor_table_insert),
                icon = { EmberrMenuIcon(painterResource(Res.drawable.plus)) },
                isOpen = openSubmenu == TableCellSubmenu.INSERT,
                onOpen = { openSubmenu = TableCellSubmenu.INSERT },
                onClose = { openSubmenu = null }
            ) {
                EmberrMobileMenuOption(
                    label = stringResource(Res.string.editor_table_insert_row_above),
                    icon = { EmberrMenuIcon(painterResource(Res.drawable.arrow_up)) },
                    onClick = { actions.insertRowAt(rowIndex); actions.closeMenu() }
                )
                EmberrMobileMenuOption(
                    label = stringResource(Res.string.editor_table_insert_row_below),
                    icon = { EmberrMenuIcon(painterResource(Res.drawable.arrow_down)) },
                    onClick = { actions.insertRowAt(rowIndex + 1); actions.closeMenu() }
                )
                EmberrMobileMenuOption(
                    label = stringResource(Res.string.editor_table_insert_column_left),
                    icon = { EmberrMenuIcon(painterResource(Res.drawable.arrow_left)) },
                    onClick = { actions.insertColumnAt(colIndex); actions.closeMenu() }
                )
                EmberrMobileMenuOption(
                    label = stringResource(Res.string.editor_table_insert_column_right),
                    icon = { EmberrMenuIcon(painterResource(Res.drawable.arrow_right)) },
                    onClick = { actions.insertColumnAt(colIndex + 1); actions.closeMenu() }
                )
            }
            if (rowCount > 1 || columnCount > 1) {
                EmberrMobileSubmenuOption(
                    label = stringResource(Res.string.editor_table_move),
                    icon = { EmberrMenuIcon(painterResource(Res.drawable.move_right)) },
                    isOpen = openSubmenu == TableCellSubmenu.MOVE,
                    onOpen = { openSubmenu = TableCellSubmenu.MOVE },
                    onClose = { openSubmenu = null }
                ) {
                    if (rowIndex > 0) {
                        EmberrMobileMenuOption(
                            label = stringResource(Res.string.editor_table_move_row_up),
                            icon = { EmberrMenuIcon(painterResource(Res.drawable.move_up)) },
                            onClick = { actions.moveRow(rowIndex, rowIndex - 1); actions.closeMenu() }
                        )
                    }
                    if (rowIndex < rowCount - 1) {
                        EmberrMobileMenuOption(
                            label = stringResource(Res.string.editor_table_move_row_down),
                            icon = { EmberrMenuIcon(painterResource(Res.drawable.move_down)) },
                            onClick = { actions.moveRow(rowIndex, rowIndex + 1); actions.closeMenu() }
                        )
                    }
                    if (colIndex > 0) {
                        EmberrMobileMenuOption(
                            label = stringResource(Res.string.editor_table_move_column_left),
                            icon = { EmberrMenuIcon(painterResource(Res.drawable.move_left)) },
                            onClick = { actions.moveColumn(colIndex, colIndex - 1); actions.closeMenu() }
                        )
                    }
                    if (colIndex < columnCount - 1) {
                        EmberrMobileMenuOption(
                            label = stringResource(Res.string.editor_table_move_column_right),
                            icon = { EmberrMenuIcon(painterResource(Res.drawable.move_right)) },
                            onClick = { actions.moveColumn(colIndex, colIndex + 1); actions.closeMenu() }
                        )
                    }
                }
            }
            EmberrMobileSubmenuOption(
                label = stringResource(Res.string.editor_table_style),
                icon = { EmberrMenuIcon(painterResource(Res.drawable.palette)) },
                isOpen = openSubmenu == TableCellSubmenu.STYLE,
                onOpen = { openSubmenu = TableCellSubmenu.STYLE },
                onClose = { openSubmenu = null }
            ) {
                EmberrMobileMenuOption(
                    label = stringResource(Res.string.editor_table_style_cell),
                    icon = { EmberrMenuIcon(painterResource(Res.drawable.palette)) },
                    onClick = { actions.openStyleSheet(TableStyleScope.CELL) }
                )
                EmberrMobileMenuOption(
                    label = stringResource(Res.string.editor_table_style_row),
                    icon = { EmberrMenuIcon(painterResource(Res.drawable.palette)) },
                    onClick = { actions.openStyleSheet(TableStyleScope.ROW) }
                )
                EmberrMobileMenuOption(
                    label = stringResource(Res.string.editor_table_style_column),
                    icon = { EmberrMenuIcon(painterResource(Res.drawable.palette)) },
                    onClick = { actions.openStyleSheet(TableStyleScope.COLUMN) }
                )
            }
            EmberrMobileMenuDivider()
            ColumnWidthSlider(
                label = stringResource(Res.string.editor_table_column_width),
                width = actions.columnWidthFor(colIndex),
                widthRange = 40..600,
                onWidthDragged = { width -> actions.showColumnWidth(colIndex, width) },
                onWidthChosen = { width -> actions.saveColumnWidth(colIndex, width) },
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            EmberrMobileMenuDivider()
            EmberrMobileMenuOption(
                label = stringResource(Res.string.editor_table_delete_row),
                icon = { EmberrMenuIcon(painterResource(Res.drawable.trash), tint = MaterialTheme.colorScheme.error) },
                labelColor = MaterialTheme.colorScheme.error,
                onClick = { actions.deleteRowAt(rowIndex); actions.closeMenu() }
            )
            EmberrMobileMenuOption(
                label = stringResource(Res.string.editor_table_delete_column),
                icon = { EmberrMenuIcon(painterResource(Res.drawable.trash), tint = MaterialTheme.colorScheme.error) },
                labelColor = MaterialTheme.colorScheme.error,
                onClick = { actions.deleteColumnAt(colIndex); actions.closeMenu() }
            )
        }
    }
}

private enum class TableCellSubmenu { INSERT, MOVE, STYLE }

@Composable
private fun TableMenuPopupContent(title: String, content: @Composable () -> Unit) {
    Box(modifier = Modifier.widthIn(min = MenuMinWidth, max = MenuMaxWidth).padding(vertical = 4.dp)) {
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 10.dp, top = 4.dp).padding(horizontal = MenuTextInset)
            )
            content()
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TableGridCell(
    value: String,
    cellKey: String,
    spans: List<InlineSpan>,
    style: TableCellStyle,
    width: Dp,
    inSelectionMode: Boolean,
    isHighlighted: Boolean,
    borderColor: Color,
    onValueChange: (String) -> Unit,
    onLongPress: () -> Unit,
    onFormatSelectedText: (String) -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val webLinkActions = rememberWebLinkActions()
    val linkHoverState = rememberLinkHoverState()
    val isDarkTheme = LocalAppIsDark.current
    val automaticLinksEnabled = LocalAutomaticLinksEnabled.current
    val webLinkTransformation = remember(spans, linkHoverState.hoveredLink, isDarkTheme, automaticLinksEnabled) {
        WebLinkVisualTransformation(spans, linkHoverState.hoveredLink, isDarkTheme, automaticLinksEnabled)
    }

    var editorValue by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    val textsSentButNotYetEchoed = remember { mutableListOf<String>() }
    val tapToCursor = remember { TapToCursorPosition() }
    val textMeasurer = rememberTextMeasurer()
    var isFocusRequestedByTap by remember { mutableStateOf(false) }

    LaunchedEffect(isFocusRequestedByTap) {
        if (!isFocusRequestedByTap) return@LaunchedEffect
        runCatching { focusRequester.requestFocus() }
        keyboardController?.show()
        isFocusRequestedByTap = false
    }

    LaunchedEffect(value) {
        if (editorValue.text == value) {
            textsSentButNotYetEchoed.clear()
        } else if (value !in textsSentButNotYetEchoed) {
            textsSentButNotYetEchoed.clear()
            val caret = editorValue.selection.start.coerceAtMost(value.length)
            editorValue = editorValue.copy(text = value, selection = TextRange(caret))
        }
    }

    val customBackgroundColor = customCellColorHexOrNull(style.backgroundColorHex)?.toColorOrNull()
    val backgroundColor = highlightColorForHex(style.backgroundColorHex)?.backgroundFor(isDarkTheme)
        ?: customBackgroundColor
        ?: Color.Transparent
    val textColor = highlightColorForHex(style.textColorHex)?.backgroundFor(!isDarkTheme)
        ?: style.textColorHex?.toColorOrNull()
        ?: customBackgroundColor?.let(::readableTextColorOn)
        ?: MaterialTheme.colorScheme.onBackground
    val textDecoration = when {
        style.isStrikeThrough && style.isUnderlined -> TextDecoration.LineThrough + TextDecoration.Underline
        style.isStrikeThrough -> TextDecoration.LineThrough
        style.isUnderlined -> TextDecoration.Underline
        else -> TextDecoration.None
    }
    val textAlign = when (style.alignment) {
        TextAlignment.LEFT -> TextAlign.Left
        TextAlignment.RIGHT -> TextAlign.Right
        TextAlignment.CENTER -> TextAlign.Center
        else -> TextAlign.Start
    }
    val textStyle = TextStyle(
        fontSize = MaterialTheme.typography.bodyLarge.fontSize,
        fontFamily = if (style.isCode) FontFamily.Monospace else FontFamily.Default,
        fontWeight = if (style.isBold) FontWeight.Bold else FontWeight.Normal,
        fontStyle = if (style.isItalic) FontStyle.Italic else FontStyle.Normal,
        textDecoration = textDecoration,
        textAlign = textAlign,
        color = textColor
    )
    val latestTextStyle by rememberUpdatedState(textStyle)
    val latestWebLinkTransformation by rememberUpdatedState(webLinkTransformation)

    Box(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .defaultMinSize(minHeight = CellMinHeight)
            .background(backgroundColor)
            .drawBehind {
                drawEdgesInside(borderColor, wholePixelLineWidth(TableLineWidth), right = true, bottom = true)
            }
            .then(if (isHighlighted) Modifier.border(wholePixelWidth(SelectedCellOutlineWidth), MaterialTheme.colorScheme.primary) else Modifier)
            .pointerInput(inSelectionMode) {
                val textAreaStart = Offset(CellHorizontalPadding.toPx(), CellVerticalPadding.toPx())
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var isLongPress = false
                    try {
                        withTimeout(viewConfiguration.longPressTimeoutMillis) {
                            waitForUpOrCancellation()
                        }
                    } catch (_: PointerEventTimeoutCancellationException) {
                        isLongPress = true
                        currentEvent.changes.forEach { it.consume() }
                    }
                    if (isLongPress && !inSelectionMode) {
                        val pressedLink = if (isFocused) {
                            null
                        } else {
                            textLayoutResult?.hoveredLinkAt(down.position - textAreaStart, emptySet())
                        }

                        when (pressedLink) {
                            is HoveredLink.Web -> webLinkActions.copyLink(pressedLink.url)
                            is HoveredLink.Email -> webLinkActions.copyLink(pressedLink.email)
                            is HoveredLink.Phone -> webLinkActions.copyLink(pressedLink.phone)
                            else -> onLongPress()
                        }
                    }
                }
            }
            .padding(horizontal = CellHorizontalPadding, vertical = CellVerticalPadding),
        contentAlignment = Alignment.CenterStart
    ) {
        BasicTextField(
            value = editorValue,
            onValueChange = { newValue ->
                editorValue = newValue
                GlobalEditorState.currentSelection = newValue.selection
                if (newValue.text != value) {
                    textsSentButNotYetEchoed += newValue.text
                    onValueChange(newValue.text)
                }
            },
            enabled = !inSelectionMode,
            visualTransformation = webLinkTransformation,
            onTextLayout = { textLayoutResult = it },
            textStyle = textStyle,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { tapToCursor.textAreaCoordinates = it }
                .linkHover(linkHoverState) { textLayoutResult }
                .openLinksOnPress(
                    onOpenWebLink = { webLinkActions.openLink(it) },
                    onOpenEmail = { webLinkActions.openEmail(it) },
                    onOpenPhone = { webLinkActions.openPhone(it) },
                    onRightClickLink = { link, at -> linkHoverState.openMenuFor(link, at) },
                    currentTextLayout = { textLayoutResult }
                )
                .focusRequester(focusRequester)
                .onPreviewKeyEvent { event ->
                    val format = formatForShortcut(event) ?: return@onPreviewKeyEvent false
                    if (!editorValue.selection.collapsed) onFormatSelectedText(format)
                    true
                }
                .onFocusChanged { focusState ->
                    isFocused = focusState.isFocused
                    if (focusState.isFocused) {
                        GlobalEditorState.currentlyFocusedTableCellKey = cellKey
                        GlobalEditorState.currentSelection = editorValue.selection
                    } else if (GlobalEditorState.currentlyFocusedTableCellKey == cellKey) {
                        GlobalEditorState.currentlyFocusedTableCellKey = null
                        GlobalEditorState.currentSelection = TextRange.Zero
                    }
                }
        )

        LinkHoverCard(linkHoverState)

        LinkContextMenu(linkHoverState)

        // Raw touches only reach the BasicTextField once it's already focused - while unfocused,
        // this overlay claims the tap so the field's own long-press-to-select gesture (which would
        // otherwise fire alongside the gesture above and pop the system copy/paste/autofill toolbar)
        // never gets a chance to start.
        if (!isFocused && !inSelectionMode) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .linkHover(linkHoverState) { textLayoutResult }
                    .onGloballyPositioned { tapToCursor.tapAreaCoordinates = it }
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = { position ->
                            when (val tappedLink = textLayoutResult?.hoveredLinkAt(position, emptySet())) {
                                is HoveredLink.Web -> webLinkActions.openLink(tappedLink.url)
                                is HoveredLink.Email -> webLinkActions.openEmail(tappedLink.email)
                                is HoveredLink.Phone -> webLinkActions.openPhone(tappedLink.phone)
                                else -> {
                                    val shownText = latestWebLinkTransformation.filter(AnnotatedString(editorValue.text)).text
                                    tapToCursor.cursorOffsetAt(position, shownText, latestTextStyle, wrapsText = true, textMeasurer)?.let { cursorOffset ->
                                        editorValue = editorValue.copy(selection = TextRange(cursorOffset))
                                    }
                                    isFocusRequestedByTap = true
                                }
                            }
                        })
                    }
            )
        }
    }
}

@Composable
private fun TableStyleMenuLayer(
    label: String,
    style: TableCellStyle,
    onStyleChange: (TableCellStyle) -> Unit,
    onReset: () -> Unit
) {
    DatabaseMenuLayer(
        title = label,
        anchor = { openLayer -> SheetMenuRow(painterResource(Res.drawable.palette), label, onClick = openLayer) }
    ) { _ ->
        TableStyleSheetContent(style = style, onStyleChange = onStyleChange, onReset = onReset)
    }
}

@Composable
private fun TableStyleSheetContent(
    style: TableCellStyle,
    onStyleChange: (TableCellStyle) -> Unit,
    onReset: () -> Unit
) {
    val textColorTitle = stringResource(Res.string.editor_table_text_color)
    DatabaseMenuSectionLabel(text = textColorTitle)
    DatabaseStyleColorChoices(
        selectedColorName = colorChoiceNameFor(style.textColorHex),
        colorOf = { databaseTextColorNamed(it.storageName) },
        onColorChosen = { onStyleChange(style.copy(textColorHex = cellHexFor(it))) },
        customColorSwatch = {
            TableCustomColorSwatch(
                pickerTitle = textColorTitle,
                savedColorHex = style.textColorHex,
                pickerStartColor = MaterialTheme.colorScheme.onSurface,
                onColorPicked = { colorHex -> onStyleChange(style.copy(textColorHex = colorHex)) }
            )
        }
    )

    DatabaseMenuSectionDivider()
    val backgroundColorTitle = stringResource(Res.string.editor_table_background_color)
    DatabaseMenuSectionLabel(text = backgroundColorTitle)
    DatabaseStyleColorChoices(
        selectedColorName = colorChoiceNameFor(style.backgroundColorHex),
        colorOf = { databaseBackgroundColorNamed(it.storageName) },
        onColorChosen = { onStyleChange(style.copy(backgroundColorHex = cellHexFor(it))) },
        customColorSwatch = {
            TableCustomColorSwatch(
                pickerTitle = backgroundColorTitle,
                savedColorHex = style.backgroundColorHex,
                pickerStartColor = MaterialTheme.colorScheme.surface,
                onColorPicked = { colorHex -> onStyleChange(style.copy(backgroundColorHex = colorHex)) }
            )
        }
    )

    DatabaseMenuSectionDivider()
    DatabaseMenuSectionLabel(text = stringResource(Res.string.editor_slash_section_alignment))
    DatabaseAlignmentOptions(selectedAlignment = style.alignment) { onStyleChange(style.copy(alignment = it)) }

    DatabaseMenuSectionDivider()
    DatabaseMenuSectionLabel(text = stringResource(Res.string.editor_table_format))
    TableStyleToggleOption(stringResource(Res.string.editor_format_bold), Res.drawable.format_bold, style.isBold) { onStyleChange(style.copy(isBold = !style.isBold)) }
    TableStyleToggleOption(stringResource(Res.string.editor_format_italic), Res.drawable.italic, style.isItalic) { onStyleChange(style.copy(isItalic = !style.isItalic)) }
    TableStyleToggleOption(stringResource(Res.string.editor_format_underline), Res.drawable.underline, style.isUnderlined) { onStyleChange(style.copy(isUnderlined = !style.isUnderlined)) }
    TableStyleToggleOption(stringResource(Res.string.editor_format_strikethrough), Res.drawable.text_x, style.isStrikeThrough) { onStyleChange(style.copy(isStrikeThrough = !style.isStrikeThrough)) }
    TableStyleToggleOption(stringResource(Res.string.editor_block_code), Res.drawable.code, style.isCode) { onStyleChange(style.copy(isCode = !style.isCode)) }

    DatabaseMenuSectionDivider()
    DatabaseMenuSectionLabel(text = stringResource(Res.string.editor_table_content_type))
    TableContentTypeOption(stringResource(Res.string.editor_table_content_link), Res.drawable.link, TableCellContentType.LINK, style, onStyleChange)
    TableContentTypeOption(stringResource(Res.string.editor_table_content_phone), Res.drawable.phone, TableCellContentType.PHONE, style, onStyleChange)
    TableContentTypeOption(stringResource(Res.string.editor_table_content_email), Res.drawable.mail, TableCellContentType.EMAIL, style, onStyleChange)

    DatabaseMenuSectionDivider()
    DatabaseMenuOption(
        label = stringResource(Res.string.editor_table_reset_style),
        icon = { DatabaseOptionIcon(Res.drawable.trash, tint = MaterialTheme.colorScheme.error) },
        labelColor = MaterialTheme.colorScheme.error,
        onClick = onReset
    )
}

@Composable
private fun TableCustomColorSwatch(
    pickerTitle: String,
    savedColorHex: String?,
    pickerStartColor: Color,
    onColorPicked: (String) -> Unit
) {
    var pickedColorHex by remember { mutableStateOf<String?>(null) }
    val shownCustomColorHex = pickedColorHex ?: customCellColorHexOrNull(savedColorHex)
    EmberrCustomColorSwatch(
        pickerTitle = pickerTitle,
        colorHex = shownCustomColorHex ?: hexOfColor(pickerStartColor),
        isCustomColor = shownCustomColorHex != null,
        onColorChange = { colorHex -> pickedColorHex = colorHex },
        onPickerClose = {
            pickedColorHex?.let(onColorPicked)
            pickedColorHex = null
        }
    )
}

@Composable
private fun TableStyleToggleOption(label: String, icon: DrawableResource, isOn: Boolean, onClick: () -> Unit) {
    DatabaseMenuOption(label = label, isSelected = isOn, icon = { DatabaseOptionIcon(icon) }, onClick = onClick)
}

@Composable
private fun TableContentTypeOption(
    label: String,
    icon: DrawableResource,
    contentType: TableCellContentType,
    style: TableCellStyle,
    onStyleChange: (TableCellStyle) -> Unit
) {
    val isSelected = style.contentType == contentType
    TableStyleToggleOption(label, icon, isSelected) {
        onStyleChange(style.copy(contentType = if (isSelected) TableCellContentType.NONE else contentType))
    }
}

private fun highlightColorForHex(hex: String?): HighlightColor? =
    HighlightColor.entries.firstOrNull { it.cellBackgroundHex == hex }

private fun customCellColorHexOrNull(hex: String?): String? = hex?.takeIf { highlightColorForHex(it) == null }

private fun colorChoiceNameFor(hex: String?): String? = hex?.let { highlightColorForHex(it)?.storageName ?: it }

private fun cellHexFor(colorName: String?): String? = colorName?.let { HighlightColor.named(it).cellBackgroundHex }

@Composable
private fun TableMenuDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = MenuTextInset, vertical = if (isDesktopPlatform) 8.dp else 12.dp),
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f).orHighContrastLine()
    )
}

@Composable
private fun SheetMenuRow(
    icon: Painter,
    text: String,
    color: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MenuRowInset, vertical = 2.dp)
            .then(if (!isDesktopPlatform) Modifier.heightIn(min = 48.dp) else Modifier)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = MenuRowInnerPadding, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(if (isDesktopPlatform) 18.dp else 20.dp))
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, color = color, modifier = Modifier.weight(1f))
        if (LocalShowsSubmenuChevron.current) {
            Icon(
                painter = painterResource(Res.drawable.chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
