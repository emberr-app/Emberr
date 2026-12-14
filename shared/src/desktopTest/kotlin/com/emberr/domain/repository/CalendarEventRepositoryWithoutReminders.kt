package com.emberr.domain.repository

import com.emberr.data.local.room.AppDatabase
import com.emberr.domain.reminders.EventReminderScheduler
import com.emberr.domain.reminders.ReminderScheduler

fun calendarEventRepositoryWithoutReminders(appDatabase: AppDatabase): CalendarEventRepositoryImpl =
    CalendarEventRepositoryImpl(
        calendarEventDao = appDatabase.calendarEventDao(),
        calendarEventChangeDao = appDatabase.calendarEventChangeDao(),
        categoryDao = appDatabase.categoryDao(),
        eventReminderScheduler = EventReminderScheduler(
            calendarEventDao = appDatabase.calendarEventDao(),
            calendarEventChangeDao = appDatabase.calendarEventChangeDao(),
            reminderScheduler = object : ReminderScheduler {
                override fun schedule(reminderId: String, title: String, text: String, timestamp: Long) = Unit
                override fun cancel(reminderId: String) = Unit
            }
        )
    )
