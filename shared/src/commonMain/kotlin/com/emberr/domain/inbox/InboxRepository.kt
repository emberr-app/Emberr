package com.emberr.domain.inbox

import com.emberr.data.local.room.entity.InboxItemStateEntity
import com.emberr.domain.calendar.CalendarItem
import com.emberr.domain.calendar.CalendarItemsSource
import com.emberr.domain.people.BirthdayOnDate
import com.emberr.domain.people.BirthdayReminderSettings
import com.emberr.domain.people.BirthdayReminderSettingsRepository
import com.emberr.domain.people.PeopleRepository
import com.emberr.domain.people.birthdaysInRange
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

private const val STOP_SHARING_AFTER_MILLIS = 5_000L

data class InboxEntry(
    val reminder: InboxReminder,
    val isRead: Boolean,
    val isArchived: Boolean
) {
    val isUnread: Boolean
        get() = !isRead && !isArchived
}

data class ComingUpEntry(
    val entry: InboxEntry,
    val item: CalendarItem
)

data class Inbox(
    val today: LocalDate,
    val nowMillis: Long,
    val comingUpToday: List<ComingUpEntry>,
    val reminders: List<InboxEntry>
)

class InboxRepository(
    private val calendarItemsSource: CalendarItemsSource,
    private val peopleRepository: PeopleRepository,
    private val birthdayReminderSettingsRepository: BirthdayReminderSettingsRepository,
    private val inboxItemStateStore: InboxItemStateStore,
    appScope: CoroutineScope,
    private val clock: Clock = Clock.System
) {

    val inbox: StateFlow<Inbox?> = observeInbox().stateIn(appScope, SharingStarted.WhileSubscribed(STOP_SHARING_AFTER_MILLIS), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeInbox(): Flow<Inbox> {
        val timeZone = TimeZone.currentSystemDefault()
        return everyMinute()
            .map { nowMillis -> dateOf(nowMillis, timeZone) }
            .distinctUntilChanged()
            .flatMapLatest { today -> observeInboxOn(today, timeZone) }
            .onStart { inboxItemStateStore.deleteOldStates() }
            .flowOn(Dispatchers.Default)
    }

    private fun observeInboxOn(today: LocalDate, timeZone: TimeZone): Flow<Inbox> {
        val firstDate = today.minus(INBOX_SHOWS_PAST_DAYS, DateTimeUnit.DAY)
        return combine(
            calendarItemsSource.observeAllItemsInRange(firstDate, today),
            peopleRepository.observePeopleWithDetails(),
            birthdayReminderSettingsRepository.settings,
            inboxItemStateStore.observeAllStates(),
            everyMinute()
        ) { calendarItems, people, birthdaySettings, states, nowMillis ->
            buildInbox(
                today = today,
                firstDate = firstDate,
                nowMillis = nowMillis,
                timeZone = timeZone,
                calendarItems = calendarItems,
                birthdays = birthdaysInRange(people, firstDate, today),
                birthdaySettings = birthdaySettings,
                statesByKey = states.associateBy { state -> state.itemKey }
            )
        }
    }

    private fun everyMinute(): Flow<Long> = flow {
        while (true) {
            emit(clock.now().toEpochMilliseconds())
            delay(1.minutes)
        }
    }
}

private fun dateOf(millis: Long, timeZone: TimeZone): LocalDate =
    Instant.fromEpochMilliseconds(millis).toLocalDateTime(timeZone).date

private fun buildInbox(
    today: LocalDate,
    firstDate: LocalDate,
    nowMillis: Long,
    timeZone: TimeZone,
    calendarItems: List<CalendarItem>,
    birthdays: List<BirthdayOnDate>,
    birthdaySettings: BirthdayReminderSettings,
    statesByKey: Map<String, InboxItemStateEntity>
): Inbox {
    val reminders = remindersThatWentOff(
        calendarItems = calendarItems,
        birthdays = birthdays,
        birthdayReminderMinuteOfDay = if (birthdaySettings.isEnabled) birthdaySettings.minuteOfDay else null,
        afterMillis = firstDate.atStartOfDayIn(timeZone).toEpochMilliseconds(),
        nowMillis = nowMillis,
        timeZone = timeZone
    )
    val comingUpToday = remindersComingUpToday(calendarItems, today, nowMillis, timeZone)
    return Inbox(
        today = today,
        nowMillis = nowMillis,
        comingUpToday = comingUpToday.map { reminder -> ComingUpEntry(entryOf(reminder, statesByKey), reminder.item) },
        reminders = reminders.map { reminder -> entryOf(reminder, statesByKey) }
    )
}

private fun entryOf(reminder: InboxReminder, statesByKey: Map<String, InboxItemStateEntity>): InboxEntry {
    val savedState = statesByKey[reminder.key]
    return InboxEntry(
        reminder = reminder,
        isRead = savedState?.isRead == true,
        isArchived = savedState?.isArchived == true
    )
}
