// The calculation row under the database table, and the Calculate menu that picks a column's calculation.
package com.emberr.presentation.shared.editor.blockViews.database.table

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
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.emberr.domain.database.DatabaseRow
import com.emberr.domain.database.calculate
import com.emberr.domain.database.calculationOf
import com.emberr.domain.database.calculationsFor
import com.emberr.domain.database.visibleColumnsInTableOrder
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseCalculation
import com.emberr.domain.model.DatabaseCalculationGroup
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.PropertyValueType
import com.emberr.domain.model.columnKey
import com.emberr.domain.model.valueTypeOf
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheetAction
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseBlockEditor
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseCellHorizontalPadding
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuLayer
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuOption
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseOptionIcon
import com.emberr.presentation.shared.editor.blockViews.database.displayName
import com.emberr.presentation.shared.editor.blockViews.database.displayTextIn
import com.emberr.presentation.shared.editor.blockViews.database.draggedColumnBackground
import com.emberr.presentation.shared.editor.blockViews.database.shortDisplayName
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.trash
import emberr.shared.generated.resources.chevron_right
import emberr.shared.generated.resources.sigma
import emberr.shared.generated.resources.x
import org.jetbrains.compose.resources.painterResource
import emberr.shared.generated.resources.database_calculate
import emberr.shared.generated.resources.database_remove_calculation
import org.jetbrains.compose.resources.stringResource

private val CalculationCellMinHeight = 36.dp
private val CalculationCellVerticalPadding = 8.dp
private val CalculationNameGap = 6.dp
private val CalculationGroupArrowSize = 16.dp

/** Shows the row under the table with each column's calculation, following frozen columns and column drags. */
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

/** Shows one column's calculation, such as "Sum 12", at the right of its cell, or nothing when it has none. */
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
        if (calculation == null) null else calculate(rows, column, valueType, calculation)
    }

    Box(
        modifier = modifier
            .width(width.dp)
            .defaultMinSize(minHeight = CalculationCellMinHeight)
            .padding(horizontal = DatabaseCellHorizontalPadding, vertical = CalculationCellVerticalPadding),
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
                Spacer(modifier = Modifier.width(CalculationNameGap))
                Text(
                    text = result.displayTextIn(block.numberFormats[column.columnKey]),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Shows the Calculate row of a column menu and opens the calculation picker, with a remove button on phones. */
@Composable
internal fun DatabaseCalculateOption(
    block: DatabaseBlock,
    column: DatabaseColumnTarget,
    editor: DatabaseBlockEditor
) {
    DatabaseMenuLayer(
        title = stringResource(Res.string.database_calculate),
        anchor = { openLayer -> DatabaseCalculateMenuRow(block = block, column = column, onClick = openLayer) },
        mobileHeaderAction = if (block.calculationOf(column) == null) {
            null
        } else {
            EmberrBottomSheetAction(
                icon = painterResource(Res.drawable.trash),
                contentDescription = stringResource(Res.string.database_remove_calculation),
                tint = MaterialTheme.colorScheme.error,
                closesSheet = true,
                onClick = { editor.setCalculation(block.id, column, null) }
            )
        }
    ) { closeCalculateAnd ->
        DatabaseCalculateChoices(
            block = block,
            column = column,
            editor = editor,
            closeAnd = closeCalculateAnd
        )
    }
}

/** Shows the Calculate menu row, with the column's calculation name on the right when it has one. */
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

/** Returns the calculations that fit the column's type, grouped as Count, Percent and More options. */
private fun DatabaseBlock.calculationGroupsFor(column: DatabaseColumnTarget): Map<DatabaseCalculationGroup, List<DatabaseCalculation>> =
    calculationsFor(valueTypeOf(column) ?: PropertyValueType.TEXT).groupBy { it.group }

/** Lists the calculation groups, each opening its calculations, then Remove calculation on desktop. */
@Composable
internal fun DatabaseCalculateChoices(
    block: DatabaseBlock,
    column: DatabaseColumnTarget,
    editor: DatabaseBlockEditor,
    closeAnd: (() -> Unit) -> Unit
) {
    val calculation = block.calculationOf(column)

    block.calculationGroupsFor(column).forEach { (group, options) ->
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
                                    modifier = Modifier.size(CalculationGroupArrowSize)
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
                            closeGroupAnd { editor.setCalculation(block.id, column, option) }
                        }
                    )
                }
            }
        }
    }

    if (calculation != null && isDesktopPlatform) {
        DatabaseMenuOption(
            label = stringResource(Res.string.database_remove_calculation),
            icon = { DatabaseOptionIcon(Res.drawable.x, tint = MaterialTheme.colorScheme.error) },
            labelColor = MaterialTheme.colorScheme.error,
            onClick = { closeAnd { editor.setCalculation(block.id, column, null) } }
        )
    }
}
