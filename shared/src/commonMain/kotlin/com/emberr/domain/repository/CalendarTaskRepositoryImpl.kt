// Reads and changes calendar to-dos and events, and the notes they live in.
package com.emberr.domain.repository

import com.emberr.data.local.room.SQL_VARIABLES_PER_QUERY
import com.emberr.data.local.room.dao.CalendarTaskDao
import com.emberr.data.local.room.dao.CategoryDao
import com.emberr.data.local.room.dao.TaskOccurrenceChangeDao
import com.emberr.data.local.room.entity.ACCOUNT_SPACE_ID
import com.emberr.data.local.room.entity.CalendarTaskEntity
import com.emberr.data.local.room.entity.TaskOccurrenceChangeEntity
import com.emberr.data.local.room.entity.TaskSource
import com.emberr.data.local.room.entity.isOccurrenceDone
import com.emberr.data.local.room.entity.locationCoordinates
import com.emberr.data.local.room.entity.personNoteIdList
import com.emberr.data.local.room.entity.shownOnDateString
import com.emberr.data.local.room.entity.toAllDaySpan
import com.emberr.data.local.room.entity.toRecurrenceRule
import com.emberr.domain.calendar.longestAllDayLengthInDays
import com.emberr.domain.calendar.occurrenceDatesNearRange
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.NoteContent
import com.emberr.domain.model.RecurrenceEditScope
import com.emberr.domain.model.RecurrenceEngine
import com.emberr.domain.model.RecurrenceRule
import com.emberr.domain.model.RecurrenceSeriesShift
import com.emberr.domain.model.ScopedDeletePlan
import com.emberr.domain.model.ScopedEditPlan
import com.emberr.domain.model.ScopedMovePlan
import com.emberr.domain.model.changesWithShiftedOnesFirst
import com.emberr.domain.model.idsTickedWithSubtasks
import com.emberr.domain.model.lastDate
import com.emberr.domain.model.markDeleted
import com.emberr.domain.model.openSubtasksInside
import com.emberr.domain.model.parentTaskIdsBySubtaskId
import com.emberr.domain.model.planScopedDelete
import com.emberr.domain.model.planScopedEdit
import com.emberr.domain.model.planScopedMove
import com.emberr.domain.model.reminderMinutesBeforeFromColumn
import com.emberr.domain.model.reminderMinutesKeptAfterAllDayChange
import com.emberr.domain.model.reminderMinutesOverrideAfterMove
import com.emberr.domain.model.shiftedOverrideTimestamp
import com.emberr.domain.model.toReminderMinutesOverrideColumn
import com.emberr.domain.reminders.TaskReminderScheduler
import com.emberr.domain.tasks.PastTaskMarking
import com.emberr.domain.tasks.PastTaskMarks
import com.emberr.domain.space.ActiveSpaceStore
import com.emberr.domain.sync.AutoSyncTrigger
import com.emberr.domain.util.sync.SyncCoordinator
import com.emberr.domain.util.sync.SyncEventBus
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

private const val daysSearchedForNextRepeatDay = 366

@OptIn(ExperimentalUuidApi::class)
class CalendarTaskRepositoryImpl(
    private val noteRepository: NoteRepository,
    private val activeSpaceStore: ActiveSpaceStore,
    private val calendarTaskDao: CalendarTaskDao,
    private val taskOccurrenceChangeDao: TaskOccurrenceChangeDao,
    private val categoryDao: CategoryDao,
    private val taskReminderScheduler: TaskReminderScheduler
) : CalendarTaskRepository {

    override suspend fun countTasksInCategory(categoryId: String?): Int =
        withContext(Dispatchers.IO) { timedTasksInCategory(categoryId).size }

    override suspend fun getTimedTasksInCategory(categoryId: String?): List<CalendarTaskEntity> =
        withContext(Dispatchers.IO) { timedTasksInCategory(categoryId) }

    override suspend fun clearTasksInCategory(categoryId: String?) =
        withContext(Dispatchers.IO) { deleteTasks { timedTasksInCategory(categoryId) } }

    override suspend fun deleteTaskBlocks(blockIds: Set<String>) =
        withContext(Dispatchers.IO) {
            if (blockIds.isEmpty()) return@withContext
            deleteTasks { calendarTaskDao.getTasksOutsideTrashAndTemplatesAcrossSpaces().filter { task -> task.blockId in blockIds } }
        }

    private suspend fun deleteTasks(findTasksToDelete: suspend () -> List<CalendarTaskEntity>) {
        noteRepository.waitUntilDailyNotesAreInAccount()
        val deletedBlockIds = SyncCoordinator.mutex.withLock {
            val tasksToDelete = findTasksToDelete()
            deleteTasksWhileSyncLockHeld(tasksToDelete)
            tasksToDelete.map { it.blockId }
        }
        refreshRemindersOf(deletedBlockIds)
    }

    private suspend fun deleteTasksWhileSyncLockHeld(tasks: List<CalendarTaskEntity>) {
        deleteConvertedTaskBlocksWhileSyncLockHeld(tasks)
        val now = currentTimeMillis()
        tasks.forEach { task -> taskOccurrenceChangeDao.softDeleteChangesForBlock(task.blockId, now) }
    }

    override suspend fun deleteConvertedTaskBlocksWhileSyncLockHeld(tasks: List<CalendarTaskEntity>) =
        withContext(Dispatchers.IO) { changeTaskBlocksInTheirNotes(tasks) { block -> block.markDeleted() } }

    override suspend fun getDatedTasksStartingWith(blockIdPrefix: String): List<CalendarTaskEntity> =
        withContext(Dispatchers.IO) { calendarTaskDao.getDatedTasksStartingWithOutsideTrashAndTemplates(blockIdPrefix) }

    override suspend fun getTasksToConvertToEventsWhileSyncLockHeld(blockIds: Collection<String>): List<TaskToConvertToEvent> =
        withContext(Dispatchers.IO) {
            val tasks = blockIds.distinct().chunked(SQL_VARIABLES_PER_QUERY)
                .flatMap { chunk -> calendarTaskDao.getTasksOutsideTrashAndTemplates(chunk) }
            val changesByBlockId = tasks.map { task -> task.blockId }
                .chunked(SQL_VARIABLES_PER_QUERY)
                .flatMap { chunk -> taskOccurrenceChangeDao.getChangesForBlocksIncludingDeleted(chunk) }
                .groupBy { change -> change.blockId }
            tasks.groupBy { task -> task.sourceType to task.noteId }.values.flatMap { tasksInOneNote ->
                val liveCheckboxesById = loadOwnerBlocks(tasksInOneNote.first())
                    .filterIsInstance<CheckboxBlock>()
                    .filter { block -> !block.isDeleted }
                    .associateBy { block -> block.id }
                tasksInOneNote.mapNotNull { task ->
                    val block = liveCheckboxesById[task.blockId] ?: return@mapNotNull null
                    TaskToConvertToEvent(task, block, changesByBlockId[task.blockId].orEmpty())
                }
            }
        }

    private suspend fun changeTaskBlocksInTheirNotes(tasks: List<CalendarTaskEntity>, change: (NoteBlock) -> NoteBlock) {
        tasks.groupBy { it.sourceType to it.noteId }.values.forEach { tasksInOneNote ->
            val owner = tasksInOneNote.first()
            val blockIdsToChange = tasksInOneNote.map { it.blockId }.toSet()
            saveOwnerBlocks(owner, loadOwnerBlocks(owner).map { block -> if (block.id in blockIdsToChange) change(block) else block })
            SyncEventBus.emitSyncCompleted(changedNoteKeyOf(owner))
        }
    }

    private fun changedNoteKeyOf(task: CalendarTaskEntity): String =
        if (task.sourceType == TaskSource.DAILY) task.targetDate.orEmpty() else task.noteId

    private suspend fun timedTasksInCategory(categoryId: String?): List<CalendarTaskEntity> {
        val timedTasks = calendarTaskDao.getTasksOutsideTrashAndTemplatesAcrossSpaces().filter { task -> task.reminderTimestamp != null }
        if (categoryId != null) return timedTasks.filter { task -> task.categoryId == categoryId }
        val existingCategoryIds = categoryDao.getAllCategoriesOnce(ACCOUNT_SPACE_ID).map { it.categoryId }.toSet()
        return timedTasks.filter { task -> task.categoryId == null || task.categoryId !in existingCategoryIds }
    }

    private fun expandOccurrences(
        tasks: List<CalendarTaskEntity>,
        occurrenceChanges: List<TaskOccurrenceChangeEntity>,
        rangeStart: LocalDate,
        rangeEnd: LocalDate
    ): List<CalendarTaskEntity> {
        val range = rangeStart..rangeEnd
        val changesByOccurrence = occurrenceChanges.associateBy { it.blockId to it.occurrenceDate }
        val occurrenceChangesByBlock = occurrenceChanges.groupBy { it.blockId }
        val result = mutableListOf<CalendarTaskEntity>()

        for (task in tasks) {
            val rule = task.toRecurrenceRule()
            if (rule == null) {
                if (task.isShownWithin(range)) result.add(task)
                continue
            }

            val anchor = anchorDateOf(task) ?: continue
            val blockOccurrenceChanges = occurrenceChangesByBlock[task.blockId].orEmpty()
            val longestLengthInDays = longestAllDayLengthInDays(
                isAllDay = task.isAllDay,
                allDayLengthInDays = task.allDayLengthInDays,
                overriddenLengthsInDays = blockOccurrenceChanges.mapNotNull { it.overrideAllDayLengthInDays }
            )
            val datesOfOccurrencesWithMovedTime = blockOccurrenceChanges
                .filter { it.overrideTimestamp != null && !it.isCancelled }
                .mapNotNull { runCatching { LocalDate.parse(it.occurrenceDate) }.getOrNull() }

            for (occurrenceDate in occurrenceDatesNearRange(rule, anchor, rangeStart, rangeEnd, longestLengthInDays, datesOfOccurrencesWithMovedTime)) {
                val occurrence = occurrenceRow(task, anchor, occurrenceDate, changesByOccurrence[task.blockId to occurrenceDate.toString()])
                if (occurrence != null && occurrence.isShownWithin(range)) result.add(occurrence)
            }
        }
        return result
    }

    private fun anchorDateOf(task: CalendarTaskEntity): LocalDate? =
        task.targetDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    private fun isRepeatFirstDay(task: CalendarTaskEntity, occurrenceDate: String): Boolean =
        task.toRecurrenceRule() != null && anchorDateOf(task)?.toString() == occurrenceDate

    /** One repeat day of a to-do as its own row, with that day's changes, or null when the day is cancelled. */
    private fun occurrenceRow(
        task: CalendarTaskEntity,
        anchor: LocalDate,
        occurrenceDate: LocalDate,
        occurrenceChange: TaskOccurrenceChangeEntity?
    ): CalendarTaskEntity? {
        if (occurrenceChange?.isCancelled == true) return null
        val occurrenceTimestamp = occurrenceChange?.overrideTimestamp
            ?: task.reminderTimestamp?.let { RecurrenceEngine.retargetTimestampToDate(it, occurrenceDate) }
        return task.copy(
            targetDate = occurrenceDate.toString(),
            reminderTimestamp = occurrenceTimestamp,
            isChecked = task.isOccurrenceDone(anchor, occurrenceDate, occurrenceChange),
            text = occurrenceChange?.overrideText ?: task.text,
            categoryId = occurrenceChange?.overrideCategoryId ?: task.categoryId,
            durationMinutes = occurrenceChange?.overrideDurationMinutes ?: task.durationMinutes,
            url = occurrenceChange?.overrideUrl ?: task.url,
            description = occurrenceChange?.overrideDescription ?: task.description,
            location = occurrenceChange?.overrideLocation ?: task.location,
            locationLatitude = if (occurrenceChange?.overrideLocation != null) occurrenceChange.overrideLocationLatitude else task.locationLatitude,
            locationLongitude = if (occurrenceChange?.overrideLocation != null) occurrenceChange.overrideLocationLongitude else task.locationLongitude,
            isAllDay = occurrenceChange?.overrideIsAllDay ?: task.isAllDay,
            allDayLengthInDays = occurrenceChange?.overrideAllDayLengthInDays ?: task.allDayLengthInDays,
            isAllDayReminderOn = occurrenceChange?.overrideIsAllDayReminderOn ?: task.isAllDayReminderOn,
            reminderMinutesBefore = occurrenceChange?.overrideReminderMinutesBefore ?: task.reminderMinutesBefore,
            personNoteIds = if (occurrenceChange?.overridePersonNoteIds != null) {
                occurrenceChange.overridePersonNoteIds.ifEmpty { null }
            } else {
                task.personNoteIds
            }
        )
    }

    private fun CalendarTaskEntity.isShownWithin(range: ClosedRange<LocalDate>): Boolean {
        val shownOn = shownOnDateString()?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return false
        val lastShownOn = toAllDaySpan()?.lastDate(shownOn) ?: shownOn
        return shownOn <= range.endInclusive && lastShownOn >= range.start
    }

    override fun getCalendarTasksForMonth(yearMonth: String): Flow<List<CalendarTaskEntity>> {
        val (year, month) = yearMonth.split("-").map { it.toInt() }
        val monthStart = LocalDate(year, month, 1)
        val monthEnd = monthStart.plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY)
        return combine(
            calendarTaskDao.getTasksOutsideTrashAndTemplatesAcrossSpacesFlow(),
            taskOccurrenceChangeDao.getAllChangesFlow()
        ) { tasks, occurrenceChanges -> expandOccurrences(tasks, occurrenceChanges, monthStart, monthEnd) }
    }

    override fun getCalendarTasksForDate(dateString: String): Flow<List<CalendarTaskEntity>> {
        val date = LocalDate.parse(dateString)
        return combine(
            calendarTaskDao.getTasksOutsideTrashAndTemplatesAcrossSpacesFlow(),
            taskOccurrenceChangeDao.getAllChangesFlow()
        ) { tasks, occurrenceChanges -> expandOccurrences(tasks, occurrenceChanges, date, date) }
    }

    override fun getCalendarTasksInRange(startDateString: String, endDateString: String): Flow<List<CalendarTaskEntity>> {
        val startDate = LocalDate.parse(startDateString)
        val endDate = LocalDate.parse(endDateString)
        return combine(
            calendarTaskDao.getTasksOutsideTrashAndTemplatesAcrossSpacesFlow(),
            taskOccurrenceChangeDao.getAllChangesFlow()
        ) { tasks, occurrenceChanges -> expandOccurrences(tasks, occurrenceChanges, startDate, endDate) }
    }

    override fun getAllTasksFlow(): Flow<List<CalendarTaskEntity>> =
        calendarTaskDao.getTasksOutsideTrashAndTemplatesAcrossSpacesFlow()

    override fun getTasksWithCurrentRepeatDays(today: LocalDate): Flow<List<CalendarTaskEntity>> =
        tasksWithCurrentRepeatDays(calendarTaskDao.getTasksOutsideTrashAndTemplatesAcrossSpacesFlow(), today)

    override fun getTasksWithCurrentRepeatDaysInActiveSpaceAndAccount(today: LocalDate): Flow<List<CalendarTaskEntity>> =
        tasksWithCurrentRepeatDays(activeSpaceStore.inActiveSpaceAndAccount { calendarTaskDao.getTasksOutsideTrashAndTemplatesInSpacesFlow(it) }, today)

    private fun tasksWithCurrentRepeatDays(tasksFlow: Flow<List<CalendarTaskEntity>>, today: LocalDate): Flow<List<CalendarTaskEntity>> =
        combine(
            tasksFlow,
            taskOccurrenceChangeDao.getAllChangesFlow()
        ) { tasks, occurrenceChanges ->
            val lastSearchedDay = today.plus(daysSearchedForNextRepeatDay, DateTimeUnit.DAY)
            tasks.flatMap { task ->
                val firstDay = task.targetDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                if (task.toRecurrenceRule() == null || firstDay == null) return@flatMap listOf(task)
                val repeatDays = expandOccurrences(listOf(task), occurrenceChanges, firstDay, maxOf(firstDay, lastSearchedDay))
                    .sortedBy { day -> day.targetDate }
                listOfNotNull(
                    repeatDays.firstOrNull { day -> !day.isChecked },
                    repeatDays.lastOrNull { day -> day.isChecked }
                )
            }
        }

    override fun getCalendarTasksForSearch(today: LocalDate): Flow<List<CalendarTaskEntity>> =
        combine(
            calendarTaskDao.getTasksOutsideTrashAndTemplatesAcrossSpacesFlow(),
            taskOccurrenceChangeDao.getAllChangesFlow()
        ) { tasks, occurrenceChanges ->
            val changesByOccurrence = occurrenceChanges.associateBy { it.blockId to it.occurrenceDate }
            val cancelledOccurrences = occurrenceChanges
                .filter { it.isCancelled }
                .map { it.blockId to it.occurrenceDate }
                .toSet()
            tasks.flatMap { task ->
                val rule = task.toRecurrenceRule() ?: return@flatMap listOf(task)
                val anchor = anchorDateOf(task) ?: return@flatMap emptyList()
                val occurrenceDate = RecurrenceEngine.nextOrLastOccurrence(rule, anchor, today) { date ->
                    (task.blockId to date.toString()) in cancelledOccurrences
                } ?: return@flatMap emptyList()
                listOfNotNull(occurrenceRow(task, anchor, occurrenceDate, changesByOccurrence[task.blockId to occurrenceDate.toString()]))
            }
        }

    override suspend fun upsertOccurrenceCompletion(blockId: String, occurrenceDate: String, isChecked: Boolean) =
        withContext(Dispatchers.IO) {
            noteRepository.waitUntilDailyNotesAreInAccount()
            val changedFirstDayTask = SyncCoordinator.mutex.withLock {
                val now = currentTimeMillis()
                val task = calendarTaskDao.getTaskById(blockId)
                if (task != null && isRepeatFirstDay(task, occurrenceDate)) {
                    setTaskBlockDoneWhileSyncLockHeld(task, isChecked, now)
                    taskOccurrenceChangeDao.getChange(blockId, occurrenceDate)
                        ?.takeIf { change -> change.hasDoneState() }
                        ?.let { change -> clearDoneStateOfFirstDayChange(change, now) }
                    return@withLock task
                }
                val existing = taskOccurrenceChangeDao.getChange(blockId, occurrenceDate)
                taskOccurrenceChangeDao.upsert(
                    (existing ?: TaskOccurrenceChangeEntity(
                        blockId = blockId,
                        occurrenceDate = occurrenceDate,
                        updatedAt = now
                    )).copy(
                        isChecked = isChecked,
                        completedAt = if (isChecked) now else null,
                        updatedAt = now
                    )
                )
                null
            }
            AutoSyncTrigger.requestSync()
            if (changedFirstDayTask != null) {
                SyncEventBus.emitSyncCompleted(changedNoteKeyOf(changedFirstDayTask))
            }
        }

    override suspend fun applyRemoteTaskOccurrenceChange(occurrenceChange: TaskOccurrenceChangeEntity) =
        withContext(Dispatchers.IO) {
            val local = taskOccurrenceChangeDao.getChangeIncludingDeleted(occurrenceChange.blockId, occurrenceChange.occurrenceDate)
            if (local == null || occurrenceChange.updatedAt > local.updatedAt) {
                taskOccurrenceChangeDao.upsert(occurrenceChange)
            }
        }

    /** Checks or unchecks a to-do in its note, from outside the editor. */
    override suspend fun toggleTaskCompletion(blockId: String, isChecked: Boolean) =
        withContext(Dispatchers.IO) {
            noteRepository.waitUntilDailyNotesAreInAccount()
            SyncCoordinator.mutex.withLock {
                val task = calendarTaskDao.getTaskById(blockId) ?: return@withLock
                setTaskBlockDoneWhileSyncLockHeld(task, isChecked, currentTimeMillis())
            }
        }

    /** Checks or unchecks a to-do, or only one day when it repeats, and reloads its note if it is open. */
    override suspend fun setTaskOrRepeatDayDone(blockId: String, repeatDay: String?, isDone: Boolean) =
        withContext(Dispatchers.IO) {
            val task = calendarTaskDao.getTaskById(blockId) ?: return@withContext
            val dayToChange = repeatDay ?: task.targetDate
            if (task.toRecurrenceRule() != null && dayToChange != null) {
                upsertOccurrenceCompletion(blockId, dayToChange, isDone)
            } else {
                toggleTaskCompletion(blockId, isDone)
                SyncEventBus.emitSyncCompleted(changedNoteKeyOf(task))
            }
        }

    /** Marks a to-do in progress or not started in its note, from outside the editor; marking a done to-do in progress unchecks it. */
    override suspend fun setTaskInProgress(blockId: String, isInProgress: Boolean) =
        withContext(Dispatchers.IO) {
            noteRepository.waitUntilDailyNotesAreInAccount()
            SyncCoordinator.mutex.withLock {
                val task = calendarTaskDao.getTaskById(blockId) ?: return@withLock
                setTaskBlockInProgressWhileSyncLockHeld(task, isInProgress, currentTimeMillis())
            }
        }

    /** Saves the to-do's block as in progress or not started; the caller holds the sync lock. */
    private suspend fun setTaskBlockInProgressWhileSyncLockHeld(task: CalendarTaskEntity, isInProgress: Boolean, now: Long) {
        val updated = loadOwnerBlocks(task).map { block ->
            if (block.id == task.blockId && block is CheckboxBlock) {
                block.withInProgress(isInProgress).copy(updatedAt = now)
            } else block
        }
        saveOwnerBlocks(task, updated)
    }

    /** How many unchecked, non-repeating subtasks sit inside this to-do in its note. */
    override suspend fun countOpenSubtasks(blockId: String): Int =
        withContext(Dispatchers.IO) {
            val task = calendarTaskDao.getTaskById(blockId) ?: return@withContext 0
            val blocks = loadOwnerBlocks(task)
            blocks.openSubtasksInside(blockId, blocks.parentTaskIdsBySubtaskId()).size
        }

    /** Checks a to-do and every open subtask inside it in its note, from outside the editor. */
    override suspend fun checkTaskWithSubtasks(blockId: String) =
        withContext(Dispatchers.IO) {
            noteRepository.waitUntilDailyNotesAreInAccount()
            SyncCoordinator.mutex.withLock {
                val task = calendarTaskDao.getTaskById(blockId) ?: return@withLock
                val blocks = loadOwnerBlocks(task)
                val idsToCheck = blocks.idsTickedWithSubtasks(blockId, blocks.parentTaskIdsBySubtaskId())
                setTaskBlocksDoneWhileSyncLockHeld(task, blocks, idsToCheck, isChecked = true, now = currentTimeMillis())
            }
        }

    /** Saves the to-do's block as done or not done, with its completion time; the caller holds the sync lock. */
    private suspend fun setTaskBlockDoneWhileSyncLockHeld(task: CalendarTaskEntity, isChecked: Boolean, now: Long) {
        setTaskBlocksDoneWhileSyncLockHeld(task, loadOwnerBlocks(task), setOf(task.blockId), isChecked, now)
    }

    /** Saves these to-do blocks of the task's note as done or not done, with their completion time; the caller holds the sync lock. */
    private suspend fun setTaskBlocksDoneWhileSyncLockHeld(
        task: CalendarTaskEntity,
        ownerBlocks: List<NoteBlock>,
        blockIds: Set<String>,
        isChecked: Boolean,
        now: Long
    ) {
        val updated = ownerBlocks.map { block ->
            if (block.id in blockIds && block is CheckboxBlock) {
                block.withChecked(isChecked).copy(completedAt = if (isChecked) now else null, updatedAt = now)
            } else block
        }
        saveOwnerBlocks(task, updated)
    }

    override suspend fun countPastTasksToMark(markAsDone: Boolean): Int =
        withContext(Dispatchers.IO) { pastTaskMarks(markAsDone).count }

    /** Marks every past to-do done or not done at once, including single days of repeating to-dos; returns how many changed. */
    override suspend fun markPastTasks(markAsDone: Boolean): Int =
        withContext(Dispatchers.IO) {
            noteRepository.waitUntilDailyNotesAreInAccount()
            SyncCoordinator.mutex.withLock {
                val marks = pastTaskMarks(markAsDone)
                val now = currentTimeMillis()
                val (firstDays, otherRepeatingDays) = marks.repeatingDays.partition { (task, date) -> isRepeatFirstDay(task, date.toString()) }
                changeTaskBlocksInTheirNotes(marks.singleTasks + firstDays.map { (task, _) -> task }) { block ->
                    if (block is CheckboxBlock) {
                        block.withChecked(markAsDone).copy(completedAt = if (markAsDone) now else null, updatedAt = now)
                    } else block
                }
                if (marks.repeatingDays.isNotEmpty()) {
                    val existingByBlockAndDate = taskOccurrenceChangeDao.getAllChanges().associateBy { it.blockId to it.occurrenceDate }
                    firstDays
                        .mapNotNull { (task, date) -> existingByBlockAndDate[task.blockId to date.toString()] }
                        .filter { change -> change.hasDoneState() }
                        .forEach { change -> clearDoneStateOfFirstDayChange(change, now) }
                    taskOccurrenceChangeDao.upsertAll(
                        otherRepeatingDays.map { (task, date) ->
                            val occurrenceDate = date.toString()
                            (existingByBlockAndDate[task.blockId to occurrenceDate]
                                ?: TaskOccurrenceChangeEntity(blockId = task.blockId, occurrenceDate = occurrenceDate, updatedAt = now))
                                .copy(isChecked = markAsDone, completedAt = if (markAsDone) now else null, updatedAt = now)
                        }
                    )
                    AutoSyncTrigger.requestSync()
                }
                marks.count
            }
        }

    private suspend fun pastTaskMarks(markAsDone: Boolean): PastTaskMarks =
        PastTaskMarking.plan(
            tasks = calendarTaskDao.getTasksOutsideTrashAndTemplatesAcrossSpaces(),
            occurrenceChanges = taskOccurrenceChangeDao.getAllChanges(),
            markAsDone = markAsDone,
            now = Clock.System.now()
        )

    override suspend fun getTask(blockId: String): CalendarTaskEntity? =
        withContext(Dispatchers.IO) { calendarTaskDao.getTaskById(blockId) }

    override suspend fun saveTask(blockId: String, dateString: String, details: TaskDetails, recurrenceRule: RecurrenceRule?) =
        withContext(Dispatchers.IO) {
            noteRepository.waitUntilDailyNotesAreInAccount()
            SyncCoordinator.mutex.withLock {
                val task = calendarTaskDao.getTaskById(blockId) ?: return@withLock
                val now = currentTimeMillis()
                val changeBlock = { block: CheckboxBlock -> block.withDetails(details, now).copy(recurrenceRule = recurrenceRule) }
                when (task.sourceType) {
                    TaskSource.NOTE -> changeTaskBlocksInTheirNotes(listOf(task)) { block -> if (block is CheckboxBlock) changeBlock(block) else block }
                    TaskSource.DAILY -> saveDailyTaskOnDate(task, dateString, changeBlock)
                }
            }
            refreshRemindersOf(listOf(blockId))
        }

    private suspend fun saveDailyTaskOnDate(task: CalendarTaskEntity, dateString: String, changeBlock: (CheckboxBlock) -> CheckboxBlock) {
        val oldDateString = task.targetDate ?: return
        val oldDayBlocks = loadOwnerBlocks(task)
        val block = oldDayBlocks.firstOrNull { it.id == task.blockId } as? CheckboxBlock ?: return
        saveDailyTaskBlockOnDate(task, oldDayBlocks, changeBlock(block), dateString)
        SyncEventBus.emitBlockMoved(task.blockId, fromDateString = oldDateString.takeIf { it != dateString }, toDateString = dateString)
    }

    private suspend fun saveDailyTaskBlockOnDate(
        task: CalendarTaskEntity,
        oldDayBlocks: List<NoteBlock>,
        updatedBlock: NoteBlock,
        dateString: String
    ) {
        val oldDateString = task.targetDate ?: return
        if (dateString == oldDateString) {
            noteRepository.saveDailyNote(dateString, NoteContent(blocks = oldDayBlocks.map { if (it.id == task.blockId) updatedBlock else it }))
            return
        }
        val newDayBlocks = noteRepository.getDailyNote(dateString)?.blocks.orEmpty().filter { it.id != task.blockId }
        noteRepository.saveDailyNote(dateString, NoteContent(blocks = listOf(updatedBlock) + newDayBlocks))
        noteRepository.saveDailyNote(oldDateString, NoteContent(blocks = oldDayBlocks.map { if (it.id == task.blockId) it.markDeleted() else it }))
    }

    /** This to-do with everything the editor saved. */
    private fun CheckboxBlock.withDetails(details: TaskDetails, now: Long): CheckboxBlock =
        copy(
            text = details.text,
            reminderTimestamp = details.timestamp,
            categoryId = details.categoryId,
            durationMinutes = details.durationMinutes,
            url = details.url,
            description = details.description,
            location = details.location,
            locationCoordinates = details.locationCoordinates,
            allDay = details.allDay,
            reminderMinutesBefore = details.reminderMinutesBefore,
            personNoteIds = details.personNoteIds,
            updatedAt = now
        )

    override suspend fun updateTaskText(blockId: String, text: String) =
        withContext(Dispatchers.IO) {
            SyncCoordinator.mutex.withLock {
                val task = calendarTaskDao.getTaskById(blockId) ?: return@withLock
                val blocks = loadOwnerBlocks(task)
                val now = currentTimeMillis()
                val updated = blocks.map { block ->
                    if (block.id == blockId && block is CheckboxBlock) block.copy(text = text, updatedAt = now) else block
                }
                saveOwnerBlocks(task, updated)
            }
        }

    private suspend fun loadOwnerBlocks(task: CalendarTaskEntity): List<NoteBlock> = when (task.sourceType) {
        TaskSource.DAILY -> task.targetDate?.let { dailyDate -> noteRepository.getDailyNote(dailyDate)?.blocks } ?: emptyList()
        TaskSource.NOTE -> noteRepository.getNoteContent(task.noteId)?.blocks ?: emptyList()
    }

    private suspend fun saveOwnerBlocks(task: CalendarTaskEntity, blocks: List<NoteBlock>) {
        when (task.sourceType) {
            TaskSource.DAILY -> task.targetDate?.let { dailyDate -> noteRepository.saveDailyNote(dailyDate, NoteContent(blocks = blocks)) }
            TaskSource.NOTE -> {
                val meta = noteRepository.getNoteById(task.noteId) ?: return
                noteRepository.saveNote(meta, NoteContent(blocks = blocks))
            }
        }
    }

    override suspend fun applyScopedDelete(blockId: String, occurrenceDate: String, scope: RecurrenceEditScope) =
        withContext(Dispatchers.IO) {
            SyncCoordinator.mutex.withLock {
                val task = calendarTaskDao.getTaskById(blockId) ?: return@withLock
                val rule = task.toRecurrenceRule()
                if (rule == null || scope == RecurrenceEditScope.ALL_OCCURRENCES) {
                    deleteWholeSeries(task)
                    return@withLock
                }

                val anchor = task.targetDate?.let { LocalDate.parse(it) } ?: return@withLock
                keepFirstDayCompletionAsChange(task, anchor)

                when (val plan = planScopedDelete(rule, anchor, LocalDate.parse(occurrenceDate), scope)) {
                    ScopedDeletePlan.WholeSeries -> deleteWholeSeries(task)
                    ScopedDeletePlan.OneOccurrence -> upsertTaskOccurrenceChange(blockId, occurrenceDate) { it.copy(isCancelled = true) }
                    is ScopedDeletePlan.EndSeriesBefore -> {
                        truncateSeriesUntil(task, plan.lastKeptOccurrence)
                        taskOccurrenceChangeDao.softDeleteChangesFrom(blockId, occurrenceDate, currentTimeMillis())
                    }
                    is ScopedDeletePlan.StartSeriesAfter -> {
                        moveSeriesAnchor(task, plan.firstKeptOccurrence)
                        taskOccurrenceChangeDao.softDeleteChangesUpTo(blockId, occurrenceDate, currentTimeMillis())
                    }
                }
                moveFirstDayDoneStateOntoTaskBlocksWhileSyncLockHeld()
            }
            refreshRemindersOf(listOf(blockId))
        }

    /** Saves an edit of a repeating to-do for one day, for the later days or for every day. */
    override suspend fun applyScopedEdit(
        blockId: String,
        occurrenceDate: String,
        scope: RecurrenceEditScope,
        editedDetails: TaskDetails
    ) = withContext(Dispatchers.IO) {
        val splitBlockId = SyncCoordinator.mutex.withLock {
            val task = calendarTaskDao.getTaskById(blockId) ?: return@withLock null
            val rule = task.toRecurrenceRule()
            if (rule == null || scope == RecurrenceEditScope.ALL_OCCURRENCES) {
                editEntireSeries(task, editedDetails)
                return@withLock null
            }

            val anchor = task.targetDate?.let { LocalDate.parse(it) } ?: return@withLock null
            keepFirstDayCompletionAsChange(task, anchor)
            val editedOccurrence = LocalDate.parse(occurrenceDate)

            val createdBlockId = when (val plan = planScopedEdit(rule, anchor, editedOccurrence, scope)) {
                ScopedEditPlan.WholeSeries -> {
                    editEntireSeries(task, editedDetails)
                    null
                }
                ScopedEditPlan.OneOccurrence -> {
                    upsertTaskOccurrenceChange(blockId, occurrenceDate) {
                        it.copy(
                            overrideText = editedDetails.text,
                            overrideTimestamp = editedDetails.timestamp,
                            overrideCategoryId = editedDetails.categoryId,
                            overrideDurationMinutes = editedDetails.durationMinutes,
                            overrideUrl = editedDetails.url,
                            overrideDescription = editedDetails.description,
                            overrideLocation = editedDetails.location,
                            overrideLocationLatitude = editedDetails.locationCoordinates?.latitude,
                            overrideLocationLongitude = editedDetails.locationCoordinates?.longitude,
                            overrideIsAllDay = editedDetails.allDay != null,
                            overrideAllDayLengthInDays = editedDetails.allDay?.lengthInDays,
                            overrideIsAllDayReminderOn = editedDetails.allDay?.isReminderOn,
                            overrideReminderMinutesBefore = editedDetails.reminderMinutesBefore.toReminderMinutesOverrideColumn(),
                            overridePersonNoteIds = editedDetails.personNoteIds.joinToString(",")
                        )
                    }
                    null
                }
                is ScopedEditPlan.SplitOffFuture -> {
                    val newBlockId = createSplitSeries(task, editedDetails, rule, anchor = editedOccurrence)
                    truncateSeriesUntil(task, plan.lastKeptOccurrence)
                    moveChangesToSplitSeries(blockId, newBlockId) { changeDate -> changeDate >= occurrenceDate }
                    newBlockId
                }
                is ScopedEditPlan.SplitOffPast -> {
                    val newBlockId = createSplitSeries(task, editedDetails, rule.copy(untilDateString = occurrenceDate), anchor = anchor)
                    moveChangesToSplitSeries(blockId, newBlockId) { changeDate -> changeDate <= occurrenceDate }
                    moveSeriesAnchor(task, plan.firstKeptOccurrence)
                    newBlockId
                }
            }
            moveFirstDayDoneStateOntoTaskBlocksWhileSyncLockHeld()
            createdBlockId
        }
        refreshRemindersOf(listOfNotNull(blockId, splitBlockId))
    }

    /** Moves one day, the later days or every day of a repeating to-do. */
    override suspend fun applyScopedMove(
        blockId: String,
        occurrenceDate: String,
        targetDate: String,
        scope: RecurrenceEditScope,
        timestamp: Long,
        allDay: AllDaySpan?
    ) = withContext(Dispatchers.IO) {
        val shiftedBlockId = SyncCoordinator.mutex.withLock {
            val task = calendarTaskDao.getTaskById(blockId) ?: return@withLock null
            val rule = task.toRecurrenceRule() ?: return@withLock null
            val anchor = task.targetDate?.let { LocalDate.parse(it) } ?: return@withLock null
            keepFirstDayCompletionAsChange(task, anchor)
            val draggedOccurrence = LocalDate.parse(occurrenceDate)
            val target = LocalDate.parse(targetDate)

            val createdBlockId = when (val plan = planScopedMove(rule, anchor, draggedOccurrence, target, scope)) {
                ScopedMovePlan.OneOccurrence -> {
                    upsertTaskOccurrenceChange(blockId, occurrenceDate) {
                        it.copy(
                            overrideTimestamp = timestamp,
                            overrideIsAllDay = allDay != null,
                            overrideAllDayLengthInDays = allDay?.lengthInDays,
                            overrideIsAllDayReminderOn = allDay?.isReminderOn,
                            overrideReminderMinutesBefore = reminderMinutesOverrideAfterMove(
                                currentOverride = it.overrideReminderMinutesBefore,
                                wasAllDay = it.overrideIsAllDay ?: task.isAllDay,
                                isAllDay = allDay != null
                            )
                        )
                    }
                    null
                }
                is ScopedMovePlan.WholeSeries -> moveWholeSeries(task, plan.shift, timestamp, allDay)
                is ScopedMovePlan.SplitOffFuture -> {
                    val newBlockId = createShiftedSeries(task, plan.shift, timestamp, allDay)
                    truncateSeriesUntil(task, plan.lastKeptOccurrence)
                    copyShiftedOccurrenceChanges(blockId, newBlockId, plan.shift) { date -> date >= draggedOccurrence }
                    taskOccurrenceChangeDao.softDeleteChangesFrom(blockId, occurrenceDate, currentTimeMillis())
                    newBlockId
                }
                is ScopedMovePlan.SplitOffPast -> {
                    val newBlockId = createShiftedSeries(task, plan.shift, timestamp, allDay)
                    copyShiftedOccurrenceChanges(blockId, newBlockId, plan.shift) { date -> date <= draggedOccurrence }
                    taskOccurrenceChangeDao.softDeleteChangesUpTo(blockId, occurrenceDate, currentTimeMillis())
                    moveSeriesAnchor(task, plan.firstKeptOccurrence)
                    newBlockId
                }
            }
            moveFirstDayDoneStateOntoTaskBlocksWhileSyncLockHeld()
            createdBlockId
        }
        refreshRemindersOf(listOfNotNull(blockId, shiftedBlockId))
    }

    override suspend fun moveFirstDayDoneStateOntoTaskBlocks() =
        withContext(Dispatchers.IO) {
            try {
                if (changesToClearOnTaskFirstDays().isEmpty()) return@withContext
                noteRepository.waitUntilDailyNotesAreInAccount()
                SyncCoordinator.mutex.withLock { moveFirstDayDoneStateOntoTaskBlocksWhileSyncLockHeld(appliesOnlyChangesNewerThanTheBlock = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

    private suspend fun moveFirstDayDoneStateOntoTaskBlocksWhileSyncLockHeld(appliesOnlyChangesNewerThanTheBlock: Boolean = false) {
        val changesToClear = changesToClearOnTaskFirstDays()
        if (changesToClear.isEmpty()) return
        val tasksByBlockId = changesToClear.map { change -> change.blockId }.distinct()
            .mapNotNull { blockId -> calendarTaskDao.getTaskById(blockId) }
            .associateBy { task -> task.blockId }
        val firstDayChanges = changesToClear.filter { change ->
            tasksByBlockId[change.blockId]?.let { task -> isRepeatFirstDay(task, change.occurrenceDate) } == true
        }
        if (firstDayChanges.isEmpty()) return
        val now = currentTimeMillis()
        val changesToApplyByBlockId = firstDayChanges
            .filter { change -> appliesOnlyChangesNewerThanTheBlock || change.isChecked }
            .groupBy { change -> change.blockId }
            .mapValues { (_, changes) -> changes.maxBy { change -> change.updatedAt } }
        val tasksWhoseDoneStateDiffers = changesToApplyByBlockId.values
            .mapNotNull { change -> tasksByBlockId[change.blockId]?.takeIf { task -> task.isChecked != change.isChecked } }
        changeTaskBlocksInTheirNotes(tasksWhoseDoneStateDiffers) { block ->
            val change = changesToApplyByBlockId[block.id]
            val changeApplies = change != null && (!appliesOnlyChangesNewerThanTheBlock || change.updatedAt > block.updatedAt)
            if (block is CheckboxBlock && change != null && changeApplies) {
                val appliedAt = if (appliesOnlyChangesNewerThanTheBlock) change.updatedAt else now
                block.copy(
                    isChecked = change.isChecked,
                    completedAt = if (change.isChecked) change.completedAt ?: appliedAt else null,
                    updatedAt = appliedAt
                )
            } else block
        }
        firstDayChanges.forEach { change -> clearDoneStateOfFirstDayChange(change, now) }
        AutoSyncTrigger.requestSync()
    }

    private suspend fun changesToClearOnTaskFirstDays(): List<TaskOccurrenceChangeEntity> =
        taskOccurrenceChangeDao.getChangesOnRepeatingTaskFirstDays()
            .filter { change -> change.hasDoneState() || !change.hasOverrides() }

    private suspend fun clearDoneStateOfFirstDayChange(change: TaskOccurrenceChangeEntity, now: Long) {
        val cleared = change.copy(isChecked = false, completedAt = null, updatedAt = now)
        taskOccurrenceChangeDao.upsert(if (cleared.hasOverrides()) cleared else cleared.copy(isDeleted = true))
    }

    private fun TaskOccurrenceChangeEntity.hasDoneState(): Boolean = isChecked || completedAt != null

    /** True when the day differs from the other days in more than being done. */
    private fun TaskOccurrenceChangeEntity.hasOverrides(): Boolean =
        isCancelled || overrideTimestamp != null || overrideDurationMinutes != null || overrideText != null ||
            overrideCategoryId != null || overrideUrl != null || overrideDescription != null || overrideLocation != null ||
            overrideIsAllDay != null || overrideAllDayLengthInDays != null || overrideIsAllDayReminderOn != null ||
            overridePersonNoteIds != null || overrideReminderMinutesBefore != null

    private suspend fun keepFirstDayCompletionAsChange(task: CalendarTaskEntity, anchor: LocalDate) {
        if (!task.isChecked) return
        val anchorDateString = anchor.toString()
        val existing = taskOccurrenceChangeDao.getChange(task.blockId, anchorDateString)
        if (existing?.isChecked == true) return
        val now = currentTimeMillis()
        taskOccurrenceChangeDao.upsert(
            (existing ?: TaskOccurrenceChangeEntity(
                blockId = task.blockId,
                occurrenceDate = anchorDateString,
                updatedAt = now
            )).copy(
                isChecked = true,
                completedAt = now,
                updatedAt = now
            )
        )
    }

    private suspend fun moveWholeSeries(
        task: CalendarTaskEntity,
        shift: RecurrenceSeriesShift,
        timestamp: Long,
        allDay: AllDaySpan?
    ): String {
        val newBlockId = createShiftedSeries(task, shift, timestamp, allDay)
        copyShiftedOccurrenceChanges(task.blockId, newBlockId, shift) { true }
        deleteWholeSeries(task)
        return newBlockId
    }

    /** Creates the to-do that carries on a repeating series after a move, and returns its id. */
    private suspend fun createShiftedSeries(
        task: CalendarTaskEntity,
        shift: RecurrenceSeriesShift,
        timestamp: Long,
        allDay: AllDaySpan?
    ): String {
        val shiftedDetails = TaskDetails(
            text = task.text,
            timestamp = timestamp,
            categoryId = task.categoryId,
            durationMinutes = task.durationMinutes,
            url = task.url,
            description = task.description,
            location = task.location,
            locationCoordinates = task.locationCoordinates(),
            allDay = allDay,
            reminderMinutesBefore = reminderMinutesKeptAfterAllDayChange(
                savedMinutesBefore = reminderMinutesBeforeFromColumn(task.reminderMinutesBefore),
                wasAllDay = task.isAllDay,
                isAllDay = allDay != null
            ),
            personNoteIds = task.personNoteIdList()
        )
        return createSplitSeries(task, shiftedDetails, shift.rule, anchor = shift.anchor)
    }

    private suspend fun copyShiftedOccurrenceChanges(
        fromBlockId: String,
        toBlockId: String,
        shift: RecurrenceSeriesShift,
        isIncluded: (LocalDate) -> Boolean
    ) {
        val now = currentTimeMillis()
        val includedChanges = taskOccurrenceChangeDao.getChangesForBlock(fromBlockId)
            .map { change -> change to LocalDate.parse(change.occurrenceDate) }
            .filter { (_, occurrenceDate) -> isIncluded(occurrenceDate) }
        shift.changesWithShiftedOnesFirst(includedChanges) { (_, occurrenceDate) -> occurrenceDate }
            .forEach { (change, occurrenceDate) ->
                taskOccurrenceChangeDao.upsert(
                    change.copy(
                        blockId = toBlockId,
                        occurrenceDate = shift.shiftedOccurrenceDate(occurrenceDate).toString(),
                        overrideTimestamp = change.overrideTimestamp?.let { shift.shiftedOverrideTimestamp(occurrenceDate, it) },
                        updatedAt = now
                    )
                )
            }
        AutoSyncTrigger.requestSync()
    }

    private suspend fun moveChangesToSplitSeries(fromBlockId: String, toBlockId: String, isMoved: (occurrenceDate: String) -> Boolean) {
        val now = currentTimeMillis()
        val movedChanges = taskOccurrenceChangeDao.getChangesForBlock(fromBlockId).filter { change -> isMoved(change.occurrenceDate) }
        if (movedChanges.isEmpty()) return
        taskOccurrenceChangeDao.upsertAll(movedChanges.map { change -> change.copy(blockId = toBlockId, updatedAt = now) })
        taskOccurrenceChangeDao.upsertAll(movedChanges.map { change -> change.copy(isDeleted = true, updatedAt = now) })
    }

    private suspend fun upsertTaskOccurrenceChange(
        blockId: String,
        occurrenceDate: String,
        transform: (TaskOccurrenceChangeEntity) -> TaskOccurrenceChangeEntity
    ) {
        val now = currentTimeMillis()
        val existing = taskOccurrenceChangeDao.getChange(blockId, occurrenceDate)
        val base = existing ?: TaskOccurrenceChangeEntity(
            blockId = blockId,
            occurrenceDate = occurrenceDate,
            updatedAt = now
        )
        taskOccurrenceChangeDao.upsert(transform(base).copy(updatedAt = now))
        AutoSyncTrigger.requestSync()
    }

    private suspend fun deleteWholeSeries(task: CalendarTaskEntity) {
        val blocks = loadOwnerBlocks(task)
        saveOwnerBlocks(task, blocks.map { if (it.id == task.blockId) it.markDeleted() else it })
        taskOccurrenceChangeDao.softDeleteChangesForBlock(task.blockId, currentTimeMillis())
    }

    private suspend fun editEntireSeries(task: CalendarTaskEntity, editedDetails: TaskDetails) {
        val blocks = loadOwnerBlocks(task)
        val now = currentTimeMillis()
        val anchorDate = task.targetDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val timestampOnAnchorDate = anchorDate?.let { RecurrenceEngine.retargetTimestampToDate(editedDetails.timestamp, it) } ?: editedDetails.timestamp
        val updated = blocks.map { block ->
            if (block.id == task.blockId && block is CheckboxBlock) {
                block.withDetails(editedDetails.copy(timestamp = timestampOnAnchorDate), now)
            } else block
        }
        saveOwnerBlocks(task, updated)
    }

    private suspend fun truncateSeriesUntil(task: CalendarTaskEntity, lastKeptOccurrence: LocalDate) {
        val blocks = loadOwnerBlocks(task)
        val now = currentTimeMillis()
        val updated = blocks.map { block ->
            if (block.id == task.blockId && block is CheckboxBlock && block.recurrenceRule != null) {
                block.copy(recurrenceRule = block.recurrenceRule.copy(untilDateString = lastKeptOccurrence.toString()), updatedAt = now)
            } else block
        }
        saveOwnerBlocks(task, updated)
    }

    private suspend fun moveSeriesAnchor(task: CalendarTaskEntity, newAnchor: LocalDate) {
        val blocks = loadOwnerBlocks(task)
        val now = currentTimeMillis()
        val newTimestamp = task.reminderTimestamp?.let { RecurrenceEngine.retargetTimestampToDate(it, newAnchor) }
        val updated = blocks.map { block ->
            if (block.id == task.blockId && block is CheckboxBlock) {
                block.copy(
                    reminderTimestamp = newTimestamp ?: block.reminderTimestamp,
                    isChecked = false,
                    completedAt = null,
                    updatedAt = now
                )
            } else block
        }
        if (task.sourceType == TaskSource.NOTE) {
            saveOwnerBlocks(task, updated)
            return
        }
        val movedBlock = updated.firstOrNull { it.id == task.blockId } ?: return
        saveDailyTaskBlockOnDate(task, blocks, movedBlock, newAnchor.toString())
    }

    /** Starts a new repeating to-do from the anchor day on, with the edited details and the old to-do's priority, and returns its id. */
    private suspend fun createSplitSeries(
        task: CalendarTaskEntity,
        details: TaskDetails,
        rule: RecurrenceRule,
        anchor: LocalDate
    ): String {
        val newBlockId = Uuid.random().toString()
        val now = currentTimeMillis()
        val newBlock = CheckboxBlock(
            id = newBlockId,
            text = details.text,
            reminderTimestamp = RecurrenceEngine.retargetTimestampToDate(details.timestamp, anchor),
            categoryId = details.categoryId,
            durationMinutes = details.durationMinutes,
            url = details.url,
            description = details.description,
            location = details.location,
            locationCoordinates = details.locationCoordinates,
            recurrenceRule = rule,
            allDay = details.allDay,
            reminderMinutesBefore = details.reminderMinutesBefore,
            personNoteIds = details.personNoteIds,
            priorityName = task.priority.name,
            updatedAt = now
        )

        when (task.sourceType) {
            TaskSource.DAILY -> {
                val anchorDateString = anchor.toString()
                val targetBlocks = noteRepository.getDailyNote(anchorDateString)?.blocks ?: emptyList()
                noteRepository.saveDailyNote(anchorDateString, NoteContent(blocks = listOf(newBlock) + targetBlocks))
            }
            TaskSource.NOTE -> {
                val blocks = loadOwnerBlocks(task)
                saveOwnerBlocks(task, blocks + newBlock)
            }
        }
        return newBlockId
    }

    override fun getIncompleteTasksCount(): Flow<Int> = activeSpaceStore.inActiveSpaceAndAccount { calendarTaskDao.getIncompleteTasksCount(it) }

    /** Sets or cancels a to-do's alarm to match what is saved for it. */
    override suspend fun refreshReminder(blockId: String) = refreshRemindersOf(listOf(blockId))

    /** Sets or cancels the alarms of these to-dos, even when the caller is stopped midway. */
    private suspend fun refreshRemindersOf(blockIds: List<String>) =
        withContext(NonCancellable) { taskReminderScheduler.refreshReminders(blockIds) }

    private fun currentTimeMillis(): Long = Clock.System.now().toEpochMilliseconds()
}
