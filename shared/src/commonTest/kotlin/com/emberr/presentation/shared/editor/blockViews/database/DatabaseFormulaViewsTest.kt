package com.emberr.presentation.shared.editor.blockViews.database

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import kotlin.test.Test
import kotlin.test.assertEquals

class DatabaseFormulaViewsTest {

    @Test
    fun aPieceReplacesSelectedText() {
        val formula = TextFieldValue("1 + 2", TextRange(2, 3)).withFormulaPieceInserted(FormulaPiece("×", "*"))

        assertEquals("1 * 2", formula.text)
        assertEquals(TextRange(3), formula.selection)
    }

    @Test
    fun propertyNamesWithQuotesAreEscaped() {
        assertEquals("""prop("Say \"hi\"")""", formulaPropertyPiece("Say \"hi\"").text)
    }
}
