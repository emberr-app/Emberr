// Shows a Markdown table as a grid with editable cells and the controls that add, remove or align rows and columns.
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
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.TextAlignment
import com.emberr.presentation.markdownfile.editing.MarkdownEditRules
import com.emberr.presentation.markdownfile.editing.tableWithColumnAligned
import com.emberr.presentation.markdownfile.editing.tableWithColumnAt
import com.emberr.presentation.markdownfile.editing.tableWithRowBelow
import com.emberr.presentation.markdownfile.editing.tableWithoutColumn
import com.emberr.presentation.markdownfile.editing.tableWithoutRow
import com.emberr.presentation.markdownfile.editing.textWithoutTable
import com.emberr.presentation.markdownfile.editing.valueWithoutSelection
import com.emberr.presentation.markdownfile.find.SectionMatches
import com.emberr.presentation.markdownfile.find.rememberTextWithMatches
import com.emberr.presentation.markdownfile.format.MarkdownTextMenu
import com.emberr.presentation.markdownfile.format.handleFormatShortcut
import com.emberr.presentation.markdownfile.format.valueWithSelectionFormat
import com.emberr.presentation.markdownfile.links.LinkTargets
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuDivider
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.menus.EmberrMenuIcon
import com.emberr.presentation.shared.components.menus.MenuAtTap
import com.emberr.presentation.shared.components.menus.menuTapAnchor
import com.emberr.presentation.shared.components.menus.rememberMenuTapAnchor
import com.emberr.presentation.shared.editor.blockViews.opensMenuOnRightClick
import com.emberr.presentation.shared.editor.blockViews.property.toTextAlign
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.arrow_down
import emberr.shared.generated.resources.arrow_left
import emberr.shared.generated.resources.arrow_right
import emberr.shared.generated.resources.arrow_up
import emberr.shared.generated.resources.editor_align_center
import emberr.shared.generated.resources.editor_align_left
import emberr.shared.generated.resources.editor_align_right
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
import emberr.shared.generated.resources.textalign_center2
import emberr.shared.generated.resources.textalign_left2
import emberr.shared.generated.resources.textalign_right2
import emberr.shared.generated.resources.trash

private val buttonCornerRadius = 8.dp
internal val addColumnButtonWidth = 28.dp

/** How much narrower than the text a table in a quote is, so the button beside it stays inside a callout's box. */
internal val roomBesideQuotedTable = 16.dp
private val addButtonIconSize = 16.dp
private val buttonSidePadding = 8.dp
private val buttonVerticalPadding = 4.dp
private val gapAfterButtonIcon = 7.dp
private val menuWidth = 260.dp

/** Shows the grid with a button beside it for a new column and one under it for a new row. */
@Composable
fun PreviewTableView(
    table: PreviewTable,
    matches: SectionMatches,
    onReplaceSourceText: (SourceRange, String) -> Unit,
    modifier: Modifier
) {
    val onTableTextChange: (String) -> Unit = { newText -> onReplaceSourceText(table.sourceRange, newText) }
    val rowsHeight = table.rows.indices.sumOf { rowIndex -> table.heightOf(rowIndex).toDouble() }.toFloat()
    val pageColor = MaterialTheme.colorScheme.background
    val colorBehindButtons = if (table.isInQuote) Color.Transparent else pageColor
    Column(modifier.background(colorBehindButtons)) {
        Row(Modifier.weight(rowsHeight).fillMaxWidth()) {
            TableGrid(
                table = table,
                matches = matches,
                onReplaceSourceText = onReplaceSourceText,
                onTableTextChange = onTableTextChange,
                modifier = Modifier.weight(1f).fillMaxHeight().background(pageColor)
            )
            AddColumnButton(
                onClick = { onTableTextChange(tableWithColumnAt(table, table.columnCount)) },
                modifier = Modifier.width(addColumnButtonWidth).fillMaxHeight(table.heightOf(0) / rowsHeight)
            )
        }
        val buttonRowHeight = table.layout?.singleLineRowHeight ?: 1f
        Row(
            modifier = Modifier.weight(buttonRowHeight).fillMaxWidth().padding(end = addColumnButtonWidth),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NewRowButton(onClick = { onTableTextChange(tableWithRowBelow(table, table.rows.lastIndex)) })
            Spacer(Modifier.weight(1f))
            DeleteTableButton(onClick = { onTableTextChange(textWithoutTable(table)) })
        }
    }
}

/** Shows every cell of the table between thin lines. */
@Composable
private fun TableGrid(
    table: PreviewTable,
    matches: SectionMatches,
    onReplaceSourceText: (SourceRange, String) -> Unit,
    onTableTextChange: (String) -> Unit,
    modifier: Modifier
) {
    Column(modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        table.rows.forEachIndexed { rowIndex, row ->
            if (rowIndex > 0) HorizontalDivider()
            Row(Modifier.weight(table.heightOf(rowIndex)).fillMaxWidth()) {
                for (columnIndex in 0 until table.columnCount) {
                    if (columnIndex > 0) VerticalDivider()
                    val columnWidth = table.layout?.columnWidths?.get(columnIndex)
                    TableCellWithMenu(
                        table = table,
                        rowIndex = rowIndex,
                        columnIndex = columnIndex,
                        cell = row.getOrNull(columnIndex),
                        matches = matches,
                        onReplaceSourceText = onReplaceSourceText,
                        onTableTextChange = onTableTextChange,
                        modifier = (if (columnWidth == null) Modifier.weight(1f) else Modifier.width(columnWidth)).fillMaxHeight()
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
    matches: SectionMatches,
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
                PreviewTableCellField(
                    cell = cell,
                    isHeader = rowIndex == 0,
                    alignment = table.alignmentOf(columnIndex),
                    linkTargets = table.linkTargets,
                    matches = matches,
                    onReplaceSourceText = onReplaceSourceText
                )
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
    EmberrDesktopMenuDivider()
    ColumnAlignmentOptions(selectedAlignment = table.alignmentOf(columnIndex)) { alignment ->
        onTableTextChange(tableWithColumnAligned(table, columnIndex, alignment))
    }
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

/** Lists the alignments for the whole column, because Markdown can't align a single cell. */
@Composable
private fun ColumnAlignmentOptions(selectedAlignment: TextAlignment, onAlignmentChosen: (TextAlignment) -> Unit) {
    EmberrDesktopMenuOption(
        label = stringResource(Res.string.editor_align_left),
        icon = { EmberrMenuIcon(painterResource(Res.drawable.textalign_left2)) },
        isSelected = selectedAlignment == TextAlignment.LEFT,
        onClick = { onAlignmentChosen(TextAlignment.LEFT) }
    )
    EmberrDesktopMenuOption(
        label = stringResource(Res.string.editor_align_center),
        icon = { EmberrMenuIcon(painterResource(Res.drawable.textalign_center2)) },
        isSelected = selectedAlignment == TextAlignment.CENTER,
        onClick = { onAlignmentChosen(TextAlignment.CENTER) }
    )
    EmberrDesktopMenuOption(
        label = stringResource(Res.string.editor_align_right),
        icon = { EmberrMenuIcon(painterResource(Res.drawable.textalign_right2)) },
        isSelected = selectedAlignment == TextAlignment.RIGHT,
        onClick = { onAlignmentChosen(TextAlignment.RIGHT) }
    )
}

/** Shows the "+" beside the header that adds a column at the end. */
@Composable
private fun AddColumnButton(onClick: () -> Unit, modifier: Modifier) {
    val label = stringResource(Res.string.editor_table_add_column)
    Box(
        modifier = modifier.clip(RoundedCornerShape(buttonCornerRadius)).clickable(onClick = onClick),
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
                .clip(RoundedCornerShape(buttonCornerRadius))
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
            .clip(RoundedCornerShape(buttonCornerRadius))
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

/** Edits one cell with its formatting shown; long text wraps onto more lines. */
@Composable
private fun PreviewTableCellField(
    cell: PreviewTableCell,
    isHeader: Boolean,
    alignment: TextAlignment,
    linkTargets: LinkTargets,
    matches: SectionMatches,
    onReplaceSourceText: (SourceRange, String) -> Unit
) {
    val cellEdit = remember { TableCellEdit(cell) }
    cellEdit.follow(cell)
    val shownValue = cellEdit.value
    val previewColors = rememberMarkdownPreviewColors()
    val focusManager = LocalFocusManager.current
    val previewOf: (String) -> MarkdownPreview = remember(previewColors, linkTargets) {
        { text -> tableCellPreviewOf(text, previewColors, linkTargets) }
    }
    val preview = remember(shownValue.text, previewOf) { previewOf(shownValue.text) }
    val editRules = remember(previewOf) { MarkdownEditRules(holdsBlocks = false, previewOf = previewOf) }
    val textWithMatches = rememberTextWithMatches(preview.shownText, matches, cell)
    val previewTransformation = remember(preview, textWithMatches) {
        VisualTransformation { TransformedText(textWithMatches, preview.offsetMapping) }
    }
    val showValue: (TextFieldValue) -> Unit = { newValue -> cellEdit.show(newValue, onReplaceSourceText) }
    val applyTyping: (TextFieldValue) -> Unit = { newValue ->
        val singleLineValue = newValue.copy(text = newValue.text.replace('\n', ' '))
        showValue(editRules.valueAfter(cellEdit.value, singleLineValue))
    }
    val toggleFormat: (String) -> Unit = { menuFormat ->
        showValue(valueWithSelectionFormat(shownValue, menuFormat, preview, previewOf))
    }
    val deleteSelection: () -> Unit = { applyTyping(valueWithoutSelection(shownValue)) }
    MarkdownTextMenu(onDeleteSelection = deleteSelection, onToggleFormat = toggleFormat) {
        BasicTextField(
            value = shownValue,
            onValueChange = applyTyping,
            visualTransformation = previewTransformation,
            textStyle = tableCellTextStyle(MaterialTheme.typography.bodyLarge, isHeader).copy(
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = alignment.toTextAlign()
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .fillMaxWidth()
                .onPreviewKeyEvent { event -> handleFormatShortcut(event, toggleFormat) || handleCellKey(event, focusManager) }
        )
    }
}

/** Moves to the next cell with Tab and back with Shift+Tab, and ignores Enter, because a Markdown cell can't hold a line break. */
private fun handleCellKey(event: KeyEvent, focusManager: FocusManager): Boolean {
    if (event.key == Key.Enter || event.key == Key.NumPadEnter) return true
    if (event.key != Key.Tab) return false
    if (event.type == KeyEventType.KeyDown) {
        focusManager.moveFocus(if (event.isShiftPressed) FocusDirection.Previous else FocusDirection.Next)
    }
    return true
}

/** Gives a row's share of the table's height, which is the same for all rows while the layout isn't known. */
private fun PreviewTable.heightOf(rowIndex: Int): Float = layout?.rowHeights?.get(rowIndex) ?: 1f
