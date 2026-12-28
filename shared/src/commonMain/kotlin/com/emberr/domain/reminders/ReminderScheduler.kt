// What the app needs from the system to ring a reminder at a set time.
package com.emberr.domain.reminders

/** Sets and cancels the system alarm of each item; an item has one alarm at a time, for its next reminder. */
interface ReminderScheduler {
    /** Sets the item's alarm, replacing the one it had. */
    fun schedule(reminderId: String, title: String, text: String, timestamp: Long)

    /** Removes the item's alarm. */
    fun cancel(reminderId: String)
}
