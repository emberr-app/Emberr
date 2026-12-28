// The calendar_event_changes table: single days of repeating events that were changed or cancelled.
package com.emberr.data.local.room.entity

import androidx.room.Entity
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

/** What differs on one day of a repeating event; a null field means the same as the other days. */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@Entity(tableName = "calendar_event_changes", primaryKeys = ["eventId", "occurrenceDate"])
data class CalendarEventChangeEntity(
    val eventId: String,
    val occurrenceDate: String,
    val isCancelled: Boolean = false,
    val overrideTimestamp: Long? = null,
    val overrideDurationMinutes: Int? = null,
    val overrideTitle: String? = null,
    val overrideCategoryId: String? = null,
    val overrideUrl: String? = null,
    val overrideDescription: String? = null,
    val overrideLocation: String? = null,
    val overrideLocationLatitude: Double? = null,
    val overrideLocationLongitude: Double? = null,
    val overrideIsAllDay: Boolean? = null,
    val overrideAllDayLengthInDays: Int? = null,
    val overrideIsAllDayReminderOn: Boolean? = null,
    val overridePersonNoteIds: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val overrideReminderMinutesBefore: String? = null,
    val updatedAt: Long,
    val isDeleted: Boolean = false
)
