package com.emberr.presentation.shared.editor.blockViews.database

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
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheetOption
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheetAction
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.controls.EmberrSwitch
import com.emberr.presentation.shared.components.sheets.EmberrSearchSheetBody
import com.emberr.presentation.shared.components.controls.EmberrTextField
import com.emberr.presentation.shared.components.menus.MenuAtTap
import com.emberr.presentation.shared.components.menus.menuTapAnchor
import com.emberr.presentation.shared.components.menus.rememberMenuTapAnchor
import com.emberr.presentation.shared.editor.blockViews.property.iconResource
import com.emberr.presentation.shared.editor.slash.rememberCustomProperties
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
import emberr.shared.generated.resources.database_add_property
import emberr.shared.generated.resources.database_add_to_properties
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
import emberr.shared.generated.resources.database_row_count
import emberr.shared.generated.resources.database_search_properties
import emberr.shared.generated.resources.database_sort
import emberr.shared.generated.resources.database_sort_ascending
import emberr.shared.generated.resources.database_sort_descending
import emberr.shared.generated.resources.database_wrap_cell_text
import emberr.shared.generated.resources.editor_table_add_column
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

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
    val tableBorderColor = tableGridLineColor
    val firstFrozenColumn = frozenColumns.firstOrNull().takeUnless { rowSelection.isSelecting }
    val allShownRowsAreSelected = shownRowIds.isNotEmpty() && shownRowIds.all { rowSelection.isSelected(it) }
    val latestHeaderColumns by rememberUpdatedState(headerColumns)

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
                modifier = Modifier.staysInPlaceWhileScrolling(frozenColumns.isNotEmpty(), tableScrollState, frozenBackground, tableBorderColor)
            )
        }
        headerColumns.forEach { column ->
            key(column.columnKey) {
                DatabaseColumnHeader(
                    block = block,
                    column = column,
                    isFrozen = column in frozenColumns,
                    drawsTableLeftBorder = column == firstFrozenColumn,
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

@Composable
private fun DatabaseColumnHeader(
    block: DatabaseBlock,
    column: DatabaseColumnTarget,
    isFrozen: Boolean,
    drawsTableLeftBorder: Boolean,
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
            .staysInPlaceWhileScrolling(isFrozen, tableScrollState, frozenBackground, lineColor.takeIf { drawsTableLeftBorder })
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
                .databaseCellLines(lineColor),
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
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = block.displayLabelOf(column),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (block.activeView().filters.any { it.target == column }) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        painter = painterResource(Res.drawable.funnel),
                        contentDescription = stringResource(Res.string.database_filtered),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(12.dp)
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

@Composable
internal fun rowCountText(rowCount: Int): String = pluralStringResource(Res.plurals.database_row_count, rowCount, rowCount)

private fun DatabaseBlock.customPropertyOf(column: DatabaseColumnTarget): DatabaseCustomProperty? =
    (column as? DatabaseColumnTarget.CustomProperty)?.let { customPropertyWithId(it.propertyId) }

private val PropertyChoicesMaxHeight = 420.dp
private val NewPropertyValueTypesMaxHeight = 280.dp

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
            .databaseGutterLines(lineColor)
            .clickable(enabled = !inSelectionMode) { runAfterKeyboardCloses { showPicker = true } },
        contentAlignment = Alignment.Center
    ) {
        if (!inSelectionMode) {
            IconTooltip(text = stringResource(Res.string.editor_table_add_column)) {
                Icon(
                    painter = painterResource(Res.drawable.plus),
                    contentDescription = stringResource(Res.string.editor_table_add_column),
                    tint = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(17.dp)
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

@Composable
internal fun DatabaseAddColumnChoices(
    block: DatabaseBlock,
    editor: DatabaseBlockEditor,
    closePickerAnd: (() -> Unit) -> Unit,
    askToRemove: (DatabaseRemoval) -> Unit,
    beforeColumn: DatabaseColumnTarget? = null
) {
    var searchText by remember { mutableStateOf("") }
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
                                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .clickable(onClick = openLayer)
                                                    .padding(4.dp)
                                                    .size(16.dp)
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
                modifier = Modifier.doesNotWidenMenu().fillMaxWidth().padding(vertical = 6.dp)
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

@Composable
internal fun DatabaseNewPropertyPage(
    block: DatabaseBlock,
    editor: DatabaseBlockEditor,
    onCancel: () -> Unit,
    closeAnd: (() -> Unit) -> Unit,
    allowedValueTypes: List<PropertyValueType> = PropertyValueType.entries,
    viewIdToGroupByIt: String? = null,
    beforeColumn: DatabaseColumnTarget? = null
) {
    var state by remember {
        mutableStateOf(PropertyEditorState(propertyId = null, originalName = "", name = "", valueType = allowedValueTypes.first()))
    }
    var addsToProperties by remember { mutableStateOf(false) }
    val canAddToProperties = !state.valueType.isOnlyForDatabases
    val sharedProperties = rememberSharedProperties()
    val isNameTaken = block.isPropertyNameTaken(state.name, ignoringPropertyId = null) ||
        (addsToProperties && canAddToProperties && sharedProperties.any { it.name.equals(state.name.trim(), ignoreCase = true) })

    DatabaseMenuContent {
        PropertyEditor(
            state = state,
            isNameTaken = isNameTaken,
            onNameChange = { state = state.copy(name = it) },
            onValueTypeChange = { state = state.copy(valueType = it) },
            onDeleteRequest = {},
            onDeleteCancel = {},
            onDeleteConfirm = {},
            onCancel = onCancel,
            onSave = {
                if (state.name.isNotBlank() && !isNameTaken) {
                    val name = state.name
                    val valueType = state.valueType
                    val addsItToProperties = addsToProperties && canAddToProperties
                    closeAnd { editor.createProperty(block.id, name, valueType, viewIdToGroupByIt, beforeColumn, addsItToProperties) }
                }
            },
            allowedValueTypes = allowedValueTypes,
            valueTypesMaxHeight = if (isDesktopPlatform) NewPropertyValueTypesMaxHeight else null,
            extraOptions = {
                if (canAddToProperties) {
                    DatabaseAddToPropertiesOption(isOn = addsToProperties, onToggle = { addsToProperties = !addsToProperties })
                }
            }
        )
    }
}

@Composable
private fun DatabaseAddToPropertiesOption(isOn: Boolean, onToggle: () -> Unit) {
    val label = stringResource(Res.string.database_add_to_properties)
    if (isDesktopPlatform) {
        EmberrDesktopMenuOption(
            label = label,
            onClick = onToggle,
            trailing = { EmberrSwitch(isOn = isOn) },
            modifier = Modifier.padding(top = 8.dp),
            outerHorizontalPadding = 0.dp
        )
    } else {
        EmberrBottomSheetOption(
            label = label,
            onClick = onToggle,
            trailing = { EmberrSwitch(isOn = isOn) },
            modifier = Modifier.padding(top = 8.dp),
            outerHorizontalPadding = 0.dp
        )
    }
}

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

    DatabaseMenuContent {
        PropertyEditor(
            state = state,
            isNameTaken = isNameTaken,
            onNameChange = { state = state.copy(name = it) },
            onValueTypeChange = {},
            onDeleteRequest = { closeAnd { askToRemove(DatabaseRemoval.Property(property, isShared)) } },
            onDeleteCancel = {},
            onDeleteConfirm = {},
            onCancel = onCancel,
            onSave = {
                if (state.name.isNotBlank() && !isNameTaken) {
                    val newName = state.name
                    closeAnd {
                        if (newName.trim() != property.name) {
                            if (isShared) editor.renameSharedProperty(property.id, newName) else editor.renameProperty(block.id, property.id, newName)
                        }
                    }
                }
            }
        )
    }
}

@Composable
internal fun rememberSharedProperties(): List<DatabaseCustomProperty> {
    val customProperties = rememberCustomProperties()
    return remember(customProperties) {
        customProperties.map { DatabaseCustomProperty(id = it.propertyId, name = it.name, valueType = it.valueType) }
    }
}
