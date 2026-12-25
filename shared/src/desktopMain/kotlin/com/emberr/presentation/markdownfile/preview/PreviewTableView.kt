// Shows a Markdown table as a grid with editable cells and the controls that add or remove rows and columns.
package com.emberr.presentation.markdownfile.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.emberr.presentation.markdownfile.editing.MarkdownEditRules
import com.emberr.presentation.markdownfile.editing.tableWithColumnAt
import com.emberr.presentation.markdownfile.editing.tableWithRowBelow
import com.emberr.presentation.markdownfile.editing.tableWithoutColumn
import com.emberr.presentation.markdownfile.editing.tableWithoutRow
import com.emberr.presentation.markdownfile.editing.valueWithoutSelection
import com.emberr.presentation.markdownfile.find.TextSearchResult
import com.emberr.presentation.markdownfile.find.rememberTextWithMatches
import com.emberr.presentation.markdownfile.format.MarkdownTextMenu
import com.emberr.presentation.markdownfile.format.handleFormatShortcut
import com.emberr.presentation.markdownfile.format.valueWithSelectionFormat
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuDivider
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.menus.EmberrMenuIcon
import com.emberr.presentation.shared.components.menus.MenuAtTap
import com.emberr.presentation.shared.components.menus.menuTapAnchor
import com.emberr.presentation.shared.components.menus.rememberMenuTapAnchor
import com.emberr.presentation.shared.editor.blockViews.opensMenuOnRightClick
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.arrow_down
import emberr.shared.generated.resources.arrow_left
import emberr.shared.generated.resources.arrow_right
import emberr.shared.generated.resources.arrow_up
import emberr.shared.generated.resources.editor_table_add_column
import emberr.shared.generated.resources.editor_table_delete_column
import emberr.shared.generated.resources.editor_table_delete_row
import emberr.shared.generated.resources.editor_table_delete_table
import emberr.shared.generated.resources.editor_table_insert_column_left
import emberr.shared.generated.resources.editor_table_insert_column_right
import emberr.shared.generated.resources.editor_table_insert_row_above
import emberr.shared.generated.resources.editor_table_insert_row_below
import emberr.shared.generated.resources.editor_table_new_row
import emberr.shared.generated.resources.plus
import emberr.shared.generated.resources.trash

private val tableCornerRadius = 8.dp
private val tableCellSidePadding = 10.dp
internal val addColumnButtonWidth = 28.dp
private val addButtonIconSize = 16.dp
private val buttonSidePadding = 8.dp
private val buttonVerticalPadding = 4.dp
private val gapAfterButtonIcon = 7.dp
private val menuWidth = 260.dp

/** Shows the grid with a button beside it for a new column and one under it for a new row. */
@Composable
fun PreviewTableView(
    table: PreviewTable,
    searchResult: TextSearchResult,
    onReplaceSourceText: (SourceRange, String) -> Unit,
    modifier: Modifier
) {
    val onTableTextChange: (String) -> Unit = { newText -> onReplaceSourceText(table.sourceRange, newText) }
    Column(modifier.background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.weight(table.rows.size.toFloat()).fillMaxWidth()) {
            TableGrid(table, searchResult, onReplaceSourceText, onTableTextChange, Modifier.weight(1f).fillMaxHeight())
            AddColumnButton(
                onClick = { onTableTextChange(tableWithColumnAt(table, table.columnCount)) },
                modifier = Modifier.width(addColumnButtonWidth).fillMaxHeight(1f / table.rows.size)
            )
        }
        Row(Modifier.weight(1f).fillMaxWidth().padding(end = addColumnButtonWidth), verticalAlignment = Alignment.CenterVertically) {
            NewRowButton(onClick = { onTableTextChange(tableWithRowBelow(table, table.rows.lastIndex)) })
            Spacer(Modifier.weight(1f))
            DeleteTableButton(onClick = { onTableTextChange("") })
        }
    }
}

/** Shows every cell of the table between thin lines. */
@Composable
private fun TableGrid(
    table: PreviewTable,
    searchResult: TextSearchResult,
    onReplaceSourceText: (SourceRange, String) -> Unit,
    onTableTextChange: (String) -> Unit,
    modifier: Modifier
) {
    val shape = RoundedCornerShape(tableCornerRadius)
    Column(modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)) {
        table.rows.forEachIndexed { rowIndex, row ->
            if (rowIndex > 0) HorizontalDivider()
            Row(Modifier.weight(1f).fillMaxWidth()) {
                for (columnIndex in 0 until table.columnCount) {
                    if (columnIndex > 0) VerticalDivider()
                    TableCellWithMenu(
                        table = table,
                        rowIndex = rowIndex,
                        columnIndex = columnIndex,
                        cell = row.getOrNull(columnIndex),
                        searchResult = searchResult,
                        onReplaceSourceText = onReplaceSourceText,
                        onTableTextChange = onTableTextChange,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
            }
        }
    }
}

/** Shows one cell and opens its menu on right-click, or the text menu while the cell is being typed in. */
@Composable
private fun TableCellWithMenu(
    table: PreviewTable,
    rowIndex: Int,
    columnIndex: Int,
    cell: PreviewTableCell?,
    searchResult: TextSearchResult,
    onReplaceSourceText: (SourceRange, String) -> Unit,
    onTableTextChange: (String) -> Unit,
    modifier: Modifier
) {
    var isTyping by remember { mutableStateOf(false) }
    var isMenuOpen by remember { mutableStateOf(false) }
    val tapAnchor = rememberMenuTapAnchor()
    Box(
        modifier = modifier
            .menuTapAnchor(tapAnchor)
            .opensMenuOnRightClick(
                isEnabled = true,
                letsTextHandleRightClick = { isTyping },
                onRightClick = { isMenuOpen = true }
            )
            .onFocusChanged { focusState -> isTyping = focusState.hasFocus },
        contentAlignment = Alignment.CenterStart
    ) {
        if (cell != null) {
            Box(Modifier.padding(horizontal = tableCellSidePadding)) {
                PreviewTableCellField(cell, isHeader = rowIndex == 0, searchResult, onReplaceSourceText)
            }
        }
        MenuAtTap(tapAnchor, menuWidth = menuWidth) {
            EmberrDesktopMenu(expanded = isMenuOpen, onDismissRequest = { isMenuOpen = false }) {
                Column(Modifier.widthIn(max = menuWidth)) {
                    TableCellMenuOptions(table, rowIndex, columnIndex) { newText ->
                        isMenuOpen = false
                        onTableTextChange(newText)
                    }
                }
            }
        }
    }
}

/** Lists the row and column actions; the header can't be deleted or have a row above it, because Markdown tables start with it. */
@Composable
private fun TableCellMenuOptions(
    table: PreviewTable,
    rowIndex: Int,
    columnIndex: Int,
    onTableTextChange: (String) -> Unit
) {
    val isHeader = rowIndex == 0
    val deleteColor = MaterialTheme.colorScheme.error
    if (!isHeader) {
        EmberrDesktopMenuOption(
            label = stringResource(Res.string.editor_table_insert_row_above),
            icon = { EmberrMenuIcon(painterResource(Res.drawable.arrow_up)) },
            onClick = { onTableTextChange(tableWithRowBelow(table, rowIndex - 1)) }
        )
    }
    EmberrDesktopMenuOption(
        label = stringResource(Res.string.editor_table_insert_row_below),
        icon = { EmberrMenuIcon(painterResource(Res.drawable.arrow_down)) },
        onClick = { onTableTextChange(tableWithRowBelow(table, rowIndex)) }
    )
    EmberrDesktopMenuOption(
        label = stringResource(Res.string.editor_table_insert_column_left),
        icon = { EmberrMenuIcon(painterResource(Res.drawable.arrow_left)) },
        onClick = { onTableTextChange(tableWithColumnAt(table, columnIndex)) }
    )
    EmberrDesktopMenuOption(
        label = stringResource(Res.string.editor_table_insert_column_right),
        icon = { EmberrMenuIcon(painterResource(Res.drawable.arrow_right)) },
        onClick = { onTableTextChange(tableWithColumnAt(table, columnIndex + 1)) }
    )
    val canDeleteColumn = table.columnCount > 1
    if (!isHeader || canDeleteColumn) EmberrDesktopMenuDivider()
    if (!isHeader) {
        EmberrDesktopMenuOption(
            label = stringResource(Res.string.editor_table_delete_row),
            icon = { EmberrMenuIcon(painterResource(Res.drawable.trash), tint = deleteColor) },
            labelColor = deleteColor,
            onClick = { onTableTextChange(tableWithoutRow(table, rowIndex)) }
        )
    }
    if (canDeleteColumn) {
        EmberrDesktopMenuOption(
            label = stringResource(Res.string.editor_table_delete_column),
            icon = { EmberrMenuIcon(painterResource(Res.drawable.trash), tint = deleteColor) },
            labelColor = deleteColor,
            onClick = { onTableTextChange(tableWithoutColumn(table, columnIndex)) }
        )
    }
}

/** Shows the "+" beside the header that adds a column at the end. */
@Composable
private fun AddColumnButton(onClick: () -> Unit, modifier: Modifier) {
    val label = stringResource(Res.string.editor_table_add_column)
    Box(
        modifier = modifier.clip(RoundedCornerShape(tableCornerRadius)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        IconTooltip(text = label) {
            Icon(
                painterResource(Res.drawable.plus),
                contentDescription = label,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(addButtonIconSize)
            )
        }
    }
}

/** Shows the trash button under the table that deletes all of it. */
@Composable
private fun DeleteTableButton(onClick: () -> Unit) {
    val label = stringResource(Res.string.editor_table_delete_table)
    IconTooltip(text = label) {
        Icon(
            painterResource(Res.drawable.trash),
            contentDescription = label,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .clip(RoundedCornerShape(tableCornerRadius))
                .clickable(onClick = onClick)
                .padding(horizontal = buttonSidePadding, vertical = buttonVerticalPadding)
                .size(addButtonIconSize)
        )
    }
}

/** Shows the button under the table that adds a row at the end. */
@Composable
private fun NewRowButton(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(tableCornerRadius))
            .clickable(onClick = onClick)
            .padding(horizontal = buttonSidePadding, vertical = buttonVerticalPadding),
        horizontalArrangement = Arrangement.spacedBy(gapAfterButtonIcon),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painterResource(Res.drawable.plus),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(addButtonIconSize)
        )
        Text(
            text = stringResource(Res.string.editor_table_new_row),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/** Edits one cell with its formatting shown; spaces at its ends stay on screen only, because the file can't tell them from padding. */
@Composable
private fun PreviewTableCellField(
    cell: PreviewTableCell,
    isHeader: Boolean,
    searchResult: TextSearchResult,
    onReplaceSourceText: (SourceRange, String) -> Unit
) {
    var typedValue by remember { mutableStateOf(TextFieldValue(cell.text)) }
    val shownValue = if (typedValue.text.trim() == cell.text) typedValue else TextFieldValue(cell.text)
    val previewColors = rememberMarkdownPreviewColors()
    val preview = remember(shownValue.text, previewColors) { tableCellPreviewOf(shownValue.text, previewColors) }
    val editRules = remember(previewColors) {
        MarkdownEditRules(holdsBlocks = false) { text -> tableCellPreviewOf(text, previewColors) }
    }
    val textWithMatches = rememberTextWithMatches(preview.shownText, searchResult, cell)
    val previewTransformation = remember(preview, textWithMatches) {
        VisualTransformation { TransformedText(textWithMatches, preview.offsetMapping) }
    }
    val showValue: (TextFieldValue) -> Unit = { newValue ->
        typedValue = newValue
        val newCellText = newValue.text.trim()
        if (newCellText != cell.text) onReplaceSourceText(cell.sourceRange, newCellText.replace("|", "\\|"))
    }
    val applyTyping: (TextFieldValue) -> Unit = { newValue ->
        val singleLineValue = newValue.copy(text = newValue.text.replace('\n', ' '))
        showValue(editRules.valueAfter(shownValue, singleLineValue))
    }
    val toggleFormat: (String) -> Unit = { menuFormat ->
        showValue(valueWithSelectionFormat(shownValue, menuFormat, preview) { text -> tableCellPreviewOf(text, previewColors) })
    }
    val deleteSelection: () -> Unit = { applyTyping(valueWithoutSelection(shownValue)) }
    MarkdownTextMenu(onDeleteSelection = deleteSelection, onToggleFormat = toggleFormat) {
        BasicTextField(
            value = shownValue,
            onValueChange = applyTyping,
            visualTransformation = previewTransformation,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = if (isHeader) FontWeight.SemiBold else FontWeight.Normal
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .fillMaxWidth()
                .onPreviewKeyEvent { event -> handleFormatShortcut(event, toggleFormat) }
        )
    }
}
