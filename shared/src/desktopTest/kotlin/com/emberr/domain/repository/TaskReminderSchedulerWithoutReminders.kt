// Builds a to-do reminder scheduler for tests that never sets an alarm.
package com.emberr.domain.repository

import com.emberr.data.local.room.AppDatabase
import com.emberr.domain.reminders.RemindersThatAreIgnored
import com.emberr.domain.reminders.TaskReminderScheduler

/** A to-do reminder scheduler on this database that ignores every alarm. */
fun taskReminderSchedulerWithoutReminders(appDatabase: AppDatabase): TaskReminderScheduler =
    TaskReminderScheduler(
        clockFormatProvider = { true },
        calendarTaskDao = appDatabase.calendarTaskDao(),
        taskOccurrenceChangeDao = appDatabase.taskOccurrenceChangeDao(),
        noteDao = appDatabase.noteDao(),
        reminderScheduler = RemindersThatAreIgnored
    )
