// The Calendar view of a database block: the month header, the rows placed on days, and dragging rows to other days.
package com.emberr.presentation.shared.editor.blockViews.database.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.emberr.domain.database.DatabaseBoardGroupValue
import com.emberr.domain.database.DatabaseRow
import com.emberr.domain.database.calendarDateColumn
import com.emberr.domain.database.calendarDateValueTypes
import com.emberr.domain.database.calendarDays
import com.emberr.domain.database.dayAfterMove
import com.emberr.domain.database.rowWithId
import com.emberr.domain.database.todayInThisTimeZone
import com.emberr.domain.database.withoutDateIn
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.DatabaseDateGrouping
import com.emberr.domain.model.DatabaseView
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.time.DateTextStyle
import com.emberr.domain.util.time.formatDate
import com.emberr.domain.util.time.monthGridDates
import com.emberr.presentation.shared.components.text.shownNoteTitle
import com.emberr.presentation.shared.components.text.shrinkToFitOneLine
import com.emberr.presentation.shared.components.visuals.highContrastBorder
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseBlockEditor
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseGroupColumnChoices
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenu
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuOption
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseRowIcon
import com.emberr.presentation.shared.editor.blockViews.database.DraggedItemShadowElevation
import com.emberr.presentation.shared.editor.blockViews.database.DraggedItemZIndex
import com.emberr.presentation.shared.editor.blockViews.database.displayLabelOf
import com.emberr.presentation.shared.editor.blockViews.database.rememberVerticalDragAutoScroll
import com.emberr.presentation.shared.editor.blockViews.database.verticalDragAutoScroll
import com.emberr.ui.theme.LocalFirstDayOfWeek
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar_day
import emberr.shared.generated.resources.chevron_left
import emberr.shared.generated.resources.chevron_right
import emberr.shared.generated.resources.database_calendar_by_date_property
import emberr.shared.generated.resources.database_calendar_date_property
import emberr.shared.generated.resources.database_calendar_needs_date_column
import emberr.shared.generated.resources.database_calendar_next_month
import emberr.shared.generated.resources.database_calendar_previous_month
import emberr.shared.generated.resources.database_calendar_rows_without_date
import emberr.shared.generated.resources.database_calendar_today
import emberr.shared.generated.resources.database_calendar_without_date_title
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private val CalendarButtonShape = RoundedCornerShape(8.dp)
private val CalendarArrowButtonSize = if (isDesktopPlatform) 32.dp else 40.dp
private val CalendarArrowIconSize = 18.dp
private val CalendarHeaderBottomGap = 8.dp
private val CalendarRowCornerRadius = 6.dp
internal val CalendarRowChipShape = RoundedCornerShape(CalendarRowCornerRadius)
private val CalendarDateButtonIconSize = 16.dp
private val CalendarHeaderButtonGap = 6.dp
private val CalendarRowChipHorizontalPadding = 6.dp
private val CalendarRowChipIconGap = 4.dp
private val CalendarMessagePadding = 12.dp
private val CalendarMonthToArrowsGap = 4.dp
private val CalendarDateButtonIconGap = 6.dp
private val CalendarTextButtonHorizontalPadding = 8.dp
private val CalendarTextButtonVerticalPadding = 6.dp

/** Follows a row being dragged onto another day of the calendar. */
@Stable
internal class CalendarDragState {
    var draggedRowNoteId by mutableStateOf<String?>(null)
    var grabbedDay by mutableStateOf<LocalDate?>(null)
    var pointerInRoot by mutableStateOf(Offset.Zero)
    var grabOffset by mutableStateOf(Offset.Zero)
    var draggedItemSize by mutableStateOf(IntSize.Zero)
    val dayBoundsInRoot = HashMap<LocalDate, Rect>()

    val isDragging: Boolean get() = draggedRowNoteId != null

    /** Starts dragging a row that was picked up on [dayItWasOn]. */
    fun startDrag(rowNoteId: String, dayItWasOn: LocalDate?, pointer: Offset, grabOffsetInItem: Offset, itemSize: IntSize) {
        draggedRowNoteId = rowNoteId
        grabbedDay = dayItWasOn
        pointerInRoot = pointer
        grabOffset = grabOffsetInItem
        draggedItemSize = itemSize
    }

    /** Returns the day whose cell is under [point], or null when the point is outside the month grid. */
    fun dayAt(point: Offset): LocalDate? =
        dayBoundsInRoot.entries.firstOrNull { (_, bounds) -> bounds.contains(point) }?.key

    /** Ends the drag without moving anything. */
    fun reset() {
        draggedRowNoteId = null
        grabbedDay = null
    }
}

/** Shows a month of the calendar with each row on the days its date covers. */
@Composable
internal fun DatabaseCalendar(
    block: DatabaseBlock,
    view: DatabaseView,
    rows: List<DatabaseRow>,
    inSelectionMode: Boolean,
    blocksEdits: Boolean,
    editor: DatabaseBlockEditor,
    onOpenRow: (String) -> Unit,
    runAfterKeyboardCloses: (() -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val dateColumn = block.calendarDateColumn(view)
    if (dateColumn == null) {
        Text(
            text = stringResource(Res.string.database_calendar_needs_date_column),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.outline,
            modifier = modifier.padding(vertical = CalendarMessagePadding)
        )
        return
    }

    val today = remember { todayInThisTimeZone() }
    var shownMonthStart by remember(view.id) { mutableStateOf(firstDayOfMonth(today)) }
    var selectedDay by remember(view.id) { mutableStateOf(today) }
    val firstDayOfWeek = LocalFirstDayOfWeek.current
    val gridDays = remember(shownMonthStart, firstDayOfWeek) { monthGridDates(shownMonthStart, firstDayOfWeek) }
    val rowsWithoutDate = remember(rows, dateColumn) { rows.withoutDateIn(dateColumn) }
    val dragState = remember { CalendarDragState() }
    val density = LocalDensity.current
    var calendarOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    val autoScroll = rememberVerticalDragAutoScroll(isDragging = dragState.isDragging, pointerInRoot = { dragState.pointerInRoot })
    val dropPreviewDays = dragState.previewDays(rows, dateColumn)

    /** Shows the month starting on [monthStart] and selects today in it, or else its first day. */
    fun showMonth(monthStart: LocalDate) {
        shownMonthStart = monthStart
        selectedDay = if (firstDayOfMonth(today) == monthStart) today else monthStart
    }

    /** Moves the dragged row by as many days as it was dragged, keeping how many days it lasts. */
    fun dropDraggedRow() {
        val rowNoteId = dragState.draggedRowNoteId
        val grabbedDay = dragState.grabbedDay
        val droppedDay = dragState.dayAt(dragState.pointerInRoot)
        dragState.reset()
        if (rowNoteId == null || grabbedDay == null || droppedDay == null || grabbedDay == droppedDay) return
        val row = rows.rowWithId(rowNoteId) ?: return
        val start = row.calendarDays(dateColumn)?.start ?: return
        editor.moveCard(
            blockId = block.id,
            viewId = view.id,
            rowNoteId = rowNoteId,
            column = dateColumn,
            from = DatabaseBoardGroupValue.DatePeriod(start, DatabaseDateGrouping.DAY),
            to = DatabaseBoardGroupValue.DatePeriod(dayAfterMove(start, grabbedDay, droppedDay), DatabaseDateGrouping.DAY),
            newManualRowOrder = null
        )
    }

    /** Adds a row whose date is [day]; the new row then opens like on a Board. */
    fun addRowOn(day: LocalDate) {
        editor.addRowInGroup(block.id, dateColumn, DatabaseBoardGroupValue.DatePeriod(day, DatabaseDateGrouping.DAY))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .verticalDragAutoScroll(autoScroll)
            .onGloballyPositioned { calendarOriginInRoot = it.positionInRoot() }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            DatabaseCalendarHeader(
                monthStart = shownMonthStart,
                inSelectionMode = inSelectionMode,
                onPreviousMonth = { showMonth(shownMonthStart.minus(1, DateTimeUnit.MONTH)) },
                onNextMonth = { showMonth(shownMonthStart.plus(1, DateTimeUnit.MONTH)) },
                onToday = { showMonth(firstDayOfMonth(today)) },
                modifier = Modifier.padding(bottom = CalendarHeaderBottomGap),
                desktopButtons = {
                    DatabaseCalendarDesktopButtons(
                        block = block,
                        view = view,
                        editor = editor,
                        dateColumn = dateColumn,
                        rowsWithoutDate = rowsWithoutDate,
                        inSelectionMode = inSelectionMode,
                        onOpenRow = onOpenRow,
                        runAfterKeyboardCloses = runAfterKeyboardCloses
                    )
                }
            )
            if (isDesktopPlatform) {
                DatabaseDesktopCalendarMonth(
                    showsIcon = view.showsIcon,
                    gridDays = gridDays,
                    shownMonth = shownMonthStart,
                    today = today,
                    rows = rows,
                    dateColumn = dateColumn,
                    inSelectionMode = inSelectionMode,
                    blocksEdits = blocksEdits,
                    dragState = dragState,
                    dropPreviewDays = dropPreviewDays,
                    onOpenRow = onOpenRow,
                    onAddRowOn = { day -> addRowOn(day) },
                    onDrop = { dropDraggedRow() }
                )
            } else {
                DatabasePhoneCalendarMonth(
                    view = view,
                    gridDays = gridDays,
                    shownMonth = shownMonthStart,
                    today = today,
                    selectedDay = selectedDay,
                    rows = rows,
                    dateColumn = dateColumn,
                    inSelectionMode = inSelectionMode,
                    blocksEdits = blocksEdits,
                    dragState = dragState,
                    dropPreviewDays = dropPreviewDays,
                    onSelectDay = { day -> selectedDay = day },
                    onOpenRow = onOpenRow,
                    onAddRowOn = { day -> addRowOn(day) },
                    onDrop = { dropDraggedRow() }
                )
            }
        }

        val draggedRow = rows.rowWithId(dragState.draggedRowNoteId)
        if (draggedRow != null) {
            val itemOffset = dragState.pointerInRoot - calendarOriginInRoot - dragState.grabOffset
            DatabaseCalendarRowChip(
                row = draggedRow,
                showsIcon = view.showsIcon,
                shape = CalendarRowChipShape,
                modifier = Modifier
                    .zIndex(DraggedItemZIndex)
                    .offset { IntOffset(itemOffset.x.roundToInt(), itemOffset.y.roundToInt()) }
                    .size(with(density) { dragState.draggedItemSize.width.toDp() }, with(density) { dragState.draggedItemSize.height.toDp() })
                    .shadow(elevation = DraggedItemShadowElevation, shape = CalendarRowChipShape)
            )
        }
    }
}

/** Returns the first day of the month [day] is in. */
private fun firstDayOfMonth(day: LocalDate): LocalDate = LocalDate(day.year, day.month, 1)

/** Returns the days the dragged row would cover if it were dropped now, or null when nothing is being dragged over a day. */
private fun CalendarDragState.previewDays(rows: List<DatabaseRow>, dateColumn: DatabaseColumnTarget): ClosedRange<LocalDate>? {
    val rowNoteId = draggedRowNoteId ?: return null
    val dayItWasOn = grabbedDay ?: return null
    val dayUnderPointer = dayAt(pointerInRoot) ?: return null
    val row = rows.rowWithId(rowNoteId) ?: return null
    val days = row.calendarDays(dateColumn) ?: return null
    val previewStart = dayAfterMove(days.start, dayItWasOn, dayUnderPointer)
    val previewEnd = dayAfterMove(days.endInclusive, dayItWasOn, dayUnderPointer)
    return previewStart..previewEnd
}

/** Shows the month name and arrows, the Today button (at the right end on phones), and [desktopButtons] at the right end on desktop. */
@Composable
private fun DatabaseCalendarHeader(
    monthStart: LocalDate,
    inSelectionMode: Boolean,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onToday: () -> Unit,
    modifier: Modifier = Modifier,
    desktopButtons: @Composable () -> Unit
) {
    val todayButton: @Composable () -> Unit = {
        DatabaseCalendarTextButton(text = stringResource(Res.string.database_calendar_today), enabled = !inSelectionMode, onClick = onToday)
    }

    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = formatDate(monthStart, DateTextStyle.MONTH_YEAR),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(modifier = Modifier.width(CalendarMonthToArrowsGap))
            DatabaseCalendarArrowButton(
                icon = Res.drawable.chevron_left,
                description = stringResource(Res.string.database_calendar_previous_month),
                enabled = !inSelectionMode,
                onClick = onPreviousMonth
            )
            DatabaseCalendarArrowButton(
                icon = Res.drawable.chevron_right,
                description = stringResource(Res.string.database_calendar_next_month),
                enabled = !inSelectionMode,
                onClick = onNextMonth
            )
            if (isDesktopPlatform) {
                todayButton()
            }
        }
        if (isDesktopPlatform) {
            desktopButtons()
        } else {
            todayButton()
        }
    }
}

/** Shows the desktop header's buttons on the right: the rows without a date, and the date property picker unless the database is locked. */
@Composable
private fun DatabaseCalendarDesktopButtons(
    block: DatabaseBlock,
    view: DatabaseView,
    editor: DatabaseBlockEditor,
    dateColumn: DatabaseColumnTarget,
    rowsWithoutDate: List<DatabaseRow>,
    inSelectionMode: Boolean,
    onOpenRow: (String) -> Unit,
    runAfterKeyboardCloses: (() -> Unit) -> Unit
) {
    if (rowsWithoutDate.isNotEmpty()) {
        DatabaseRowsWithoutDateButton(
            rowsWithoutDate = rowsWithoutDate,
            view = view,
            inSelectionMode = inSelectionMode,
            onOpenRow = onOpenRow,
            runAfterKeyboardCloses = runAfterKeyboardCloses
        )
    }
    if (!block.isLocked) {
        Spacer(modifier = Modifier.width(CalendarHeaderButtonGap))
        DatabaseCalendarDateButton(
            block = block,
            view = view,
            editor = editor,
            dateColumn = dateColumn,
            enabled = !inSelectionMode,
            runAfterKeyboardCloses = runAfterKeyboardCloses
        )
    }
}

/** Shows which date property places rows on the calendar on a filled button, and opens a menu to pick another one or add one. */
@Composable
private fun DatabaseCalendarDateButton(
    block: DatabaseBlock,
    view: DatabaseView,
    editor: DatabaseBlockEditor,
    dateColumn: DatabaseColumnTarget,
    enabled: Boolean,
    runAfterKeyboardCloses: (() -> Unit) -> Unit
) {
    var showsMenu by remember { mutableStateOf(false) }
    val style = MaterialTheme.typography.bodyLarge
    Box {
        Row(
            modifier = Modifier
                .clip(CalendarButtonShape)
                .background(MaterialTheme.colorScheme.surface)
                .highContrastBorder(CalendarButtonShape)
                .clickable(enabled = enabled, onClick = { runAfterKeyboardCloses { showsMenu = true } })
                .padding(horizontal = CalendarTextButtonHorizontalPadding, vertical = CalendarTextButtonVerticalPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(Res.drawable.calendar_day),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(CalendarDateButtonIconSize)
            )
            Spacer(modifier = Modifier.width(CalendarDateButtonIconGap))
            Text(
                text = stringResource(Res.string.database_calendar_by_date_property, block.displayLabelOf(dateColumn)),
                style = style,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                autoSize = shrinkToFitOneLine(style)
            )
        }
        DatabaseMenu(
            expanded = showsMenu,
            title = stringResource(Res.string.database_calendar_date_property),
            onDismiss = { showsMenu = false }
        ) { closeAnd ->
            DatabaseGroupColumnChoices(
                block = block,
                view = view,
                editor = editor,
                chosenColumn = dateColumn,
                allowedValueTypes = calendarDateValueTypes,
                offersNoGrouping = false,
                closeAnd = closeAnd
            )
        }
    }
}

/** Shows how many rows have no date, and opens a menu that lists them so they can be opened. */
@Composable
private fun DatabaseRowsWithoutDateButton(
    rowsWithoutDate: List<DatabaseRow>,
    view: DatabaseView,
    inSelectionMode: Boolean,
    onOpenRow: (String) -> Unit,
    runAfterKeyboardCloses: (() -> Unit) -> Unit
) {
    var showsMenu by remember { mutableStateOf(false) }
    Box {
        DatabaseCalendarTextButton(
            text = pluralStringResource(Res.plurals.database_calendar_rows_without_date, rowsWithoutDate.size, rowsWithoutDate.size),
            enabled = !inSelectionMode,
            onClick = { runAfterKeyboardCloses { showsMenu = true } }
        )
        DatabaseMenu(
            expanded = showsMenu,
            title = stringResource(Res.string.database_calendar_without_date_title),
            onDismiss = { showsMenu = false }
        ) { closeAnd ->
            rowsWithoutDate.forEach { row ->
                key(row.noteId) {
                    DatabaseMenuOption(
                        label = shownNoteTitle(row.title),
                        icon = if (view.showsIcon) {
                            { DatabaseRowIcon(icon = row.icon, emojiStyle = MaterialTheme.typography.bodyLarge) }
                        } else {
                            null
                        },
                        onClick = { closeAnd { onOpenRow(row.noteId) } }
                    )
                }
            }
        }
    }
}

/** Shows a small arrow button that moves the calendar one month back or forward. */
@Composable
private fun DatabaseCalendarArrowButton(icon: DrawableResource, description: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(CalendarArrowButtonSize)
            .clip(CalendarButtonShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = description,
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(CalendarArrowIconSize)
        )
    }
}

/** Shows a one-line text button in the calendar header's quiet grey. */
@Composable
private fun DatabaseCalendarTextButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    val style = if (isDesktopPlatform) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.labelSmall
    Text(
        text = text,
        style = style,
        color = MaterialTheme.colorScheme.outline,
        maxLines = 1,
        autoSize = shrinkToFitOneLine(style),
        modifier = Modifier
            .clip(CalendarButtonShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = CalendarTextButtonHorizontalPadding, vertical = CalendarTextButtonVerticalPadding)
    )
}

/** Shows a row as a small rounded chip with its title, and its own icon when [showsIcon] is on and it has one, as calendar bars and the dragged row look. */
@Composable
internal fun DatabaseCalendarRowChip(row: DatabaseRow, showsIcon: Boolean, shape: Shape, modifier: Modifier = Modifier) {
    val chosenIcon = row.icon
    Row(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surface, shape)
            .padding(horizontal = CalendarRowChipHorizontalPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showsIcon && chosenIcon != null) {
            DatabaseRowIcon(icon = chosenIcon, emojiStyle = MaterialTheme.typography.labelSmall)
            Spacer(modifier = Modifier.width(CalendarRowChipIconGap))
        }
        Text(
            text = shownNoteTitle(row.title),
            style = MaterialTheme.typography.labelSmall,
            color = if (row.title.isBlank()) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
