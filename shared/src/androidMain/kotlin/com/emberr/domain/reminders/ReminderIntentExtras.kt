// Carries a reminder's details through Android alarms and notification buttons.
package com.emberr.domain.reminders

import android.content.Context
import android.content.Intent
import com.emberr.R

private const val reminderIdExtra = "block_id"
private const val reminderTitleExtra = "note_title"
private const val reminderTextExtra = "block_text"
private const val itemTaskTextExtra = "item_task_text"
private const val itemStartTimestampExtra = "item_start_timestamp"
private const val itemIsAllDayExtra = "item_is_all_day"
private const val itemRepeatDayExtra = "item_repeat_day"

/** Adds a reminder's id, words and item. */
internal fun Intent.putReminderNotification(notification: ReminderNotification): Intent =
    putExtra(reminderIdExtra, notification.reminderId)
        .putExtra(reminderTitleExtra, notification.title)
        .putExtra(reminderTextExtra, notification.text)
        .putRemindedItem(notification.item)

/** Reads the reminder back, or null when the intent doesn't carry one. */
internal fun Intent.getReminderNotification(context: Context): ReminderNotification? {
    val reminderId = getStringExtra(reminderIdExtra) ?: return null
    return ReminderNotification(
        reminderId = reminderId,
        title = getStringExtra(reminderTitleExtra) ?: context.getString(R.string.notification_reminder),
        text = getStringExtra(reminderTextExtra) ?: context.getString(R.string.notification_you_have_a_task_to_check),
        item = getRemindedItem()
    )
}

/** Adds the to-do or event day the reminder is about; without one, nothing is added. */
private fun Intent.putRemindedItem(item: RemindedItem?): Intent {
    if (item == null) return this
    return putExtra(itemTaskTextExtra, item.taskText)
        .putExtra(itemStartTimestampExtra, item.startTimestamp)
        .putExtra(itemIsAllDayExtra, item.isAllDay)
        .putExtra(itemRepeatDayExtra, item.repeatDay)
}

/** Reads the to-do or event day back, or null when the reminder came without one. */
private fun Intent.getRemindedItem(): RemindedItem? {
    if (!hasExtra(itemStartTimestampExtra)) return null
    return RemindedItem(
        taskText = getStringExtra(itemTaskTextExtra),
        startTimestamp = getLongExtra(itemStartTimestampExtra, 0L),
        isAllDay = getBooleanExtra(itemIsAllDayExtra, false),
        repeatDay = getStringExtra(itemRepeatDayExtra)
    )
}
