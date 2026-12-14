package com.emberr.presentation.widget.calendar

import com.emberr.data.local.room.dao.CategoryDao
import com.emberr.data.local.room.entity.ACCOUNT_SPACE_ID
import com.emberr.domain.calendar.CalendarItemsSource
import com.emberr.domain.calendar.datesShownOn
import com.emberr.domain.calendar.isBirthday
import com.emberr.domain.util.time.daysOfWeekStartingFrom
import com.emberr.domain.util.time.daysSinceStartOfWeek
import com.emberr.presentation.widget.WidgetFirstDayOfWeek
import com.emberr.presentation.widget.WidgetLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlin.time.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import kotlinx.datetime.number
import com.emberr.domain.util.time.monthName
import com.emberr.domain.util.time.weekdayLetter

private const val maximumDotsPerDay = 4
private const val weeksShown = 6
private const val daysPerWeek = 7
private const val neutralDotColorHex = "#848484"

class CalendarWidgetContentReader(
    private val calendarItemsSource: CalendarItemsSource,
    private val categoryDao: CategoryDao,
    private val firstDayOfWeek: WidgetFirstDayOfWeek,
) {
    suspend fun readContentOnce(shownMonth: String?): CalendarWidgetContent? =
        withContext(Dispatchers.IO) {
            val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
            val firstOfMonth = parseFirstOfMonth(shownMonth) ?: firstOfMonthFor(today)
            val monthKey = monthKeyOf(firstOfMonth)
            val weekStartsOn = firstDayOfWeek.firstDayOfWeek()

            val lastOfMonth = firstOfMonth.plus(DatePeriod(months = 1)).minus(DatePeriod(days = 1))
            val items = try {
                calendarItemsSource.observeShownItemsInRange(firstOfMonth, lastOfMonth).first()
            } catch (cause: Exception) {
                WidgetLog.e("Could not read calendar items for $monthKey", cause)
                return@withContext null
            }

            val colorsByCategoryId = try {
                categoryDao.getAllCategoriesOnce(ACCOUNT_SPACE_ID).associate { it.categoryId to it.colorHex }
            } catch (cause: Exception) {
                WidgetLog.e("Could not read the task categories", cause)
                emptyMap()
            }

            val dotsByDate = items
                .filterNot { item -> item.isDone }
                .sortedBy { item -> item.isBirthday }
                .flatMap { item -> item.datesShownOn().map { date -> date.toString() to item } }
                .groupBy({ (dateString, _) -> dateString }, { (_, item) -> item })
                .mapValues { (_, itemsOnDate) ->
                    itemsOnDate
                        .map { item -> item.categoryId?.let { colorsByCategoryId[it] } ?: neutralDotColorHex }
                        .take(maximumDotsPerDay)
                }

            CalendarWidgetContent(
                shownMonth = monthKey,
                monthLabel = formatMonthLabel(firstOfMonth),
                weekdayLabels = daysOfWeekStartingFrom(weekStartsOn).map { day -> weekdayLetter(day) },
                weeks = buildWeeks(firstOfMonth, today, weekStartsOn, dotsByDate),
                yearLabel = firstOfMonth.year.toString()
            )
        }

    private fun buildWeeks(
        firstOfMonth: LocalDate,
        today: LocalDate,
        weekStartsOn: DayOfWeek,
        dotsByDate: Map<String, List<String>>
    ): List<List<CalendarDayCell>> {
        val leadingBlanks = daysSinceStartOfWeek(firstOfMonth.dayOfWeek, weekStartsOn)
        val gridStart = firstOfMonth.minus(DatePeriod(days = leadingBlanks))

        val allWeeks = (0 until weeksShown).map { weekIndex ->
            (0 until daysPerWeek).map { dayIndex ->
                val date = gridStart.plus(DatePeriod(days = weekIndex * daysPerWeek + dayIndex))

                if (date.month.number != firstOfMonth.month.number || date.year != firstOfMonth.year) {
                    CalendarDayCell(
                        dateString = null,
                        dayNumber = null,
                        isToday = false,
                        dotColorHexes = emptyList()
                    )
                } else {
                    val dateString = date.toString()
                    CalendarDayCell(
                        dateString = dateString,
                        dayNumber = date.day,
                        isToday = date == today,
                        dotColorHexes = dotsByDate[dateString].orEmpty()
                    )
                }
            }
        }

        return allWeeks.dropLastWhile { week -> week.all { cell -> cell.dayNumber == null } }
    }
}

fun shiftMonth(shownMonth: String?, monthsToAdd: Int): String {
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
