// The calendar_events table and helpers that read its repeat rule.
package com.emberr.data.local.room.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.emberr.domain.model.MonthlyRepeatKind
import com.emberr.domain.model.RecurrenceFrequency
import com.emberr.domain.model.RecurrenceRule
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

const val DEFAULT_EVENT_DURATION_MINUTES = 30

/** One calendar event; a repeating event is one row with its repeat rule. */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@Entity(tableName = "calendar_events")
data class CalendarEventEntity(
    @PrimaryKey val eventId: String,
    val title: String,
    val startDate: String,
    val startTimestamp: Long,
    val durationMinutes: Int = DEFAULT_EVENT_DURATION_MINUTES,
    val isAllDay: Boolean = false,
    val allDayLengthInDays: Int = 1,
    val isAllDayReminderOn: Boolean = true,
    val recurrenceFrequency: RecurrenceFrequency? = null,
    val recurrenceInterval: Int = 1,
    val recurrenceDaysOfWeek: String? = null,
    val recurrenceUntil: String? = null,
    val recurrenceMonthlyKind: MonthlyRepeatKind? = null,
    val categoryId: String? = null,
    val location: String? = null,
    val locationLatitude: Double? = null,
    val locationLongitude: Double? = null,
    val url: String? = null,
    val description: String? = null,
    val personNoteIds: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val reminderMinutesBefore: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val isDeleted: Boolean = false
)

fun CalendarEventEntity.toRecurrenceRule(): RecurrenceRule? =
    recurrenceRuleFromColumns(recurrenceFrequency, recurrenceInterval, recurrenceDaysOfWeek, recurrenceUntil, recurrenceMonthlyKind)

fun CalendarEventEntity.withRecurrenceRule(rule: RecurrenceRule?): CalendarEventEntity {
    val (frequency, interval, daysOfWeek) = rule?.toEntityColumns() ?: Triple(null, 1, null)
    return copy(
        recurrenceFrequency = frequency,
        recurrenceInterval = interval,
        recurrenceDaysOfWeek = daysOfWeek,
        recurrenceUntil = rule?.untilDateString,
        recurrenceMonthlyKind = rule?.monthlyKind
    )
}
