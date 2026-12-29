// Finds the next reminder of each to-do and sets its alarm.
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
import com.emberr.domain.model.RecurrenceRule
import com.emberr.domain.model.longestReminderLeadInDays
import com.emberr.domain.model.reminderMinutesBeforeFromColumn
import com.emberr.domain.util.time.ClockFormatProvider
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
import kotlin.time.Instant

/** The next reminder of one to-do, with what its notification needs and the day it is about when the to-do repeats. */
data class TaskReminder(
    val blockId: String,
    val noteId: String,
    val text: String,
    val isAllDay: Boolean,
    val nextReminder: NextReminder,
    val repeatDay: String?
)

/** Sets the alarms of to-dos again after they change. */
class TaskReminderScheduler(
    private val calendarTaskDao: CalendarTaskDao,
    private val taskOccurrenceChangeDao: TaskOccurrenceChangeDao,
    private val noteDao: NoteDao,
    private val reminderScheduler: ReminderScheduler,
    private val clockFormatProvider: ClockFormatProvider
) {

    /** Sets or cancels the alarm of each of these to-dos. */
    suspend fun refreshReminders(blockIds: Collection<String>) {
        val nowMillis = Clock.System.now().toEpochMilliseconds()
        blockIds.distinct().forEach { blockId -> refreshReminder(blockId, nowMillis) }
    }

    /** Sets the alarm for one to-do's next reminder, or cancels it when it has none or its note is in the trash. */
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
                reminderScheduler.scheduleTaskReminderInNote(reminder, note, clockFormatProvider.usesTwentyFourHourClock())
            }
        } catch (cause: CancellationException) {
            throw cause
        } catch (cause: Exception) {
            cause.printStackTrace()
        }
    }
}

/** Sets a to-do's alarm, with the name of its note as the notification title. */
suspend fun ReminderScheduler.scheduleTaskReminderInNote(
    reminder: TaskReminder,
    note: NoteMetadataEntity,
    usesTwentyFourHourClock: Boolean
) {
    val taskText = reminder.text.ifBlank { getString(Res.string.notifications_unfinished_task) }
    val notification = ReminderNotification(
        reminderId = reminder.blockId,
        title = taskReminderTitle(note),
        text = taskReminderText(
            taskText = taskText,
            nextReminder = reminder.nextReminder,
            isAllDay = reminder.isAllDay,
            usesTwentyFourHourClock = usesTwentyFourHourClock
        ),
        item = RemindedItem(
            taskText = taskText,
            startTimestamp = reminder.nextReminder.startTimestamp,
            isAllDay = reminder.isAllDay,
            repeatDay = reminder.repeatDay
        )
    )
    schedule(notification, reminder.nextReminder.timestamp)
}

/** The notification title for a to-do in this note. */
private suspend fun taskReminderTitle(note: NoteMetadataEntity): String = when {
    note.isDaily -> getString(Res.string.notifications_daily_title, note.dateString.orEmpty())
    note.title.isNotBlank() -> note.title
    else -> getString(Res.string.notifications_task_reminder)
}

/** The first reminder of a to-do that rings after now, skipping finished and cancelled repeat days, or null when none is left. */
fun nextTaskReminder(
    task: CalendarTaskEntity,
    changesByOccurrence: Map<Pair<String, String>, TaskOccurrenceChangeEntity>,
    nowMillis: Long
): TaskReminder? {
    val recurrenceRule = task.toRecurrenceRule() ?: return nextReminderOfSingleTask(task, nowMillis)
    val firstRepeatDay = task.targetDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
    val changeOf = { day: LocalDate -> changesByOccurrence[task.blockId to day.toString()] }

    return repeatDaysToSearch(task, recurrenceRule, firstRepeatDay, changeOf, nowMillis)
        .filter { day -> isRepeatDayOpen(task, firstRepeatDay, day, changeOf(day)) }
        .mapNotNull { day -> nextReminderOfRepeatDay(task, day, changeOf(day), nowMillis) }
        .minByOrNull { taskReminder -> taskReminder.nextReminder.timestamp }
}

/** The next reminder of a to-do that doesn't repeat, or null when it is done or none is left. */
private fun nextReminderOfSingleTask(task: CalendarTaskEntity, nowMillis: Long): TaskReminder? {
    if (task.isChecked) return null
    val startTimestamp = task.reminderTimestamp ?: return null
    val minutesBefore = reminderMinutesBeforeFromColumn(task.reminderMinutesBefore)
    val nextReminder = nextReminder(startTimestamp, task.toAllDaySpan(), minutesBefore, nowMillis) ?: return null
    return TaskReminder(task.blockId, task.noteId, task.text, task.isAllDay, nextReminder, repeatDay = null)
}

/** The next reminder about one repeat day, with that day's own changes, or null when none is left. */
private fun nextReminderOfRepeatDay(
    task: CalendarTaskEntity,
    day: LocalDate,
    change: TaskOccurrenceChangeEntity?,
    nowMillis: Long
): TaskReminder? {
    val startTimestamp = startOfRepeatDay(task, day, change) ?: return null
    val minutesBefore = reminderMinutesBeforeFromColumn(change?.overrideReminderMinutesBefore ?: task.reminderMinutesBefore)
    val allDay = occurrenceAllDaySpan(task, change)
    val nextReminder = nextReminder(startTimestamp, allDay, minutesBefore, nowMillis) ?: return null
    return TaskReminder(
        blockId = task.blockId,
        noteId = task.noteId,
        text = change?.overrideText ?: task.text,
        isAllDay = allDay != null,
        nextReminder = nextReminder,
        repeatDay = day.toString()
    )
}

/** When one repeat day starts, with that day's own time if it has one, or null when the to-do has no time. */
internal fun startOfRepeatDay(task: CalendarTaskEntity, day: LocalDate, change: TaskOccurrenceChangeEntity?): Long? {
    val firstStartTimestamp = task.reminderTimestamp ?: return null
    return change?.overrideTimestamp ?: RecurrenceEngine.retargetTimestampToDate(firstStartTimestamp, day)
}

/** The repeat days that could ring next: those near today, plus the first open one after them for to-dos that repeat rarely or start far ahead. */
private fun repeatDaysToSearch(
    task: CalendarTaskEntity,
    rule: RecurrenceRule,
    firstRepeatDay: LocalDate,
    changeOf: (LocalDate) -> TaskOccurrenceChangeEntity?,
    nowMillis: Long
): List<LocalDate> {
    val today = Instant.fromEpochMilliseconds(nowMillis).toLocalDateTime(TimeZone.currentSystemDefault()).date
    val daysBeforeTodayStillCovered = if (task.isAllDay) task.allDayLengthInDays.coerceAtLeast(1) - 1 else 0
    val leadInDays = longestReminderLeadInDays(reminderMinutesBeforeFromColumn(task.reminderMinutesBefore))
    val lastDayNearToday = today.plus(RESCHEDULE_HORIZON_DAYS + leadInDays, DateTimeUnit.DAY)
    val daysNearToday = RecurrenceEngine.occurrenceDatesInRange(
        rule = rule,
        anchor = firstRepeatDay,
        rangeStart = today.minus(daysBeforeTodayStillCovered, DateTimeUnit.DAY),
        rangeEnd = lastDayNearToday
    )

    var laterDay = RecurrenceEngine.nextOccurrence(rule, firstRepeatDay, after = lastDayNearToday)
    while (laterDay != null && !isRepeatDayOpen(task, firstRepeatDay, laterDay, changeOf(laterDay))) {
        laterDay = RecurrenceEngine.nextOccurrence(rule, firstRepeatDay, after = laterDay)
    }
    return daysNearToday + listOfNotNull(laterDay)
}

/** True when a repeat day is neither cancelled nor done. */
internal fun isRepeatDayOpen(task: CalendarTaskEntity, firstRepeatDay: LocalDate, day: LocalDate, change: TaskOccurrenceChangeEntity?): Boolean =
    change?.isCancelled != true && !task.isOccurrenceDone(firstRepeatDay, day, change)

/** How long one repeat day of a to-do lasts when it is all day, or null when it has a time. */
private fun occurrenceAllDaySpan(task: CalendarTaskEntity, occurrenceChange: TaskOccurrenceChangeEntity?): AllDaySpan? {
    val isAllDay = occurrenceChange?.overrideIsAllDay ?: task.isAllDay
    if (!isAllDay) return null
    return AllDaySpan(
        lengthInDays = occurrenceChange?.overrideAllDayLengthInDays ?: task.allDayLengthInDays,
        isReminderOn = occurrenceChange?.overrideIsAllDayReminderOn ?: task.isAllDayReminderOn
    )
}
