// What a reminder shows when it rings, passed from the schedulers to the alarms and notifications.
package com.emberr.domain.reminders

/** The words of a reminder and what it is about; without an item, its notification has no buttons. */
data class ReminderNotification(
    val reminderId: String,
    val title: String,
    val text: String,
    val item: RemindedItem?
)
