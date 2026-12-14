package com.emberr.domain.model

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

sealed interface ScopedDeletePlan {
    data object WholeSeries : ScopedDeletePlan
    data object OneOccurrence : ScopedDeletePlan
    data class EndSeriesBefore(val lastKeptOccurrence: LocalDate) : ScopedDeletePlan
    data class StartSeriesAfter(val firstKeptOccurrence: LocalDate) : ScopedDeletePlan
}

sealed interface ScopedEditPlan {
    data object WholeSeries : ScopedEditPlan
    data object OneOccurrence : ScopedEditPlan
    data class SplitOffFuture(val lastKeptOccurrence: LocalDate) : ScopedEditPlan
    data class SplitOffPast(val firstKeptOccurrence: LocalDate) : ScopedEditPlan
}

sealed interface ScopedMovePlan {
    data object OneOccurrence : ScopedMovePlan
    data class WholeSeries(val shift: RecurrenceSeriesShift) : ScopedMovePlan
    data class SplitOffFuture(val lastKeptOccurrence: LocalDate, val shift: RecurrenceSeriesShift) : ScopedMovePlan
    data class SplitOffPast(val firstKeptOccurrence: LocalDate, val shift: RecurrenceSeriesShift) : ScopedMovePlan
}

fun planScopedDelete(rule: RecurrenceRule, anchor: LocalDate, occurrence: LocalDate, scope: RecurrenceEditScope): ScopedDeletePlan =
    when (scope) {
        RecurrenceEditScope.ALL_OCCURRENCES -> ScopedDeletePlan.WholeSeries
        RecurrenceEditScope.THIS_OCCURRENCE -> ScopedDeletePlan.OneOccurrence
        RecurrenceEditScope.ALL_FUTURE_OCCURRENCES ->
            RecurrenceEngine.previousOccurrence(rule, anchor, before = occurrence)
                ?.let { previous -> ScopedDeletePlan.EndSeriesBefore(previous) }
                ?: ScopedDeletePlan.WholeSeries
        RecurrenceEditScope.ALL_PAST_OCCURRENCES ->
            RecurrenceEngine.nextOccurrence(rule, anchor, after = occurrence)
                ?.let { next -> ScopedDeletePlan.StartSeriesAfter(next) }
                ?: ScopedDeletePlan.WholeSeries
    }

fun planScopedEdit(rule: RecurrenceRule, anchor: LocalDate, occurrence: LocalDate, scope: RecurrenceEditScope): ScopedEditPlan =
    when (scope) {
        RecurrenceEditScope.ALL_OCCURRENCES -> ScopedEditPlan.WholeSeries
        RecurrenceEditScope.THIS_OCCURRENCE -> ScopedEditPlan.OneOccurrence
        RecurrenceEditScope.ALL_FUTURE_OCCURRENCES ->
            RecurrenceEngine.previousOccurrence(rule, anchor, before = occurrence)
                ?.let { previous -> ScopedEditPlan.SplitOffFuture(previous) }
                ?: ScopedEditPlan.WholeSeries
        RecurrenceEditScope.ALL_PAST_OCCURRENCES ->
            RecurrenceEngine.nextOccurrence(rule, anchor, after = occurrence)
                ?.let { next -> ScopedEditPlan.SplitOffPast(next) }
                ?: ScopedEditPlan.WholeSeries
    }

fun planScopedMove(
    rule: RecurrenceRule,
    anchor: LocalDate,
    draggedOccurrence: LocalDate,
    targetDate: LocalDate,
    scope: RecurrenceEditScope
): ScopedMovePlan {
    val wholeSeriesMove = { ScopedMovePlan.WholeSeries(shiftRecurringSeries(rule, anchor, draggedOccurrence, targetDate)) }
    return when (scope) {
        RecurrenceEditScope.THIS_OCCURRENCE -> ScopedMovePlan.OneOccurrence
        RecurrenceEditScope.ALL_OCCURRENCES -> wholeSeriesMove()
        RecurrenceEditScope.ALL_FUTURE_OCCURRENCES ->
            RecurrenceEngine.previousOccurrence(rule, anchor, before = draggedOccurrence)
                ?.let { previous ->
                    ScopedMovePlan.SplitOffFuture(previous, shiftRecurringSeries(rule, draggedOccurrence, draggedOccurrence, targetDate))
                }
                ?: wholeSeriesMove()
        RecurrenceEditScope.ALL_PAST_OCCURRENCES ->
            RecurrenceEngine.nextOccurrence(rule, anchor, after = draggedOccurrence)
                ?.let { next ->
                    val pastRule = rule.copy(untilDateString = draggedOccurrence.toString())
                    ScopedMovePlan.SplitOffPast(next, shiftRecurringSeries(pastRule, anchor, draggedOccurrence, targetDate))
                }
                ?: wholeSeriesMove()
    }
}

fun <Change> RecurrenceSeriesShift.changesWithShiftedOnesFirst(changes: List<Change>, occurrenceDateOf: (Change) -> LocalDate): List<Change> =
    changes.sortedByDescending { change ->
        val occurrenceDate = occurrenceDateOf(change)
        shiftedOccurrenceDate(occurrenceDate) != occurrenceDate
    }

fun RecurrenceSeriesShift.shiftedOverrideTimestamp(occurrenceDate: LocalDate, overrideTimestamp: Long): Long {
    val shownOn = Instant.fromEpochMilliseconds(overrideTimestamp).toLocalDateTime(TimeZone.currentSystemDefault()).date
    val daysMoved = occurrenceDate.daysUntil(shiftedOccurrenceDate(occurrenceDate))
    return RecurrenceEngine.retargetTimestampToDate(overrideTimestamp, shownOn.plus(daysMoved, DateTimeUnit.DAY))
}
