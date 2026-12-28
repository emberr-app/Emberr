// The custom part of the reminder menu: pick a number, then tap a unit to add the reminder.
package com.emberr.presentation.calendar.reminders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.time.MINUTES_PER_DAY
import com.emberr.domain.util.time.MINUTES_PER_HOUR
import com.emberr.domain.util.time.MINUTES_PER_WEEK
import com.emberr.presentation.calendar.NumberStepper
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuDivider
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuDivider

private const val FIRST_AMOUNT = 2
private val AllowedAmounts = 1..99
private val AmountRowPadding = 8.dp

private val TimedUnitsInMinutes = listOf(1, MINUTES_PER_HOUR, MINUTES_PER_DAY)
private val AllDayUnitsInMinutes = listOf(MINUTES_PER_DAY, MINUTES_PER_WEEK)

/** The number with its minus and plus buttons, and one row per unit that adds that reminder. */
@Composable
internal fun CustomReminderForm(allDay: AllDaySpan?, onAdd: (minutesBefore: Int) -> Unit) {
    var amount by remember { mutableIntStateOf(FIRST_AMOUNT) }
    val unitsInMinutes = if (allDay == null) TimedUnitsInMinutes else AllDayUnitsInMinutes

    Row(
        modifier = Modifier.fillMaxWidth().padding(AmountRowPadding),
        horizontalArrangement = Arrangement.Center
    ) {
        NumberStepper(
            number = amount,
            allowedNumbers = AllowedAmounts,
            onNumberChange = { changedAmount -> amount = changedAmount }
        )
    }
    if (isDesktopPlatform) EmberrDesktopMenuDivider() else EmberrMobileMenuDivider()
    unitsInMinutes.forEach { minutesPerUnit ->
        ReminderMenuOption(
            label = reminderUnitLabel(amount, minutesPerUnit),
            onClick = { onAdd(amount * minutesPerUnit) }
        )
    }
}
