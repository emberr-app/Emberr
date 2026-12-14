package com.emberr.domain.model

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class RecurrenceScopedEditsTest {

    private val wednesdays = RecurrenceRule(RecurrenceFrequency.WEEKLY, 1, setOf(DayOfWeek.WEDNESDAY))
    private val mondayStart = LocalDate(2026, 10, 19)
    private val firstWednesday = LocalDate(2026, 10, 21)

    @Test
    fun allFutureFromTheFirstRealDayOfASeriesStartingOffItsWeekdaysIsTheWholeSeries() {
        assertEquals(
            ScopedDeletePlan.WholeSeries,
            planScopedDelete(wednesdays, mondayStart, firstWednesday, RecurrenceEditScope.ALL_FUTURE_OCCURRENCES)
        )
        assertEquals(
            ScopedEditPlan.WholeSeries,
            planScopedEdit(wednesdays, mondayStart, firstWednesday, RecurrenceEditScope.ALL_FUTURE_OCCURRENCES)
        )
    }

    @Test
    fun allPastFromTheLastDayOfASeriesIsTheWholeSeries() {
        val lastWednesday = LocalDate(2026, 11, 4)
        val endingRule = wednesdays.copy(untilDateString = lastWednesday.toString())

        assertEquals(
            ScopedEditPlan.WholeSeries,
            planScopedEdit(endingRule, mondayStart, lastWednesday, RecurrenceEditScope.ALL_PAST_OCCURRENCES)
        )
    }
}
