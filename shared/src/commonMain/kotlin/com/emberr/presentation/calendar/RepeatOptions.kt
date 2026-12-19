// The repeat field of the calendar item editor: preset choices, their desktop and phone menus, and the custom repeat dialog.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.emberr.presentation.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuFieldPadding
import com.emberr.domain.model.monthlyRepeatKindsFor
import com.emberr.domain.model.MonthlyRepeatKind
import com.emberr.domain.model.RecurrenceFrequency
import com.emberr.domain.model.RecurrenceRule
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuDivider
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.colorpicker.readableTextColorOn
import emberr.shared.generated.resources.calendar_choose_end_date
import emberr.shared.generated.resources.calendar_custom_repeat
import emberr.shared.generated.resources.calendar_decrease
import emberr.shared.generated.resources.calendar_done
import emberr.shared.generated.resources.calendar_ends
import emberr.shared.generated.resources.calendar_increase
import emberr.shared.generated.resources.calendar_on_date
import emberr.shared.generated.resources.calendar_on_these_days
import emberr.shared.generated.resources.calendar_repeat_custom
import emberr.shared.generated.resources.calendar_repeat_daily
import emberr.shared.generated.resources.calendar_repeat_every
import emberr.shared.generated.resources.calendar_repeat_every_day
import emberr.shared.generated.resources.calendar_repeat_every_days
import emberr.shared.generated.resources.calendar_repeat_every_month
import emberr.shared.generated.resources.calendar_repeat_every_months
import emberr.shared.generated.resources.calendar_repeat_every_week
import emberr.shared.generated.resources.calendar_repeat_every_weeks
import emberr.shared.generated.resources.calendar_repeat_every_year
import emberr.shared.generated.resources.calendar_repeat_every_years
import emberr.shared.generated.resources.calendar_repeat_monthly
import emberr.shared.generated.resources.calendar_repeat_never
import emberr.shared.generated.resources.calendar_repeat_on_days
import emberr.shared.generated.resources.calendar_repeat_summary_until
import emberr.shared.generated.resources.calendar_repeat_weekly
import emberr.shared.generated.resources.calendar_repeat_yearly
import emberr.shared.generated.resources.calendar_unit_days
import emberr.shared.generated.resources.calendar_unit_months
import emberr.shared.generated.resources.calendar_unit_weeks
import emberr.shared.generated.resources.calendar_unit_years
import emberr.shared.generated.resources.common_cancel
import kotlinx.datetime.DayOfWeek
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheet
import com.emberr.presentation.shared.components.menus.EmberrMobileMenu
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuOption
import com.emberr.presentation.shared.components.menus.MobileMenuAnchor
import com.emberr.presentation.shared.components.buttons.EmberrButtonPrimary
import com.emberr.presentation.shared.components.buttons.EmberrButtonSecondary
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.menus.EmberrDesktopSubmenu
import com.emberr.presentation.shared.components.reminders.MinimalDatePickerDialog
import com.emberr.presentation.shared.components.buttons.NoRippleIndicationNodeFactory
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.painterResource
import com.emberr.domain.util.time.daysOfWeekStartingFrom
import com.emberr.ui.theme.LocalFirstDayOfWeek
import com.emberr.presentation.shared.components.visuals.orHighContrastLine
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import com.emberr.domain.util.time.shortWeekdayName
import com.emberr.domain.util.time.weekdayLetter
import androidx.compose.material3.ExperimentalMaterial3Api

internal val InteractiveShape = RoundedCornerShape(12.dp)

/** A tappable row with an icon and a label, used to pick the end date of a repeat. */
@Composable
private fun ItemFieldRow(
    icon: Painter,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = InteractiveShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
            .clip(InteractiveShape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = FieldPadding, vertical = FieldPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
    }
}

/** A small pill for one choice in the custom repeat form, filled with the main color when selected. */
@Composable
private fun RepeatChoiceChip(
    label: String,
    color: Color,
    hasCategory: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val textColor = when {
        isSelected -> MaterialTheme.colorScheme.onPrimary
        hasCategory -> readableTextColorOn(color)
        else -> MaterialTheme.colorScheme.onSurface
    }

    Surface(
        shape = InteractiveShape,
        color = if (isSelected) MaterialTheme.colorScheme.primary else color,
        modifier = Modifier
            .clip(InteractiveShape)
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = textColor,
            modifier = Modifier.padding(horizontal = FieldPadding, vertical = 8.dp)
        )
    }
}

private val CustomRepeatMenuWidth = 340.dp
private val CustomRepeatButtonGap = 12.dp

/** The desktop repeat menu: a preset goes to onConfirm, and each change in the custom form goes to onRuleChange. */
@Composable
internal fun RepeatDesktopMenu(
    initialRule: RecurrenceRule?,
    anchorDate: LocalDate,
    showsNever: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (RecurrenceRule?) -> Unit,
    onRuleChange: (RecurrenceRule) -> Unit,
    expanded: Boolean = true
) {
    EmberrDesktopMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier.widthIn(min = PillMenuMinWidth, max = PillMenuMaxWidth)
    ) {
        if (showsNever) {
            EmberrDesktopMenuOption(label = stringResource(Res.string.calendar_repeat_never), onClick = { onConfirm(null) })
        }
        EmberrDesktopMenuOption(label = stringResource(Res.string.calendar_repeat_daily), onClick = { onConfirm(RecurrenceRule(frequency = RecurrenceFrequency.DAILY)) })
        EmberrDesktopMenuOption(
            label = stringResource(Res.string.calendar_repeat_weekly),
            onClick = { onConfirm(RecurrenceRule(frequency = RecurrenceFrequency.WEEKLY, daysOfWeek = setOf(anchorDate.dayOfWeek))) }
        )
        EmberrDesktopMenuOption(label = stringResource(Res.string.calendar_repeat_monthly), onClick = { onConfirm(RecurrenceRule(frequency = RecurrenceFrequency.MONTHLY)) })
        EmberrDesktopMenuOption(label = stringResource(Res.string.calendar_repeat_yearly), onClick = { onConfirm(RecurrenceRule(frequency = RecurrenceFrequency.YEARLY)) })
        EmberrDesktopSubmenu(
            opensOnHover = false,
            menuWidthEstimate = CustomRepeatMenuWidth,
            anchor = { openCustom, _ -> EmberrDesktopMenuOption(label = stringResource(Res.string.calendar_repeat_custom), onClick = openCustom) }
        ) { isCustomOpen, closeCustom ->
            EmberrDesktopMenu(
                expanded = isCustomOpen,
                onDismissRequest = closeCustom,
                modifier = Modifier.width(CustomRepeatMenuWidth)
            ) {
                CustomRepeatForm(
                    initialRule = initialRule,
                    anchorDate = anchorDate,
                    modifier = Modifier.padding(EmberrDesktopMenuFieldPadding),
                    onChange = onRuleChange,
                    showsCancelAndSave = false
                )
            }
        }
    }
}

/** The repeat options under a repeat chip or button, as a desktop menu or a phone menu, with "Never" only when showsNever is true. */
@Composable
internal fun BoxScope.RepeatOptionsMenu(
    anchor: MobileMenuAnchor,
    expanded: Boolean,
    initialRule: RecurrenceRule?,
    anchorDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (RecurrenceRule?) -> Unit,
    onRuleChange: (RecurrenceRule) -> Unit,
    showsNever: Boolean = true
) {
    if (isDesktopPlatform) {
        if (expanded) BelowPill {
            RepeatDesktopMenu(
                initialRule = initialRule,
                anchorDate = anchorDate,
                showsNever = showsNever,
                onDismiss = onDismiss,
                onConfirm = onConfirm,
                onRuleChange = onRuleChange
            )
        }
        return
    }

    var showsCustomRepeat by remember { mutableStateOf(false) }

    EmberrMobileMenu(anchor = anchor, expanded = expanded && !showsCustomRepeat, onDismissRequest = onDismiss) {
        if (showsNever) {
            EmberrMobileMenuOption(label = stringResource(Res.string.calendar_repeat_never), onClick = { onConfirm(null) })
        }
        EmberrMobileMenuOption(label = stringResource(Res.string.calendar_repeat_daily), onClick = { onConfirm(RecurrenceRule(frequency = RecurrenceFrequency.DAILY)) })
        EmberrMobileMenuOption(
            label = stringResource(Res.string.calendar_repeat_weekly),
            onClick = { onConfirm(RecurrenceRule(frequency = RecurrenceFrequency.WEEKLY, daysOfWeek = setOf(anchorDate.dayOfWeek))) }
        )
        EmberrMobileMenuOption(label = stringResource(Res.string.calendar_repeat_monthly), onClick = { onConfirm(RecurrenceRule(frequency = RecurrenceFrequency.MONTHLY)) })
        EmberrMobileMenuOption(label = stringResource(Res.string.calendar_repeat_yearly), onClick = { onConfirm(RecurrenceRule(frequency = RecurrenceFrequency.YEARLY)) })
        EmberrMobileMenuDivider()
        EmberrMobileMenuOption(label = stringResource(Res.string.calendar_repeat_custom), onClick = { showsCustomRepeat = true })
    }

    if (expanded && showsCustomRepeat) {
        CustomRepeatDialog(
            initialRule = initialRule,
            anchorDate = anchorDate,
            onDismiss = {
                showsCustomRepeat = false
                onDismiss()
            },
            onConfirm = { rule ->
                showsCustomRepeat = false
                onConfirm(rule)
            }
        )
    }
}

private val EmberrCorner = RoundedCornerShape(12.dp)

/** A small faded heading above a group of settings. */
@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
    )
}

/** A small round plus or minus button that changes a number by one. */
@Composable
private fun StepperButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    IconTooltip(text = contentDescription) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(EmberrCorner)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable(enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.3f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/** Builds the sentence that sums up the custom repeat the user is setting, like "Every 2 weeks on Mon until Jan 5". */
@Composable
private fun buildRepeatSummary(
    frequency: RecurrenceFrequency,
    interval: Int,
    daysOfWeek: Set<DayOfWeek>,
    monthlyKind: MonthlyRepeatKind,
    weekdayOrder: List<DayOfWeek>,
    anchorDate: LocalDate,
    untilDateString: String?
): String {
    val base = when (frequency) {
        RecurrenceFrequency.DAILY -> if (interval == 1) stringResource(Res.string.calendar_repeat_every_day) else pluralStringResource(Res.plurals.calendar_repeat_every_days, interval, interval)
        RecurrenceFrequency.WEEKLY -> if (interval == 1) stringResource(Res.string.calendar_repeat_every_week) else pluralStringResource(Res.plurals.calendar_repeat_every_weeks, interval, interval)
        RecurrenceFrequency.MONTHLY -> if (interval == 1) stringResource(Res.string.calendar_repeat_every_month) else pluralStringResource(Res.plurals.calendar_repeat_every_months, interval, interval)
        RecurrenceFrequency.YEARLY -> if (interval == 1) stringResource(Res.string.calendar_repeat_every_year) else pluralStringResource(Res.plurals.calendar_repeat_every_years, interval, interval)
    }
    val withDetail = when (frequency) {
        RecurrenceFrequency.WEEKLY -> {
            val dayNames = daysOfWeek
                .sortedBy { weekdayOrder.indexOf(it) }
                .joinToString(", ") { shortWeekdayName(it) }
            if (dayNames.isBlank()) base else stringResource(Res.string.calendar_repeat_on_days, base, dayNames)
        }
        RecurrenceFrequency.MONTHLY -> monthlyRepeatSentence(base, monthlyKind, anchorDate)
        else -> base
    }
    if (untilDateString == null) return withDetail
    return stringResource(Res.string.calendar_repeat_summary_until, withDetail, formatFullDate(LocalDate.parse(untilDateString)))
}

/** The phone sheet that holds the custom repeat form. */
@Composable
private fun CustomRepeatDialog(
    initialRule: RecurrenceRule?,
    anchorDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (RecurrenceRule?) -> Unit
) {
    EmberrBottomSheet(expanded = true, onDismiss = onDismiss, title = stringResource(Res.string.calendar_custom_repeat)) { closeAnd ->
        CustomRepeatForm(
            initialRule = initialRule,
            anchorDate = anchorDate,
            onCancel = { closeAnd(onDismiss) },
            onDone = { rule -> closeAnd { onConfirm(rule) } }
        )
    }
}

/** The custom repeat form: how often, every how many, which days and when it ends; onChange, when given, gets each change right away. */
@Composable
private fun CustomRepeatForm(
    initialRule: RecurrenceRule?,
    anchorDate: LocalDate,
    onCancel: () -> Unit = {},
    onDone: (RecurrenceRule) -> Unit = {},
    modifier: Modifier = Modifier,
    onChange: ((RecurrenceRule) -> Unit)? = null,
    showsCancelAndSave: Boolean = true
) {
    var frequency by remember { mutableStateOf(initialRule?.frequency ?: RecurrenceFrequency.WEEKLY) }
    var interval by remember { mutableIntStateOf(initialRule?.interval ?: 1) }
    var daysOfWeek by remember {
        mutableStateOf(initialRule?.daysOfWeek?.takeIf { it.isNotEmpty() } ?: setOf(anchorDate.dayOfWeek))
    }
    val monthlyKinds = monthlyRepeatKindsFor(anchorDate)
    var monthlyKind by remember {
        mutableStateOf(initialRule?.monthlyKind?.takeIf { it in monthlyKinds } ?: MonthlyRepeatKind.DAY_OF_MONTH)
    }
    var hasEndDate by remember { mutableStateOf(initialRule?.untilDateString != null) }
    var untilDateString by remember { mutableStateOf(initialRule?.untilDateString) }
    var showEndDatePicker by remember { mutableStateOf(false) }
    val weekdayOrder = daysOfWeekStartingFrom(LocalFirstDayOfWeek.current)
    val latestOnChange by rememberUpdatedState(onChange)

    /** The rule built from the form's fields, keeping only the fields its frequency uses. */
    fun currentRule() = RecurrenceRule(
        frequency = frequency,
        interval = interval,
        daysOfWeek = if (frequency == RecurrenceFrequency.WEEKLY) daysOfWeek else emptySet(),
        untilDateString = if (hasEndDate) untilDateString else null,
        monthlyKind = if (frequency == RecurrenceFrequency.MONTHLY) monthlyKind else MonthlyRepeatKind.DAY_OF_MONTH
    )
    val shownRule = currentRule()
    var lastAppliedRule by remember { mutableStateOf(shownRule) }

    // Applies the rule on desktop each time something in the form changes, keeping the form open.
    LaunchedEffect(shownRule) {
        val applyChange = latestOnChange ?: return@LaunchedEffect
        if (shownRule == lastAppliedRule) return@LaunchedEffect
        lastAppliedRule = shownRule
        applyChange(shownRule)
    }

    val summary = buildRepeatSummary(
        frequency = frequency,
        interval = interval,
        daysOfWeek = daysOfWeek,
        monthlyKind = monthlyKind,
        weekdayOrder = weekdayOrder,
        anchorDate = anchorDate,
        untilDateString = if (hasEndDate) untilDateString else null
    )

    val divider = @Composable {
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f).orHighContrastLine())
    }

    CompositionLocalProvider(
        LocalIndication provides NoRippleIndicationNodeFactory,
        LocalRippleConfiguration provides null
    ) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = summary,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )

            divider()

            // Interval
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(Res.string.calendar_repeat_every),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StepperButton(
                        icon = Icons.Default.Remove,
                        contentDescription = stringResource(Res.string.calendar_decrease),
                        enabled = interval > 1
                    ) { interval = (interval - 1).coerceAtLeast(1) }
                    Text(
                        text = interval.toString(),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(min = 36.dp)
                    )
                    StepperButton(
                        icon = Icons.Default.Add,
                        contentDescription = stringResource(Res.string.calendar_increase),
                        enabled = interval < 99
                    ) { interval = (interval + 1).coerceAtMost(99) }
                }
            }

            // Frequency
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RecurrenceFrequency.entries.forEach { option ->
                    RepeatChoiceChip(
                        label = when (option) {
                            RecurrenceFrequency.DAILY -> stringResource(Res.string.calendar_unit_days)
                            RecurrenceFrequency.WEEKLY -> stringResource(Res.string.calendar_unit_weeks)
                            RecurrenceFrequency.MONTHLY -> stringResource(Res.string.calendar_unit_months)
                            RecurrenceFrequency.YEARLY -> stringResource(Res.string.calendar_unit_years)
                        },
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        hasCategory = false,
                        isSelected = frequency == option,
                        onClick = { frequency = option }
                    )
                }
            }

            // Weekdays
            if (frequency == RecurrenceFrequency.WEEKLY) {
                divider()

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel(stringResource(Res.string.calendar_on_these_days))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        weekdayOrder.forEach { day ->
                            val isSelected = day in daysOfWeek
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .clip(EmberrCorner)
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    .clickable {
                                        daysOfWeek = if (isSelected) {
                                            (daysOfWeek - day).ifEmpty { setOf(day) }
                                        } else {
                                            daysOfWeek + day
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = weekdayLetter(day),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            if (frequency == RecurrenceFrequency.MONTHLY && monthlyKinds.size > 1) {
                divider()

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    monthlyKinds.forEach { kind ->
                        RepeatChoiceChip(
                            label = monthlyRepeatChoiceLabel(kind, anchorDate),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            hasCategory = false,
                            isSelected = monthlyKind == kind,
                            onClick = { monthlyKind = kind }
                        )
                    }
                }
            }

            divider()

            // End condition
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(Res.string.calendar_ends),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RepeatChoiceChip(
                        label = stringResource(Res.string.calendar_repeat_never),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        hasCategory = false,
                        isSelected = !hasEndDate,
                        onClick = { hasEndDate = false }
                    )
                    RepeatChoiceChip(
                        label = stringResource(Res.string.calendar_on_date),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        hasCategory = false,
                        isSelected = hasEndDate,
                        onClick = {
                            hasEndDate = true
                            if (untilDateString == null) showEndDatePicker = true
                        }
                    )
                }
            }

            if (hasEndDate) {
                Box {
                    ItemFieldRow(
                        icon = painterResource(Res.drawable.calendar),
                        label = untilDateString?.let { formatFullDate(LocalDate.parse(it)) }
                            ?: stringResource(Res.string.calendar_choose_end_date),
                        onClick = { showEndDatePicker = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (showEndDatePicker) {
                        val initialMillis = untilDateString?.let { LocalDate.parse(it) }
                            ?.atTimeInEpochMillis(0, 0)
                            ?: System.currentTimeMillis()
                        MinimalDatePickerDialog(
                            initialTimestamp = initialMillis,
                            onDismiss = { showEndDatePicker = false },
                            onConfirm = { millis ->
                                untilDateString = Instant.fromEpochMilliseconds(millis)
                                    .toLocalDateTime(TimeZone.currentSystemDefault()).date.toString()
                                showEndDatePicker = false
                            }
                        )
                    }
                }
            }

            if (showsCancelAndSave) {
                Row(horizontalArrangement = Arrangement.spacedBy(CustomRepeatButtonGap)) {
                    EmberrButtonSecondary(text = stringResource(Res.string.common_cancel), onClick = onCancel, modifier = Modifier.weight(1f))
                    EmberrButtonPrimary(
                        text = stringResource(Res.string.calendar_done),
                        onClick = { onDone(currentRule()) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
