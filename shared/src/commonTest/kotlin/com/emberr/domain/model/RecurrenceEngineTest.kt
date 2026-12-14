package com.emberr.domain.model

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RecurrenceEngineTest {

    private fun dailyRule(interval: Int = 1, untilDateString: String? = null) =
        RecurrenceRule(RecurrenceFrequency.DAILY, interval, emptySet(), untilDateString)

    private fun weeklyRule(interval: Int = 1, daysOfWeek: Set<DayOfWeek> = emptySet()) =
        RecurrenceRule(RecurrenceFrequency.WEEKLY, interval, daysOfWeek)

    private fun monthlyRule(interval: Int = 1) =
        RecurrenceRule(RecurrenceFrequency.MONTHLY, interval)

    private fun yearlyRule(interval: Int = 1) =
        RecurrenceRule(RecurrenceFrequency.YEARLY, interval)

    @Test
    fun nextOrLastOccurrenceSkipsCancelledUpcomingDates() {
        val anchor = LocalDate(2026, 1, 1)
        val today = LocalDate(2026, 1, 10)
        val cancelledDates = setOf(LocalDate(2026, 1, 10), LocalDate(2026, 1, 11))

        val occurrence = RecurrenceEngine.nextOrLastOccurrence(dailyRule(), anchor, today) { it in cancelledDates }

        assertEquals(LocalDate(2026, 1, 12), occurrence)
    }

    @Test
    fun nextOrLastOccurrenceFallsBackToTheLastNonCancelledDateOfAnEndedSeries() {
        val anchor = LocalDate(2026, 1, 1)
        val today = LocalDate(2026, 1, 10)
        val rule = dailyRule(untilDateString = "2026-01-05")

        val occurrence = RecurrenceEngine.nextOrLastOccurrence(rule, anchor, today) { it == LocalDate(2026, 1, 5) }

        assertEquals(LocalDate(2026, 1, 4), occurrence)
    }

    @Test
    fun aDateBeforeTheAnchorNeverCounts() {
        val anchor = LocalDate(2026, 1, 10)

        assertFalse(RecurrenceEngine.occursOn(dailyRule(), anchor, LocalDate(2026, 1, 9)))
    }

    @Test
    fun theAnchorItselfAlwaysCounts() {
        val anchor = LocalDate(2026, 1, 10)

        assertTrue(RecurrenceEngine.occursOn(dailyRule(interval = 7), anchor, anchor))
    }

    @Test
    fun aRepeatOnWeekdaysChosenOnASaturdayStartsOnMonday() {
        val saturday = LocalDate(2026, 12, 12)
        val weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)

        assertEquals(LocalDate(2026, 12, 14), RecurrenceEngine.firstRepeatDayOnOrAfter(weeklyRule(daysOfWeek = weekdays), saturday))
        assertEquals(saturday, RecurrenceEngine.firstRepeatDayOnOrAfter(dailyRule(), saturday))
    }

    @Test
    fun aRepeatEveryOtherWeekStartsOnTheNextMatchingDayNotTwoWeeksLater() {
        val saturday = LocalDate(2026, 12, 12)
        val everyOtherMonday = weeklyRule(interval = 2, daysOfWeek = setOf(DayOfWeek.MONDAY))

        assertEquals(LocalDate(2026, 12, 14), RecurrenceEngine.firstRepeatDayOnOrAfter(everyOtherMonday, saturday))
    }

    @Test
    fun theUntilDateIsInclusiveAndAnythingAfterItStops() {
        val anchor = LocalDate(2026, 1, 1)
        val rule = dailyRule(untilDateString = "2026-01-05")

        assertTrue(RecurrenceEngine.occursOn(rule, anchor, LocalDate(2026, 1, 5)))
        assertFalse(RecurrenceEngine.occursOn(rule, anchor, LocalDate(2026, 1, 6)))
    }

    @Test
    fun weeklyRuleRepeatsOnEveryChosenDayOfTheWeek() {
        val mondayAnchor = LocalDate(2026, 1, 5)
        val rule = weeklyRule(daysOfWeek = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY))

        assertTrue(RecurrenceEngine.occursOn(rule, mondayAnchor, LocalDate(2026, 1, 7)))
        assertTrue(RecurrenceEngine.occursOn(rule, mondayAnchor, LocalDate(2026, 1, 12)))
        assertFalse(RecurrenceEngine.occursOn(rule, mondayAnchor, LocalDate(2026, 1, 6)))
    }

    @Test
    fun weeklyRuleWithIntervalOfTwoSkipsTheWeekInBetween() {
        val mondayAnchor = LocalDate(2026, 1, 5)
        val rule = weeklyRule(interval = 2, daysOfWeek = setOf(DayOfWeek.MONDAY))

        assertTrue(RecurrenceEngine.occursOn(rule, mondayAnchor, LocalDate(2026, 1, 5)))
        assertFalse(RecurrenceEngine.occursOn(rule, mondayAnchor, LocalDate(2026, 1, 12)))
        assertTrue(RecurrenceEngine.occursOn(rule, mondayAnchor, LocalDate(2026, 1, 19)))
    }

    @Test
    fun weeklyRuleWithNoChosenDaysFallsBackToTheAnchorsOwnDay() {
        val mondayAnchor = LocalDate(2026, 1, 5)
        val rule = weeklyRule()

        assertTrue(RecurrenceEngine.occursOn(rule, mondayAnchor, LocalDate(2026, 1, 12)))
        assertFalse(RecurrenceEngine.occursOn(rule, mondayAnchor, LocalDate(2026, 1, 6)))
    }

    @Test
    fun weeklyRuleCountsWeeksFromMondaySoASundayAnchorStillRepeatsWeekly() {
        val sundayAnchor = LocalDate(2026, 1, 4)
        val rule = weeklyRule()

        assertTrue(RecurrenceEngine.occursOn(rule, sundayAnchor, LocalDate(2026, 1, 11)))
        assertTrue(RecurrenceEngine.occursOn(rule, sundayAnchor, LocalDate(2026, 1, 18)))
    }

    @Test
    fun monthlyRuleAnchoredOnTheThirtyFirstFallsBackToTheLastDayOfAShorterMonth() {
        val anchor = LocalDate(2026, 1, 31)
        val rule = monthlyRule()

        assertTrue(RecurrenceEngine.occursOn(rule, anchor, LocalDate(2026, 2, 28)))
        assertFalse(RecurrenceEngine.occursOn(rule, anchor, LocalDate(2026, 2, 27)))
        assertTrue(RecurrenceEngine.occursOn(rule, anchor, LocalDate(2026, 3, 31)))
        assertFalse(RecurrenceEngine.occursOn(rule, anchor, LocalDate(2026, 3, 28)))
    }

    @Test
    fun monthlyRuleCountsMonthsAcrossAYearBoundary() {
        val anchor = LocalDate(2025, 11, 15)
        val rule = monthlyRule(interval = 3)

        assertTrue(RecurrenceEngine.occursOn(rule, anchor, LocalDate(2026, 2, 15)))
        assertFalse(RecurrenceEngine.occursOn(rule, anchor, LocalDate(2026, 1, 15)))
    }

    @Test
    fun yearlyRuleOnlyCountsTheSameMonthAndDay() {
        val anchor = LocalDate(2026, 3, 10)
        val rule = yearlyRule()

        assertTrue(RecurrenceEngine.occursOn(rule, anchor, LocalDate(2027, 3, 10)))
        assertFalse(RecurrenceEngine.occursOn(rule, anchor, LocalDate(2027, 4, 10)))
        assertFalse(RecurrenceEngine.occursOn(rule, anchor, LocalDate(2027, 3, 11)))
    }

    @Test
    fun yearlyRuleAnchoredOnALeapDayFallsBackToFebruaryTwentyEighth() {
        val anchor = LocalDate(2024, 2, 29)
        val rule = yearlyRule()

        assertTrue(RecurrenceEngine.occursOn(rule, anchor, LocalDate(2025, 2, 28)))
        assertTrue(RecurrenceEngine.occursOn(rule, anchor, LocalDate(2028, 2, 29)))
        assertFalse(RecurrenceEngine.occursOn(rule, anchor, LocalDate(2028, 2, 28)))
    }

    @Test
    fun occurrenceDatesInRangeListsEveryMatchingDayInOrder() {
        val anchor = LocalDate(2026, 1, 1)

        val dates = RecurrenceEngine.occurrenceDatesInRange(
            rule = dailyRule(interval = 3),
            anchor = anchor,
            rangeStart = LocalDate(2026, 1, 1),
            rangeEnd = LocalDate(2026, 1, 10)
        )

        assertEquals(
            listOf(
                LocalDate(2026, 1, 1),
                LocalDate(2026, 1, 4),
                LocalDate(2026, 1, 7),
                LocalDate(2026, 1, 10)
            ),
            dates
        )
    }

    @Test
    fun occurrenceDatesInRangeNeverReturnsDatesBeforeTheAnchor() {
        val anchor = LocalDate(2026, 1, 5)

        val dates = RecurrenceEngine.occurrenceDatesInRange(
            rule = dailyRule(),
            anchor = anchor,
            rangeStart = LocalDate(2026, 1, 1),
            rangeEnd = LocalDate(2026, 1, 6)
        )

        assertEquals(listOf(LocalDate(2026, 1, 5), LocalDate(2026, 1, 6)), dates)
    }

    @Test
    fun occurrenceDatesInRangeIsEmptyWhenTheWholeRangeEndsBeforeTheAnchor() {
        val dates = RecurrenceEngine.occurrenceDatesInRange(
            rule = dailyRule(),
            anchor = LocalDate(2026, 2, 1),
            rangeStart = LocalDate(2026, 1, 1),
            rangeEnd = LocalDate(2026, 1, 10)
        )

        assertTrue(dates.isEmpty())
    }

    @Test
    fun nextOccurrenceStopsAtTheUntilDate() {
        val anchor = LocalDate(2026, 1, 1)
        val rule = dailyRule(untilDateString = "2026-01-05")

        assertNull(RecurrenceEngine.nextOccurrence(rule, anchor, LocalDate(2026, 1, 5)))
    }

    @Test
    fun nextOccurrenceGivesUpOnceItHasScannedTenYearsAhead() {
        val anchor = LocalDate(2026, 1, 1)

        assertNull(RecurrenceEngine.nextOccurrence(yearlyRule(interval = 100), anchor, anchor))
    }

    @Test
    fun previousOccurrenceLooksBackwardsWithoutIncludingTheGivenDay() {
        val anchor = LocalDate(2026, 1, 1)

        assertEquals(
            LocalDate(2026, 1, 5),
            RecurrenceEngine.previousOccurrence(dailyRule(interval = 2), anchor, LocalDate(2026, 1, 6))
        )
    }

    @Test
    fun previousOccurrenceIsNullWhenNothingSitsBetweenTheAnchorAndTheGivenDay() {
        val anchor = LocalDate(2026, 1, 1)

        assertNull(RecurrenceEngine.previousOccurrence(dailyRule(), anchor, anchor))
    }

    @Test
    fun retargetingATimestampKeepsTheTimeOfDayAndReplacesTheDate() {
        val original = LocalDateTime(2026, 3, 10, 14, 30, 15)
            .toInstant(TimeZone.UTC)
            .toEpochMilliseconds()

        val retargeted = RecurrenceEngine.retargetTimestampToDate(original, LocalDate(2026, 7, 4))

        val retargetedDateTime = kotlin.time.Instant
            .fromEpochMilliseconds(retargeted)
            .toLocalDateTime(TimeZone.UTC)

        assertEquals(LocalDateTime(2026, 7, 4, 14, 30, 15), retargetedDateTime)
    }

    @Test
    fun retargetingKeepsTheWallClockTimeAcrossADaylightSavingChange() {
        val newYork = TimeZone.of("America/New_York")
        val winterTimestamp = LocalDateTime(2026, 1, 15, 14, 30, 0)
            .toInstant(newYork)
            .toEpochMilliseconds()

        val summerTimestamp = RecurrenceEngine.retargetTimestampToDate(
            originalTimestamp = winterTimestamp,
            newDate = LocalDate(2026, 7, 15),
            timeZone = newYork
        )

        val summerDateTime = kotlin.time.Instant
            .fromEpochMilliseconds(summerTimestamp)
            .toLocalDateTime(newYork)

        assertEquals(LocalDateTime(2026, 7, 15, 14, 30, 0), summerDateTime)
    }

    @Test
    fun monthlyByWeekdayFollowsTheSecondTuesdayAndTheLastFridayAcrossMonthsOfDifferentLengths() {
        val secondTuesday = RecurrenceRule(RecurrenceFrequency.MONTHLY, monthlyKind = MonthlyRepeatKind.WEEKDAY_POSITION)
        val lastFriday = RecurrenceRule(RecurrenceFrequency.MONTHLY, monthlyKind = MonthlyRepeatKind.LAST_WEEKDAY)
        val everyOtherSecondTuesday = secondTuesday.copy(interval = 2)

        assertEquals(
            listOf(LocalDate(2026, 11, 10), LocalDate(2026, 12, 8), LocalDate(2027, 1, 12), LocalDate(2027, 2, 9), LocalDate(2027, 3, 9)),
            RecurrenceEngine.occurrenceDatesInRange(secondTuesday, LocalDate(2026, 11, 10), LocalDate(2026, 11, 1), LocalDate(2027, 3, 31))
        )
        assertEquals(
            listOf(LocalDate(2026, 10, 30), LocalDate(2026, 11, 27), LocalDate(2026, 12, 25), LocalDate(2027, 1, 29)),
            RecurrenceEngine.occurrenceDatesInRange(lastFriday, LocalDate(2026, 10, 30), LocalDate(2026, 10, 1), LocalDate(2027, 1, 31))
        )
        assertEquals(
            listOf(LocalDate(2026, 11, 10), LocalDate(2027, 1, 12), LocalDate(2027, 3, 9)),
            RecurrenceEngine.occurrenceDatesInRange(everyOtherSecondTuesday, LocalDate(2026, 11, 10), LocalDate(2026, 11, 1), LocalDate(2027, 3, 31))
        )
    }
}
