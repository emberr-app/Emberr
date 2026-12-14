package com.emberr.presentation.calendar

import androidx.compose.runtime.Composable
import com.emberr.domain.calendar.CalendarItem
import com.emberr.domain.calendar.isBirthday
import com.emberr.domain.util.search.containsForSearch
import kotlinx.datetime.LocalDate

data class CalendarSearchResults(
    val upcomingItems: List<CalendarItem>,
    val pastItems: List<CalendarItem>
) {
    val isEmpty: Boolean get() = upcomingItems.isEmpty() && pastItems.isEmpty()
}

fun searchCalendarItems(
    items: List<CalendarItem>,
    categories: List<CalendarCategory>,
    query: String,
    today: LocalDate,
    birthdaysWord: String
): CalendarSearchResults {
    val categoryNamesById = categories.associate { it.id to it.name }
    val matchingItems = items.filter { item ->
        listOfNotNull(
            item.title,
            item.description,
            item.location,
            item.url,
            categoryNamesById[item.categoryId],
            birthdaysWord.takeIf { item.isBirthday }
        )
            .any { it.containsForSearch(query) }
    }
    val (upcomingItems, pastItems) = matchingItems.partition { it.dateString >= today.toString() }
    return CalendarSearchResults(
        upcomingItems = upcomingItems.sortedBy { it.startTimestamp },
        pastItems = pastItems.sortedByDescending { it.startTimestamp }
    )
}

data class CalendarItemSearchResult(
    val item: CalendarItem,
    val category: CalendarCategory?
)

@Composable
fun CalendarItem.searchResultDateLabel(usesTwentyFourHourClock: Boolean): String =
    "${formatFullDate(LocalDate.parse(dateString))} · ${timeOfDayLabel(usesTwentyFourHourClock)}"

fun CalendarItem.matchingDetail(query: String): String? =
    listOfNotNull(description, location, url).firstOrNull { it.containsForSearch(query) }
