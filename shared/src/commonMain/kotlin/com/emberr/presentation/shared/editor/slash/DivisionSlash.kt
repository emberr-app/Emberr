// Tells a slash that divides numbers from one that opens the slash menu.
package com.emberr.presentation.shared.editor.slash

import com.emberr.domain.math.isMathDigit

/** Whether the slash divides two numbers, as in "10/2", instead of opening the slash menu. */
internal fun isDivisionSlash(text: String, slashIndex: Int): Boolean {
    val characterBefore = text.getOrNull(slashIndex - 1)
    val characterAfter = text.getOrNull(slashIndex + 1)
    val followsNumber = isMathDigit(characterBefore) || characterBefore == ')'
    val leadsToNumber = isMathDigit(characterAfter) || characterAfter == '('
    return followsNumber && leadsToNumber
}
