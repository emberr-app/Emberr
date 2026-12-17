// Reads today's to-dos from the database and turns them into the rows the Today's tasks widget draws.
package com.emberr.presentation.widget.todaytasks

import com.emberr.data.local.room.entity.CalendarTaskEntity
import com.emberr.domain.plugins.PluginSettingsRepository
import com.emberr.domain.repository.CalendarTaskRepository
import com.emberr.presentation.widget.WidgetClockFormat
import com.emberr.presentation.widget.WidgetLog
import com.emberr.presentation.widget.plugins.inProgressTodosAreOnForWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlin.time.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.widgets_untitled_task
import emberr.shared.generated.resources.widgets_minutes_ago
import emberr.shared.generated.resources.widgets_hours_ago
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import com.emberr.domain.util.time.weekdayName
import com.emberr.domain.util.time.formatDate
import com.emberr.domain.util.time.DateTextStyle

private const val maximumTasksShown = 12
private const val maximumCharactersPerTitle = 120
private const val millisPerMinute = 60_000L
private const val minutesPerHour = 60

/** Builds the Today's tasks widget's date heading, done count and rows. */
class TodayTasksWidgetContentReader(
    private val calendarTaskRepository: CalendarTaskRepository,
    private val pluginSettingsRepository: PluginSettingsRepository,
    private val clockFormat: WidgetClockFormat
) {

    /** Reads today's to-dos once, or returns null when the database can't be read. */
    suspend fun readContentOnce(): TodayTasksWidgetContent? = withContext(Dispatchers.IO) {
        val today = Clock.System.todayIn(TimeZone.currentSystemDefault())

        val tasks = try {
            calendarTaskRepository.getCalendarTasksForDate(today.toString()).first()
        } catch (cause: Exception) {
            WidgetLog.e("Could not read today's tasks", cause)
            return@withContext null
        }

        TodayTasksWidgetContent(
            dateLabel = formatMonthAndDay(today),
            rows = buildRows(tasks, System.currentTimeMillis(), pluginSettingsRepository.inProgressTodosAreOnForWidget()),
            weekdayLabel = weekdayName(today.dayOfWeek),
            doneCount = tasks.count { task -> task.isChecked },
            totalCount = tasks.size
        )
    }

    /** Turns to-dos into rows: open ones first, then by time and title, with an overdue label for missed times. */
    private suspend fun buildRows(tasks: List<CalendarTaskEntity>, now: Long, showsInProgress: Boolean): List<TodayTaskRow> {
        val untitledTaskTitle = getString(Res.string.widgets_untitled_task)
        return tasks
            .sortedWith(
                compareBy(
                    { task -> if (task.isChecked) 1 else 0 },
                    { task -> task.reminderTimestamp ?: Long.MAX_VALUE },
                    { task -> task.text.lowercase() }
                )
            )
            .take(maximumTasksShown)
            .map { task ->
                val scheduledAt = task.reminderTimestamp
                val isOverdue = !task.isChecked && scheduledAt != null && scheduledAt < now

                TodayTaskRow(
                    blockId = task.blockId,
                    occurrenceDate = task.targetDate,
                    title = task.text.trim().take(maximumCharactersPerTitle).ifBlank { untitledTaskTitle },
                    isChecked = task.isChecked,
                    scheduleLabel = when {
                        scheduledAt == null -> null
                        isOverdue -> formatOverdueLabel(now - scheduledAt)
                        else -> clockFormat.clockTimeOf(scheduledAt)
                    },
                    isOverdue = isOverdue,
                    priority = task.priority,
                    isInProgress = showsInProgress && task.isInProgress
                )
            }
    }
}

/** The date as month and day, such as "December 15", in the phone's language. */
private fun formatMonthAndDay(date: LocalDate): String = formatDate(date, DateTextStyle.FULL_MONTH_DAY)

/** How long ago a missed to-do was due, in minutes under an hour and in hours after that. */
private suspend fun formatOverdueLabel(elapsedMillis: Long): String {
    val elapsedMinutes = (elapsedMillis / millisPerMinute).coerceAtLeast(1L)

    if (elapsedMinutes < minutesPerHour) {
        return getPluralString(Res.plurals.widgets_minutes_ago, elapsedMinutes.toInt(), elapsedMinutes)
    }

    val hours = elapsedMinutes / minutesPerHour
    return getPluralString(Res.plurals.widgets_hours_ago, hours.toInt(), hours)
}
