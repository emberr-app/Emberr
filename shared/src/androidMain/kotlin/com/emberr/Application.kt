// The Android application: sets up Koin, the databases and the background work that starts with the app.
package com.emberr

import android.app.Application
import android.content.SharedPreferences
import android.content.res.Configuration
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.emberr.core.android.eraseAppDataKeepingCloudAccountIfRequested
import com.emberr.data.local.room.AppDatabase
import com.emberr.di.androidModule
import com.emberr.di.sharedModule
import com.emberr.domain.backup.automatic.BackupScheduler
import com.emberr.domain.backup.manual.deleteBackupImportCopiesLeftFromEarlierRuns
import com.emberr.domain.calendar.upgradeOldCalendarData
import com.emberr.domain.cloud.sync.CloudSyncScheduler
import com.emberr.domain.credentials.CredentialUnlockSession
import com.emberr.domain.importer.deleteImportCopiesLeftFromEarlierRuns
import com.emberr.domain.selfhost.sync.SelfHostSyncScheduler
import com.emberr.domain.reminders.ReminderRescheduler
import com.emberr.domain.util.language.applySavedAppLanguage
import com.emberr.domain.util.system.isDebugBuild
import com.emberr.presentation.shared.FirstContentRenderSignal
import com.emberr.presentation.widget.refreshWidgetsForNewLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Locale
import org.koin.android.ext.android.getKoin
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.workmanager.koin.workManagerFactory
import org.koin.core.context.startKoin
import org.koin.core.qualifier.named

class EmberrApplication : Application() {
    companion object {
        @Volatile
        var isReady = false
    }

    private var languageTagWidgetsWereBuiltIn = ""

    override fun onCreate() {
        super.onCreate()
        applySavedAppLanguage(this)
        languageTagWidgetsWereBuiltIn = Locale.getDefault().toLanguageTag()
        eraseAppDataKeepingCloudAccountIfRequested(this)
        startKoin {
            androidContext(this@EmberrApplication)
            workManagerFactory()
            modules(sharedModule, androidModule)
        }

        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                getKoin().get<CoroutineScope>(named("AppScope")).launch {
                    com.emberr.presentation.widget.dailyquote.refreshDailyQuoteWidgets(this@EmberrApplication)
                }
            }
            override fun onStop(owner: LifecycleOwner) = getKoin().get<CredentialUnlockSession>().lockAgain()
        })

        CoroutineScope(Dispatchers.IO).launch {
            getKoin().get<AppDatabase>()
            getKoin().get<SharedPreferences>()
            getKoin().get<com.emberr.domain.space.SpaceRepository>().prepareSpacesForLaunch()
            getKoin().get<com.emberr.domain.repository.NoteRepository>()
                .moveDailyNotesAndCategoriesToAccount(getKoin().get<CoroutineScope>(named("AppScope")))
            deleteImportCopiesLeftFromEarlierRuns(this@EmberrApplication)
            deleteBackupImportCopiesLeftFromEarlierRuns(this@EmberrApplication)
            isReady = true
            FirstContentRenderSignal.awaitFirstContentOrTimeout()
            getKoin().get<com.emberr.presentation.widget.note.NoteWidgetCoordinator>().start()
            getKoin().get<com.emberr.presentation.widget.tasks.TasksWidgetCoordinator>().start()
            getKoin().get<com.emberr.presentation.widget.notelist.NoteListWidgetCoordinator>().start()
            getKoin().get<com.emberr.presentation.widget.noteshortcut.NoteShortcutWidgetCoordinator>().start()
            getKoin().get<com.emberr.presentation.widget.notecard.NoteCardWidgetCoordinator>().start()
            getKoin().get<com.emberr.presentation.widget.todaytasks.TodayTasksWidgetCoordinator>().start()
            getKoin().get<com.emberr.presentation.widget.calendar.CalendarWidgetCoordinator>().start()
            getKoin().get<com.emberr.presentation.widget.calendaragenda.CalendarAgendaWidgetCoordinator>().start()
            getKoin().get<com.emberr.presentation.widget.upcomingevents.UpcomingEventsWidgetCoordinator>().start()
            getKoin().get<com.emberr.presentation.widget.plugins.PluginSwitchWidgetCoordinator>().start()
            getKoin().get<com.emberr.domain.pinnednotes.AndroidPinnedNoteNotifications>().startKeepingNotificationsUpToDate()
            com.emberr.presentation.widget.scheduleWidgetRefreshForNextDay(this@EmberrApplication)
            com.emberr.presentation.widget.publishWidgetPreviewsAfterInstallOrUpdate(this@EmberrApplication)
            getKoin().get<com.emberr.domain.people.BirthdaysCategoryKeeper>().start()
            getKoin().get<com.emberr.domain.people.BirthdayReminderScheduler>().start()
            getKoin().get<ReminderRescheduler>().rescheduleUpcomingReminders()
            getKoin().get<BackupScheduler>()
            getKoin().get<SelfHostSyncScheduler>()
            if (isDebugBuild) getKoin().get<CloudSyncScheduler>().start()
            getKoin().get<CoroutineScope>(named("AppScope")).launch {
                upgradeOldCalendarData(
                    taskToEventConverter = getKoin().get<com.emberr.domain.calendar.TaskToEventConverter>(),
                    calendarTaskRepository = getKoin().get<com.emberr.domain.repository.CalendarTaskRepository>()
                )
            }
        }

    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applySavedAppLanguage(this)

        val currentLanguageTag = Locale.getDefault().toLanguageTag()
        if (currentLanguageTag == languageTagWidgetsWereBuiltIn) return
        languageTagWidgetsWereBuiltIn = currentLanguageTag
        getKoin().get<CoroutineScope>(named("AppScope")).launch {
            refreshWidgetsForNewLanguage(this@EmberrApplication)
        }
    }
}