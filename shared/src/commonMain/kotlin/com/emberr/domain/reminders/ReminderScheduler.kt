// What the app needs from the system to ring a reminder at a set time.
package com.emberr.domain.reminders

/** Sets and cancels system alarms: one for each item's next reminder, plus one while it is snoozed. */
interface ReminderScheduler {
    /** Sets the alarm with this reminder's id, replacing the one it had. */
    fun schedule(notification: ReminderNotification, timestamp: Long)

    /** Removes the alarm with this id. */
    fun cancel(reminderId: String)
}
