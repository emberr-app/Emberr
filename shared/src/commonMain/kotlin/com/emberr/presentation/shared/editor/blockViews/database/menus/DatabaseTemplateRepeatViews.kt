// The repeat options of a database template: how often it adds a row on its own, on which days and at what time.
package com.emberr.presentation.shared.editor.blockViews.database.menus

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.emberr.domain.database.localNow
import com.emberr.domain.database.repeatStartingNow
import com.emberr.domain.database.withTime
import com.emberr.domain.model.DEFAULT_PROPERTY_TIME
import com.emberr.domain.model.DatabaseRepeatFrequency
import com.emberr.domain.model.DatabaseTemplateRepeat
import com.emberr.domain.model.isoDayNumberToDayOfWeek
import com.emberr.presentation.shared.components.reminders.MinimalTimePickerDialog
import com.emberr.presentation.shared.editor.blockViews.property.formatPropertyTime
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.database_repeat_at_a_set_time
import emberr.shared.generated.resources.database_repeat_at_chosen_time
import emberr.shared.generated.resources.database_repeat_at_start_of_day
import emberr.shared.generated.resources.database_repeat_at_time
import emberr.shared.generated.resources.database_repeat_dont_repeat
import emberr.shared.generated.resources.database_repeat_explanation
import emberr.shared.generated.resources.database_repeat_on_day_of_month
import emberr.shared.generated.resources.database_repeat_on_days
import emberr.shared.generated.resources.database_repeat_on_these_days
import emberr.shared.generated.resources.editor_time
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.toInstant
import org.jetbrains.compose.resources.stringResource
import com.emberr.domain.util.time.shortWeekdayName
import com.emberr.domain.util.time.weekdayLetter
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuMessage
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuOption
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuSectionDivider
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuSectionLabel
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuTextInset
import com.emberr.presentation.shared.editor.blockViews.database.displayName

private val RepeatDayButtonSize = 34.dp
private val RepeatDayRowVerticalPadding = 6.dp
private val RepeatDayButtonGap = 6.dp
private const val UnselectedDayTintAlpha = 0.06f

/** Returns the repeat as one line, such as "Every week on Mon, Thu at 9:00". */
@Composable
internal fun DatabaseTemplateRepeat.summary(usesTwentyFourHourClock: Boolean): String {
    val frequencyName = frequency.displayName()
    val daysText = when (frequency) {
        DatabaseRepeatFrequency.WEEKLY -> {
            val repeatDays = isoDaysOfWeek.sorted().mapNotNull { isoDayNumberToDayOfWeek(it) }
            val dayNames = repeatDays.map { shortWeekdayName(it) }
            if (dayNames.isEmpty()) frequencyName else stringResource(Res.string.database_repeat_on_days, frequencyName, dayNames.joinToString(", "))
        }
        DatabaseRepeatFrequency.MONTHLY -> stringResource(Res.string.database_repeat_on_day_of_month, frequencyName, startsOn.day)
        else -> frequencyName
    }
    val repeatTime = time ?: return daysText
    return stringResource(Res.string.database_repeat_at_time, daysText, formatPropertyTime(repeatTime, usesTwentyFourHourClock))
}

/** Lists Don't repeat and the repeat frequencies, with weekday buttons for weekly and an optional set time. */
@Composable
internal fun DatabaseTemplateRepeatChoices(
    repeat: DatabaseTemplateRepeat?,
    onRepeatChange: (DatabaseTemplateRepeat?) -> Unit
) {
    var showsTimePicker by remember { mutableStateOf(false) }

    DatabaseMenuMessage(
        text = stringResource(Res.string.database_repeat_explanation),
        color = MaterialTheme.colorScheme.outline
    )
    DatabaseMenuOption(label = stringResource(Res.string.database_repeat_dont_repeat), isSelected = repeat == null, onClick = { onRepeatChange(null) })
    DatabaseRepeatFrequency.entries.forEach { frequency ->
        DatabaseMenuOption(
            label = frequency.displayName(),
            isSelected = repeat?.frequency == frequency,
            onClick = {
                if (repeat?.frequency != frequency) {
                    val now = localNow()
                    val days = if (frequency == DatabaseRepeatFrequency.WEEKLY) listOf(now.date.dayOfWeek.isoDayNumber) else emptyList()
                    onRepeatChange(repeatStartingNow(frequency, days, repeat?.time, now))
                }
            }
        )
    }
    if (repeat?.frequency == DatabaseRepeatFrequency.WEEKLY) {
        DatabaseMenuSectionLabel(text = stringResource(Res.string.database_repeat_on_these_days))
        DatabaseRepeatDayButtons(
            selectedIsoDays = repeat.isoDaysOfWeek,
            onSelectedIsoDaysChange = { days -> onRepeatChange(repeat.copy(isoDaysOfWeek = days)) }
        )
    }
    if (repeat != null) {
        DatabaseMenuSectionDivider()
        DatabaseMenuSectionLabel(text = stringResource(Res.string.editor_time))
        DatabaseMenuOption(
            label = stringResource(Res.string.database_repeat_at_start_of_day),
            isSelected = repeat.time == null,
            onClick = { onRepeatChange(repeat.withTime(null, localNow())) }
        )
        val chosenTime = repeat.time
        val setTimeLabel = if (chosenTime == null) {
            stringResource(Res.string.database_repeat_at_a_set_time)
        } else {
            stringResource(Res.string.database_repeat_at_chosen_time, formatPropertyTime(chosenTime, LocalUsesTwentyFourHourClock.current))
        }
        DatabaseMenuOption(
            label = setTimeLabel,
            isSelected = repeat.time != null,
            onClick = { showsTimePicker = true }
        )
    }

    if (showsTimePicker && repeat != null) {
        val shownTime = repeat.time ?: DEFAULT_PROPERTY_TIME
        val timeZone = TimeZone.currentSystemDefault()
        MinimalTimePickerDialog(
            initialTimestamp = LocalDateTime(repeat.startsOn, shownTime).toInstant(timeZone).toEpochMilliseconds(),
            onDismiss = { showsTimePicker = false },
            onConfirm = { hour, minute ->
                showsTimePicker = false
                onRepeatChange(repeat.withTime(LocalTime(hour, minute), localNow()))
            }
        )
    }
}

/** Shows one round letter button per weekday, filled for the days the template repeats on. */
@Composable
private fun DatabaseRepeatDayButtons(selectedIsoDays: List<Int>, onSelectedIsoDaysChange: (List<Int>) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = DatabaseMenuTextInset, vertical = RepeatDayRowVerticalPadding),
        horizontalArrangement = Arrangement.spacedBy(RepeatDayButtonGap)
    ) {
        (1..7).forEach { isoDay ->
            val isSelected = isoDay in selectedIsoDays
            val dayOfWeek = isoDayNumberToDayOfWeek(isoDay)
            val dayLetter = if (dayOfWeek == null) "" else weekdayLetter(dayOfWeek)
            Box(
                modifier = Modifier
                    .size(RepeatDayButtonSize)
                    .clip(CircleShape)
                    .background(if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = UnselectedDayTintAlpha))
                    .clickable {
                        val updatedDays = if (isSelected) selectedIsoDays - isoDay else selectedIsoDays + isoDay
                        if (updatedDays.isNotEmpty()) onSelectedIsoDaysChange(updatedDays.sorted())
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = dayLetter,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
