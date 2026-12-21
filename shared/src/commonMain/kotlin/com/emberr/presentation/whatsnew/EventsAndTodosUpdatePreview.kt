// The What's New preview of a calendar day, under the calendar's own top bar, where events and to-dos look different and a to-do gets ticked.
package com.emberr.presentation.whatsnew

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.time.DateTextStyle
import com.emberr.domain.util.time.formatDate
import com.emberr.domain.util.time.formatHourLabel
import com.emberr.domain.util.time.weekdayName
import com.emberr.presentation.calendar.CalendarItemChip
import com.emberr.presentation.calendar.ItemTimeRange
import com.emberr.presentation.calendar.formatItemTimeRange
import com.emberr.presentation.calendar.toCategoryColor
import com.emberr.presentation.shared.components.buttons.TopBarIconButton
import com.emberr.presentation.shared.components.layout.TopHeaderBarButtonSize
import com.emberr.presentation.shared.components.visuals.EmberrShadowElevation
import com.emberr.presentation.shared.components.visuals.customEmberrShadow
import com.emberr.presentation.shared.components.visuals.emberrBorder
import com.emberr.presentation.shared.components.visuals.flippedHorizontally
import com.emberr.presentation.shared.components.visuals.orHighContrastLine
import com.emberr.presentation.whatsnew.shared.UPDATE_PREVIEW_POINTER_MOVE_MILLIS
import com.emberr.presentation.whatsnew.shared.UPDATE_PREVIEW_SAMPLE_MONTH
import com.emberr.presentation.whatsnew.shared.UPDATE_PREVIEW_SAMPLE_YEAR
import com.emberr.presentation.whatsnew.shared.UpdatePreviewFrame
import com.emberr.presentation.whatsnew.shared.UpdatePreviewLongPause
import com.emberr.presentation.whatsnew.shared.UpdatePreviewPointerPosition
import com.emberr.presentation.whatsnew.shared.UpdatePreviewScene
import com.emberr.presentation.whatsnew.shared.UpdatePreviewShortPause
import com.emberr.presentation.whatsnew.shared.UpdatePreviewStepPause
import com.emberr.presentation.whatsnew.shared.UpdatePreviewTapPoint
import com.emberr.presentation.whatsnew.shared.UpdatePreviewTargets
import com.emberr.presentation.whatsnew.shared.loopUpdatePreview
import com.emberr.presentation.whatsnew.shared.moveTo
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar_calendar_settings
import emberr.shared.generated.resources.calendar_hide_panel
import emberr.shared.generated.resources.calendar_view_day
import emberr.shared.generated.resources.chevron_down
import emberr.shared.generated.resources.chevron_left
import emberr.shared.generated.resources.cog
import emberr.shared.generated.resources.common_back
import emberr.shared.generated.resources.sidebar
import emberr.shared.generated.resources.whatsnew_preview_events_lunch
import emberr.shared.generated.resources.whatsnew_preview_events_plants
import emberr.shared.generated.resources.whatsnew_preview_events_slides
import kotlinx.coroutines.delay
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val SLIDES_CHECKBOX_TARGET = "slides_checkbox"
private const val FIRST_HOUR = 9
private const val SHOWN_HOUR_COUNT = 5
private const val MINUTES_PER_HOUR = 60
private const val TODO_MINUTES = 30
private const val LUNCH_MINUTES = 60
private const val HOUR_LABEL_ALPHA = 0.6f
private const val HOUR_LINE_ALPHA = 0.2f
private const val LUNCH_CATEGORY_COLOR_HEX = "#A0C4FF"
private val HourHeight = 72.dp
private val HourLabelColumnWidth = 56.dp
private val HourLabelTopPadding = 4.dp
private val ChipSideInset = if (isDesktopPlatform) 6.dp else 12.dp
private val ChipLabelsPadding = 8.dp
private val ChipLabelsTopPadding = 4.dp
private val ChipCheckboxSize = 18.dp
private const val SAMPLE_DAY = 12
private const val WEEKDAY_ALPHA = 0.6f
private val HeaderTopPadding = 20.dp
private val HeaderSidePadding = 16.dp
private val HeaderBottomPadding = 16.dp
private val HeaderButtonGap = if (isDesktopPlatform) 12.dp else 8.dp
private val DesktopTitleStartPadding = 24.dp
private val DesktopTitleEndPadding = 16.dp
private val DesktopWeekdayGap = 8.dp
private val PhoneTitleTopPadding = 8.dp
private val ViewModePillStartPadding = 18.dp
private val ViewModePillEndPadding = 14.dp
private val ViewModeChevronGap = 10.dp
private val ViewModeChevronDrop = 1.dp
private val ViewModeChevronSize = 16.dp
private val PointerRestX = 300.dp
private val PointerRestY = 440.dp

/** One timed item in the sample day: a to-do with a checkbox, or an event in its category's color. */
private class SampleItem(val title: String, val startHour: Int, val minutes: Int, val isTask: Boolean) {
    val timeRange: ItemTimeRange get() = ItemTimeRange(startMinuteOfDay = startHour * MINUTES_PER_HOUR, durationMinutes = minutes)
    val top: Dp get() = HourHeight * (startHour - FIRST_HOUR)
    val height: Dp get() = HourHeight * minutes / MINUTES_PER_HOUR
}

/** Loops the calendar day: the finger or pointer ticks a to-do while the event stays as it is. */
@Composable
internal fun EventsAndTodosUpdatePreview() {
    val plants = SampleItem(stringResource(Res.string.whatsnew_preview_events_plants), startHour = 9, minutes = TODO_MINUTES, isTask = true)
    val slides = SampleItem(stringResource(Res.string.whatsnew_preview_events_slides), startHour = 10, minutes = TODO_MINUTES, isTask = true)
    val lunch = SampleItem(stringResource(Res.string.whatsnew_preview_events_lunch), startHour = 12, minutes = LUNCH_MINUTES, isTask = false)
    val contentAlpha = remember { Animatable(0f) }
    val pointer = remember { UpdatePreviewPointerPosition() }
    val targets = remember { UpdatePreviewTargets() }
    var isPointerShown by remember { mutableStateOf(false) }
    var isSlidesTodoTicked by remember { mutableStateOf(false) }

    // Replays the preview steps forever while the preview is on screen.
    LaunchedEffect(Unit) {
        loopUpdatePreview(
            contentAlpha = contentAlpha,
            reset = {
                isSlidesTodoTicked = false
                pointer.snapTo(PointerRestX, PointerRestY)
            },
            steps = {
                delay(UpdatePreviewLongPause)
                isPointerShown = true
                pointer.moveTo(targets.pointIn(SLIDES_CHECKBOX_TARGET))
                delay(UpdatePreviewShortPause)
                isSlidesTodoTicked = true
                delay(UpdatePreviewStepPause)
                pointer.moveTo(PointerRestX, PointerRestY, UPDATE_PREVIEW_POINTER_MOVE_MILLIS)
                isPointerShown = false
            }
        )
    }

    UpdatePreviewFrame {
        UpdatePreviewScene(contentAlpha = contentAlpha, targets = targets) {
            Column {
                CalendarDayHeader(date = LocalDate(UPDATE_PREVIEW_SAMPLE_YEAR, UPDATE_PREVIEW_SAMPLE_MONTH, SAMPLE_DAY))
                HorizontalDivider(color = hourLineColor(), modifier = Modifier.padding(start = HourLabelColumnWidth))
                Row {
                    HourLabelColumn()
                    Box(modifier = Modifier.fillMaxWidth().height(HourHeight * SHOWN_HOUR_COUNT)) {
                        HourLines()
                        DayItem(item = plants, isDone = false)
                        DayItem(item = slides, isDone = isSlidesTodoTicked)
                        DayItem(item = lunch, isDone = false)
                        CheckboxSpot(item = slides, modifier = targets.targetModifier(SLIDES_CHECKBOX_TARGET))
                    }
                }
            }
            UpdatePreviewTapPoint(position = pointer, isShown = isPointerShown)
        }
    }
}

/** The calendar's top bar in Day view: back, the date with its weekday, and on desktop the view switcher and side panel button, then settings. */
@Composable
private fun CalendarDayHeader(date: LocalDate) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = HeaderSidePadding, end = HeaderSidePadding, top = HeaderTopPadding, bottom = HeaderBottomPadding)
    ) {
        HeaderIconButton(icon = painterResource(Res.drawable.chevron_left), description = stringResource(Res.string.common_back))
        if (isDesktopPlatform) {
            DesktopDayTitle(date = date, modifier = Modifier.weight(1f).padding(start = DesktopTitleStartPadding, end = DesktopTitleEndPadding))
        } else {
            PhoneDayTitle(date = date, modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(HeaderButtonGap), verticalAlignment = Alignment.CenterVertically) {
            if (isDesktopPlatform) {
                ViewModePill()
                val sidebarIcon = painterResource(Res.drawable.sidebar)
                HeaderIconButton(
                    icon = remember(sidebarIcon) { sidebarIcon.flippedHorizontally() },
                    description = stringResource(Res.string.calendar_hide_panel)
                )
            }
            HeaderIconButton(icon = painterResource(Res.drawable.cog), description = stringResource(Res.string.calendar_calendar_settings))
        }
    }
}

/** One round top bar button, drawn like the calendar's own. */
@Composable
private fun HeaderIconButton(icon: Painter, description: String) {
    TopBarIconButton(
        icon = icon,
        contentDescription = description,
        bgColor = MaterialTheme.colorScheme.background,
        tint = MaterialTheme.colorScheme.primary,
        onClick = {}
    )
}

/** The desktop title: the full date in bold with its weekday faded after it. */
@Composable
private fun DesktopDayTitle(date: LocalDate, modifier: Modifier = Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        Text(
            text = formatDate(date, DateTextStyle.FULL_MONTH_DAY_YEAR),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
        Text(
            text = weekdayName(date.dayOfWeek),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = WEEKDAY_ALPHA),
            maxLines = 1,
            modifier = Modifier.padding(start = DesktopWeekdayGap)
        )
    }
}

/** The phone title: the short date in bold, centered, with its weekday faded under it. */
@Composable
private fun PhoneDayTitle(date: LocalDate, modifier: Modifier = Modifier) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier.padding(top = PhoneTitleTopPadding)) {
        Text(
            text = formatDate(date, DateTextStyle.SHORT_MONTH_DAY_YEAR),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Text(
            text = weekdayName(date.dayOfWeek),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = WEEKDAY_ALPHA),
            textAlign = TextAlign.Center
        )
    }
}

/** The desktop view switcher showing Day, a round outlined pill like the calendar's own. */
@Composable
private fun ViewModePill() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .height(TopHeaderBarButtonSize)
            .emberrBorder(CircleShape)
            .customEmberrShadow(CircleShape, elevation = EmberrShadowElevation.Standard)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.background)
            .padding(start = ViewModePillStartPadding, end = ViewModePillEndPadding)
    ) {
        Text(
            text = stringResource(Res.string.calendar_view_day),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1
        )
        Icon(
            painter = painterResource(Res.drawable.chevron_down),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = ViewModeChevronGap).offset(y = ViewModeChevronDrop).size(ViewModeChevronSize)
        )
    }
}

/** The faint color of the calendar's hour lines. */
@Composable
private fun hourLineColor(): Color = MaterialTheme.colorScheme.outline.copy(alpha = HOUR_LINE_ALPHA).orHighContrastLine()

/** The hour labels down the side, like the calendar's day view. */
@Composable
private fun HourLabelColumn() {
    val usesTwentyFourHourClock = LocalUsesTwentyFourHourClock.current
    Column(modifier = Modifier.width(HourLabelColumnWidth)) {
        repeat(SHOWN_HOUR_COUNT) { hourIndex ->
            Text(
                text = formatHourLabel(FIRST_HOUR + hourIndex, usesTwentyFourHourClock),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = HOUR_LABEL_ALPHA),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().height(HourHeight).padding(top = HourLabelTopPadding)
            )
        }
    }
}

/** A faint line across the day at the top of every hour. */
@Composable
private fun HourLines() {
    val lineColor = hourLineColor()
    Column {
        repeat(SHOWN_HOUR_COUNT) {
            Box(modifier = Modifier.fillMaxWidth().height(HourHeight)) {
                HorizontalDivider(color = lineColor)
            }
        }
    }
}

/** One item drawn by the calendar's own box: a to-do with its checkbox, or an event in its category's color. */
@Composable
private fun DayItem(item: SampleItem, isDone: Boolean) {
    val hasCategory = !item.isTask
    CalendarItemChip(
        text = item.title,
        timeText = formatItemTimeRange(item.timeRange, LocalUsesTwentyFourHourClock.current),
        color = if (hasCategory) LUNCH_CATEGORY_COLOR_HEX.toCategoryColor() else MaterialTheme.colorScheme.surface,
        hasCategory = hasCategory,
        isTask = item.isTask,
        isDone = isDone,
        height = item.height,
        isInResizeMode = false,
        onResizeStart = { _, _ -> },
        onResizeMove = {},
        onResizeEnd = {},
        onResizeCancel = {},
        onClick = {},
        modifier = Modifier.offset(y = item.top).padding(horizontal = ChipSideInset).fillMaxWidth()
    )
}

/** An empty box over a to-do's checkbox, so the pointer can find it. */
@Composable
private fun CheckboxSpot(item: SampleItem, modifier: Modifier = Modifier) {
    Box(
        modifier = Modifier
            .offset(x = ChipSideInset + ChipLabelsPadding, y = item.top + ChipLabelsTopPadding)
            .size(ChipCheckboxSize)
            .then(modifier)
    )
}
