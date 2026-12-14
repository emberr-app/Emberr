package com.emberr.presentation.widget.upcomingevents

import com.emberr.data.local.room.dao.CategoryDao
import com.emberr.data.local.room.entity.ACCOUNT_SPACE_ID
import com.emberr.domain.calendar.CalendarItem
import com.emberr.domain.calendar.CalendarItemsSource
import com.emberr.domain.calendar.isBirthday
import com.emberr.domain.calendar.isTask
import com.emberr.presentation.widget.WidgetClockFormat
import com.emberr.presentation.widget.WidgetLog
import com.emberr.presentation.widget.readWidgetItemTitles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlin.time.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.widgets_repeating
import emberr.shared.generated.resources.widgets_today
import emberr.shared.generated.resources.widgets_tomorrow
import org.jetbrains.compose.resources.getString
import com.emberr.domain.util.time.shortWeekdayName
import com.emberr.domain.util.time.formatDate
import com.emberr.domain.util.time.DateTextStyle

private const val maximumItemsShown = 60
private const val maximumCharactersPerTitle = 100
private const val repeatingGroupKey = "repeating"

class UpcomingEventsWidgetContentReader(
    private val calendarItemsSource: CalendarItemsSource,
    private val categoryDao: CategoryDao,
    private val clockFormat: WidgetClockFormat,
) {
    suspend fun readContentOnce(): UpcomingEventsWidgetContent? = withContext(Dispatchers.IO) {
        val today = Clock.System.todayIn(TimeZone.currentSystemDefault())

        val upcomingItems = try {
            calendarItemsSource.observeUpcomingItems(today).first()
        } catch (cause: Exception) {
            WidgetLog.e("Could not read upcoming events", cause)
            return@withContext null
        }

        val colorsByCategoryId = try {
            categoryDao.getAllCategoriesOnce(ACCOUNT_SPACE_ID).associate { category -> category.categoryId to category.colorHex }
        } catch (cause: Exception) {
            WidgetLog.e("Could not read the event categories", cause)
            emptyMap()
        }

        UpcomingEventsWidgetContent(items = buildUpcomingItems(upcomingItems, today, colorsByCategoryId))
    }

    private suspend fun buildUpcomingItems(
        items: List<CalendarItem>,
        today: LocalDate,
        colorsByCategoryId: Map<String, String>
    ): List<UpcomingItem> {
        val titles = readWidgetItemTitles()
        val repeatingSectionTitle = getString(Res.string.widgets_repeating)
        val dayLabels = RelativeDayLabels(today = getString(Res.string.widgets_today), tomorrow = getString(Res.string.widgets_tomorrow))
        return items
            .map { item ->
                val date = LocalDate.parse(item.dateString)
                val isRepeating = item.recurrenceRule != null
                SortableUpcomingItem(
                    isRepeating = isRepeating,
                    dateString = item.dateString,
                    timestamp = item.startTimestamp,
                    upcomingItem = UpcomingItem(
                        itemId = item.id,
                        title = titles.shownTitleOf(item, maximumCharactersPerTitle),
                        dateGroupKey = if (isRepeating) repeatingGroupKey else item.dateString,
                        dateLabel = if (isRepeating) repeatingSectionTitle else formatDateLabel(date, today, dayLabels),
                        dayLabel = if (isRepeating) formatDateLabel(date, today, dayLabels) else null,
                        timeLabel = if (item.isBirthday || item.allDay != null) null else clockFormat.clockTimeOf(item.startTimestamp),
                        isOverdue = item.isTask && item.allDay == null && date == today && item.startTimestamp < System.currentTimeMillis(),
                        accentColorHex = item.categoryId?.let { categoryId -> colorsByCategoryId[categoryId] },
                        birthdayPersonNoteId = item.birthdayPersonNoteId,
                        weekdayShortLabel = weekdayShortLabelOf(date),
                        dayOfMonthLabel = date.day.toString(),
                        shownDate = item.dateString
                    )
                )
            }
            .sortedWith(compareBy({ !it.isRepeating }, { it.dateString }, { it.timestamp }))
            .take(maximumItemsShown)
            .map { it.upcomingItem }
    }

    private class SortableUpcomingItem(
        val isRepeating: Boolean,
        val dateString: String,
        val timestamp: Long,
        val upcomingItem: UpcomingItem
    )
}

private fun weekdayShortLabelOf(date: LocalDate): String =
    shortWeekdayName(date.dayOfWeek).uppercase()

private class RelativeDayLabels(val today: String, val tomorrow: String)

private fun formatDateLabel(targetDate: LocalDate, today: LocalDate, dayLabels: RelativeDayLabels): String =
    when (targetDate) {
        today -> dayLabels.today
        today.plus(DatePeriod(days = 1)) -> dayLabels.tomorrow
        else -> formatDate(targetDate, DateTextStyle.SHORT_MONTH_DAY)
    }
