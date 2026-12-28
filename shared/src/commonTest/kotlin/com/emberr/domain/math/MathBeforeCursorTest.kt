// Tests that typed math is found and answered, and that dates, phone numbers and half-read math are left alone.
package com.emberr.domain.math

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Covers finding a calculation before the cursor and what accepting its answer writes. */
class MathBeforeCursorTest {

    /** The text after accepting the answer at the end of the typed text, or null when no answer shows. */
    private fun accepted(text: String, decimalSeparator: Char = '.'): String? =
        mathAnswerBefore(text, text.length, decimalSeparator)?.acceptedIn(text)

    /** Math is replaced by its answer, or kept when it ends with an equals sign. */
    @Test
    fun answersTypedMath() {
        assertEquals("4", accepted("2 + 2"))
        assertEquals("7", accepted("10-3"))
        assertEquals("-700", accepted("500-1200"))
        assertEquals("0", accepted("0.1 + 0.2 - 0.3"))
        assertEquals("20", accepted("2 × (3 + 7)"))
        assertEquals("I paid 35", accepted("I paid 20+15"))
        assertEquals("Lunch - 35", accepted("Lunch - 20 + 15"))
        assertEquals("2 + 2 = 4", accepted("2 + 2 ="))
        assertEquals("10-3=7", accepted("10-3="))
    }

    /** Text that only looks like math, or is only part of a calculation, gets no answer. */
    @Test
    fun leavesOtherTextAlone() {
        val textsWithoutAnAnswer = listOf(
            "2026-12-28", "28/12/2026", "555-123-4567", "020-7946-0958",
            "https://emberr.app/?id=10-3", "covid-19/2", "42", "-4", "2 + 2 = 4", "5 / 0",
            "2 * (3 + 4", "50% - 5 + 2", "1 000 + 5", "1/1000000000"
        )
        for (text in textsWithoutAnAnswer) assertNull(accepted(text), text)
    }

    /** Numbers are read and written with the language's decimal separator. */
    @Test
    fun followsTheDecimalSeparator() {
        assertEquals("4,5", accepted("2,5 + 2", decimalSeparator = ','))
        assertEquals("1501", accepted("1.500 + 1", decimalSeparator = ','))
        assertEquals("1500.5", accepted("1,500 + 0.5"))
        assertNull(accepted("1,2 + 3"))
    }

    /** In the middle of a sentence only the math before the cursor changes, and a half-passed number is left alone. */
    @Test
    fun answersInTheMiddleOfASentence() {
        val text = "I paid 20+15 for lunch"
        val cursor = "I paid 20+15".length
        assertEquals("I paid 35 for lunch", mathAnswerBefore(text, cursor, '.')?.acceptedIn(text))
        assertNull(mathAnswerBefore(text, cursor - 1, '.'))
    }
}
