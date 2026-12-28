// How many days an all-day event or to-do covers, and whether it reminds.
package com.emberr.domain.model

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlinx.serialization.Serializable

const val DEFAULT_ALL_DAY_REMINDER_HOUR = 9

/** Marks an item as all day; older app versions only read isReminderOn, so it has to match the item's reminder list. */
@Serializable
data class AllDaySpan(
    val lengthInDays: Int = 1,
    val isReminderOn: Boolean = true
)

/** The last day the item covers when it starts on this day. */
fun AllDaySpan.lastDate(startDate: LocalDate): LocalDate =
    startDate.plus(lengthInDays.coerceAtLeast(1) - 1, DateTimeUnit.DAY)

/** Whether an item changes between timed and all day, where null means timed. */
fun isAllDaySwitched(from: AllDaySpan?, to: AllDaySpan?): Boolean {
    val wasAllDay = from != null
    val isAllDay = to != null
    return wasAllDay != isAllDay
}
