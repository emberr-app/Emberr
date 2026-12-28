// Holds the calendar's items, categories and people, and saves the changes made on the calendar screen.
package com.emberr.presentation.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.room.entity.CalendarEventEntity
import com.emberr.data.local.room.entity.CategoryEntity
import com.emberr.data.local.room.entity.SpaceEntity
import com.emberr.data.local.room.entity.TaskSource
import com.emberr.data.local.room.entity.toPersonNoteIdsColumn
import com.emberr.data.local.room.entity.withRecurrenceRule
import com.emberr.domain.calendar.CalendarItem
import com.emberr.domain.calendar.CalendarItemsSource
import com.emberr.domain.calendar.NewItemDefaultsRepository
import com.emberr.domain.calendar.TaskToEventConverter
import com.emberr.domain.calendar.datesShownOn
import com.emberr.domain.calendar.isBirthday
import com.emberr.domain.calendar.isEvent
import com.emberr.domain.calendar.isTask
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.NewItemDefaults
import com.emberr.domain.model.PlaceCoordinates
import com.emberr.domain.model.RecurrenceEditScope
import com.emberr.domain.model.RecurrenceRule
import com.emberr.domain.model.fittedTo
import com.emberr.domain.model.reminderMinutesKeptAfterAllDayChange
import com.emberr.domain.model.toReminderMinutesColumn
import com.emberr.domain.people.BIRTHDAYS_CATEGORY_ID
import com.emberr.domain.people.BirthdayReminderSettingsRepository
import com.emberr.domain.people.PeopleRepository
import com.emberr.domain.repository.CalendarEventRepository
import com.emberr.domain.repository.CalendarTaskRepository
import com.emberr.domain.repository.NoteRepository
import com.emberr.domain.repository.TaskDetails
import com.emberr.domain.space.SpaceRepository
import com.emberr.domain.util.time.DateTextStyle
import com.emberr.domain.util.time.FirstDayOfWeekPreference
import com.emberr.domain.util.time.formatDate
import com.emberr.domain.util.time.firstDayOfWeekPreferenceNamed
import com.emberr.domain.util.sync.SyncEventBus
import com.emberr.domain.util.system.showNativeToast
import com.emberr.presentation.calendar.itemeditor.ItemEditorState
import com.emberr.presentation.calendar.itemeditor.toItemChanges
import com.emberr.presentation.shared.components.people.PersonOption
import com.emberr.presentation.shared.components.text.loadNoteTitleNames
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar_could_not_create_person
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import java.util.UUID
import kotlin.time.Clock
import kotlin.time.Instant
import org.jetbrains.compose.resources.getString
import emberr.shared.generated.resources.notifications_daily_title
import emberr.shared.generated.resources.calendar_birthdays

/** Everything the calendar saves for an event or to-do after an edit, move or resize. */
data class CalendarItemChanges(
    val dateString: String,
    val timestamp: Long,
    val title: String,
    val categoryId: String?,
    val durationMinutes: Int,
    val url: String?,
    val description: String?,
    val location: String?,
    val locationCoordinates: PlaceCoordinates?,
    val allDay: AllDaySpan?,
    val reminderMinutesBefore: List<Int>?,
    val personNoteIds: List<String>,
    val recurrenceRule: RecurrenceRule?
) {
    fun shiftedByDays(days: Int): CalendarItemChanges = copy(
        dateString = LocalDate.parse(dateString).plus(days, DateTimeUnit.DAY).toString(),
        timestamp = Instant.fromEpochMilliseconds(timestamp)
            .plus(days, DateTimeUnit.DAY, TimeZone.currentSystemDefault())
            .toEpochMilliseconds()
    )
}

/** Loads the calendar's events, to-dos and settings, and saves every change made to them. */
class CalendarViewModel(
    private val repository: NoteRepository,
    private val calendarTaskRepository: CalendarTaskRepository,
    private val calendarEventRepository: CalendarEventRepository,
    private val calendarItemsSource: CalendarItemsSource,
    private val taskToEventConverter: TaskToEventConverter,
    private val settingsManager: SettingsManager,
    private val spaceRepository: SpaceRepository,
    private val peopleRepository: PeopleRepository,
    private val birthdayReminderSettingsRepository: BirthdayReminderSettingsRepository,
    private val newItemDefaultsRepository: NewItemDefaultsRepository
) : ViewModel() {

    val categories: StateFlow<List<CalendarCategory>> = repository.getAllCategories()
        .map { entities -> entities.map { it.toCalendarCategory() } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val viewMode: StateFlow<CalendarViewMode> = settingsManager.calendarViewModeFlow
        .map { stored -> runCatching { CalendarViewMode.valueOf(stored) }.getOrDefault(CalendarViewMode.DAY) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, CalendarViewMode.DAY)

    fun setViewMode(mode: CalendarViewMode) {
        settingsManager.saveCalendarViewMode(mode.name)
    }

    private val _isSidePanelVisible = MutableStateFlow(settingsManager.isCalendarSidePanelVisible())
    val isSidePanelVisible: StateFlow<Boolean> = _isSidePanelVisible.asStateFlow()

    fun toggleSidePanel() {
        val isVisible = !_isSidePanelVisible.value
        _isSidePanelVisible.value = isVisible
        settingsManager.saveCalendarSidePanelVisible(isVisible)
    }

    val hiddenCategoryVisibilityKeys: StateFlow<Set<String>> = settingsManager.hiddenCalendarCategoriesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, settingsManager.getHiddenCalendarCategories())

    val spaces: StateFlow<List<SpaceEntity>> = spaceRepository.observeSpaces()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val people: StateFlow<List<PersonOption>> = peopleRepository.observePeople()
        .map { people -> people.map { person -> PersonOption(id = person.noteId, name = person.title, icon = person.icon, photoPath = person.coverImagePath) } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun createPerson(name: String, onCreated: (personNoteId: String) -> Unit) {
        viewModelScope.launch {
            try {
                onCreated(peopleRepository.createPerson(name))
            } catch (e: Exception) {
                e.printStackTrace()
                showNativeToast(getString(Res.string.calendar_could_not_create_person))
            }
        }
    }

    fun toggleCategoryVisibility(visibilityKey: String) {
        val hiddenKeys = settingsManager.getHiddenCalendarCategories()
        settingsManager.saveHiddenCalendarCategories(
            if (visibilityKey in hiddenKeys) hiddenKeys - visibilityKey else hiddenKeys + visibilityKey
        )
    }

    val firstDayOfWeekPreference: StateFlow<FirstDayOfWeekPreference> = settingsManager.firstDayOfWeekPreferenceFlow
        .map { stored -> firstDayOfWeekPreferenceNamed(stored) }
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            firstDayOfWeekPreferenceNamed(settingsManager.getFirstDayOfWeekPreference())
        )

    fun setFirstDayOfWeekPreference(preference: FirstDayOfWeekPreference) {
        settingsManager.saveFirstDayOfWeekPreference(preference.name)
    }

    val areLocationSuggestionsOn: StateFlow<Boolean> = settingsManager.locationSuggestionsEnabledFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, settingsManager.isLocationSuggestionsEnabled())

    fun setLocationSuggestionsOn(isOn: Boolean) {
        settingsManager.saveLocationSuggestionsEnabled(isOn)
    }

    suspend fun countPastTasksToMark(markAsDone: Boolean): Int? =
        try {
            calendarTaskRepository.countPastTasksToMark(markAsDone)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }

    fun markPastTasks(markAsDone: Boolean) {
        launchLogged { calendarTaskRepository.markPastTasks(markAsDone) }
    }

    val areBirthdayRemindersOn: StateFlow<Boolean> = birthdayReminderSettingsRepository.settings
        .map { settings -> settings.isEnabled }
        .stateIn(viewModelScope, SharingStarted.Eagerly, birthdayReminderSettingsRepository.settings.value.isEnabled)

    fun setBirthdayRemindersOn(isOn: Boolean) {
        launchLogged { birthdayReminderSettingsRepository.saveEnabled(isOn) }
    }

    val birthdayReminderMinuteOfDay: StateFlow<Int> = birthdayReminderSettingsRepository.settings
        .map { settings -> settings.minuteOfDay }
        .stateIn(viewModelScope, SharingStarted.Eagerly, birthdayReminderSettingsRepository.settings.value.minuteOfDay)

    fun setBirthdayReminderTime(hour: Int, minute: Int) {
        launchLogged { birthdayReminderSettingsRepository.saveMinuteOfDay(hour * 60 + minute) }
    }

    /** The reminders and duration new events and to-dos start with. */
    val newItemDefaults: StateFlow<NewItemDefaults> = newItemDefaultsRepository.newItemDefaults

    /** The defaults read from the database, for a new event that opens while the app is still starting. */
    suspend fun loadNewItemDefaults(): NewItemDefaults = newItemDefaultsRepository.loadNewItemDefaults()

    /** Saves the reminders new timed items start with. */
    fun setDefaultTimedReminders(minutesBefore: List<Int>) {
        launchLogged { newItemDefaultsRepository.saveTimedReminders(minutesBefore) }
    }

    /** Saves the reminders new all-day items start with. */
    fun setDefaultAllDayReminders(minutesBefore: List<Int>) {
        launchLogged { newItemDefaultsRepository.saveAllDayReminders(minutesBefore) }
    }

    /** Saves how long new timed items last. */
    fun setDefaultDuration(durationMinutes: Int) {
        launchLogged { newItemDefaultsRepository.saveDuration(durationMinutes) }
    }

    private val todayWhenCalendarOpened = Clock.System.todayIn(TimeZone.currentSystemDefault())
    private val searchQueryState = MutableStateFlow("")
    val searchQuery: StateFlow<String> = searchQueryState.asStateFlow()

    val searchResults: StateFlow<CalendarSearchResults?> = combine(
        searchQueryState,
        calendarItemsSource.observeItemsForSearch(todayWhenCalendarOpened),
        categories
    ) { query, items, currentCategories ->
        if (query.isBlank()) {
            CalendarSearchResults(upcomingItems = emptyList(), pastItems = emptyList())
        } else {
            searchCalendarItems(
                items,
                currentCategories,
                query.trim(),
                todayWhenCalendarOpened,
                getString(Res.string.calendar_birthdays)
            )
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun onSearchQueryChange(query: String) {
        searchQueryState.value = query
    }

    fun addCategory(name: String, colorHex: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.insertOrUpdateCategory(UUID.randomUUID().toString(), name, colorHex)
        }
    }

    fun updateCategory(id: String, name: String, colorHex: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.insertOrUpdateCategory(id, name, colorHex)
        }
    }

    fun deleteCategory(id: String) {
        if (id == BIRTHDAYS_CATEGORY_ID) return
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteCategory(id)
        }
    }

    suspend fun countItemsInCategory(id: String?): Int? =
        try {
            calendarTaskRepository.countTasksInCategory(id) + calendarEventRepository.countEventsInCategory(id)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }

    fun clearItemsInCategory(id: String?) {
        launchLogged { deleteItemsInCategory(id) }
    }

    fun deleteCategoryAndItems(id: String) {
        if (id == BIRTHDAYS_CATEGORY_ID) return
        launchLogged {
            deleteItemsInCategory(id)
            repository.deleteCategory(id)
        }
    }

    private suspend fun deleteItemsInCategory(id: String?) {
        calendarTaskRepository.clearTasksInCategory(id)
        calendarEventRepository.clearEventsInCategory(id)
    }

    suspend fun countTasksToConvertInCategory(id: String): Int? =
        try {
            calendarTaskRepository.countTasksInCategory(id)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }

    fun convertTasksInCategoryToEvents(id: String) {
        launchLogged { taskToEventConverter.convertTasksInCategory(id) }
    }

    fun convertTaskToEvent(task: CalendarItem, onConverted: () -> Unit) {
        if (!task.isTask) return
        launchLogged { if (taskToEventConverter.convertTask(task.id)) onConverted() }
    }

    fun itemsForDate(dateString: String): Flow<List<CalendarItem>> {
        val date = LocalDate.parse(dateString)
        return calendarItemsSource.observeShownItemsInRange(date, date)
    }

    fun itemsInRange(startDate: LocalDate, endDate: LocalDate): Flow<List<CalendarItem>> =
        calendarItemsSource.observeShownItemsInRange(startDate, endDate)

    fun timeGridItemsForDate(date: LocalDate): Flow<List<CalendarItem>> =
        itemsInRange(date.minus(1, DateTimeUnit.DAY), date).map { items ->
            items.filter { item -> date in item.datesShownOn() || item.continuesInto(date) }
        }

    fun itemsForMonth(yearMonth: String): Flow<List<CalendarItem>> {
        val firstOfMonth = LocalDate.parse("$yearMonth-01")
        val lastOfMonth = firstOfMonth.plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY)
        return calendarItemsSource.observeShownItemsInRange(firstOfMonth, lastOfMonth)
    }

    fun itemWithId(itemId: String, shownDateString: String? = null): Flow<CalendarItem?> =
        calendarItemsSource.observeItem(itemId, shownDateString)

    suspend fun sourceNoteTitle(item: CalendarItem): String? {
        if (!item.isTask) return null
        val noteId = item.taskNoteId ?: return null
        val note = runCatching { repository.getNoteById(noteId) }.getOrNull() ?: return null
        if (item.taskSource == TaskSource.DAILY) {
            val dailyDate = note.dateString?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
            return getString(Res.string.notifications_daily_title, formatDate(dailyDate, DateTextStyle.SHORT_MONTH_DAY_YEAR))
        }
        return loadNoteTitleNames().shown(note.title.trim())
    }

    /** Checks or unchecks a to-do, or one day of a repeating to-do, in its note. */
    fun setTaskDone(task: CalendarItem, isDone: Boolean) {
        if (!task.isTask) return
        launchLogged {
            if (task.recurrenceRule != null) {
                calendarTaskRepository.upsertOccurrenceCompletion(task.id, task.occurrenceDateString, isDone)
            } else {
                calendarTaskRepository.toggleTaskCompletion(task.id, isDone)
                announceTaskNoteChanged(task)
            }
        }
    }

    /** How many open subtasks the to-do has in its note, or 0 when they can't be read. */
    suspend fun countOpenSubtasks(task: CalendarItem): Int {
        if (!task.isTask || task.recurrenceRule != null) return 0
        return try {
            calendarTaskRepository.countOpenSubtasks(task.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
            0
        }
    }

    /** Checks a to-do and every open subtask inside it in its note. */
    fun checkTaskWithSubtasks(task: CalendarItem) {
        if (!task.isTask || task.recurrenceRule != null) return
        launchLogged {
            calendarTaskRepository.checkTaskWithSubtasks(task.id)
            announceTaskNoteChanged(task)
        }
    }

    /** Marks a to-do in progress or not started in its note; repeating to-dos can't be marked. */
    fun setTaskInProgress(task: CalendarItem, isInProgress: Boolean) {
        if (!task.isTask || task.recurrenceRule != null) return
        launchLogged {
            calendarTaskRepository.setTaskInProgress(task.id, isInProgress)
            announceTaskNoteChanged(task)
        }
    }

    /** Tells an open note or daily page that holds the to-do to reload it. */
    private suspend fun announceTaskNoteChanged(task: CalendarItem) {
        val changedEntityId = if (task.taskSource == TaskSource.NOTE) task.taskNoteId else task.dateString
        changedEntityId?.let { SyncEventBus.emitSyncCompleted(it) }
    }

    fun saveFromEditor(state: ItemEditorState) {
        saveChanges(state.original, state.toItemChanges(), state.editScope)
    }

    private fun saveChanges(original: CalendarItem?, changes: CalendarItemChanges, editScope: RecurrenceEditScope) {
        when {
            original == null || original.isEvent -> saveEvent(original, changes, editScope)
            original.isTask -> saveTask(original, changes, editScope)
        }
    }

    private fun saveEvent(original: CalendarItem?, changes: CalendarItemChanges, editScope: RecurrenceEditScope) {
        launchLogged {
            when {
                original == null -> calendarEventRepository.createEvent(eventEntityFrom(UUID.randomUUID().toString(), changes))
                original.recurrenceRule != null && editScope != RecurrenceEditScope.ALL_OCCURRENCES ->
                    calendarEventRepository.applyScopedEdit(
                        eventId = original.id,
                        occurrenceDate = original.occurrenceDateString,
                        scope = editScope,
                        editedEvent = eventEntityFrom(original.id, changes)
                    )
                else -> updateWholeEvent(original, changes)
            }
        }
    }

    private suspend fun updateWholeEvent(original: CalendarItem, changes: CalendarItemChanges) {
        val savedEvent = calendarEventRepository.getEvent(original.id) ?: return
        val daysFromShownDateToSeriesStart = if (original.recurrenceRule == null) {
            0
        } else {
            LocalDate.parse(original.dateString).daysUntil(LocalDate.parse(savedEvent.startDate))
        }
        val seriesChanges = changes.shiftedByDays(daysFromShownDateToSeriesStart)
        calendarEventRepository.updateEvent(eventEntityFrom(savedEvent.eventId, seriesChanges).copy(createdAt = savedEvent.createdAt))
    }

    /** The event row for these changes. */
    private fun eventEntityFrom(eventId: String, changes: CalendarItemChanges): CalendarEventEntity {
        val startDate = LocalDate.parse(changes.dateString)
        return CalendarEventEntity(
            eventId = eventId,
            title = changes.title,
            startDate = changes.dateString,
            startTimestamp = changes.timestamp,
            durationMinutes = changes.durationMinutes,
            isAllDay = changes.allDay != null,
            allDayLengthInDays = changes.allDay?.lengthInDays ?: 1,
            isAllDayReminderOn = changes.allDay?.isReminderOn ?: true,
            reminderMinutesBefore = changes.reminderMinutesBefore.toReminderMinutesColumn(),
            categoryId = changes.categoryId,
            location = changes.location,
            locationLatitude = changes.locationCoordinates?.latitude,
            locationLongitude = changes.locationCoordinates?.longitude,
            url = changes.url,
            description = changes.description,
            personNoteIds = changes.personNoteIds.toPersonNoteIdsColumn(),
            createdAt = 0L,
            updatedAt = 0L
        ).withRecurrenceRule(changes.recurrenceRule?.fittedTo(startDate))
    }

    private fun saveTask(original: CalendarItem, changes: CalendarItemChanges, editScope: RecurrenceEditScope) {
        launchLogged {
            if (original.recurrenceRule != null && editScope != RecurrenceEditScope.ALL_OCCURRENCES) {
                applyScopedTaskEdit(original, changes, editScope)
            } else {
                saveWholeTask(original, changes)
            }
        }
    }

    private suspend fun applyScopedTaskEdit(task: CalendarItem, changes: CalendarItemChanges, editScope: RecurrenceEditScope) {
        calendarTaskRepository.applyScopedEdit(
            blockId = task.id,
            occurrenceDate = task.occurrenceDateString,
            scope = editScope,
            editedDetails = changes.toTaskDetails()
        )
        SyncEventBus.emitSyncCompleted(task.dateString)
    }

    private suspend fun saveWholeTask(original: CalendarItem, changes: CalendarItemChanges) {
        val savedTask = calendarTaskRepository.getTask(original.id) ?: return
        val seriesStartDate = savedTask.targetDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val daysFromShownDateToSeriesStart = if (original.recurrenceRule == null || seriesStartDate == null) {
            0
        } else {
            LocalDate.parse(original.dateString).daysUntil(seriesStartDate)
        }
        val seriesChanges = changes.shiftedByDays(daysFromShownDateToSeriesStart)
        calendarTaskRepository.saveTask(
            blockId = original.id,
            dateString = seriesChanges.dateString,
            details = seriesChanges.toTaskDetails(),
            recurrenceRule = seriesChanges.recurrenceRule?.fittedTo(LocalDate.parse(seriesChanges.dateString))
        )
    }

    fun resizeItem(
        item: CalendarItem,
        newTimeRange: ItemTimeRange,
        editScope: RecurrenceEditScope = RecurrenceEditScope.ALL_OCCURRENCES,
        allDay: AllDaySpan? = item.allDay
    ) {
        if (item.isBirthday) return
        val changes = item.toChanges(
            dateString = item.dateString,
            timestamp = timestampOnDate(item.dateString, newTimeRange.startMinuteOfDay),
            durationMinutes = newTimeRange.durationMinutes,
            allDay = allDay
        )
        if (item.isTask && item.recurrenceRule != null) {
            launchLogged { applyScopedTaskEdit(item, changes, editScope) }
        } else {
            saveChanges(item, changes, editScope)
        }
    }

    fun moveItem(
        item: CalendarItem,
        targetDateString: String,
        newTimeRange: ItemTimeRange,
        editScope: RecurrenceEditScope = RecurrenceEditScope.ALL_OCCURRENCES,
        allDay: AllDaySpan? = item.allDay
    ) {
        if (item.isBirthday) return
        if (targetDateString == item.dateString) {
            resizeItem(item, newTimeRange, editScope, allDay)
            return
        }
        val timestamp = timestampOnDate(targetDateString, newTimeRange.startMinuteOfDay)
        if (item.recurrenceRule == null) {
            val changes = item.toChanges(targetDateString, timestamp, newTimeRange.durationMinutes, allDay)
            saveChanges(item, changes, RecurrenceEditScope.ALL_OCCURRENCES)
            return
        }
        val seriesTargetDateString = seriesTargetDateFor(item, targetDateString, editScope)
        launchLogged {
            if (item.isEvent) {
                calendarEventRepository.applyScopedMove(item.id, item.occurrenceDateString, seriesTargetDateString, editScope, timestamp, allDay)
            } else {
                calendarTaskRepository.applyScopedMove(
                    blockId = item.id,
                    occurrenceDate = item.occurrenceDateString,
                    targetDate = seriesTargetDateString,
                    scope = editScope,
                    timestamp = timestamp,
                    allDay = allDay
                )
                SyncEventBus.emitSyncCompleted(item.dateString)
                SyncEventBus.emitSyncCompleted(targetDateString)
            }
        }
    }

    private fun seriesTargetDateFor(item: CalendarItem, targetDateString: String, editScope: RecurrenceEditScope): String {
        if (editScope == RecurrenceEditScope.THIS_OCCURRENCE) return targetDateString
        val daysDragged = LocalDate.parse(item.dateString).daysUntil(LocalDate.parse(targetDateString))
        return LocalDate.parse(item.occurrenceDateString).plus(daysDragged, DateTimeUnit.DAY).toString()
    }

    fun changeAllDaySpan(
        item: CalendarItem,
        newStartDate: LocalDate,
        newLengthInDays: Int,
        editScope: RecurrenceEditScope = RecurrenceEditScope.ALL_OCCURRENCES
    ) {
        if (item.isBirthday) return
        val allDay = item.allDay ?: return
        moveItem(item, newStartDate.toString(), item.timeRange(), editScope, allDay.copy(lengthInDays = newLengthInDays))
    }

    fun deleteItems(items: List<CalendarItem>, deletesWholeSeries: Boolean) {
        val deletableItems = items.filterNot { it.isBirthday }
        if (deletableItems.isEmpty()) return
        launchLogged {
            val (events, tasks) = deletableItems.partition { item -> item.isEvent }
            deleteEvents(events, deletesWholeSeries)
            deleteTasks(tasks, deletesWholeSeries)
        }
    }

    private suspend fun deleteEvents(events: List<CalendarItem>, deletesWholeSeries: Boolean) {
        val (singleDays, wholeEvents) = events.partition { event -> event.recurrenceRule != null && !deletesWholeSeries }
        singleDays.forEach { event ->
            calendarEventRepository.applyScopedDelete(event.id, event.occurrenceDateString, RecurrenceEditScope.THIS_OCCURRENCE)
        }
        wholeEvents.map { event -> event.id }.distinct().forEach { eventId -> calendarEventRepository.deleteEvent(eventId) }
    }

    private suspend fun deleteTasks(tasks: List<CalendarItem>, deletesWholeSeries: Boolean) {
        if (tasks.isEmpty()) return
        val (singleDays, wholeTasks) = tasks.partition { task -> task.recurrenceRule != null && !deletesWholeSeries }
        singleDays.forEach { task ->
            calendarTaskRepository.applyScopedDelete(task.id, task.occurrenceDateString, RecurrenceEditScope.THIS_OCCURRENCE)
        }
        calendarTaskRepository.deleteTaskBlocks(wholeTasks.map { it.id }.toSet())
        tasks.flatMap { task -> listOfNotNull(task.dateString, task.taskNoteId) }.distinct().forEach { SyncEventBus.emitSyncCompleted(it) }
    }

    fun deleteItem(item: CalendarItem, editScope: RecurrenceEditScope = RecurrenceEditScope.ALL_OCCURRENCES) {
        if (item.isBirthday) return
        launchLogged { if (item.isEvent) deleteEvent(item, editScope) else deleteTask(item, editScope) }
    }

    private suspend fun deleteEvent(event: CalendarItem, editScope: RecurrenceEditScope) {
        if (event.recurrenceRule != null) {
            calendarEventRepository.applyScopedDelete(event.id, event.occurrenceDateString, editScope)
        } else {
            calendarEventRepository.deleteEvent(event.id)
        }
    }

    private suspend fun deleteTask(task: CalendarItem, editScope: RecurrenceEditScope) {
        if (task.recurrenceRule != null) {
            calendarTaskRepository.applyScopedDelete(task.id, task.occurrenceDateString, editScope)
            SyncEventBus.emitSyncCompleted(task.dateString)
            return
        }
        calendarTaskRepository.deleteTaskBlocks(setOf(task.id))
        if (task.taskSource == TaskSource.DAILY) SyncEventBus.emitBlockRemoved(task.id, task.dateString)
    }

    private fun launchLogged(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}

/** These changes as the to-do store takes them. */
private fun CalendarItemChanges.toTaskDetails(): TaskDetails =
    TaskDetails(
        text = title,
        timestamp = timestamp,
        categoryId = categoryId,
        durationMinutes = durationMinutes,
        url = url,
        description = description,
        location = location,
        locationCoordinates = locationCoordinates,
        allDay = allDay,
        reminderMinutesBefore = reminderMinutesBefore,
        personNoteIds = personNoteIds
    )

/** This item with a different date, time, length or all-day state and everything else kept. */
private fun CalendarItem.toChanges(dateString: String, timestamp: Long, durationMinutes: Int, allDay: AllDaySpan?): CalendarItemChanges =
    CalendarItemChanges(
        dateString = dateString,
        timestamp = timestamp,
        title = title,
        categoryId = categoryId,
        durationMinutes = durationMinutes,
        url = url,
        description = description,
        location = location,
        locationCoordinates = locationCoordinates,
        allDay = allDay,
        reminderMinutesBefore = reminderMinutesKeptAfterAllDayChange(
            savedMinutesBefore = reminderMinutesBefore,
            wasAllDay = this.allDay != null,
            isAllDay = allDay != null
        ),
        personNoteIds = personNoteIds,
        recurrenceRule = recurrenceRule
    )

internal fun CategoryEntity.toCalendarCategory() = CalendarCategory(
    id = categoryId,
    name = name,
    colorHex = colorHex
)

// UriHandler.openUri requires an absolute URI with a scheme - users typically type
// "example.com" rather than "https://example.com", so default a missing scheme to https
// instead of letting the link silently fail to open when tapped in the read view.
internal fun normalizeItemUrl(raw: String): String =
    if (raw.contains("://")) raw else "https://$raw"
