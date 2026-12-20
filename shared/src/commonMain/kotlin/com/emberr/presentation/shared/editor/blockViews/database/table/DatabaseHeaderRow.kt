// The header row of the database Table view: column names, their menus, resizing, moving and adding columns.
package com.emberr.presentation.shared.editor.blockViews.database.table

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.controls.ColumnWidthSlider
import com.emberr.presentation.shared.components.layout.WidthResizeHandle
import com.emberr.presentation.shared.components.visuals.SelectedCellOutlineWidth
import com.emberr.presentation.shared.components.visuals.SelectedCellShape
import com.emberr.presentation.shared.components.visuals.wholePixelWidth
import com.emberr.presentation.shared.editor.blockViews.opensMenuOnRightClick
import com.emberr.domain.database.activeView
import com.emberr.domain.database.builtInPropertiesNotYetAdded
import com.emberr.domain.database.columnAfter
import com.emberr.domain.database.canFormatNumbersIn
import com.emberr.domain.database.customPropertiesNotShown
import com.emberr.domain.database.isFormulaColumn
import com.emberr.domain.database.isPropertyNameTaken
import com.emberr.domain.database.newDatabaseFilter
import com.emberr.domain.database.sharedPropertiesNotYetAdded
import com.emberr.domain.database.visibleColumnsInTableOrder
import com.emberr.domain.database.withFilterAddedOrChanged
import com.emberr.domain.database.withTextWrapIn
import com.emberr.domain.database.wrapsTextIn
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.DatabaseCustomProperty
import com.emberr.domain.model.DatabaseSort
import com.emberr.domain.model.PropertyValueType
import com.emberr.domain.model.columnKey
import com.emberr.domain.model.customPropertyWithId
import com.emberr.domain.model.valueTypeOf
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.properties.PropertyEditor
import com.emberr.presentation.properties.PropertyEditorState
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheetAction
import com.emberr.presentation.shared.components.controls.EmberrSwitch
import com.emberr.presentation.shared.components.sheets.EmberrSearchSheetBody
import com.emberr.presentation.shared.components.controls.EmberrTextField
import com.emberr.presentation.shared.components.menus.MenuAtTap
import com.emberr.presentation.shared.components.menus.menuTapAnchor
import com.emberr.presentation.shared.components.menus.rememberMenuTapAnchor
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuSaveDelay
import com.emberr.presentation.shared.editor.blockViews.property.iconResource
import com.emberr.ui.theme.tableGridLineColor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.arrow_down
import emberr.shared.generated.resources.arrow_left
import emberr.shared.generated.resources.arrow_right
import emberr.shared.generated.resources.arrow_up
import emberr.shared.generated.resources.funnel
import emberr.shared.generated.resources.list_sort_descending
import emberr.shared.generated.resources.pen
import emberr.shared.generated.resources.plus
import emberr.shared.generated.resources.textalign_justifycenter2
import emberr.shared.generated.resources.trash
import org.jetbrains.compose.resources.painterResource
import com.emberr.presentation.shared.editor.blockViews.property.displayName
import com.emberr.presentation.shared.editor.blockViews.database.rows.DatabaseRowSelection
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseBlockEditor
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseCellHorizontalPadding
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseCellMinHeight
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseCellVerticalPadding
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseEditFormulaOption
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseFilterEditor
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseGutterWidth
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseInlineIconSize
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenu
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuContent
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuLayer
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuOption
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuSectionDivider
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuSectionLabel
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseNewPropertyPage
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseNumberFormatOption
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseOptionIcon
import com.emberr.presentation.shared.editor.blockViews.database.DesktopDatabaseMenuMaxWidth
import com.emberr.presentation.shared.editor.blockViews.database.MaximumColumnWidth
import com.emberr.presentation.shared.editor.blockViews.database.MinimumColumnWidth
import com.emberr.presentation.shared.editor.blockViews.database.databaseBottomLine
import com.emberr.presentation.shared.editor.blockViews.database.databaseInlineIconTint
import com.emberr.presentation.shared.editor.blockViews.database.displayLabelOf
import com.emberr.presentation.shared.editor.blockViews.database.doesNotWidenMenu
import com.emberr.presentation.shared.editor.blockViews.database.draggedColumnBackground
import com.emberr.presentation.shared.editor.blockViews.database.iconOf
import com.emberr.presentation.shared.editor.blockViews.database.rememberSharedProperties
import emberr.shared.generated.resources.database_add_property
import emberr.shared.generated.resources.database_column_width
import emberr.shared.generated.resources.database_edit_named
import emberr.shared.generated.resources.database_edit_property
import emberr.shared.generated.resources.database_filter
import emberr.shared.generated.resources.database_filtered
import emberr.shared.generated.resources.database_from_properties
import emberr.shared.generated.resources.database_in_this_database
import emberr.shared.generated.resources.database_insert_column_left
import emberr.shared.generated.resources.database_insert_column_right
import emberr.shared.generated.resources.database_new_property
import emberr.shared.generated.resources.database_remove_column
import emberr.shared.generated.resources.database_search_properties
import emberr.shared.generated.resources.database_sort
import emberr.shared.generated.resources.database_sort_ascending
import emberr.shared.generated.resources.database_sort_descending
import emberr.shared.generated.resources.database_wrap_cell_text
import emberr.shared.generated.resources.editor_table_add_column
import org.jetbrains.compose.resources.stringResource
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.delay

private val HeaderIconGap = 8.dp
private val FilteredMarkGap = 6.dp
private val FilteredMarkSize = 12.dp
private val AddColumnIconSize = 17.dp
private const val EditPropertyIconAlpha = 0.5f
private val EditPropertyIconPadding = 4.dp
private val EditPropertyIconSize = 16.dp

/** Shows the Table view's header row: the select-all box while selecting, one header per column, and the add-column button. */
@Composable
internal fun DatabaseHeaderRow(
    block: DatabaseBlock,
    rowCount: Int,
    inSelectionMode: Boolean,
    columnWidth: (DatabaseColumnTarget) -> Int,
    onColumnWidthDragged: (DatabaseColumnTarget, Int) -> Unit,
    onColumnWidthChosen: (DatabaseColumnTarget, Int) -> Unit,
    dragState: DatabaseColumnDragState,
    frozenColumns: Set<DatabaseColumnTarget>,
    tableScrollState: ScrollState,
    rowSelection: DatabaseRowSelection,
    shownRowIds: List<String>,
    editor: DatabaseBlockEditor,
    runAfterKeyboardCloses: (() -> Unit) -> Unit
) {
    val headerColumns = block.visibleColumnsInTableOrder()
    val frozenBackground = MaterialTheme.colorScheme.background
    val allShownRowsAreSelected = shownRowIds.isNotEmpty() && shownRowIds.all { rowSelection.isSelected(it) }
    val latestHeaderColumns by rememberUpdatedState(headerColumns)

    /** Moves the dragged column before the column it was dropped on, when that changes its place. */
    fun dropDraggedColumn() {
        val draggedColumn = dragState.draggedColumn ?: return
        val columnsNow = latestHeaderColumns
        val beforeColumn = columnToDropBefore(columnsNow, dragState.headerSpans, dragState.pointerX)
        dragState.reset()
        if (!dropKeepsColumnInPlace(columnsNow, draggedColumn, beforeColumn)) {
            editor.moveColumnBefore(block.id, draggedColumn, beforeColumn)
        }
    }

    Row(modifier = Modifier.height(IntrinsicSize.Max)) {
        if (rowSelection.isSelecting) {
            DatabaseRowCheckboxCell(
                isChecked = allShownRowsAreSelected,
                enabled = !inSelectionMode,
                onToggle = { if (allShownRowsAreSelected) rowSelection.unselectAll() else rowSelection.selectAll(shownRowIds) },
                isInHeader = true,
                modifier = Modifier.staysInPlaceWhileScrolling(frozenColumns.isNotEmpty(), tableScrollState, frozenBackground)
            )
        }
        headerColumns.forEach { column ->
            key(column.columnKey) {
                DatabaseColumnHeader(
                    block = block,
                    column = column,
                    isFrozen = column in frozenColumns,
                    tableScrollState = tableScrollState,
                    frozenBackground = frozenBackground,
                    width = columnWidth(column),
                    rowCount = rowCount,
                    inSelectionMode = inSelectionMode,
                    onWidthDragged = { onColumnWidthDragged(column, it) },
                    onWidthChosen = { onColumnWidthChosen(column, it) },
                    dragState = dragState,
                    onDrop = ::dropDraggedColumn,
                    editor = editor,
                    runAfterKeyboardCloses = runAfterKeyboardCloses
                )
            }
        }
        DatabaseAddColumnButton(
            block = block,
            rowCount = rowCount,
            inSelectionMode = inSelectionMode,
            editor = editor,
            runAfterKeyboardCloses = runAfterKeyboardCloses
        )
    }
}

/** Shows one column's header: its name and icon, its menu, and dragging to resize or move the column. */
@Composable
private fun DatabaseColumnHeader(
    block: DatabaseBlock,
    column: DatabaseColumnTarget,
    isFrozen: Boolean,
    tableScrollState: ScrollState,
    frozenBackground: Color,
    width: Int,
    rowCount: Int,
    inSelectionMode: Boolean,
    onWidthDragged: (Int) -> Unit,
    onWidthChosen: (Int) -> Unit,
    dragState: DatabaseColumnDragState,
    onDrop: () -> Unit,
    editor: DatabaseBlockEditor,
    runAfterKeyboardCloses: (() -> Unit) -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    var removalToConfirm by remember { mutableStateOf<DatabaseRemoval?>(null) }
    val lineColor = tableGridLineColor
    val canOpenMenu = !inSelectionMode
    val latestOnDrop by rememberUpdatedState(onDrop)
    val tapAnchor = rememberMenuTapAnchor()

    Box(
        modifier = Modifier
            .onPlaced { coordinates ->
                val headerLeft = coordinates.positionInParent().x
                val span = HeaderSpan(left = headerLeft, right = headerLeft + coordinates.size.width)
                if (dragState.headerSpans[column] != span) dragState.headerSpans[column] = span
            }
            .staysInPlaceWhileScrolling(isFrozen, tableScrollState, frozenBackground)
            .raisedWhileColumnDragged(dragState, column)
            .menuTapAnchor(tapAnchor)
            .opensMenuOnRightClick(isEnabled = canOpenMenu) { runAfterKeyboardCloses { showMenu = true } }
            .width(width.dp)
            .fillMaxHeight()
            .defaultMinSize(minHeight = DatabaseCellMinHeight)
            .clickable(enabled = canOpenMenu) { runAfterKeyboardCloses { showMenu = true } }
            .columnDragGesture(dragState, column, isEnabled = canOpenMenu, onDrop = { latestOnDrop() })
            .then(
                if (showMenu && isDesktopPlatform) {
                    Modifier.border(wholePixelWidth(SelectedCellOutlineWidth), MaterialTheme.colorScheme.primary, SelectedCellShape)
                } else {
                    Modifier
                }
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .followsColumnDrag(dragState, column, draggedColumnBackground())
                .databaseBottomLine(lineColor),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                modifier = Modifier.padding(horizontal = DatabaseCellHorizontalPadding, vertical = DatabaseCellVerticalPadding),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(block.iconOf(column)),
                    contentDescription = null,
                    tint = databaseInlineIconTint(mobileTint = MaterialTheme.colorScheme.outline),
                    modifier = Modifier.size(DatabaseInlineIconSize)
                )
                Spacer(modifier = Modifier.width(HeaderIconGap))
                Text(
                    text = block.displayLabelOf(column),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (block.activeView().filters.any { it.target == column }) {
                    Spacer(modifier = Modifier.width(FilteredMarkGap))
                    Icon(
                        painter = painterResource(Res.drawable.funnel),
                        contentDescription = stringResource(Res.string.database_filtered),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(FilteredMarkSize)
                    )
                }
            }
        }

        if (isDesktopPlatform && !inSelectionMode) {
            WidthResizeHandle(
                widthInDp = width,
                widthRangeInDp = MinimumColumnWidth..MaximumColumnWidth,
                onWidthDragged = onWidthDragged,
                onWidthChosen = onWidthChosen,
                modifier = Modifier.align(Alignment.CenterEnd)
            )
        }

        val columnMenu = @Composable {
            DatabaseColumnMenu(
                expanded = showMenu,
                block = block,
                column = column,
                width = width,
                onWidthDragged = onWidthDragged,
                onWidthChosen = onWidthChosen,
                editor = editor,
                askToRemove = { removalToConfirm = it },
                onDismiss = { showMenu = false }
            )
        }
        if (isDesktopPlatform) {
            MenuAtTap(tapAnchor, menuWidth = DesktopDatabaseMenuMaxWidth) { columnMenu() }
        } else {
            columnMenu()
        }
        removalToConfirm?.let { removal ->
            DatabaseRemovalDialog(removal = removal, block = block, rowCount = rowCount, editor = editor, onDismiss = { removalToConfirm = null })
        }
    }
}

/** Shows a column's menu: sort, filter, calculate, number format or formula, width, edit property and remove column. */
@Composable
private fun DatabaseColumnMenu(
    expanded: Boolean,
    block: DatabaseBlock,
    column: DatabaseColumnTarget,
    width: Int,
    onWidthDragged: (Int) -> Unit,
    onWidthChosen: (Int) -> Unit,
    editor: DatabaseBlockEditor,
    askToRemove: (DatabaseRemoval) -> Unit,
    onDismiss: () -> Unit
) {
    val label = block.displayLabelOf(column)
    val customProperty = block.customPropertyOf(column)
    val view = block.activeView()
    val canRemoveColumn = column != DatabaseColumnTarget.NotesTitle

    DatabaseMenu(
        expanded = expanded,
        title = label,
        onDismiss = onDismiss,
        mobileHeaderAction = if (canRemoveColumn) {
            EmberrBottomSheetAction(
                icon = painterResource(Res.drawable.trash),
                contentDescription = stringResource(Res.string.database_remove_column),
                tint = MaterialTheme.colorScheme.error,
                closesSheet = true,
                onClick = { askToRemove(DatabaseRemoval.Column(column)) }
            )
        } else {
            null
        }
    ) { closeMenuAnd ->
        if (!isDesktopPlatform) {
            DatabaseMenuContent {
                ColumnWidthSlider(
                    label = stringResource(Res.string.database_column_width),
                    width = width,
                    widthRange = MinimumColumnWidth..MaximumColumnWidth,
                    onWidthDragged = onWidthDragged,
                    onWidthChosen = onWidthChosen
                )
            }
            DatabaseMenuSectionDivider()
        }
        if (customProperty != null) {
            DatabaseMenuLayer(
                title = stringResource(Res.string.database_edit_property),
                showsCloseButton = false,
                anchor = { openLayer ->
                    DatabaseMenuOption(
                        label = stringResource(Res.string.database_edit_property),
                        icon = { DatabaseOptionIcon(Res.drawable.pen) },
                        onClick = openLayer
                    )
                }
            ) { closeLayerAnd ->
                DatabaseEditPropertyPage(
                    block = block,
                    property = customProperty,
                    editor = editor,
                    onCancel = { closeLayerAnd { } },
                    closeAnd = { action -> closeLayerAnd { closeMenuAnd(action) } },
                    askToRemove = askToRemove
                )
            }
        }
        if (block.isFormulaColumn(column)) {
            DatabaseEditFormulaOption(block = block, column = column, editor = editor, closeMenuAnd = closeMenuAnd)
        }
        if (block.canFormatNumbersIn(column)) {
            DatabaseNumberFormatOption(block = block, column = column, editor = editor)
        }
        DatabaseCalculateOption(block = block, column = column, editor = editor)

        DatabaseMenuSectionDivider()
        DatabaseColumnFilterOption(block = block, column = column, editor = editor)
        DatabaseMenuLayer(
            title = stringResource(Res.string.database_sort),
            anchor = { openLayer ->
                DatabaseMenuOption(
                    label = stringResource(Res.string.database_sort),
                    icon = { DatabaseOptionIcon(Res.drawable.list_sort_descending) },
                    onClick = openLayer
                )
            }
        ) { closeLayerAnd ->
            val ascendingSort = DatabaseSort(target = column, isDescending = false)
            val descendingSort = DatabaseSort(target = column, isDescending = true)
            /** Closes both menus and sorts the view by [sort] alone. */
            fun sortBy(sort: DatabaseSort) = closeLayerAnd { closeMenuAnd { editor.setSorts(block.id, view.id, listOf(sort)) } }

            DatabaseMenuOption(
                label = stringResource(Res.string.database_sort_ascending),
                isSelected = ascendingSort in view.sorts,
                icon = { DatabaseOptionIcon(Res.drawable.arrow_up) },
                onClick = { sortBy(ascendingSort) }
            )
            DatabaseMenuOption(
                label = stringResource(Res.string.database_sort_descending),
                isSelected = descendingSort in view.sorts,
                icon = { DatabaseOptionIcon(Res.drawable.arrow_down) },
                onClick = { sortBy(descendingSort) }
            )
        }
        DatabaseMenuOption(
            label = stringResource(Res.string.database_wrap_cell_text),
            icon = { DatabaseOptionIcon(Res.drawable.textalign_justifycenter2) },
            trailing = { EmberrSwitch(isOn = view.wrapsTextIn(column)) },
            onClick = { editor.changeView(block.id, view.id) { it.withTextWrapIn(column, !it.wrapsTextIn(column)) } }
        )

        DatabaseMenuSectionDivider()
        DatabaseInsertColumnOption(
            label = stringResource(Res.string.database_insert_column_left),
            icon = Res.drawable.arrow_left,
            block = block,
            beforeColumn = column,
            editor = editor,
            closeMenuAnd = closeMenuAnd,
            askToRemove = askToRemove
        )
        DatabaseInsertColumnOption(
            label = stringResource(Res.string.database_insert_column_right),
            icon = Res.drawable.arrow_right,
            block = block,
            beforeColumn = block.columnAfter(column),
            editor = editor,
            closeMenuAnd = closeMenuAnd,
            askToRemove = askToRemove
        )

        if (canRemoveColumn && isDesktopPlatform) {
            DatabaseMenuSectionDivider()
            DatabaseMenuOption(
                label = stringResource(Res.string.database_remove_column),
                icon = { DatabaseOptionIcon(Res.drawable.trash, tint = MaterialTheme.colorScheme.error) },
                labelColor = MaterialTheme.colorScheme.error,
                onClick = { closeMenuAnd { askToRemove(DatabaseRemoval.Column(column)) } }
            )
        }
    }
}

/** Shows the Filter row of a column menu and opens that column's filters, starting a new one when it has none. */
@OptIn(ExperimentalUuidApi::class)
@Composable
private fun DatabaseColumnFilterOption(
    block: DatabaseBlock,
    column: DatabaseColumnTarget,
    editor: DatabaseBlockEditor
) {
    val view = block.activeView()
    val valueType = block.valueTypeOf(column) ?: PropertyValueType.TEXT
    val unsavedFilter = remember(column, valueType) { newDatabaseFilter(id = Uuid.random().toString(), target = column, valueType = valueType) }
    val savedFilters = view.filters.filter { it.target == column }

    DatabaseMenuLayer(
        title = block.displayLabelOf(column),
        anchor = { openLayer ->
            DatabaseMenuOption(
                label = stringResource(Res.string.database_filter),
                icon = { DatabaseOptionIcon(Res.drawable.funnel) },
                onClick = openLayer
            )
        }
    ) { closeLayerAnd ->
        savedFilters.ifEmpty { listOf(unsavedFilter) }.forEach { filter ->
            key(filter.id) {
                DatabaseFilterEditor(
                    block = block,
                    filter = filter,
                    editor = editor,
                    onChange = { change -> editor.changeView(block.id, view.id) { it.withFilterAddedOrChanged(filter, change) } },
                    onRemove = { closeLayerAnd { editor.removeFilter(block.id, view.id, filter.id) } }
                )
            }
        }
    }
}

/** Returns the custom property behind [column], or null for a built-in column. */
private fun DatabaseBlock.customPropertyOf(column: DatabaseColumnTarget): DatabaseCustomProperty? {
    if (column !is DatabaseColumnTarget.CustomProperty) return null
    return customPropertyWithId(column.propertyId)
}

private val PropertyChoicesMaxHeight = 420.dp
private val PropertySearchVerticalPadding = 6.dp

/** Shows the plus at the end of the header row that opens the add-column picker. */
@Composable
private fun DatabaseAddColumnButton(
    block: DatabaseBlock,
    rowCount: Int,
    inSelectionMode: Boolean,
    editor: DatabaseBlockEditor,
    runAfterKeyboardCloses: (() -> Unit) -> Unit
) {
    var showPicker by remember { mutableStateOf(false) }
    var removalToConfirm by remember { mutableStateOf<DatabaseRemoval?>(null) }
    val lineColor = tableGridLineColor

    Box(
        modifier = Modifier
            .width(DatabaseGutterWidth)
            .fillMaxHeight()
            .defaultMinSize(minHeight = DatabaseCellMinHeight)
            .databaseBottomLine(lineColor)
            .clickable(enabled = !inSelectionMode) { runAfterKeyboardCloses { showPicker = true } },
        contentAlignment = Alignment.Center
    ) {
        if (!inSelectionMode) {
            IconTooltip(text = stringResource(Res.string.editor_table_add_column)) {
                Icon(
                    painter = painterResource(Res.drawable.plus),
                    contentDescription = stringResource(Res.string.editor_table_add_column),
                    tint = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(AddColumnIconSize)
                )
            }
        }

        DatabaseMenu(expanded = showPicker, title = stringResource(Res.string.database_add_property), onDismiss = { showPicker = false }, hasSearchBar = true) { closePickerAnd ->
            DatabaseAddColumnChoices(
                block = block,
                editor = editor,
                closePickerAnd = closePickerAnd,
                askToRemove = { removalToConfirm = it }
            )
        }
        removalToConfirm?.let { removal ->
            DatabaseRemovalDialog(removal = removal, block = block, rowCount = rowCount, editor = editor, onDismiss = { removalToConfirm = null })
        }
    }
}

/** Lists the properties to add as a column, searchable, from this database and from the shared Properties list, then New property. */
@Composable
internal fun DatabaseAddColumnChoices(
    block: DatabaseBlock,
    editor: DatabaseBlockEditor,
    closePickerAnd: (() -> Unit) -> Unit,
    askToRemove: (DatabaseRemoval) -> Unit,
    beforeColumn: DatabaseColumnTarget? = null
) {
    var searchText by remember { mutableStateOf("") }
    /** Returns true when [name] contains the typed search text, ignoring case. */
    fun matchesSearch(name: String) = name.contains(searchText.trim(), ignoreCase = true)

    val propertyChoices = @Composable {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isDesktopPlatform) {
                        Modifier.heightIn(max = PropertyChoicesMaxHeight).verticalScroll(rememberScrollState())
                    } else {
                        Modifier
                    }
                )
        ) {
            val builtInPropertiesToAdd = block.builtInPropertiesNotYetAdded()
                .map { propertyType -> propertyType to propertyType.displayName() }
                .filter { (_, propertyName) -> matchesSearch(propertyName) }
                .sortedBy { (_, propertyName) -> propertyName.lowercase() }
            builtInPropertiesToAdd.forEach { (propertyType, propertyName) ->
                DatabaseMenuOption(
                    label = propertyName,
                    icon = { DatabaseOptionIcon(propertyType.iconResource()) },
                    onClick = { closePickerAnd { editor.addColumn(block.id, DatabaseColumnTarget.Property(propertyType), beforeColumn = beforeColumn) } }
                )
            }

            val hiddenProperties = block.customPropertiesNotShown().filter { matchesSearch(it.name) }
            if (hiddenProperties.isNotEmpty()) {
                if (builtInPropertiesToAdd.isNotEmpty()) {
                    DatabaseMenuSectionDivider()
                }
                DatabaseMenuSectionLabel(text = stringResource(Res.string.database_in_this_database))
                hiddenProperties.forEach { property ->
                    key(property.id) {
                        DatabaseMenuLayer(
                            title = stringResource(Res.string.database_edit_property),
                            showsCloseButton = false,
                            anchor = { openLayer ->
                                DatabaseMenuOption(
                                    label = property.name,
                                    icon = { DatabaseOptionIcon(property.valueType.iconResource()) },
                                    trailing = {
                                        IconTooltip(text = stringResource(Res.string.database_edit_property)) {
                                            Icon(
                                                painter = painterResource(Res.drawable.pen),
                                                contentDescription = stringResource(Res.string.database_edit_named, property.name),
                                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = EditPropertyIconAlpha),
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .clickable(onClick = openLayer)
                                                    .padding(EditPropertyIconPadding)
                                                    .size(EditPropertyIconSize)
                                            )
                                        }
                                    },
                                    onClick = {
                                        closePickerAnd { editor.addColumn(block.id, DatabaseColumnTarget.CustomProperty(property.id), beforeColumn = beforeColumn) }
                                    }
                                )
                            },
                            anchorIsMenuRow = false
                        ) { closeLayerAnd ->
                            DatabaseEditPropertyPage(
                                block = block,
                                property = property,
                                editor = editor,
                                onCancel = { closeLayerAnd { } },
                                closeAnd = closeLayerAnd,
                                askToRemove = { removal -> closePickerAnd { askToRemove(removal) } }
                            )
                        }
                    }
                }
            }

            val sharedPropertiesToAdd = block.sharedPropertiesNotYetAdded(rememberSharedProperties()).filter { matchesSearch(it.name) }
            if (sharedPropertiesToAdd.isNotEmpty()) {
                if (builtInPropertiesToAdd.isNotEmpty() || hiddenProperties.isNotEmpty()) {
                    DatabaseMenuSectionDivider()
                }
                DatabaseMenuSectionLabel(text = stringResource(Res.string.database_from_properties))
                sharedPropertiesToAdd.forEach { property ->
                    key(property.id) {
                        DatabaseMenuOption(
                            label = property.name,
                            icon = { DatabaseOptionIcon(property.valueType.iconResource()) },
                            onClick = { closePickerAnd { editor.addSharedProperty(block.id, property, beforeColumn = beforeColumn) } }
                        )
                    }
                }
            }

            DatabaseMenuLayer(
                title = stringResource(Res.string.database_new_property),
                showsCloseButton = false,
                anchor = { openLayer ->
                    DatabaseMenuOption(
                        label = stringResource(Res.string.database_new_property),
                        icon = { DatabaseOptionIcon(Res.drawable.plus) },
                        onClick = openLayer
                    )
                }
            ) { closeLayerAnd ->
                DatabaseNewPropertyPage(
                    block = block,
                    editor = editor,
                    onCancel = { closeLayerAnd { } },
                    closeAnd = { action -> closeLayerAnd { closePickerAnd(action) } },
                    beforeColumn = beforeColumn
                )
            }
        }
    }

    if (isDesktopPlatform) {
        DatabaseMenuContent {
            EmberrTextField(
                value = searchText,
                onValueChange = { searchText = it },
                placeholder = stringResource(Res.string.database_search_properties),
                modifier = Modifier.doesNotWidenMenu().fillMaxWidth().padding(vertical = PropertySearchVerticalPadding)
            )
        }
        propertyChoices()
    } else {
        EmberrSearchSheetBody(
            searchText = searchText,
            onSearchTextChange = { searchText = it },
            placeholder = stringResource(Res.string.database_search_properties)
        ) {
            propertyChoices()
        }
    }
}

/** Shows the rename page for a custom property, with a delete button that asks first; on desktop the name saves once typing pauses, on Enter and on close. */
@Composable
private fun DatabaseEditPropertyPage(
    block: DatabaseBlock,
    property: DatabaseCustomProperty,
    editor: DatabaseBlockEditor,
    onCancel: () -> Unit,
    closeAnd: (() -> Unit) -> Unit,
    askToRemove: (DatabaseRemoval) -> Unit
) {
    var state by remember(property.id) {
        mutableStateOf(
            PropertyEditorState(
                propertyId = property.id,
                originalName = property.name,
                name = property.name,
                valueType = property.valueType
            )
        )
    }
    val sharedProperties = rememberSharedProperties()
    val isShared = sharedProperties.any { it.id == property.id }
    val isNameTaken = block.isPropertyNameTaken(state.name, ignoringPropertyId = property.id) ||
        (isShared && sharedProperties.any { it.id != property.id && it.name.equals(state.name.trim(), ignoreCase = true) })
    val canSave = state.name.isNotBlank() && !isNameTaken
    var isFinished by remember(property.id) { mutableStateOf(false) }

    /** Renames the property, everywhere when it is shared, if the name changed. */
    fun renameIfChanged(newName: String) {
        if (newName.trim() == property.name) return
        if (isShared) editor.renameSharedProperty(property.id, newName) else editor.renameProperty(block.id, property.id, newName)
    }

    val latestRenameOnClose by rememberUpdatedState({
        if (canSave && !isFinished) renameIfChanged(state.name)
    })

    // Saves the name on desktop once typing pauses, so a word is one rename instead of one per letter.
    LaunchedEffect(state.name) {
        if (!isDesktopPlatform) return@LaunchedEffect
        delay(EmberrDesktopMenuSaveDelay)
        if (canSave && !isFinished) renameIfChanged(state.name)
    }

    // Saves the name when the desktop menu closes, if it is filled in, free and changed.
    DisposableEffect(Unit) {
        onDispose {
            if (isDesktopPlatform) latestRenameOnClose()
        }
    }

    DatabaseMenuContent {
        PropertyEditor(
            state = state,
            isNameTaken = isNameTaken,
            onNameChange = { state = state.copy(name = it) },
            onValueTypeChange = {},
            onDeleteRequest = {
                isFinished = true
                closeAnd { askToRemove(DatabaseRemoval.Property(property, isShared)) }
            },
            onDeleteCancel = {},
            onDeleteConfirm = {},
            onCancel = onCancel,
            onSave = {
                if (canSave) {
                    isFinished = true
                    val newName = state.name
                    closeAnd { renameIfChanged(newName) }
                }
            },
            showsCancelAndSave = !isDesktopPlatform
        )
    }
}
