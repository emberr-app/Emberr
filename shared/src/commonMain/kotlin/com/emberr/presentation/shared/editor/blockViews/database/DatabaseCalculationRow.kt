package com.emberr.presentation.shared.editor.blockViews.database

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.emberr.domain.database.DatabaseCalculationResult
import com.emberr.domain.database.DatabaseRow
import com.emberr.domain.database.calculate
import com.emberr.domain.database.calculationOf
import com.emberr.domain.database.calculationsFor
import com.emberr.domain.database.formatCalculatedNumber
import com.emberr.domain.database.textFor
import com.emberr.domain.database.visibleColumnsInTableOrder
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseCalculationGroup
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.DatabaseNumberFormat
import com.emberr.domain.model.PropertyValueType
import com.emberr.domain.model.columnKey
import com.emberr.domain.model.valueTypeOf
import com.emberr.presentation.shared.components.EmberrMobileSubmenuOption
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.editor.blockViews.property.formatPropertyDate
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.chevron_right
import emberr.shared.generated.resources.sigma
import emberr.shared.generated.resources.x
import org.jetbrains.compose.resources.painterResource
import emberr.shared.generated.resources.database_calculate
import emberr.shared.generated.resources.database_remove_calculation
import emberr.shared.generated.resources.database_calculation_none
import emberr.shared.generated.resources.database_day_count
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private val CalculationCellMinHeight = 36.dp

@Composable
internal fun DatabaseCalculationRow(
    block: DatabaseBlock,
    rows: List<DatabaseRow>,
    columnWidth: (DatabaseColumnTarget) -> Int,
    columnDragState: DatabaseColumnDragState,
    frozenColumns: Set<DatabaseColumnTarget>,
    tableScrollState: ScrollState,
    showsSelectionColumn: Boolean
) {
    val columns = block.visibleColumnsInTableOrder()
    if (columns.none { block.calculationOf(it) != null }) return
    val draggedBackground = draggedColumnBackground()
    val frozenBackground = MaterialTheme.colorScheme.background

    Row {
        if (showsSelectionColumn) {
            Spacer(
                modifier = Modifier
                    .staysInPlaceWhileScrolling(frozenColumns.isNotEmpty(), tableScrollState, frozenBackground)
                    .width(DatabaseSelectionColumnWidth)
                    .defaultMinSize(minHeight = CalculationCellMinHeight)
            )
        }
        columns.forEach { column ->
            key(column.columnKey) {
                DatabaseCalculationCell(
                    block = block,
                    rows = rows,
                    column = column,
                    width = columnWidth(column),
                    modifier = Modifier
                        .staysInPlaceWhileScrolling(column in frozenColumns, tableScrollState, frozenBackground)
                        .raisedWhileColumnDragged(columnDragState, column)
                        .followsColumnDrag(columnDragState, column, draggedBackground)
                )
            }
        }
    }
}

@Composable
private fun DatabaseCalculationCell(
    block: DatabaseBlock,
    rows: List<DatabaseRow>,
    column: DatabaseColumnTarget,
    width: Int,
    modifier: Modifier = Modifier
) {
    val calculation = block.calculationOf(column)
    val valueType = block.valueTypeOf(column) ?: PropertyValueType.TEXT
    val result = remember(rows, column, valueType, calculation) {
        calculation?.let { calculate(rows, column, valueType, it) }
    }

    Box(
        modifier = modifier
            .width(width.dp)
            .defaultMinSize(minHeight = CalculationCellMinHeight)
            .padding(horizontal = DatabaseCellHorizontalPadding, vertical = 8.dp),
        contentAlignment = Alignment.CenterEnd
    ) {
        if (calculation != null && result != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = calculation.shortDisplayName(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = result.displayTextIn(block.numberFormats[column.columnKey]),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun DatabaseCalculateOption(
    block: DatabaseBlock,
    column: DatabaseColumnTarget,
    editor: DatabaseBlockEditor,
    closeMenuAnd: (() -> Unit) -> Unit
) {
    DatabaseMenuLayer(
        title = stringResource(Res.string.database_calculate),
        anchor = { openLayer -> DatabaseCalculateMenuRow(block = block, column = column, onClick = openLayer) }
    ) { closeCalculateAnd ->
        DatabaseCalculateChoices(
            block = block,
            column = column,
            editor = editor,
            closeAnd = { action -> closeCalculateAnd { closeMenuAnd(action) } }
        )
    }
}

@Composable
internal fun DatabaseCalculateMenuRow(block: DatabaseBlock, column: DatabaseColumnTarget, onClick: () -> Unit) {
    val calculation = block.calculationOf(column)
    DatabaseMenuOption(
        label = stringResource(Res.string.database_calculate),
        icon = { DatabaseOptionIcon(Res.drawable.sigma) },
        trailing = if (calculation == null) null else {
            {
                Text(
                    text = calculation.displayName(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1
                )
            }
        },
        onClick = onClick
    )
}

@Composable
internal fun DatabaseCalculateSubmenu(
    block: DatabaseBlock,
    column: DatabaseColumnTarget,
    editor: DatabaseBlockEditor,
    isOpen: Boolean,
    onOpen: () -> Unit,
    onClose: () -> Unit,
    closeMenuAnd: (() -> Unit) -> Unit
) {
    val calculation = block.calculationOf(column)
    val valueType = block.valueTypeOf(column) ?: PropertyValueType.TEXT
    val calculationsByGroup = calculationsFor(valueType).groupBy { it.group }
    var openGroup by remember { mutableStateOf<DatabaseCalculationGroup?>(null) }
    LaunchedEffect(isOpen) {
        if (!isOpen) openGroup = null
    }

    EmberrMobileSubmenuOption(
        label = stringResource(Res.string.database_calculate),
        icon = { DatabaseOptionIcon(Res.drawable.sigma) },
        isOpen = isOpen,
        onOpen = onOpen,
        onClose = onClose
    ) {
        calculationsByGroup.forEach { (group, options) ->
            key(group) {
                EmberrMobileSubmenuOption(
                    label = group.displayName(),
                    isOpen = openGroup == group,
                    onOpen = { openGroup = group },
                    onClose = { openGroup = null }
                ) {
                    options.forEach { option ->
                        DatabaseMenuOption(
                            label = option.displayName(),
                            isSelected = option == calculation,
                            onClick = { closeMenuAnd { editor.setCalculation(block.id, column, option) } }
                        )
                    }
                }
            }
        }
        if (calculation != null) {
            DatabaseMenuOption(
                label = stringResource(Res.string.database_remove_calculation),
                icon = { DatabaseOptionIcon(Res.drawable.x, tint = MaterialTheme.colorScheme.error) },
                labelColor = MaterialTheme.colorScheme.error,
                onClick = { closeMenuAnd { editor.setCalculation(block.id, column, null) } }
            )
        }
    }
}

@Composable
internal fun DatabaseCalculateChoices(
    block: DatabaseBlock,
    column: DatabaseColumnTarget,
    editor: DatabaseBlockEditor,
    closeAnd: (() -> Unit) -> Unit
) {
    val calculation = block.calculationOf(column)
    val valueType = block.valueTypeOf(column) ?: PropertyValueType.TEXT
    val calculationsByGroup = calculationsFor(valueType).groupBy { it.group }

    calculationsByGroup.forEach { (group, options) ->
        key(group) {
            DatabaseMenuLayer(
                title = group.displayName(),
                anchor = { openGroup ->
                    DatabaseMenuOption(
                        label = group.displayName(),
                        isSelected = calculation?.group == group,
                        trailing = if (isDesktopPlatform) null else {
                            {
                                Icon(
                                    painter = painterResource(Res.drawable.chevron_right),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        },
                        onClick = openGroup
                    )
                }
            ) { closeGroupAnd ->
                options.forEach { option ->
                    DatabaseMenuOption(
                        label = option.displayName(),
                        isSelected = option == calculation,
                        onClick = {
                            closeGroupAnd { closeAnd { editor.setCalculation(block.id, column, option) } }
                        }
                    )
                }
            }
        }
    }

    if (calculation != null) {
        DatabaseMenuOption(
            label = stringResource(Res.string.database_remove_calculation),
            icon = { DatabaseOptionIcon(Res.drawable.x, tint = MaterialTheme.colorScheme.error) },
            labelColor = MaterialTheme.colorScheme.error,
            onClick = { closeAnd { editor.setCalculation(block.id, column, null) } }
        )
    }
}

@Composable
internal fun DatabaseCalculationResult.displayTextIn(numberFormat: DatabaseNumberFormat?): String {
    val number = (this as? DatabaseCalculationResult.NumberValue)?.number
    return if (number != null && numberFormat != null) numberFormat.textFor(number) else displayText()
}

@Composable
internal fun DatabaseCalculationResult.displayText(): String = when (this) {
    is DatabaseCalculationResult.Count -> value.toString()
    is DatabaseCalculationResult.Percent -> {
        val wholePercent = tenthsOfAPercent / 10
        val tenths = tenthsOfAPercent % 10
        if (tenths == 0) "$wholePercent%" else "$wholePercent.$tenths%"
    }
    is DatabaseCalculationResult.NumberValue -> number?.let { formatCalculatedNumber(it) } ?: stringResource(Res.string.database_calculation_none)
    is DatabaseCalculationResult.DateValue -> date?.let { formatPropertyDate(it) } ?: stringResource(Res.string.database_calculation_none)
    is DatabaseCalculationResult.DayCount -> days?.let { pluralStringResource(Res.plurals.database_day_count, it, it) }
        ?: stringResource(Res.string.database_calculation_none)
}
