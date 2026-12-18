// Turning a database calculation result into the text that the table's calculation row and group headings show.
package com.emberr.presentation.shared.editor.blockViews.database

import androidx.compose.runtime.Composable
import com.emberr.domain.database.DatabaseCalculationResult
import com.emberr.domain.database.formatCalculatedNumber
import com.emberr.domain.database.textFor
import com.emberr.domain.model.DatabaseNumberFormat
import com.emberr.domain.util.format.decimalText
import com.emberr.presentation.shared.editor.blockViews.property.formatPropertyDate
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.database_calculation_none
import emberr.shared.generated.resources.database_day_count
import emberr.shared.generated.resources.database_percent_value
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private const val TenthsPerPercent = 10.0
private const val PercentMaxFractionDigits = 1

/** Returns the result as text, written in [numberFormat] when it is a number and the column has a number format. */
@Composable
internal fun DatabaseCalculationResult.displayTextIn(numberFormat: DatabaseNumberFormat?): String {
    if (this is DatabaseCalculationResult.NumberValue && number != null && numberFormat != null) {
        return numberFormat.textFor(number)
    }
    return displayText()
}

/** Returns the result as plain text: a count, a percent with one decimal, a number, a date or a number of days. */
@Composable
internal fun DatabaseCalculationResult.displayText(): String = when (this) {
    is DatabaseCalculationResult.Count -> value.toString()
    is DatabaseCalculationResult.Percent -> {
        val percentNumber = decimalText(tenthsOfAPercent / TenthsPerPercent, minimumFractionDigits = 0, maximumFractionDigits = PercentMaxFractionDigits)
        stringResource(Res.string.database_percent_value, percentNumber)
    }
    is DatabaseCalculationResult.NumberValue -> {
        if (number == null) stringResource(Res.string.database_calculation_none) else formatCalculatedNumber(number)
    }
    is DatabaseCalculationResult.DateValue -> {
        if (date == null) stringResource(Res.string.database_calculation_none) else formatPropertyDate(date)
    }
    is DatabaseCalculationResult.DayCount -> {
        if (days == null) stringResource(Res.string.database_calculation_none) else pluralStringResource(Res.plurals.database_day_count, days, days)
    }
}
