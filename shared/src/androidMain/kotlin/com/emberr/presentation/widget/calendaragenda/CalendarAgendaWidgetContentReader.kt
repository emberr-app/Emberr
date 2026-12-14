package com.emberr.presentation.widget.calendaragenda

import com.emberr.data.local.room.dao.CategoryDao
import com.emberr.data.local.room.entity.ACCOUNT_SPACE_ID
import com.emberr.domain.calendar.CalendarItem
import com.emberr.domain.calendar.CalendarItemsSource
import com.emberr.domain.calendar.datesShownOn
import com.emberr.domain.calendar.isBirthday
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.lastDate
import com.emberr.domain.util.time.daysOfWeekStartingFrom
import com.emberr.domain.util.time.daysSinceStartOfWeek
import com.emberr.presentation.widget.WidgetClockFormat
import com.emberr.presentation.widget.WidgetFirstDayOfWeek
import com.emberr.presentation.widget.WidgetItemTitles
import com.emberr.presentation.widget.WidgetLog
import com.emberr.presentation.widget.readWidgetItemTitles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlin.time.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DayOfWeek
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.number
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.widgets_all_day
import emberr.shared.generated.resources.widgets_date_all_day
import emberr.shared.generated.resources.widgets_date_range_all_day
import emberr.shared.generated.resources.widgets_today
import emberr.shared.generated.resources.widgets_tomorrow
import org.jetbrains.compose.resources.getString
import com.emberr.domain.util.time.monthName
import com.emberr.domain.util.time.formatDate
import com.emberr.domain.util.time.DateTextStyle
import com.emberr.domain.util.time.weekdayLetter

private const val weeksShown = 6
private const val daysPerWeek = 7
private const val maximumItemsShown = 40
private const val maximumCharactersPerTitle = 80

class CalendarAgendaWidgetContentReader(
    private val calendarItemsSource: CalendarItemsSource,
    private val categoryDao: CategoryDao,
    private val clockFormat: WidgetClockFormat,
    private val firstDayOfWeek: WidgetFirstDayOfWeek,
) {
    suspend fun readContentOnce(shownMonth: String?): CalendarAgendaWidgetContent? =
        withContext(Dispatchers.IO) {
            val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
            val firstOfMonth = parseFirstOfMonth(shownMonth) ?: firstOfMonthFor(today)
            val monthKey = monthKeyOf(firstOfMonth)
            val weekStartsOn = firstDayOfWeek.firstDayOfWeek()

            val lastOfMonth = firstOfMonth.plus(DatePeriod(months = 1)).minus(DatePeriod(days = 1))
            val items = try {
                calendarItemsSource.observeShownItemsInRange(firstOfMonth, lastOfMonth).first()
            } catch (cause: Exception) {
                WidgetLog.e("Could not read events for $monthKey", cause)
                return@withContext null
            }

            val colorsByCategoryId = try {
                categoryDao.getAllCategoriesOnce(ACCOUNT_SPACE_ID).associate { it.categoryId to it.colorHex }
            } catch (cause: Exception) {
                WidgetLog.e("Could not read the event categories", cause)
                emptyMap()
            }

            CalendarAgendaWidgetContent(
                shownMonth = monthKey,
                monthLabel = formatMonthLabel(firstOfMonth),
                weekdayLabels = daysOfWeekStartingFrom(weekStartsOn).map { day -> weekdayLetter(day) },
                weeks = buildWeeks(firstOfMonth, today, weekStartsOn, items),
                items = buildAgendaItems(items, colorsByCategoryId, today)
            )
        }

    private fun buildWeeks(
        firstOfMonth: LocalDate,
        today: LocalDate,
        weekStartsOn: DayOfWeek,
        items: List<CalendarItem>
    ): List<List<AgendaDayCell>> {
        val datesWithItems = items
            .filterNot { item -> item.isDone }
            .flatMap { item -> item.datesShownOn().map { date -> date.toString() } }
            .toSet()

        val leadingBlanks = daysSinceStartOfWeek(firstOfMonth.dayOfWeek, weekStartsOn)
        val gridStart = firstOfMonth.minus(DatePeriod(days = leadingBlanks))

        val allWeeks = (0 until weeksShown).map { weekIndex ->
            (0 until daysPerWeek).map { dayIndex ->
                val date = gridStart.plus(DatePeriod(days = weekIndex * daysPerWeek + dayIndex))

                if (date.month.number != firstOfMonth.month.number || date.year != firstOfMonth.year) {
                    AgendaDayCell(dayNumber = null, isToday = false, hasItems = false)
                } else {
                    AgendaDayCell(
                        dayNumber = date.day,
                        isToday = date == today,
                        hasItems = date.toString() in datesWithItems
                    )
                }
            }
        }

        return allWeeks.dropLastWhile { week -> week.all { cell -> cell.dayNumber == null } }
    }

    private suspend fun buildAgendaItems(
        items: List<CalendarItem>,
        colorsByCategoryId: Map<String, String>,
        today: LocalDate
    ): List<AgendaItem> {
        val titles = readWidgetItemTitles()
        val labels = AgendaDayLabels(
            allDay = getString(Res.string.widgets_all_day),
            today = getString(Res.string.widgets_today),
            tomorrow = getString(Res.string.widgets_tomorrow)
        )
        val (birthdays, eventsAndTasks) = items.partition { item -> item.isBirthday }
        val (repeatingItems, oneTimeItems) = eventsAndTasks.partition { item -> item.recurrenceRule != null }
        val repeatingAgendaItems = repeatingItems
            .groupBy { item -> item.kind to item.id }
            .values
            .map { occurrences -> shownRepeatDay(occurrences, today) }
            .map { item -> sortableAgendaItemOf(item, isRepeating = true, today, labels, titles, colorsByCategoryId) }
        val oneTimeAgendaItems = oneTimeItems
            .map { item -> sortableAgendaItemOf(item, isRepeating = false, today, labels, titles, colorsByCategoryId) }
        val birthdayAgendaItems = birthdays.map { birthday ->
            SortableAgendaItem(
                isRepeating = false,
                dateString = birthday.dateString,
                isAllDay = true,
                timestamp = birthday.startTimestamp,
                agendaItem = AgendaItem(
                    itemId = birthday.id,
                    title = birthday.title.take(maximumCharactersPerTitle),
                    whenLabel = formatWhenLabel(birthday.startTimestamp, birthday.allDay, clockFormat),
                    isDone = false,
                    accentColorHex = birthday.categoryId?.let { colorsByCategoryId[it] },
                    birthdayPersonNoteId = birthday.birthdayPersonNoteId
                )
            )
        }
        return (repeatingAgendaItems + oneTimeAgendaItems + birthdayAgendaItems)
            .sortedWith(compareBy({ !it.isRepeating }, { it.dateString }, { !it.isAllDay }, { it.timestamp }))
            .take(maximumItemsShown)
            .map { it.agendaItem }
    }

    private suspend fun sortableAgendaItemOf(
        item: CalendarItem,
        isRepeating: Boolean,
        today: LocalDate,
        labels: AgendaDayLabels,
        titles: WidgetItemTitles,
        colorsByCategoryId: Map<String, String>
    ): SortableAgendaItem =
        SortableAgendaItem(
            isRepeating = isRepeating,
            dateString = item.dateString,
            isAllDay = item.allDay != null,
            timestamp = item.startTimestamp,
            agendaItem = AgendaItem(
                itemId = item.id,
                occurrenceDate = item.occurrenceDateString,
                shownDate = item.dateString,
                title = titles.shownTitleOf(item, maximumCharactersPerTitle),
                whenLabel = if (isRepeating) repeatTimeLabel(item, labels) else formatWhenLabel(item.startTimestamp, item.allDay, clockFormat),
                isDone = item.isDone,
                accentColorHex = item.categoryId?.let { colorsByCategoryId[it] },
                isRepeating = isRepeating,
                dayLabel = if (isRepeating) formatDayLabel(LocalDate.parse(item.dateString), today, labels) else null
            )
        )

    private fun repeatTimeLabel(item: CalendarItem, labels: AgendaDayLabels): String =
        if (item.allDay != null) labels.allDay else clockFormat.clockTimeOf(item.startTimestamp)

    private fun shownRepeatDay(occurrences: List<CalendarItem>, today: LocalDate): CalendarItem {
        val sortedOccurrences = occurrences.sortedBy { occurrence -> occurrence.dateString }
        val todayString = today.toString()
        return sortedOccurrences.firstOrNull { occurrence -> !occurrence.isDone && occurrence.dateString >= todayString }
            ?: sortedOccurrences.firstOrNull { occurrence -> occurrence.dateString >= todayString }
            ?: sortedOccurrences.last()
    }

    private class SortableAgendaItem(
        val isRepeating: Boolean,
        val dateString: String?,
        val isAllDay: Boolean,
        val timestamp: Long,
        val agendaItem: AgendaItem
    )
}

fun shiftAgendaMonth(shownMonth: String?, monthsToAdd: Int): String {
    val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
    val firstOfMonth = parseFirstOfMonth(shownMonth) ?: firstOfMonthFor(today)
    return monthKeyOf(firstOfMonth.plus(DatePeriod(months = monthsToAdd)))
}

private fun parseFirstOfMonth(shownMonth: String?): LocalDate? {
    if (shownMonth.isNullOrBlank()) return null
    return try {
        LocalDate.parse("$shownMonth-01")
    } catch (_: IllegalArgumentException) {
        null
    }
}

private fun firstOfMonthFor(date: LocalDate): LocalDate =
    LocalDate(date.year, date.month.number, 1)

private fun monthKeyOf(date: LocalDate): String =
    "${date.year}-${date.month.number.toString().padStart(2, '0')}"

private fun formatMonthLabel(firstOfMonth: LocalDate): String = monthName(firstOfMonth.month)

private class AgendaDayLabels(
    val allDay: String,
    val today: String,
    val tomorrow: String
)

private suspend fun formatWhenLabel(timestamp: Long, allDay: AllDaySpan?, clockFormat: WidgetClockFormat): String {
    val moment = Instant.fromEpochMilliseconds(timestamp)
        .toLocalDateTime(TimeZone.currentSystemDefault())
    if (allDay == null) return "${shortDateLabel(moment.date)} · ${clockFormat.clockTimeOf(moment)}"
    val lastDate = allDay.lastDate(moment.date)
    return if (lastDate == moment.date) {
        getString(Res.string.widgets_date_all_day, shortDateLabel(moment.date))
    } else {
        getString(Res.string.widgets_date_range_all_day, shortDateLabel(moment.date), shortDateLabel(lastDate))
    }
}

private fun formatDayLabel(date: LocalDate, today: LocalDate, labels: AgendaDayLabels): String =
    when (date) {
        today -> labels.today
        today.plus(DatePeriod(days = 1)) -> labels.tomorrow
        else -> shortDateLabel(date)
    }

private fun shortDateLabel(date: LocalDate): String = formatDate(date, DateTextStyle.SHORT_MONTH_DAY)
