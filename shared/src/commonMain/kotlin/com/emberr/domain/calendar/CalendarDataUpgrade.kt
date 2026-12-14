package com.emberr.domain.calendar

import com.emberr.domain.repository.CalendarTaskRepository

suspend fun upgradeOldCalendarData(
    taskToEventConverter: TaskToEventConverter,
    calendarTaskRepository: CalendarTaskRepository
) {
    taskToEventConverter.convertImportedTasks()
    calendarTaskRepository.moveFirstDayDoneStateOntoTaskBlocks()
}
