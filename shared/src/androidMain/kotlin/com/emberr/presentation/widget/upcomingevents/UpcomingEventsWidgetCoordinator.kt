package com.emberr.presentation.widget.upcomingevents

import android.content.Context
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.room.dao.CalendarTaskDao
import com.emberr.domain.repository.CalendarEventRepository
import com.emberr.presentation.widget.WidgetBirthdays
import com.emberr.presentation.widget.WidgetLog
import com.emberr.presentation.widget.calendarDataChanges
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch

private const val upcomingEventsSettleDelayMillis = 150L

class UpcomingEventsWidgetCoordinator(
    private val context: Context,
    private val calendarTaskDao: CalendarTaskDao,
    private val calendarEventRepository: CalendarEventRepository,
    private val widgetBirthdays: WidgetBirthdays,
    private val settingsManager: SettingsManager
) {
    private val coordinatorScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @OptIn(FlowPreview::class)
    fun start() {
        coordinatorScope.launch {
            try {
                calendarDataChanges(calendarTaskDao, calendarEventRepository, widgetBirthdays, settingsManager)
                    .debounce(upcomingEventsSettleDelayMillis)
                    .collect { refreshUpcomingEventsWidgets(context) }
            } catch (cause: Exception) {
                WidgetLog.e("Stopped watching events for the upcoming events widgets", cause)
            }
        }
    }
}
