package com.emberr.domain.people

import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.room.dao.BirthdayReminderSettingsDao
import com.emberr.data.local.room.entity.BirthdayReminderSettingsEntity
import com.emberr.domain.selfhost.merge.mergeBirthdayReminderSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlin.time.Clock

data class BirthdayReminderSettings(
    val isEnabled: Boolean,
    val minuteOfDay: Int
)

class BirthdayReminderSettingsRepository(
    private val birthdayReminderSettingsDao: BirthdayReminderSettingsDao,
    private val settingsManager: SettingsManager,
    appScope: CoroutineScope,
    private val clock: Clock = Clock.System
) {
    val settings: StateFlow<BirthdayReminderSettings> = birthdayReminderSettingsDao.observeSettings()
        .map { savedSettings -> savedSettings?.toSettings() ?: settingsChosenOnThisDevice() }
        .stateIn(appScope, SharingStarted.Eagerly, settingsChosenOnThisDevice())

    suspend fun currentSettings(): BirthdayReminderSettings =
        birthdayReminderSettingsDao.getSettings()?.toSettings() ?: settingsChosenOnThisDevice()

    suspend fun saveEnabled(isEnabled: Boolean) {
        save(currentSettings().copy(isEnabled = isEnabled))
    }

    suspend fun saveMinuteOfDay(minuteOfDay: Int) {
        save(currentSettings().copy(minuteOfDay = minuteOfDay))
    }

    suspend fun savedSettingsRows(): List<BirthdayReminderSettingsEntity> = listOfNotNull(birthdayReminderSettingsDao.getSettings())

    suspend fun saveIncomingSettings(incomingSettings: List<BirthdayReminderSettingsEntity>): Boolean {
        if (incomingSettings.isEmpty()) return false
        val localSettings = savedSettingsRows()
        val changedSettings = mergeBirthdayReminderSettings(localSettings, incomingSettings) - localSettings.toSet()
        changedSettings.forEach { settings -> birthdayReminderSettingsDao.upsert(settings) }
        return changedSettings.isNotEmpty()
    }

    private fun settingsChosenOnThisDevice(): BirthdayReminderSettings = BirthdayReminderSettings(
        isEnabled = settingsManager.isBirthdayRemindersEnabled(),
        minuteOfDay = settingsManager.getBirthdayReminderMinuteOfDay()
    )

    private suspend fun save(settings: BirthdayReminderSettings) {
        birthdayReminderSettingsDao.upsert(
            BirthdayReminderSettingsEntity(
                isEnabled = settings.isEnabled,
                minuteOfDay = settings.minuteOfDay,
                updatedAt = clock.now().toEpochMilliseconds()
            )
        )
    }
}

private fun BirthdayReminderSettingsEntity.toSettings() = BirthdayReminderSettings(isEnabled = isEnabled, minuteOfDay = minuteOfDay)
