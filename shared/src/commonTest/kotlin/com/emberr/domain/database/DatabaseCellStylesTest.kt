package com.emberr.domain.database

import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseCellStyle
import com.emberr.domain.model.DatabaseColorRule
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.DatabaseFilter
import com.emberr.domain.model.DatabaseFilterCondition
import com.emberr.domain.model.DatabaseRelativeDate
import com.emberr.domain.model.PropertyBlock
import com.emberr.domain.model.PropertyType
import com.emberr.domain.model.TextAlignment
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DatabaseCellStylesTest {

    private val statusColumn = DatabaseColumnTarget.Property(PropertyType.STATUS)
    private val tagsColumn = DatabaseColumnTarget.Property(PropertyType.TAGS)

    private val database = DatabaseBlock(
        id = "block-1",
        databaseId = "database-1",
        columns = listOf(statusColumn, tagsColumn),
        updatedAt = 100L
    )

    private val dueDateColumn = DatabaseColumnTarget.Property(PropertyType.DUE_DATE)
    private val today = LocalDate(2026, 10, 3)
    private val overdue = DatabaseFilter(
        id = "overdue",
        target = dueDateColumn,
        condition = DatabaseFilterCondition.IS_BEFORE,
        relativeDate = DatabaseRelativeDate.TODAY
    )

    private fun row(noteId: String, dueDate: LocalDate? = null) = DatabaseRow(
        noteId = noteId,
        title = "",
        createdAt = 0L,
        cellsByColumn = listOfNotNull(
            dueDate?.let { dueDateColumn to PropertyBlock(id = "due-$noteId", propertyType = PropertyType.DUE_DATE, date = it) }
        ).toMap()
    )

    @Test
    fun theCellStyleWinsOverTheRowStyleWhichWinsOverTheColumnStyle() {
        val styled = database
            .withStyle(DatabaseStyleTarget.COLUMN, "row-a", statusColumn, DatabaseCellStyle(textColorName = "blue", backgroundColorName = "grey", alignment = TextAlignment.RIGHT))
            .withStyle(DatabaseStyleTarget.ROW, "row-a", statusColumn, DatabaseCellStyle(textColorName = "green", backgroundColorName = "pink"))
            .withStyle(DatabaseStyleTarget.CELL, "row-a", statusColumn, DatabaseCellStyle(textColorName = "red"))

        assertEquals(
            DatabaseCellStyle(textColorName = "red", backgroundColorName = "pink", alignment = TextAlignment.RIGHT),
            styled.effectiveStyleOf(row("row-a"), statusColumn, today)
        )
        assertEquals(
            DatabaseCellStyle(textColorName = "blue", backgroundColorName = "grey", alignment = TextAlignment.RIGHT),
            styled.effectiveStyleOf(row("row-b"), statusColumn, today)
        )
    }

    @Test
    fun removingAColumnDropsItsColumnAndCellStyles() {
        val styled = database
            .withStyle(DatabaseStyleTarget.COLUMN, "row-a", statusColumn, DatabaseCellStyle(textColorName = "blue"))
            .withStyle(DatabaseStyleTarget.CELL, "row-a", statusColumn, DatabaseCellStyle(textColorName = "red"))
            .withStyle(DatabaseStyleTarget.CELL, "row-a", tagsColumn, DatabaseCellStyle(textColorName = "green"))

        val result = styled.withColumnRemoved(statusColumn)

        assertTrue(result.columnStyles.isEmpty())
        assertEquals(DatabaseCellStyle(textColorName = "green"), result.styleOf(DatabaseStyleTarget.CELL, "row-a", tagsColumn))
        assertEquals(1, result.cellStyles.size)
    }

    @Test
    fun manualRowStylesWinOverRulesAndRulesWinOverColumnStylesAndEarlierRulesWin() {
        val styled = database.copy(
            columns = listOf(statusColumn, dueDateColumn),
            colorRules = listOf(
                DatabaseColorRule(id = "first", condition = overdue, backgroundColorName = "red", textColorName = "orange"),
                DatabaseColorRule(id = "second", condition = overdue, backgroundColorName = "blue")
            )
        )
            .withStyle(DatabaseStyleTarget.COLUMN, "late", statusColumn, DatabaseCellStyle(textColorName = "grey", backgroundColorName = "grey"))
            .withStyle(DatabaseStyleTarget.ROW, "late", statusColumn, DatabaseCellStyle(textColorName = "green"))

        assertEquals(
            DatabaseCellStyle(textColorName = "green", backgroundColorName = "red"),
            styled.effectiveStyleOf(row("late", dueDate = LocalDate(2026, 10, 1)), statusColumn, today)
        )
    }

    @Test
    fun removingAColumnDropsTheRulesThatCheckIt() {
        val withRule = database.copy(
            columns = listOf(statusColumn, dueDateColumn),
            colorRules = listOf(DatabaseColorRule(id = "rule", condition = overdue, backgroundColorName = "red"))
        )

        assertEquals(emptyList(), withRule.withColumnRemoved(dueDateColumn).colorRules)
    }
}
