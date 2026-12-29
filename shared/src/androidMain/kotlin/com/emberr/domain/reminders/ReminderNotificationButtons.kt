// Builds the Done and Snooze buttons of Android reminder notifications.
package com.emberr.domain.reminders

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import com.emberr.R

internal const val markReminderDoneAction = "com.emberr.action.MARK_REMINDER_DONE"
internal const val snoozeReminderAction = "com.emberr.action.SNOOZE_REMINDER"
private const val reminderUriScheme = "emberr-reminder"
private const val noButtonIcon = 0

/** The number Android knows an item's reminder notification by. */
internal fun notificationIdOfReminder(reminderId: String): Int = reminderId.hashCode()

/** Adds Snooze, with Done in front of it for a to-do; a reminder without an item gets no buttons. */
internal fun NotificationCompat.Builder.addReminderButtons(
    context: Context,
    notification: ReminderNotification
): NotificationCompat.Builder {
    val item = notification.item ?: return this
    if (item.isTask) {
        addAction(noButtonIcon, context.getString(R.string.notification_done), buttonIntent(context, notification, markReminderDoneAction))
    }
    return addAction(noButtonIcon, context.getString(R.string.notification_snooze), buttonIntent(context, notification, snoozeReminderAction))
}

/** The broadcast a button sends, kept apart for each reminder by its address. */
private fun buttonIntent(context: Context, notification: ReminderNotification, action: String): PendingIntent {
    val intent = Intent(context, ReminderButtonReceiver::class.java)
        .setAction(action)
        .setData(Uri.fromParts(reminderUriScheme, notification.reminderId, null))
        .putReminderNotification(notification)
    return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
}
