// Reads and writes the numbers of a typed calculation the way the current language writes them.
package com.emberr.domain.math

import com.emberr.domain.database.formulaNumberText
import com.emberr.domain.util.format.decimalText
import kotlin.math.abs

private const val NUMBER_WITH_DECIMALS = 0.5
private const val LARGEST_ROUNDING_ERROR = 1e-12
private val NumberPattern = Regex("[0-9.,]+")
private val NumberWithCommaGroups = Regex("[0-9]{1,3}(?:,[0-9]{3})+(?:\\.[0-9]+)?")
private val NumberWithPointGroups = Regex("[0-9]{1,3}(?:\\.[0-9]{3})+(?:,[0-9]+)?")

/** The character between whole and decimal digits in the current language: a comma or a point. */
fun currentDecimalSeparator(): Char {
    val sampleText = decimalText(NUMBER_WITH_DECIMALS, minimumFractionDigits = 1, maximumFractionDigits = 1)
    return if (',' in sampleText) ',' else '.'
}

/** Whether the character is a digit the formula parser and the date and phone checks understand. */
internal fun isMathDigit(character: Char?): Boolean = character != null && character in '0'..'9'

/** Rewrites every number so the formula parser can read it; a number it can't make sense of stays as typed and fails to parse. */
internal fun withPlainNumbers(mathText: String, decimalSeparator: Char): String =
    NumberPattern.replace(mathText) { number -> plainNumber(number.value, decimalSeparator) }

/** Drops the thousands separators of one number and makes its decimal separator a point. */
private fun plainNumber(numberText: String, decimalSeparator: Char): String {
    val usesDecimalComma = decimalSeparator == ','
    val groupSeparator = if (usesDecimalComma) '.' else ','
    val groupedNumber = if (usesDecimalComma) NumberWithPointGroups else NumberWithCommaGroups

    if (groupedNumber.matches(numberText)) {
        return numberText.replace(groupSeparator.toString(), "").replace(decimalSeparator, '.')
    }
    if (groupSeparator in numberText) return numberText
    return numberText.replace(decimalSeparator, '.')
}

/** Writes an answer rounded like database formulas, or returns null when it is so small that it would wrongly show as 0. */
internal fun answerText(number: Double, decimalSeparator: Char): String? {
    val roundedText = formulaNumberText(number)
    val isTooSmallToShow = roundedText == "0" && abs(number) > LARGEST_ROUNDING_ERROR
    if (isTooSmallToShow) return null
    return roundedText.replace('.', decimalSeparator)
}
