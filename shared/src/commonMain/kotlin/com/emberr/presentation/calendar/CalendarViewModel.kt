package com.emberr.presentation.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.room.entity.CalendarTaskEntity
import com.emberr.data.local.room.entity.CategoryEntity
import com.emberr.data.local.room.entity.SpaceEntity
import com.emberr.data.local.room.entity.TaskSource
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.NoteContent
import com.emberr.domain.model.PlaceCoordinates
import com.emberr.domain.model.RecurrenceEditScope
import com.emberr.domain.model.RecurrenceRule
import com.emberr.domain.model.fittedTo
import com.emberr.domain.model.markDeleted
import com.emberr.domain.reminders.scheduleEventReminder
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.people.BIRTHDAYS_CATEGORY_ID
import com.emberr.domain.people.PeopleRepository
import com.emberr.domain.people.birthdaysInRange
import com.emberr.domain.repository.NoteRepository
import com.emberr.domain.space.SpaceRepository
import com.emberr.domain.util.time.FirstDayOfWeekPreference
import com.emberr.domain.util.time.firstDayOfWeekPreferenceNamed
import com.emberr.domain.util.sync.SyncCoordinator
import com.emberr.domain.util.sync.SyncEventBus
import com.emberr.domain.util.system.showNativeToast
import com.emberr.domain.reminders.ReminderScheduler
import com.emberr.presentation.shared.components.PersonOption
import com.emberr.presentation.shared.components.loadNoteTitleNames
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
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
import emberr.shared.generated.resources.notifications_task_reminder
import emberr.shared.generated.resources.notifications_unfinished_task
import emberr.shared.generated.resources.notifications_daily_title
import emberr.shared.generated.resources.calendar_birthdays

class CalendarViewModel(
    private val repository: NoteRepository,
    private val reminderScheduler: ReminderScheduler,
    private val settingsManager: SettingsManager,
    private val spaceRepository: SpaceRepository,
    private val peopleRepository: PeopleRepository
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

    private val categoryVisibility: Flow<CalendarCategoryVisibility> = combine(
        hiddenCategoryVisibilityKeys,
        repository.getAllCategories()
    ) { hiddenKeys, categoryEntities ->
        CalendarCategoryVisibility(
            hiddenVisibilityKeys = hiddenKeys,
            existingCategoryIds = categoryEntities.map { it.categoryId }.toSet()
        )
    }.shareIn(viewModelScope, SharingStarted.Eagerly, replay = 1)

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

    suspend fun countPastEventsToMark(markAsDone: Boolean): Int? =
        try {
            repository.countPastEventsToMark(markAsDone)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }

    fun markPastEvents(markAsDone: Boolean) {
        viewModelScope.launch {
            try {
                repository.markPastEvents(markAsDone)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    val areBirthdayRemindersOn: StateFlow<Boolean> = settingsManager.birthdayRemindersEnabledFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, settingsManager.isBirthdayRemindersEnabled())

    fun setBirthdayRemindersOn(isOn: Boolean) {
        settingsManager.saveBirthdayRemindersEnabled(isOn)
    }

    val birthdayReminderMinuteOfDay: StateFlow<Int> = settingsManager.birthdayReminderMinuteOfDayFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, settingsManager.getBirthdayReminderMinuteOfDay())

    fun setBirthdayReminderTime(hour: Int, minute: Int) {
        settingsManager.saveBirthdayReminderMinuteOfDay(hour * 60 + minute)
    }

    private val todayWhenCalendarOpened = Clock.System.todayIn(TimeZone.currentSystemDefault())
    private val searchQueryState = MutableStateFlow("")
    val searchQuery: StateFlow<String> = searchQueryState.asStateFlow()

    private val peopleWithDetails = peopleRepository.observePeopleWithDetails()
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    val searchResults: StateFlow<CalendarSearchResults?> = combine(
        searchQueryState,
        repository.getCalendarTasksForSearch(todayWhenCalendarOpened)
            .map { tasks -> tasks.mapNotNull { it.toCalendarEvent() } },
        peopleWithDetails
            .map { people -> nextBirthdayEvents(people, todayWhenCalendarOpened) },
        categories
    ) { query, events, birthdayEvents, currentCategories ->
        if (query.isBlank()) {
            CalendarSearchResults(upcomingEvents = emptyList(), pastEvents = emptyList())
        } else {
            searchCalendarEvents(
                events + birthdayEvents,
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

    suspend fun countEventsInCategory(id: String?): Int? =
        try {
            repository.countEventsInCategory(id)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }

    fun clearEventsInCategory(id: String?) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                repository.clearEventsInCategory(id).forEach { blockId -> reminderScheduler.cancel(blockId) }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun deleteCategoryAndEvents(id: String) {
        if (id == BIRTHDAYS_CATEGORY_ID) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                repository.deleteCategoryAndEvents(id).forEach { blockId -> reminderScheduler.cancel(blockId) }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun shownEventsWithBirthdays(
        tasks: Flow<List<CalendarTaskEntity>>,
        firstDate: LocalDate,
        lastDate: LocalDate
    ): Flow<List<CalendarEvent>> =
        combine(tasks, categoryVisibility, peopleWithDetails) { taskRows, visibility, people ->
            val events = taskRows.filter { task -> visibility.isEventShown(task) }.mapNotNull { it.toCalendarEvent() }
            if (!visibility.areBirthdaysShown) return@combine events
            events + birthdaysInRange(people, firstDate, lastDate).map { birthday -> birthday.toCalendarEvent() }
        }

    fun eventsForDate(dateString: String): Flow<List<CalendarEvent>> {
        val date = LocalDate.parse(dateString)
        return shownEventsWithBirthdays(repository.getCalendarTasksForDate(dateString), date, date)
    }
    fun eventsInRange(startDate: LocalDate, endDate: LocalDate): Flow<List<CalendarEvent>> =
        shownEventsWithBirthdays(repository.getCalendarTasksInRange(startDate.toString(), endDate.toString()), startDate, endDate)
    fun timeGridEventsForDate(date: LocalDate): Flow<List<CalendarEvent>> =
        eventsInRange(date.minus(1, DateTimeUnit.DAY), date).map { events ->
            events.filter { event -> date in event.datesShownOn() || event.continuesInto(date) }
        }
    fun eventsForMonth(yearMonth: String): Flow<List<CalendarEvent>> {
        val firstOfMonth = LocalDate.parse("$yearMonth-01")
        val lastOfMonth = firstOfMonth.plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY)
        return shownEventsWithBirthdays(repository.getCalendarTasksForMonth(yearMonth), firstOfMonth, lastOfMonth)
    }

    suspend fun sourceNoteTitle(event: CalendarEvent): String? {
        if (event.sourceType != TaskSource.NOTE) return null
        val note = runCatching { repository.getNoteById(event.noteId) }.getOrNull() ?: return null
        return loadNoteTitleNames().shown(note.title.trim())
    }

    // Used by the checkbox row's three-dot menu (Daily/Note screens) to look up the CalendarEvent
    // for a tapped blockId. When occurrenceDate is known (the checkbox is a virtual recurring
    // occurrence materialized on some day other than the series' anchor), it's resolved through the
    // same expansion getCalendarTasksForDate uses so per-occurrence overrides/completion apply -
    // otherwise it falls back to the base (anchor) row.
    fun eventForBlock(blockId: String, occurrenceDate: String? = null): Flow<CalendarEvent?> {
        val source = occurrenceDate?.let { repository.getCalendarTasksForDate(it) } ?: repository.getAllTasksFlow()
        return source.map { tasks -> tasks.firstOrNull { it.blockId == blockId }?.toCalendarEvent() }
    }

    // Events ARE checkboxes: creating/rescheduling one means writing a CheckboxBlock into that
    // day's note content (which re-derives the CalendarTaskEntity row as a side effect, see
    // NoteRepositoryImpl.syncCalendarTasks) - there is no separate "event" storage to keep in sync.
    fun saveEvent(
        original: CalendarEvent?,
        dateString: String,
        timestamp: Long,
        name: String,
        categoryId: String?,
        durationMinutes: Int,
        url: String?,
        description: String?,
        location: String?,
        locationCoordinates: PlaceCoordinates?,
        allDay: AllDaySpan?,
        personNoteIds: List<String>,
        recurrenceRule: RecurrenceRule? = null,
        editScope: RecurrenceEditScope = RecurrenceEditScope.ALL_EVENTS
    ) {
        if (original?.isBirthday == true) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val normalizedUrl = url?.trim()?.takeIf { it.isNotEmpty() }?.let(::normalizeEventUrl)
                val normalizedDescription = description?.trim()?.takeIf { it.isNotEmpty() }
                val normalizedLocation = location?.trim()?.takeIf { it.isNotEmpty() }
                val normalizedLocationCoordinates = locationCoordinates?.takeIf { normalizedLocation != null }
                val fittedRecurrenceRule = recurrenceRule?.fittedTo(LocalDate.parse(dateString))

                // A scoped edit ("this event" / "all future events" / "all past events") on an
                // already-recurring event needs series-splitting logic that lives in the
                // repository - the date is fixed to the acted-on occurrence in every scope but
                // ALL_EVENTS, since single-occurrence edits can't move a date (see plan).
                if (original != null && original.recurrenceRule != null && editScope != RecurrenceEditScope.ALL_EVENTS) {
                    repository.applyRecurrenceScopedEdit(
                        blockId = original.blockId,
                        occurrenceDate = original.occurrenceDateString,
                        scope = editScope,
                        text = name,
                        timestamp = timestamp,
                        categoryId = categoryId,
                        durationMinutes = durationMinutes,
                        url = normalizedUrl,
                        description = normalizedDescription,
                        location = normalizedLocation,
                        locationCoordinates = normalizedLocationCoordinates,
                        allDay = allDay,
                        personNoteIds = personNoteIds
                    )
                    SyncEventBus.emitSyncCompleted(original.dateString)
                    return@launch
                }

                if (original != null && original.recurrenceRule != null) {
                    val seriesStartDateString = repository.getAllTasksFlow().first()
                        .firstOrNull { it.blockId == original.blockId }?.targetDate
                    if (seriesStartDateString != null && seriesStartDateString != original.dateString) {
                        val daysFromOccurrenceToSeriesStart =
                            LocalDate.parse(original.dateString).daysUntil(LocalDate.parse(seriesStartDateString))
                        saveEvent(
                            original = original.copy(dateString = seriesStartDateString, occurrenceDateString = seriesStartDateString),
                            dateString = LocalDate.parse(dateString)
                                .plus(daysFromOccurrenceToSeriesStart, DateTimeUnit.DAY).toString(),
                            timestamp = Instant.fromEpochMilliseconds(timestamp)
                                .plus(daysFromOccurrenceToSeriesStart, DateTimeUnit.DAY, TimeZone.currentSystemDefault())
                                .toEpochMilliseconds(),
                            name = name,
                            categoryId = categoryId,
                            durationMinutes = durationMinutes,
                            url = url,
                            description = description,
                            location = location,
                            locationCoordinates = locationCoordinates,
                            allDay = allDay,
                            personNoteIds = personNoteIds,
                            recurrenceRule = recurrenceRule,
                            editScope = editScope
                        )
                        return@launch
                    }
                }

                val blockId = original?.blockId ?: UUID.randomUUID().toString()
                val now = System.currentTimeMillis()

                if (original != null && original.sourceType == TaskSource.NOTE) {
                    var notificationTitle = getString(Res.string.notifications_task_reminder)
                    SyncCoordinator.mutex.withLock {
                        val meta = repository.getNoteById(original.noteId) ?: return@withLock
                        val content = repository.getNoteContent(original.noteId) ?: return@withLock
                        val baseBlock = content.blocks.firstOrNull { it.id == blockId } as? CheckboxBlock
                            ?: CheckboxBlock(id = blockId, updatedAt = now)
                        val updatedBlock = baseBlock.copy(
                            text = name,
                            reminderTimestamp = timestamp,
                            categoryId = categoryId,
                            durationMinutes = durationMinutes,
                            url = normalizedUrl,
                            description = normalizedDescription,
                            location = normalizedLocation,
                            locationCoordinates = normalizedLocationCoordinates,
                            recurrenceRule = fittedRecurrenceRule,
                            allDay = allDay,
                            personNoteIds = personNoteIds,
                            updatedAt = now
                        )
                        val updatedBlocks = content.blocks.map { if (it.id == blockId) updatedBlock else it }
                        repository.saveNote(meta.copy(updatedAt = now), NoteContent(blocks = updatedBlocks))
                        notificationTitle = meta.title.ifBlank { getString(Res.string.notifications_task_reminder) }
                    }
                    SyncEventBus.emitSyncCompleted(original.noteId)
                    reminderScheduler.scheduleEventReminder(
                        blockId, notificationTitle, name.ifBlank { getString(Res.string.notifications_unfinished_task) }, timestamp, allDay, fittedRecurrenceRule
                    )
                    return@launch
                }

                var baseBlock = CheckboxBlock(id = blockId, updatedAt = now)
                var oldBlocks: List<NoteBlock> = emptyList()
                if (original != null) {
                    oldBlocks = repository.getDailyNote(original.dateString)?.blocks ?: emptyList()
                    (oldBlocks.firstOrNull { it.id == blockId } as? CheckboxBlock)?.let { baseBlock = it }
                }

                val updatedBlock = baseBlock.copy(
                    text = name,
                    reminderTimestamp = timestamp,
                    categoryId = categoryId,
                    durationMinutes = durationMinutes,
                    url = normalizedUrl,
                    description = normalizedDescription,
                    location = normalizedLocation,
                    locationCoordinates = normalizedLocationCoordinates,
                    recurrenceRule = fittedRecurrenceRule,
                    allDay = allDay,
                    personNoteIds = personNoteIds,
                    updatedAt = now
                )

                SyncCoordinator.mutex.withLock {
                    val targetBlocks = repository.getDailyNote(dateString)?.blocks ?: emptyList()
                    val newBlocks = if (targetBlocks.any { it.id == blockId }) {
                        targetBlocks.map { if (it.id == blockId) updatedBlock else it }
                    } else {
                        listOf(updatedBlock) + targetBlocks
                    }
                    repository.saveDailyNote(dateString, NoteContent(blocks = newBlocks))

                    if (original != null && original.dateString != dateString) {
                        repository.saveDailyNote(
                            original.dateString,
                            NoteContent(blocks = oldBlocks.map { if (it.id == blockId) it.markDeleted() else it })
                        )
                    }
                }

                SyncEventBus.emitBlockMoved(
                    blockId = blockId,
                    fromDateString = original?.dateString?.takeIf { it != dateString },
                    toDateString = dateString
                )

                reminderScheduler.scheduleEventReminder(
                    blockId = blockId,
                    noteTitle = getString(Res.string.notifications_daily_title, dateString),
                    text = name.ifBlank { getString(Res.string.notifications_unfinished_task) },
                    timestamp = timestamp,
                    allDay = allDay,
                    recurrenceRule = fittedRecurrenceRule
                )
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun resizeEvent(
        event: CalendarEvent,
        newTimeRange: EventTimeRange,
        editScope: RecurrenceEditScope = RecurrenceEditScope.ALL_EVENTS,
        allDay: AllDaySpan? = event.allDay
    ) {
        if (event.isBirthday) return
        val newTimestamp = timestampOnDate(event.dateString, newTimeRange.startMinuteOfDay)
        if (event.recurrenceRule == null) {
            saveEvent(
                original = event,
                dateString = event.dateString,
                timestamp = newTimestamp,
                name = event.text,
                categoryId = event.categoryId,
                durationMinutes = newTimeRange.durationMinutes,
                url = event.url,
                description = event.description,
                location = event.location,
                locationCoordinates = event.locationCoordinates,
                allDay = allDay,
                personNoteIds = event.personNoteIds
            )
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                repository.applyRecurrenceScopedEdit(
                    blockId = event.blockId,
                    occurrenceDate = event.occurrenceDateString,
                    scope = editScope,
                    text = event.text,
                    timestamp = newTimestamp,
                    categoryId = event.categoryId,
                    durationMinutes = newTimeRange.durationMinutes,
                    url = event.url,
                    description = event.description,
                    location = event.location,
                    locationCoordinates = event.locationCoordinates,
                    allDay = allDay,
                    personNoteIds = event.personNoteIds
                )
                SyncEventBus.emitSyncCompleted(event.dateString)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun moveEvent(
        event: CalendarEvent,
        targetDateString: String,
        newTimeRange: EventTimeRange,
        editScope: RecurrenceEditScope = RecurrenceEditScope.ALL_EVENTS,
        allDay: AllDaySpan? = event.allDay
    ) {
        if (event.isBirthday) return
        if (targetDateString == event.dateString) {
            resizeEvent(event, newTimeRange, editScope, allDay)
            return
        }
        if (event.recurrenceRule != null) {
            val daysDragged = LocalDate.parse(event.dateString).daysUntil(LocalDate.parse(targetDateString))
            val seriesTargetDateString = if (editScope == RecurrenceEditScope.THIS_EVENT) {
                targetDateString
            } else {
                LocalDate.parse(event.occurrenceDateString).plus(daysDragged, DateTimeUnit.DAY).toString()
            }
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    repository.applyRecurrenceScopedMove(
                        blockId = event.blockId,
                        occurrenceDate = event.occurrenceDateString,
                        targetDate = seriesTargetDateString,
                        scope = editScope,
                        timestamp = timestampOnDate(targetDateString, newTimeRange.startMinuteOfDay),
                        allDay = allDay
                    )
                    SyncEventBus.emitSyncCompleted(event.dateString)
                    SyncEventBus.emitSyncCompleted(targetDateString)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
            return
        }
        saveEvent(
            original = event,
            dateString = targetDateString,
            timestamp = timestampOnDate(targetDateString, newTimeRange.startMinuteOfDay),
            name = event.text,
            categoryId = event.categoryId,
            durationMinutes = newTimeRange.durationMinutes,
            url = event.url,
            description = event.description,
            location = event.location,
            locationCoordinates = event.locationCoordinates,
            allDay = allDay,
            personNoteIds = event.personNoteIds
        )
    }

    fun changeAllDaySpan(
        event: CalendarEvent,
        newStartDate: LocalDate,
        newLengthInDays: Int,
        editScope: RecurrenceEditScope = RecurrenceEditScope.ALL_EVENTS
    ) {
        if (event.isBirthday) return
        val allDay = event.allDay ?: return
        moveEvent(event, newStartDate.toString(), event.timeRange(), editScope, allDay.copy(lengthInDays = newLengthInDays))
    }

    fun deleteEvents(events: List<CalendarEvent>, deletesWholeSeries: Boolean) {
        val deletableEvents = events.filterNot { it.isBirthday }
        if (deletableEvents.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val (singleDays, wholeEvents) = deletableEvents.partition { event -> event.recurrenceRule != null && !deletesWholeSeries }
                singleDays.forEach { event ->
                    repository.applyRecurrenceScopedDelete(event.blockId, event.occurrenceDateString, RecurrenceEditScope.THIS_EVENT)
                    reminderScheduler.cancel(event.blockId)
                }
                repository.deleteEventBlocks(wholeEvents.map { it.blockId }.toSet()).forEach { blockId -> reminderScheduler.cancel(blockId) }
                deletableEvents.flatMap { event -> listOf(event.dateString, event.noteId) }.distinct().forEach { SyncEventBus.emitSyncCompleted(it) }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun deleteEvent(event: CalendarEvent, editScope: RecurrenceEditScope = RecurrenceEditScope.ALL_EVENTS) {
        if (event.isBirthday) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (event.recurrenceRule != null) {
                    // Routed through the repository even for ALL_EVENTS so the base block's
                    // markDeleted() and its now-orphaned per-occurrence exceptions are cleaned up
                    // together - see NoteRepositoryImpl.deleteEntireSeries.
                    repository.applyRecurrenceScopedDelete(event.blockId, event.occurrenceDateString, editScope)
                    SyncEventBus.emitSyncCompleted(event.dateString)
                    reminderScheduler.cancel(event.blockId)
                    return@launch
                }

                if (event.sourceType == TaskSource.NOTE) {
                    SyncCoordinator.mutex.withLock {
                        val meta = repository.getNoteById(event.noteId) ?: return@launch
                        val content = repository.getNoteContent(event.noteId) ?: return@launch
                        val updatedBlocks = content.blocks.map { if (it.id == event.blockId) it.markDeleted() else it }
                        repository.saveNote(meta.copy(updatedAt = System.currentTimeMillis()), NoteContent(blocks = updatedBlocks))
                    }
                    SyncEventBus.emitSyncCompleted(event.noteId)
                } else {
                    SyncCoordinator.mutex.withLock {
                        val blocks = repository.getDailyNote(event.dateString)?.blocks ?: return@launch
                        repository.saveDailyNote(
                            event.dateString,
                            NoteContent(blocks = blocks.map { if (it.id == event.blockId) it.markDeleted() else it })
                        )
                    }
                    SyncEventBus.emitBlockRemoved(event.blockId, event.dateString)
                }
                reminderScheduler.cancel(event.blockId)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}

internal fun CategoryEntity.toCalendarCategory() = CalendarCategory(
    id = categoryId,
    name = name,
    colorHex = colorHex
)

// UriHandler.openUri requires an absolute URI with a scheme - users typically type
// "example.com" rather than "https://example.com", so default a missing scheme to https
// instead of letting the link silently fail to open when tapped in the read view.
internal fun normalizeEventUrl(raw: String): String =
    if (raw.contains("://")) raw else "https://$raw"
