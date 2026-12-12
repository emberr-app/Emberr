package com.emberr.presentation.shared.editor.blockViews.callout

import com.emberr.domain.model.CalloutBlock
import com.emberr.domain.model.CalloutType
import com.emberr.domain.model.TextBlock
import kotlin.test.Test
import kotlin.test.assertEquals

class CalloutFramesTest {

    @Test
    fun aCalloutInsideACalloutIsShownOneLevelLessIndentedAndOneStepDeeper() {
        val blocks = listOf(
            CalloutBlock(id = "outer", calloutTypeName = CalloutType.INFO.name),
            CalloutBlock(id = "inner", calloutTypeName = CalloutType.BUG.name, indentationLevel = 1),
            TextBlock(id = "inner-child", indentationLevel = 2),
            TextBlock(id = "outer-child", indentationLevel = 1)
        )

        assertEquals(
            listOf(
                listOf(CalloutFrame("outer", CalloutType.INFO, 0, 0, isFirstRow = true, isLastRow = false)),
                listOf(
                    CalloutFrame("outer", CalloutType.INFO, 0, 0, isFirstRow = false, isLastRow = false),
                    CalloutFrame("inner", CalloutType.BUG, 0, 1, isFirstRow = true, isLastRow = false)
                ),
                listOf(
                    CalloutFrame("outer", CalloutType.INFO, 0, 0, isFirstRow = false, isLastRow = false),
                    CalloutFrame("inner", CalloutType.BUG, 0, 1, isFirstRow = false, isLastRow = true)
                ),
                listOf(CalloutFrame("outer", CalloutType.INFO, 0, 0, isFirstRow = false, isLastRow = true))
            ),
            calloutFramesByRow(blocks)
        )
    }
}
