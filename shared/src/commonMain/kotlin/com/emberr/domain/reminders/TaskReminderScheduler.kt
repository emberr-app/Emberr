package com.emberr.domain.reminders

import com.emberr.data.local.room.dao.CalendarTaskDao
import com.emberr.data.local.room.dao.NoteDao
import com.emberr.data.local.room.dao.TaskOccurrenceChangeDao
import com.emberr.data.local.room.entity.CalendarTaskEntity
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.data.local.room.entity.TaskOccurrenceChangeEntity
import com.emberr.data.local.room.entity.isOccurrenceDone
import com.emberr.data.local.room.entity.toAllDaySpan
import com.emberr.data.local.room.entity.toRecurrenceRule
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.RecurrenceEngine
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.notifications_daily_title
import emberr.shared.generated.resources.notifications_task_reminder
import emberr.shared.generated.resources.notifications_unfinished_task
import kotlinx.coroutines.CancellationException
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.getString
import kotlin.time.Clock

data class TaskReminder(
    val blockId: String,
    val noteId: String,
    val text: String,
    val timestamp: Long
)

class TaskReminderScheduler(
    private val calendarTaskDao: CalendarTaskDao,
    private val taskOccurrenceChangeDao: TaskOccurrenceChangeDao,
    private val noteDao: NoteDao,
    private val reminderScheduler: ReminderScheduler
) {

    suspend fun refreshReminders(blockIds: Collection<String>) {
        val nowMillis = Clock.System.now().toEpochMilliseconds()
        blockIds.distinct().forEach { blockId -> refreshReminder(blockId, nowMillis) }
    }

    private suspend fun refreshReminder(blockId: String, nowMillis: Long) {
        try {
            val task = calendarTaskDao.getTaskById(blockId)
            val reminder = task?.let { savedTask ->
                val changesByOccurrence = taskOccurrenceChangeDao.getChangesForBlock(blockId)
                    .associateBy { change -> change.blockId to change.occurrenceDate }
                nextTaskReminder(savedTask, changesByOccurrence, nowMillis)
            }
            val note = reminder?.let { noteDao.getNotesByIds(listOf(reminder.noteId)).firstOrNull() }
            if (reminder == null || note == null || note.trashedAt != null) {
                reminderScheduler.cancel(blockId)
            } else {
                reminderScheduler.scheduleTaskReminderInNote(reminder, note)
            }
        } catch (cause: CancellationException) {
            throw cause
        } catch (cause: Exception) {
            cause.printStackTrace()
        }
    }
}

suspend fun ReminderScheduler.scheduleTaskReminderInNote(reminder: TaskReminder, note: NoteMetadataEntity) {
    schedule(
        reminderId = reminder.blockId,
        title = taskReminderTitle(note),
        text = reminder.text.ifBlank { getString(Res.string.notifications_unfinished_task) },
        timestamp = reminder.timestamp
    )
}

private suspend fun taskReminderTitle(note: NoteMetadataEntity): String = when {
    note.isDaily -> getString(Res.string.notifications_daily_title, note.dateString.orEmpty())
    note.title.isNotBlank() -> note.title
    else -> getString(Res.string.notifications_task_reminder)
}

fun nextTaskReminder(
    task: CalendarTaskEntity,
    changesByOccurrence: Map<Pair<String, String>, TaskOccurrenceChangeEntity>,
    nowMillis: Long
): TaskReminder? {
    val recurrenceRule = task.toRecurrenceRule()

    if (recurrenceRule == null) {
        if (task.isChecked) return null
        val timestamp = task.reminderTimestamp ?: return null
        val reminderTimestamp = nextReminderTimestamp(timestamp, task.toAllDaySpan(), nowMillis) ?: return null
        return TaskReminder(task.blockId, task.noteId, task.text, reminderTimestamp)
    }

    val baseTimestamp = task.reminderTimestamp ?: return null
    val anchor = task.targetDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null

    val timeZone = TimeZone.currentSystemDefault()
    val today = Clock.System.now().toLocalDateTime(timeZone).date
    val horizonEnd = today.plus(RESCHEDULE_HORIZON_DAYS, DateTimeUnit.DAY)

    val daysBeforeTodayStillCovered = if (task.isAllDay) task.allDayLengthInDays.coerceAtLeast(1) - 1 else 0
    val occurrenceDates = RecurrenceEngine.occurrenceDatesInRange(
        rule = recurrenceRule,
        anchor = anchor,
        rangeStart = today.minus(daysBeforeTodayStillCovered, DateTimeUnit.DAY),
        rangeEnd = horizonEnd
    )

    for (occurrenceDate in occurrenceDates) {
        val occurrenceChange = changesByOccurrence[task.blockId to occurrenceDate.toString()]
        if (occurrenceChange?.isCancelled == true) continue
        if (task.isOccurrenceDone(anchor, occurrenceDate, occurrenceChange)) continue

        val occurrenceTimestamp = occurrenceChange?.overrideTimestamp
            ?: RecurrenceEngine.retargetTimestampToDate(baseTimestamp, occurrenceDate)
        val reminderTimestamp = nextReminderTimestamp(occurrenceTimestamp, occurrenceAllDaySpan(task, occurrenceChange), nowMillis)
            ?: continue

        return TaskReminder(
            blockId = task.blockId,
            noteId = task.noteId,
            text = occurrenceChange?.overrideText ?: task.text,
            timestamp = reminderTimestamp
        )
    }
    return null
}

private fun nextReminderTimestamp(timestamp: Long, allDay: AllDaySpan?, nowMillis: Long): Long? =
    if (allDay == null) {
        timestamp.takeIf { it > nowMillis }
    } else {
        nextAllDayReminderTimestamp(timestamp, allDay, recurrenceRule = null, nowMillis = nowMillis)
    }

private fun occurrenceAllDaySpan(task: CalendarTaskEntity, occurrenceChange: TaskOccurrenceChangeEntity?): AllDaySpan? {
    val isAllDay = occurrenceChange?.overrideIsAllDay ?: task.isAllDay
    if (!isAllDay) return null
    return AllDaySpan(
        lengthInDays = occurrenceChange?.overrideAllDayLengthInDays ?: task.allDayLengthInDays,
        isReminderOn = occurrenceChange?.overrideIsAllDayReminderOn ?: task.isAllDayReminderOn
    )
}
