@file:OptIn(ExperimentalFoundationApi::class)

package com.emberr.presentation.shared.editor.blockViews.database

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import com.emberr.presentation.shared.components.visuals.drawEdgesInside
import com.emberr.presentation.shared.components.visuals.drawTopAndSidesOutside
import com.emberr.presentation.shared.components.visuals.wholePixelLineWidth
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.input.KmpBackHandler
import com.emberr.presentation.shared.components.buttons.LoadMoreButton
import com.emberr.presentation.shared.components.people.ProvidePeopleToPick
import com.emberr.presentation.shared.components.buttons.NewItemButtonColor
import com.emberr.domain.database.DatabaseRow
import com.emberr.domain.database.activeView
import com.emberr.domain.database.applyFiltersAndSort
import com.emberr.domain.database.frozenColumns
import com.emberr.domain.database.inManualOrder
import com.emberr.domain.database.loadedRows
import com.emberr.domain.database.matchingSearch
import com.emberr.domain.database.visibleColumns
import com.emberr.domain.database.visibleColumnsInTableOrder
import com.emberr.domain.database.withFormulaResults
import com.emberr.domain.database.withSharedSettingsFrom
import com.emberr.domain.database.wrapsTextIn
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.DatabaseViewType
import com.emberr.domain.model.columnKey
import com.emberr.domain.table.DeviceTableLayoutStore
import com.emberr.domain.table.withActiveViewOf
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.layout.EmberrHorizontalScrollbar
import com.emberr.presentation.shared.components.layout.horizontalScrollFromBackAndForwardButtons
import com.emberr.presentation.shared.editor.GlobalEditorState
import com.emberr.presentation.shared.editor.blockViews.rememberDeviceTableLayout
import com.emberr.presentation.shared.editor.text.ScrollOnlyWhenHiddenBringIntoViewSpec
import com.emberr.ui.theme.LocalEmberrFontStyle
import com.emberr.ui.theme.fontFamilyFor
import com.emberr.ui.theme.tableGridLineColor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.chevron_down
import emberr.shared.generated.resources.funnel
import emberr.shared.generated.resources.list_sort_descending
import emberr.shared.generated.resources.lock
import emberr.shared.generated.resources.plus
import emberr.shared.generated.resources.search
import emberr.shared.generated.resources.sliders_horizontal
import emberr.shared.generated.resources.x
import kotlinx.coroutines.flow.drop
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.koin.compose.koinInject
import emberr.shared.generated.resources.common_untitled
import emberr.shared.generated.resources.database_close_search
import emberr.shared.generated.resources.database_filter
import emberr.shared.generated.resources.database_locked
import emberr.shared.generated.resources.database_missing
import emberr.shared.generated.resources.database_new
import emberr.shared.generated.resources.database_new_note
import emberr.shared.generated.resources.database_new_row
import emberr.shared.generated.resources.database_search
import emberr.shared.generated.resources.database_search_this_database
import emberr.shared.generated.resources.database_settings
import emberr.shared.generated.resources.database_shown_of_total_rows
import emberr.shared.generated.resources.database_sort
import emberr.shared.generated.resources.database_templates
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import com.emberr.ui.theme.paperGrainIgnoresScrollInside

internal const val MinimumColumnWidth = 40
internal const val MaximumColumnWidth = 600
internal val DatabaseCellMinHeight = 44.dp
internal val DatabaseGutterWidth = 44.dp
internal val DatabaseCellHorizontalPadding = 12.dp
internal val DatabaseCellVerticalPadding = 9.dp
private val DatabaseOutlineRoomOnDesktop = 1.dp
internal val DatabaseSidePadding = if (isDesktopPlatform) DatabaseOutlineRoomOnDesktop else 18.dp
internal val DatabaseVerticalPadding = 12.dp
internal val DatabaseTitleLineHeight = if (isDesktopPlatform) 32.sp else 26.sp
private val HeaderEndPadding = 10.dp
private val BoardSidePaddingInset = 6.dp
private val HeaderButtonGap = 6.dp
internal val HeaderButtonInnerPadding = 8.dp
private const val NotesColumnDefaultWidth = 240
private const val PropertyColumnDefaultWidth = 180

internal fun defaultColumnWidth(target: DatabaseColumnTarget): Int =
    if (target == DatabaseColumnTarget.NotesTitle) NotesColumnDefaultWidth else PropertyColumnDefaultWidth

internal fun Modifier.databaseCellLines(color: Color): Modifier = drawBehind {
    drawEdgesInside(color, wholePixelLineWidth(DatabaseTableBorderWidth), right = true, bottom = true)
}

internal fun Modifier.databaseGutterLines(color: Color): Modifier = drawBehind {
    drawEdgesInside(color, wholePixelLineWidth(DatabaseTableBorderWidth), bottom = true)
}

private fun Modifier.databaseTableOutline(color: Color, drawsBottomLine: Boolean): Modifier = drawBehind {
    val lineWidth = wholePixelLineWidth(DatabaseTableBorderWidth)
    drawTopAndSidesOutside(color, lineWidth)
    drawEdgesInside(color, lineWidth, bottom = drawsBottomLine)
}

@Composable
fun DatabaseBlockView(
    block: DatabaseBlock,
    editor: DatabaseBlockEditor,
    inSelectionMode: Boolean,
    onToggleSelection: () -> Unit,
    onOpenRow: (String) -> Unit,
    onDelete: () -> Unit,
    runAfterKeyboardCloses: (() -> Unit) -> Unit
) {
    val settingsState by remember(block.databaseId) { editor.settingsShownFor(block.databaseId) }
        .collectAsState(initial = editor.currentSettingsShownFor(block.databaseId))
    val savedRows by remember(block.databaseId) { editor.rowsOf(block.databaseId) }.collectAsState()
    val pinnableContainer = LocalPinnableContainer.current

    DisposableEffect(pinnableContainer) {
        val keepComposedWhileOffScreen = pinnableContainer?.pin()
        onDispose { keepComposedWhileOffScreen?.release() }
    }

    when (val shownSettings = settingsState) {
        DatabaseSettingsState.Loading -> Unit
        DatabaseSettingsState.Missing -> Text(
            text = stringResource(Res.string.database_missing),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = DatabaseSidePadding, vertical = DatabaseVerticalPadding)
        )
        is DatabaseSettingsState.Found -> {
            val deviceLayout = rememberDeviceTableLayout(block.id)
            val shownBlock = remember(block, shownSettings.settings, deviceLayout) {
                block.withSharedSettingsFrom(shownSettings.settings).withActiveViewOf(deviceLayout)
            }
            CompositionLocalProvider(LocalBringIntoViewSpec provides ScrollOnlyWhenHiddenBringIntoViewSpec) {
                ProvidePeopleToPick {
                    DatabaseBlockContent(
                        block = shownBlock,
                        savedRows = savedRows,
                        editor = editor,
                        inSelectionMode = inSelectionMode,
                        onToggleSelection = onToggleSelection,
                        onOpenRow = onOpenRow,
                        onDelete = onDelete,
                        runAfterKeyboardCloses = runAfterKeyboardCloses
                    )
                }
            }
        }
    }
}

@Composable
private fun DatabaseBlockContent(
    block: DatabaseBlock,
    savedRows: List<DatabaseRow>,
    editor: DatabaseBlockEditor,
    inSelectionMode: Boolean,
    onToggleSelection: () -> Unit,
    onOpenRow: (String) -> Unit,
    onDelete: () -> Unit,
    runAfterKeyboardCloses: (() -> Unit) -> Unit
) {
    val rows = remember(savedRows, block) { savedRows.withFormulaResults(block) }
    var isSearchOpen by remember { mutableStateOf(false) }
    var searchText by remember { mutableStateOf("") }
    val activeView = block.activeView()
    var rowIdsShownDespiteFilters by remember(block.databaseId, activeView.id, activeView.filters) { mutableStateOf(emptySet<String>()) }
    val visibleRows = remember(rows, block, searchText, rowIdsShownDespiteFilters) {
        applyFiltersAndSort(rows, block, rowIdsShownDespiteFilters = rowIdsShownDespiteFilters).matchingSearch(searchText, block)
    }
    val historyStepsApplied by editor.historyStepsApplied.collectAsState()
    val rowToFocus by editor.rowToFocus.collectAsState()
    val scrollState = rememberScrollState()
    val columnDragState = remember { DatabaseColumnDragState() }
    var tableViewportWidth by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val tableBorderColor = tableGridLineColor
    val tableLayoutStore = koinInject<DeviceTableLayoutStore>()
    val deviceLayout = rememberDeviceTableLayout(block.id)
    val liveColumnWidths = remember(block.columnWidths, deviceLayout.columnWidths) { mutableStateMapOf<String, Int>() }
    var showSettingsMenu by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showFilterMenu by remember { mutableStateOf(false) }
    var showTemplateMenu by remember { mutableStateOf(false) }
    val rowSelection = remember(block.databaseId) { DatabaseRowSelection() }

    KmpBackHandler(enabled = rowSelection.isSelecting) { rowSelection.stopSelecting() }
    val newRowIds = remember(block.databaseId) { mutableStateListOf<String>() }

    fun savedColumnWidth(target: DatabaseColumnTarget): Int {
        val widthSavedInTheNote = if (isDesktopPlatform) block.columnWidths[target.columnKey] else null
        return deviceLayout.columnWidths[target.columnKey] ?: widthSavedInTheNote ?: defaultColumnWidth(target)
    }

    fun columnWidth(target: DatabaseColumnTarget): Int =
        liveColumnWidths[target.columnKey] ?: savedColumnWidth(target)

    fun chooseColumnWidth(target: DatabaseColumnTarget, width: Int) {
        if (width == savedColumnWidth(target)) {
            liveColumnWidths.remove(target.columnKey)
            return
        }
        tableLayoutStore.setColumnWidth(block.id, target.columnKey, width)
    }

    val selectionColumnWidth = if (rowSelection.isSelecting) DatabaseSelectionColumnWidth else 0.dp
    val tableWidth = (columnWidth(DatabaseColumnTarget.NotesTitle) + block.visibleColumns().sumOf { columnWidth(it) }).dp +
        DatabaseGutterWidth + selectionColumnWidth
    var loadedRowCount by remember(block.databaseId, activeView.id, activeView.loadLimit) { mutableIntStateOf(activeView.loadLimit) }
    val frozenColumns = block.frozenColumns(deviceLayout.freezesTitleColumn(activeView))
    val blocksEdits = inSelectionMode || block.isLocked
    val rowCountCaption = if (block.showsRowCount) rowCountLabel(shownRowCount = visibleRows.size, totalRowCount = rows.size) else null

    LaunchedEffect(columnDragState.isDragging) {
        if (!columnDragState.isDragging) return@LaunchedEffect
        val tableStartPx = with(density) { DatabaseSidePadding.toPx() }
        val edgeWidthPx = with(density) { ColumnAutoScrollEdgeWidth.toPx() }
        val maxStepPx = with(density) { ColumnAutoScrollMaxStep.toPx() }
        while (true) {
            withFrameNanos { }
            val pointerInViewport = columnDragState.pointerX + tableStartPx - scrollState.value
            val step = columnAutoScrollStep(pointerInViewport, tableViewportWidth.toFloat(), edgeWidthPx, maxStepPx)
            if (step != 0f) columnDragState.pointerX += scrollState.scrollBy(step)
        }
    }

    LaunchedEffect(activeView.id, block.isLocked) {
        rowSelection.stopSelecting()
    }

    LaunchedEffect(rowToFocus) {
        val newRowNoteId = rowToFocus ?: return@LaunchedEffect
        isSearchOpen = false
        searchText = ""
        if (newRowNoteId !in newRowIds) newRowIds += newRowNoteId
        rowIdsShownDespiteFilters += newRowNoteId
    }

    LaunchedEffect(block.databaseId, activeView.id, activeView.filters) {
        snapshotFlow { GlobalEditorState.tapsOutsideNewDatabaseRows }
            .drop(1)
            .collect { rowIdsShownDespiteFilters = emptySet() }
    }

    LaunchedEffect(rowToFocus, activeView.type) {
        val newRowNoteId = rowToFocus ?: return@LaunchedEffect
        if (activeView.type == DatabaseViewType.TABLE) return@LaunchedEffect
        editor.clearRowToFocus()
        editor.openRow(newRowNoteId, onOpenRow)
    }

    Box {
        Column(modifier = Modifier.fillMaxWidth().padding(vertical = DatabaseVerticalPadding)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = DatabaseSidePadding, end = HeaderEndPadding, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DatabaseTitleField(
                    title = block.title,
                    inSelectionMode = blocksEdits,
                    onTitleChange = { editor.setTitle(block.id, it) },
                    modifier = Modifier.weight(1f)
                )
            }

            if (!isDesktopPlatform) {
                DatabaseViewTabs(
                    block = block,
                    editor = editor,
                    inSelectionMode = inSelectionMode,
                    isLocked = block.isLocked,
                    runAfterKeyboardCloses = runAfterKeyboardCloses,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = DatabaseSidePadding, end = HeaderEndPadding, bottom = 12.dp)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = DatabaseSidePadding, end = HeaderEndPadding, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(HeaderButtonGap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isDesktopPlatform) {
                    DatabaseViewTabs(
                        block = block,
                        editor = editor,
                        inSelectionMode = inSelectionMode,
                        isLocked = block.isLocked,
                        runAfterKeyboardCloses = runAfterKeyboardCloses,
                        modifier = Modifier.weight(1f)
                    )
                }
                DatabaseHeaderButton(
                    label = stringResource(Res.string.database_search),
                    icon = Res.drawable.search,
                    isActive = searchText.isNotBlank(),
                    enabled = !inSelectionMode,
                    onClick = {
                        searchText = ""
                        isSearchOpen = !isSearchOpen
                    }
                ) {}
                if (!isDesktopPlatform) {
                    Spacer(modifier = Modifier.weight(1f))
                }
                if (block.isLocked) {
                    DatabaseHeaderButton(
                        label = stringResource(Res.string.database_locked),
                        icon = Res.drawable.lock,
                        isActive = true,
                        enabled = !inSelectionMode,
                        onClick = { editor.setLocked(block.id, false) }
                    ) {}
                } else {
                    DatabaseHeaderButton(
                        label = stringResource(Res.string.database_sort),
                        icon = Res.drawable.list_sort_descending,
                        isActive = activeView.sorts.isNotEmpty(),
                        enabled = !inSelectionMode,
                        onClick = { runAfterKeyboardCloses { showSortMenu = true } }
                    ) {
                        DatabaseSortMenu(
                            expanded = showSortMenu,
                            block = block,
                            editor = editor,
                            onDismiss = { showSortMenu = false }
                        )
                    }
                    DatabaseHeaderButton(
                        label = stringResource(Res.string.database_filter),
                        icon = Res.drawable.funnel,
                        isActive = activeView.filters.isNotEmpty(),
                        enabled = !inSelectionMode,
                        onClick = { runAfterKeyboardCloses { showFilterMenu = true } }
                    ) {
                        DatabaseFilterMenu(
                            expanded = showFilterMenu,
                            block = block,
                            editor = editor,
                            onDismiss = { showFilterMenu = false }
                        )
                    }
                    DatabaseHeaderButton(
                        label = stringResource(Res.string.database_settings),
                        icon = Res.drawable.sliders_horizontal,
                        isActive = false,
                        enabled = !inSelectionMode,
                        onClick = { runAfterKeyboardCloses { showSettingsMenu = true } }
                    ) {
                        DatabaseSettingsMenu(
                            expanded = showSettingsMenu,
                            block = block,
                            editor = editor,
                            onDelete = onDelete,
                            onDismiss = { showSettingsMenu = false }
                        )
                    }
                    DatabaseNewRowButton(
                        enabled = !inSelectionMode,
                        onNewRow = { editor.addRow(block.id) },
                        onOpenTemplates = { runAfterKeyboardCloses { showTemplateMenu = true } }
                    ) {
                        DatabaseTemplateMenu(
                            expanded = showTemplateMenu,
                            block = block,
                            editor = editor,
                            onOpenTemplate = onOpenRow,
                            onDismiss = { showTemplateMenu = false }
                        )
                    }
                }
            }

            if (isSearchOpen) {
                DatabaseSearchField(
                    searchText = searchText,
                    onSearchTextChange = { searchText = it },
                    onClose = {
                        isSearchOpen = false
                        searchText = ""
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = DatabaseSidePadding, end = HeaderEndPadding, bottom = 16.dp)
                )
            }

            val orderedRows = remember(visibleRows, activeView.sorts, activeView.manualRowOrder) {
                if (activeView.sorts.isEmpty()) visibleRows.inManualOrder(activeView.manualRowOrder) else visibleRows
            }

            when (activeView.type) {
                DatabaseViewType.GALLERY -> {
                    val galleryRows = orderedRows.loadedRows(loadedRowCount, newRowIds)
                    DatabaseGallery(
                        block = block,
                        view = activeView,
                        rows = galleryRows,
                        inSelectionMode = inSelectionMode,
                        canReorder = activeView.sorts.isEmpty() && !blocksEdits,
                        onOpenRow = { rowNoteId -> editor.openRow(rowNoteId, onOpenRow) },
                        onMoveRow = { rowNoteId, nextToRowId, isAfter ->
                            editor.moveRow(block.id, activeView.id, orderedRows.map { it.noteId }, rowNoteId, nextToRowId, isAfter)
                        },
                        modifier = Modifier.padding(horizontal = DatabaseSidePadding)
                    )
                    if (galleryRows.size < orderedRows.size) {
                        LoadMoreButton(
                            onClick = { loadedRowCount += activeView.loadLimit },
                            modifier = Modifier.padding(start = DatabaseSidePadding, top = 6.dp)
                        )
                    }
                    DatabaseNewRowLine(
                        showsNewButton = !blocksEdits,
                        rowCountCaption = rowCountCaption,
                        onNewRow = { editor.addRow(block.id) },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = DatabaseSidePadding)
                    )
                }
                DatabaseViewType.BOARD -> {
                    DatabaseBoard(
                        block = block,
                        view = activeView,
                        rows = visibleRows,
                        newRowIds = newRowIds,
                        inSelectionMode = inSelectionMode,
                        isLocked = block.isLocked,
                        editor = editor,
                        onOpenRow = onOpenRow,
                        runAfterKeyboardCloses = runAfterKeyboardCloses,
                        modifier = Modifier.padding(horizontal = (DatabaseSidePadding - BoardSidePaddingInset).coerceAtLeast(0.dp))
                    )
                    if (rowCountCaption != null) {
                        DatabaseNewRowLine(
                            showsNewButton = false,
                            rowCountCaption = rowCountCaption,
                            onNewRow = {},
                            modifier = Modifier.fillMaxWidth().padding(horizontal = DatabaseSidePadding)
                        )
                    }
                }
                DatabaseViewType.TABLE -> {
                    val loadedTableRows = orderedRows.loadedRows(loadedRowCount, newRowIds)
                    val shownRowIds = remember(orderedRows) { orderedRows.map { it.noteId } }
                    LaunchedEffect(shownRowIds) {
                        rowSelection.keepOnly(shownRowIds)
                    }
                    if (rowSelection.isSelecting) {
                        DatabaseSelectionBar(
                            block = block,
                            selectedRowIds = shownRowIds.filter { rowSelection.isSelected(it) },
                            shownRowIds = shownRowIds,
                            editor = editor,
                            onClearSelection = rowSelection::stopSelecting,
                            runAfterKeyboardCloses = runAfterKeyboardCloses,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = DatabaseSidePadding, end = HeaderEndPadding, bottom = 8.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { tableViewportWidth = it.width }
                            .horizontalScrollFromBackAndForwardButtons(scrollState, movesPaperGrain = false)
                            .paperGrainIgnoresScrollInside()
                            .horizontalScroll(scrollState)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = DatabaseSidePadding)) {
                            Surface(
                                shape = RectangleShape,
                                color = Color.Transparent,
                                modifier = Modifier.databaseTableOutline(
                                    color = tableBorderColor,
                                    drawsBottomLine = loadedTableRows.size < orderedRows.size
                                )
                            ) {
                                Column(
                                    modifier = Modifier.columnDropLine(
                                        dragState = columnDragState,
                                        columns = block.visibleColumnsInTableOrder(),
                                        lineColor = MaterialTheme.colorScheme.primary
                                    )
                                ) {
                                    DatabaseHeaderRow(
                                        block = block,
                                        rowCount = rows.size,
                                        inSelectionMode = blocksEdits,
                                        columnWidth = ::columnWidth,
                                        onColumnWidthDragged = { target, width -> liveColumnWidths[target.columnKey] = width },
                                        onColumnWidthChosen = ::chooseColumnWidth,
                                        dragState = columnDragState,
                                        frozenColumns = frozenColumns,
                                        tableScrollState = scrollState,
                                        rowSelection = rowSelection,
                                        shownRowIds = shownRowIds,
                                        editor = editor,
                                        runAfterKeyboardCloses = runAfterKeyboardCloses
                                    )
                                    loadedTableRows.forEach { row ->
                                        key(row.noteId) {
                                            DatabaseRowItem(
                                                row = row,
                                                database = block,
                                                shownRowIds = shownRowIds,
                                                rowCount = rows.size,
                                                columnWidth = ::columnWidth,
                                                onColumnWidthDragged = { target, width -> liveColumnWidths[target.columnKey] = width },
                                                onColumnWidthChosen = ::chooseColumnWidth,
                                                showsIcon = activeView.showsIcon,
                                                wrapsText = activeView::wrapsTextIn,
                                                frozenColumns = frozenColumns,
                                                tableScrollState = scrollState,
                                                rowSelection = rowSelection,
                                                inSelectionMode = inSelectionMode,
                                                isLocked = block.isLocked,
                                                shouldTakeFocus = rowToFocus == row.noteId,
                                                historyStepsApplied = historyStepsApplied,
                                                columnDragState = columnDragState,
                                                editor = editor,
                                                onOpenRow = onOpenRow,
                                                runAfterKeyboardCloses = runAfterKeyboardCloses,
                                                modifier = if (row.noteId in rowIdsShownDespiteFilters) {
                                                    Modifier.marksPressesAsOnNewRow()
                                                } else {
                                                    Modifier
                                                }
                                            )
                                        }
                                    }
                                    if (loadedTableRows.size < orderedRows.size) {
                                        LoadMoreButton(
                                            onClick = { loadedRowCount += activeView.loadLimit },
                                            modifier = Modifier.padding(vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            DatabaseCalculationRow(
                                block = block,
                                rows = visibleRows,
                                columnWidth = ::columnWidth,
                                columnDragState = columnDragState,
                                frozenColumns = frozenColumns,
                                tableScrollState = scrollState,
                                showsSelectionColumn = rowSelection.isSelecting
                            )
                        }
                    }

                    DatabaseNewRowLine(
                        showsNewButton = !blocksEdits,
                        rowCountCaption = rowCountCaption,
                        onNewRow = { editor.addRow(block.id) },
                        modifier = Modifier
                            .padding(horizontal = DatabaseSidePadding)
                            .widthIn(max = tableWidth)
                            .fillMaxWidth()
                    )

                    EmberrHorizontalScrollbar(
                        scrollState = scrollState,
                        modifier = Modifier.fillMaxWidth().padding(start = DatabaseSidePadding, end = DatabaseSidePadding, top = 4.dp),
                        showsWhenScrollbarsAreOff = true
                    )
                }
            }
        }

        if (inSelectionMode) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onToggleSelection
                    )
            )
        }
    }
}

private fun Modifier.marksPressesAsOnNewRow(): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        GlobalEditorState.pressStartedOnNewDatabaseRow = true
    }
}

@Composable
private fun DatabaseTitleField(
    title: String,
    inSelectionMode: Boolean,
    onTitleChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    var fieldValue by remember { mutableStateOf(TextFieldValue(title, TextRange(title.length))) }

    LaunchedEffect(title) {
        if (fieldValue.text != title) fieldValue = TextFieldValue(title, TextRange(title.length))
    }

    val titleStyle = TextStyle(
        fontFamily = fontFamilyFor(LocalEmberrFontStyle.current),
        fontSize = if (isDesktopPlatform) 24.sp else 20.sp,
        lineHeight = DatabaseTitleLineHeight,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground
    )

    BasicTextField(
        value = fieldValue,
        onValueChange = { newValue ->
            val cleanedValue = newValue.copy(text = newValue.text.replace('\n', ' ').replace('\r', ' '))
            val textChanged = cleanedValue.text != fieldValue.text
            fieldValue = cleanedValue
            if (textChanged) onTitleChange(cleanedValue.text)
        },
        enabled = !inSelectionMode,
        textStyle = titleStyle,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
        modifier = modifier.onPreviewKeyEvent { event ->
            val isEnterPress = event.key == Key.Enter && event.type == KeyEventType.KeyDown
            if (isEnterPress) focusManager.clearFocus()
            isEnterPress
        },
        decorationBox = { innerTextField ->
            Box {
                if (fieldValue.text.isEmpty()) {
                    Text(text = stringResource(Res.string.common_untitled), style = titleStyle.copy(color = MaterialTheme.colorScheme.outline))
                }
                innerTextField()
            }
        }
    )
}

@Composable
private fun DatabaseSearchField(
    searchText: String,
    onSearchTextChange: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface)

    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { focusRequester.requestFocus() }
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(Res.drawable.search),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        BasicTextField(
            value = searchText,
            onValueChange = onSearchTextChange,
            singleLine = true,
            textStyle = textStyle,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester)
                .onPreviewKeyEvent { event ->
                    val isEscapePress = event.key == Key.Escape && event.type == KeyEventType.KeyDown
                    if (isEscapePress) onClose()
                    isEscapePress
                },
            decorationBox = { innerTextField ->
                Box {
                    if (searchText.isEmpty()) {
                        Text(text = stringResource(Res.string.database_search_this_database), style = textStyle.copy(color = MaterialTheme.colorScheme.outline))
                    }
                    innerTextField()
                }
            }
        )
        IconTooltip(text = stringResource(Res.string.database_close_search)) {
            Icon(
                painter = painterResource(Res.drawable.x),
                contentDescription = stringResource(Res.string.database_close_search),
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(interactionSource = null, indication = null, onClick = onClose)
                    .padding(4.dp)
                    .size(14.dp)
            )
        }
    }
}

@Composable
private fun DatabaseHeaderButton(
    label: String,
    icon: DrawableResource,
    isActive: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    menu: @Composable () -> Unit
) {
    val color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    Box {
        IconTooltip(text = if (isDesktopPlatform) null else label) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = enabled, onClick = onClick)
                    .padding(horizontal = HeaderButtonInnerPadding, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isDesktopPlatform) {
                    Icon(
                        painter = painterResource(icon),
                        contentDescription = null,
                        tint = if (isActive) color else databaseInlineIconTint(mobileTint = color),
                        modifier = Modifier.size(DatabaseInlineIconSize)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = label, style = MaterialTheme.typography.bodyLarge, color = color, maxLines = 1)
                } else {
                    Icon(painter = painterResource(icon), contentDescription = label, tint = color, modifier = Modifier.size(18.dp))
                }
            }
        }
        menu()
    }
}

@Composable
private fun DatabaseNewRowButton(
    enabled: Boolean,
    onNewRow: () -> Unit,
    onOpenTemplates: () -> Unit,
    menu: @Composable () -> Unit
) {
    Box(modifier = Modifier.padding(start = HeaderButtonInnerPadding)) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(NewItemButtonColor),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconTooltip(text = stringResource(Res.string.database_new_note)) {
                Icon(
                    painter = painterResource(Res.drawable.plus),
                    contentDescription = stringResource(Res.string.database_new_row),
                    tint = Color.White,
                    modifier = Modifier
                        .clickable(enabled = enabled, onClick = onNewRow)
                        .padding(horizontal = 7.dp, vertical = 5.dp)
                        .size(18.dp)
                )
            }
            IconTooltip(text = stringResource(Res.string.database_templates)) {
                Icon(
                    painter = painterResource(Res.drawable.chevron_down),
                    contentDescription = stringResource(Res.string.database_templates),
                    tint = Color.White,
                    modifier = Modifier
                        .clickable(enabled = enabled, onClick = onOpenTemplates)
                        .padding(start = 5.dp, end = 4.dp, top = 6.dp)
                        .size(22.dp)
                )
            }
        }
        menu()
    }
}

@Composable
private fun DatabaseNewRowLine(
    showsNewButton: Boolean,
    rowCountCaption: String?,
    onNewRow: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        if (showsNewButton) {
            DatabaseAddRowButton(onClick = onNewRow)
        }
        if (rowCountCaption != null) {
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = rowCountCaption,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(top = 6.dp, end = 8.dp)
            )
        }
    }
}

@Composable
private fun rowCountLabel(shownRowCount: Int, totalRowCount: Int): String =
    if (shownRowCount == totalRowCount) {
        rowCountText(totalRowCount)
    } else {
        pluralStringResource(Res.plurals.database_shown_of_total_rows, totalRowCount, shownRowCount, totalRowCount)
    }

@Composable
internal fun DatabaseAddRowButton(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .padding(top = 6.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(Res.drawable.plus),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(7.dp))
        Text(text = stringResource(Res.string.database_new), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}
