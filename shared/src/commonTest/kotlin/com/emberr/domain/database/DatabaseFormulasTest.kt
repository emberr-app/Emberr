package com.emberr.domain.database

import com.emberr.domain.model.DEFAULT_VIEW_ID
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.DatabaseCustomProperty
import com.emberr.domain.model.DatabaseSort
import com.emberr.domain.model.PropertyBlock
import com.emberr.domain.model.PropertyType
import com.emberr.domain.model.PropertyValueType
import com.emberr.domain.model.TableBlock
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.message_formula_refers_to_itself

class DatabaseFormulasTest {

    private val today = LocalDate(2026, 9, 28)
    private val priceColumn = DatabaseColumnTarget.CustomProperty("price")
    private val quantityColumn = DatabaseColumnTarget.CustomProperty("quantity")
    private val totalColumn = DatabaseColumnTarget.CustomProperty("total")
    private val formulaColumn = DatabaseColumnTarget.Property(PropertyType.FORMULA)
    private val doneColumn = DatabaseColumnTarget.CustomProperty("done")

    private val database = DatabaseBlock(
        id = "block",
        databaseId = "orders",
        columns = listOf(priceColumn, quantityColumn, totalColumn, formulaColumn, doneColumn),
        customProperties = listOf(
            DatabaseCustomProperty(id = "price", name = "Price", valueType = PropertyValueType.NUMBER),
            DatabaseCustomProperty(id = "quantity", name = "Quantity", valueType = PropertyValueType.NUMBER),
            DatabaseCustomProperty(id = "total", name = "Total", valueType = PropertyValueType.FORMULA),
            DatabaseCustomProperty(id = "done", name = "Done", valueType = PropertyValueType.CHECKBOX)
        ),
        formulas = mapOf(
            "total" to """prop("Price") * prop("Quantity")""",
            PropertyType.FORMULA.name to """if(prop("Done"), prop("Total") * 2, 0)"""
        ),
        updatedAt = 100L
    )

    private fun numberCell(propertyId: String, noteId: String, text: String) = PropertyBlock(
        id = "$propertyId-$noteId",
        customPropertyId = propertyId,
        customValueType = PropertyValueType.NUMBER,
        text = text
    )

    private fun row(noteId: String, title: String = "", price: String? = null, quantity: String? = null, done: Boolean = false) =
        DatabaseRow(
            noteId = noteId,
            title = title,
            createdAt = 0L,
            cellsByColumn = listOfNotNull(
                price?.let { priceColumn to numberCell("price", noteId, it) },
                quantity?.let { quantityColumn to numberCell("quantity", noteId, it) },
                doneColumn to PropertyBlock(id = "done-$noteId", customPropertyId = "done", customValueType = PropertyValueType.CHECKBOX, isChecked = done)
            ).toMap()
        )

    private fun DatabaseBlock.resultsFor(vararg rows: DatabaseRow): List<DatabaseRow> = rows.toList().withFormulaResults(this, today)

    private fun number(value: Double) = FormulaValue.NumberValue(value)

    @Test
    fun everyRowGetsItsOwnResults() {
        val results = database.resultsFor(row("a", price = "12.5", quantity = "4", done = true), row("b", price = "3", quantity = "2"))

        assertEquals(number(50.0), results[0].formulaResult(totalColumn))
        assertEquals(number(100.0), results[0].formulaResult(formulaColumn))
        assertEquals(number(6.0), results[1].formulaResult(totalColumn))
        assertEquals(number(0.0), results[1].formulaResult(formulaColumn))
    }

    @Test
    fun formulasThatUseEachOtherInACircleShowAnError() {
        val circular = database
            .withFormulaSet(totalColumn, """prop("Formula")""")
            .withFormulaSet(formulaColumn, """prop("Total")""")

        val result = circular.resultsFor(row("a")).single()

        assertEquals(FormulaValue.Error(formulaPhrase(Res.string.message_formula_refers_to_itself)), result.formulaResult(totalColumn))
        assertEquals(FormulaValue.Error(formulaPhrase(Res.string.message_formula_refers_to_itself)), result.formulaResult(formulaColumn))
    }

    @Test
    fun sortingByAFormulaComparesNumbersAsNumbers() {
        val sorted = database.withFormulaSet(totalColumn, """prop("Price")""")
            .withViewChanged(DEFAULT_VIEW_ID) { it.copy(sorts = listOf(DatabaseSort(totalColumn))) }
        val rows = sorted.resultsFor(row("a", price = "100"), row("b", price = "9"), row("c", price = "10"))

        assertEquals(listOf("b", "c", "a"), applyFiltersAndSort(rows, sorted).map { it.noteId })
    }

    @Test
    fun renamingAPropertyUpdatesTheFormulasThatUseIt() {
        val withMixedCase = database.withFormulaSet(formulaColumn, """PROP( "price" ) + 1""")

        val renamed = withMixedCase.withDatabasePropertyRenamed("price", "Cost")

        assertEquals("""prop("Cost") * prop("Quantity")""", renamed.formulas["total"])
        assertEquals("""prop("Cost") + 1""", renamed.formulas[PropertyType.FORMULA.name])
    }

    @Test
    fun exportedTablesShowFormulaResults() {
        val table = database.asExportBlocks(listOf(row("a", title = "Tea", price = "12.5", quantity = "4"))).single() as TableBlock

        assertEquals(listOf("Tea", "12.5", "4", "50", "0", ""), table.rows[1])
    }
}
