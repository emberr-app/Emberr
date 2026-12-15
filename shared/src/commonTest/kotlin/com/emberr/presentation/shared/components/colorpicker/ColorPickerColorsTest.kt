package com.emberr.presentation.shared.components.colorpicker

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ColorPickerColorsTest {

    /** Checks that hex codes are read with or without "#" and spaces, and that wrong ones are rejected. */
    @Test
    fun hexCodesAreReadWithOrWithoutHashAndRejectedWhenNotSixHexDigits() {
        assertEquals("#E4002B", normalizedHexColorOrNull("e4002b"))
        assertEquals("#E4002B", normalizedHexColorOrNull(" #E4002B "))
        assertNull(normalizedHexColorOrNull("#E4002"))
        assertNull(normalizedHexColorOrNull("#GG002B"))
    }
}
