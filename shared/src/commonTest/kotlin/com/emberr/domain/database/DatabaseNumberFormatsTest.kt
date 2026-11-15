package com.emberr.domain.database

import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.DatabaseCustomProperty
import com.emberr.domain.model.DatabaseNumberFormat
import com.emberr.domain.model.DatabaseNumberStyle
import com.emberr.domain.model.PropertyType
import com.emberr.domain.model.PropertyValueType
import kotlin.test.Test
import kotlin.test.assertEquals

class DatabaseNumberFormatsTest {

    private val numberColumn = DatabaseColumnTarget.Property(PropertyType.NUMBER)
    private val statusColumn = DatabaseColumnTarget.Property(PropertyType.STATUS)
    private val totalColumn = DatabaseColumnTarget.CustomProperty("total")

    private val database = DatabaseBlock(
        id = "block",
        databaseId = "budget",
        columns = listOf(numberColumn, statusColumn, totalColumn),
        customProperties = listOf(DatabaseCustomProperty(id = "total", name = "Total", valueType = PropertyValueType.FORMULA)),
        updatedAt = 100L
    )

    private fun textIn(style: DatabaseNumberStyle, number: Double, decimalPlaces: Int? = null) =
        DatabaseNumberFormat(style = style, decimalPlaces = decimalPlaces).textFor(number)

    @Test
    fun eachStyleShowsTheNumberItsOwnWay() {
        assertEquals("1234.5", textIn(DatabaseNumberStyle.NUMBER, 1234.5))
        assertEquals("1,234,567.25", textIn(DatabaseNumberStyle.NUMBER_WITH_COMMAS, 1234567.25))
        assertEquals("75%", textIn(DatabaseNumberStyle.PERCENT, 75.0))
        assertEquals("$1,234.50", textIn(DatabaseNumberStyle.US_DOLLAR, 1234.5))
        assertEquals("€12.00", textIn(DatabaseNumberStyle.EURO, 12.0))
        assertEquals("£0.99", textIn(DatabaseNumberStyle.POUND, 0.99))
        assertEquals("₹100.00", textIn(DatabaseNumberStyle.RUPEE, 100.0))
        assertEquals("¥1,235", textIn(DatabaseNumberStyle.YEN, 1234.5))
    }

    @Test
    fun chosenDecimalPlacesRoundTheNumber() {
        assertEquals("2.3", textIn(DatabaseNumberStyle.NUMBER, 2.25, decimalPlaces = 1))
        assertEquals("3", textIn(DatabaseNumberStyle.NUMBER, 2.5, decimalPlaces = 0))
        assertEquals("$1,234.5", textIn(DatabaseNumberStyle.US_DOLLAR, 1234.5, decimalPlaces = 1))
        assertEquals("1.050", textIn(DatabaseNumberStyle.NUMBER, 1.05, decimalPlaces = 3))
    }

    @Test
    fun negativeNumbersPutTheMinusBeforeTheSymbol() {
        assertEquals("-$5.00", textIn(DatabaseNumberStyle.US_DOLLAR, -5.0))
        assertEquals("-1,500", textIn(DatabaseNumberStyle.NUMBER_WITH_COMMAS, -1500.0))
        assertEquals("$0.00", textIn(DatabaseNumberStyle.US_DOLLAR, -0.001))
    }
}
