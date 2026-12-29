// Builds a calendar event repository for tests that never sets an alarm.
package com.emberr.domain.repository

import com.emberr.data.local.room.AppDatabase
import com.emberr.domain.reminders.EventReminderScheduler
import com.emberr.domain.reminders.RemindersThatAreIgnored

/** A calendar event repository on this database that ignores every alarm. */
fun calendarEventRepositoryWithoutReminders(appDatabase: AppDatabase): CalendarEventRepositoryImpl =
    CalendarEventRepositoryImpl(
        calendarEventDao = appDatabase.calendarEventDao(),
        calendarEventChangeDao = appDatabase.calendarEventChangeDao(),
        categoryDao = appDatabase.categoryDao(),
        eventReminderScheduler = EventReminderScheduler(
            clockFormatProvider = { true },
            calendarEventDao = appDatabase.calendarEventDao(),
            calendarEventChangeDao = appDatabase.calendarEventChangeDao(),
            reminderScheduler = RemindersThatAreIgnored
        )
    )
