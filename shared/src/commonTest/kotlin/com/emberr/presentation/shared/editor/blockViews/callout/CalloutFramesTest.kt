// Checks which callout boxes are drawn behind each row of a note.
package com.emberr.presentation.shared.editor.blockViews.callout

import com.emberr.domain.model.CalloutBlock
import com.emberr.domain.model.CalloutType
import com.emberr.domain.model.TextBlock
import kotlin.test.Test
import kotlin.test.assertEquals

class CalloutFramesTest {

    /** Checks that a callout inside a callout gets its own box one step deeper. */
    @Test
    fun aCalloutInsideACalloutIsShownOneLevelLessIndentedAndOneStepDeeper() {
        val blocks = listOf(
            CalloutBlock(id = "outer", calloutTypeName = CalloutType.INFO.name),
            CalloutBlock(id = "inner", calloutTypeName = CalloutType.BUG.name, indentationLevel = 1),
            TextBlock(id = "inner-child", indentationLevel = 2),
            TextBlock(id = "outer-child", indentationLevel = 1)
        )

        val outer = CalloutFrameStyle.Typed(CalloutType.INFO)
        val inner = CalloutFrameStyle.Typed(CalloutType.BUG)
        assertEquals(
            listOf(
                listOf(CalloutFrame("outer", outer, 0, 0, isFirstRow = true, isLastRow = false, isOnCalloutRow = true)),
                listOf(
                    CalloutFrame("outer", outer, 0, 0, isFirstRow = false, isLastRow = false, isOnCalloutRow = false),
                    CalloutFrame("inner", inner, 0, 1, isFirstRow = true, isLastRow = false, isOnCalloutRow = true)
                ),
                listOf(
                    CalloutFrame("outer", outer, 0, 0, isFirstRow = false, isLastRow = false, isOnCalloutRow = false),
                    CalloutFrame("inner", inner, 0, 1, isFirstRow = false, isLastRow = true, isOnCalloutRow = false)
                ),
                listOf(CalloutFrame("outer", outer, 0, 0, isFirstRow = false, isLastRow = true, isOnCalloutRow = false))
            ),
            calloutFramesByRow(blocks)
        )
    }
}
