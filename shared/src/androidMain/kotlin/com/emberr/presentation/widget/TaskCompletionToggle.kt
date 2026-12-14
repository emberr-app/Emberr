package com.emberr.presentation.widget

import android.content.Context
import com.emberr.data.local.room.dao.CalendarTaskDao
import com.emberr.domain.repository.CalendarTaskRepository
import com.emberr.presentation.widget.calendar.refreshCalendarWidgets
import com.emberr.presentation.widget.calendaragenda.refreshCalendarAgendaWidgets
import com.emberr.presentation.widget.tasks.refreshTaskWidgets
import com.emberr.presentation.widget.todaytasks.refreshTodayTasksWidgets
import com.emberr.presentation.widget.upcomingevents.refreshUpcomingEventsWidgets
import org.koin.core.context.GlobalContext

suspend fun applyTaskCompletion(blockId: String, isChecked: Boolean, shownOccurrenceDate: String? = null) {
    val koin = GlobalContext.get()
    val calendarTaskRepository = koin.get<CalendarTaskRepository>()
    val calendarTaskDao = koin.get<CalendarTaskDao>()

    val task = calendarTaskDao.getTaskById(blockId)
    val occurrenceDate = shownOccurrenceDate ?: task?.targetDate

    if (task?.recurrenceFrequency != null && occurrenceDate != null) {
        calendarTaskRepository.upsertOccurrenceCompletion(blockId, occurrenceDate, isChecked)
    } else {
        calendarTaskRepository.toggleTaskCompletion(blockId, isChecked)
    }
}

suspend fun refreshEveryTaskWidget(context: Context) {
    refreshTaskWidgets(context)
    refreshTodayTasksWidgets(context)
    refreshUpcomingEventsWidgets(context)
    refreshCalendarAgendaWidgets(context)
    refreshCalendarWidgets(context)
}
