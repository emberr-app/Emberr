// Ticks off to-dos from outside the app and redraws the widgets that show them.
package com.emberr.presentation.widget

import android.content.Context
import com.emberr.domain.repository.CalendarTaskRepository
import com.emberr.presentation.widget.calendar.refreshCalendarWidgets
import com.emberr.presentation.widget.calendaragenda.refreshCalendarAgendaWidgets
import com.emberr.presentation.widget.tasks.refreshTaskWidgets
import com.emberr.presentation.widget.todaytasks.refreshTodayTasksWidgets
import com.emberr.presentation.widget.upcomingevents.refreshUpcomingEventsWidgets
import org.koin.core.context.GlobalContext

/** Checks or unchecks a to-do tapped in a widget, or only the shown day when it repeats. */
suspend fun applyTaskCompletion(blockId: String, isChecked: Boolean, shownOccurrenceDate: String? = null) {
    val calendarTaskRepository = GlobalContext.get().get<CalendarTaskRepository>()
    calendarTaskRepository.setTaskOrRepeatDayDone(blockId, shownOccurrenceDate, isChecked)
}

/** Redraws every widget that shows to-dos. */
suspend fun refreshEveryTaskWidget(context: Context) {
    refreshTaskWidgets(context)
    refreshTodayTasksWidgets(context)
    refreshUpcomingEventsWidgets(context)
    refreshCalendarAgendaWidgets(context)
    refreshCalendarWidgets(context)
}
