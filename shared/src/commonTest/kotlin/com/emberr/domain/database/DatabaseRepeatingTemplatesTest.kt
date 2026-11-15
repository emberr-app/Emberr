package com.emberr.domain.database

import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseRepeatFrequency
import com.emberr.domain.model.DatabaseTemplateRepeat
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals

class DatabaseRepeatingTemplatesTest {

    private val saturday = LocalDate(2026, 10, 3)
    private val sunday = LocalDate(2026, 10, 4)
    private val monday = LocalDate(2026, 10, 5)
    private val wednesday = LocalDate(2026, 10, 7)
    private val sundayMorning = LocalDateTime(sunday, LocalTime(7, 0))
    private val eightAm = LocalTime(8, 0)

    private fun repeat(frequency: DatabaseRepeatFrequency, isoDays: List<Int> = emptyList()) =
        DatabaseTemplateRepeat(frequency = frequency, startsOn = saturday, isoDaysOfWeek = isoDays)

    private val journal = DatabaseBlock(id = "block", databaseId = "journal", updatedAt = 100L)

    @Test
    fun eachFrequencyRepeatsOnItsOwnDays() {
        assertEquals(listOf(true, true, true, true), listOf(saturday, sunday, monday, wednesday).map { repeat(DatabaseRepeatFrequency.DAILY).occursOn(it) })
        assertEquals(listOf(false, false, true, true), listOf(saturday, sunday, monday, wednesday).map { repeat(DatabaseRepeatFrequency.WEEKDAYS).occursOn(it) })
        assertEquals(
            listOf(false, false, true, true),
            listOf(saturday, sunday, monday, wednesday).map { repeat(DatabaseRepeatFrequency.WEEKLY, isoDays = listOf(1, 3)).occursOn(it) }
        )
        assertEquals(
            listOf(true, false, true),
            listOf(saturday, LocalDate(2026, 10, 4), LocalDate(2026, 11, 3)).map { repeat(DatabaseRepeatFrequency.MONTHLY).occursOn(it) }
        )
    }

    @Test
    fun aRowWithATimeIsOnlyDueOnceThatTimeHasCome() {
        val withRepeat = journal.withTemplateRepeat("daily-log", repeat(DatabaseRepeatFrequency.DAILY).copy(time = eightAm))

        assertEquals(emptyList(), withRepeat.repeatedRowsDueAt(LocalDateTime(sunday, LocalTime(7, 59))))
        assertEquals(1, withRepeat.repeatedRowsDueAt(LocalDateTime(sunday, eightAm)).size)
        assertEquals(1, withRepeat.repeatedRowsDueAt(LocalDateTime(sunday, LocalTime(22, 0))).size)
    }

    @Test
    fun theNextCheckIsTheNextRepeatTimeTodayOrElseMidnight() {
        val withRepeats = journal
            .withTemplateRepeat("daily-log", repeat(DatabaseRepeatFrequency.DAILY).copy(time = eightAm))
            .withTemplateRepeat("evening-review", repeat(DatabaseRepeatFrequency.DAILY).copy(time = LocalTime(20, 30)))

        val laterTimesInTheMorning = withRepeats.laterRepeatTimesToday(sundayMorning)
        val laterTimesAtNight = withRepeats.laterRepeatTimesToday(LocalDateTime(sunday, LocalTime(21, 0)))

        assertEquals(LocalDateTime(sunday, eightAm), nextRepeatCheckAfter(sundayMorning, laterTimesInTheMorning))
        assertEquals(LocalDateTime(monday, LocalTime(0, 0)), nextRepeatCheckAfter(sundayMorning, laterTimesAtNight))
    }

    @Test
    fun aRepeatSetUpAfterTodaysTimeStartsTomorrow() {
        val setUpInTheAfternoon = repeatStartingNow(DatabaseRepeatFrequency.DAILY, emptyList(), eightAm, LocalDateTime(saturday, LocalTime(15, 0)))
        val setUpEarly = repeatStartingNow(DatabaseRepeatFrequency.DAILY, emptyList(), eightAm, LocalDateTime(saturday, LocalTime(6, 0)))
        val setUpWithoutATime = repeatStartingNow(DatabaseRepeatFrequency.DAILY, emptyList(), null, LocalDateTime(saturday, LocalTime(15, 0)))

        assertEquals(listOf(false, true), listOf(saturday, sunday).map { setUpInTheAfternoon.occursOn(it) })
        assertEquals(true, setUpEarly.occursOn(saturday))
        assertEquals(true, setUpWithoutATime.occursOn(saturday))
    }

    @Test
    fun changingTheTimeOfARepeatStartedTodaySkipsTodayOnlyWhenTheNewTimeHasAlreadyPassed() {
        val startedToday = repeat(DatabaseRepeatFrequency.DAILY).copy(startsOn = sunday)
        val startedEarlier = repeat(DatabaseRepeatFrequency.DAILY).copy(skipsFirstDay = true)
        val tenAm = LocalDateTime(sunday, LocalTime(10, 0))

        assertEquals(true, startedToday.withTime(LocalTime(9, 0), tenAm).skipsFirstDay)
        assertEquals(false, startedToday.withTime(LocalTime(11, 0), tenAm).skipsFirstDay)
        assertEquals(true, startedEarlier.withTime(LocalTime(11, 0), tenAm).skipsFirstDay)
    }
}
