// The rows of the database Table view: title cells, property cells and each row's menu.
package com.emberr.presentation.shared.editor.blockViews.database.table

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.menus.mobileMenuArea
import com.emberr.presentation.shared.components.menus.mobileMenuTrigger
import com.emberr.presentation.shared.components.menus.opensMobileMenuOnHold
import com.emberr.presentation.shared.components.menus.rememberMobileMenuAnchor
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.database.DatabaseRow
import com.emberr.domain.database.activeView
import com.emberr.domain.database.effectiveStyleOf
import com.emberr.domain.database.emptyCell
import com.emberr.domain.database.todayInThisTimeZone
import com.emberr.domain.database.visibleColumnsInTableOrder
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseCellStyle
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.TextAlignment
import com.emberr.domain.model.columnKey
import com.emberr.presentation.shared.editor.blockViews.property.PropertyCheckboxValue
import com.emberr.presentation.shared.editor.blockViews.property.PropertyDateValue
import com.emberr.presentation.shared.editor.blockViews.property.PropertyPeopleValue
import com.emberr.presentation.shared.editor.blockViews.property.PropertyTagsValue
import com.emberr.presentation.shared.editor.blockViews.property.PropertyTextValue
import com.emberr.presentation.shared.editor.blockViews.property.toTextAlign
import com.emberr.presentation.shared.editor.text.TapToCursorPosition
import com.emberr.ui.theme.tableGridLineColor
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseActionsMenu
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseBlockEditor
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseCellHorizontalPadding
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseCellMinHeight
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseCellVerticalPadding
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseFormattedNumberCell
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseFormulaValue
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseGutterWidth
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuOption
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseOptionIcon
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseRowIcon
import com.emberr.presentation.shared.editor.blockViews.database.databaseCellLines
import com.emberr.presentation.shared.editor.blockViews.database.databaseCellTextColor
import com.emberr.presentation.shared.editor.blockViews.database.databaseGutterLines
import com.emberr.presentation.shared.editor.blockViews.database.draggedColumnBackground
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.copy
import emberr.shared.generated.resources.ellipsis
import emberr.shared.generated.resources.square_arrow_out_up_right
import emberr.shared.generated.resources.square_check
import emberr.shared.generated.resources.trash
import org.jetbrains.compose.resources.painterResource
import emberr.shared.generated.resources.common_untitled
import emberr.shared.generated.resources.database_delete_row
import emberr.shared.generated.resources.database_duplicate_row
import emberr.shared.generated.resources.database_open
import emberr.shared.generated.resources.database_open_row
import emberr.shared.generated.resources.database_row
import emberr.shared.generated.resources.database_row_options
import emberr.shared.generated.resources.database_select_row
import emberr.shared.generated.resources.editor_open_note
import org.jetbrains.compose.resources.stringResource

private val TitleCellEndPadding = 6.dp
private val TitleIconGap = 6.dp
private const val OpenRowIconAlpha = 0.6f
private val OpenRowIconGap = 4.dp
private val OpenRowIconPadding = 4.dp
private val OpenRowIconSize = 16.dp
private val RowOptionsIconPadding = 6.dp
private val RowOptionsIconSize = 16.dp

/** Shows one row of the Table view: its selection box while selecting, a cell per column, and the row menu button. */
@Composable
internal fun DatabaseRowItem(
    row: DatabaseRow,
    drawsBottomLine: Boolean,
    database: DatabaseBlock,
    shownRowIds: List<String>,
    rowCount: Int,
    columnWidth: (DatabaseColumnTarget) -> Int,
    onColumnWidthDragged: (DatabaseColumnTarget, Int) -> Unit,
    onColumnWidthChosen: (DatabaseColumnTarget, Int) -> Unit,
    showsIcon: Boolean,
    wrapsText: (DatabaseColumnTarget) -> Boolean,
    frozenColumns: Set<DatabaseColumnTarget>,
    tableScrollState: ScrollState,
    rowSelection: DatabaseRowSelection,
    inSelectionMode: Boolean,
    isLocked: Boolean,
    shouldTakeFocus: Boolean,
    historyStepsApplied: Int,
    columnDragState: DatabaseColumnDragState,
    editor: DatabaseBlockEditor,
    onOpenRow: (String) -> Unit,
    runAfterKeyboardCloses: (() -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val draggedBackground = draggedColumnBackground()
    val frozenBackground = MaterialTheme.colorScheme.background
    val blocksEdits = inSelectionMode || isLocked
    val today = todayInThisTimeZone()
    Row(modifier = modifier.height(IntrinsicSize.Max).defaultMinSize(minHeight = DatabaseCellMinHeight)) {
        if (rowSelection.isSelecting) {
            DatabaseRowCheckboxCell(
                isChecked = rowSelection.isSelected(row.noteId),
                enabled = !inSelectionMode,
                onToggle = { rowSelection.toggle(row.noteId) },
                drawsBottomLine = drawsBottomLine,
                modifier = Modifier.staysInPlaceWhileScrolling(frozenColumns.isNotEmpty(), tableScrollState, frozenBackground)
            )
        }
        database.visibleColumnsInTableOrder().forEach { column ->
            key(column.columnKey) {
                val cellStyle = database.effectiveStyleOf(row, column, today)
                DatabaseCellWithActions(
                    block = database,
                    rowNoteId = row.noteId,
                    column = column,
                    style = cellStyle,
                    shownRowIds = shownRowIds,
                    rowCount = rowCount,
                    width = columnWidth(column),
                    onWidthDragged = { onColumnWidthDragged(column, it) },
                    onWidthChosen = { onColumnWidthChosen(column, it) },
                    inSelectionMode = blocksEdits,
                    onSelectRow = { rowSelection.select(row.noteId) },
                    editor = editor,
                    runAfterKeyboardCloses = runAfterKeyboardCloses,
                    modifier = Modifier
                        .staysInPlaceWhileScrolling(
                            isFrozen = column in frozenColumns,
                            scrollState = tableScrollState,
                            background = frozenBackground
                        )
                        .raisedWhileColumnDragged(columnDragState, column)
                        .followsColumnDrag(columnDragState, column, draggedBackground)
                ) {
                    if (column == DatabaseColumnTarget.NotesTitle) {
                        key(historyStepsApplied) {
                            DatabaseTitleCell(
                                title = row.title,
                                showsIcon = showsIcon,
                                icon = row.icon,
                                width = columnWidth(column),
                                textColor = databaseCellTextColor(cellStyle),
                                alignment = cellStyle.alignment,
                                wrapsText = wrapsText(column),
                                drawsBottomLine = drawsBottomLine,
                                inSelectionMode = blocksEdits,
                                canOpen = !inSelectionMode,
                                shouldTakeFocus = shouldTakeFocus,
                                onTitleChange = { editor.renameRow(database.id, row.noteId, it) },
                                onFocusLost = { editor.finishTyping() },
                                onFocusTaken = { editor.clearRowToFocus() },
                                onOpen = { editor.openRow(row.noteId, onOpenRow) }
                            )
                        }
                    } else {
                        DatabasePropertyCell(
                            row = row,
                            database = database,
                            column = column,
                            style = cellStyle,
                            width = columnWidth(column),
                            wrapsText = wrapsText(column),
                            drawsBottomLine = drawsBottomLine,
                            inSelectionMode = blocksEdits,
                            historyStepsApplied = historyStepsApplied,
                            editor = editor,
                            runAfterKeyboardCloses = runAfterKeyboardCloses
                        )
                    }
                }
            }
        }
        DatabaseRowMenuButton(
            drawsBottomLine = drawsBottomLine,
            inSelectionMode = inSelectionMode,
            isLocked = isLocked,
            onOpen = { editor.openRow(row.noteId, onOpenRow) },
            onDuplicate = { editor.duplicateRow(database.id, database.activeView().id, shownRowIds, row.noteId) },
            onSelect = { rowSelection.select(row.noteId) },
            onDelete = { editor.deleteRow(row.noteId) },
            runAfterKeyboardCloses = runAfterKeyboardCloses
        )
    }
}

/** Shows a row's title cell, typed into in place, with its icon and a button to open the row. */
@Composable
private fun DatabaseTitleCell(
    title: String,
    showsIcon: Boolean,
    icon: String?,
    width: Int,
    textColor: Color?,
    alignment: TextAlignment?,
    wrapsText: Boolean,
    drawsBottomLine: Boolean,
    inSelectionMode: Boolean,
    canOpen: Boolean,
    shouldTakeFocus: Boolean,
    onTitleChange: (String) -> Unit,
    onFocusLost: () -> Unit,
    onFocusTaken: () -> Unit,
    onOpen: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    var fieldValue by remember { mutableStateOf(TextFieldValue(title, TextRange(title.length))) }
    val tapToCursor = remember { TapToCursorPosition() }
    val textMeasurer = rememberTextMeasurer()
    var isFocusRequestedByTap by remember { mutableStateOf(false) }
    val textsSentButNotYetEchoed = remember { mutableListOf<String>() }
    var isFocused by remember { mutableStateOf(false) }
    val lineColor = tableGridLineColor
    val textStyle = MaterialTheme.typography.bodyLarge.copy(
        color = textColor ?: MaterialTheme.colorScheme.onBackground,
        textAlign = alignment.toTextAlign()
    )

    // Shows a title changed elsewhere, but ignores the echo of text this cell just typed.
    LaunchedEffect(title) {
        if (fieldValue.text == title) {
            textsSentButNotYetEchoed.clear()
            return@LaunchedEffect
        }
        if (title in textsSentButNotYetEchoed) return@LaunchedEffect
        textsSentButNotYetEchoed.clear()
        fieldValue = TextFieldValue(title, TextRange(title.length))
    }

    // Focuses the title and opens the keyboard when this row was just added.
    LaunchedEffect(shouldTakeFocus) {
        if (!shouldTakeFocus) return@LaunchedEffect
        withFrameNanos { }
        runCatching { focusRequester.requestFocus() }
        keyboardController?.show()
        onFocusTaken()
    }

    // Focuses the title and opens the keyboard after a tap asked for it.
    LaunchedEffect(isFocusRequestedByTap) {
        if (!isFocusRequestedByTap) return@LaunchedEffect
        runCatching { focusRequester.requestFocus() }
        keyboardController?.show()
        isFocusRequestedByTap = false
    }

    Box(
        modifier = Modifier
            .width(width.dp)
            .fillMaxHeight()
            .defaultMinSize(minHeight = DatabaseCellMinHeight)
            .databaseCellLines(lineColor, drawsBottomLine)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = DatabaseCellHorizontalPadding, end = TitleCellEndPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showsIcon) {
                DatabaseRowIcon(icon = icon, emojiStyle = textStyle, modifier = Modifier.padding(end = TitleIconGap))
            }
            Box(modifier = Modifier.weight(1f)) {
                BasicTextField(
                    value = fieldValue,
                    onValueChange = { newValue ->
                        val cleanedValue = newValue.copy(text = newValue.text.replace('\n', ' ').replace('\r', ' '))
                        val textChanged = cleanedValue.text != fieldValue.text
                        fieldValue = cleanedValue
                        if (textChanged) {
                            textsSentButNotYetEchoed += cleanedValue.text
                            onTitleChange(cleanedValue.text)
                        }
                    },
                    enabled = !inSelectionMode,
                    singleLine = !wrapsText,
                    textStyle = textStyle,
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = DatabaseCellVerticalPadding)
                        .focusRequester(focusRequester)
                        .onFocusChanged { focusState ->
                            if (isFocused && !focusState.isFocused) onFocusLost()
                            isFocused = focusState.isFocused
                        }
                        .onPreviewKeyEvent { event ->
                            val isEnterPress = event.key == Key.Enter && event.type == KeyEventType.KeyDown
                            if (isEnterPress) focusManager.clearFocus()
                            isEnterPress
                        },
                    decorationBox = { innerTextField ->
                        Box(
                            modifier = Modifier.onPlaced { tapToCursor.textAreaCoordinates = it },
                            propagateMinConstraints = true
                        ) {
                            if (fieldValue.text.isEmpty()) {
                                Text(text = stringResource(Res.string.common_untitled), style = textStyle.copy(color = MaterialTheme.colorScheme.outline))
                            }
                            innerTextField()
                        }
                    }
                )

                if (!isFocused && !inSelectionMode && !isDesktopPlatform) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .pointerHoverIcon(PointerIcon.Text)
                            .onPlaced { tapToCursor.tapAreaCoordinates = it }
                            .pointerInput(wrapsText, textStyle) {
                                detectTapGestures(onTap = { tapPosition ->
                                    val cursorOffset = tapToCursor.cursorOffsetAt(tapPosition, AnnotatedString(fieldValue.text), textStyle, wrapsText, textMeasurer)
                                    if (cursorOffset != null) {
                                        fieldValue = fieldValue.copy(selection = TextRange(cursorOffset))
                                    }
                                    isFocusRequestedByTap = true
                                })
                            }
                    )
                }
            }

            if (canOpen) {
                IconTooltip(text = stringResource(Res.string.editor_open_note)) {
                    Icon(
                        painter = painterResource(Res.drawable.square_arrow_out_up_right),
                        contentDescription = stringResource(Res.string.database_open_row),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = OpenRowIconAlpha),
                        modifier = Modifier
                            .padding(start = OpenRowIconGap)
                            .clip(CircleShape)
                            .clickable(onClick = onOpen)
                            .padding(OpenRowIconPadding)
                            .size(OpenRowIconSize)
                    )
                }
            }
        }
    }
}

/** Shows one property cell of a row and lets its value be edited in place. */
@Composable
private fun DatabasePropertyCell(
    row: DatabaseRow,
    database: DatabaseBlock,
    column: DatabaseColumnTarget,
    style: DatabaseCellStyle,
    width: Int,
    wrapsText: Boolean,
    drawsBottomLine: Boolean,
    inSelectionMode: Boolean,
    historyStepsApplied: Int,
    editor: DatabaseBlockEditor,
    runAfterKeyboardCloses: (() -> Unit) -> Unit
) {
    val cell = row.cell(column) ?: database.emptyCell(column, row.noteId, now = 0L)
    val numberFormat = database.numberFormats[column.columnKey]
    val formulaResult = row.formulaResult(column)
    val lineColor = tableGridLineColor
    val valueModifier = Modifier.fillMaxWidth()
    val textColor = databaseCellTextColor(style)
    var hadFocus by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .width(width.dp)
            .fillMaxHeight()
            .defaultMinSize(minHeight = DatabaseCellMinHeight)
            .databaseCellLines(lineColor, drawsBottomLine)
            .onFocusChanged { focusState ->
                if (hadFocus && !focusState.hasFocus) editor.finishTyping()
                hadFocus = focusState.hasFocus
            },
        contentAlignment = Alignment.CenterStart
    ) {
        when {
            formulaResult != null -> DatabaseFormulaValue(
                result = formulaResult,
                textColor = textColor,
                alignment = style.alignment,
                modifier = valueModifier,
                numberFormat = numberFormat,
                wrapsText = wrapsText
            )
            cell == null -> Unit
            cell.valueType.holdsDate -> PropertyDateValue(
                block = cell,
                inSelectionMode = inSelectionMode,
                onUpdateDate = { editor.updateCellDate(database.id, row.noteId, column, it) },
                runAfterKeyboardCloses = runAfterKeyboardCloses,
                widthModifier = valueModifier,
                textColor = textColor,
                alignment = style.alignment,
                wrapsText = wrapsText
            )
            cell.valueType.holdsTags -> PropertyTagsValue(
                block = cell,
                inSelectionMode = inSelectionMode,
                onUpdateTags = { editor.updateCellTags(database.id, row.noteId, column, it) },
                runAfterKeyboardCloses = runAfterKeyboardCloses,
                widthModifier = valueModifier,
                tagTextStyle = MaterialTheme.typography.labelSmall,
                alignment = style.alignment,
                wrapsText = wrapsText
            )
            cell.valueType.holdsCheck -> PropertyCheckboxValue(
                block = cell,
                inSelectionMode = inSelectionMode,
                onUpdateChecked = { editor.updateCellChecked(database.id, row.noteId, column, it) },
                widthModifier = valueModifier,
                alignment = style.alignment
            )
            cell.valueType.holdsPeople -> PropertyPeopleValue(
                block = cell,
                inSelectionMode = inSelectionMode,
                onUpdatePeople = { editor.updateCellPeople(database.id, row.noteId, column, it) },
                runAfterKeyboardCloses = runAfterKeyboardCloses,
                widthModifier = valueModifier,
                pillsOpenPersonPage = false,
                alignment = style.alignment,
                wrapsText = wrapsText
            )
            cell.valueType.holdsNumber && numberFormat != null -> DatabaseFormattedNumberCell(
                cell = cell,
                format = numberFormat,
                inSelectionMode = inSelectionMode,
                textColor = textColor,
                alignment = style.alignment,
                historyStepsApplied = historyStepsApplied,
                onUpdateText = { editor.updateCellText(database.id, row.noteId, column, it) }
            )
            else -> key(historyStepsApplied) {
                PropertyTextValue(
                    block = cell,
                    inSelectionMode = inSelectionMode,
                    onUpdateText = { editor.updateCellText(database.id, row.noteId, column, it) },
                    widthModifier = valueModifier,
                    catchesTapsUntilFocused = true,
                    textColor = textColor,
                    alignment = style.alignment,
                    wrapsText = wrapsText
                )
            }
        }
    }
}

/** Shows the row's menu button at the end of the row, with open, duplicate, select and delete. */
@Composable
private fun DatabaseRowMenuButton(
    drawsBottomLine: Boolean,
    inSelectionMode: Boolean,
    isLocked: Boolean,
    onOpen: () -> Unit,
    onDuplicate: () -> Unit,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
    runAfterKeyboardCloses: (() -> Unit) -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    val lineColor = tableGridLineColor
    val menuAnchor = rememberMobileMenuAnchor()

    Box(
        modifier = Modifier
            .then(if (isDesktopPlatform) Modifier else Modifier.mobileMenuArea(menuAnchor))
            .width(DatabaseGutterWidth)
            .fillMaxHeight()
            .defaultMinSize(minHeight = DatabaseCellMinHeight)
            .databaseGutterLines(lineColor, drawsBottomLine),
        contentAlignment = Alignment.Center
    ) {
        if (!inSelectionMode) {
            IconTooltip(text = stringResource(Res.string.database_row_options)) {
                Icon(
                    painter = painterResource(Res.drawable.ellipsis),
                    contentDescription = stringResource(Res.string.database_row_options),
                    tint = MaterialTheme.colorScheme.outline,
                    modifier = Modifier
                        .then(
                            if (isDesktopPlatform) {
                                Modifier
                            } else {
                                Modifier
                                    .mobileMenuTrigger(menuAnchor)
                                    .opensMobileMenuOnHold(menuAnchor) { showMenu = true }
                            }
                        )
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = null,
                            indication = if (isDesktopPlatform) LocalIndication.current else null
                        ) { if (isDesktopPlatform) runAfterKeyboardCloses { showMenu = true } else showMenu = true }
                        .padding(RowOptionsIconPadding)
                        .size(RowOptionsIconSize)
                )
            }
        }

        Box(modifier = Modifier.matchParentSize()) {
            DatabaseActionsMenu(
                anchor = menuAnchor,
                expanded = showMenu,
                title = stringResource(Res.string.database_row),
                onDismiss = { showMenu = false }
            ) { closeAnd ->
                DatabaseMenuOption(
                    label = stringResource(Res.string.database_open),
                    icon = { DatabaseOptionIcon(Res.drawable.square_arrow_out_up_right) },
                    onClick = { closeAnd(onOpen) }
                )
                if (!isLocked) {
                    DatabaseMenuOption(
                        label = stringResource(Res.string.database_duplicate_row),
                        icon = { DatabaseOptionIcon(Res.drawable.copy) },
                        onClick = { closeAnd(onDuplicate) }
                    )
                    DatabaseMenuOption(
                        label = stringResource(Res.string.database_select_row),
                        icon = { DatabaseOptionIcon(Res.drawable.square_check) },
                        onClick = { closeAnd(onSelect) }
                    )
                    DatabaseMenuOption(
                        label = stringResource(Res.string.database_delete_row),
                        icon = { DatabaseOptionIcon(Res.drawable.trash, tint = MaterialTheme.colorScheme.error) },
                        labelColor = MaterialTheme.colorScheme.error,
                        onClick = { closeAnd(onDelete) }
                    )
                }
            }
        }
    }
}
