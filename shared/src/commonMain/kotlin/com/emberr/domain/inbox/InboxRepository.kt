package com.emberr.domain.inbox

import com.emberr.domain.calendar.CalendarItemsSource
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

data class Inbox(
    val today: LocalDate,
    val nowMillis: Long,
    val comingUpToday: List<InboxEntry>,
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
            .flatMapLatest { today ->
                val firstDate = today.minus(INBOX_SHOWS_PAST_DAYS, DateTimeUnit.DAY)
                combine(
                    calendarItemsSource.observeAllItemsInRange(firstDate, today),
                    peopleRepository.observePeopleWithDetails(),
                    birthdayReminderSettingsRepository.settings,
                    inboxItemStateStore.observeAllStates(),
                    everyMinute()
                ) { calendarItems, people, birthdaySettings, states, nowMillis ->
                    val statesByKey = states.associateBy { state -> state.itemKey }
                    val afterMillis = firstDate.atStartOfDayIn(timeZone).toEpochMilliseconds()
                    val reminders = remindersThatWentOff(
                        calendarItems = calendarItems,
                        birthdays = birthdaysInRange(people, firstDate, today),
                        birthdayReminderMinuteOfDay = birthdaySettings.minuteOfDay.takeIf { birthdaySettings.isEnabled },
                        afterMillis = afterMillis,
                        nowMillis = nowMillis,
                        timeZone = timeZone
                    )
                    val entryOf = { reminder: InboxReminder ->
                        val state = statesByKey[reminder.key]
                        InboxEntry(reminder, isRead = state?.isRead == true, isArchived = state?.isArchived == true)
                    }
                    Inbox(
                        today = today,
                        nowMillis = nowMillis,
                        comingUpToday = remindersComingUpToday(calendarItems, today, nowMillis, timeZone).map(entryOf),
                        reminders = reminders.map(entryOf)
                    )
                }
            }
            .onStart { inboxItemStateStore.deleteOldStates() }
            .flowOn(Dispatchers.Default)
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
