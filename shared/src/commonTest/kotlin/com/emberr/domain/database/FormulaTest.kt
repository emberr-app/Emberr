package com.emberr.domain.database

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.message_formula_cannot_compare
import emberr.shared.generated.resources.message_formula_divide_by_zero
import emberr.shared.generated.resources.message_formula_ends_too_early
import emberr.shared.generated.resources.message_formula_expected_number
import emberr.shared.generated.resources.message_formula_kind_number
import emberr.shared.generated.resources.message_formula_kind_text
import emberr.shared.generated.resources.message_formula_missing_closing_quote
import emberr.shared.generated.resources.message_formula_missing_symbol
import emberr.shared.generated.resources.message_formula_needs_no_values
import emberr.shared.generated.resources.message_formula_needs_values
import emberr.shared.generated.resources.message_formula_needs_whole_number
import emberr.shared.generated.resources.message_formula_no_property_named
import emberr.shared.generated.resources.message_formula_piece_symbol
import emberr.shared.generated.resources.message_formula_prop_needs_name
import emberr.shared.generated.resources.message_formula_unexpected
import emberr.shared.generated.resources.message_formula_unit_must_be
import emberr.shared.generated.resources.message_formula_unknown_function
import emberr.shared.generated.resources.message_formula_unknown_word
import org.jetbrains.compose.resources.StringResource

class FormulaTest {

    private val today = LocalDate(2026, 9, 28)
    private val properties = mapOf(
        "Price" to FormulaValue.NumberValue(12.5),
        "Quantity" to FormulaValue.NumberValue(4.0),
        "Name" to FormulaValue.TextValue("Tea"),
        "Done" to FormulaValue.BooleanValue(true),
        "Due Date" to FormulaValue.DateValue(LocalDate(2026, 10, 5)),
        "Blank" to FormulaValue.Empty
    )

    private fun resultOf(formula: String): FormulaValue =
        evaluateFormula(parseFormula(formula), today) { name -> properties[name] ?: throw FormulaException(formulaPhrase(Res.string.message_formula_no_property_named, name)) }

    private fun problemIn(formula: String): FormulaMessage = assertFailsWith<FormulaException> { parseFormula(formula) }.problem

    private fun errorOf(resource: StringResource, vararg arguments: Any) = FormulaValue.Error(formulaPhrase(resource, *arguments))

    private fun number(value: Double) = FormulaValue.NumberValue(value)
    private fun text(value: String) = FormulaValue.TextValue(value)
    private fun yesOrNo(value: Boolean) = FormulaValue.BooleanValue(value)
    private fun date(year: Int, month: Int, day: Int) = FormulaValue.DateValue(LocalDate(year, month, day))

    @Test
    fun mathFollowsTheUsualOrderOfOperations() {
        assertEquals(number(14.0), resultOf("2 + 3 * 4"))
        assertEquals(number(20.0), resultOf("(2 + 3) * 4"))
        assertEquals(number(-1.0), resultOf("-(3 - 2)"))
        assertEquals(number(2.5), resultOf("10 / 4"))
    }

    @Test
    fun ifOnlyWorksOutTheBranchItPicks() {
        assertEquals(text("Finished"), resultOf("""if(prop("Done"), "Finished", 1 / 0)"""))
        assertEquals(number(0.0), resultOf("""if(prop("Blank"), 1, 0)"""))
    }

    @Test
    fun comparingWithAnEmptyValueIsAlwaysFalse() {
        assertEquals(yesOrNo(false), resultOf("""prop("Blank") < 5"""))
        assertEquals(yesOrNo(false), resultOf("""prop("Blank") > 5"""))
    }

    @Test
    fun dateFunctionsWork() {
        assertEquals(date(2026, 9, 28), resultOf("now()"))
        assertEquals(date(2026, 11, 5), resultOf("""dateAdd(prop("Due Date"), 1, "month")"""))
        assertEquals(date(2026, 9, 26), resultOf("""dateAdd(now(), -2, "days")"""))
        assertEquals(number(7.0), resultOf("""dateBetween(prop("Due Date"), now(), "days")"""))
        assertEquals(number(1.0), resultOf("""dateBetween(prop("Due Date"), now(), "weeks")"""))
        assertEquals(number(-7.0), resultOf("""dateBetween(now(), prop("Due Date"), "days")"""))
    }

    @Test
    fun quotesInsideTextCanBeEscaped() {
        assertEquals(text("say \"hi\""), resultOf("\"say \\\"hi\\\"\""))
    }

    @Test
    fun numbersShowWithoutNeedlessDecimals() {
        assertEquals("4", number(4.0).displayText)
        assertEquals("0.3", resultOf("0.1 + 0.2").displayText)
        assertEquals("0.33333333", resultOf("1 / 3").displayText)
        assertEquals("-0.5", number(-0.5).displayText)
    }

    @Test
    fun mistakesInTheFormulaTextAreExplained() {
        assertEquals(formulaPhrase(Res.string.message_formula_missing_symbol, ")"), problemIn("""prop("Price" * 2"""))
        assertEquals(formulaPhrase(Res.string.message_formula_ends_too_early), problemIn("2 +"))
        assertEquals(formulaPhrase(Res.string.message_formula_unknown_function, "sum"), problemIn("sum(1, 2)"))
        assertEquals(
            FormulaMessage.Counted(Res.plurals.message_formula_needs_values, 3, listOf("if", 3)),
            problemIn("if(true, 1)")
        )
        assertEquals(formulaPhrase(Res.string.message_formula_needs_no_values, "now"), problemIn("now(1)"))
        assertEquals(formulaPhrase(Res.string.message_formula_unknown_word, "Price"), problemIn("Price * 2"))
        assertEquals(formulaPhrase(Res.string.message_formula_missing_closing_quote), problemIn("\"open"))
        assertEquals(
            formulaPhrase(Res.string.message_formula_unexpected, formulaPhrase(Res.string.message_formula_piece_symbol, "=")),
            problemIn("2 = 2")
        )
        assertEquals(formulaPhrase(Res.string.message_formula_prop_needs_name), problemIn("prop(2)"))
    }

    @Test
    fun mistakesWhileCalculatingBecomeErrorValues() {
        assertEquals(errorOf(Res.string.message_formula_divide_by_zero), resultOf("1 / 0"))
        assertEquals(
            errorOf(Res.string.message_formula_expected_number, formulaPhrase(Res.string.message_formula_kind_text)),
            resultOf("""prop("Name") * 2""")
        )
        assertEquals(
            errorOf(
                Res.string.message_formula_cannot_compare,
                formulaPhrase(Res.string.message_formula_kind_number),
                formulaPhrase(Res.string.message_formula_kind_text)
            ),
            resultOf("""1 < "a"""")
        )
        assertEquals(errorOf(Res.string.message_formula_unit_must_be), resultOf("""dateAdd(now(), 1, "hours")"""))
        assertEquals(errorOf(Res.string.message_formula_needs_whole_number, "dateAdd"), resultOf("""dateAdd(now(), 1.5, "days")"""))
    }

    @Test
    fun formatDateFollowsThePattern() {
        assertEquals(text("Oct 5, 2026"), resultOf("""formatDate(prop("Due Date"), "MMM D, YYYY")"""))
        assertEquals(text("Monday, October 05"), resultOf("""formatDate(prop("Due Date"), "dddd, MMMM DD")"""))
        assertEquals(text("05/10/26"), resultOf("""formatDate(prop("Due Date"), "DD/MM/YY")"""))
        assertEquals(text("Due 10-5"), resultOf("""formatDate(prop("Due Date"), "[Due] M-D")"""))
        assertEquals(FormulaValue.Empty, resultOf("""formatDate(prop("Blank"), "YYYY")"""))
    }
}
