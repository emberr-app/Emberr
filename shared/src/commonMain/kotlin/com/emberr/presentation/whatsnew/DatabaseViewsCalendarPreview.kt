// The Calendar view in the database views What's New preview: the desktop week grid, or the phone's small month grid with row dots.
package com.emberr.presentation.whatsnew

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.time.DateTextStyle
import com.emberr.domain.util.time.daysOfWeekStartingFrom
import com.emberr.domain.util.time.formatDate
import com.emberr.domain.util.time.monthGridDates
import com.emberr.domain.util.time.shortWeekdayName
import com.emberr.domain.util.time.weekdayLetter
import com.emberr.presentation.shared.components.visuals.wholePixelLineWidth
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseDividerLine
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseRowChip
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseTableBorderWidth
import com.emberr.presentation.shared.editor.blockViews.database.DateViewRowChipShape
import com.emberr.presentation.shared.editor.blockViews.database.WEEKEND_DAY_ALPHA
import com.emberr.presentation.shared.editor.blockViews.database.isWeekend
import com.emberr.presentation.shared.editor.blockViews.database.timeline.BarHeight
import com.emberr.presentation.whatsnew.shared.UPDATE_PREVIEW_SAMPLE_MONTH
import com.emberr.presentation.whatsnew.shared.UPDATE_PREVIEW_SAMPLE_YEAR
import com.emberr.ui.theme.LocalFirstDayOfWeek
import com.emberr.ui.theme.tableGridLineColor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.database_calendar_next_month
import emberr.shared.generated.resources.database_calendar_previous_month
import kotlin.math.roundToInt
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import org.jetbrains.compose.resources.stringResource

private const val DAYS_IN_WEEK = 7
private const val PHONE_SELECTED_DAY = 5
private const val MOST_DOTS_PER_DAY = 3
private val CalendarCellPadding = 4.dp
private val WeekdayNameSidePadding = 8.dp
private val WeekdayNameVerticalPadding = 6.dp
private val CalendarDayNumberRowHeight = 32.dp
private val CalendarDayNumberSize = 22.dp
private val CalendarLaneHeight = 33.dp
private val CalendarWeekBottomPadding = 8.dp
private val CalendarWeekHeight = CalendarDayNumberRowHeight + CalendarLaneHeight + CalendarWeekBottomPadding
private val CalendarBarSideInset = 3.dp
private val WeekdayLettersGap = 6.dp
private val PhoneDayHeight = 40.dp
private val PhoneDayNumberSize = 30.dp
private val SelectedDayRingWidth = 1.5.dp
private val RowDotSize = 5.dp
private val RowDotGap = 2.dp
private val WeekdayLineGap = 8.dp
private val GapBelowWeekdayLine = WeekdayLineGap + RowDotSize + RowDotGap

/** The Calendar view: the month's name with its arrows and Today button, then the month as the desktop week grid or the phone's small grid with row dots. */
@Composable
internal fun DatabasePreviewCalendarView(rows: List<DatabasePreviewRow>) {
    val monthStart = LocalDate(UPDATE_PREVIEW_SAMPLE_YEAR, UPDATE_PREVIEW_SAMPLE_MONTH, 1)
    val firstDayOfWeek = LocalFirstDayOfWeek.current
    val gridDays = remember(firstDayOfWeek) { monthGridDates(monthStart, firstDayOfWeek) }
    Column {
        DatabasePreviewDateHeader(
            title = formatDate(monthStart, DateTextStyle.MONTH_YEAR),
            previousDescription = stringResource(Res.string.database_calendar_previous_month),
            nextDescription = stringResource(Res.string.database_calendar_next_month),
            endButtons = {
                if (isDesktopPlatform) DatabasePreviewDatePropertyButton()
            }
        )
        if (isDesktopPlatform) {
            DesktopCalendarMonth(rows = rows, gridDays = gridDays)
        } else {
            PhoneCalendarMonth(rows = rows, gridDays = gridDays)
        }
    }
}

/** The desktop month: weekday names, then one line per week with each row's bar across its days. */
@Composable
private fun DesktopCalendarMonth(rows: List<DatabasePreviewRow>, gridDays: List<LocalDate>) {
    val lineColor = tableGridLineColor
    Column(modifier = Modifier.fillMaxWidth().databasePreviewGridBottomLine(lineColor)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            daysOfWeekStartingFrom(LocalFirstDayOfWeek.current).forEach { dayOfWeek ->
                Text(
                    text = shortWeekdayName(dayOfWeek),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = WeekdayNameSidePadding, vertical = WeekdayNameVerticalPadding)
                )
            }
        }
        gridDays.chunked(DAYS_IN_WEEK).forEach { week -> DesktopCalendarWeek(week = week, rows = rows, lineColor = lineColor) }
    }
}

/** One desktop week line: its day cells with the lines between them, and the bar of every row that falls in the week. */
@Composable
private fun DesktopCalendarWeek(week: List<LocalDate>, rows: List<DatabasePreviewRow>, lineColor: Color) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(CalendarWeekHeight)
            .drawBehind { drawWeekLines(lineColor, wholePixelLineWidth(DatabaseTableBorderWidth)) }
    ) {
        val dayWidth = maxWidth / DAYS_IN_WEEK
        Row(modifier = Modifier.fillMaxSize()) {
            week.forEach { day -> DesktopCalendarDayCell(day = day, modifier = Modifier.weight(1f).fillMaxHeight()) }
        }
        rows.forEach { row ->
            val firstDayIndex = week.indexOfFirst { day -> day in row.days }
            val lastDayIndex = week.indexOfLast { day -> day in row.days }
            if (firstDayIndex >= 0) {
                DatabaseRowChip(
                    row = row.asDatabaseRow,
                    showsIcon = false,
                    shape = DateViewRowChipShape,
                    modifier = Modifier
                        .offset(x = dayWidth * firstDayIndex + CalendarBarSideInset, y = CalendarDayNumberRowHeight)
                        .width(dayWidth * (lastDayIndex - firstDayIndex + 1) - CalendarBarSideInset * 2)
                        .height(BarHeight)
                )
            }
        }
    }
}

/** Draws the line above a week, its outer edges and the lines between its days, as the real calendar does. */
private fun DrawScope.drawWeekLines(color: Color, lineWidth: Float) {
    drawLine(color, Offset(0f, lineWidth / 2), Offset(size.width, lineWidth / 2), lineWidth)
    drawLine(color, Offset(lineWidth / 2, 0f), Offset(lineWidth / 2, size.height), lineWidth)
    drawLine(color, Offset(size.width - lineWidth / 2, 0f), Offset(size.width - lineWidth / 2, size.height), lineWidth)
    for (dayIndex in 1 until DAYS_IN_WEEK) {
        val x = (size.width * dayIndex / DAYS_IN_WEEK).roundToInt().toFloat()
        drawLine(color, Offset(x, 0f), Offset(x, size.height), lineWidth)
    }
}

/** One desktop day: its number, grey outside the sample month, on a light tint at weekends. */
@Composable
private fun DesktopCalendarDayCell(day: LocalDate, modifier: Modifier = Modifier) {
    val background = if (isWeekend(day)) MaterialTheme.colorScheme.onSurface.copy(alpha = WEEKEND_DAY_ALPHA) else Color.Transparent
    Box(modifier = modifier.background(background).padding(CalendarCellPadding)) {
        Box(modifier = Modifier.size(CalendarDayNumberSize), contentAlignment = Alignment.Center) {
            Text(text = day.day.toString(), style = MaterialTheme.typography.labelSmall, color = dayNumberColor(day), maxLines = 1)
        }
    }
}

/** The day number's color: plain in the sample month, grey on the days of the months around it. */
@Composable
private fun dayNumberColor(day: LocalDate): Color =
    if (day.month.number == UPDATE_PREVIEW_SAMPLE_MONTH) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline

/** The phone month: weekday letters, then a small grid with the chosen day ringed and a dot per row on each day. */
@Composable
private fun PhoneCalendarMonth(rows: List<DatabasePreviewRow>, gridDays: List<LocalDate>) {
    val selectedDay = LocalDate(UPDATE_PREVIEW_SAMPLE_YEAR, UPDATE_PREVIEW_SAMPLE_MONTH, PHONE_SELECTED_DAY)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth().padding(bottom = WeekdayLettersGap)) {
            daysOfWeekStartingFrom(LocalFirstDayOfWeek.current).forEach { dayOfWeek ->
                Text(
                    text = weekdayLetter(dayOfWeek),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        DatabaseDividerLine(modifier = Modifier.padding(bottom = GapBelowWeekdayLine))
        gridDays.chunked(DAYS_IN_WEEK).forEach { week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                week.forEach { day ->
                    PhoneCalendarDay(
                        day = day,
                        isSelected = day == selectedDay,
                        rowCount = rows.count { row -> day in row.days },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/** One day of the phone's small grid: its number, ringed when chosen, and a dot for each row on it. */
@Composable
private fun PhoneCalendarDay(day: LocalDate, isSelected: Boolean, rowCount: Int, modifier: Modifier = Modifier) {
    val ringColor = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier.height(PhoneDayHeight)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(PhoneDayNumberSize).border(SelectedDayRingWidth, ringColor, CircleShape)
        ) {
            Text(text = day.day.toString(), style = MaterialTheme.typography.labelSmall, color = dayNumberColor(day), maxLines = 1)
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(RowDotGap),
            modifier = Modifier.height(RowDotSize + RowDotGap).padding(top = RowDotGap)
        ) {
            repeat(minOf(rowCount, MOST_DOTS_PER_DAY)) {
                Box(modifier = Modifier.size(RowDotSize).background(MaterialTheme.colorScheme.outline, CircleShape))
            }
        }
    }
}
