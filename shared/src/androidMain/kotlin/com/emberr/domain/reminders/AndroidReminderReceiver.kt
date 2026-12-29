// Shows the notification when a reminder alarm rings and sets the alarms that come after it.
package com.emberr.domain.reminders

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.net.toUri
import com.emberr.MainActivity
import com.emberr.R
import com.emberr.domain.people.BirthdayReminderScheduler
import com.emberr.domain.people.personNoteIdOfBirthdayReminder
import com.emberr.presentation.widget.calendarItemUriScheme
import com.emberr.presentation.widget.calendarItemShownDateExtra
import com.emberr.presentation.widget.widgetBirthdayPersonNoteIdExtra
import com.emberr.presentation.widget.widgetDailyDateExtra
import com.emberr.presentation.widget.widgetDailyScreenExtra
import com.emberr.presentation.widget.widgetNoteIdExtra
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/** Shows a reminder's notification when its alarm rings, even while the app is closed. */
class AndroidReminderReceiver : BroadcastReceiver(), KoinComponent {

    private val reminderRescheduler: ReminderRescheduler by inject()
    private val birthdayReminderScheduler: BirthdayReminderScheduler by inject()
    private val reminderTargetResolver: ReminderTargetResolver by inject()
    private val snoozedReminderChecker: SnoozedReminderChecker by inject()

    /** Shows the notification when its item still needs it, then sets the alarms that come next. */
    override fun onReceive(context: Context, intent: Intent) {
        val alarm = intent.getReminderNotification(context) ?: return
        val pendingResult = goAsync()
        // Looks the item up, shows its notification and sets the next alarms off the main thread.
        CoroutineScope(Dispatchers.IO).launch {
            try {
                showNotificationIfStillNeeded(context, alarm)
                reminderRescheduler.rescheduleUpcomingReminders()
                birthdayReminderScheduler.rescheduleBirthdayReminders()
            } finally {
                pendingResult.finish()
            }
        }
    }

    /** Shows the notification, unless its event is gone or it was snoozed and is no longer due. */
    private suspend fun showNotificationIfStillNeeded(context: Context, alarm: ReminderNotification) {
        if (!snoozedReminderChecker.shouldStillRing(alarm)) return
        val notification = alarm.copy(reminderId = reminderIdOfAlarm(alarm.reminderId))
        val targetLookup = lookUpTarget(context, notification.reminderId)
        if (isReminderOfGoneEvent(notification.reminderId, targetLookup)) return

        val openTargetIntent = if (targetLookup is TargetLookup.Found) {
            openTargetIntent(context, targetLookup.activityIntent, notificationIdOfReminder(notification.reminderId))
        } else {
            null
        }
        showNotification(context, notification, openTargetIntent)
    }

    /** Shows the notification, with buttons when it is known what the reminder is about. */
    private fun showNotification(context: Context, notification: ReminderNotification, openTargetIntent: PendingIntent?) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "emberr_reminders"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                context.getString(R.string.notification_channel_reminders),
                NotificationManager.IMPORTANCE_HIGH
            )
            notificationManager.createNotificationChannel(channel)
        }

        val systemNotification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(notification.title)
            .setContentText(notification.text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openTargetIntent)
            .setAutoCancel(true)
            .addReminderButtons(context, notification)
            .build()

        notificationManager.notify(notificationIdOfReminder(notification.reminderId), systemNotification)
    }

    /** True when the reminder belongs to an event that no longer exists. */
    private fun isReminderOfGoneEvent(reminderId: String, targetLookup: TargetLookup): Boolean =
        eventIdOfReminder(reminderId) != null && targetLookup == TargetLookup.NotFound

    /** Opens the app at the reminder's item when the notification is tapped. */
    private fun openTargetIntent(context: Context, activityIntent: Intent, requestCode: Int): PendingIntent =
        PendingIntent.getActivity(
            context,
            requestCode,
            activityIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    /** Finds what tapping the notification should open. */
    private suspend fun lookUpTarget(context: Context, reminderId: String): TargetLookup {
        val birthdayPersonNoteId = personNoteIdOfBirthdayReminder(reminderId)
        if (birthdayPersonNoteId != null) {
            val openPersonIntent = Intent(context, MainActivity::class.java)
                .setData("$calendarItemUriScheme://event/$reminderId".toUri())
                .putExtra(widgetBirthdayPersonNoteIdExtra, birthdayPersonNoteId)
            return TargetLookup.Found(openPersonIntent)
        }

        val target = try {
            reminderTargetResolver.resolve(reminderId)
        } catch (cause: CancellationException) {
            throw cause
        } catch (cause: Exception) {
            Log.e(TAG, "Could not find what this reminder should open", cause)
            return TargetLookup.Failed
        }
        return if (target == null) TargetLookup.NotFound else TargetLookup.Found(activityIntentFor(context, target))
    }

    /** The intent that opens the app at this note, daily page or event. */
    private fun activityIntentFor(context: Context, target: ReminderTarget): Intent = when (target) {
        is ReminderTarget.Event -> Intent(context, MainActivity::class.java)
            .setData("$calendarItemUriScheme://event/${target.eventId}".toUri())
            .putExtra(calendarItemShownDateExtra, target.shownDateString)
        is ReminderTarget.TaskNote -> if (target.isDaily && target.dateString != null) {
            Intent(context, MainActivity::class.java)
                .putExtra(widgetDailyScreenExtra, true)
                .putExtra(widgetDailyDateExtra, target.dateString)
        } else {
            Intent(context, MainActivity::class.java)
                .putExtra(widgetNoteIdExtra, target.noteId)
        }
    }

    /** What was found for a reminder: something to open, nothing, or an error. */
    private sealed interface TargetLookup {
        /** The intent that opens the item. */
        data class Found(val activityIntent: Intent) : TargetLookup

        /** The item no longer exists. */
        data object NotFound : TargetLookup

        /** The lookup went wrong, so the reminder still shows. */
        data object Failed : TargetLookup
    }

    private companion object {
        const val TAG = "EmberrReminders"
    }
}
