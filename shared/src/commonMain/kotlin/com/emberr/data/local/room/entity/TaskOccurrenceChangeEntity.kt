// The task_occurrence_changes table: single days of repeating to-dos that were changed, ticked or cancelled.
package com.emberr.data.local.room.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

/** What differs on one day of a repeating to-do; a null field means the same as the other days. */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@Entity(tableName = "task_occurrence_changes", primaryKeys = ["blockId", "occurrenceDate"])
data class TaskOccurrenceChangeEntity(
    val blockId: String,
    val occurrenceDate: String,
    val isCancelled: Boolean = false,
    val isChecked: Boolean = false,
    val completedAt: Long? = null,
    val overrideTimestamp: Long? = null,
    val overrideDurationMinutes: Int? = null,
    val overrideText: String? = null,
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
    @ColumnInfo(defaultValue = "0") val isDeleted: Boolean = false
)
