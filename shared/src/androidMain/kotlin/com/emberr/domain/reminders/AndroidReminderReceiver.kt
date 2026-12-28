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
import com.emberr.domain.reminders.ReminderRescheduler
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

/**
 * Listens for alarms triggered by the system and pushes the actual notification to the user.
 * Runs independently in the background, even if the app is completely closed.
 */
class AndroidReminderReceiver : BroadcastReceiver(), KoinComponent {

    private val reminderRescheduler: ReminderRescheduler by inject()
    private val birthdayReminderScheduler: BirthdayReminderScheduler by inject()
    private val reminderTargetResolver: ReminderTargetResolver by inject()

    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra("note_title") ?: context.getString(R.string.notification_reminder)
        val text = intent.getStringExtra("block_text") ?: context.getString(R.string.notification_you_have_a_task_to_check)
        val reminderId = intent.getStringExtra("block_id")
        val notificationId = reminderId?.hashCode() ?: 1

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val targetLookup = reminderId?.let { lookUpTarget(context, it) }
                if (!isReminderOfGoneEvent(reminderId, targetLookup)) {
                    val activityIntent = (targetLookup as? TargetLookup.Found)?.activityIntent
                    val openTargetIntent = activityIntent?.let { openTargetIntent(context, it, notificationId) }
                    showNotification(context, notificationId, title, text, openTargetIntent)
                }
                reminderRescheduler.rescheduleUpcomingReminders()
                birthdayReminderScheduler.rescheduleBirthdayReminders()
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun showNotification(
        context: Context,
        notificationId: Int,
        title: String,
        text: String,
        openTargetIntent: PendingIntent?
    ) {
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

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openTargetIntent)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(notificationId, notification)
    }

    private fun isReminderOfGoneEvent(reminderId: String?, targetLookup: TargetLookup?): Boolean =
        reminderId != null && eventIdOfReminder(reminderId) != null && targetLookup == TargetLookup.NotFound

    private fun openTargetIntent(context: Context, activityIntent: Intent, requestCode: Int): PendingIntent =
        PendingIntent.getActivity(
            context,
            requestCode,
            activityIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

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

    private sealed interface TargetLookup {
        data class Found(val activityIntent: Intent) : TargetLookup
        data object NotFound : TargetLookup
        data object Failed : TargetLookup
    }

    private companion object {
        const val TAG = "EmberrReminders"
    }
}
