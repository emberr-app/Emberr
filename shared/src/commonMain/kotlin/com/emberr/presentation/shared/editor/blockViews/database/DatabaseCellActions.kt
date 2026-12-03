package com.emberr.presentation.shared.editor.blockViews.database

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.emberr.domain.database.activeView
import com.emberr.domain.database.DatabaseStyleTarget
import com.emberr.domain.database.columnsInTableOrder
import com.emberr.domain.database.visibleColumnsInTableOrder
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseCellStyle
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.wholePixelWidth
import com.emberr.presentation.shared.components.MenuAtTap
import com.emberr.presentation.shared.components.EmberrMobileMenu
import com.emberr.presentation.shared.components.EmberrMobileSubmenuOption
import com.emberr.presentation.shared.components.EmberrSlider
import com.emberr.presentation.shared.components.MobileMenuAnchor
import com.emberr.presentation.shared.components.isInsideMobileMenu
import com.emberr.presentation.shared.components.mobileMenuArea
import com.emberr.presentation.shared.components.mobileMenuTrigger
import com.emberr.presentation.shared.components.orHighContrastLine
import com.emberr.presentation.shared.components.rememberMobileMenuAnchor
import com.emberr.presentation.shared.components.shrinkToFitOneLine
import com.emberr.presentation.shared.components.menuTapAnchor
import com.emberr.presentation.shared.components.rememberMenuTapAnchor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.arrow_down
import emberr.shared.generated.resources.arrow_left
import emberr.shared.generated.resources.arrow_right
import emberr.shared.generated.resources.arrow_up
import emberr.shared.generated.resources.copy
import emberr.shared.generated.resources.move_left
import emberr.shared.generated.resources.move_right
import emberr.shared.generated.resources.palette
import emberr.shared.generated.resources.plus
import emberr.shared.generated.resources.square_check
import emberr.shared.generated.resources.trash
import org.jetbrains.compose.resources.DrawableResource
import emberr.shared.generated.resources.database_add_property
import emberr.shared.generated.resources.database_cell_actions
import emberr.shared.generated.resources.database_delete_row
import emberr.shared.generated.resources.database_duplicate_row
import emberr.shared.generated.resources.database_insert_column_left
import emberr.shared.generated.resources.database_insert_column_right
import emberr.shared.generated.resources.database_insert_row_above
import emberr.shared.generated.resources.database_insert_row_below
import emberr.shared.generated.resources.database_move_column_left
import emberr.shared.generated.resources.database_move_column_right
import emberr.shared.generated.resources.database_move_row_down
import emberr.shared.generated.resources.database_move_row_up
import emberr.shared.generated.resources.database_remove_column
import emberr.shared.generated.resources.database_select_row
import emberr.shared.generated.resources.database_column_width
import emberr.shared.generated.resources.database_style_cell
import emberr.shared.generated.resources.database_style_column
import emberr.shared.generated.resources.database_style_row
import emberr.shared.generated.resources.editor_table_insert
import emberr.shared.generated.resources.editor_table_move
import emberr.shared.generated.resources.editor_table_style
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.StringResource
import kotlin.math.roundToInt

@Composable
internal fun DatabaseCellWithActions(
    block: DatabaseBlock,
    rowNoteId: String,
    column: DatabaseColumnTarget,
    style: DatabaseCellStyle,
    shownRowIds: List<String>,
    rowCount: Int,
    width: Int,
    onWidthDragged: (Int) -> Unit,
    onWidthChosen: (Int) -> Unit,
    inSelectionMode: Boolean,
    onSelectRow: () -> Unit,
    editor: DatabaseBlockEditor,
    runAfterKeyboardCloses: (() -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    cell: @Composable () -> Unit
) {
    var showsActions by remember { mutableStateOf(false) }
    val tapAnchor = rememberMenuTapAnchor()
    val menuAnchor = rememberMobileMenuAnchor()
    var openSheet by remember { mutableStateOf<DatabaseCellSheet?>(null) }
    var shownSheet by remember { mutableStateOf<DatabaseCellSheet?>(null) }
    val latestRunAfterKeyboardCloses by rememberUpdatedState(runAfterKeyboardCloses)
    val backgroundColor = databaseBackgroundColorNamed(style.backgroundColorName)

    Box(
        modifier = modifier
            .fillMaxHeight()
            .then(if (backgroundColor != null) Modifier.background(backgroundColor) else Modifier)
            .menuTapAnchor(tapAnchor)
            .then(
                if (isDesktopPlatform) {
                    Modifier
                } else {
                    Modifier
                        .mobileMenuArea(menuAnchor)
                        .mobileMenuTrigger(menuAnchor, cutoutShape = RectangleShape)
                }
            )
            .then(
                if (inSelectionMode) {
                    Modifier
                } else {
                    Modifier.pointerInput(Unit) {
                        detectCellLongPress {
                            if (isDesktopPlatform) latestRunAfterKeyboardCloses { showsActions = true } else showsActions = true
                        }
                    }
                }
            )
            .then(if (showsActions) Modifier.border(wholePixelWidth(1.5.dp), MaterialTheme.colorScheme.primary) else Modifier)
    ) {
        cell()

        if (isDesktopPlatform) {
            MenuAtTap(tapAnchor, menuWidth = DesktopDatabaseMenuMaxWidth) {
                DatabaseCellActionsMenu(
                    expanded = showsActions,
                    block = block,
                    rowNoteId = rowNoteId,
                    column = column,
                    shownRowIds = shownRowIds,
                    rowCount = rowCount,
                    onSelectRow = onSelectRow,
                    editor = editor,
                    onDismiss = { showsActions = false }
                )
            }
        } else {
            DatabaseCellActionsMobileMenu(
                anchor = menuAnchor,
                expanded = showsActions,
                block = block,
                rowNoteId = rowNoteId,
                column = column,
                shownRowIds = shownRowIds,
                width = width,
                onWidthDragged = onWidthDragged,
                onWidthChosen = onWidthChosen,
                onSelectRow = onSelectRow,
                editor = editor,
                onOpenSheet = { sheet ->
                    shownSheet = sheet
                    openSheet = sheet
                },
                onDismiss = { showsActions = false }
            )
            shownSheet?.let { sheet ->
                DatabaseCellActionSheet(
                    sheet = sheet,
                    expanded = openSheet != null,
                    block = block,
                    rowNoteId = rowNoteId,
                    column = column,
                    rowCount = rowCount,
                    editor = editor,
                    onDismiss = { openSheet = null }
                )
            }
        }
    }
}

private sealed interface DatabaseCellSheet {
    class AddColumn(val beforeColumn: DatabaseColumnTarget?) : DatabaseCellSheet
    class Style(val target: DatabaseStyleTarget) : DatabaseCellSheet
    data object RemoveColumn : DatabaseCellSheet
}

private enum class DatabaseCellSubmenu { INSERT, MOVE, STYLE }

private class DatabaseCellPlaces(block: DatabaseBlock, rowNoteId: String, column: DatabaseColumnTarget, shownRowIds: List<String>) {
    val view = block.activeView()
    val canPlaceRows = view.sorts.isEmpty()
    private val rowPosition = shownRowIds.indexOf(rowNoteId)
    val rowAbove = shownRowIds.getOrNull(rowPosition - 1).takeIf { canPlaceRows }
    val rowBelow = shownRowIds.getOrNull(rowPosition + 1).takeIf { canPlaceRows }
    val isPropertyColumn = column != DatabaseColumnTarget.NotesTitle
    private val visibleColumns = block.visibleColumnsInTableOrder()
    private val columnPosition = visibleColumns.indexOf(column)
    val columnToTheLeft = visibleColumns.getOrNull(columnPosition - 1)
    val columnToTheRight = visibleColumns.getOrNull(columnPosition + 1)
    private val allColumns = block.columnsInTableOrder()
    val columnAfterThisOne = allColumns.getOrNull(allColumns.indexOf(column) + 1)
    val canMoveSomething = rowAbove != null || rowBelow != null || columnToTheLeft != null || columnToTheRight != null
}

@Composable
private fun DatabaseCellActionsMobileMenu(
    anchor: MobileMenuAnchor,
    expanded: Boolean,
    block: DatabaseBlock,
    rowNoteId: String,
    column: DatabaseColumnTarget,
    shownRowIds: List<String>,
    width: Int,
    onWidthDragged: (Int) -> Unit,
    onWidthChosen: (Int) -> Unit,
    onSelectRow: () -> Unit,
    editor: DatabaseBlockEditor,
    onOpenSheet: (DatabaseCellSheet) -> Unit,
    onDismiss: () -> Unit
) {
    val places = DatabaseCellPlaces(block, rowNoteId, column, shownRowIds)
    val viewId = places.view.id
    var openSubmenu by remember { mutableStateOf<DatabaseCellSubmenu?>(null) }
    LaunchedEffect(expanded) {
        if (!expanded) openSubmenu = null
    }
    fun closeMenuAnd(action: () -> Unit) {
        onDismiss()
        action()
    }

    EmberrMobileMenu(anchor = anchor, expanded = expanded, onDismissRequest = onDismiss, cutoutShape = RectangleShape) {
        EmberrMobileSubmenuOption(
            label = stringResource(Res.string.editor_table_insert),
            icon = { DatabaseOptionIcon(Res.drawable.plus) },
            isOpen = openSubmenu == DatabaseCellSubmenu.INSERT,
            onOpen = { openSubmenu = DatabaseCellSubmenu.INSERT },
            onClose = { openSubmenu = null }
        ) {
            if (places.canPlaceRows) {
                DatabaseMenuOption(
                    label = stringResource(Res.string.database_insert_row_above),
                    icon = { DatabaseOptionIcon(Res.drawable.arrow_up) },
                    onClick = { closeMenuAnd { editor.insertRow(block.id, viewId, shownRowIds, rowNoteId, isAfter = false) } }
                )
                DatabaseMenuOption(
                    label = stringResource(Res.string.database_insert_row_below),
                    icon = { DatabaseOptionIcon(Res.drawable.arrow_down) },
                    onClick = { closeMenuAnd { editor.insertRow(block.id, viewId, shownRowIds, rowNoteId, isAfter = true) } }
                )
            }
            DatabaseMenuOption(
                label = stringResource(Res.string.database_insert_column_left),
                icon = { DatabaseOptionIcon(Res.drawable.arrow_left) },
                onClick = { closeMenuAnd { onOpenSheet(DatabaseCellSheet.AddColumn(beforeColumn = column)) } }
            )
            DatabaseMenuOption(
                label = stringResource(Res.string.database_insert_column_right),
                icon = { DatabaseOptionIcon(Res.drawable.arrow_right) },
                onClick = { closeMenuAnd { onOpenSheet(DatabaseCellSheet.AddColumn(beforeColumn = places.columnAfterThisOne)) } }
            )
        }
        if (places.canMoveSomething) {
            EmberrMobileSubmenuOption(
                label = stringResource(Res.string.editor_table_move),
                icon = { DatabaseOptionIcon(Res.drawable.move_right) },
                isOpen = openSubmenu == DatabaseCellSubmenu.MOVE,
                onOpen = { openSubmenu = DatabaseCellSubmenu.MOVE },
                onClose = { openSubmenu = null }
            ) {
                places.rowAbove?.let { rowAbove ->
                    DatabaseMenuOption(
                        label = stringResource(Res.string.database_move_row_up),
                        icon = { DatabaseOptionVectorIcon(Icons.Default.ArrowUpward) },
                        onClick = { closeMenuAnd { editor.moveRow(block.id, viewId, shownRowIds, rowNoteId, rowAbove, isAfter = false) } }
                    )
                }
                places.rowBelow?.let { rowBelow ->
                    DatabaseMenuOption(
                        label = stringResource(Res.string.database_move_row_down),
                        icon = { DatabaseOptionVectorIcon(Icons.Default.ArrowDownward) },
                        onClick = { closeMenuAnd { editor.moveRow(block.id, viewId, shownRowIds, rowNoteId, rowBelow, isAfter = true) } }
                    )
                }
                places.columnToTheLeft?.let { columnToTheLeft ->
                    DatabaseMenuOption(
                        label = stringResource(Res.string.database_move_column_left),
                        icon = { DatabaseOptionIcon(Res.drawable.move_left) },
                        onClick = { closeMenuAnd { editor.moveColumnBefore(block.id, column, columnToTheLeft) } }
                    )
                }
                places.columnToTheRight?.let { columnToTheRight ->
                    DatabaseMenuOption(
                        label = stringResource(Res.string.database_move_column_right),
                        icon = { DatabaseOptionIcon(Res.drawable.move_right) },
                        onClick = { closeMenuAnd { editor.moveColumnBefore(block.id, columnToTheRight, column) } }
                    )
                }
            }
        }
        EmberrMobileSubmenuOption(
            label = stringResource(Res.string.editor_table_style),
            icon = { DatabaseOptionIcon(Res.drawable.palette) },
            isOpen = openSubmenu == DatabaseCellSubmenu.STYLE,
            onOpen = { openSubmenu = DatabaseCellSubmenu.STYLE },
            onClose = { openSubmenu = null }
        ) {
            DatabaseStyleTarget.entries.forEach { target ->
                DatabaseMenuOption(
                    label = stringResource(target.label()),
                    icon = { DatabaseOptionIcon(Res.drawable.palette) },
                    onClick = { closeMenuAnd { onOpenSheet(DatabaseCellSheet.Style(target)) } }
                )
            }
        }
        DatabaseMobileMenuDivider()
        DatabaseColumnWidthSlider(width = width, onWidthDragged = onWidthDragged, onWidthChosen = onWidthChosen)
        DatabaseMobileMenuDivider()
        DatabaseMenuOption(
            label = stringResource(Res.string.database_duplicate_row),
            icon = { DatabaseOptionIcon(Res.drawable.copy) },
            onClick = { closeMenuAnd { editor.duplicateRow(block.id, viewId, shownRowIds, rowNoteId) } }
        )
        DatabaseMenuOption(
            label = stringResource(Res.string.database_select_row),
            icon = { DatabaseOptionIcon(Res.drawable.square_check) },
            onClick = { closeMenuAnd(onSelectRow) }
        )
        DatabaseMobileMenuDivider()
        DatabaseMenuOption(
            label = stringResource(Res.string.database_delete_row),
            icon = { DatabaseOptionIcon(Res.drawable.trash, tint = MaterialTheme.colorScheme.error) },
            labelColor = MaterialTheme.colorScheme.error,
            onClick = { closeMenuAnd { editor.deleteRow(rowNoteId) } }
        )
        if (places.isPropertyColumn) {
            DatabaseMenuOption(
                label = stringResource(Res.string.database_remove_column),
                icon = { DatabaseOptionIcon(Res.drawable.trash, tint = MaterialTheme.colorScheme.error) },
                labelColor = MaterialTheme.colorScheme.error,
                onClick = { closeMenuAnd { onOpenSheet(DatabaseCellSheet.RemoveColumn) } }
            )
        }
    }
}

@Composable
private fun DatabaseCellActionSheet(
    sheet: DatabaseCellSheet,
    expanded: Boolean,
    block: DatabaseBlock,
    rowNoteId: String,
    column: DatabaseColumnTarget,
    rowCount: Int,
    editor: DatabaseBlockEditor,
    onDismiss: () -> Unit
) {
    val title = when (sheet) {
        is DatabaseCellSheet.AddColumn -> stringResource(Res.string.database_add_property)
        is DatabaseCellSheet.Style -> stringResource(sheet.target.label())
        DatabaseCellSheet.RemoveColumn -> stringResource(Res.string.database_remove_column)
    }
    DatabaseMenu(
        expanded = expanded,
        title = title,
        onDismiss = onDismiss,
        showsCloseButton = sheet !is DatabaseCellSheet.RemoveColumn,
        hasSearchBar = sheet is DatabaseCellSheet.AddColumn
    ) { closeAnd ->
        when (sheet) {
            is DatabaseCellSheet.AddColumn -> DatabaseAddColumnChoices(
                block = block,
                rowCount = rowCount,
                editor = editor,
                closePickerAnd = closeAnd,
                beforeColumn = sheet.beforeColumn
            )
            is DatabaseCellSheet.Style -> DatabaseStyleChoices(
                block = block,
                target = sheet.target,
                rowNoteId = rowNoteId,
                column = column,
                editor = editor
            )
            DatabaseCellSheet.RemoveColumn -> DatabaseRemoveColumnConfirmation(
                label = block.displayLabelOf(column),
                rowCount = rowCount,
                onCancel = { closeAnd { } },
                onRemove = { closeAnd { editor.removeColumn(block.id, column) } }
            )
        }
    }
}

private fun DatabaseStyleTarget.label(): StringResource = when (this) {
    DatabaseStyleTarget.CELL -> Res.string.database_style_cell
    DatabaseStyleTarget.ROW -> Res.string.database_style_row
    DatabaseStyleTarget.COLUMN -> Res.string.database_style_column
}

@Composable
private fun DatabaseMobileMenuDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 4.dp, horizontal = 16.dp),
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f).orHighContrastLine()
    )
}

@Composable
private fun DatabaseColumnWidthSlider(width: Int, onWidthDragged: (Int) -> Unit, onWidthChosen: (Int) -> Unit) {
    val latestWidth by rememberUpdatedState(width)
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Text(
            text = stringResource(Res.string.database_column_width),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            autoSize = shrinkToFitOneLine(MaterialTheme.typography.bodyLarge)
        )
        EmberrSlider(
            value = width.toFloat(),
            onValueChange = { newWidth ->
                val snappedWidth = (newWidth / DatabaseWidthSliderStep).roundToInt() * DatabaseWidthSliderStep
                if (snappedWidth != latestWidth) onWidthDragged(snappedWidth)
            },
            onValueChangeFinished = { onWidthChosen(latestWidth) },
            valueRange = MinimumColumnWidth.toFloat()..MaximumColumnWidth.toFloat(),
            steps = (MaximumColumnWidth - MinimumColumnWidth) / DatabaseWidthSliderStep - 1,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

private const val DatabaseWidthSliderStep = 10

private suspend fun PointerInputScope.detectCellLongPress(onLongPress: () -> Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (currentEvent.buttons.isSecondaryPressed) return@awaitEachGesture
        awaitPointerEvent(PointerEventPass.Main).changes.forEach { it.consume() }

        try {
            withTimeout(viewConfiguration.longPressTimeoutMillis) {
                waitForUpOrCancellation(PointerEventPass.Initial)
            }
        } catch (_: PointerEventTimeoutCancellationException) {
            onLongPress()
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                event.changes.forEach { it.consume() }
            } while (event.changes.any { it.pressed })
        }
    }
}

@Composable
private fun DatabaseCellActionsMenu(
    expanded: Boolean,
    block: DatabaseBlock,
    rowNoteId: String,
    column: DatabaseColumnTarget,
    shownRowIds: List<String>,
    rowCount: Int,
    onSelectRow: () -> Unit,
    editor: DatabaseBlockEditor,
    onDismiss: () -> Unit
) {
    val places = DatabaseCellPlaces(block, rowNoteId, column, shownRowIds)
    val view = places.view
    val canPlaceRows = places.canPlaceRows
    val rowAbove = places.rowAbove
    val rowBelow = places.rowBelow
    val isPropertyColumn = places.isPropertyColumn
    val columnToTheLeft = places.columnToTheLeft
    val columnToTheRight = places.columnToTheRight
    val columnAfterThisOne = places.columnAfterThisOne
    val canMoveSomething = places.canMoveSomething

    DatabaseMenu(expanded = expanded, title = stringResource(Res.string.database_cell_actions), onDismiss = onDismiss) { closeAnd ->
        if (canPlaceRows) {
            DatabaseMenuOption(
                label = stringResource(Res.string.database_insert_row_above),
                icon = { DatabaseOptionIcon(Res.drawable.arrow_up) },
                onClick = { closeAnd { editor.insertRow(block.id, view.id, shownRowIds, rowNoteId, isAfter = false) } }
            )
            DatabaseMenuOption(
                label = stringResource(Res.string.database_insert_row_below),
                icon = { DatabaseOptionIcon(Res.drawable.arrow_down) },
                onClick = { closeAnd { editor.insertRow(block.id, view.id, shownRowIds, rowNoteId, isAfter = true) } }
            )
        }
        DatabaseInsertColumnOption(
            label = stringResource(Res.string.database_insert_column_left),
            icon = Res.drawable.arrow_left,
            block = block,
            rowCount = rowCount,
            beforeColumn = column,
            editor = editor,
            closeMenuAnd = closeAnd
        )
        DatabaseInsertColumnOption(
            label = stringResource(Res.string.database_insert_column_right),
            icon = Res.drawable.arrow_right,
            block = block,
            rowCount = rowCount,
            beforeColumn = columnAfterThisOne,
            editor = editor,
            closeMenuAnd = closeAnd
        )

        if (canMoveSomething) {
            DatabaseMenuSectionDivider()
        }
        if (rowAbove != null) {
            DatabaseMenuOption(
                label = stringResource(Res.string.database_move_row_up),
                icon = { DatabaseOptionVectorIcon(Icons.Default.ArrowUpward) },
                onClick = { closeAnd { editor.moveRow(block.id, view.id, shownRowIds, rowNoteId, rowAbove, isAfter = false) } }
            )
        }
        if (rowBelow != null) {
            DatabaseMenuOption(
                label = stringResource(Res.string.database_move_row_down),
                icon = { DatabaseOptionVectorIcon(Icons.Default.ArrowDownward) },
                onClick = { closeAnd { editor.moveRow(block.id, view.id, shownRowIds, rowNoteId, rowBelow, isAfter = true) } }
            )
        }
        if (columnToTheLeft != null) {
            DatabaseMenuOption(
                label = stringResource(Res.string.database_move_column_left),
                icon = { DatabaseOptionIcon(Res.drawable.move_left) },
                onClick = { closeAnd { editor.moveColumnBefore(block.id, column, columnToTheLeft) } }
            )
        }
        if (columnToTheRight != null) {
            DatabaseMenuOption(
                label = stringResource(Res.string.database_move_column_right),
                icon = { DatabaseOptionIcon(Res.drawable.move_right) },
                onClick = { closeAnd { editor.moveColumnBefore(block.id, columnToTheRight, column) } }
            )
        }

        DatabaseMenuSectionDivider()
        DatabaseStyleOptions(block = block, rowNoteId = rowNoteId, column = column, editor = editor)

        DatabaseMenuSectionDivider()
        DatabaseMenuOption(
            label = stringResource(Res.string.database_duplicate_row),
            icon = { DatabaseOptionIcon(Res.drawable.copy) },
            onClick = { closeAnd { editor.duplicateRow(block.id, view.id, shownRowIds, rowNoteId) } }
        )
        DatabaseMenuOption(
            label = stringResource(Res.string.database_select_row),
            icon = { DatabaseOptionIcon(Res.drawable.square_check) },
            onClick = { closeAnd(onSelectRow) }
        )
        DatabaseMenuOption(
            label = stringResource(Res.string.database_delete_row),
            icon = { DatabaseOptionIcon(Res.drawable.trash, tint = MaterialTheme.colorScheme.error) },
            labelColor = MaterialTheme.colorScheme.error,
            onClick = { closeAnd { editor.deleteRow(rowNoteId) } }
        )
        if (isPropertyColumn) {
            DatabaseMenuLayer(
                title = stringResource(Res.string.database_remove_column),
                showsCloseButton = false,
                anchor = { openLayer ->
                    DatabaseMenuOption(
                        label = stringResource(Res.string.database_remove_column),
                        icon = { DatabaseOptionIcon(Res.drawable.trash, tint = MaterialTheme.colorScheme.error) },
                        labelColor = MaterialTheme.colorScheme.error,
                        onClick = openLayer
                    )
                }
            ) { closeLayerAnd ->
                DatabaseRemoveColumnConfirmation(
                    label = block.displayLabelOf(column),
                    rowCount = rowCount,
                    onCancel = { closeLayerAnd { } },
                    onRemove = { closeLayerAnd { closeAnd { editor.removeColumn(block.id, column) } } }
                )
            }
        }
    }
}

@Composable
private fun DatabaseInsertColumnOption(
    label: String,
    icon: DrawableResource,
    block: DatabaseBlock,
    rowCount: Int,
    beforeColumn: DatabaseColumnTarget?,
    editor: DatabaseBlockEditor,
    closeMenuAnd: (() -> Unit) -> Unit
) {
    DatabaseMenuLayer(
        title = stringResource(Res.string.database_add_property),
        anchor = { openLayer ->
            DatabaseMenuOption(label = label, icon = { DatabaseOptionIcon(icon) }, onClick = openLayer)
        },
        hasSearchBar = true
    ) { closeLayerAnd ->
        DatabaseAddColumnChoices(
            block = block,
            rowCount = rowCount,
            editor = editor,
            closePickerAnd = { action -> closeLayerAnd { closeMenuAnd(action) } },
            beforeColumn = beforeColumn
        )
    }
}

@Composable
private fun DatabaseOptionVectorIcon(icon: ImageVector) {
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(if (isInsideMobileMenu()) 20.dp else 18.dp)
    )
}
