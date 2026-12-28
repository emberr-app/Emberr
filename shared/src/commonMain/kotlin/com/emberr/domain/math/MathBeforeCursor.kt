// Finds a calculation typed right before the cursor, such as "20 + 15", and works out its answer.
package com.emberr.domain.math

import com.emberr.domain.database.FormulaException
import com.emberr.domain.database.FormulaExpression
import com.emberr.domain.database.FormulaValue
import com.emberr.domain.database.evaluateFormula
import com.emberr.domain.database.parseFormula
import kotlinx.datetime.LocalDate
import kotlin.math.abs

private const val LONGEST_MATH_TEXT = 200
private const val LARGEST_EXACT_ANSWER = 1e15
private const val MINUS_SIGNS = "-\u2212"
private const val OPERATORS = "+*/×÷$MINUS_SIGNS"
private const val MATH_CHARACTERS = "0123456789$OPERATORS.,() "
private const val SKIPPED_WHEN_LOOKING_BACK = " (\$€£¥₹"
private const val CHARACTERS_THAT_JOIN_A_NUMBER = "_.,#@)"

private val DateText = Regex(
    "(?<![0-9])(?:[0-9]{4}-[0-9]{1,2}-[0-9]{1,2}|[0-9]{4}/[0-9]{1,2}/[0-9]{1,2}|" +
        "[0-9]{1,2}-[0-9]{1,2}-[0-9]{4}|[0-9]{1,2}/[0-9]{1,2}/(?:[0-9]{4}|[0-9]{2}))(?![0-9])"
)
private val PhoneText = Regex("(?<![0-9])[0-9]{3}-[0-9]{3}-[0-9]{4}(?![0-9])|(?<![0-9.,])0[0-9]+-[0-9]")
private val ThreeDigitGroup = Regex("[0-9]{3}(?![0-9])")

/** Typed math has no dates in it, but the formula evaluator asks for today's date. */
private val UnusedToday = LocalDate(2000, 1, 1)

/** The answer to the calculation before the cursor: the text it replaces, the text to put there and the hint to show meanwhile. */
data class MathAnswer(
    val replacedStart: Int,
    val replacedEnd: Int,
    val insertedText: String,
    val hintText: String
) {
    /** The block's text once the answer is accepted. */
    fun acceptedIn(text: String): String = text.replaceRange(replacedStart, replacedEnd, insertedText)

    /** Where the cursor goes once the answer is accepted. */
    val cursorAfter: Int get() = replacedStart + insertedText.length
}

/** Works out the calculation that ends at the cursor, or returns null when the text there isn't one. */
fun mathAnswerBefore(text: String, cursor: Int, decimalSeparator: Char): MathAnswer? {
    if (cursor !in 1..text.length) return null

    val textBeforeCursor = text.substring(0, cursor)
    val trimmedText = textBeforeCursor.trimEnd(' ')
    val endsWithEquals = trimmedText.endsWith('=')
    val mathEnd = if (endsWithEquals) trimmedText.dropLast(1).trimEnd(' ').length else cursor
    val lastMathCharacter = text.getOrNull(mathEnd - 1)
    if (!isMathDigit(lastMathCharacter) && lastMathCharacter != ')') return null
    if (mathContinuesAfter(text, cursor, endsWithEquals)) return null

    for (start in earliestMathStart(text, mathEnd) until mathEnd) {
        if (!canStartMath(text, start)) continue
        val number = answerOf(text.substring(start, mathEnd), decimalSeparator) ?: continue
        val answer = answerText(number, decimalSeparator) ?: return null
        return if (endsWithEquals) answerAfterEquals(textBeforeCursor, answer) else answerReplacingMath(start, cursor, answer)
    }
    return null
}

/** The answer that takes the place of the typed math, turning "2 + 2" into "4". */
private fun answerReplacingMath(mathStart: Int, cursor: Int, answer: String): MathAnswer =
    MathAnswer(mathStart, cursor, insertedText = answer, hintText = " = $answer")

/** The answer that goes after a typed equals sign, spaced the way the math before it is. */
private fun answerAfterEquals(textBeforeCursor: String, answer: String): MathAnswer {
    val cursor = textBeforeCursor.length
    val needsSpace = textBeforeCursor.endsWith(" =")
    val spacedAnswer = if (needsSpace) " $answer" else answer
    return MathAnswer(cursor, cursor, insertedText = spacedAnswer, hintText = spacedAnswer)
}

/** Walks back from the end over characters a calculation can hold. */
private fun earliestMathStart(text: String, mathEnd: Int): Int {
    val earliestAllowed = maxOf(0, mathEnd - LONGEST_MATH_TEXT)
    var start = mathEnd
    while (start > earliestAllowed && text[start - 1] in MATH_CHARACTERS) start--
    return start
}

/** Whether the text after the cursor belongs to the same number or calculation, or already gives the answer. */
private fun mathContinuesAfter(text: String, cursor: Int, endsWithEquals: Boolean): Boolean {
    val nextCharacter = text.getOrNull(cursor) ?: return false
    if (nextCharacter.isLetterOrDigit()) return true
    val isDecimalPart = (nextCharacter == '.' || nextCharacter == ',') && isMathDigit(text.getOrNull(cursor + 1))
    if (isDecimalPart) return true

    val nextVisibleCharacter = text.substring(cursor).firstOrNull { it != ' ' } ?: return false
    val alreadyAnswered = endsWithEquals && isMathDigit(nextVisibleCharacter)
    return alreadyAnswered || nextVisibleCharacter in OPERATORS || nextVisibleCharacter == '=' || nextVisibleCharacter == '%'
}

/** Whether a whole calculation can begin here, and not in the middle of a word, number, link or longer calculation. */
private fun canStartMath(text: String, start: Int): Boolean {
    val firstCharacter = text[start]
    val secondCharacter = text.getOrNull(start + 1)
    val isNegativeNumber = firstCharacter in MINUS_SIGNS && (isMathDigit(secondCharacter) || secondCharacter == '(')
    if (!isMathDigit(firstCharacter) && firstCharacter != '(' && !isNegativeNumber) return false

    val characterBefore = text.getOrNull(start - 1) ?: return true
    if (characterBefore.isLetterOrDigit() || characterBefore in CHARACTERS_THAT_JOIN_A_NUMBER) return false

    val followsDigit = isMathDigit(text.getOrNull(start - 2))
    val isClockTime = characterBefore == ':' && followsDigit
    val isThousandsGroup = characterBefore == ' ' && followsDigit && ThreeDigitGroup.matchesAt(text, start)
    if (isClockTime || isThousandsGroup) return false

    return !isInsideWebLink(text, start) && !continuesEarlierMath(text, start)
}

/** Whether the word this position is in started as a web address. */
private fun isInsideWebLink(text: String, position: Int): Boolean {
    val wordSoFar = text.substring(0, position).takeLastWhile { !it.isWhitespace() }
    return "://" in wordSoFar || wordSoFar.startsWith("www.")
}

/** Whether an operator comes before this position, so starting here would answer only part of a calculation. */
private fun continuesEarlierMath(text: String, start: Int): Boolean {
    val operatorIndex = text.substring(0, start).indexOfLast { it !in SKIPPED_WHEN_LOOKING_BACK }
    if (operatorIndex == -1) return false
    val operator = text[operatorIndex]
    if (operator == '%') return true
    return operator in OPERATORS && !isDashBetweenWords(text, operatorIndex)
}

/** Whether the dash separates text, as in "Lunch - 20 + 15", instead of subtracting. */
private fun isDashBetweenWords(text: String, dashIndex: Int): Boolean {
    if (text[dashIndex] !in MINUS_SIGNS || text.getOrNull(dashIndex + 1) != ' ') return false
    val textBeforeDash = text.substring(0, dashIndex)
    if (textBeforeDash.isBlank()) return true
    return textBeforeDash.endsWith(' ') && textBeforeDash.trimEnd().last().isLetter()
}

/** Calculates the text, or returns null when it isn't a full calculation or looks like a date or phone number. */
private fun answerOf(mathText: String, decimalSeparator: Char): Double? {
    if (DateText.containsMatchIn(mathText) || PhoneText.containsMatchIn(mathText)) return null

    val formulaText = withPlainNumbers(mathText, decimalSeparator)
        .replace('×', '*')
        .replace('÷', '/')
        .replace('\u2212', '-')
    val expression = try {
        parseFormula(formulaText)
    } catch (_: FormulaException) {
        return null
    }
    if (!hasOperation(expression)) return null

    val value = evaluateFormula(expression, UnusedToday) { FormulaValue.Empty }
    if (value !is FormulaValue.NumberValue || abs(value.number) >= LARGEST_EXACT_ANSWER) return null
    return value.number
}

/** Whether there is something to calculate, not just a lone number. */
private fun hasOperation(expression: FormulaExpression): Boolean = when (expression) {
    is FormulaExpression.Operation -> true
    is FormulaExpression.Negation -> hasOperation(expression.operand)
    else -> false
}
