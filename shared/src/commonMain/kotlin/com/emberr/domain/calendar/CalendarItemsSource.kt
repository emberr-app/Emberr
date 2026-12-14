package com.emberr.domain.calendar

import com.emberr.data.local.prefs.SettingsManager
import com.emberr.domain.people.CalendarItemsWithPerson
import com.emberr.domain.people.PeopleRepository
import com.emberr.domain.people.birthdaysInRange
import com.emberr.domain.people.calendarItemsWithPerson
import com.emberr.domain.repository.CalendarEventRepository
import com.emberr.domain.repository.CalendarTaskRepository
import com.emberr.domain.repository.NoteRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

private const val STOP_SHARING_AFTER_MILLIS = 5_000L
private const val DAYS_OF_REPEATING_ITEMS_LOOKED_AT_EACH_WAY = 366

class CalendarItemsSource(
    private val noteRepository: NoteRepository,
    private val calendarTaskRepository: CalendarTaskRepository,
    calendarEventRepository: CalendarEventRepository,
    peopleRepository: PeopleRepository,
    settingsManager: SettingsManager,
    appScope: CoroutineScope,
    private val clock: Clock = Clock.System
) {
    private val sharing = SharingStarted.WhileSubscribed(STOP_SHARING_AFTER_MILLIS, replayExpirationMillis = 0)

    private val events = calendarEventRepository.observeEvents().shareIn(appScope, sharing, replay = 1)

    private val eventChanges = calendarEventRepository.observeEventChanges().shareIn(appScope, sharing, replay = 1)

    private val people = peopleRepository.observePeopleWithDetails().shareIn(appScope, sharing, replay = 1)

    private val visibility: Flow<CalendarItemVisibility> = combine(
        settingsManager.hiddenCalendarCategoriesFlow,
        noteRepository.getAllCategories()
    ) { hiddenVisibilityKeys, categories ->
        CalendarItemVisibility(
            hiddenVisibilityKeys = hiddenVisibilityKeys,
            existingCategoryIds = categories.map { category -> category.categoryId }.toSet()
        )
    }.shareIn(appScope, sharing, replay = 1)

    fun observeShownItemsInRange(firstDate: LocalDate, lastDate: LocalDate): Flow<List<CalendarItem>> =
        combine(observeAllItemsInRange(firstDate, lastDate), visibility, people) { items, currentVisibility, currentPeople ->
            val shownItems = items.filter(currentVisibility::isShown)
            if (!currentVisibility.areBirthdaysShown) return@combine shownItems
            shownItems + birthdaysInRange(currentPeople, firstDate, lastDate).map { birthday -> birthday.toCalendarItem() }
        }.flowOn(Dispatchers.Default)

    private fun observeAllItemsInRange(firstDate: LocalDate, lastDate: LocalDate): Flow<List<CalendarItem>> =
        combine(
            calendarTaskRepository.getCalendarTasksInRange(firstDate.toString(), lastDate.toString()),
            events,
            eventChanges
        ) { tasks, currentEvents, changes ->
            tasks.mapNotNull { task -> task.toCalendarItem() } + expandEventOccurrences(currentEvents, changes, firstDate, lastDate)
        }.flowOn(Dispatchers.Default)

    fun observeSeries(): Flow<List<CalendarItem>> =
        combine(calendarTaskRepository.getAllTasksFlow(), events) { tasks, currentEvents ->
            tasks.mapNotNull { task -> task.toCalendarItem() } + currentEvents.map { event -> event.toCalendarItem() }
        }.flowOn(Dispatchers.Default)

    fun observeItemsForSearch(today: LocalDate): Flow<List<CalendarItem>> =
        combine(calendarTaskRepository.getCalendarTasksForSearch(today), events, eventChanges, people) { tasks, currentEvents, changes, currentPeople ->
            tasks.mapNotNull { task -> task.toCalendarItem() } +
                nextOrLastEventOccurrences(currentEvents, changes, today) +
                nextBirthdayItems(currentPeople, today)
        }.flowOn(Dispatchers.Default)

    private fun observeNextEventOccurrences(today: LocalDate): Flow<List<CalendarItem>> =
        combine(events, eventChanges) { currentEvents, changes ->
            nextOrLastEventOccurrences(currentEvents, changes, today).filter { event -> event.dateString >= today.toString() }
        }.flowOn(Dispatchers.Default)

    fun observeUpcomingItems(today: LocalDate): Flow<List<CalendarItem>> {
        val todayString = today.toString()
        val lastDateOfNextRepeats = today.plus(DAYS_OF_REPEATING_ITEMS_LOOKED_AT_EACH_WAY, DateTimeUnit.DAY)
        val upcomingTasks = combine(
            calendarTaskRepository.getAllTasksFlow(),
            calendarTaskRepository.getCalendarTasksInRange(todayString, lastDateOfNextRepeats.toString())
        ) { tasks, occurrences ->
            val oneTimeTasks = tasks.filter { task -> task.recurrenceFrequency == null }
            val nextRepeats = occurrences
                .filter { occurrence -> occurrence.recurrenceFrequency != null }
                .sortedBy { occurrence -> occurrence.targetDate }
                .filter { occurrence -> !occurrence.isChecked && occurrence.targetDate != null && occurrence.targetDate >= todayString }
                .distinctBy { occurrence -> occurrence.blockId }
            (oneTimeTasks.filter { task -> !task.isChecked && task.targetDate != null && task.targetDate >= todayString } + nextRepeats)
                .mapNotNull { task -> task.toCalendarItem() }
        }
        return combine(upcomingTasks, observeNextEventOccurrences(today), visibility, people) { tasks, nextEvents, currentVisibility, currentPeople ->
            val birthdays = if (currentVisibility.areBirthdaysShown) nextBirthdayItems(currentPeople, today) else emptyList()
            (tasks + nextEvents + birthdays).filter(currentVisibility::isShown)
        }.flowOn(Dispatchers.Default)
    }

    fun observeItemsWithPerson(personNoteId: String): Flow<CalendarItemsWithPerson> =
        observeItemsWithAnyone()
            .map { (items, now) -> calendarItemsWithPerson(personNoteId, items, now, TimeZone.currentSystemDefault()) }
            .flowOn(Dispatchers.Default)

    fun observeItemsWithEachPerson(): Flow<Map<String, CalendarItemsWithPerson>> =
        observeItemsWithAnyone()
            .map { (items, now) ->
                items.flatMap { item -> item.personNoteIds }.toSet().associateWith { personNoteId ->
                    calendarItemsWithPerson(personNoteId, items, now, TimeZone.currentSystemDefault())
                }
            }
            .flowOn(Dispatchers.Default)

    private fun observeItemsWithAnyone(): Flow<Pair<List<CalendarItem>, Instant>> = flow {
        val today = clock.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
        val firstDateLookedAt = today.minus(DAYS_OF_REPEATING_ITEMS_LOOKED_AT_EACH_WAY, DateTimeUnit.DAY)
        val lastDateLookedAt = today.plus(DAYS_OF_REPEATING_ITEMS_LOOKED_AT_EACH_WAY, DateTimeUnit.DAY)
        val itemsAndOccurrences = combine(
            observeSeries(),
            observeAllItemsInRange(firstDateLookedAt, lastDateLookedAt),
            everyMinute()
        ) { series, occurrencesNearToday, now ->
            val oneOffItems = series.filter { item -> item.recurrenceRule == null && item.personNoteIds.isNotEmpty() }
            val repeatingOccurrences = occurrencesNearToday.filter { item -> item.recurrenceRule != null && item.personNoteIds.isNotEmpty() }
            (oneOffItems + repeatingOccurrences) to now
        }
        emitAll(itemsAndOccurrences)
    }

    private fun everyMinute(): Flow<Instant> = flow {
        while (true) {
            emit(clock.now())
            delay(1.minutes)
        }
    }

    fun observeItem(itemId: String, shownDateString: String?): Flow<CalendarItem?> {
        val shownDate = shownDateString?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val candidates = if (shownDate == null) observeSeries() else observeAllItemsInRange(shownDate, shownDate)
        return candidates.map { items -> items.firstOrNull { item -> item.id == itemId } }
    }
}
