package com.emberr.data.local.room.entity

import androidx.room.Entity
import kotlinx.serialization.Serializable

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
    val updatedAt: Long,
    val isDeleted: Boolean = false
)
