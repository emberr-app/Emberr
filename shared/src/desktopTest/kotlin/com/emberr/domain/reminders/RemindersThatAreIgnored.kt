// A reminder scheduler for tests that never sets an alarm.
package com.emberr.domain.reminders

/** Accepts every reminder and does nothing with it. */
object RemindersThatAreIgnored : ReminderScheduler {
    /** Sets no alarm. */
    override fun schedule(notification: ReminderNotification, timestamp: Long) = Unit

    /** Has no alarm to remove. */
    override fun cancel(reminderId: String) = Unit
}
