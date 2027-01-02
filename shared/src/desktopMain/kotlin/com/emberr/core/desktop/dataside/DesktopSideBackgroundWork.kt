// The work one open set of data does beside the windows on desktop.
package com.emberr.core.desktop.dataside

import com.emberr.core.coroutines.stopAndWait
import com.emberr.core.security.secrets.DesktopSecretStore
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.domain.ai.external.SecureAiKeyStorage
import com.emberr.domain.calendar.TaskToEventConverter
import com.emberr.domain.calendar.upgradeOldCalendarData
import com.emberr.domain.cloud.CloudAvailability
import com.emberr.domain.cloud.account.CloudAccountStorage
import com.emberr.domain.cloud.sync.CloudSyncScheduler
import com.emberr.domain.dataside.DataSide
import com.emberr.domain.dataside.SyncMethodRule
import com.emberr.domain.media.LocalMediaGarbageCollector
import com.emberr.domain.media.LocalMediaGcTrigger
import com.emberr.domain.people.BirthdayReminderScheduler
import com.emberr.domain.people.BirthdaysCategoryKeeper
import com.emberr.domain.reminders.DesktopReminderNotifications
import com.emberr.domain.reminders.DesktopReminderScheduler
import com.emberr.domain.reminders.DesktopReminderShownBus
import com.emberr.domain.reminders.ReminderRescheduler
import com.emberr.domain.repository.CalendarTaskRepository
import com.emberr.domain.repository.NoteRepository
import com.emberr.domain.selfhost.crypto.SecureSyncKeyStorage
import com.emberr.domain.selfhost.sync.ForegroundSyncPoller
import com.emberr.domain.selfhost.sync.SelfHostSyncLog
import com.emberr.domain.selfhost.sync.SelfHostSyncScheduler
import com.emberr.domain.space.SpaceRepository
import com.emberr.domain.sync.DesktopLanSyncServerController
import com.emberr.domain.sync.LanSyncRunner
import com.emberr.domain.sync.LanSyncServerController
import com.emberr.domain.sync.SyncRepository
import com.emberr.domain.util.system.timeStartupStep
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import org.koin.core.Koin
import org.koin.core.qualifier.named
import kotlin.time.Duration.Companion.seconds

private val WAIT_BEFORE_SECRET_STORE_AND_LAN_SYNC = 2.seconds
private val WAIT_BEFORE_FIRST_SELF_HOST_SYNC = 5.seconds
private val WAIT_AFTER_LAST_MEDIA_CLEANUP_REQUEST = 2.seconds

/** Runs the reminders, syncs and cleanups of one side. */
class DesktopSideBackgroundWork(
    private val koin: Koin,
    private val deviceServices: DesktopDeviceServices,
    private val appDataFolderStartsEmpty: Boolean
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val appScope: CoroutineScope get() = koin.get(named("AppScope"))

    /** Prepares spaces, daily notes and birthdays, which the first screen needs soon. */
    fun prepareData() {
        // Works off the main thread, so the window can draw meanwhile.
        scope.launch {
            timeStartupStep("Space preparation") { koin.get<SpaceRepository>().prepareSpacesForLaunch() }
            timeStartupStep("Daily note and category move to account") {
                koin.get<NoteRepository>().moveDailyNotesAndCategoriesToAccount(appScope)
            }
            timeStartupStep("Birthdays category keeper start") { koin.get<BirthdaysCategoryKeeper>().start() }
            timeStartupStep("Birthday reminder start") { koin.get<BirthdayReminderScheduler>().start() }
        }
    }

    /** Starts everything that can wait until the window is drawn. */
    fun startAfterFirstFrame() {
        // Keeps the reminders scheduled.
        scope.launch { keepRemindersScheduled() }
        // Opens the password store and starts syncing with devices nearby.
        scope.launch { openSecretStoreAndStartLanSync() }
        // Starts the self-hosted sync, then cloud sync once it is available on this device.
        scope.launch { startServerSyncs() }
        // Deletes leftover media files when that is asked for.
        scope.launch { deleteLeftoverMediaOnRequest() }
    }

    /** Stops all work of this side, waits until it has stopped, and lets none of it start again. */
    suspend fun stopForGood() {
        scope.stopAndWait()
        koin.get<CloudSyncScheduler>().stopForGood()
        koin.get<ForegroundSyncPoller>().stopForGood()
        koin.get<SelfHostSyncScheduler>().stopForGood()
        koin.get<DesktopLanSyncServerController>().stopForGood()
        koin.get<LanSyncRunner>().stopForGood()
        koin.get<SyncRepository>().stopForGood()
        koin.get<DesktopReminderScheduler>().stopForGood()
        koin.get<DesktopReminderNotifications>().stopForGood()
    }

    /** Schedules reminders, and schedules the next ones each time some were shown. */
    private suspend fun keepRemindersScheduled() {
        val reminderRescheduler = koin.get<ReminderRescheduler>()
        timeStartupStep("Reminder rescheduling") { reminderRescheduler.rescheduleUpcomingReminders() }
        // Turns calendar data from older versions into events.
        appScope.launch {
            upgradeOldCalendarData(
                taskToEventConverter = koin.get<TaskToEventConverter>(),
                calendarTaskRepository = koin.get<CalendarTaskRepository>()
            )
        }
        val birthdayReminderScheduler = koin.get<BirthdayReminderScheduler>()
        DesktopReminderShownBus.remindersShown.collect {
            reminderRescheduler.rescheduleUpcomingReminders()
            birthdayReminderScheduler.rescheduleBirthdayReminders()
        }
    }

    /** Opens the password store, then opens this desktop for its paired phone. */
    private suspend fun openSecretStoreAndStartLanSync() {
        delay(WAIT_BEFORE_SECRET_STORE_AND_LAN_SYNC)
        timeStartupStep("Secret store startup") {
            val desktopSecretStore = koin.get<DesktopSecretStore>()
            desktopSecretStore.initialise()
            desktopSecretStore.awaitReadyState()
        }
        if (!koin.get<SyncMethodRule>().lanAndSelfHostMaySync()) return
        timeStartupStep("LAN sync startup") { koin.get<LanSyncServerController>().startIfPaired() }
    }

    /** Starts the syncs with a server that are set up and allowed for this side. */
    private suspend fun startServerSyncs() {
        delay(WAIT_BEFORE_FIRST_SELF_HOST_SYNC)
        koin.get<DesktopSecretStore>().awaitReadyState()
        if (appDataFolderStartsEmpty) {
            timeStartupStep("Forgetting secrets left by an earlier install") { forgetSecretsLeftByAnEarlierInstall() }
        }
        if (koin.get<SyncMethodRule>().lanAndSelfHostMaySync()) startSelfHostSyncWhenSetUp()
        koin.get<CloudAvailability>().awaitAvailable()
        koin.get<CloudSyncScheduler>().start()
    }

    /** Starts the self-hosted sync schedules when a server and its key are saved. */
    private suspend fun startSelfHostSyncWhenSetUp() {
        val secureSyncKeyStorage = koin.get<SecureSyncKeyStorage>()
        val isVaultConfigured = secureSyncKeyStorage.getServerCredentials() != null &&
            secureSyncKeyStorage.getEncryptionKey() != null
        if (!isVaultConfigured) {
            SelfHostSyncLog.d("Desktop start: no self-host vault configured, skipping background sync schedules")
            return
        }
        SelfHostSyncLog.d("Desktop start: vault already configured, arming background sync schedules on launch")
        koin.get<SelfHostSyncScheduler>().scheduleDailySyncThenMediaSync()
        koin.get<ForegroundSyncPoller>().start()
    }

    /** Clears sign-ins and keys that stayed in the system's password store after an earlier install was removed. */
    private suspend fun forgetSecretsLeftByAnEarlierInstall() {
        runCatching { koin.get<SettingsManager>().clearSyncPairing() }
        runCatching { koin.get<SecureSyncKeyStorage>().clearAll() }
        DataSide.entries.forEach { side ->
            val secretNamePrefix = deviceServices.storageOf(side).secretNamePrefix
            runCatching { SecureAiKeyStorage(deviceServices.secretStore, secretNamePrefix).clearAll() }
        }
        runCatching { koin.get<CloudAccountStorage>().clearAll() }
    }

    /** Deletes leftover media files once cleanup requests stop coming in. */
    @OptIn(FlowPreview::class)
    private suspend fun deleteLeftoverMediaOnRequest() {
        val localMediaGarbageCollector = koin.get<LocalMediaGarbageCollector>()
        LocalMediaGcTrigger.cleanupRequests
            .debounce(WAIT_AFTER_LAST_MEDIA_CLEANUP_REQUEST)
            .collect { localMediaGarbageCollector.deleteExpiredTempFiles() }
    }
}
