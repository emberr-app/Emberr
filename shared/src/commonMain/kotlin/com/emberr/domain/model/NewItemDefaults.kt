// The reminders and duration a person chose for new events and to-dos.
package com.emberr.domain.model

/** What new items start with: the minutes before the start they remind at, for timed and for all-day items, and how long they last. */
data class NewItemDefaults(
    val timedReminderMinutesBefore: List<Int> = listOf(MINUTES_BEFORE_WHEN_IT_STARTS),
    val allDayReminderMinutesBefore: List<Int> = listOf(MINUTES_BEFORE_WHEN_IT_STARTS),
    val durationMinutes: Int = DEFAULT_TASK_DURATION_MINUTES
) {
    /** The reminders as an item saves them, for an all-day item when allDay is set and for a timed one otherwise. */
    fun minutesToSaveFor(allDay: AllDaySpan?): List<Int>? {
        val minutesBefore = if (allDay == null) timedReminderMinutesBefore else allDayReminderMinutesBefore
        return reminderMinutesToSave(minutesBefore)
    }

    /** The all-day span with its reminder switch matching the chosen reminders, because older app versions only read that switch. */
    fun withReminderSwitch(allDay: AllDaySpan?): AllDaySpan? = allDay?.copy(isReminderOn = allDayReminderMinutesBefore.isNotEmpty())
}
