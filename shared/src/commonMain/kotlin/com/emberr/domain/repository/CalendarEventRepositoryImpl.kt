// Reads and changes calendar events and their changed days, and keeps their alarms up to date.
package com.emberr.domain.repository

import com.emberr.data.local.room.dao.CalendarEventChangeDao
import com.emberr.data.local.room.dao.CalendarEventDao
import com.emberr.data.local.room.dao.CategoryDao
import com.emberr.data.local.room.entity.ACCOUNT_SPACE_ID
import com.emberr.data.local.room.entity.CalendarEventChangeEntity
import com.emberr.data.local.room.entity.CalendarEventEntity
import com.emberr.data.local.room.entity.toRecurrenceRule
import com.emberr.data.local.room.entity.withRecurrenceRule
import com.emberr.domain.calendar.CalendarEventSyncPayload
import com.emberr.domain.calendar.calendarEventSyncPayloadOf
import com.emberr.domain.calendar.calendarEventSyncPayloadsOf
import com.emberr.domain.calendar.incomingEventChangeWins
import com.emberr.domain.calendar.incomingEventWins
import com.emberr.domain.importer.ics.IMPORTED_EVENT_ID_PREFIX
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.RecurrenceEditScope
import com.emberr.domain.model.RecurrenceEngine
import com.emberr.domain.model.RecurrenceRule
import com.emberr.domain.model.RecurrenceSeriesShift
import com.emberr.domain.model.ScopedDeletePlan
import com.emberr.domain.model.ScopedEditPlan
import com.emberr.domain.model.ScopedMovePlan
import com.emberr.domain.model.changesWithShiftedOnesFirst
import com.emberr.domain.model.planScopedDelete
import com.emberr.domain.model.planScopedEdit
import com.emberr.domain.model.planScopedMove
import com.emberr.domain.model.reminderMinutesBeforeFromColumn
import com.emberr.domain.model.reminderMinutesKeptAfterAllDayChange
import com.emberr.domain.model.reminderMinutesOverrideAfterMove
import com.emberr.domain.model.shiftedOverrideTimestamp
import com.emberr.domain.model.toReminderMinutesColumn
import com.emberr.domain.model.toReminderMinutesOverrideColumn
import com.emberr.domain.reminders.EventReminderScheduler
import com.emberr.domain.sync.AutoSyncTrigger
import com.emberr.domain.util.sync.SyncCoordinator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@OptIn(ExperimentalUuidApi::class)
class CalendarEventRepositoryImpl(
    private val calendarEventDao: CalendarEventDao,
    private val calendarEventChangeDao: CalendarEventChangeDao,
    private val categoryDao: CategoryDao,
    private val eventReminderScheduler: EventReminderScheduler
) : CalendarEventRepository {

    override fun observeEvents(): Flow<List<CalendarEventEntity>> = calendarEventDao.getAllEventsFlow()

    override fun observeEventChanges(): Flow<List<CalendarEventChangeEntity>> = calendarEventChangeDao.getAllChangesFlow()

    override suspend fun getEvent(eventId: String): CalendarEventEntity? =
        withContext(Dispatchers.IO) { calendarEventDao.getEvent(eventId) }

    override suspend fun getDeletedEventIds(): Set<String> =
        withContext(Dispatchers.IO) { calendarEventDao.getDeletedEventIds().toSet() }

    override suspend fun createEvent(event: CalendarEventEntity) = writeLocked {
        val now = currentTimeMillis()
        calendarEventDao.upsert(event.copy(createdAt = now, updatedAt = now, isDeleted = false))
        listOf(event.eventId)
    }

    override suspend fun updateEvent(event: CalendarEventEntity) = writeLocked {
        saveEvent(event)
        listOf(event.eventId)
    }

    override suspend fun deleteEvent(eventId: String) = writeLocked {
        deleteWholeSeries(eventId)
        listOf(eventId)
    }

    override suspend fun countEventsInCategory(categoryId: String?): Int =
        withContext(Dispatchers.IO) { eventsInCategory(categoryId).size }

    override suspend fun clearEventsInCategory(categoryId: String?) = writeLocked {
        val deletedEventIds = eventsInCategory(categoryId).map { event -> event.eventId }
        deletedEventIds.forEach { eventId -> deleteWholeSeries(eventId) }
        deletedEventIds
    }

    override suspend fun getCategoryIdsUsedByEvents(categoryIds: Collection<String>): Set<String> =
        withContext(Dispatchers.IO) {
            val categoryIdList = categoryIds.toList()
            (calendarEventDao.getCategoryIdsUsedBy(categoryIdList) + calendarEventChangeDao.getOverrideCategoryIdsUsedBy(categoryIdList)).toSet()
        }

    override suspend fun replaceCategoryIdWhileSyncLockHeld(removedCategoryId: String, survivorCategoryId: String): Int {
        val now = currentTimeMillis()
        val rewrittenRowCount = withContext(Dispatchers.IO) {
            calendarEventDao.replaceCategoryId(removedCategoryId, survivorCategoryId, now) +
                calendarEventChangeDao.replaceOverrideCategoryId(removedCategoryId, survivorCategoryId, now)
        }
        if (rewrittenRowCount > 0) AutoSyncTrigger.requestSync()
        return rewrittenRowCount
    }

    override suspend fun saveImportedEvents(importedEvents: List<CalendarEventEntity>, importedChanges: List<CalendarEventChangeEntity>) =
        writeLocked {
            val now = currentTimeMillis()
            val importedChangeKeys = importedChanges.map { change -> change.eventId to change.occurrenceDate }.toSet()
            importedEvents.forEach { event ->
                val createdAt = calendarEventDao.getEvent(event.eventId)?.createdAt ?: now
                calendarEventDao.upsert(event.copy(createdAt = createdAt, updatedAt = now, isDeleted = false))
                val changesNoLongerImported = calendarEventChangeDao.getChangesForEvent(event.eventId)
                    .filter { change -> (change.eventId to change.occurrenceDate) !in importedChangeKeys }
                    .filter { change -> change.keepingOnlyPeopleAddedInEmberr(change.updatedAt) != change }
                calendarEventChangeDao.upsertAll(changesNoLongerImported.map { change -> change.keepingOnlyPeopleAddedInEmberr(now) })
            }
            calendarEventChangeDao.upsertAll(importedChanges.map { change -> change.copy(updatedAt = now, isDeleted = false) })
            importedEvents.map { event -> event.eventId }
        }

    override suspend fun saveConvertedEventsWhileSyncLockHeld(
        convertedEvents: List<CalendarEventEntity>,
        convertedChanges: List<CalendarEventChangeEntity>
    ) {
        saveRowsThatWinAndRefreshReminders(convertedEvents, convertedChanges)
        AutoSyncTrigger.requestSync()
    }

    override suspend fun applyScopedDelete(eventId: String, occurrenceDate: String, scope: RecurrenceEditScope) = writeLocked {
        val event = calendarEventDao.getEvent(eventId) ?: return@writeLocked emptyList()
        val rule = event.toRecurrenceRule()
        val anchor = event.startDateOrNull()
        if (rule == null || anchor == null) {
            deleteWholeSeries(eventId)
            return@writeLocked listOf(eventId)
        }

        when (val plan = planScopedDelete(rule, anchor, LocalDate.parse(occurrenceDate), scope)) {
            ScopedDeletePlan.WholeSeries -> deleteWholeSeries(eventId)
            ScopedDeletePlan.OneOccurrence -> upsertEventChange(eventId, occurrenceDate) { it.copy(isCancelled = true) }
            is ScopedDeletePlan.EndSeriesBefore -> {
                saveEvent(event.copy(recurrenceUntil = plan.lastKeptOccurrence.toString()))
                calendarEventChangeDao.softDeleteChangesFrom(eventId, occurrenceDate, currentTimeMillis())
            }
            is ScopedDeletePlan.StartSeriesAfter -> {
                saveEvent(event.startingOn(plan.firstKeptOccurrence))
                calendarEventChangeDao.softDeleteChangesUpTo(eventId, occurrenceDate, currentTimeMillis())
            }
        }
        listOf(eventId)
    }

    override suspend fun applyScopedEdit(
        eventId: String,
        occurrenceDate: String,
        scope: RecurrenceEditScope,
        editedEvent: CalendarEventEntity
    ) = writeLocked {
        val event = calendarEventDao.getEvent(eventId) ?: return@writeLocked emptyList()
        val rule = event.toRecurrenceRule()
        if (rule == null) {
            saveEvent(editedEvent.copy(eventId = eventId, createdAt = event.createdAt, isDeleted = false))
            return@writeLocked listOf(eventId)
        }
        val editedSeries = event.withDetailsOf(editedEvent)
        val anchor = event.startDateOrNull() ?: return@writeLocked emptyList()

        when (val plan = planScopedEdit(rule, anchor, LocalDate.parse(occurrenceDate), scope)) {
            ScopedEditPlan.WholeSeries -> {
                saveEvent(editedSeries.startingOn(anchor))
                listOf(eventId)
            }
            ScopedEditPlan.OneOccurrence -> {
                upsertEventChange(eventId, occurrenceDate) { it.withOverridesOf(editedEvent) }
                listOf(eventId)
            }
            is ScopedEditPlan.SplitOffFuture -> {
                val newEventId = createSplitSeries(editedSeries, rule, LocalDate.parse(occurrenceDate))
                saveEvent(event.copy(recurrenceUntil = plan.lastKeptOccurrence.toString()))
                moveChangesToSplitSeries(eventId, newEventId) { changeDate -> changeDate >= occurrenceDate }
                listOf(eventId, newEventId)
            }
            is ScopedEditPlan.SplitOffPast -> {
                val newEventId = createSplitSeries(editedSeries, rule.copy(untilDateString = occurrenceDate), anchor)
                moveChangesToSplitSeries(eventId, newEventId) { changeDate -> changeDate <= occurrenceDate }
                saveEvent(event.startingOn(plan.firstKeptOccurrence))
                listOf(eventId, newEventId)
            }
        }
    }

    /** Moves one day, the later days or every day of a repeating event. */
    override suspend fun applyScopedMove(
        eventId: String,
        occurrenceDate: String,
        targetDate: String,
        scope: RecurrenceEditScope,
        timestamp: Long,
        allDay: AllDaySpan?
    ) = writeLocked {
        val event = calendarEventDao.getEvent(eventId) ?: return@writeLocked emptyList()
        val rule = event.toRecurrenceRule() ?: return@writeLocked emptyList()
        val anchor = event.startDateOrNull() ?: return@writeLocked emptyList()
        val draggedOccurrence = LocalDate.parse(occurrenceDate)
        val movedEvent = event.withAllDay(allDay).copy(startTimestamp = timestamp)

        when (val plan = planScopedMove(rule, anchor, draggedOccurrence, LocalDate.parse(targetDate), scope)) {
            ScopedMovePlan.OneOccurrence -> {
                upsertEventChange(eventId, occurrenceDate) {
                    it.copy(
                        overrideTimestamp = timestamp,
                        overrideIsAllDay = allDay != null,
                        overrideAllDayLengthInDays = allDay?.lengthInDays,
                        overrideIsAllDayReminderOn = allDay?.isReminderOn,
                        overrideReminderMinutesBefore = reminderMinutesOverrideAfterMove(
                            currentOverride = it.overrideReminderMinutesBefore,
                            wasAllDay = it.overrideIsAllDay ?: event.isAllDay,
                            isAllDay = allDay != null
                        )
                    )
                }
                listOf(eventId)
            }
            is ScopedMovePlan.WholeSeries -> {
                saveEvent(movedEvent.startingOn(plan.shift.anchor).withRecurrenceRule(plan.shift.rule))
                moveChangesToShiftedDates(eventId, plan.shift)
                listOf(eventId)
            }
            is ScopedMovePlan.SplitOffFuture -> {
                val newEventId = createSplitSeries(movedEvent, plan.shift.rule, plan.shift.anchor)
                saveEvent(event.copy(recurrenceUntil = plan.lastKeptOccurrence.toString()))
                copyShiftedOccurrenceChanges(eventId, newEventId, plan.shift) { date -> date >= draggedOccurrence }
                calendarEventChangeDao.softDeleteChangesFrom(eventId, occurrenceDate, currentTimeMillis())
                listOf(eventId, newEventId)
            }
            is ScopedMovePlan.SplitOffPast -> {
                val newEventId = createSplitSeries(movedEvent, plan.shift.rule, plan.shift.anchor)
                copyShiftedOccurrenceChanges(eventId, newEventId, plan.shift) { date -> date <= draggedOccurrence }
                calendarEventChangeDao.softDeleteChangesUpTo(eventId, occurrenceDate, currentTimeMillis())
                saveEvent(event.startingOn(plan.firstKeptOccurrence))
                listOf(eventId, newEventId)
            }
        }
    }

    override suspend fun getEventsModifiedSinceIncludingDeleted(timestamp: Long): List<CalendarEventEntity> =
        withContext(Dispatchers.IO) { calendarEventDao.getEventsModifiedSinceIncludingDeleted(timestamp) }

    override suspend fun getEventChangesModifiedSinceIncludingDeleted(timestamp: Long): List<CalendarEventChangeEntity> =
        withContext(Dispatchers.IO) { calendarEventChangeDao.getChangesModifiedSinceIncludingDeleted(timestamp) }

    override suspend fun getEventSyncPayloadIncludingDeleted(eventId: String): CalendarEventSyncPayload? =
        withContext(Dispatchers.IO) {
            val event = calendarEventDao.getEventIncludingDeleted(eventId) ?: return@withContext null
            calendarEventSyncPayloadOf(event, calendarEventChangeDao.getChangesForEventIncludingDeleted(eventId))
        }

    override suspend fun getEventSyncPayloadsIncludingDeleted(): List<CalendarEventSyncPayload> =
        withContext(Dispatchers.IO) {
            calendarEventSyncPayloadsOf(calendarEventDao.getAllEventsIncludingDeleted(), calendarEventChangeDao.getAllChangesIncludingDeleted())
        }

    override suspend fun getEventSyncPayloadsConvertedFromTasksDeletedSince(timestamp: Long): List<CalendarEventSyncPayload> =
        withContext(Dispatchers.IO) {
            calendarEventDao.getEventsConvertedFromTasksDeletedSince(timestamp, IMPORTED_EVENT_ID_PREFIX).map { event ->
                calendarEventSyncPayloadOf(event, calendarEventChangeDao.getChangesForEventIncludingDeleted(event.eventId))
            }
        }

    override suspend fun applyIncomingEventsWhileSyncLockHeld(
        incomingEvents: List<CalendarEventEntity>,
        incomingChanges: List<CalendarEventChangeEntity>
    ): List<String> = saveRowsThatWinAndRefreshReminders(incomingEvents, incomingChanges)

    private suspend fun saveRowsThatWinAndRefreshReminders(
        incomingEvents: List<CalendarEventEntity>,
        incomingChanges: List<CalendarEventChangeEntity>
    ): List<String> =
        withContext(Dispatchers.IO) {
            val eventsToSave = incomingEvents.filter { incomingEvent ->
                incomingEventWins(calendarEventDao.getEventIncludingDeleted(incomingEvent.eventId), incomingEvent)
            }
            val changesToSave = incomingChanges.filter { incomingChange ->
                incomingEventChangeWins(
                    calendarEventChangeDao.getChangeIncludingDeleted(incomingChange.eventId, incomingChange.occurrenceDate),
                    incomingChange
                )
            }
            eventsToSave.forEach { event -> calendarEventDao.upsert(event) }
            calendarEventChangeDao.upsertAll(changesToSave)
            val writtenEventIds = (eventsToSave.map { event -> event.eventId } + changesToSave.map { change -> change.eventId }).distinct()
            withContext(NonCancellable) { eventReminderScheduler.refreshReminders(writtenEventIds) }
            writtenEventIds
        }

    private fun CalendarEventChangeEntity.keepingOnlyPeopleAddedInEmberr(updatedAt: Long): CalendarEventChangeEntity =
        CalendarEventChangeEntity(
            eventId = eventId,
            occurrenceDate = occurrenceDate,
            overridePersonNoteIds = overridePersonNoteIds,
            isDeleted = overridePersonNoteIds == null,
            updatedAt = updatedAt
        )

    private suspend fun writeLocked(writeAndListWrittenEventIds: suspend () -> List<String>) {
        withContext(Dispatchers.IO) {
            val writtenEventIds = SyncCoordinator.mutex.withLock { writeAndListWrittenEventIds() }
            withContext(NonCancellable) { eventReminderScheduler.refreshReminders(writtenEventIds) }
        }
        AutoSyncTrigger.requestSync()
    }

    private suspend fun eventsInCategory(categoryId: String?): List<CalendarEventEntity> {
        val events = calendarEventDao.getAllEvents()
        if (categoryId != null) return events.filter { event -> event.categoryId == categoryId }
        val existingCategoryIds = categoryDao.getAllCategoriesOnce(ACCOUNT_SPACE_ID).map { category -> category.categoryId }.toSet()
        return events.filter { event -> event.categoryId == null || event.categoryId !in existingCategoryIds }
    }

    private suspend fun saveEvent(event: CalendarEventEntity) {
        calendarEventDao.upsert(event.copy(updatedAt = currentTimeMillis()))
    }

    private suspend fun deleteWholeSeries(eventId: String) {
        val now = currentTimeMillis()
        calendarEventDao.softDeleteEvent(eventId, now)
        calendarEventChangeDao.softDeleteChangesForEvent(eventId, now)
    }

    private suspend fun createSplitSeries(details: CalendarEventEntity, rule: RecurrenceRule, anchor: LocalDate): String {
        val newEventId = Uuid.random().toString()
        val now = currentTimeMillis()
        calendarEventDao.upsert(
            details.startingOn(anchor)
                .withRecurrenceRule(rule)
                .copy(eventId = newEventId, createdAt = now, updatedAt = now, isDeleted = false)
        )
        return newEventId
    }

    private suspend fun upsertEventChange(
        eventId: String,
        occurrenceDate: String,
        transform: (CalendarEventChangeEntity) -> CalendarEventChangeEntity
    ) {
        val now = currentTimeMillis()
        val base = calendarEventChangeDao.getChange(eventId, occurrenceDate)
            ?: CalendarEventChangeEntity(eventId = eventId, occurrenceDate = occurrenceDate, updatedAt = now)
        calendarEventChangeDao.upsert(transform(base).copy(updatedAt = now, isDeleted = false))
    }

    private suspend fun moveChangesToSplitSeries(fromEventId: String, toEventId: String, isMoved: (occurrenceDate: String) -> Boolean) {
        val now = currentTimeMillis()
        val movedChanges = calendarEventChangeDao.getChangesForEvent(fromEventId).filter { change -> isMoved(change.occurrenceDate) }
        if (movedChanges.isEmpty()) return
        calendarEventChangeDao.upsertAll(movedChanges.map { change -> change.copy(eventId = toEventId, updatedAt = now) })
        calendarEventChangeDao.upsertAll(movedChanges.map { change -> change.copy(isDeleted = true, updatedAt = now) })
    }

    private suspend fun copyShiftedOccurrenceChanges(
        fromEventId: String,
        toEventId: String,
        shift: RecurrenceSeriesShift,
        isIncluded: (LocalDate) -> Boolean
    ) {
        val includedChanges = calendarEventChangeDao.getChangesForEvent(fromEventId)
            .filter { change -> isIncluded(LocalDate.parse(change.occurrenceDate)) }
        calendarEventChangeDao.upsertAll(shiftedChanges(includedChanges, toEventId, shift))
    }

    private suspend fun moveChangesToShiftedDates(eventId: String, shift: RecurrenceSeriesShift) {
        val changes = calendarEventChangeDao.getChangesForEvent(eventId)
        val shiftedChanges = shiftedChanges(changes, eventId, shift)
        val shiftedDates = shiftedChanges.map { change -> change.occurrenceDate }.toSet()
        val now = currentTimeMillis()
        val changesLeftOnOldDates = changes
            .filter { change -> change.occurrenceDate !in shiftedDates }
            .map { change -> change.copy(isDeleted = true, updatedAt = now) }
        calendarEventChangeDao.upsertAll(shiftedChanges + changesLeftOnOldDates)
    }

    private fun shiftedChanges(
        changes: List<CalendarEventChangeEntity>,
        toEventId: String,
        shift: RecurrenceSeriesShift
    ): List<CalendarEventChangeEntity> {
        val now = currentTimeMillis()
        val changesWithDates = changes.map { change -> change to LocalDate.parse(change.occurrenceDate) }
        return shift.changesWithShiftedOnesFirst(changesWithDates) { (_, occurrenceDate) -> occurrenceDate }
            .map { (change, occurrenceDate) ->
                change.copy(
                    eventId = toEventId,
                    occurrenceDate = shift.shiftedOccurrenceDate(occurrenceDate).toString(),
                    overrideTimestamp = change.overrideTimestamp?.let { shift.shiftedOverrideTimestamp(occurrenceDate, it) },
                    updatedAt = now
                )
            }
    }

    private fun currentTimeMillis(): Long = Clock.System.now().toEpochMilliseconds()

    private fun CalendarEventEntity.startDateOrNull(): LocalDate? = runCatching { LocalDate.parse(startDate) }.getOrNull()

    private fun CalendarEventEntity.startingOn(date: LocalDate): CalendarEventEntity =
        copy(startDate = date.toString(), startTimestamp = RecurrenceEngine.retargetTimestampToDate(startTimestamp, date))

    /** This event all day or at a time; switching between the two puts its reminders back to the default. */
    private fun CalendarEventEntity.withAllDay(allDay: AllDaySpan?): CalendarEventEntity {
        val keptMinutesBefore = reminderMinutesKeptAfterAllDayChange(
            savedMinutesBefore = reminderMinutesBeforeFromColumn(reminderMinutesBefore),
            wasAllDay = isAllDay,
            isAllDay = allDay != null
        )
        return copy(
            isAllDay = allDay != null,
            allDayLengthInDays = allDay?.lengthInDays ?: 1,
            isAllDayReminderOn = allDay?.isReminderOn ?: true,
            reminderMinutesBefore = keptMinutesBefore.toReminderMinutesColumn()
        )
    }

    /** This event with everything the editor saved, keeping its own date and repeat rule. */
    private fun CalendarEventEntity.withDetailsOf(edited: CalendarEventEntity): CalendarEventEntity =
        copy(
            title = edited.title,
            startTimestamp = edited.startTimestamp,
            durationMinutes = edited.durationMinutes,
            isAllDay = edited.isAllDay,
            allDayLengthInDays = edited.allDayLengthInDays,
            isAllDayReminderOn = edited.isAllDayReminderOn,
            reminderMinutesBefore = edited.reminderMinutesBefore,
            categoryId = edited.categoryId,
            location = edited.location,
            locationLatitude = edited.locationLatitude,
            locationLongitude = edited.locationLongitude,
            url = edited.url,
            description = edited.description,
            personNoteIds = edited.personNoteIds
        )

    /** This changed day with everything the editor saved for it. */
    private fun CalendarEventChangeEntity.withOverridesOf(edited: CalendarEventEntity): CalendarEventChangeEntity =
        copy(
            overrideTitle = edited.title,
            overrideTimestamp = edited.startTimestamp,
            overrideDurationMinutes = edited.durationMinutes,
            overrideCategoryId = edited.categoryId,
            overrideUrl = edited.url,
            overrideDescription = edited.description,
            overrideLocation = edited.location,
            overrideLocationLatitude = edited.locationLatitude,
            overrideLocationLongitude = edited.locationLongitude,
            overrideIsAllDay = edited.isAllDay,
            overrideAllDayLengthInDays = edited.allDayLengthInDays.takeIf { edited.isAllDay },
            overrideIsAllDayReminderOn = edited.isAllDayReminderOn.takeIf { edited.isAllDay },
            overrideReminderMinutesBefore = reminderMinutesBeforeFromColumn(edited.reminderMinutesBefore).toReminderMinutesOverrideColumn(),
            overridePersonNoteIds = edited.personNoteIds.orEmpty()
        )
}
