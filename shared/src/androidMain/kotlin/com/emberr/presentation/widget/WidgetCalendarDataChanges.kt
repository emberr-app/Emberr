package com.emberr.presentation.widget

import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.room.dao.CalendarTaskDao
import com.emberr.domain.repository.CalendarEventRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

fun calendarDataChanges(
    calendarTaskDao: CalendarTaskDao,
    calendarEventRepository: CalendarEventRepository,
    widgetBirthdays: WidgetBirthdays,
    settingsManager: SettingsManager
): Flow<Unit> =
    combine(
        calendarTaskDao.getTasksOutsideTrashAndTemplatesAcrossSpacesFlow().distinctUntilChanged(),
        calendarEventRepository.observeEvents().distinctUntilChanged(),
        calendarEventRepository.observeEventChanges().distinctUntilChanged(),
        widgetBirthdays.changes(),
        settingsManager.hiddenCalendarCategoriesFlow.distinctUntilChanged()
    ) { _, _, _, _, _ -> }
