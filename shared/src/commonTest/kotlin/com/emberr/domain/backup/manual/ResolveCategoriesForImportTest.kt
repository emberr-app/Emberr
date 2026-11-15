package com.emberr.domain.backup.manual

import com.emberr.data.local.room.entity.ACCOUNT_SPACE_ID
import com.emberr.data.local.room.entity.CategoryEntity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ResolveCategoriesForImportTest {

    private var lastNewId = 0

    private fun newId(): String = "new-${++lastNewId}"

    private fun category(categoryId: String, name: String, createdAt: Long, isDeleted: Boolean = false) =
        CategoryEntity(categoryId = categoryId, name = name, colorHex = "#ff0000", createdAt = createdAt, isDeleted = isDeleted)

    @Test
    fun aCategoryAlreadyOnThisDeviceIsReusedByIdOrByNameAndNothingIsDuplicated() {
        val result = resolveCategoriesForImport(
            backupCategories = listOf(category("work", "Work", 1), category("backup-health", " health ", 2)),
            localCategoriesIncludingDeleted = listOf(category("work", "Work", 1), category("local-health", "Health", 1)),
            now = 500L,
            newId = ::newId
        )

        assertEquals(mapOf("work" to "work", "backup-health" to "local-health"), result.localCategoryIdByBackupId)
        assertTrue(result.newCategories.isEmpty())
    }

    @Test
    fun aNewCategoryIsAddedToTheAccountSpaceAndADeletedLocalOneIsNotBroughtBackUnderItsOldId() {
        val result = resolveCategoriesForImport(
            backupCategories = listOf(category("fresh", "Reading", 2), category("old", "Errands", 1)),
            localCategoriesIncludingDeleted = listOf(category("old", "Errands", 1, isDeleted = true)),
            now = 500L,
            newId = ::newId
        )

        assertEquals(mapOf("old" to "new-1", "fresh" to "fresh"), result.localCategoryIdByBackupId)
        assertEquals(listOf("new-1", "fresh"), result.newCategories.map { it.categoryId })
        assertTrue(result.newCategories.all { it.spaceId == ACCOUNT_SPACE_ID && it.updatedAt == 500L })
    }

    @Test
    fun twoBackupCategoriesWithTheSameNameBecomeOneCategory() {
        val result = resolveCategoriesForImport(
            backupCategories = listOf(category("a", "Work", 1), category("b", "work ", 2)),
            localCategoriesIncludingDeleted = emptyList(),
            now = 500L,
            newId = ::newId
        )

        assertEquals(mapOf("a" to "a", "b" to "a"), result.localCategoryIdByBackupId)
        assertEquals(listOf("a"), result.newCategories.map { it.categoryId })
    }
}
