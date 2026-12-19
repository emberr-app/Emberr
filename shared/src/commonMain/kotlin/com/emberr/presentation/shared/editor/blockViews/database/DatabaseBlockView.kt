// The database block in the editor: its view tabs, header, search and the active Table, Gallery, Board, List or Calendar view.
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
import androidx.compose.foundation.layout.height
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
import com.emberr.presentation.shared.components.visuals.wholePixelLineWidth
import com.emberr.presentation.shared.components.visuals.wholePixelWidth
import androidx.compose.ui.graphics.Color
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
import com.emberr.domain.database.listGroupColumn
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
import com.emberr.presentation.shared.editor.blockViews.database.board.DatabaseBoard
import com.emberr.presentation.shared.editor.blockViews.database.calendar.DatabaseCalendar
import com.emberr.presentation.shared.editor.blockViews.database.list.DatabaseList
import com.emberr.presentation.shared.editor.blockViews.database.gallery.DatabaseGallery
import com.emberr.presentation.shared.editor.blockViews.database.menus.DatabaseFilterMenu
import com.emberr.presentation.shared.editor.blockViews.database.menus.DatabaseSettingsMenu
import com.emberr.presentation.shared.editor.blockViews.database.menus.DatabaseSortMenu
import com.emberr.presentation.shared.editor.blockViews.database.menus.DatabaseTemplateMenu
import com.emberr.presentation.shared.editor.blockViews.database.table.DatabaseCalculationRow
import com.emberr.presentation.shared.editor.blockViews.database.table.DatabaseColumnDragState
import com.emberr.presentation.shared.editor.blockViews.database.table.DatabaseHeaderRow
import com.emberr.presentation.shared.editor.blockViews.database.table.DatabaseRowItem
import com.emberr.presentation.shared.editor.blockViews.database.table.DatabaseRowSelection
import com.emberr.presentation.shared.editor.blockViews.database.table.DatabaseSelectionBar
import com.emberr.presentation.shared.editor.blockViews.database.table.DatabaseSelectionColumnWidth
import com.emberr.presentation.shared.editor.blockViews.database.table.columnDropLine
import com.emberr.presentation.shared.editor.blockViews.database.timeline.DatabaseTimeline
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
internal val DatabaseTableBorderWidth = 0.8.dp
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
private val DatabaseTitleFontSize = if (isDesktopPlatform) 24.sp else 20.sp
private val SmallButtonShape = RoundedCornerShape(8.dp)
private val TitleRowBottomGap = 12.dp
private val ViewTabsBottomGap = 12.dp
private val HeaderButtonsBottomGap = 16.dp
private val SearchFieldBottomGap = 16.dp
private val SelectionBarBottomGap = 8.dp
private val LoadMoreVerticalPadding = 2.dp
private val TableScrollbarTopPadding = 4.dp
private val SearchFieldCornerRadius = 12.dp
private val SearchFieldHorizontalPadding = 10.dp
private val SearchFieldVerticalPadding = 6.dp
private val SearchIconSize = 16.dp
private val SearchIconGap = 8.dp
private const val SearchCloseIconAlpha = 0.6f
private val SearchCloseIconPadding = 4.dp
private val SearchCloseIconSize = 14.dp
private val HeaderButtonVerticalPadding = 6.dp
private val HeaderButtonLabelGap = 6.dp
private val MobileHeaderIconSize = 18.dp
private val NewButtonPlusHorizontalPadding = 7.dp
private val NewButtonPlusVerticalPadding = 5.dp
private val NewButtonPlusIconSize = 18.dp
private val NewButtonArrowStartPadding = 5.dp
private val NewButtonArrowEndPadding = 4.dp
private val NewButtonArrowTopPadding = 6.dp
private val NewButtonArrowIconSize = 22.dp
private val LoadMoreTopPadding = 6.dp
private val RowCountTopPadding = 6.dp
private val RowCountEndPadding = 8.dp
private val AddRowButtonTopPadding = 6.dp
private val AddRowButtonHorizontalPadding = 8.dp
private val AddRowButtonVerticalPadding = 7.dp
private val AddRowButtonIconSize = 16.dp
private val AddRowButtonIconGap = 7.dp

/** Returns a new column's starting width: wider for the Notes title column than for property columns. */
internal fun defaultColumnWidth(target: DatabaseColumnTarget): Int =
    if (target == DatabaseColumnTarget.NotesTitle) NotesColumnDefaultWidth else PropertyColumnDefaultWidth

/** Draws a table cell's lines on its right and below it. */
internal fun Modifier.databaseCellLines(color: Color): Modifier = drawBehind {
    drawEdgesInside(color, wholePixelLineWidth(DatabaseTableBorderWidth), right = true, bottom = true)
}

/** Draws only the line below a cell, for header cells and the gutter column. */
internal fun Modifier.databaseBottomLine(color: Color): Modifier = drawBehind {
    drawEdgesInside(color, wholePixelLineWidth(DatabaseTableBorderWidth), bottom = true)
}

/** Shows a database block: its view tabs, header buttons, search, and the rows in the active view. */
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

    // Keeps the block composed while it scrolls off screen, so its state survives, and lets go when it leaves.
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

/** Shows a loaded database block: its title, header buttons, search and the active view's rows. */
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

    /** Returns a column's saved width: this device's own width first, then the note's on desktop, then the default. */
    fun savedColumnWidth(target: DatabaseColumnTarget): Int {
        val widthSavedInTheNote = if (isDesktopPlatform) block.columnWidths[target.columnKey] else null
        val widthSavedOnThisDevice = deviceLayout.columnWidths[target.columnKey]
        return when {
            widthSavedOnThisDevice != null -> widthSavedOnThisDevice
            widthSavedInTheNote != null -> widthSavedInTheNote
            else -> defaultColumnWidth(target)
        }
    }

    /** Returns a column's width, using the width it is being dragged to while a resize is in progress. */
    fun columnWidth(target: DatabaseColumnTarget): Int =
        liveColumnWidths[target.columnKey] ?: savedColumnWidth(target)

    /** Saves the width a column was resized to on this device, or drops the live width when it did not change. */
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

    // Scrolls the table sideways while a dragged column is near its left or right edge.
    LaunchedEffect(columnDragState.isDragging) {
        if (!columnDragState.isDragging) return@LaunchedEffect
        val tableStartPx = with(density) { DatabaseSidePadding.toPx() }
        val edgeWidthPx = with(density) { ColumnAutoScrollEdgeWidth.toPx() }
        val maxStepPx = with(density) { ColumnAutoScrollMaxStep.toPx() }
        while (true) {
            withFrameNanos { }
            val pointerInViewport = columnDragState.pointerX + tableStartPx - scrollState.value
            val step = edgeAutoScrollStep(pointerInViewport, tableViewportWidth.toFloat(), edgeWidthPx, maxStepPx)
            if (step != 0f) columnDragState.pointerX += scrollState.scrollBy(step)
        }
    }

    // Stops selecting rows when the view changes or the database is locked.
    LaunchedEffect(activeView.id, block.isLocked) {
        rowSelection.stopSelecting()
    }

    // Clears the search and keeps a newly added row shown, even when the filters would hide it.
    LaunchedEffect(rowToFocus) {
        val newRowNoteId = rowToFocus ?: return@LaunchedEffect
        isSearchOpen = false
        searchText = ""
        if (newRowNoteId !in newRowIds) newRowIds += newRowNoteId
        rowIdsShownDespiteFilters += newRowNoteId
    }

    // Lets the filters hide new rows again once the user taps outside them.
    LaunchedEffect(block.databaseId, activeView.id, activeView.filters) {
        snapshotFlow { GlobalEditorState.tapsOutsideNewDatabaseRows }
            .drop(1)
            .collect { rowIdsShownDespiteFilters = emptySet() }
    }

    // Opens a newly added row in every view except Table, where its title is typed in place.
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
                    .padding(start = DatabaseSidePadding, end = HeaderEndPadding, bottom = TitleRowBottomGap),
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
                        .padding(start = DatabaseSidePadding, end = HeaderEndPadding, bottom = ViewTabsBottomGap)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = DatabaseSidePadding, end = HeaderEndPadding, bottom = HeaderButtonsBottomGap),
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
                        onClick = { editor.setLocked(block.id, false) },
                        showsLabelOnDesktop = true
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
                        .padding(start = DatabaseSidePadding, end = HeaderEndPadding, bottom = SearchFieldBottomGap)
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
                    DatabaseLoadMoreAndNewRowLine(
                        hasMoreRows = galleryRows.size < orderedRows.size,
                        showsNewButton = !blocksEdits,
                        rowCountCaption = rowCountCaption,
                        onLoadMore = { loadedRowCount += activeView.loadLimit },
                        onNewRow = { editor.addRow(block.id) }
                    )
                }
                DatabaseViewType.LIST -> {
                    val listRows = orderedRows.loadedRows(loadedRowCount, newRowIds)
                    DatabaseList(
                        block = block,
                        view = activeView,
                        rows = listRows,
                        inSelectionMode = inSelectionMode,
                        canReorder = activeView.sorts.isEmpty() && !blocksEdits && block.listGroupColumn(activeView) == null,
                        editor = editor,
                        onOpenRow = { rowNoteId -> editor.openRow(rowNoteId, onOpenRow) },
                        onMoveRow = { rowNoteId, nextToRowId, isAfter ->
                            editor.moveRow(block.id, activeView.id, orderedRows.map { it.noteId }, rowNoteId, nextToRowId, isAfter)
                        },
                        modifier = Modifier.padding(horizontal = DatabaseSidePadding)
                    )
                    DatabaseLoadMoreAndNewRowLine(
                        hasMoreRows = listRows.size < orderedRows.size,
                        showsNewButton = !blocksEdits,
                        rowCountCaption = rowCountCaption,
                        onLoadMore = { loadedRowCount += activeView.loadLimit },
                        onNewRow = { editor.addRow(block.id) }
                    )
                }
                DatabaseViewType.CALENDAR -> {
                    DatabaseCalendar(
                        block = block,
                        view = activeView,
                        rows = orderedRows,
                        inSelectionMode = inSelectionMode,
                        blocksEdits = blocksEdits,
                        editor = editor,
                        onOpenRow = { rowNoteId -> editor.openRow(rowNoteId, onOpenRow) },
                        runAfterKeyboardCloses = runAfterKeyboardCloses,
                        modifier = Modifier.padding(horizontal = DatabaseSidePadding)
                    )
                    DatabaseRowCountLine(rowCountCaption = rowCountCaption)
                }
                DatabaseViewType.TIMELINE -> {
                    DatabaseTimeline(
                        block = block,
                        view = activeView,
                        rows = orderedRows,
                        inSelectionMode = inSelectionMode,
                        blocksEdits = blocksEdits,
                        rowCountCaption = rowCountCaption,
                        editor = editor,
                        onOpenRow = { rowNoteId -> editor.openRow(rowNoteId, onOpenRow) },
                        runAfterKeyboardCloses = runAfterKeyboardCloses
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
                    DatabaseRowCountLine(rowCountCaption = rowCountCaption)
                }
                DatabaseViewType.TABLE -> {
                    val loadedTableRows = orderedRows.loadedRows(loadedRowCount, newRowIds)
                    val shownRowIds = remember(orderedRows) { orderedRows.map { it.noteId } }
                    // Drops rows from the selection once they are no longer shown.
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
                                .padding(start = DatabaseSidePadding, end = HeaderEndPadding, bottom = SelectionBarBottomGap)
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
                                        modifier = Modifier.padding(vertical = LoadMoreVerticalPadding)
                                    )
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
                        modifier = Modifier.fillMaxWidth().padding(start = DatabaseSidePadding, end = DatabaseSidePadding, top = TableScrollbarTopPadding),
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

/** Notes that a press began on a newly added row, so the editor doesn't count it as a tap outside the new rows. */
private fun Modifier.marksPressesAsOnNewRow(): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        GlobalEditorState.pressStartedOnNewDatabaseRow = true
    }
}

/** Shows the database's one-line title field, with "Untitled" as a placeholder and Enter closing the keyboard. */
@Composable
private fun DatabaseTitleField(
    title: String,
    inSelectionMode: Boolean,
    onTitleChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    var fieldValue by remember { mutableStateOf(TextFieldValue(title, TextRange(title.length))) }

    // Copies a title changed from outside the field, such as by undo or sync, into it with the cursor at the end.
    LaunchedEffect(title) {
        if (fieldValue.text != title) fieldValue = TextFieldValue(title, TextRange(title.length))
    }

    val titleStyle = TextStyle(
        fontFamily = fontFamilyFor(LocalEmberrFontStyle.current),
        fontSize = DatabaseTitleFontSize,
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

/** Shows the rounded search box that filters rows by text and takes focus as soon as it opens. */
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

    // Waits one frame so the field is placed, then focuses it so typing starts right away.
    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { focusRequester.requestFocus() }
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(SearchFieldCornerRadius))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = SearchFieldHorizontalPadding, vertical = SearchFieldVerticalPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(Res.drawable.search),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(SearchIconSize)
        )
        Spacer(modifier = Modifier.width(SearchIconGap))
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
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = SearchCloseIconAlpha),
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(interactionSource = null, indication = null, onClick = onClose)
                    .padding(SearchCloseIconPadding)
                    .size(SearchCloseIconSize)
            )
        }
    }
}

/** Shows a header button such as Filter or Sort as an icon with its name in a tooltip, colored when active; [showsLabelOnDesktop] writes the name beside it. */
@Composable
private fun DatabaseHeaderButton(
    label: String,
    icon: DrawableResource,
    isActive: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    showsLabelOnDesktop: Boolean = false,
    menu: @Composable () -> Unit
) {
    val color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    val showsLabel = isDesktopPlatform && showsLabelOnDesktop
    Box {
        IconTooltip(text = if (showsLabel) null else label) {
            Row(
                modifier = Modifier
                    .clip(SmallButtonShape)
                    .clickable(enabled = enabled, onClick = onClick)
                    .padding(horizontal = HeaderButtonInnerPadding, vertical = HeaderButtonVerticalPadding),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isDesktopPlatform) {
                    Icon(
                        painter = painterResource(icon),
                        contentDescription = if (showsLabel) null else label,
                        tint = if (isActive) color else databaseInlineIconTint(mobileTint = color),
                        modifier = Modifier.size(DatabaseInlineIconSize)
                    )
                    if (showsLabel) {
                        Spacer(modifier = Modifier.width(HeaderButtonLabelGap))
                        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = color, maxLines = 1)
                    }
                } else {
                    Icon(painter = painterResource(icon), contentDescription = label, tint = color, modifier = Modifier.size(MobileHeaderIconSize))
                }
            }
        }
        menu()
    }
}

/** Shows the colored New button: the plus adds a row and the arrow opens the templates menu. */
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
                .clip(SmallButtonShape)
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
                        .padding(horizontal = NewButtonPlusHorizontalPadding, vertical = NewButtonPlusVerticalPadding)
                        .size(NewButtonPlusIconSize)
                )
            }
            IconTooltip(text = stringResource(Res.string.database_templates)) {
                Icon(
                    painter = painterResource(Res.drawable.chevron_down),
                    contentDescription = stringResource(Res.string.database_templates),
                    tint = Color.White,
                    modifier = Modifier
                        .clickable(enabled = enabled, onClick = onOpenTemplates)
                        .padding(start = NewButtonArrowStartPadding, end = NewButtonArrowEndPadding, top = NewButtonArrowTopPadding)
                        .size(NewButtonArrowIconSize)
                )
            }
        }
        menu()
    }
}

/** Shows the Load more button when rows are left to load, then the line with the New button and the row count. */
@Composable
private fun DatabaseLoadMoreAndNewRowLine(
    hasMoreRows: Boolean,
    showsNewButton: Boolean,
    rowCountCaption: String?,
    onLoadMore: () -> Unit,
    onNewRow: () -> Unit
) {
    if (hasMoreRows) {
        LoadMoreButton(
            onClick = onLoadMore,
            modifier = Modifier.padding(start = DatabaseSidePadding, top = LoadMoreTopPadding)
        )
    }
    DatabaseNewRowLine(
        showsNewButton = showsNewButton,
        rowCountCaption = rowCountCaption,
        onNewRow = onNewRow,
        modifier = Modifier.fillMaxWidth().padding(horizontal = DatabaseSidePadding)
    )
}

/** Shows only the row count under a view that has no New button of its own, or nothing when the count is hidden. */
@Composable
private fun DatabaseRowCountLine(rowCountCaption: String?) {
    if (rowCountCaption == null) return
    DatabaseNewRowLine(
        showsNewButton = false,
        rowCountCaption = rowCountCaption,
        onNewRow = {},
        modifier = Modifier.fillMaxWidth().padding(horizontal = DatabaseSidePadding)
    )
}

/** Shows the line under the rows with the New button on the left, and the row count and [endContent] on the right, [endContent]'s text on the New button's baseline. */
@Composable
internal fun DatabaseNewRowLine(
    showsNewButton: Boolean,
    rowCountCaption: String?,
    onNewRow: () -> Unit,
    modifier: Modifier = Modifier,
    endContent: (@Composable () -> Unit)? = null
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        val sharesNewButtonBaseline = if (endContent != null) Modifier.alignByBaseline() else Modifier
        if (showsNewButton) {
            DatabaseAddRowButton(onClick = onNewRow, modifier = sharesNewButtonBaseline)
        }
        if (rowCountCaption != null || endContent != null) {
            Spacer(modifier = Modifier.weight(1f))
        }
        if (rowCountCaption != null) {
            Text(
                text = rowCountCaption,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(top = RowCountTopPadding, end = RowCountEndPadding)
            )
        }
        if (endContent != null) {
            Box(modifier = Modifier.alignByBaseline()) {
                endContent()
            }
        }
    }
}

/** Returns the row count caption: "N rows", or "N of M rows" when a filter or search hides some. */
@Composable
private fun rowCountLabel(shownRowCount: Int, totalRowCount: Int): String =
    if (shownRowCount == totalRowCount) {
        rowCountText(totalRowCount)
    } else {
        pluralStringResource(Res.plurals.database_shown_of_total_rows, totalRowCount, shownRowCount, totalRowCount)
    }

/** Shows a thin full-width line in the table's line color and thickness, between list rows or calendar sections. */
@Composable
internal fun DatabaseDividerLine(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxWidth().height(wholePixelWidth(DatabaseTableBorderWidth)).background(tableGridLineColor))
}

/** Shows the plain "+ New" button that adds a row under a view. */
@Composable
internal fun DatabaseAddRowButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .padding(top = AddRowButtonTopPadding)
            .clip(SmallButtonShape)
            .clickable(onClick = onClick)
            .padding(horizontal = AddRowButtonHorizontalPadding, vertical = AddRowButtonVerticalPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(Res.drawable.plus),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(AddRowButtonIconSize)
        )
        Spacer(modifier = Modifier.width(AddRowButtonIconGap))
        Text(text = stringResource(Res.string.database_new), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}
