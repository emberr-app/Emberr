package com.emberr.presentation.calendar

import androidx.compose.runtime.Composable
import com.emberr.domain.model.MonthlyRepeatKind
import com.emberr.domain.model.weekdayPositionInMonth
import com.emberr.domain.util.time.weekdayName
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar_monthly_on_day
import emberr.shared.generated.resources.calendar_monthly_on_first_weekday
import emberr.shared.generated.resources.calendar_monthly_on_fourth_weekday
import emberr.shared.generated.resources.calendar_monthly_on_last_weekday
import emberr.shared.generated.resources.calendar_monthly_on_second_weekday
import emberr.shared.generated.resources.calendar_monthly_on_third_weekday
import emberr.shared.generated.resources.calendar_repeat_on_day_of_month
import emberr.shared.generated.resources.calendar_repeat_on_first_weekday
import emberr.shared.generated.resources.calendar_repeat_on_fourth_weekday
import emberr.shared.generated.resources.calendar_repeat_on_last_weekday
import emberr.shared.generated.resources.calendar_repeat_on_second_weekday
import emberr.shared.generated.resources.calendar_repeat_on_third_weekday
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun monthlyRepeatSentence(repeatText: String, kind: MonthlyRepeatKind, anchorDate: LocalDate): String =
    if (kind == MonthlyRepeatKind.DAY_OF_MONTH) {
        stringResource(Res.string.calendar_repeat_on_day_of_month, repeatText, anchorDate.day)
    } else {
        stringResource(sentenceFor(kind, anchorDate), repeatText, weekdayName(anchorDate.dayOfWeek))
    }

@Composable
internal fun monthlyRepeatChoiceLabel(kind: MonthlyRepeatKind, anchorDate: LocalDate): String =
    if (kind == MonthlyRepeatKind.DAY_OF_MONTH) {
        stringResource(Res.string.calendar_monthly_on_day, anchorDate.day)
    } else {
        stringResource(choiceLabelFor(kind, anchorDate), weekdayName(anchorDate.dayOfWeek))
    }

private fun sentenceFor(kind: MonthlyRepeatKind, anchorDate: LocalDate): StringResource =
    if (kind == MonthlyRepeatKind.LAST_WEEKDAY) {
        Res.string.calendar_repeat_on_last_weekday
    } else {
        when (anchorDate.weekdayPositionInMonth()) {
            1 -> Res.string.calendar_repeat_on_first_weekday
            2 -> Res.string.calendar_repeat_on_second_weekday
            3 -> Res.string.calendar_repeat_on_third_weekday
            else -> Res.string.calendar_repeat_on_fourth_weekday
        }
    }

private fun choiceLabelFor(kind: MonthlyRepeatKind, anchorDate: LocalDate): StringResource =
    if (kind == MonthlyRepeatKind.LAST_WEEKDAY) {
        Res.string.calendar_monthly_on_last_weekday
    } else {
        when (anchorDate.weekdayPositionInMonth()) {
            1 -> Res.string.calendar_monthly_on_first_weekday
            2 -> Res.string.calendar_monthly_on_second_weekday
            3 -> Res.string.calendar_monthly_on_third_weekday
            else -> Res.string.calendar_monthly_on_fourth_weekday
        }
    }
