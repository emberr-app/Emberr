package com.emberr.domain.reminders

interface ReminderScheduler {
    fun schedule(reminderId: String, title: String, text: String, timestamp: Long)
    fun cancel(reminderId: String)
}