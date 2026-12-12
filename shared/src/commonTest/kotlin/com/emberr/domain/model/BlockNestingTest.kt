package com.emberr.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals

class BlockNestingTest {

    @Test
    fun aChosenBlockBringsEverythingIndentedUnderItAndStopsAtTheNextBlockOnItsLevel() {
        val blocks = listOf(
            CalloutBlock(id = "callout"),
            TextBlock(id = "inside", indentationLevel = 1),
            TextBlock(id = "deleted-inside", indentationLevel = 1, isDeleted = true),
            TextBlock(id = "deeper-inside", indentationLevel = 2),
            TextBlock(id = "after", indentationLevel = 0),
            TextBlock(id = "indented-under-after", indentationLevel = 1)
        )

        assertEquals(setOf("callout", "inside", "deeper-inside"), blocks.idsWithEverythingInside(setOf("callout")))
    }

    @Test
    fun indentingABlockMovesEverythingInsideItByTheSameStep() {
        val blocks = listOf(
            TextBlock(id = "above"),
            CalloutBlock(id = "callout"),
            ImageBlock(id = "image-inside", indentationLevel = 1),
            TextBlock(id = "deeper-inside", indentationLevel = 2),
            TextBlock(id = "after")
        )

        val indented = blocks.withIndentationShiftedWithEverythingInside(setOf("callout"), increment = true, lowestIndentationLevelFor = { 0 }, now = 5L)

        assertEquals(listOf(0, 1, 2, 3, 0), indented.map { it.indentationLevel })
        assertEquals(listOf(0L, 5L, 5L, 5L, 0L), indented.map { it.updatedAt })
    }

    @Test
    fun outdentingAParentAndItsChildTogetherMovesTheChildOnlyOnce() {
        val blocks = listOf(
            TextBlock(id = "parent", indentationLevel = 1),
            TextBlock(id = "child", indentationLevel = 2)
        )

        val outdented = blocks.withIndentationShiftedWithEverythingInside(setOf("parent", "child"), increment = false, lowestIndentationLevelFor = { 0 }, now = 5L)

        assertEquals(listOf(0, 1), outdented.map { it.indentationLevel })
    }
}
