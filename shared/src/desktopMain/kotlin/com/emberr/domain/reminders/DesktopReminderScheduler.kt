// Sets and cancels reminder timers on desktop.
package com.emberr.domain.reminders

import com.emberr.core.coroutines.stopAndWait
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

/** Rings reminders with a timer while the app runs. */
class DesktopReminderScheduler(
    private val desktopReminderNotifications: DesktopReminderNotifications,
    private val snoozedReminderChecker: SnoozedReminderChecker
) : ReminderScheduler {

    private val reminderScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val scheduler = Executors.newSingleThreadScheduledExecutor()
    private val activeTasks = ConcurrentHashMap<String, ScheduledFuture<*>>()

    /** Starts the timer for this reminder, replacing the one it had. */
    override fun schedule(notification: ReminderNotification, timestamp: Long) {
        val reminderId = notification.reminderId
        cancel(reminderId)
        val delay = timestamp - System.currentTimeMillis()
        if (delay <= 0) return

        val task = try {
            scheduler.schedule({
                activeTasks.remove(reminderId)
                // Shows the notification off the timer thread, so other reminders ring on time.
                reminderScope.launch { ringReminder(notification) }
            }, delay, TimeUnit.MILLISECONDS)
        } catch (_: RejectedExecutionException) {
            return
        }

        activeTasks[reminderId] = task
    }

    /** Stops the timer of this reminder. */
    override fun cancel(reminderId: String) {
        activeTasks[reminderId]?.cancel(false)
        activeTasks.remove(reminderId)
    }

    /** Stops every timer and every reminder that is about to show, and sets no timer after that. */
    suspend fun stopForGood() {
        scheduler.shutdownNow()
        activeTasks.clear()
        reminderScope.stopAndWait()
    }

    /** Shows the reminder, unless it was snoozed and is no longer due. */
    private suspend fun ringReminder(alarm: ReminderNotification) {
        if (!snoozedReminderChecker.shouldStillRing(alarm)) return
        desktopReminderNotifications.show(alarm.copy(reminderId = reminderIdOfAlarm(alarm.reminderId)))
        DesktopReminderShownBus.reminderShown()
    }
}
