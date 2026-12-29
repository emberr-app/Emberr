// Handles taps on the Done and Snooze buttons of reminder notifications.
package com.emberr.domain.reminders

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.emberr.presentation.widget.refreshEveryTaskWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/** Ticks off or snoozes a reminder in the background and then removes its notification. */
class ReminderButtonReceiver : BroadcastReceiver(), KoinComponent {

    private val reminderButtonActions: ReminderButtonActions by inject()

    /** Starts the tapped button's work and keeps the app awake until it is finished. */
    override fun onReceive(context: Context, intent: Intent) {
        val notification = intent.getReminderNotification(context) ?: return
        val pendingResult = goAsync()
        // Runs the button's work off the main thread; the notification stays when it fails.
        CoroutineScope(Dispatchers.IO).launch {
            try {
                runTappedButton(context, intent.action, notification)
            } catch (cause: Exception) {
                Log.e(TAG, "Could not finish what the reminder button asked for", cause)
            } finally {
                pendingResult.finish()
            }
        }
    }

    /** Does what the button asks for, then removes the notification. */
    private suspend fun runTappedButton(context: Context, action: String?, notification: ReminderNotification) {
        when (action) {
            markReminderDoneAction -> {
                reminderButtonActions.markTaskDone(notification)
                removeNotification(context, notification.reminderId)
                refreshEveryTaskWidget(context.applicationContext)
            }
            snoozeReminderAction -> {
                reminderButtonActions.snooze(notification)
                removeNotification(context, notification.reminderId)
            }
        }
    }

    /** Takes the reminder out of the notification list. */
    private fun removeNotification(context: Context, reminderId: String) {
        context.getSystemService(NotificationManager::class.java).cancel(notificationIdOfReminder(reminderId))
    }

    private companion object {
        const val TAG = "EmberrReminders"
    }
}
