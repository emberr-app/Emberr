// The reminders and duration new events and to-dos start with, saved in the database so they sync between devices.
package com.emberr.domain.calendar

import com.emberr.data.local.room.dao.NewItemDefaultDao
import com.emberr.data.local.room.entity.ALL_DAY_REMINDERS_DEFAULT_ID
import com.emberr.data.local.room.entity.DURATION_DEFAULT_ID
import com.emberr.data.local.room.entity.NewItemDefaultEntity
import com.emberr.data.local.room.entity.TIMED_REMINDERS_DEFAULT_ID
import com.emberr.domain.model.NewItemDefaults
import com.emberr.domain.model.reminderMinutesBeforeFromColumn
import com.emberr.domain.selfhost.merge.mergeNewItemDefaults
import com.emberr.domain.sync.AutoSyncTrigger
import kotlin.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Reads and saves the defaults for new items, and merges the ones that arrive from other devices. */
class NewItemDefaultsRepository(
    private val newItemDefaultDao: NewItemDefaultDao,
    appScope: CoroutineScope,
    private val clock: Clock = Clock.System
) {
    val newItemDefaults: StateFlow<NewItemDefaults> = newItemDefaultDao.observeAllSettings()
        .map(::newItemDefaultsFrom)
        .stateIn(appScope, SharingStarted.Eagerly, NewItemDefaults())

    /** The defaults read straight from the database, for code that may run before newItemDefaults has loaded. */
    suspend fun loadNewItemDefaults(): NewItemDefaults = newItemDefaultsFrom(newItemDefaultDao.getAllSettings())

    /** Saves the reminders new timed items start with. */
    suspend fun saveTimedReminders(minutesBefore: List<Int>) = saveReminders(TIMED_REMINDERS_DEFAULT_ID, minutesBefore)

    /** Saves the reminders new all-day items start with. */
    suspend fun saveAllDayReminders(minutesBefore: List<Int>) = saveReminders(ALL_DAY_REMINDERS_DEFAULT_ID, minutesBefore)

    /** Saves how long new timed items last. */
    suspend fun saveDuration(durationMinutes: Int) = save(DURATION_DEFAULT_ID, durationMinutes.toString())

    /** Every saved row, for sync to send. */
    suspend fun savedSettingsRows(): List<NewItemDefaultEntity> = newItemDefaultDao.getAllSettings()

    /** Saves the rows from another device that are newer than this device's, and says whether any changed. */
    suspend fun saveIncomingSettings(incomingSettings: List<NewItemDefaultEntity>): Boolean {
        if (incomingSettings.isEmpty()) return false
        val localSettings = savedSettingsRows()
        val changedSettings = mergeNewItemDefaults(localSettings, incomingSettings) - localSettings.toSet()
        changedSettings.forEach { setting -> newItemDefaultDao.upsert(setting) }
        return changedSettings.isNotEmpty()
    }

    /** Saves a list of default reminders in order and without repeats. */
    private suspend fun saveReminders(settingId: String, minutesBefore: List<Int>) {
        val sortedMinutesBefore = minutesBefore.distinct().sorted()
        save(settingId, sortedMinutesBefore.joinToString(","))
    }

    /** Saves one default on this device and asks sync to carry the change to the others. */
    private suspend fun save(settingId: String, value: String) {
        newItemDefaultDao.upsert(
            NewItemDefaultEntity(settingId = settingId, value = value, updatedAt = clock.now().toEpochMilliseconds())
        )
        AutoSyncTrigger.requestSync()
    }
}

/** The defaults in the saved rows; one without a row keeps its built-in value. */
private fun newItemDefaultsFrom(savedSettings: List<NewItemDefaultEntity>): NewItemDefaults {
    val savedValues = savedSettings.associate { setting -> setting.settingId to setting.value }
    val builtInDefaults = NewItemDefaults()
    return NewItemDefaults(
        timedReminderMinutesBefore = reminderMinutesBeforeFromColumn(savedValues[TIMED_REMINDERS_DEFAULT_ID]) ?: builtInDefaults.timedReminderMinutesBefore,
        allDayReminderMinutesBefore = reminderMinutesBeforeFromColumn(savedValues[ALL_DAY_REMINDERS_DEFAULT_ID]) ?: builtInDefaults.allDayReminderMinutesBefore,
        durationMinutes = savedValues[DURATION_DEFAULT_ID]?.toIntOrNull() ?: builtInDefaults.durationMinutes
    )
}
