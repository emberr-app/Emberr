// The Timeline view in the database views What's New preview: its header, day grid and row bars, at the month or quarter zoom.
package com.emberr.presentation.whatsnew

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.database.TimelineZoom
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.time.DateTextStyle
import com.emberr.domain.util.time.formatDate
import com.emberr.domain.util.time.monthName
import com.emberr.presentation.shared.components.visuals.wholePixelLineWidth
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseDateViewMenuButton
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseRowChip
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseTableBorderWidth
import com.emberr.presentation.shared.editor.blockViews.database.DateViewRowChipShape
import com.emberr.presentation.shared.editor.blockViews.database.WEEKEND_DAY_ALPHA
import com.emberr.presentation.shared.editor.blockViews.database.displayName
import com.emberr.presentation.shared.editor.blockViews.database.isWeekend
import com.emberr.presentation.shared.editor.blockViews.database.timeline.BarHeight
import com.emberr.presentation.whatsnew.shared.UPDATE_PREVIEW_SAMPLE_MONTH
import com.emberr.presentation.whatsnew.shared.UPDATE_PREVIEW_SAMPLE_YEAR
import com.emberr.presentation.whatsnew.shared.UpdatePreviewTargets
import com.emberr.ui.theme.LocalFirstDayOfWeek
import com.emberr.ui.theme.tableGridLineColor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.chevron_down
import emberr.shared.generated.resources.database_calendar_next_month
import emberr.shared.generated.resources.database_calendar_previous_month
import emberr.shared.generated.resources.database_timeline_next_quarter
import emberr.shared.generated.resources.database_timeline_previous_quarter
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.stringResource

private const val TIMELINE_SHOWN_DAYS = 90
private const val TIMELINE_EMPTY_LINE_COUNT = 1
private const val ZOOM_MILLIS = 700
private val PhoneZoomButtonTopPadding = 6.dp
private val MonthHeaderHeight = 28.dp
private val QuarterHeaderHeight = 40.dp
private val TimelineLineHeight = 40.dp
private val TimelineMinimumDayLabelWidth = 22.dp
private val TimelineMonthLabelInset = 4.dp
private val TimelineTitleInsideMinimumWidth = 64.dp
private val TimelineOutsideTitleGap = 6.dp
private val MonthDayWidth = 30.dp
private val QuarterDayWidth = if (isDesktopPlatform) 10.dp else 8.dp

/** The Timeline view: the header with the month, arrows and zoom button, the grid of days, a line under the header and under every row, and a bar per row. */
@Composable
internal fun DatabasePreviewTimelineView(rows: List<DatabasePreviewRow>, isZoomedOut: Boolean, targets: UpdatePreviewTargets) {
    val dayWidth by animateDpAsState(if (isZoomedOut) QuarterDayWidth else MonthDayWidth, tween(ZOOM_MILLIS))
    val headerHeight by animateDpAsState(if (isZoomedOut) QuarterHeaderHeight else MonthHeaderHeight, tween(ZOOM_MILLIS))
    val shownDays = remember { timelineShownDays() }
    val lineColor = tableGridLineColor
    val weekendColor = MaterialTheme.colorScheme.onSurface.copy(alpha = WEEKEND_DAY_ALPHA)
    val zoomButton: @Composable () -> Unit = {
        ZoomButton(isZoomedOut = isZoomedOut, modifier = targets.targetModifier(DATABASE_PREVIEW_ZOOM_TARGET))
    }
    Column {
        DatabasePreviewDateHeader(
            title = formatDate(LocalDate(UPDATE_PREVIEW_SAMPLE_YEAR, UPDATE_PREVIEW_SAMPLE_MONTH, 1), DateTextStyle.MONTH_YEAR),
            previousDescription = stringResource(if (isZoomedOut) Res.string.database_timeline_previous_quarter else Res.string.database_calendar_previous_month),
            nextDescription = stringResource(if (isZoomedOut) Res.string.database_timeline_next_quarter else Res.string.database_calendar_next_month),
            endButtons = {
                if (isDesktopPlatform) {
                    Spacer(modifier = Modifier.width(DatabasePreviewHeaderButtonGap))
                    zoomButton()
                    DatabasePreviewDatePropertyButton()
                }
            }
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clipToBounds()
                .drawBehind {
                    if (isZoomedOut) {
                        drawMonthStarts(shownDays, dayWidth.toPx(), lineColor)
                    } else {
                        drawWeekends(shownDays, dayWidth.toPx(), weekendColor)
                    }
                }
        ) {
            val headerModifier = Modifier.fillMaxWidth().height(headerHeight).databasePreviewGridBottomLine(lineColor)
            if (isZoomedOut) {
                TimelineMonthHeader(shownDays = shownDays, dayWidth = dayWidth, modifier = headerModifier)
            } else {
                TimelineDayHeader(shownDays = shownDays, dayWidth = dayWidth, modifier = headerModifier)
            }
            rows.forEach { row -> TimelineLine(row = row, dayWidth = dayWidth, lineColor = lineColor) }
            repeat(TIMELINE_EMPTY_LINE_COUNT) {
                Box(modifier = Modifier.fillMaxWidth().height(TimelineLineHeight).databasePreviewGridBottomLine(lineColor))
            }
        }
        if (!isDesktopPlatform) {
            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth().padding(top = PhoneZoomButtonTopPadding)) {
                zoomButton()
            }
        }
    }
}

/** Every day the sample Timeline spans, from the sample month's first day on. */
private fun timelineShownDays(): List<LocalDate> {
    val firstDay = LocalDate(UPDATE_PREVIEW_SAMPLE_YEAR, UPDATE_PREVIEW_SAMPLE_MONTH, 1)
    return (0 until TIMELINE_SHOWN_DAYS).map { dayIndex -> firstDay.plus(dayIndex, DateTimeUnit.DAY) }
}

/** The month zoom's header: each day's number centered on its day, skipping days when they get too narrow to label. */
@Composable
private fun TimelineDayHeader(shownDays: List<LocalDate>, dayWidth: Dp, modifier: Modifier = Modifier) {
    val daysPerLabel = ceil(TimelineMinimumDayLabelWidth / dayWidth).toInt()
    val labelEveryDays = if (daysPerLabel < 1) 1 else daysPerLabel
    Box(modifier = modifier) {
        shownDays.forEachIndexed { dayIndex, day ->
            if (dayIndex % labelEveryDays == 0) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.offset(x = dayWidth * dayIndex).width(dayWidth).fillMaxHeight()
                ) {
                    Text(
                        text = day.day.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

/** The quarter zoom's header: month names at each month's first day, and the day each week starts under them. */
@Composable
private fun TimelineMonthHeader(shownDays: List<LocalDate>, dayWidth: Dp, modifier: Modifier = Modifier) {
    val firstDayOfWeek = LocalFirstDayOfWeek.current
    Column(modifier = modifier) {
        TimelineHeaderLabelLine(shownDays = shownDays, dayWidth = dayWidth, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f)) { day ->
            if (day.day == 1) monthName(day.month) else null
        }
        TimelineHeaderLabelLine(shownDays = shownDays, dayWidth = dayWidth, color = MaterialTheme.colorScheme.outline, modifier = Modifier.weight(1f)) { day ->
            if (day.dayOfWeek == firstDayOfWeek) day.day.toString() else null
        }
    }
}

/** One line of header labels, each just inside the start of the day that labelOf names. */
@Composable
private fun TimelineHeaderLabelLine(
    shownDays: List<LocalDate>,
    dayWidth: Dp,
    color: Color,
    modifier: Modifier = Modifier,
    labelOf: (LocalDate) -> String?
) {
    Box(contentAlignment = Alignment.CenterStart, modifier = modifier.fillMaxWidth()) {
        shownDays.forEachIndexed { dayIndex, day ->
            val label = labelOf(day)
            if (label != null) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = color,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.offset(x = dayWidth * dayIndex + TimelineMonthLabelInset)
                )
            }
        }
    }
}

/** One row's line with a line under it, holding its bar at its first day and as long as it lasts: the real row chip when the title fits, or a plain bar with the title after it. */
@Composable
private fun TimelineLine(row: DatabasePreviewRow, dayWidth: Dp, lineColor: Color) {
    val barStart = dayWidth * (row.firstDay - 1)
    val barWidth = dayWidth * row.dayCount
    val showsTitleInside = barWidth >= TimelineTitleInsideMinimumWidth
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier.fillMaxWidth().height(TimelineLineHeight).databasePreviewGridBottomLine(lineColor)
    ) {
        val barModifier = Modifier.offset(x = barStart).width(barWidth).height(BarHeight)
        if (showsTitleInside) {
            DatabaseRowChip(row = row.asDatabaseRow, showsIcon = false, shape = DateViewRowChipShape, modifier = barModifier)
        } else {
            Box(modifier = barModifier.background(MaterialTheme.colorScheme.surface, DateViewRowChipShape))
            Text(
                text = row.title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                modifier = Modifier.offset(x = barStart + barWidth + TimelineOutsideTitleGap)
            )
        }
    }
}

/** Tints the weekend days, each dayWidthPixels wide, as the month zoom does. */
private fun DrawScope.drawWeekends(shownDays: List<LocalDate>, dayWidthPixels: Float, weekendColor: Color) {
    shownDays.forEachIndexed { dayIndex, day ->
        if (isWeekend(day)) {
            val left = (dayWidthPixels * dayIndex).roundToInt().toFloat()
            val right = (dayWidthPixels * (dayIndex + 1)).roundToInt().toFloat()
            drawRect(weekendColor, topLeft = Offset(left, 0f), size = Size(right - left, size.height))
        }
    }
}

/** Draws a thin line down the start of each month, as the quarter zoom does. */
private fun DrawScope.drawMonthStarts(shownDays: List<LocalDate>, dayWidthPixels: Float, lineColor: Color) {
    val lineWidth = wholePixelLineWidth(DatabaseTableBorderWidth)
    shownDays.forEachIndexed { dayIndex, day ->
        if (day.day == 1) {
            val x = (dayWidthPixels * dayIndex).roundToInt() + lineWidth / 2
            drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), lineWidth)
        }
    }
}

/** The Timeline's zoom button, naming the zoom shown with an arrow after it, like the real one. */
@Composable
private fun ZoomButton(isZoomedOut: Boolean, modifier: Modifier = Modifier) {
    val shownZoom = if (isZoomedOut) TimelineZoom.QUARTER else TimelineZoom.MONTH
    DatabaseDateViewMenuButton(
        text = shownZoom.displayName(),
        enabled = true,
        onClick = {},
        isMenuOpen = false,
        modifier = modifier,
        trailingIcon = Res.drawable.chevron_down
    )
}
