// Reminder menus and the date and time pickers they open.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.emberr.presentation.shared.components.reminders

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.time.daysOfWeekStartingFrom
import com.emberr.domain.util.time.daysSinceStartOfWeek
import com.emberr.presentation.shared.components.buttons.EmberrButtonPrimary
import com.emberr.presentation.shared.components.buttons.EmberrButtonSecondary
import com.emberr.presentation.shared.components.buttons.NoRippleIndicationNodeFactory
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.menus.EmberrDesktopSubmenu
import com.emberr.presentation.shared.components.menus.EmberrMenuIcon
import com.emberr.presentation.shared.components.menus.EmberrMobileMenu
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuDivider
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuOption
import com.emberr.presentation.shared.components.menus.MobileMenuAnchor
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheet
import com.emberr.presentation.shared.components.visuals.orHighContrastLine
import com.emberr.ui.theme.LocalEmberrFontStyle
import com.emberr.ui.theme.LocalFirstDayOfWeek
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import com.emberr.ui.theme.fontFamilyFor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.bell_off2
import emberr.shared.generated.resources.calendar_add3
import emberr.shared.generated.resources.calendar_day
import emberr.shared.generated.resources.chevron_left
import emberr.shared.generated.resources.chevron_right
import emberr.shared.generated.resources.clock_circle
import emberr.shared.generated.resources.common_back
import emberr.shared.generated.resources.common_cancel
import emberr.shared.generated.resources.common_save
import emberr.shared.generated.resources.components_choose_month_or_year
import emberr.shared.generated.resources.components_month_and_year
import emberr.shared.generated.resources.components_next_month
import emberr.shared.generated.resources.components_previous_month
import emberr.shared.generated.resources.components_reminder_all_day
import emberr.shared.generated.resources.components_reminder_custom_date
import emberr.shared.generated.resources.components_reminder_custom_time
import emberr.shared.generated.resources.components_reminder_in_15_mins
import emberr.shared.generated.resources.components_reminder_in_1_hour
import emberr.shared.generated.resources.components_reminder_in_3_hours
import emberr.shared.generated.resources.components_reminder_later_today
import emberr.shared.generated.resources.components_reminder_next_week
import emberr.shared.generated.resources.components_reminder_remove
import emberr.shared.generated.resources.components_reminder_this_evening
import emberr.shared.generated.resources.components_reminder_this_weekend
import emberr.shared.generated.resources.components_reminder_tomorrow
import emberr.shared.generated.resources.components_select_date
import emberr.shared.generated.resources.components_select_time
import emberr.shared.generated.resources.history2
import emberr.shared.generated.resources.history3
import emberr.shared.generated.resources.moon_cloud
import emberr.shared.generated.resources.sofa
import emberr.shared.generated.resources.square_arrows_right
import kotlinx.coroutines.launch
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import java.util.Calendar
import kotlin.math.abs
import com.emberr.domain.util.time.formatDate
import com.emberr.domain.util.time.DateTextStyle
import com.emberr.domain.util.time.weekdayLetter
import com.emberr.domain.util.time.monthName
import com.emberr.domain.util.time.dayPeriodName

private val DesktopMenuWidth = 240.dp
internal val DesktopDatePickerMenuWidth = 312.dp
internal val DesktopTimePickerMenuWidth = 292.dp
private val DesktopMenuDividerVerticalPadding = 4.dp
private val DesktopMenuDividerHorizontalPadding = 12.dp
private const val MenuValueAlpha = 0.6f

/** An extra row in the date menu with its current value on the right, optionally below a line; it opens desktopSubmenu on desktop, else closes the menu and runs onClick. */
class ReminderMenuExtraOption(
    val label: String,
    val icon: DrawableResource,
    val value: String? = null,
    val isSelected: Boolean = false,
    val hasDividerAbove: Boolean = false,
    val desktopSubmenu: ReminderMenuDesktopSubmenu? = null,
    val onClick: () -> Unit
)

/** A menu shown beside the date menu on desktop; its content gets whether it is open, how to close it, and how to close every menu. */
class ReminderMenuDesktopSubmenu(
    val widthEstimate: Dp,
    val content: @Composable (isOpen: Boolean, closeSubmenu: () -> Unit, closeAllMenus: () -> Unit) -> Unit
)

/** The date menu: details, day presets, a custom date, extra rows and Remove, as a desktop or phone menu. */
@Composable
fun ReminderPresetMenu(
    anchor: MobileMenuAnchor,
    expanded: Boolean,
    onDismiss: () -> Unit,
    onPresetSelected: (Long) -> Unit,
    onCustomSelected: () -> Unit,
    customDateInitialTimestamp: Long?,
    onCustomDateChosen: (Long) -> Unit,
    onRemove: (() -> Unit)? = null,
    detailsOption: ReminderMenuExtraOption? = null,
    extraOptions: List<ReminderMenuExtraOption> = emptyList()
) {
    if (isDesktopPlatform) {
        EmberrDesktopMenu(
            expanded = expanded,
            onDismissRequest = onDismiss,
            modifier = Modifier.width(DesktopMenuWidth)
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                if (detailsOption != null) {
                    ReminderMenuExtraOptionRow(option = detailsOption, onDismiss = onDismiss)
                    DesktopMenuDivider()
                }
                EmberrDesktopMenuOption(
                    label = stringResource(Res.string.components_reminder_later_today),
                    icon = { EmberrMenuIcon(Res.drawable.calendar_day) },
                    onClick = { onPresetSelected(getDatePresetTime(DatePresetType.LATER_TODAY)); onDismiss() }
                )
                EmberrDesktopMenuOption(
                    label = stringResource(Res.string.components_reminder_tomorrow),
                    icon = { EmberrMenuIcon(Res.drawable.calendar_day) },
                    onClick = { onPresetSelected(getDatePresetTime(DatePresetType.TOMORROW)); onDismiss() }
                )
                EmberrDesktopMenuOption(
                    label = stringResource(Res.string.components_reminder_this_weekend),
                    icon = { EmberrMenuIcon(Res.drawable.sofa) },
                    onClick = { onPresetSelected(getDatePresetTime(DatePresetType.THIS_WEEKEND)); onDismiss() }
                )
                EmberrDesktopMenuOption(
                    label = stringResource(Res.string.components_reminder_next_week),
                    icon = { EmberrMenuIcon(Res.drawable.square_arrows_right) },
                    onClick = { onPresetSelected(getDatePresetTime(DatePresetType.NEXT_WEEK)); onDismiss() }
                )
                EmberrDesktopSubmenu(
                    menuWidthEstimate = DesktopDatePickerMenuWidth,
                    anchor = { openPicker, _ ->
                        EmberrDesktopMenuOption(
                            label = stringResource(Res.string.components_reminder_custom_date),
                            icon = { EmberrMenuIcon(Res.drawable.calendar_add3) },
                            onClick = openPicker
                        )
                    }
                ) { isPickerOpen, closePicker ->
                    MinimalDatePickerDialog(
                        expanded = isPickerOpen,
                        initialTimestamp = customDateInitialTimestamp,
                        onDismiss = closePicker,
                        onConfirm = { millis -> onCustomDateChosen(millis); onDismiss() }
                    )
                }
                if (extraOptions.isNotEmpty()) {
                    DesktopMenuDivider()
                    extraOptions.forEach { option -> ReminderMenuExtraOptionRow(option = option, onDismiss = onDismiss) }
                }
                if (onRemove != null) {
                    DesktopMenuDivider()
                    EmberrDesktopMenuOption(
                        label = stringResource(Res.string.components_reminder_remove),
                        icon = { EmberrMenuIcon(Res.drawable.bell_off2, tint = MaterialTheme.colorScheme.error) },
                        labelColor = MaterialTheme.colorScheme.error,
                        onClick = { onRemove(); onDismiss() }
                    )
                }
            }
        }
    } else {
        EmberrMobileMenu(anchor = anchor, expanded = expanded, onDismissRequest = onDismiss) {
            if (detailsOption != null) {
                ReminderMenuExtraOptionRow(option = detailsOption, onDismiss = onDismiss)
                EmberrMobileMenuDivider()
            }
            EmberrMobileMenuOption(
                label = stringResource(Res.string.components_reminder_later_today),
                icon = { EmberrMenuIcon(Res.drawable.calendar_day) },
                onClick = { onPresetSelected(getDatePresetTime(DatePresetType.LATER_TODAY)); onDismiss() }
            )
            EmberrMobileMenuOption(
                label = stringResource(Res.string.components_reminder_tomorrow),
                icon = { EmberrMenuIcon(Res.drawable.calendar_day) },
                onClick = { onPresetSelected(getDatePresetTime(DatePresetType.TOMORROW)); onDismiss() }
            )
            EmberrMobileMenuOption(
                label = stringResource(Res.string.components_reminder_this_weekend),
                icon = { EmberrMenuIcon(Res.drawable.sofa) },
                onClick = { onPresetSelected(getDatePresetTime(DatePresetType.THIS_WEEKEND)); onDismiss() }
            )
            EmberrMobileMenuOption(
                label = stringResource(Res.string.components_reminder_next_week),
                icon = { EmberrMenuIcon(Res.drawable.square_arrows_right) },
                onClick = { onPresetSelected(getDatePresetTime(DatePresetType.NEXT_WEEK)); onDismiss() }
            )
            EmberrMobileMenuOption(
                label = stringResource(Res.string.components_reminder_custom_date),
                icon = { EmberrMenuIcon(Res.drawable.calendar_add3) },
                onClick = { onDismiss(); onCustomSelected() }
            )
            if (extraOptions.isNotEmpty()) {
                EmberrMobileMenuDivider()
                extraOptions.forEach { option -> ReminderMenuExtraOptionRow(option = option, onDismiss = onDismiss) }
            }
            if (onRemove != null) {
                EmberrMobileMenuDivider()
                EmberrMobileMenuOption(
                    label = stringResource(Res.string.components_reminder_remove),
                    icon = { EmberrMenuIcon(Res.drawable.bell_off2, tint = MaterialTheme.colorScheme.error) },
                    labelColor = MaterialTheme.colorScheme.error,
                    onClick = { onRemove(); onDismiss() }
                )
            }
        }
    }
}

/** A thin line between groups of rows in a desktop menu. */
@Composable
private fun DesktopMenuDivider() {
    HorizontalDivider(modifier = Modifier.padding(vertical = DesktopMenuDividerVerticalPadding, horizontal = DesktopMenuDividerHorizontalPadding))
}

/** Shows one extra date menu row as a desktop option, a desktop submenu row, or a phone option. */
@Composable
private fun ReminderMenuExtraOptionRow(option: ReminderMenuExtraOption, onDismiss: () -> Unit) {
    if (option.hasDividerAbove) {
        if (isDesktopPlatform) {
            DesktopMenuDivider()
        } else {
            EmberrMobileMenuDivider()
        }
    }
    val trailing = reminderMenuValueText(option.value)
    val onClick = {
        onDismiss()
        option.onClick()
    }
    val desktopSubmenu = option.desktopSubmenu
    if (isDesktopPlatform && desktopSubmenu != null) {
        EmberrDesktopSubmenu(
            menuWidthEstimate = desktopSubmenu.widthEstimate,
            anchor = { openSubmenu, _ ->
                EmberrDesktopMenuOption(label = option.label, isSelected = option.isSelected, icon = { EmberrMenuIcon(option.icon) }, trailing = trailing, onClick = openSubmenu)
            }
        ) { isOpen, closeSubmenu ->
            desktopSubmenu.content(isOpen, closeSubmenu, onDismiss)
        }
    } else if (isDesktopPlatform) {
        EmberrDesktopMenuOption(label = option.label, isSelected = option.isSelected, icon = { EmberrMenuIcon(option.icon) }, trailing = trailing, onClick = onClick)
    } else {
        EmberrMobileMenuOption(label = option.label, isSelected = option.isSelected, icon = { EmberrMenuIcon(option.icon) }, trailing = trailing, onClick = onClick)
    }
}

/** The faded current value shown at the right of a date menu row, or null when there is none. */
private fun reminderMenuValueText(value: String?): (@Composable () -> Unit)? {
    if (value == null) return null
    return {
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = MenuValueAlpha),
            maxLines = 1
        )
    }
}

@Composable
fun TimePresetMenu(
    anchor: MobileMenuAnchor,
    expanded: Boolean,
    onDismiss: () -> Unit,
    onPresetSelected: (Long) -> Unit,
    onCustomSelected: () -> Unit,
    customTimeInitialTimestamp: Long?,
    onCustomTimeChosen: (hour: Int, minute: Int) -> Unit,
    isAllDay: Boolean = false,
    onAllDaySelected: (() -> Unit)? = null,
    showsTimesFromNow: Boolean = true
) {
    if (isDesktopPlatform) {
        EmberrDesktopMenu(
            expanded = expanded,
            onDismissRequest = onDismiss,
            modifier = Modifier.width(DesktopMenuWidth)
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                if (onAllDaySelected != null) {
                    EmberrDesktopMenuOption(
                        label = stringResource(Res.string.components_reminder_all_day),
                        isSelected = isAllDay,
                        icon = { EmberrMenuIcon(Res.drawable.calendar_day) },
                        onClick = { onAllDaySelected(); onDismiss() }
                    )
                    DesktopMenuDivider()
                }
                if (showsTimesFromNow) {
                    EmberrDesktopMenuOption(
                        label = stringResource(Res.string.components_reminder_in_15_mins),
                        icon = { EmberrMenuIcon(Res.drawable.history2) },
                        onClick = { onPresetSelected(getTimePreset(TimePresetType.IN_15_MINS)); onDismiss() }
                    )
                    EmberrDesktopMenuOption(
                        label = stringResource(Res.string.components_reminder_in_1_hour),
                        icon = { EmberrMenuIcon(Res.drawable.history2) },
                        onClick = { onPresetSelected(getTimePreset(TimePresetType.IN_1_HOUR)); onDismiss() }
                    )
                    EmberrDesktopMenuOption(
                        label = stringResource(Res.string.components_reminder_in_3_hours),
                        icon = { EmberrMenuIcon(Res.drawable.history3) },
                        onClick = { onPresetSelected(getTimePreset(TimePresetType.IN_3_HOURS)); onDismiss() }
                    )
                    EmberrDesktopMenuOption(
                        label = stringResource(Res.string.components_reminder_this_evening),
                        icon = { EmberrMenuIcon(Res.drawable.moon_cloud) },
                        onClick = { onPresetSelected(getTimePreset(TimePresetType.THIS_EVENING)); onDismiss() }
                    )
                    DesktopMenuDivider()
                }
                EmberrDesktopSubmenu(
                    menuWidthEstimate = DesktopTimePickerMenuWidth,
                    anchor = { openPicker, _ ->
                        EmberrDesktopMenuOption(
                            label = stringResource(Res.string.components_reminder_custom_time),
                            icon = { EmberrMenuIcon(Res.drawable.clock_circle) },
                            onClick = openPicker
                        )
                    }
                ) { isPickerOpen, closePicker ->
                    MinimalTimePickerDialog(
                        expanded = isPickerOpen,
                        initialTimestamp = customTimeInitialTimestamp,
                        onDismiss = closePicker,
                        onConfirm = { hour, minute -> onCustomTimeChosen(hour, minute); onDismiss() }
                    )
                }
            }
        }
    } else {
        EmberrMobileMenu(anchor = anchor, expanded = expanded, onDismissRequest = onDismiss) {
            if (onAllDaySelected != null) {
                EmberrMobileMenuOption(
                    label = stringResource(Res.string.components_reminder_all_day),
                    isSelected = isAllDay,
                    icon = { EmberrMenuIcon(Res.drawable.calendar_day) },
                    onClick = { onAllDaySelected(); onDismiss() }
                )
                EmberrMobileMenuDivider()
            }
            if (showsTimesFromNow) {
                EmberrMobileMenuOption(
                    label = stringResource(Res.string.components_reminder_in_15_mins),
                    icon = { EmberrMenuIcon(Res.drawable.history2) },
                    onClick = { onPresetSelected(getTimePreset(TimePresetType.IN_15_MINS)); onDismiss() }
                )
                EmberrMobileMenuOption(
                    label = stringResource(Res.string.components_reminder_in_1_hour),
                    icon = { EmberrMenuIcon(Res.drawable.history2) },
                    onClick = { onPresetSelected(getTimePreset(TimePresetType.IN_1_HOUR)); onDismiss() }
                )
                EmberrMobileMenuOption(
                    label = stringResource(Res.string.components_reminder_in_3_hours),
                    icon = { EmberrMenuIcon(Res.drawable.history3) },
                    onClick = { onPresetSelected(getTimePreset(TimePresetType.IN_3_HOURS)); onDismiss() }
                )
                EmberrMobileMenuOption(
                    label = stringResource(Res.string.components_reminder_this_evening),
                    icon = { EmberrMenuIcon(Res.drawable.moon_cloud) },
                    onClick = { onPresetSelected(getTimePreset(TimePresetType.THIS_EVENING)); onDismiss() }
                )
                EmberrMobileMenuDivider()
            }
            EmberrMobileMenuOption(
                label = stringResource(Res.string.components_reminder_custom_time),
                icon = { EmberrMenuIcon(Res.drawable.clock_circle) },
                onClick = { onDismiss(); onCustomSelected() }
            )
        }
    }
}

// Custom date picker
private data class CalendarDate(val year: Int, val month: Int, val day: Int) // month is 0-11

private fun CalendarDate.toMillis(): Long {
    val cal = Calendar.getInstance()
    cal.set(year, month, day, 0, 0, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}

private fun Long.toCalendarDate(): CalendarDate {
    val cal = Calendar.getInstance().apply { timeInMillis = this@toCalendarDate }
    return CalendarDate(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH))
}

private fun daysInMonth(year: Int, month: Int): Int {
    val cal = Calendar.getInstance()
    cal.set(year, month, 1)
    return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
}

private fun leadingBlankDaysInMonth(year: Int, month: Int, firstDayOfWeek: DayOfWeek): Int =
    daysSinceStartOfWeek(LocalDate(year, month + 1, 1).dayOfWeek, firstDayOfWeek)

private class CustomDatePickerState(initialTimestamp: Long?) {
    private val initial = (initialTimestamp ?: System.currentTimeMillis()).toCalendarDate()

    var selectedDate by mutableStateOf(initial)
        private set
    var viewYear by mutableIntStateOf(initial.year)
        private set
    var viewMonth by mutableIntStateOf(initial.month)
        private set

    val selectedMillis: Long get() = selectedDate.toMillis()

    fun selectDay(day: Int) {
        selectedDate = CalendarDate(viewYear, viewMonth, day)
    }

    fun goToPreviousMonth() {
        if (viewMonth == 0) {
            viewMonth = 11
            viewYear -= 1
        } else {
            viewMonth -= 1
        }
    }

    fun goToNextMonth() {
        if (viewMonth == 11) {
            viewMonth = 0
            viewYear += 1
        } else {
            viewMonth += 1
        }
    }

    fun setMonthYear(month: Int, year: Int) {
        viewMonth = month
        viewYear = year
    }
}

@Composable
private fun rememberCustomDatePickerState(initialTimestamp: Long?): CustomDatePickerState {
    return remember { CustomDatePickerState(initialTimestamp) }
}

@Composable
private fun CustomCalendarHeader(
    viewYear: Int,
    viewMonth: Int,
    onHeaderClick: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .padding(start = 16.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onHeaderClick)
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = formatDate(LocalDate(viewYear, viewMonth + 1, 1), DateTextStyle.MONTH_YEAR),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.width(2.dp))
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = stringResource(Res.string.components_choose_month_or_year),
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(modifier = Modifier.weight(1f).padding(end = 2.dp))
        IconTooltip(text = stringResource(Res.string.components_previous_month)) {
            IconButton(onClick = onPreviousMonth, modifier = Modifier.size(32.dp)) {
                Icon(painterResource(Res.drawable.chevron_left), contentDescription = stringResource(Res.string.components_previous_month))
            }
        }
        IconTooltip(text = stringResource(Res.string.components_next_month)) {
            IconButton(onClick = onNextMonth, modifier = Modifier.size(32.dp).padding(end = 2.dp)) {
                Icon(painterResource(Res.drawable.chevron_right), contentDescription = stringResource(Res.string.components_next_month))
            }
        }
    }
}

@Composable
private fun CalendarWeekdayRow() {
    val weekdays = daysOfWeekStartingFrom(LocalFirstDayOfWeek.current).map { day -> weekdayLetter(day) }
    Row(modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
        weekdays.forEach { label ->
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }
        }
    }
}

@Composable
private fun CustomCalendarGrid(
    viewYear: Int,
    viewMonth: Int,
    selectedDate: CalendarDate,
    onDaySelected: (Int) -> Unit
) {
    val today = remember { System.currentTimeMillis().toCalendarDate() }
    val firstDayOfWeek = LocalFirstDayOfWeek.current
    val cells = remember(viewYear, viewMonth, firstDayOfWeek) {
        val daysCount = daysInMonth(viewYear, viewMonth)
        val startOffset = leadingBlankDaysInMonth(viewYear, viewMonth, firstDayOfWeek)
        buildList {
            repeat(startOffset) { add(null) }
            for (day in 1..daysCount) add(day)
            while (size % 7 != 0) add(null)
        }.chunked(7)
    }

    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        cells.forEach { week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                week.forEach { day ->
                    Box(
                        modifier = Modifier.weight(1f).aspectRatio(1f).padding(2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (day != null) {
                            val isSelected = selectedDate.year == viewYear &&
                                    selectedDate.month == viewMonth &&
                                    selectedDate.day == day
                            val isToday = today.year == viewYear &&
                                    today.month == viewMonth &&
                                    today.day == day

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .then(
                                        when {
                                            isSelected -> Modifier.background(MaterialTheme.colorScheme.primary)
                                            isToday -> Modifier.border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp))
                                            else -> Modifier
                                        }
                                    )
                                    .clickable { onDaySelected(day) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = day.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when {
                                        isSelected -> MaterialTheme.colorScheme.onPrimary
                                        isToday -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthYearPickerContent(
    initialMonth: Int,
    initialYear: Int,
    onBack: () -> Unit,
    onConfirm: (month: Int, year: Int) -> Unit
) {
    var selectedMonth by remember { mutableIntStateOf(initialMonth) }
    var selectedYear by remember { mutableIntStateOf(initialYear) }
    val years = remember { ((initialYear - 100)..(initialYear + 100)).map { it.toString() } }
    val pickerItemHeight = if (isDesktopPlatform) 40.dp else 44.dp

    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            WheelPicker(
                items = Month.entries.map { month -> monthName(month) },
                selectedIndex = selectedMonth,
                onItemSelected = { selectedMonth = it },
                itemHeight = pickerItemHeight,
                itemWidth = if (isDesktopPlatform) 108.dp else 124.dp,
                selectedSize = 18f,
                unselectedSize = 14f
            )
            Spacer(modifier = Modifier.width(12.dp))
            WheelPicker(
                items = years,
                selectedIndex = years.indexOf(selectedYear.toString()).coerceAtLeast(0),
                onItemSelected = { selectedYear = years[it].toInt() },
                itemHeight = pickerItemHeight
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            EmberrButtonSecondary(text = stringResource(Res.string.common_back), onClick = onBack, modifier = Modifier.weight(1f))
            EmberrButtonPrimary(
                text = stringResource(Res.string.common_save),
                onClick = { onConfirm(selectedMonth, selectedYear) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun MinimalDatePickerDialog(
    expanded: Boolean = true,
    initialTimestamp: Long?,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val pickerState = rememberCustomDatePickerState(initialTimestamp)
    var showMonthYearPicker by remember { mutableStateOf(false) }

    // Always land back on the calendar view the next time this dialog is opened.
    LaunchedEffect(expanded) {
        if (!expanded) showMonthYearPicker = false
    }

    val calendarContent = @Composable {
        Column(modifier = Modifier.fillMaxWidth()) {
            CustomCalendarHeader(
                viewYear = pickerState.viewYear,
                viewMonth = pickerState.viewMonth,
                onHeaderClick = { showMonthYearPicker = true },
                onPreviousMonth = { pickerState.goToPreviousMonth() },
                onNextMonth = { pickerState.goToNextMonth() }
            )
            CalendarWeekdayRow()
            CustomCalendarGrid(
                viewYear = pickerState.viewYear,
                viewMonth = pickerState.viewMonth,
                selectedDate = pickerState.selectedDate,
                onDaySelected = { day -> pickerState.selectDay(day) }
            )
        }
    }

    if (isDesktopPlatform) {
        EmberrDesktopMenu(
            expanded = expanded,
            onDismissRequest = onDismiss
        ) {
            Column(modifier = Modifier.width(300.dp).wrapContentHeight().padding(bottom = 12.dp)) {
                if (showMonthYearPicker) {
                    MonthYearPickerContent(
                        initialMonth = pickerState.viewMonth,
                        initialYear = pickerState.viewYear,
                        onBack = { showMonthYearPicker = false },
                        onConfirm = { month, year ->
                            pickerState.setMonthYear(month, year)
                            showMonthYearPicker = false
                        }
                    )
                } else {
                    calendarContent()

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f).orHighContrastLine()
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        EmberrButtonSecondary(text = stringResource(Res.string.common_cancel), onClick = onDismiss, modifier = Modifier.weight(1f))
                        EmberrButtonPrimary(
                            text = stringResource(Res.string.common_save),
                            onClick = { onConfirm(pickerState.selectedMillis); onDismiss() },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    } else {
        // the month/year picker is its own stacked EmberrBottomSheet, so opening it slides a
        // fresh sheet in on top instead of swapping this sheet's content in place
        EmberrBottomSheet(
            expanded = expanded,
            onDismiss = onDismiss,
            title = stringResource(Res.string.components_select_date)
        ) {
          CompositionLocalProvider(
            LocalIndication provides NoRippleIndicationNodeFactory,
            LocalRippleConfiguration provides null
          ) {
            calendarContent()

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                EmberrButtonSecondary(text = stringResource(Res.string.common_cancel), onClick = onDismiss, modifier = Modifier.weight(1f))
                EmberrButtonPrimary(
                    text = stringResource(Res.string.common_save),
                    onClick = { onConfirm(pickerState.selectedMillis); onDismiss() },
                    modifier = Modifier.weight(1f)
                )
            }
          }
        }

        EmberrBottomSheet(
            expanded = showMonthYearPicker,
            onDismiss = { showMonthYearPicker = false },
            title = stringResource(Res.string.components_month_and_year)
        ) {
          CompositionLocalProvider(
            LocalIndication provides NoRippleIndicationNodeFactory,
            LocalRippleConfiguration provides null
          ) {
            MonthYearPickerContent(
                initialMonth = pickerState.viewMonth,
                initialYear = pickerState.viewYear,
                onBack = { showMonthYearPicker = false },
                onConfirm = { month, year ->
                    pickerState.setMonthYear(month, year)
                    showMonthYearPicker = false
                }
            )
          }
        }
    }
}

@Composable
fun MinimalTimePickerDialog(
    expanded: Boolean = true,
    initialTimestamp: Long?,
    onDismiss: () -> Unit,
    onConfirm: (hour: Int, minute: Int) -> Unit
) {
    val cal = Calendar.getInstance().apply { if (initialTimestamp != null) timeInMillis = initialTimestamp }
    val initialMinute = cal.get(Calendar.MINUTE)
    var hourOfDay by remember { mutableIntStateOf(cal.get(Calendar.HOUR_OF_DAY)) }
    var minute by remember { mutableIntStateOf(initialMinute) }
    val usesTwentyFourHourClock = LocalUsesTwentyFourHourClock.current

    val pickerItemHeight = if (isDesktopPlatform) 40.dp else 44.dp

    val content = @Composable {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (usesTwentyFourHourClock) {
                    WheelPicker(
                        items = (0..23).map { it.toString().padStart(2, '0') },
                        selectedIndex = hourOfDay,
                        onItemSelected = { hourOfDay = it },
                        itemHeight = pickerItemHeight
                    )
                } else {
                    WheelPicker(
                        items = listOf(dayPeriodName(isAfternoon = false), dayPeriodName(isAfternoon = true)),
                        selectedIndex = if (hourOfDay < 12) 0 else 1,
                        onItemSelected = { hourOfDay = hourOfDay % 12 + if (it == 1) 12 else 0 },
                        itemHeight = pickerItemHeight
                    )
                    Spacer(Modifier.width(16.dp))
                    WheelPicker(
                        items = (1..12).map { it.toString().padStart(2, '0') },
                        selectedIndex = (hourOfDay + 11) % 12,
                        onItemSelected = { hourOfDay = (it + 1) % 12 + if (hourOfDay >= 12) 12 else 0 },
                        itemHeight = pickerItemHeight
                    )
                }
                Text(
                    text = ":",
                    fontFamily = fontFamilyFor(LocalEmberrFontStyle.current),
                    fontSize = 22.sp,
                    modifier = Modifier.padding(horizontal = 6.dp).offset(y = (-4).dp),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium
                )
                WheelPicker(
                    items = (0..59).map { it.toString().padStart(2, '0') },
                    selectedIndex = minute,
                    onItemSelected = { minute = it },
                    itemHeight = pickerItemHeight
                )
            }
        }
    }

    if (isDesktopPlatform) {
        EmberrDesktopMenu(
            expanded = expanded,
            onDismissRequest = onDismiss
        ) {
            Column(modifier = Modifier.width(280.dp).wrapContentHeight()) {
                content()

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f).orHighContrastLine()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    EmberrButtonSecondary(text = stringResource(Res.string.common_cancel), onClick = onDismiss, modifier = Modifier.weight(1f))
                    EmberrButtonPrimary(text = stringResource(Res.string.common_save), onClick = { onConfirm(hourOfDay, minute); onDismiss() }, modifier = Modifier.weight(1f))
                }
            }
        }
    } else {
        EmberrBottomSheet(expanded = expanded, onDismiss = onDismiss, title = stringResource(Res.string.components_select_time)) {
          CompositionLocalProvider(
            LocalIndication provides NoRippleIndicationNodeFactory,
            LocalRippleConfiguration provides null
          ) {
            content()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                EmberrButtonSecondary(text = stringResource(Res.string.common_cancel), onClick = onDismiss, modifier = Modifier.weight(1f))
                EmberrButtonPrimary(
                    text = stringResource(Res.string.common_save),
                    onClick = {
                        onConfirm(hourOfDay, minute)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                )
            }
          }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WheelPicker(
    items: List<String>,
    selectedIndex: Int,
    onItemSelected: (Int) -> Unit,
    selectedSize: Float = 22f,
    unselectedSize: Float = 16f,
    itemHeight: Dp = 44.dp,
    itemWidth: Dp = if (isDesktopPlatform) 48.dp else 64.dp
) {
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex)
    val snapBehavior = rememberSnapFlingBehavior(lazyListState = listState)
    val coroutineScope = rememberCoroutineScope()

    val centerIndex by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val visibleItemsInfo = layoutInfo.visibleItemsInfo
            if (visibleItemsInfo.isEmpty()) return@derivedStateOf -1
            val viewportCenter = layoutInfo.viewportEndOffset / 2
            val closestItem = visibleItemsInfo.minByOrNull { abs((it.offset + (it.size / 2)) - viewportCenter) }
            (closestItem?.index ?: 1) - 1
        }
    }

    LaunchedEffect(centerIndex, listState.isScrollInProgress) {
        if (!listState.isScrollInProgress && centerIndex in items.indices) {
            onItemSelected(centerIndex)
        }
    }

    LazyColumn(
        state = listState,
        flingBehavior = snapBehavior,
        modifier = Modifier
            .height(itemHeight * 3)
            .width(itemWidth),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item { Spacer(Modifier.height(itemHeight)) }
        items(items.size) { index ->
            val isSelected = centerIndex == index
            val animatedFontSize by animateFloatAsState(
                targetValue = if (isSelected) selectedSize else unselectedSize,
                animationSpec = spring(Spring.DampingRatioLowBouncy, Spring.StiffnessLow),
                label = "fontSize"
            )
            val animatedColor by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                animationSpec = tween(150),
                label = "color"
            )

            Box(
                modifier = Modifier
                    .height(itemHeight)
                    .fillMaxWidth()
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        coroutineScope.launch { listState.animateScrollToItem(index) }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = items[index],
                    fontFamily = fontFamilyFor(LocalEmberrFontStyle.current),
                    fontSize = animatedFontSize.sp,
                    fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                    color = animatedColor,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
        item { Spacer(Modifier.height(itemHeight)) }
    }
}

private enum class DatePresetType { LATER_TODAY, TOMORROW, THIS_WEEKEND, NEXT_WEEK }
private enum class TimePresetType { IN_15_MINS, IN_1_HOUR, IN_3_HOURS, THIS_EVENING }

private fun getDatePresetTime(type: DatePresetType): Long {
    val cal = Calendar.getInstance()
    when (type) {
        DatePresetType.LATER_TODAY -> cal.add(Calendar.HOUR_OF_DAY, 4)
        DatePresetType.TOMORROW -> { cal.add(Calendar.DAY_OF_YEAR, 1); cal.set(Calendar.HOUR_OF_DAY, 9); cal.set(Calendar.MINUTE, 0) }
        DatePresetType.THIS_WEEKEND -> { while (cal.get(Calendar.DAY_OF_WEEK) != Calendar.SATURDAY) { cal.add(Calendar.DATE, 1) }; cal.set(Calendar.HOUR_OF_DAY, 9); cal.set(Calendar.MINUTE, 0) }
        DatePresetType.NEXT_WEEK -> { do { cal.add(Calendar.DATE, 1) } while (cal.get(Calendar.DAY_OF_WEEK) != Calendar.MONDAY); cal.set(Calendar.HOUR_OF_DAY, 9); cal.set(Calendar.MINUTE, 0) }
    }
    cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}

private fun getTimePreset(type: TimePresetType): Long {
    val cal = Calendar.getInstance()
    when (type) {
        TimePresetType.IN_15_MINS -> cal.add(Calendar.MINUTE, 15)
        TimePresetType.IN_1_HOUR -> cal.add(Calendar.HOUR_OF_DAY, 1)
        TimePresetType.IN_3_HOURS -> cal.add(Calendar.HOUR_OF_DAY, 3)
        TimePresetType.THIS_EVENING -> { cal.set(Calendar.HOUR_OF_DAY, 18); cal.set(Calendar.MINUTE, 0) }
    }
    cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}