package com.emberr.domain.repository

import com.emberr.data.local.room.AppDatabase
import com.emberr.domain.reminders.ReminderScheduler
import com.emberr.domain.reminders.TaskReminderScheduler

fun taskReminderSchedulerWithoutReminders(appDatabase: AppDatabase): TaskReminderScheduler =
    TaskReminderScheduler(
        calendarTaskDao = appDatabase.calendarTaskDao(),
        taskOccurrenceChangeDao = appDatabase.taskOccurrenceChangeDao(),
        noteDao = appDatabase.noteDao(),
        reminderScheduler = object : ReminderScheduler {
            override fun schedule(reminderId: String, title: String, text: String, timestamp: Long) = Unit
            override fun cancel(reminderId: String) = Unit
        }
    )
