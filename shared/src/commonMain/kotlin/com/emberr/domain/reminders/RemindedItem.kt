// What a reminder is about, kept with its alarm so the Done and Snooze buttons know what to change.
package com.emberr.domain.reminders

private const val SNOOZED_REMINDER_ID_PREFIX = "snoozed_"

/** The to-do or event day a reminder is about; events have no task text, and only repeating to-dos have a repeat day. */
data class RemindedItem(
    val taskText: String?,
    val startTimestamp: Long,
    val isAllDay: Boolean,
    val repeatDay: String?
) {
    /** True for a to-do, which can be ticked off from its notification. */
    val isTask: Boolean get() = taskText != null
}

/** The alarm id of a snoozed reminder, kept apart so it doesn't replace the item's next reminder. */
fun snoozedReminderId(reminderId: String): String = SNOOZED_REMINDER_ID_PREFIX + reminderId

/** True when this alarm id belongs to a snoozed reminder. */
fun isSnoozedReminderId(alarmId: String): Boolean = alarmId.startsWith(SNOOZED_REMINDER_ID_PREFIX)

/** The item's own reminder id behind an alarm id, snoozed or not. */
fun reminderIdOfAlarm(alarmId: String): String = alarmId.removePrefix(SNOOZED_REMINDER_ID_PREFIX)
