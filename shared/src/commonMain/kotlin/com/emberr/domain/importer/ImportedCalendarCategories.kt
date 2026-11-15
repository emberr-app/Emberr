package com.emberr.domain.importer

import com.emberr.domain.model.CategoryPastelPalette
import com.emberr.domain.repository.NoteRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

class ImportedCalendarCategories(private val repository: NoteRepository) {

    suspend fun categoryIdsFor(categoryNames: Collection<String>, onCategoryCreated: (categoryId: String) -> Unit = {}): Map<String, String> {
        val wantedNames = categoryNames.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy(::keyOf)
        if (wantedNames.isEmpty()) return emptyMap()
        val categoryIdsByKey = mutableMapOf<String, String>()
        try {
            val existingCategories = repository.getAllCategories().first()
            existingCategories.forEach { category -> categoryIdsByKey.putIfAbsent(keyOf(category.name), category.categoryId) }
            var nextColorIndex = existingCategories.size
            wantedNames.filter { name -> keyOf(name) !in categoryIdsByKey }.forEach { name ->
                val categoryId = newImportId()
                repository.insertOrUpdateCategory(categoryId, name, CategoryPastelPalette[nextColorIndex % CategoryPastelPalette.size])
                onCategoryCreated(categoryId)
                categoryIdsByKey[keyOf(name)] = categoryId
                nextColorIndex++
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
        }
        return categoryIdsByKey
    }

    companion object {
        fun keyOf(categoryName: String): String = categoryName.trim().lowercase()
    }
}
